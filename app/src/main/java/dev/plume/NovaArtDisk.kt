package dev.plume

import android.util.AtomicFile
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

/** Private compressed HTTPS artwork. Keys never contain titles, packages or source URLs on disk. */
internal class NovaArtDisk(private val directory:File,private val maxAge:Long=86400000L,private val maxFiles:Int=72,
    private val maxBytes:Long=32L*1024*1024) {
    private val stripes=Array(8){Any()}
    private val revision=AtomicInteger()
    private var measured=false
    @Volatile var occupancy=0L
        private set
    private fun key(pkg:String,url:String)=MessageDigest.getInstance("SHA-256").digest((pkg+"\n"+url).toByteArray()).joinToString(""){"%02x".format(it)}
    fun invalidate(){revision.incrementAndGet()}
    @Synchronized fun purge(){directory.listFiles()?.forEach {it.delete()};occupancy=0}
    private fun clean(now:Long){
        var bytes=0L
        directory.listFiles().orEmpty().filter {it.name.length==64}.sortedByDescending {it.lastModified()}.forEachIndexed {i,f->
            if(i>=maxFiles || now-f.lastModified() !in 0..maxAge || bytes+f.length()>maxBytes) f.delete() else bytes+=f.length()
        }
        occupancy=bytes;measured=true
    }
    fun <T> load(pkg:String,url:String,fetch:()->ByteArray,decode:(ByteArray)->T):Pair<T,String> {
        val epoch=revision.get();val name=key(pkg,url);val file=File(directory,name)
        synchronized(stripes[(name.hashCode() and Int.MAX_VALUE)%stripes.size]) {
            val now=System.currentTimeMillis()
            synchronized(this){if(!measured) clean(now)}
            if(file.isFile && now-file.lastModified() in 0..maxAge && file.length() in 1..6L*1024*1024) {
                val cached=runCatching {file.inputStream().use(::readArt)}.getOrNull()
                if(cached!=null) try{return decode(cached) to "disk"}catch(_:Exception){file.delete()}
            }
            if(Thread.currentThread().isInterrupted || revision.get()!=epoch) throw java.io.InterruptedIOException()
            val bytes=fetch();val result=decode(bytes)
            synchronized(this) {
                if(epoch==revision.get() && !Thread.currentThread().isInterrupted) runCatching {
                    directory.mkdirs();val target=AtomicFile(file);val out=target.startWrite()
                    try {out.write(bytes);target.finishWrite(out)} catch(e:Exception){target.failWrite(out);throw e}
                    val written=System.currentTimeMillis();file.setLastModified(written);clean(written)
                }
            }
            return result to "https"
        }
    }
}
