package dev.plume.accel

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The lab's rules on the host: the graphs, the reference, the verdicts, the records. No driver and no native code. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class AccelCoreTest {
    @Before fun french() {accelFrench=true}

    private class FakeMeter:Meter {
        var now=0L
        override fun memory()=MemoryReading(1000,10,20)
        override fun resetPeak() {}
        override fun peakRssKb():Int?=null
        override fun cpuMs()=now/1_000_000
        override fun nanos():Long {now+=1_000_000;return now}
        override fun thermal():String?=null
    }

    private class FakeGraph(private val answer:(FloatArray)->Unit,private val nanos:Long=2_000_000,private val onRun:()->Unit={}):CompiledGraph {
        var runs=0
        var closed=false
        override fun run(input:FloatArray,output:FloatArray):Timing {runs++;onRun();answer(output);return Timing(nanos)}
        override fun close() {closed=true}
    }

    private class FakeBackend(private val capability:Capability=Capability(true,runtime="fake"),private val build:(Graph)->CompiledGraph):InferenceBackend {
        override val id=BackendId.GPU
        override fun probe()=capability
        override fun compile(graph:Graph,precision:Precision,threads:Int,quantization:Quantization?)=build(graph)
    }

    private val base=AccelRecord(1,BackendId.GPU,Workload.CONVOLUTION,64,Precision.FP32,1,Status.NOT_TESTED)
    private fun run(backend:InferenceBackend,guard:MemoryGuard=MemoryGuard {null},cancelled:()->Boolean={false},precision:Precision=Precision.FP32)=
        BenchmarkRunner(FakeMeter(),guard,cancelled).run(backend,Workload.CONVOLUTION,64,precision,1,base)
    private val expected by lazy {SyntheticModels.convolution(64).let {Reference.run(it,SyntheticModels.input(it.input))}}

    @Test fun theSyntheticGraphsAreTheSameEveryTimeAndOfBoundedSize() {
        for(size in SyntheticModels.sizes) {
            val a=SyntheticModels.network(size);val b=SyntheticModels.network(size)
            assertEquals(a.tensors,b.tensors)
            a.ops.indices.forEach {assertArrayEquals(a.ops[it].weights,b.ops[it].weights,0f);assertArrayEquals(a.ops[it].bias,b.ops[it].bias,0f)}
            assertEquals("every operation of the lab is in the network",OpKind.entries.toSet(),a.ops.map {it.kind}.toSet())
            assertEquals("the map comes out at half the input",size/2,a.output.h);assertEquals(size/2,a.output.w);assertEquals(1,a.output.c)
            assertTrue(a.tensors.all {it.size<=1 shl 20})
        }
        assertEquals("nova-synth-conv-v1",SyntheticModels.convolution(64).id)
        assertTrue(SyntheticModels.input(Shape(64,64,3)).all {it in 0f..1f})
    }

    @Test fun samePaddingFollowsTheNnapiConvention() {
        assertEquals(1,samePadding(64,3,1));assertEquals(0,samePadding(64,3,2));assertEquals(1,samePadding(65,3,2));assertEquals(0,samePadding(64,1,1))
    }

    @Test fun theReferenceAddsPoolsResizesAndConvolvesWhatItSays() {
        val none=FloatArray(0)
        val graph=Graph("t",listOf(Shape(2,2,1),Shape(1,1,1),Shape(2,2,1),Shape(2,2,1),Shape(2,2,1)),listOf(
            Op(OpKind.AVG_POOL,0,-1,1,2,2,false,none,none),
            Op(OpKind.RESIZE,1,-1,2,1,1,false,none,none),
            Op(OpKind.ADD,0,2,3,1,1,false,none,none),
            Op(OpKind.CONV,3,-1,4,1,1,true,floatArrayOf(2f),floatArrayOf(-9f)),
        ))
        // Mean 2.5, spread to four pixels, added to the input, then 2x - 9 with a ReLU.
        assertArrayEquals(floatArrayOf(0f,0f,2f,4f),Reference.run(graph,floatArrayOf(1f,2f,3f,4f)),1e-6f)
    }

    @Test fun theIntegerPathStaysWithinItsToleranceOfTheFloatPath() {
        for(workload in listOf(Workload.CONVOLUTION,Workload.NETWORK)) {
            val graph=workload.graph(64);val input=SyntheticModels.input(graph.input)
            val real=Reference.run(graph,input)
            val q=Reference.quantization(graph,input)
            val accuracy=Accuracy.of(Reference.runInt8(graph,q,input),real)
            assertTrue("${workload.key}: rmse ${accuracy.relativeRmse}",accuracy.accepted(Precision.INT8))
            assertTrue(q.scales.all {it>0f} && q.zeros.all {it in -128..127})
            graph.ops.forEachIndexed {i,op->
                if(op.kind==OpKind.AVG_POOL || op.kind==OpKind.RESIZE) {assertEquals(q.scales[op.input],q.scales[op.output],0f);assertEquals(q.zeros[op.input],q.zeros[op.output])}
                assertEquals(op.weights.size,q.weights[i].size);assertEquals(op.bias.size,q.bias[i].size)
            }
        }
        assertEquals(3,roundAway(2.5f));assertEquals(-3,roundAway(-2.5f));assertEquals(127.toByte(),quantize(1000f,1f,0));assertEquals((-128).toByte(),quantize(-1000f,1f,0))
    }

    @Test fun accuracyRejectsNotANumberAndLargeGaps() {
        val reference=floatArrayOf(0f,1f,2f,4f)
        assertTrue(Accuracy.of(reference.copyOf(),reference).accepted(Precision.FP32))
        assertFalse(Accuracy.of(floatArrayOf(0f,1f,Float.NaN,4f),reference).accepted(Precision.INT8))
        assertFalse(Accuracy.of(floatArrayOf(0f,1f,2.1f,4f),reference).accepted(Precision.FP32))
        assertTrue(Accuracy.of(floatArrayOf(0f,1f,2.05f,4f),reference).accepted(Precision.FP16))
    }

    @Test fun latenciesUseNearestRankAndGiveNoP99UnderAHundredSamples() {
        val some=Latency.of(FloatArray(30) {(30-it).toFloat()})!!
        assertEquals(30,some.samples);assertEquals(15.5f,some.median,0f);assertEquals(29f,some.p95,0f);assertEquals(30f,some.max,0f);assertNull(some.p99)
        assertEquals(99f,Latency.of(FloatArray(100) {(it+1).toFloat()})!!.p99!!,0f)
        assertNull(Latency.of(FloatArray(0)))
    }

    @Test fun aCorrectBackendIsVerifiedAfterFiveWarmUpsAndThirtyRuns() {
        lateinit var graph:FakeGraph
        val record=run(FakeBackend {FakeGraph({expected.copyInto(it)}).also {g->graph=g}})
        assertEquals(Status.EXECUTION_VERIFIED,record.status)
        assertEquals(5,record.warmups);assertEquals(30,record.samples)
        assertEquals("one cold run, the warm-ups and the timed runs",36,graph.runs)
        assertTrue(graph.closed)
        assertEquals(2f,record.medianMs!!,1e-3f);assertEquals(2f,record.coldMs!!,1e-3f)
        assertNotNull(record.compileMs);assertNull("the meter gave no peak: none is shown",record.peakRssKb);assertNull(record.computeMs)
    }

    @Test fun aWrongAnswerIsNotTimedAndCarriesNoLatency() {
        lateinit var graph:FakeGraph
        val record=run(FakeBackend {FakeGraph({it.fill(0f)}).also {g->graph=g}})
        assertEquals(Status.INVALID_OUTPUT,record.status)
        assertEquals(1,graph.runs);assertNull(record.medianMs);assertNotNull(record.errorMax);assertTrue(graph.closed)
    }

    @Test fun failuresKeepTheirStageAndNeverAnotherBackend() {
        assertEquals(Status.UNAVAILABLE,run(FakeBackend(Capability(false,reason="absent")) {error("not called")}).status)
        assertEquals(Status.UNSUPPORTED,run(FakeBackend {throw BackendFailure(Status.UNSUPPORTED,"no")}).status)
        assertEquals(Status.COMPILATION_FAILED,run(FakeBackend {error("broken")}).status)
        lateinit var graph:FakeGraph
        val record=run(FakeBackend {FakeGraph({expected.copyInto(it)},onRun={if(graph.runs>2) throw BackendFailure(Status.EXECUTION_FAILED,"lost")}).also {g->graph=g}})
        assertEquals(Status.EXECUTION_FAILED,record.status);assertNull(record.medianMs);assertTrue(graph.closed)
        assertEquals(Status.ABORTED_MEMORY_PRESSURE,run(FakeBackend {throw OutOfMemoryError()}).status)
        assertTrue("a record says which backend it measured",run(FakeBackend {error("x")}).backend==BackendId.GPU)
    }

    @Test fun cancellationAndMemoryPressureStopBetweenRunsAndCloseTheGraph() {
        var timed:FakeGraph?=null
        fun counted()=FakeBackend {FakeGraph({expected.copyInto(it)}).also {g->timed=g}}
        val cancelled=run(counted(),cancelled={(timed?.runs ?: 0)>=10})
        assertEquals(Status.CANCELLED,cancelled.status);assertEquals(4,cancelled.samples);assertTrue(timed!!.closed)
        timed=null
        val short=run(counted(),guard={if((timed?.runs ?: 0)>=3) "short" else null})
        assertEquals(Status.ABORTED_MEMORY_PRESSURE,short.status);assertEquals(2,short.warmups);assertTrue(timed!!.closed)
        val never=run(FakeBackend {error("not compiled when memory is short")},guard={"short"})
        assertEquals(Status.ABORTED_MEMORY_PRESSURE,never.status);assertNull(never.compileMs)
        assertEquals(Status.CANCELLED,run(FakeBackend {error("no")},cancelled={true}).status)
        assertNotNull(memoryRefusal(100,false,450));assertNotNull(memoryRefusal(4000,true,450));assertNull(memoryRefusal(600,false,450))
    }

    @Test fun aSlowGraphIsNotRepeatedThirtyTimes() {
        lateinit var graph:FakeGraph
        val record=run(FakeBackend {FakeGraph({expected.copyInto(it)},nanos=3_000_000_000L).also {g->graph=g}})
        assertEquals(SLOW_SAMPLES,record.samples);assertEquals(1,record.warmups);assertEquals(1+1+SLOW_SAMPLES,graph.runs)
    }

    @Test fun theReferenceBackendRunsFp32AndInt8AndRefusesTheRest() {
        for(precision in listOf(Precision.FP32,Precision.INT8)) {
            val record=BenchmarkRunner(FakeMeter(),{null},{false},warmups=1,samples=2).run(ReferenceBackend(),Workload.CONVOLUTION,64,precision,1,base)
            assertEquals(precision.name,Status.EXECUTION_VERIFIED,record.status);assertEquals(BackendId.CPU_REFERENCE,record.backend)
        }
        assertEquals(Status.UNSUPPORTED,run(ReferenceBackend(),precision=Precision.FP16).status)
    }

    @Test fun nativeBackendsSayUnavailableWhenTheLibraryIsAbsent() {
        for(id in listOf(BackendId.CPU_OPTIMIZED_ARM32,BackendId.NNAPI_MDLA,BackendId.NNAPI_NEURON)) {
            val record=run(backendFor(id))
            assertEquals(id.name,Status.UNAVAILABLE,record.status);assertEquals(id,record.backend);assertTrue(record.detail.isNotBlank());assertNull(record.medianMs)
        }
    }

    @Test fun nnapiDevicesAreFoundByTheirPublicNameAndAPartialGraphIsNotRun() {
        val found=NnapiDevices.parse(arrayOf("runtime\t8","nnapi-reference\t2\t1.0\t8","mtk-mdla_shim\t4\t5.2\t7","broken line","mtk-neuron_shim\t4\t5.2\t7"))
        assertEquals(8L,found.runtimeFeatureLevel);assertEquals(3,found.devices.size)
        assertEquals("mtk-mdla_shim",found.named("MDLA").single().name)
        assertTrue(NnapiDevices.parse(emptyArray()).devices.isEmpty())
        val graph=SyntheticModels.network(64)
        assertNull(nnapiRefusal(graph,BooleanArray(graph.ops.size) {true}))
        assertEquals(Status.UNSUPPORTED,nnapiRefusal(graph,BooleanArray(graph.ops.size))!!.status)
        val partial=nnapiRefusal(graph,BooleanArray(graph.ops.size) {graph.ops[it].kind!=OpKind.RESIZE})!!
        assertEquals(Status.PARTIAL_DELEGATION,partial.status);assertTrue(partial.message!!.contains("RESIZE ×2"))
        assertEquals(Status.EXECUTION_FAILED,nnapiStatus("execute: ANEURALNETWORKS_OP_FAILED"))
        assertEquals(Status.UNAVAILABLE,nnapiStatus("create: UNAVAILABLE_DEVICE"))
        assertEquals(Status.COMPILATION_FAILED,nnapiStatus("compile: BAD_DATA"))
    }

    @Test fun theGraphIsPackedForTheNativeSideAsItReadsIt() {
        val graph=SyntheticModels.network(64)
        val p=GraphPack(graph,Precision.INT8,Reference.quantization(graph,SyntheticModels.input(graph.input)))
        assertEquals(graph.tensors.size*3,p.shapes.size);assertEquals(graph.ops.size*7,p.ops.size)
        assertEquals(p.weights.size,p.qweights!!.size);assertEquals(p.bias.size,p.qbias!!.size);assertEquals(graph.ops.size,p.weightScales!!.size)
        assertNull(GraphPack(graph,Precision.FP32,null).scales)
    }

    /** The graphs, inputs and reference answers that tools/accel-host runs through the C kernels, as the JNI side passes them. */
    @Test fun theFixturesOfTheNativeCheckAreWritten() {
        val folder=File("build/accel-fixtures").apply {mkdirs()}
        for(workload in listOf(Workload.CONVOLUTION,Workload.NETWORK)) for(size in listOf(64,128)) for(precision in listOf(Precision.FP32,Precision.INT8)) {
            val graph=workload.graph(size);val input=SyntheticModels.input(graph.input)
            val q=if(precision==Precision.INT8) Reference.quantization(graph,input) else null
            val p=GraphPack(graph,precision,q)
            val expected=if(q==null) Reference.run(graph,input) else Reference.runInt8(graph,q,input)
            val out=java.nio.ByteBuffer.allocate(8 shl 20).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            fun ints(v:IntArray) {out.putInt(v.size);v.forEach {out.putInt(it)}}
            fun floats(v:FloatArray) {out.putInt(v.size);v.forEach {out.putFloat(it)}}
            out.putInt(precision.ordinal);ints(p.shapes);ints(p.ops);floats(p.weights);floats(p.bias)
            if(q!=null) {floats(p.scales!!);ints(p.zeros!!);floats(p.weightScales!!);out.putInt(p.qweights!!.size);out.put(p.qweights!!);ints(p.qbias!!)}
            floats(input);floats(expected)
            folder.resolve("${workload.key}-$size-${precision.name}.bin").writeBytes(out.array().copyOf(out.position()))
        }
        assertEquals(8,folder.listFiles()!!.count {it.name.endsWith(".bin")})
    }

    @Test fun recordsSurviveJsonAndAbsentFiguresStayAbsent() {
        val record=AccelRecord(5,BackendId.NNAPI_MDLA,Workload.NETWORK,128,Precision.INT8,1,Status.EXECUTION_VERIFIED,"max 0.01, \"quoted\"",
            "nova-synth-net-v1","brand/model:14","0.13.1","abc1234","armeabi-v7a",accelerator="mtk-mdla_shim",medianMs=3.5f,uiFrames=12,uiSlow=0)
        val back=AccelRecord.read(JSONObject(record.json().toString()))!!
        assertEquals(record,back)
        assertTrue(record.json().isNull("p95_ms"))
        assertTrue(AccelRecord.read(JSONObject("{}"))==null)
        val lines=csv(listOf(record)).trim().lines()
        assertEquals(2,lines.size);assertTrue(lines[0].startsWith("at,backend,workload"));assertTrue(lines[1].contains("\"max 0.01, \"\"quoted\"\"\""))
        assertEquals(1,csv(emptyList()).trim().lines().size)
        for(name in lines[0].split(',')) assertFalse("no personal field: $name",Regex("serial|android_id|address|account|title|mac").containsMatchIn(name))
    }

    @Test fun speedUpIsOnlyGivenBetweenTwoVerifiedRunsOfTheSameWork() {
        fun r(backend:BackendId,median:Float?,status:Status=Status.EXECUTION_VERIFIED,size:Int=64,threads:Int=1)=
            AccelRecord(1,backend,Workload.NETWORK,size,Precision.FP32,threads,status,medianMs=median)
        val all=listOf(r(BackendId.CPU_OPTIMIZED_ARM32,12f),r(BackendId.CPU_OPTIMIZED_ARM32,8f,threads=4),r(BackendId.CPU_OPTIMIZED_ARM32,1f,Status.INVALID_OUTPUT,threads=2))
        assertEquals(2f,speedup(r(BackendId.GPU,4f),all)!!,1e-3f)
        assertNull(speedup(r(BackendId.GPU,4f,Status.INVALID_OUTPUT),all))
        assertNull(speedup(r(BackendId.GPU,4f,size=128),all))
        assertNull(speedup(r(BackendId.GPU,null),all))
    }

    @Test fun theStoreKeepsTheLastMeasureOfEachCombinationAndTheDiscovery() {
        val file=File.createTempFile("accel",".json").also {it.delete()}
        val store=AccelStore(file,limit=3)
        val job=AccelJob(BackendId.GPU,Workload.NETWORK,64,Precision.FP32,1)
        store.put(job.record(Status.UNAVAILABLE,"a"));store.put(job.record(Status.CANCELLED,"b"))
        assertEquals(1,store.all().size)
        for(size in listOf(128,256)) store.put(job.copy(size=size).record(Status.NOT_TESTED))
        store.put(job.copy(backend=BackendId.CPU_REFERENCE).record(Status.NOT_TESTED))
        assertEquals("bounded, the oldest goes first",3,store.all().size)
        store.put(listOf(Fact("GPU","Renderer","Mali","OpenGL ES")))
        val again=AccelStore(file,limit=3)
        assertEquals(store.all(),again.all());assertEquals("Mali",again.discovered().single().value)
        assertEquals("nova-accel",JSONObject(again.json()).getString("format"))
        file.writeText("not json")
        assertTrue(AccelStore(file).all().isEmpty())
        again.clear();assertFalse(file.exists())
    }

    @Test fun comparingAsksEveryEngineOnceAndTheOptimizedCpuByThreads() {
        val jobs=comparisonJobs(Workload.NETWORK,64,Precision.FP32,4)
        assertEquals(listOf(1,2,4),jobs.filter {it.backend==BackendId.CPU_OPTIMIZED_ARM32}.map {it.threads})
        assertEquals(BackendId.entries.toSet(),jobs.map {it.backend}.toSet());assertEquals(7,jobs.size)
        assertEquals(listOf(1,2),comparisonJobs(Workload.NETWORK,64,Precision.FP32,2).filter {it.backend==BackendId.CPU_OPTIMIZED_ARM32}.map {it.threads})
        assertEquals(jobs,AccelJob.list(AccelJob.text(jobs)))
    }
}
