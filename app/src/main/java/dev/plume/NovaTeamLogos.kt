package dev.plume

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Team marks supplied by the scoreboard, read from the disk cache first. [mayFetch] gates the network. */
internal class NovaTeamLogos(private val source:SportsSource,private val mayFetch:()->Boolean) {
    private val main=Handler(Looper.getMainLooper())
    private val images=ThreadPoolExecutor(2,2,0,TimeUnit.SECONDS,ArrayBlockingQueue(100))
    private val bitmaps=object:LruCache<String,Bitmap>(4 shl 20) { override fun sizeOf(key:String,value:Bitmap)=value.byteCount }
    private val waiters=mutableMapOf<String,MutableList<(Bitmap)->Unit>>()
    private val signals=mutableListOf<CancellationSignal>()

    fun load(url:String,size:Int,apply:(Bitmap)->Unit) {
        if(!allowedLogo(url)) return
        val target=if(size<=128) 128 else 256
        val key="$url/$target"
        bitmaps.get(key)?.let {apply(it);return}
        waiters[key]?.let {it+=apply;return}
        waiters[key]=mutableListOf(apply)
        val signal=CancellationSignal();signals+=signal
        val network=mayFetch()
        fun decode(bytes:ByteArray):Bitmap? {
            val opt=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,opt)
            if(opt.outWidth !in 1..4096 || opt.outHeight !in 1..4096) return null
            opt.inJustDecodeBounds=false
            while(maxOf(opt.outWidth,opt.outHeight)/opt.inSampleSize.coerceAtLeast(1)>target*2)
                opt.inSampleSize=opt.inSampleSize.coerceAtLeast(1)*2
            return BitmapFactory.decodeByteArray(bytes,0,bytes.size,opt)
        }
        try { images.execute {
            val old=source.read(url)
            val data=if(network && (old==null || System.currentTimeMillis()-old.saved>30L*86400000))
                runCatching {source.fetch(url,old,signal) {require(decode(it)!=null)}}.getOrNull() ?: old else old
            val bitmap=if(!signal.isCanceled) data?.let {decode(it.bytes)} else null
            main.post {
                signals.remove(signal)
                if(!signal.isCanceled) {
                    val listeners=waiters.remove(key)
                    if(bitmap!=null) {bitmaps.put(key,bitmap);listeners?.forEach {it(bitmap)}}
                }
            }
        } } catch(_:RejectedExecutionException) {signals.remove(signal);waiters.remove(key)}
    }
    /** Pending requests are dropped: a page shown again asks for its marks again. */
    fun stop() {signals.forEach {it.cancel()};signals.clear();waiters.clear();images.queue.clear()}
    val bytes get()=bitmaps.size().toLong()
    fun trim() {bitmaps.evictAll()}
    fun close() {stop();images.shutdownNow();bitmaps.evictAll()}
}
