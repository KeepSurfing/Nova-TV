package dev.plume

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.LruCache
import java.io.*
import java.net.*
import java.util.concurrent.*
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocketFactory

internal class ArtFailure(val category: String): IOException()
private data class DecodedArt(val bitmap:Bitmap,val width:Int,val height:Int) {
    val original get()="$width×$height"
}
internal data class ArtResult(val image: Bitmap?,val result: String,val scheme: String,val cache: Boolean=false,val previous: String?=null,val original:String="—",val via:String="local",val fetchMs:Long=0,val decodeMs:Long=0,val width:Int=0,val height:Int=0)
internal data class ArtTrace(val pkg: String,val role: String,val result: String,val scheme: String,val size: String,val cache: Boolean,val previous: String?,val original:String,val field:String,val via:String,val fetchMs:Long,val decodeMs:Long,val elapsedMs:Long,val preload:Boolean,
    /** For a backdrop: the surface it was judged for and the verdict on the source's real dimensions. */
    val surface:String="—",val quality:BackdropQuality?=null,val enlargement:Float=0f)

/** From the best to the one shown only when the publisher offers nothing better. */
internal enum class BackdropQuality { UHD, FULL, HD, LOW }
/** How many times a source is enlarged on a surface: it covers a landscape one, a portrait is fitted inside. */
internal fun backdropEnlargement(width:Int,height:Int,surfaceWidth:Int,surfaceHeight:Int):Float {
    if(width<=0 || height<=0) return Float.MAX_VALUE
    val across=surfaceWidth.toFloat()/width;val down=surfaceHeight.toFloat()/height
    return if(height>width) minOf(across,down) else maxOf(across,down)
}
private const val MAX_ENLARGEMENT=1.5f
/** Judged on the dimensions read in the retrieved file, never on an address or a label. */
internal fun backdropQuality(width:Int,height:Int,surfaceWidth:Int,surfaceHeight:Int):BackdropQuality {
    val enlargement=backdropEnlargement(width,height,surfaceWidth,surfaceHeight)
    return when {
        width>=3840 && height>=2160 -> BackdropQuality.UHD
        enlargement<=1.001f -> BackdropQuality.FULL
        enlargement<=MAX_ENLARGEMENT+.001f || width>=1280 && height>=720 -> BackdropQuality.HD
        else -> BackdropQuality.LOW
    }
}
internal class ArtRequest {
    var cancelCurrent: ()->Unit = {}
    var cancelled=false
        private set
    fun cancel() { cancelled=true; cancelCurrent(); cancelCurrent={} }
}
internal fun publicArtAddress(ip: InetAddress): Boolean {
    val b=ip.address.map { it.toInt() and 255 }
    if(ip.isAnyLocalAddress || ip.isLoopbackAddress || ip.isMulticastAddress || ip.isSiteLocalAddress || ip.isLinkLocalAddress) return false
    if(b.size==16) return b[0] in 0x20..0x3f && !(b[0]==0x20 && b[1]==0x02) && !(b.take(4)==listOf(32,1,0,0))
    return b[0] in 1..223 && !(b[0]==100 && b[1] in 64..127) && !(b[0]==198 && b[1] in 18..19)
}
internal fun artHost(url: URL): Boolean = url.protocol=="https" && url.userInfo==null && url.port in listOf(-1,443) &&
    url.host.isNotEmpty() && !url.host.endsWith(".local",true) && !url.host.trimEnd('.').equals("localhost",true)

/** Check the actual connected peer before the TLS handshake carries any artwork request. */
internal class PublicTls(private val delegate: SSLSocketFactory): SSLSocketFactory() {
    override fun getDefaultCipherSuites()=delegate.defaultCipherSuites
    override fun getSupportedCipherSuites()=delegate.supportedCipherSuites
    override fun createSocket(s: Socket,host: String,port: Int,auto: Boolean): Socket {
        if(!publicArtAddress(s.inetAddress)) { s.close(); throw ArtFailure("destination") }
        return delegate.createSocket(s,host,port,auto)
    }
    private fun checked(s: Socket): Socket {
        if(!publicArtAddress(s.inetAddress)) { s.close(); throw ArtFailure("destination") }
        return s
    }
    override fun createSocket(h: String,p: Int)=checked(delegate.createSocket(h,p))
    override fun createSocket(h: String,p: Int,l: InetAddress,lp: Int)=checked(delegate.createSocket(h,p,l,lp))
    override fun createSocket(h: InetAddress,p: Int)=checked(delegate.createSocket(h,p))
    override fun createSocket(h: InetAddress,p: Int,l: InetAddress,lp: Int)=checked(delegate.createSocket(h,p,l,lp))
}

internal class NovaArtwork(private val context: Context,
    private val remoteBytes: (String)->ByteArray = ::remoteArt) {
    private val io=ThreadPoolExecutor(2,2,0L,TimeUnit.MILLISECONDS,ArrayBlockingQueue(24))
    val disk=NovaArtDisk(File(context.cacheDir,"nova-stills-v1"))
    /** TMDB pictures are large and do not change: they are kept a month, in a space of their own. */
    val tmdbDisk=NovaArtDisk(File(context.cacheDir,"nova-tmdb-art"),30L*86400000,96,96L*1024*1024)
    /** Copies kept for the titles of the optional history, outside the cache and outside any backup. */
    val stills=NovaStills(File(context.noBackupFilesDir,"nova-history-art"))
    val memoryBytes get()=cache.size()
    private val main=Handler(Looper.getMainLooper())
    private val lowRam=context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice==true
    private val cache=object:LruCache<String,DecodedArt>((Runtime.getRuntime().maxMemory()/6).coerceIn(6L shl 20,48L shl 20).toInt()) {
        override fun sizeOf(key:String,value:DecodedArt)=value.bitmap.byteCount
    }
    private class Pending {
        val clients=mutableListOf<(ArtResult)->Unit>()
        var work: Future<*>?=null
        /** Whether the decoded picture stays in memory: not when it is only wanted for a copy. */
        var memory=false
    }
    private val pending=mutableMapOf<String,Pending>()
    private val failures=LruCache<String,Pair<Long,String>>(48)
    val traces=LruCache<String,ArtTrace>(48)
    val stationLoads=LruCache<String,String>(48)
    fun load(key:String?,pkg:String,online:Boolean,target:Int=1920,apply:(Bitmap?)->Unit) {
        if(key!=null) request(key,pkg,online,target,true) { result ->
            if(pkg.startsWith("tv:")) {
                val size=result.image?.let { "${it.width}×${it.height}" }.orEmpty()
                stationLoads.put(pkg,result.scheme+" · "+result.result+" · "+result.via+" "+size)
            }
            apply(result.image)
        } else apply(null)
    }
    fun program(p:NovaProgram,hero:Boolean,online:Boolean,width:Int,preload:Boolean=false,memory:Boolean=true,apply:(Bitmap?)->Unit):ArtRequest {
        val ticket=ArtRequest()
        val begin=SystemClock.elapsedRealtime()
        val role=if(hero) "hero" else "card"
        val title=p.archiveKey?.takeIf {p.source!=NovaProgram.Source.DEMO && p.source!=NovaProgram.Source.SHORTCUT}
        // A title the publisher no longer lists may have lost its addresses: NOVA's own copies are tried last.
        val copies=if(title!=null && p.observedAt!=null) listOf(hero,!hero).mapNotNull {stills.find(title,it)}.map {STILL+":"+it} else emptyList()
        val keys=p.images(hero)+copies
        val height=width*9/16
        fun done(r:ArtResult,key:String?,shown:Boolean=true) {
            val textless=key!=null && (key==p.textlessHero || key==p.textlessCard)
            val field=when(key) { null->"—";in copies->STILL;p.textlessHero,p.textlessCard->"tmdb";p.backdrop->"backdrop";p.thumbnail->"thumbnail";p.poster->"poster";else->"artwork" }
            // The history keeps the publisher's pictures only.
            if(title!=null && p.observedAt==null && key!=null && !textless && r.image!=null) stills.save(title,hero,r.image,key)
            val judged=hero && r.width>0
            traces.put(p.stableKey+"|"+role,ArtTrace(p.pkg,role,r.result,r.scheme,r.image?.let { "${it.width}×${it.height}" } ?: "—",r.cache,r.previous,r.original,field,r.via,r.fetchMs,r.decodeMs,SystemClock.elapsedRealtime()-begin,preload,
                if(hero) "$width×$height" else "—",if(judged) backdropQuality(r.width,r.height,width,height) else null,
                if(judged) backdropEnlargement(r.width,r.height,width,height) else 0f))
            if(shown) apply(r.image)
        }
        // A backdrop already shown while a larger source is looked for, and the best of the sources too small for it.
        var chosen:Pair<ArtResult,String>?=null
        var small:Pair<ArtResult,String>?=null
        fun area(r:ArtResult)=r.width.toLong()*r.height
        fun finish(last:ArtResult) {
            val kept=chosen
            if(kept!=null) done(kept.first,kept.second,false)
            // Nothing covers the surface well: the largest picture of the programme is still better than none.
            else small?.let {done(it.first,it.second)} ?: done(last,null)
        }
        fun attempt(i:Int,prior:String?) {
            if(ticket.cancelled) return
            if(i>=keys.size) { finish(ArtResult(null,prior ?: "absent","—",previous=prior)); return }
            val key=keys[i]
            // A textless picture is only there once the viewer agreed to TMDB, whatever was said of publisher pictures.
            val allowed=online || key==p.textlessHero || key==p.textlessCard
            val cancel=request(key,p.pkg,allowed,width,p.source==NovaProgram.Source.DEMO || key in copies,memory) { r ->
                if(!ticket.cancelled) {
                    val found=r.copy(previous=prior)
                    if(r.image==null) {
                        if(i<keys.lastIndex) attempt(i+1,r.result)
                        else if(chosen==null && small==null) done(found,key) else finish(found)
                    } else if(!hero) done(found,key)
                    else {
                        // A cinema backdrop is judged on its real source: a card-sized picture waits until every
                        // other address was tried, and is stretched over the screen only if none does better.
                        val quality=backdropQuality(r.width,r.height,width,height)
                        if(quality==BackdropQuality.LOW) {
                            if(small?.let {area(r)>area(it.first)}!=false) small=found to key
                        } else if(chosen?.let {area(r)>area(it.first)}!=false) { chosen=found to key;done(found,key) }
                        if(quality<=BackdropQuality.FULL) return@request
                        if(i<keys.lastIndex) attempt(i+1,prior) else finish(found)
                    }
                }
            }
            if(cancel!=null) ticket.cancelCurrent=cancel
        }
        attempt(0,null)
        return ticket
    }
    private fun request(key:String,pkg:String,online:Boolean,target:Int,internal:Boolean,memory:Boolean=true,apply:(ArtResult)->Unit): (() -> Unit)? {
        val uri=Uri.parse(key); val scheme=uri.scheme?.lowercase().orEmpty()
        // The "resource", "picked" and "still" addresses are NOVA's own: a publisher cannot name one.
        if(key.length>8192 || scheme !in listOf("https","content","android.resource") && !(internal && scheme in listOf("resource","picked",STILL))) {
            apply(ArtResult(null,"scheme","?")); return null
        }
        if(scheme=="https" && !online) { apply(ArtResult(null,"opt_in","https")); return null }
        val quality=context.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).getString("quality","auto")
        val high=cache.maxSize()>=(40 shl 20) && (quality=="quality" || quality=="auto" && !lowRam)
        val width=target.coerceIn(128,if(high) 3840 else 1920)
        val id="$pkg|$width|$key"
        cache.get(id)?.let { apply(ArtResult(it.bitmap,"ok",scheme,true,original=it.original,via="memory",width=it.width,height=it.height)); return null }
        failures.get(id)?.takeIf { it.first>SystemClock.elapsedRealtime() }?.let { apply(ArtResult(null,it.second,scheme)); return null }
        val task=pending[id] ?: Pending().also { fresh ->
            pending[id]=fresh
            try { fresh.work=io.submit {
                val r=try {
                    var via="local";var fetchMs=0L;var decodeMs=0L
                    fun decode(bytes:ByteArray):DecodedArt {
                        val at=System.nanoTime()
                        return decodedArt(bytes,width,cache.maxSize()).also {decodeMs=(System.nanoTime()-at)/1000000}
                    }
                    val image=if(scheme=="https") {
                        val result=(if(key.startsWith(TMDB_IMAGES)) tmdbDisk else disk).load(pkg,key,{
                            val at=System.nanoTime();remoteBytes(key).also {fetchMs=(System.nanoTime()-at)/1000000}
                        },::decode)
                        via=result.second;result.first
                    } else {
                    val bytes=when(scheme) {
                        STILL -> stills.read(uri.schemeSpecificPart)
                        "resource" -> context.resources.openRawResource(uri.schemeSpecificPart.toInt()).use(::readArt)
                        "picked" -> {
                            val saved=context.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).getString("art:$pkg",null)
                            if(saved==null || saved!=uri.schemeSpecificPart) throw ArtFailure("permission")
                            context.contentResolver.openInputStream(Uri.parse(saved))?.use(::readArt)
                        }
                        "android.resource" -> {
                            if(uri.authority!=pkg && uri.authority!="android") throw ArtFailure("owner")
                            context.contentResolver.openInputStream(uri)?.use(::readArt)
                        }
                        else -> {
                            val owner=context.packageManager.resolveContentProvider(uri.authority.orEmpty(),0)?.packageName
                            val grant=context.checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_READ_URI_PERMISSION)==PackageManager.PERMISSION_GRANTED
                            if(owner!=pkg && !grant && uri.authority!="android.media.tv") throw ArtFailure("owner")
                            context.contentResolver.openInputStream(uri)?.use(::readArt)
                        }
                    } ?: throw ArtFailure("unreadable")
                    decode(bytes)
                    }
                    ArtResult(image.bitmap,"ok",scheme,original=image.original,via=via,fetchMs=fetchMs,decodeMs=decodeMs,width=image.width,height=image.height)
                } catch(e: Exception) {
                    ArtResult(null,when(e) { is ArtFailure->e.category; is SecurityException->"permission"; is FileNotFoundException->"unreadable"
                        is SocketTimeoutException->"timeout"; is javax.net.ssl.SSLException->"tls"; else->"io" },scheme)
                }
                main.post {
                    if(pending[id]===fresh) {
                        pending.remove(id)
                        if(r.image==null) failures.put(id,(SystemClock.elapsedRealtime()+30000) to r.result)
                        else if(fresh.memory) cache.put(id,DecodedArt(r.image,r.width,r.height))
                        fresh.clients.toList().forEach { it(r) }
                    }
                }
            } } catch(_:RejectedExecutionException) { pending.remove(id); apply(ArtResult(null,"busy",scheme)); return null }
        }
        task.clients+=apply
        if(memory) task.memory=true
        return {
            task.clients.remove(apply)
            if(task.clients.isEmpty() && pending[id]===task) { pending.remove(id); task.work?.cancel(true); io.purge() }
        }
    }
    /** Pictures asked for and not answered yet: leaving then makes the next visit rebuild the pages. */
    val loading get()=pending.isNotEmpty()
    fun cancelPending():Boolean {
        val had=pending.isNotEmpty(); pending.values.forEach { it.work?.cancel(true); it.clients.clear() }; pending.clear(); io.purge(); return had
    }
    fun clearPersistent(){disk.invalidate();stills.clear();io.execute {disk.purge()};clearTmdb()}
    fun clearTmdb(){tmdbDisk.invalidate();clear();io.execute {tmdbDisk.purge()}}
    fun clear() { cancelPending(); cache.evictAll(); failures.evictAll(); traces.evictAll(); stationLoads.evictAll() }
    /** Background memory release (audit P8): keep a quarter of the decoded images, or none when [full]. */
    fun trim(full:Boolean) { if(full) cache.evictAll() else cache.trimToSize(cache.maxSize()/4) }
    fun close() { clear(); io.shutdownNow() }
    companion object {
        internal fun decode(bytes:ByteArray,target:Int,budget:Int):Bitmap=decodedArt(bytes,target,budget).bitmap
        private fun decodedArt(bytes:ByteArray,target:Int,budget:Int):DecodedArt {
            val o=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,o)
            if(o.outWidth<=0 || o.outHeight<=0 || o.outMimeType !in setOf("image/webp","image/jpeg","image/png","image/gif","image/heif","image/avif","image/bmp")) throw ArtFailure("format")
            val width=o.outWidth;val height=o.outHeight
            val pixels=o.outWidth.toLong()*o.outHeight
            if(o.outWidth>12000 || o.outHeight>12000 || pixels>48_000_000) throw ArtFailure("dimensions")
            o.inJustDecodeBounds=false; o.inSampleSize=1
            val limit=minOf(budget/4L,target.toLong()*target*9/8)
            while(maxOf(o.outWidth,o.outHeight)/o.inSampleSize>=target*2 || pixels/o.inSampleSize/o.inSampleSize>limit) o.inSampleSize*=2
            val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size,o) ?: throw ArtFailure("decode")
            return DecodedArt(bitmap,width,height)
        }
    }
}
private const val ART_MAX=6*1024*1024
private const val STILL="still"
internal fun readArt(input:InputStream):ByteArray {
    val out=ByteArrayOutputStream(); val buf=ByteArray(16384)
    while(true) { if(Thread.currentThread().isInterrupted) throw InterruptedIOException()
        val n=input.read(buf); if(n<0) return out.toByteArray()
        if(out.size()+n>ART_MAX) throw ArtFailure("too_large")
        out.write(buf,0,n)
    }
}
private fun remoteArt(raw:String):ByteArray {
    var url=URL(raw)
    repeat(4) {
        if(!artHost(url) || InetAddress.getAllByName(url.host).any { !publicArtAddress(it) }) throw ArtFailure("destination")
        val c=url.openConnection(Proxy.NO_PROXY) as HttpsURLConnection
        try {
            c.sslSocketFactory=PublicTls(c.sslSocketFactory); c.instanceFollowRedirects=false
            c.connectTimeout=3500; c.readTimeout=4500; c.useCaches=false
            when(val code=c.responseCode) {
                301,302,303,307,308 -> url=URL(url,c.getHeaderField("Location") ?: throw ArtFailure("redirect"))
                200 -> {
                    if(c.contentLengthLong>ART_MAX) throw ArtFailure("too_large")
                    val mime=c.contentType?.substringBefore(';')?.trim()?.lowercase()
                    if(mime!=null && !mime.startsWith("image/") && mime!="application/octet-stream") throw ArtFailure("mime")
                    return c.inputStream.use(::readArt)
                }
                else -> throw ArtFailure("HTTP $code")
            }
        } finally { c.disconnect() }
    }
    throw ArtFailure("redirect")
}
