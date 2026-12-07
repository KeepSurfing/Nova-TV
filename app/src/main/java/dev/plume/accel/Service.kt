package dev.plume.accel

import android.app.ActivityManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.SystemClock
import dev.plume.BuildConfig
import org.json.JSONArray
import org.json.JSONObject

internal const val MSG_RUN=1
internal const val MSG_DISCOVER=2
internal const val MSG_CANCEL=3
internal const val MSG_HELLO=10
internal const val MSG_STARTED=11
internal const val MSG_RECORD=12
internal const val MSG_FACTS=13
internal const val MSG_DONE=14
internal const val ACCEL_DATA="data"

/** One measurement asked for. */
internal data class AccelJob(val backend:BackendId,val workload:Workload,val size:Int,val precision:Precision,val threads:Int) {
    val key:String get()="${backend.name}/${workload.key}/$size/${precision.name}/$threads"
    fun json()=JSONObject().put("backend",backend.name).put("workload",workload.key).put("size",size).put("precision",precision.name).put("threads",threads)
    fun record(status:Status,detail:String="")=AccelRecord(System.currentTimeMillis(),backend,workload,size,precision,threads,status,detail)
    companion object {
        fun read(o:JSONObject)=AccelJob(BackendId.valueOf(o.getString("backend")),Workload.entries.first {it.key==o.getString("workload")},
            o.getInt("size"),Precision.valueOf(o.getString("precision")),o.getInt("threads"))
        fun list(text:String)=JSONArray(text).let {a->List(a.length()) {read(a.getJSONObject(it))}}
        fun text(jobs:List<AccelJob>)=JSONArray(jobs.map {it.json()}).toString()
    }
}

/**
 * The engines the lab compares for one workload and precision, each on its own, the optimized CPU with one, two and four
 * threads. A backend that cannot take the precision still gets its line, with the status that says so.
 */
internal fun comparisonJobs(workload:Workload,size:Int,precision:Precision,cores:Int):List<AccelJob> {
    val threads=listOf(1,2,4).filter {it<=maxOf(cores,1)}
    return BackendId.entries.flatMap {backend->
        (if(backend==BackendId.CPU_OPTIMIZED_ARM32) threads else listOf(1)).map {AccelJob(backend,workload,size,precision,it)}
    }
}

internal fun factsJson(facts:List<Fact>)=JSONArray(facts.map {JSONObject().put("g",it.group).put("n",it.name).put("v",it.value).put("s",it.source)}).toString()
internal fun factsFrom(text:String)=JSONArray(text).let {a->List(a.length()) {i->a.getJSONObject(i).let {Fact(it.getString("g"),it.getString("n"),it.getString("v"),it.getString("s"))}}}

/**
 * The benchmark's own process, ":accel". It exists only while the lab asks for it: bound by the lab's screen, one run
 * at a time on one thread, and the process ends when the screen lets go. A crash in a driver or in native code takes
 * this process and not the launcher. Not exported; no work of its own; nothing is downloaded.
 */
class NovaAccelService:Service() {
    private lateinit var thread:HandlerThread
    private lateinit var work:Handler
    @Volatile private var cancelled=false
    @Volatile private var pressed=false

    private val incoming=Messenger(Handler(Looper.getMainLooper()) {message->handle(message);true})

    private fun handle(message:Message) {
        val reply=message.replyTo
        val data=message.data
        when(message.what) {
            MSG_CANCEL->cancelled=true
            MSG_RUN,MSG_DISCOVER->{
                if(reply==null) return
                cancelled=false
                accelFrench=data.getBoolean("french",true)
                val what=message.what
                val copy=Bundle(data)
                send(reply,MSG_HELLO,Bundle().apply {putInt("pid",android.os.Process.myPid())})
                work.post {if(what==MSG_RUN) run(reply,copy) else discover(reply)}
            }
        }
    }

    private fun send(to:Messenger,what:Int,data:Bundle) {
        runCatching {to.send(Message.obtain(null,what).apply {this.data=data})}
    }

    private fun discover(reply:Messenger) {
        val facts=try {runtimeFacts()} catch(e:Throwable) {listOf(Fact("NNAPI",say("Découverte","Discovery"),e.javaClass.simpleName+" "+e.message.orEmpty(),"NOVA"))}
        send(reply,MSG_FACTS,Bundle().apply {putString(ACCEL_DATA,factsJson(facts))})
        send(reply,MSG_DONE,Bundle())
    }

    private fun run(reply:Messenger,data:Bundle) {
        val meter=ProcessMeter(this)
        val runner=BenchmarkRunner(meter,SystemMemoryGuard(this,{pressed}),{cancelled})
        for(job in AccelJob.list(data.getString(ACCEL_DATA,"[]"))) {
            if(cancelled) {send(reply,MSG_RECORD,Bundle().apply {putString(ACCEL_DATA,job.record(Status.CANCELLED).json().toString())});continue}
            send(reply,MSG_STARTED,Bundle().apply {putString(ACCEL_DATA,job.json().toString())})
            val memory=ActivityManager.MemoryInfo().also {getSystemService(ActivityManager::class.java).getMemoryInfo(it)}
            val base=job.record(Status.NOT_TESTED).copy(fingerprint=Build.FINGERPRINT,appVersion=BuildConfig.VERSION_NAME,commit=BuildConfig.GIT_COMMIT,
                abi=(if(android.os.Process.is64Bit()) Build.SUPPORTED_64_BIT_ABIS else Build.SUPPORTED_32_BIT_ABIS).firstOrNull().orEmpty(),
                uptimeMs=SystemClock.elapsedRealtime(),availableMb=(memory.availMem shr 20).toInt(),load=systemLoad(),
                display=data.getString("display"),launcher=data.getString("launcher"))
            var record=try {
                    if(job.workload==Workload.DEPTH) DepthBench(DepthModel.folder(getExternalFilesDir(null)),depthRuntime()).run(runner,job,base)
                    else runner.run(backendFor(job.backend),job.workload,job.size,job.precision,job.threads,base)
                }
                catch(e:Throwable) {base.copy(status=Status.EXECUTION_FAILED,detail=e.javaClass.simpleName+" "+e.message.orEmpty())}
            record=record.copy(pssReleasedKb=runCatching {meter.memory().pssKb}.getOrNull())
            send(reply,MSG_RECORD,Bundle().apply {putString(ACCEL_DATA,record.json().toString())})
        }
        send(reply,MSG_DONE,Bundle())
    }

    override fun onCreate() {
        super.onCreate()
        thread=HandlerThread("nova-accel").also {it.start()}
        work=Handler(thread.looper)
    }

    override fun onBind(intent:Intent?):IBinder=incoming.binder

    override fun onTrimMemory(level:Int) {
        super.onTrimMemory(level)
        // UI_HIDDEN says nothing of the memory: only the levels beyond it do.
        if(level!=TRIM_MEMORY_UI_HIDDEN && level>=TRIM_MEMORY_RUNNING_LOW) pressed=true
    }

    override fun onLowMemory() {super.onLowMemory();pressed=true}

    /** Nothing of a benchmark outlives the lab: the process goes, with its driver and graphics allocations. */
    override fun onDestroy() {
        cancelled=true
        super.onDestroy()
        if(isOwnProcess()) android.os.Process.killProcess(android.os.Process.myPid())
    }

    private fun isOwnProcess()=runCatching {
        java.io.File("/proc/self/cmdline").readText().trim('\u0000',' ').endsWith(":accel")
    }.getOrDefault(false)
}
