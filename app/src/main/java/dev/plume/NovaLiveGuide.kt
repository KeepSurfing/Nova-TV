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

internal data class TvShow(val channel:String,val title:String,val start:Long,val end:Long,val description:String="",val category:String="",val episode:String="")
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
internal const val FRENCH_TV_GUIDE="https://epgshare01.online/epgshare01/epg_ripper_FR1.xml.gz"
internal val frenchGuideIds=mapOf(
    "tf1" to "TF1.fr","france2" to "France.2.fr","france3" to "France.3.fr","france4" to "France.4.fr","france5" to "France.5.fr",
    "m6" to "M6.fr","arte" to "Arte.fr","lcp" to "LCP-AN-PS.fr","w9" to "W9.fr","tmc" to "TMC.fr","tfx" to "TFX.fr","gulli" to "Gulli.fr",
    "bfmtv" to "BFM.TV.fr","cnews" to "CNews.fr","lci" to "LCI.fr","franceinfo" to "franceinfo:.fr","cstar" to "CStar.fr","t18" to "T18.fr",
    "novo19" to "NOVO19.fr","tf1series" to "TF1.Séries-Films.fr","lequipe" to "La.chaine.l’Équipe.fr","6ter" to "6ter.fr",
    "rmcstory" to "RMC.STORY.fr","rmcdecouverte" to "RMC.Découverte.fr","rmclife" to "Chérie.25.fr","parispremiere" to "Paris.Première.fr"
)
internal data class GuideDownload(val status:Int,val bytes:ByteArray?,val lastModified:Long)
internal class GuideHttp(val status:Int):java.io.IOException()
internal fun downloadGuide(url:URL,modified:Long=0):GuideDownload {
    require(artHost(url) && url.query==null && url.ref==null && InetAddress.getAllByName(url.host).all(::publicArtAddress))
    val c=url.openConnection(Proxy.NO_PROXY) as HttpsURLConnection
    try {
        c.sslSocketFactory=PublicTls(c.sslSocketFactory);c.instanceFollowRedirects=false;c.connectTimeout=6000;c.readTimeout=12000
        c.setRequestProperty("Accept-Encoding","identity")
        if(modified>0) c.ifModifiedSince=modified
        val status=c.responseCode
        if(status==304 && modified>0) return GuideDownload(status,null,modified)
        if(status!=200) throw GuideHttp(status)
        require(c.contentLengthLong<=6*1024*1024)
        return GuideDownload(status,c.inputStream.use { boundedTvBytes(it,6*1024*1024) },c.lastModified)
    } finally {c.disconnect()}
}
private val timePattern=Regex("""^(\d{14})(?:\s+([+-]\d{4}|Z))?$""")
private val xmlDate=DateTimeFormatter.ofPattern("uuuuMMddHHmmss").withResolverStyle(java.time.format.ResolverStyle.STRICT)
internal fun xmltvTime(raw:String?):Long?=runCatching {
    val m=timePattern.matchEntire(raw.orEmpty().trim()) ?: return null
    val local=LocalDateTime.parse(m.groupValues[1],xmlDate)
    local.toInstant(ZoneOffset.of(m.groupValues[2].ifEmpty { "Z" })).toEpochMilli()
}.getOrNull()

internal data class StationGuideData(val shows:List<TvShow>,val channelCount:Int,val programmeCount:Int,val matched:Int,val icons:Map<String,String>,val names:Map<String,String>)
private class GuideReader(source:InputStream,private val limit:Int):java.io.FilterReader(object:java.io.FilterInputStream(source) {
    var seen=0
    override fun read(bytes:ByteArray,off:Int,len:Int):Int {
        val n=super.read(bytes,off,len);if(n>0) {seen+=n;require(seen<=limit)};return n
    }
}.reader(Charsets.UTF_8)) {
    private var total=0
    private var tail=""
    override fun read(buf:CharArray,offset:Int,length:Int):Int {
        if(Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException()
        val n=super.read(buf,offset,length)
        if(n>0) {
            total+=n;require(total<=limit)
            val chunk=tail+String(buf,offset,n)
            require('\u0000' !in chunk && "<!DOCTYPE" !in chunk && "<!ENTITY" !in chunk)
            tail=chunk.takeLast(10)
        }
        return n
    }
    override fun read():Int {val one=CharArray(1);return if(read(one,0,1)<0) -1 else one[0].code}
}
internal fun readXmlGuide(bytes:ByteArray,channels:List<LiveChannel>,now:Long)=parseGuide(bytes,channels,now,false).shows
internal fun parseGuide(bytes:ByteArray,channels:List<LiveChannel>,now:Long,french:Boolean):StationGuideData {
    require(bytes.size<=6*1024*1024)
    val compressed=bytes.size>=2 && bytes[0]==0x1f.toByte() && bytes[1]==0x8b.toByte()
    val input=ByteArrayInputStream(bytes)
    val stream=if(compressed) GZIPInputStream(input) else input
    val max=if(french) 48*1024*1024 else 12*1024*1024
    val mapped=channels.filter { it.enabled && it.guideId.isNotEmpty() }.associate { c->
        (if(french && c.guideId==c.id) frenchGuideIds[c.id] ?: c.guideId else c.guideId) to c.id
    }
    return GuideReader(stream,max).use { reader->
    val p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);p.setInput(reader)
    val names=mutableMapOf<String,String>();val channelIds=mutableSetOf<String>();val icons=mutableMapOf<String,String>();var retrieved=0;var channelRow:String?=null
    var category="";var episode=""
    val list=mutableListOf<TvShow>()
    var id:String?=null;var start:Long?=null;var end:Long?=null;var title="";var desc=""
    var rooted=false;var nodes=0;var capture:String?=null;val value=StringBuilder()
    while(true) {
        if(++nodes>(if(french) 6000000 else 650000) || Thread.currentThread().isInterrupted) throw java.io.IOException()
        when(p.nextToken()) {
            XmlPullParser.END_DOCUMENT->break
            XmlPullParser.DOCDECL->throw IllegalArgumentException()
            XmlPullParser.START_TAG->{
                require(p.depth<=16)
                if(p.depth==1) {require(p.name=="tv" && !rooted);rooted=true}
                if(p.depth==2 && p.name=="channel") {
                    val raw=p.getAttributeValue(null,"id").orEmpty();require(raw.length<=256 && channelIds.size<4000)
                    channelIds+=raw;channelRow=mapped[raw]
                }
                if(p.depth==3 && p.name=="icon" && channelRow!=null) {
                    val src=p.getAttributeValue(null,"src").orEmpty()
                    if(src.length in 1..2048 && runCatching {val url=URL(src);artHost(url) && url.query==null && url.ref==null}.getOrDefault(false)) icons[channelRow!!]=src
                }
                if(p.depth==2 && p.name=="programme") {
                    retrieved++;channelRow=null
                    id=mapped[p.getAttributeValue(null,"channel")]
                    start=if(id!=null) xmltvTime(p.getAttributeValue(null,"start")) else null;end=if(id!=null) xmltvTime(p.getAttributeValue(null,"stop")) else null;title="";desc="";category="";episode=""
                }
                if(channelRow!=null && p.depth==3 && p.name=="display-name") {capture=p.name;value.setLength(0)}
                if(id!=null && p.depth==3 && p.name in listOf("title","desc","category","episode-num")) {capture=p.name;value.setLength(0)}
            }
            XmlPullParser.TEXT,XmlPullParser.CDSECT,XmlPullParser.ENTITY_REF->if(capture!=null && value.length<512) value.append(p.text.orEmpty().take(512-value.length))
            XmlPullParser.END_TAG->{
                if(p.depth==3 && capture==p.name) {
                    if(capture=="display-name") channelRow?.let { names.putIfAbsent(it,value.toString().trim().take(100)) }
                    if(capture=="title" && title.isEmpty()) title=value.toString().trim().take(160)
                    if(capture=="desc" && desc.isEmpty()) desc=value.toString().trim();if(capture=="category") category=value.toString().trim().take(80);if(capture=="episode-num") episode=value.toString().trim().take(80);capture=null}
                if(p.depth==2 && p.name=="channel") channelRow=null
                if(p.depth==2 && p.name=="programme") {
                    val k=id;val s=start;val e=end
                    if(k!=null && s!=null && e!=null && title.isNotEmpty() && e>s && e-s<=172800000L && e>now-86400000L && s<now+8*86400000L) {
                        require(list.size<16000);list+=TvShow(k,title,s,e,desc,category,episode)
                    }
                    id=null
                }
            }
        }
    }
    require(rooted);StationGuideData(list.distinctBy { it.channel to it.start }.sortedBy { it.start },channelIds.size,retrieved,channelIds.count { it in mapped },icons,names)
    }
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
