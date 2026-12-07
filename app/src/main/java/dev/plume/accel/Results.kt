package dev.plume.accel

import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

internal enum class Status {
    NOT_TESTED,UNAVAILABLE,UNSUPPORTED,COMPILATION_FAILED,EXECUTION_FAILED,INVALID_OUTPUT,PARTIAL_DELEGATION,
    EXECUTION_VERIFIED,ABORTED_MEMORY_PRESSURE,CANCELLED,
    /** A model runtime ran, but did not say whether the driver asked for computed any of it. */
    DELEGATION_UNKNOWN
}

internal enum class Precision { FP32, FP16, INT8 }

/** The language of the messages a run writes: set from the request, in the process that runs it. */
@Volatile internal var accelFrench=true
internal fun say(fr:String,en:String)=if(accelFrench) fr else en

/** The execution paths, each measured on its own: none ever stands in for another. */
internal enum class BackendId(val fr:String,val en:String,val device:String?=null) {
    CPU_REFERENCE("CPU de référence","Reference CPU"),
    CPU_OPTIMIZED_ARM32("CPU optimisé","Optimized CPU"),
    GPU("GPU","GPU"),
    NNAPI_MDLA("MediaTek MDLA","MediaTek MDLA","mdla"),
    NNAPI_NEURON("MediaTek Neuron","MediaTek Neuron","neuron");
}

internal enum class Workload(val key:String) {
    OPERATORS("operators"),CONVOLUTION("convolution"),NETWORK("network"),DEPTH("depth");
    /** The synthetic graph of the workload; the depth model is a file, run by its own runtime. */
    fun graph(size:Int):Graph {
        require(this!=DEPTH)
        return if(this==CONVOLUTION) SyntheticModels.convolution(size) else SyntheticModels.network(size)
    }
}

/** Largest error against the FP32 reference that counts as a correct answer, relative to the reference's span. */
internal fun tolerance(precision:Precision):Float=when(precision) {
    Precision.FP32->1e-3f
    // Half floats carry about three decimal digits; errors add up through the layers.
    Precision.FP16->2e-2f
    // Eight bits: a few steps of the output scale, plus what the calibration loses.
    Precision.INT8->6e-2f
}

/** How far an answer is from the reference. Relative figures are divided by the span of the reference. */
internal class Accuracy(val maxAbs:Float,val meanAbs:Float,val rmse:Float,val span:Float,val notNumbers:Int) {
    val relativeMax:Float get()=maxAbs/span
    val relativeRmse:Float get()=rmse/span
    /** The mean error is what is judged for the integer paths: a single saturated value is not a broken backend. */
    fun accepted(precision:Precision):Boolean=notNumbers==0 && (if(precision==Precision.INT8) relativeRmse else relativeMax)<=tolerance(precision)

    companion object {
        fun of(answer:FloatArray,reference:FloatArray):Accuracy {
            require(answer.size==reference.size && reference.isNotEmpty())
            var max=0f;var sum=0.0;var square=0.0;var bad=0
            var low=Float.MAX_VALUE;var high=-Float.MAX_VALUE
            for(i in reference.indices) {
                val r=reference[i];low=minOf(low,r);high=maxOf(high,r)
                val v=answer[i]
                if(v.isNaN() || v.isInfinite()) {bad++;continue}
                val d=abs(v-r);max=maxOf(max,d);sum+=d;square+=d.toDouble()*d
            }
            val n=reference.size
            return Accuracy(max,(sum/n).toFloat(),sqrt(square/n).toFloat(),maxOf(high-low,1e-6f),bad)
        }
    }
}

/** Latencies of the timed runs, in milliseconds. A 99th percentile is only given with a hundred samples or more. */
internal class Latency(val samples:Int,val median:Float,val p95:Float,val max:Float,val p99:Float?) {
    companion object {
        fun of(ms:FloatArray):Latency? {
            if(ms.isEmpty()) return null
            val sorted=ms.copyOf().also {it.sort()}
            val n=sorted.size
            // Nearest rank: the value below which at least q of the samples fall.
            fun at(q:Double)=sorted[(ceil(q*n).toInt()-1).coerceIn(0,n-1)]
            val median=if(n%2==1) sorted[n/2] else (sorted[n/2-1]+sorted[n/2])/2f
            return Latency(n,median,at(.95),sorted[n-1],if(n>=100) at(.99) else null)
        }
    }
}

/**
 * One measurement. A figure that could not be read stays null and is shown as absent: nothing is estimated.
 * The build fingerprint names the firmware, the same on every television that runs it; there is no serial number,
 * Android identifier, address, account or title here.
 */
internal data class AccelRecord(
    val at:Long,
    val backend:BackendId,
    val workload:Workload,
    val size:Int,
    val precision:Precision,
    val threads:Int,
    val status:Status,
    /** What happened, in words: the error code, the unsupported operations, the reason. */
    val detail:String="",
    val model:String="",
    val fingerprint:String="",
    val appVersion:String="",
    val commit:String="",
    val abi:String="",
    val runtime:String="",
    val accelerator:String?=null,
    val driver:String?=null,
    val delegation:String="",
    val limits:String="",
    val warmups:Int=0,
    val samples:Int=0,
    val initMs:Float?=null,
    val compileMs:Float?=null,
    val coldMs:Float?=null,
    val medianMs:Float?=null,
    val p95Ms:Float?=null,
    val maxMs:Float?=null,
    /** The median of the computation alone, without the transfer of inputs and outputs, when a backend separates them. */
    val computeMs:Float?=null,
    /** Time the NNAPI driver itself says it spent on the hardware. Its claim, not a proof. */
    val driverHardwareMs:Float?=null,
    val errorMax:Float?=null,
    val errorRmse:Float?=null,
    val tolerance:Float?=null,
    val pssBeforeKb:Int?=null,
    val pssAfterKb:Int?=null,
    val pssReleasedKb:Int?=null,
    val peakRssKb:Int?=null,
    val graphicsKb:Int?=null,
    val nativeKb:Int?=null,
    /** Processor time of the benchmark process over the wall time of the timed runs: 1.0 is one core kept busy. */
    val cpuCores:Float?=null,
    val thermalBefore:String?=null,
    val thermalAfter:String?=null,
    val uptimeMs:Long?=null,
    val availableMb:Int?=null,
    val load:String?=null,
    val display:String?=null,
    val launcher:String?=null,
    /** Frames NOVA itself drew past their budget while the benchmark ran. */
    val uiFrames:Int?=null,
    val uiSlow:Int?=null,
) {
    /** What makes two measurements comparable, and a new one replace an old one. */
    val key:String get()="${backend.name}/${workload.key}/$size/${precision.name}/$threads"

    fun fields():List<Pair<String,Any?>> =listOf(
        "at" to at,"backend" to backend.name,"workload" to workload.key,"input" to size,"precision" to precision.name,"threads" to threads,
        "status" to status.name,"detail" to detail,"model" to model,"build_fingerprint" to fingerprint,"app_version" to appVersion,
        "git_commit" to commit,"abi" to abi,"runtime" to runtime,"accelerator" to accelerator,"driver_version" to driver,
        "delegation" to delegation,"evidence_limits" to limits,"warmups" to warmups,"samples" to samples,"init_ms" to initMs,
        "compile_ms" to compileMs,"cold_ms" to coldMs,"median_ms" to medianMs,"p95_ms" to p95Ms,"max_ms" to maxMs,
        "compute_median_ms" to computeMs,"driver_hardware_ms" to driverHardwareMs,"error_max" to errorMax,"error_rmse" to errorRmse,
        "tolerance_relative" to tolerance,"pss_before_kb" to pssBeforeKb,"pss_after_kb" to pssAfterKb,"pss_released_kb" to pssReleasedKb,
        "peak_rss_kb" to peakRssKb,"graphics_kb" to graphicsKb,"native_heap_kb" to nativeKb,"cpu_cores" to cpuCores,
        "thermal_before" to thermalBefore,"thermal_after" to thermalAfter,"uptime_ms" to uptimeMs,"available_mb" to availableMb,
        "load" to load,"display" to display,"launcher" to launcher,"ui_frames" to uiFrames,"ui_slow_frames" to uiSlow,
    )

    fun json():JSONObject=JSONObject().also {o->for((k,v) in fields()) o.put(k,when(v) {null->JSONObject.NULL;is Float->if(v.isFinite()) v.toDouble() else JSONObject.NULL;else->v})}

    companion object {
        fun read(o:JSONObject):AccelRecord? = runCatching {
            fun text(k:String)=if(o.isNull(k)) null else o.getString(k)
            fun float(k:String)=if(o.isNull(k)) null else o.getDouble(k).toFloat()
            fun int(k:String)=if(o.isNull(k)) null else o.getInt(k)
            AccelRecord(o.getLong("at"),BackendId.valueOf(o.getString("backend")),Workload.entries.first {it.key==o.getString("workload")},
                o.getInt("input"),Precision.valueOf(o.getString("precision")),o.getInt("threads"),Status.valueOf(o.getString("status")),
                text("detail").orEmpty(),text("model").orEmpty(),text("build_fingerprint").orEmpty(),text("app_version").orEmpty(),
                text("git_commit").orEmpty(),text("abi").orEmpty(),text("runtime").orEmpty(),text("accelerator"),text("driver_version"),
                text("delegation").orEmpty(),text("evidence_limits").orEmpty(),int("warmups") ?: 0,int("samples") ?: 0,float("init_ms"),
                float("compile_ms"),float("cold_ms"),float("median_ms"),float("p95_ms"),float("max_ms"),float("compute_median_ms"),
                float("driver_hardware_ms"),float("error_max"),float("error_rmse"),float("tolerance_relative"),int("pss_before_kb"),
                int("pss_after_kb"),int("pss_released_kb"),int("peak_rss_kb"),int("graphics_kb"),int("native_heap_kb"),float("cpu_cores"),
                text("thermal_before"),text("thermal_after"),if(o.isNull("uptime_ms")) null else o.getLong("uptime_ms"),int("available_mb"),
                text("load"),text("display"),text("launcher"),int("ui_frames"),int("ui_slow_frames"))
        }.getOrNull()
    }
}

internal fun csv(records:List<AccelRecord>):String {
    val out=StringBuilder()
    val names=(records.firstOrNull() ?: AccelRecord(0,BackendId.CPU_REFERENCE,Workload.NETWORK,0,Precision.FP32,1,Status.NOT_TESTED)).fields().map {it.first}
    out.append(names.joinToString(",")).append('\n')
    for(r in records) out.append(r.fields().joinToString(",") {(_,v)->
        val text=when(v) {null->"";is Float->String.format(Locale.ROOT,"%.6g",v);else->v.toString()}
        if(text.any {it==',' || it=='"' || it=='\n' || it=='\r'}) "\""+text.replace("\"","\"\"")+"\"" else text
    }).append('\n')
    return out.toString()
}

/**
 * How much faster than the practical reference, the optimized CPU in its best verified run of the same work. Null when
 * either side was not verified: a failed run has no speed.
 */
internal fun speedup(record:AccelRecord,all:List<AccelRecord>):Float? {
    if(record.status!=Status.EXECUTION_VERIFIED) return null
    val base=all.filter {it.backend==BackendId.CPU_OPTIMIZED_ARM32 && it.status==Status.EXECUTION_VERIFIED &&
        it.workload==record.workload && it.size==record.size && it.precision==record.precision}.mapNotNull {it.medianMs}.minOrNull() ?: return null
    val mine=record.medianMs ?: return null
    return if(mine>0f) base/mine else null
}
