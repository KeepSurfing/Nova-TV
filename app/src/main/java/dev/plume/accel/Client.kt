package dev.plume.accel

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.view.FrameMetrics
import android.view.Window
import org.json.JSONObject
import java.io.File

/** How the client reaches the benchmark process: Android's binding, or a fake in the tests. */
internal interface AccelLink {
    /** False when the system refuses to start the process. */
    fun open(connection:ServiceConnection):Boolean
    fun close(connection:ServiceConnection)
    fun kill(pid:Int)
}

internal class SystemAccelLink(private val context:Context):AccelLink {
    override fun open(connection:ServiceConnection)=runCatching {
        context.bindService(Intent(context,NovaAccelService::class.java),connection,Context.BIND_AUTO_CREATE)
    }.getOrDefault(false)
    override fun close(connection:ServiceConnection) {runCatching {context.unbindService(connection)}}
    override fun kill(pid:Int) {if(pid>0 && pid!=android.os.Process.myPid()) android.os.Process.killProcess(pid)}
}

/** How long the process may take to answer, and a cancelled run to stop, before it is ended. */
internal const val accelConnectMs=8_000L
internal const val accelCancelMs=3_000L

/**
 * The lab's side of the benchmark process. It starts nothing by itself: [run] and [discover] are only called by the
 * buttons of the lab, and [release] ends the process when the lab is left or NOVA leaves the screen.
 */
internal class NovaAccel(
    val store:AccelStore,
    private val link:AccelLink,
    /** Counts the frames NOVA draws while a benchmark runs, when there is a window to listen to. */
    private val window:()->Window?,
    private val changed:()->Unit,
) {
    private val main=Handler(Looper.getMainLooper())
    private var connection:ServiceConnection?=null
    private var service:Messenger?=null
    private var pid=0
    private val queue=ArrayDeque<AccelJob>()
    private var current:AccelJob?=null
    private var discovering=false
    private var french=true
    private var display=""
    private var launcher=""
    private var listener:Window.OnFrameMetricsAvailableListener?=null
    private var listened:Window?=null
    private var frames=0
    private var slow=0

    val running:Boolean get()=current!=null || queue.isNotEmpty() || discovering
    /** True while the benchmark process is kept for this screen. */
    val loaded:Boolean get()=connection!=null
    var total=0
        private set
    var done=0
        private set
    /** What happened last, for the status line. */
    var note=""
        private set
    val job:AccelJob? get()=current

    private val replies=Messenger(Handler(Looper.getMainLooper()) {message->receive(message);true})

    fun run(jobs:List<AccelJob>,french:Boolean,display:String,launcher:String) {
        if(running || jobs.isEmpty()) return
        this.french=french;this.display=display;this.launcher=launcher
        accelFrench=french
        queue.clear();queue.addAll(jobs);total=jobs.size;done=0;note=""
        start()
        changed()
    }

    fun discover(french:Boolean) {
        if(running) return
        this.french=french;accelFrench=french;discovering=true;total=0;done=0;note=""
        start()
        changed()
    }

    private fun start() {
        if(service!=null) {request();return}
        if(connection!=null) return
        val fresh=object:ServiceConnection {
            override fun onServiceConnected(name:ComponentName?,binder:IBinder?) {
                if(connection!==this || binder==null) return
                main.removeCallbacks(connectTimeout)
                service=Messenger(binder)
                request()
            }
            override fun onServiceDisconnected(name:ComponentName?) {if(connection===this) died()}
            override fun onBindingDied(name:ComponentName?) {if(connection===this) died()}
        }
        connection=fresh
        if(!link.open(fresh)) {
            link.close(fresh);connection=null
            abandon(Status.UNAVAILABLE,say("Android a refusé de démarrer le processus d’essai.","Android refused to start the test process."))
            return
        }
        main.postDelayed(connectTimeout,accelConnectMs)
    }

    private val connectTimeout=Runnable {
        if(service==null && connection!=null) {
            unbind()
            abandon(Status.UNAVAILABLE,say("Le processus d’essai n’a pas répondu.","The test process did not answer."))
        }
    }

    private fun request() {
        val target=service ?: return
        val message=Message.obtain(null,if(discovering) MSG_DISCOVER else MSG_RUN)
        message.replyTo=replies
        message.data=Bundle().apply {
            putBoolean("french",french);putString("display",display);putString("launcher",launcher)
            putString(ACCEL_DATA,AccelJob.text(queue.toList()))
        }
        try {target.send(message)} catch(e:android.os.RemoteException) {died()}
    }

    internal fun receive(message:Message) {
        if(connection==null) return
        val data=message.data
        when(message.what) {
            MSG_HELLO->pid=data.getInt("pid")
            MSG_STARTED->{
                current=AccelJob.read(JSONObject(data.getString(ACCEL_DATA,"{}")))
                queue.removeFirstOrNull()
                listen()
                changed()
            }
            MSG_RECORD->{
                var record=AccelRecord.read(JSONObject(data.getString(ACCEL_DATA,"{}"))) ?: return
                if(current?.key==record.key) {
                    if(listener!=null) record=record.copy(uiFrames=frames,uiSlow=slow)
                    unlisten();current=null
                } else queue.removeFirstOrNull()
                store.put(record);done++
                changed()
            }
            MSG_FACTS->store.put(factsFrom(data.getString(ACCEL_DATA,"[]")))
            MSG_DONE->{
                discovering=false;current=null;queue.clear();main.removeCallbacks(cancelTimeout);unlisten()
                note=say("Terminé. Le processus d’essai reste chargé jusqu’à « Libérer » ou la sortie de cet écran.",
                    "Done. The test process stays loaded until \"Release\" or until this screen is left.")
                changed()
            }
        }
    }

    /** The process is gone while it was working: the job it held failed, the following ones start in a new process. */
    private fun died() {
        val lost=current
        main.removeCallbacks(connectTimeout);unlisten();unbind()
        if(lost!=null) {
            store.put(lost.record(Status.EXECUTION_FAILED,say("Le processus d’essai s’est arrêté (plantage natif, pilote ou mémoire). NOVA continue.",
                "The test process stopped (native crash, driver or memory). NOVA goes on.")))
            current=null;done++
            if(queue.isNotEmpty()) start() else note=say("Le processus d’essai s’est arrêté.","The test process stopped.")
        } else if(running) abandon(Status.EXECUTION_FAILED,say("Le processus d’essai s’est arrêté.","The test process stopped."))
        changed()
    }

    private fun abandon(status:Status,why:String) {
        for(job in listOfNotNull(current)+queue) store.put(job.record(status,why))
        queue.clear();current=null;discovering=false;note=why;unlisten()
        changed()
    }

    fun cancel() {
        if(!running) return
        val target=service
        if(target==null) {release();return}
        runCatching {target.send(Message.obtain(null,MSG_CANCEL))}
        note=say("Annulation demandée : un calcul déjà dans un pilote finit d’abord.","Cancellation asked: a computation already inside a driver ends first.")
        main.removeCallbacks(cancelTimeout);main.postDelayed(cancelTimeout,accelCancelMs)
        changed()
    }

    /** A driver that does not give the hand back is ended with its process. */
    private val cancelTimeout=Runnable {if(running) release()}

    /** Ends the benchmark process: every runtime, driver and graphics allocation of the lab goes with it. */
    fun release() {
        main.removeCallbacks(connectTimeout);main.removeCallbacks(cancelTimeout)
        val busy=running
        for(job in listOfNotNull(current)+queue) store.put(job.record(Status.CANCELLED))
        queue.clear();current=null;discovering=false;unlisten()
        val had=connection!=null
        unbind(busy)
        if(had) {note=say("Ressources libérées : le processus d’essai est arrêté.","Resources released: the test process is stopped.");changed()}
    }

    private fun unbind(end:Boolean=false) {
        val old=connection
        connection=null;service=null
        old?.let(link::close)
        if(end) link.kill(pid)
        pid=0
    }

    private fun listen() {
        unlisten()
        val target=window() ?: return
        frames=0;slow=0
        listened=target
        listener=Window.OnFrameMetricsAvailableListener {_,metrics,_->
            frames++;if(metrics.getMetric(FrameMetrics.TOTAL_DURATION)>16_700_000L) slow++
        }.also {runCatching {target.addOnFrameMetricsAvailableListener(it,main)}}
    }
    private fun unlisten() {
        val l=listener ?: return
        runCatching {listened?.removeOnFrameMetricsAvailableListener(l)}
        listener=null;listened=null
    }

    /** Writes the results as JSON and CSV in NOVA's own folder; null when they could not be written. */
    fun export(directory:File?):Pair<File,File>? = runCatching {
        val folder=requireNotNull(directory)
        val json=folder.resolve("nova-accel-results.json").also {it.writeText(store.json())}
        val csv=folder.resolve("nova-accel-results.csv").also {it.writeText(store.csvText())}
        json to csv
    }.getOrNull()
}
