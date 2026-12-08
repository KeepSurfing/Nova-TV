package dev.plume.accel

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal const val MSG_DEPTH=1
internal const val MSG_DEPTH_MAP=2
internal const val DEPTH_RGB="rgb"
internal const val DEPTH_MAP="map"
internal const val DEPTH_ASSET="depth/${DepthModel.FILE}"
/** Less than this available and the model is not loaded: the card stays as it is. */
internal const val DEPTH_FLOOR_MB=350

/** True in a build that carries both the runtime and the model. */
internal fun depthPacked(context:Context):Boolean =
    depthRuntime()!=null && runCatching {context.assets.list("depth")?.contains(DepthModel.FILE)==true}.getOrDefault(false)

/** The model's answer as bytes, higher is nearer, relative to this picture only. */
internal fun depthBytes(values:FloatArray):ByteArray {
    val gray=depthGray(values)
    return ByteArray(gray.size) {(gray[it] and 255).toByte()}
}

/**
 * The depth of one card picture at a time, in a process of its own, ":depth". It is bound by Home only while NOVA is in
 * front and has a picture to part; when Home lets go the process ends, with the model's memory and anything its native
 * code did. It receives 256 × 256 pixels and answers 256 × 256 bytes: no title, address or identifier. Not exported;
 * nothing is downloaded; the CPU alone computes.
 */
class NovaDepthService:Service() {
    private lateinit var thread:HandlerThread
    private lateinit var work:Handler
    private var session:DepthSession?=null
    private val input=ByteBuffer.allocateDirect(DepthModel.SIZE*DepthModel.SIZE*3*4).order(ByteOrder.nativeOrder())
    private val output=ByteBuffer.allocateDirect(DepthModel.SIZE*DepthModel.SIZE*4).order(ByteOrder.nativeOrder())

    private val incoming=Messenger(Handler(Looper.getMainLooper()) {message->
        val reply=message.replyTo
        val rgb=message.data.getByteArray(DEPTH_RGB)
        if(message.what==MSG_DEPTH && reply!=null && rgb!=null) work.post {
            val map=try {compute(rgb)} catch(e:Throwable) {Log.w("novadepth",e.javaClass.simpleName);null}
            runCatching {reply.send(Message.obtain(null,MSG_DEPTH_MAP).apply {data=Bundle().apply {putByteArray(DEPTH_MAP,map)}})}
        }
        true
    })

    private fun open():DepthSession? {
        if(SystemMemoryGuard(this,{false},DEPTH_FLOOR_MB).refusal()!=null) return null
        val runtime=depthRuntime() ?: return null
        val model=ByteBuffer.allocateDirect(DepthModel.BYTES.toInt()).order(ByteOrder.nativeOrder())
        assets.open(DEPTH_ASSET).use {source->
            val buffer=ByteArray(1 shl 16)
            while(true) {val n=source.read(buffer);if(n<0) break;model.put(buffer,0,n)}
        }
        if(model.hasRemaining()) return null
        model.rewind()
        return runtime.open(model,DepthSetup(1,true,null))
    }

    private fun compute(rgb:ByteArray):ByteArray? {
        if(rgb.size!=DepthModel.SIZE*DepthModel.SIZE*3) return null
        val engine=session ?: open()?.also {session=it} ?: return null
        input.rewind()
        val floats=input.asFloatBuffer()
        for(i in rgb.indices) floats.put(i,(rgb[i].toInt() and 255)/255f)
        output.rewind()
        engine.invoke(input,output)
        output.rewind()
        val values=FloatArray(DepthModel.SIZE*DepthModel.SIZE)
        output.asFloatBuffer().get(values)
        return depthBytes(values)
    }

    override fun onCreate() {
        super.onCreate()
        thread=HandlerThread("nova-depth").also {it.start()}
        work=Handler(thread.looper)
    }

    override fun onBind(intent:Intent?):IBinder=incoming.binder

    override fun onDestroy() {
        super.onDestroy()
        val own=runCatching {java.io.File("/proc/self/cmdline").readText().trim('\u0000',' ').endsWith(":depth")}.getOrDefault(false)
        if(own) android.os.Process.killProcess(android.os.Process.myPid())
    }
}
