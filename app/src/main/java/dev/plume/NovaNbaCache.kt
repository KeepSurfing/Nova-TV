package dev.plume

import android.os.CancellationSignal
import android.util.AtomicFile
import java.io.*
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal data class SportsFile(val bytes: ByteArray,val saved: Long,val etag: String="",val modified: String="")
internal class SportsHttp(val code: Int,val retryMs: Long): IOException("HTTP $code")
internal interface SportsSource {
    fun read(key: String): SportsFile?
    fun fetch(key: String,old: SportsFile?,signal: CancellationSignal,validate: (ByteArray)->Unit): SportsFile
}

/** Scoreboards and supplied team marks only. Each file atomically stores payload and validators. */
internal class SportsCache(private val root: File): SportsSource {
    private fun file(key: String): File {
        val name=MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(root,name)
    }
    override fun read(key: String): SportsFile? = runCatching {
        DataInputStream(BufferedInputStream(AtomicFile(file(key)).openRead())).use {
            val saved=it.readLong(); val tag=it.readUTF(); val modified=it.readUTF()
            val n=it.readInt(); require(n in 1..MAX)
            SportsFile(ByteArray(n).also(it::readFully),saved,tag,modified)
        }
    }.getOrNull()
    override fun fetch(key: String,old: SportsFile?,signal: CancellationSignal,validate: (ByteArray)->Unit): SportsFile {
        require(key.startsWith(ESPN_SPORTS_BASE+"/basketball/nba/") || key==FRENCH_CALENDAR || allowedLogo(key))
        signal.throwIfCanceled()
        val conn=URL(key).openConnection() as HttpsURLConnection
        signal.setOnCancelListener { conn.disconnect() }
        try {
            conn.instanceFollowRedirects=false; conn.useCaches=false; conn.connectTimeout=4000; conn.readTimeout=5000
            conn.setRequestProperty("User-Agent","NOVA-TV/0.4")
            old?.etag?.takeIf(String::isNotEmpty)?.let { conn.setRequestProperty("If-None-Match",it) }
            old?.modified?.takeIf(String::isNotEmpty)?.let { conn.setRequestProperty("If-Modified-Since",it) }
            val code=conn.responseCode
            val now=System.currentTimeMillis()
            val data = if(code==304 && old!=null) old.copy(saved=now) else {
                if(code!=200) throw SportsHttp(code, retryDelay(conn.getHeaderField("Retry-After"),now))
                require(conn.contentLengthLong<=MAX)
                val bytes=conn.inputStream.use { input ->
                    val buf=ByteArray(16384); val out=ByteArrayOutputStream()
                    while(true) {
                        signal.throwIfCanceled()
                        val n=input.read(buf); if(n<0) break
                        require(out.size()+n<=MAX); out.write(buf,0,n)
                    }
                    out.toByteArray()
                }
                validate(bytes)
                SportsFile(bytes,now,conn.getHeaderField("ETag").orEmpty().take(512),conn.getHeaderField("Last-Modified").orEmpty().take(128))
            }
            signal.throwIfCanceled(); save(key,data)
            return data
        } finally { signal.setOnCancelListener(null); conn.disconnect() }
    }
    @Synchronized internal fun save(key: String,data: SportsFile) {
        root.mkdirs(); val target=file(key); val atomic=AtomicFile(target); val stream=atomic.startWrite()
        try {
            val out=DataOutputStream(BufferedOutputStream(stream))
            out.writeLong(data.saved); out.writeUTF(data.etag); out.writeUTF(data.modified)
            out.writeInt(data.bytes.size); out.write(data.bytes); out.flush(); atomic.finishWrite(stream)
        } catch(e: Exception) { atomic.failWrite(stream); throw e }
        val files=root.listFiles()?.filter { it.name.length==64 }?.sortedByDescending { it.lastModified() }.orEmpty()
        var size=0L
        files.forEachIndexed { i,f -> size+=f.length(); if(i>=128 || size>24L*1024*1024) f.delete() }
    }
    companion object { const val MAX=2*1024*1024 }
}

internal fun retryDelay(raw: String?,now: Long): Long {
    val seconds=raw?.toLongOrNull()
    if(seconds!=null) return seconds.coerceIn(0,86400)*1000
    return runCatching { java.time.ZonedDateTime.parse(raw,java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()-now }
        .getOrDefault(0).coerceIn(0,86_400_000)
}
