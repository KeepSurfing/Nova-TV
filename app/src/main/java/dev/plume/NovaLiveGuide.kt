package dev.plume

import android.content.Context
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.CancellationSignal
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.Proxy
import java.net.URL
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection

internal data class TvShow(val channel:String,val title:String,val start:Long,val end:Long,val description:String="")
internal data class NativeStation(val row:Long,val input:String,val number:String,val name:String)
internal data class TunerSnapshot(val channels:List<NativeStation> = emptyList(),val shows:List<TvShow> = emptyList(),val state:String="idle",val inputs:Int=0,val matches:Map<String,NativeStation> = emptyMap())
internal fun boundedTvBytes(input:InputStream,limit:Int):ByteArray {
    val out=ByteArrayOutputStream();val buf=ByteArray(16384)
    while(true) {
        if(Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException()
        val n=input.read(buf);if(n<0) break
        require(out.size()+n<=limit);out.write(buf,0,n)
    }
    return out.toByteArray()
}
internal fun downloadGuide(url:URL):ByteArray {
    require(artHost(url) && url.query==null && url.ref==null && InetAddress.getAllByName(url.host).all(::publicArtAddress))
    val c=url.openConnection(Proxy.NO_PROXY) as HttpsURLConnection
    try {
        c.sslSocketFactory=PublicTls(c.sslSocketFactory);c.instanceFollowRedirects=false;c.connectTimeout=4000;c.readTimeout=5000
        c.setRequestProperty("Accept-Encoding","identity")
        require(c.responseCode==200 && c.contentLengthLong<=6*1024*1024)
        return c.inputStream.use { boundedTvBytes(it,6*1024*1024) }
    } finally {c.disconnect()}
}
internal fun xmltvTime(raw:String?):Long?=runCatching {
    val m=Regex("""^(\d{14})(?:\s+([+-]\d{4}|Z))?$""").matchEntire(raw.orEmpty().trim()) ?: return null
    val local=LocalDateTime.parse(m.groupValues[1],DateTimeFormatter.ofPattern("uuuuMMddHHmmss").withResolverStyle(java.time.format.ResolverStyle.STRICT))
    local.toInstant(ZoneOffset.of(m.groupValues[2].ifEmpty { "Z" })).toEpochMilli()
}.getOrNull()

internal fun readXmlGuide(bytes:ByteArray,channels:List<LiveChannel>,now:Long):List<TvShow> {
    require(bytes.size<=6*1024*1024)
    val data=if(bytes.size>=2 && bytes[0]==0x1f.toByte() && bytes[1]==0x8b.toByte())
        GZIPInputStream(ByteArrayInputStream(bytes)).use { boundedTvBytes(it,12*1024*1024) } else bytes
    val xml=data.toString(Charsets.UTF_8)
    require('\u0000' !in xml && !xml.contains("<!DOCTYPE",true) && !xml.contains("<!ENTITY",true))
    val p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);p.setInput(xml.reader())
    val mapped=channels.filter { it.enabled && it.guideId.isNotEmpty() }.associate { it.guideId to it.id }
    val list=mutableListOf<TvShow>()
    var id:String?=null;var start:Long?=null;var end:Long?=null;var title="";var desc=""
    var rooted=false;var nodes=0;var capture:String?=null;val value=StringBuilder()
    while(true) {
        if(++nodes>650000 || Thread.currentThread().isInterrupted) throw java.io.IOException()
        when(p.nextToken()) {
            XmlPullParser.END_DOCUMENT->break
            XmlPullParser.DOCDECL->throw IllegalArgumentException()
            XmlPullParser.START_TAG->{
                require(p.depth<=16)
                if(p.depth==1) {require(p.name=="tv" && !rooted);rooted=true}
                if(p.depth==2 && p.name=="programme") {
                    id=mapped[p.getAttributeValue(null,"channel")]
                    start=xmltvTime(p.getAttributeValue(null,"start"));end=xmltvTime(p.getAttributeValue(null,"stop"));title="";desc=""
                }
                if(id!=null && p.depth==3 && p.name in listOf("title","desc")) {capture=p.name;value.setLength(0)}
            }
            XmlPullParser.TEXT,XmlPullParser.CDSECT,XmlPullParser.ENTITY_REF->if(capture!=null && value.length<512) value.append(p.text.orEmpty().take(512-value.length))
            XmlPullParser.END_TAG->{
                if(p.depth==3 && capture==p.name) {if(capture=="title" && title.isEmpty()) title=value.toString().trim().take(160)
                    if(capture=="desc" && desc.isEmpty()) desc=value.toString().trim();capture=null}
                if(p.depth==2 && p.name=="programme") {
                    val k=id;val s=start;val e=end
                    if(k!=null && s!=null && e!=null && title.isNotEmpty() && e>s && e-s<=172800000L && e>now-86400000L && s<now+8*86400000L) {
                        require(list.size<16000);list+=TvShow(k,title,s,e,desc)
                    }
                    id=null
                }
            }
        }
    }
    require(rooted);return list.distinctBy { it.channel to it.start }.sortedBy { it.start }
}
internal fun tunerMatch(c:LiveChannel,rows:List<NativeStation>):NativeStation? {
    val standard=defaultChannels.find { it.id==c.id }
    val names=listOfNotNull(c.name,standard?.name,c.id).map(::tvNameKey)
    return rows.filter { tvNameKey(it.name) in names }.let { matches->
        matches.singleOrNull() ?: matches.filter { it.number==(standard?.number ?: c.number).toString() }.singleOrNull()
    }
}
private fun tvNameKey(s:String)=java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD).lowercase(java.util.Locale.ROOT).replace(Regex("[^a-z0-9]"),"")
internal fun tunerRead(ctx:Context,channels:List<LiveChannel>,signal:CancellationSignal,now:Long):TunerSnapshot {
    val manager=ctx.getSystemService(TvInputManager::class.java) ?: return TunerSnapshot(state="absent")
    return try {
        val inputs=manager.tvInputList.filter { it.type==TvInputInfo.TYPE_TUNER &&
            it.serviceInfo?.applicationInfo?.let { app->(app.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0 }==true }.map { it.id }.toSet()
        if(inputs.isEmpty()) return TunerSnapshot(state="absent")
        val rows=mutableListOf<NativeStation>()
        ctx.contentResolver.query(TvContract.Channels.CONTENT_URI,arrayOf("_id","input_id","display_number","display_name","type"),null,null,null,signal)?.use { cur->
            var scanned=0
            while(cur.moveToNext() && scanned++<3000) {
                val input=cur.getString(1)
                if(input in inputs && cur.getString(4)!=TvContract.Channels.TYPE_PREVIEW)
                    rows+=NativeStation(cur.getLong(0),input,cur.getString(2).orEmpty(),cur.getString(3).orEmpty())
            }
        } ?: return TunerSnapshot(state="unavailable",inputs=inputs.size)
        val matches=channels.filter { it.enabled }.mapNotNull { c->tunerMatch(c,rows)?.let { c.id to it } }.toMap()
        val ids=matches.entries.associate { it.value.row to it.key }
        val shows=mutableListOf<TvShow>()
        var status="ok"
        if(ids.isNotEmpty()) try {
            val uri=TvContract.Programs.CONTENT_URI.buildUpon().appendQueryParameter("start_time",(now-3600000L).toString())
                .appendQueryParameter("end_time",(now+2*86400000L).toString()).build()
            ctx.contentResolver.query(uri,arrayOf("channel_id","title","start_time_utc_millis","end_time_utc_millis"),null,null,null,signal)?.use { cur->
                var scanned=0
                while(cur.moveToNext() && scanned++<10000) {
                    val id=ids[cur.getLong(0)] ?: continue;val title=cur.getString(1)?.trim()?.take(160) ?: continue
                    val s=cur.getLong(2);val e=cur.getLong(3)
                    if(title.isNotBlank() && e>s && e>now && s<now+2*86400000L) shows+=TvShow(id,title,s,e)
                }
            } ?: run { status="no_guide" }
        } catch(e:android.os.OperationCanceledException) {throw e} catch(_:RuntimeException) {status="no_guide"}
        TunerSnapshot(rows,shows.sortedBy { it.start },status,inputs.size,matches)
    } catch(e:android.os.OperationCanceledException) {throw e} catch(_:SecurityException) {TunerSnapshot(state="denied")}
    catch(_:RuntimeException) {TunerSnapshot(state="unavailable")}
}
