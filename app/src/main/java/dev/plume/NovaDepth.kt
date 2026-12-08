package dev.plume

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.util.LruCache
import dev.plume.accel.*
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/** The household's switch, on by default in a build that carries the model. */
internal const val RELIEF_PREF="card_depth"
/** Depth maps kept on disk, 64 KiB each. */
private const val MAPS_KEPT=64
private const val ANSWER_WAIT_MS=20_000L
/** The model's process is let go this long after its last answer. */
private const val ENGINE_IDLE_MS=15_000L

/** Computes the depth of a 256 × 256 picture. Answers on the main thread, null when it could not. */
internal interface DepthEngine {
    fun compute(rgb:ByteArray,done:(ByteArray?)->Unit)
    fun close()
}

/** The ":depth" process, bound while there is something to compute. One picture at a time, in the order asked. */
internal class ServiceDepthEngine(private val context:Context):DepthEngine {
    private class Job(val rgb:ByteArray,val done:(ByteArray?)->Unit)
    private val main=Handler(Looper.getMainLooper())
    private val queue=ArrayDeque<Job>()
    private var remote:Messenger?=null
    private var bound=false
    private var busy=false
    /** After three failures in a row (died, silent or unable to compute) nothing is asked before NOVA starts again. */
    private var failures=0
    private val idle=Runnable {close()}
    private val late=Runnable {broken()}
    private val answers=Messenger(Handler(Looper.getMainLooper()) {message->
        if(message.what==MSG_DEPTH_MAP && busy) {
            busy=false;main.removeCallbacks(late)
            val map=message.data.getByteArray(DEPTH_MAP)
            failures=if(map==null) failures+1 else 0
            queue.removeFirstOrNull()?.done?.invoke(map)
            if(failures>=3) close() else pump()
        }
        true
    })
    private val connection=object:ServiceConnection {
        override fun onServiceConnected(name:ComponentName?,binder:IBinder?) {
            if(binder==null) {broken();return}
            remote=Messenger(binder);pump()
        }
        override fun onServiceDisconnected(name:ComponentName?) {broken()}
    }

    override fun compute(rgb:ByteArray,done:(ByteArray?)->Unit) {
        if(failures>=3) {done(null);return}
        main.removeCallbacks(idle)
        queue.addLast(Job(rgb,done))
        pump()
    }

    private fun pump() {
        if(busy) return
        val job=queue.firstOrNull() ?: run {main.removeCallbacks(idle);if(bound) main.postDelayed(idle,ENGINE_IDLE_MS);return}
        val to=remote
        if(to==null) {
            if(!bound) {
                bound=runCatching {context.bindService(Intent(context,NovaDepthService::class.java),connection,Context.BIND_AUTO_CREATE)}.getOrDefault(false)
                if(bound) main.postDelayed(late,ANSWER_WAIT_MS) else broken()
            }
            return
        }
        main.removeCallbacks(late)
        busy=true
        val sent=runCatching {to.send(Message.obtain(null,MSG_DEPTH).apply {replyTo=answers;data=Bundle().apply {putByteArray(DEPTH_RGB,job.rgb)}})}.isSuccess
        if(sent) main.postDelayed(late,ANSWER_WAIT_MS) else broken()
    }

    private fun broken() {failures++;close()}


    override fun close() {
        main.removeCallbacks(idle);main.removeCallbacks(late)
        if(bound) runCatching {context.unbindService(connection)}
        bound=false;busy=false;remote=null
        val waiting=queue.toList();queue.clear()
        waiting.forEach {it.done(null)}
    }
}

/**
 * Parts card pictures into planes. A depth map is computed once for a picture and kept in the cache, under a name made
 * from its pixels and the model: no title or address. The planes of the last few cards stay in memory.
 */
internal class NovaDepth(private val context:Context) {
    private val packed by lazy {depthPacked(context)}
    private var forced:Boolean?=null
    /** Whether this build can part pictures. A test may say otherwise. */
    var offered:Boolean
        get()=forced ?: packed
        set(value) {forced=value}
    var engine:DepthEngine=ServiceDepthEngine(context)
    private val folder=File(context.cacheDir,"nova-depth-v1")
    private val thread=lazy {Executors.newSingleThreadExecutor()}
    /** Where pixels are worked and files are read. */
    var worker:(Runnable)->Unit={try {thread.value.execute(it)} catch(_:RejectedExecutionException) {}}
    private val main=Handler(Looper.getMainLooper())
    private val planes=object:LruCache<String,DepthPlanes>(3) {}
    val bytes get()=planes.snapshot().values.sumOf {it.bytes.toLong()}
    /** Grows when what was asked is no longer wanted: late answers are then dropped. */
    private var generation=0
    /** Who waits for a picture the model has not answered yet: it is asked once. Main thread only. */
    private val waiting=mutableMapOf<String,MutableList<(ByteArray?)->Unit>>()

    private fun key(rgb:ByteArray)=MessageDigest.getInstance("SHA-256").run {
        update(DepthModel.NAME.toByteArray());update(rgb);digest().joinToString("") {"%02x".format(it)}
    }
    private fun back(of:Int,action:()->Unit) {
        if(Looper.myLooper()==Looper.getMainLooper()) {if(of==generation) action()}
        else main.post {if(of==generation) action()}
    }
    private fun stored(name:String):ByteArray? = runCatching {
        File(folder,name).takeIf {it.length()==(DepthModel.SIZE*DepthModel.SIZE).toLong()}?.let {file->
            file.setLastModified(System.currentTimeMillis());file.readBytes()
        }
    }.getOrNull()
    private fun keep(name:String,map:ByteArray) {
        runCatching {
            folder.mkdirs()
            val part=File(folder,"$name.part");part.writeBytes(map);part.renameTo(File(folder,name))
            folder.listFiles()?.sortedByDescending {it.lastModified()}?.drop(MAPS_KEPT)?.forEach {it.delete()}
        }
    }

    /** The map of [rgb], from the cache or the model. */
    private fun map(of:Int,rgb:ByteArray,name:String,done:(ByteArray?)->Unit) {
        worker {
            val kept=stored(name)
            if(kept!=null) done(kept)
            else back(of) {
                val others=waiting[name]
                if(others!=null) others+=done else {
                    waiting[name]=mutableListOf(done)
                    engine.compute(rgb) {answer->
                        val all=waiting.remove(name).orEmpty()
                        if(answer==null) all.forEach {it(null)} else worker {keep(name,answer);all.forEach {it(answer)}}
                    }
                }
            }
        }
    }

    /** The planes of the part of [source] a view [viewWidth]×[viewHeight] shows. [done] runs on the main thread. */
    fun planes(source:Bitmap,viewWidth:Int,viewHeight:Int,done:(DepthPlanes?)->Unit) {
        val of=generation
        if(viewWidth<=0 || viewHeight<=0) {done(null);return}
        worker {
            val crop=cardCrop(source,viewWidth,viewHeight)
            val rgb=depthRgb(source,crop)
            val name=key(rgb)
            val memory="$name/${crop.width()}"
            val ready=planes.get(memory)
            if(ready!=null) back(of) {done(ready)}
            else map(of,rgb,name) {found->
                if(found==null) back(of) {done(null)} else worker {
                    val made=depthPlanes(source,crop,found)
                    back(of) {if(made!=null) planes.put(memory,made);done(made)}
                }
            }
        }
    }

    /** Computes and keeps the map of a picture that is likely to be focused next. */
    fun prepare(source:Bitmap,viewWidth:Int,viewHeight:Int) {
        val of=generation
        if(viewWidth<=0 || viewHeight<=0) return
        worker {
            val rgb=depthRgb(source,cardCrop(source,viewWidth,viewHeight))
            val name=key(rgb)
            if(!File(folder,name).exists()) map(of,rgb,name) {}
        }
    }

    /** NOVA leaves the screen, or memory is wanted: the model's process ends and the planes are given back. */
    fun release() {generation++;engine.close();waiting.clear();planes.evictAll()}
    /** The maps on disk go too. */
    fun clear() {release();worker {folder.listFiles()?.forEach {it.delete()}}}
    fun close() {release();if(thread.isInitialized()) thread.value.shutdown()}
}
