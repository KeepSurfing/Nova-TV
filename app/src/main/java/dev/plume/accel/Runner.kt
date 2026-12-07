package dev.plume.accel

/** A backend says what it cannot do with one of the statuses; it never hands the work to another one. */
internal class BackendFailure(val status:Status,message:String):RuntimeException(message)

/** What a backend knows of itself before any graph. */
internal class Capability(
    val available:Boolean,
    /** The exact name given by the driver or the renderer. */
    val accelerator:String?=null,
    val driver:String?=null,
    val runtime:String="",
    val delegation:String="",
    val limits:String="",
    val reason:String="",
)

/** Times of one execution, in nanoseconds. [compute] and [hardware] are absent when a backend cannot tell them apart. */
internal class Timing(val total:Long,val compute:Long?=null,val hardware:Long?=null)

/** What a runtime delegated, and the status that replaces a verified one when it was not the whole graph. */
internal class DelegationReport(val status:Status?,val delegation:String,val note:String)

/** The input of a run, the answer it is judged against, and how the work is compiled. */
internal class Prepared(val input:FloatArray,val expected:FloatArray,val compile:()->CompiledGraph)

internal interface CompiledGraph:AutoCloseable {
    val report:DelegationReport? get()=null
    /** Runs the graph once on [input] and writes the real values of the answer into [output]. */
    fun run(input:FloatArray,output:FloatArray):Timing
}

internal interface InferenceBackend {
    val id:BackendId
    fun probe():Capability
    /** Throws [BackendFailure] when the graph cannot be taken whole in this precision. */
    fun compile(graph:Graph,precision:Precision,threads:Int,quantization:Quantization?):CompiledGraph
}

internal const val WARMUPS=5
internal const val SAMPLES=30
/** A provisional floor of free memory before and during a run. It is a caution, not a proven safe value. */
internal const val MEMORY_FLOOR_MB=450
/** A graph that takes longer than this per run stops after [SLOW_SAMPLES] samples: no long stress on a television. */
internal const val SLOW_RUN_MS=2_000f
internal const val SLOW_SAMPLES=5

/** Free memory and the system's own verdict, asked between runs. */
internal fun interface MemoryGuard {
    fun refusal():String?
}

/** What is read around a run. Everything may be absent. */
internal interface Meter {
    fun memory():MemoryReading
    fun resetPeak()
    fun peakRssKb():Int?
    fun cpuMs():Long
    fun nanos():Long
    fun thermal():String?
}

internal class MemoryReading(val pssKb:Int?,val graphicsKb:Int?,val nativeKb:Int?)

/**
 * The protocol, the same for every backend: compile, one cold run, [WARMUPS] warm-ups, [SAMPLES] timed runs, then the
 * answer against the FP32 reference. Cancellation and memory pressure are looked at between runs: a call already inside
 * a driver cannot be interrupted from here.
 */
internal class BenchmarkRunner(
    private val meter:Meter,
    private val guard:MemoryGuard,
    private val cancelled:()->Boolean,
    private val warmups:Int=WARMUPS,
    private val samples:Int=SAMPLES,
) {
    fun run(backend:InferenceBackend,workload:Workload,size:Int,precision:Precision,threads:Int,base:AccelRecord):AccelRecord {
        val graph=workload.graph(size)
        return measure(backend.id,workload,size,precision,threads,graph.id,base,backend::probe) {
            val input=SyntheticModels.input(graph.input)
            val expected=Reference.run(graph,input)
            val quantization=if(precision==Precision.INT8) Reference.quantization(graph,input) else null
            Prepared(input,expected) {backend.compile(graph,precision,threads,quantization)}
        }
    }

    fun measure(id:BackendId,workload:Workload,size:Int,precision:Precision,threads:Int,model:String,base:AccelRecord,
        probe:()->Capability,prepare:()->Prepared):AccelRecord {
        var record=base.copy(backend=id,workload=workload,size=size,precision=precision,threads=threads,
            status=Status.NOT_TESTED,model=model,warmups=0,samples=0)
        fun stop(status:Status,why:String)=record.copy(status=status,detail=why)
        if(cancelled()) return stop(Status.CANCELLED,"")
        guard.refusal()?.let {return stop(Status.ABORTED_MEMORY_PRESSURE,it)}
        val before=meter.memory()
        record=record.copy(pssBeforeKb=before.pssKb,thermalBefore=meter.thermal())
        meter.resetPeak()
        var compiled:CompiledGraph?=null
        try {
            val started=meter.nanos()
            val capability=probe()
            record=record.copy(initMs=(meter.nanos()-started)/1e6f,runtime=capability.runtime,accelerator=capability.accelerator,
                driver=capability.driver,delegation=capability.delegation,limits=capability.limits)
            if(!capability.available) return stop(Status.UNAVAILABLE,capability.reason)
            val prepared=prepare()
            val input=prepared.input
            val expected=prepared.expected
            val atCompile=meter.nanos()
            compiled=prepared.compile()
            record=record.copy(compileMs=(meter.nanos()-atCompile)/1e6f)
            val report=compiled.report
            if(report!=null) record=record.copy(delegation=report.delegation,
                limits=listOf(record.limits,report.note).filter {it.isNotEmpty()}.joinToString(" "))
            val output=FloatArray(expected.size)
            if(cancelled()) return stop(Status.CANCELLED,"")
            val cold=compiled.run(input,output)
            record=record.copy(coldMs=cold.total/1e6f)
            val coldAccuracy=Accuracy.of(output,expected)
            // A wrong first answer is enough: no reason to keep the processor busy to time it.
            if(!coldAccuracy.accepted(precision)) return stop(Status.INVALID_OUTPUT,describe(coldAccuracy)).copy(
                errorMax=coldAccuracy.relativeMax,errorRmse=coldAccuracy.relativeRmse,tolerance=tolerance(precision))
            var warmed=0
            while(warmed<warmups) {
                interruption()?.let {return it(record).copy(warmups=warmed)}
                compiled.run(input,output);warmed++
                if(cold.total/1e6f>SLOW_RUN_MS) break
            }
            record=record.copy(warmups=warmed)
            val wanted=if(cold.total/1e6f>SLOW_RUN_MS) minOf(samples,SLOW_SAMPLES) else samples
            val total=FloatArray(wanted);val compute=FloatArray(wanted);val hardware=FloatArray(wanted)
            var computed=0;var onHardware=0;var n=0
            val cpuStart=meter.cpuMs();val wallStart=meter.nanos()
            var stopped:((AccelRecord)->AccelRecord)?=null
            while(n<wanted) {
                stopped=interruption()
                if(stopped!=null) break
                val t=compiled.run(input,output)
                total[n]=t.total/1e6f
                t.compute?.let {compute[computed++]=it/1e6f}
                t.hardware?.let {hardware[onHardware++]=it/1e6f}
                n++
            }
            val wallMs=(meter.nanos()-wallStart)/1e6f
            val after=meter.memory()
            val latency=Latency.of(total.copyOf(n))
            val accuracy=Accuracy.of(output,expected)
            record=record.copy(samples=n,medianMs=latency?.median,p95Ms=latency?.p95,maxMs=latency?.max,
                computeMs=Latency.of(compute.copyOf(computed))?.median,driverHardwareMs=Latency.of(hardware.copyOf(onHardware))?.median,
                cpuCores=if(wallMs>0f && n>0) (meter.cpuMs()-cpuStart)/wallMs else null,
                pssAfterKb=after.pssKb,graphicsKb=after.graphicsKb,nativeKb=after.nativeKb,peakRssKb=meter.peakRssKb(),
                errorMax=accuracy.relativeMax,errorRmse=accuracy.relativeRmse,tolerance=tolerance(precision),thermalAfter=meter.thermal())
            stopped?.let {return it(record)}
            return if(accuracy.accepted(precision)) record.copy(status=report?.status ?: Status.EXECUTION_VERIFIED,detail=describe(accuracy))
                else record.copy(status=Status.INVALID_OUTPUT,detail=describe(accuracy))
        } catch(e:BackendFailure) {
            return stop(e.status,e.message.orEmpty())
        } catch(e:OutOfMemoryError) {
            return stop(Status.ABORTED_MEMORY_PRESSURE,"OutOfMemoryError")
        } catch(e:Throwable) {
            val status=if(compiled==null) Status.COMPILATION_FAILED else Status.EXECUTION_FAILED
            return stop(status,e.javaClass.simpleName+(e.message?.let {": $it"} ?: ""))
        } finally {
            runCatching {compiled?.close()}
        }
    }

    private fun interruption():((AccelRecord)->AccelRecord)? {
        if(cancelled()) return {r->r.copy(status=Status.CANCELLED,detail="")}
        val refusal=guard.refusal() ?: return null
        return {r->r.copy(status=Status.ABORTED_MEMORY_PRESSURE,detail=refusal)}
    }

    private fun describe(a:Accuracy)=(if(a.notNumbers>0) "${a.notNumbers} NaN/Inf · " else "")+
        String.format(java.util.Locale.ROOT,"max %.2g · rmse %.2g ",a.relativeMax,a.relativeRmse)+say("(relatifs)","(relative)")
}

/** The reference measured like any other backend: its answer is checked against itself and its speed is only a floor. */
internal class ReferenceBackend:InferenceBackend {
    override val id=BackendId.CPU_REFERENCE
    override fun probe()=Capability(true,runtime="Kotlin",delegation=say("CPU explicite, un fil","Explicit CPU, one thread"),
        limits=say("Implémentation de contrôle, non optimisée.","A control implementation, not optimized."))
    override fun compile(graph:Graph,precision:Precision,threads:Int,quantization:Quantization?):CompiledGraph {
        if(precision==Precision.FP16) throw BackendFailure(Status.UNSUPPORTED,say("La référence calcule en FP32 et en INT8.","The reference computes in FP32 and INT8."))
        if(threads!=1) throw BackendFailure(Status.UNSUPPORTED,say("La référence n’a qu’un fil.","The reference has one thread only."))
        return object:CompiledGraph {
            override fun run(input:FloatArray,output:FloatArray):Timing {
                val start=System.nanoTime()
                val answer=if(precision==Precision.INT8) Reference.runInt8(graph,quantization!!,input) else Reference.run(graph,input)
                answer.copyInto(output)
                return Timing(System.nanoTime()-start)
            }
            override fun close() {}
        }
    }
}
