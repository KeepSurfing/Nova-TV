package dev.plume

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

internal enum class TvOutlet(val label:String,val pkg:String?,val host:String?) {
    TF1("TF1+","fr.tf1.mytf1","www.tf1.fr"), M6("M6+","fr.m6.m6replay","www.m6.fr"),
    MOLOTOV("Molotov","tv.molotov.app","www.molotov.tv"), FRANCE("france.tv","fr.francetv.pluzz","www.france.tv"),
    CANAL("CANAL+","com.canal.android.canal","www.canalplus.com"), TUNER("TNT",null,null)
}
internal data class LiveChannel(val id:String,val number:Int,val name:String,val routes:List<String>,
    val enabled:Boolean=true,val favorite:Boolean=false,val guideId:String=id) {
    val preferred get()=routes.first()
}
internal data class Station(val id:String,val name:String,val route:TvOutlet,val path:String?=null)
internal val stations=listOf(
    Station("tf1","TF1",TvOutlet.TF1,"tf1/direct"),Station("france2","France 2",TvOutlet.MOLOTOV,"19/france-2"),
    Station("france3","France 3",TvOutlet.MOLOTOV,"49/france-3"),Station("france4","France 4",TvOutlet.MOLOTOV,"18/france-4"),
    Station("france5","France 5",TvOutlet.MOLOTOV,"42/france-5"),Station("m6","M6",TvOutlet.M6,"m6/direct"),
    Station("arte","ARTE",TvOutlet.MOLOTOV,"34/arte"),Station("lcp","LCP / Public Sénat",TvOutlet.MOLOTOV,"8/lcp-public-senat"),
    Station("w9","W9",TvOutlet.M6,"w9/direct"),Station("tmc","TMC",TvOutlet.TF1,"tmc/direct"),
    Station("tfx","TFX",TvOutlet.TF1,"tfx/direct"),Station("gulli","Gulli",TvOutlet.M6,"gulli/direct"),
    Station("bfmtv","BFMTV",TvOutlet.MOLOTOV,"35/bfm-tv"),Station("cnews","CNEWS",TvOutlet.MOLOTOV,"2/cnews"),
    Station("lci","LCI",TvOutlet.TF1,"lci/direct"),Station("franceinfo","Franceinfo",TvOutlet.MOLOTOV,"136/franceinfo"),
    Station("cstar","CSTAR",TvOutlet.MOLOTOV,"38/cstar"),Station("t18","T18",TvOutlet.MOLOTOV,"2425/t18"),
    Station("novo19","NOVO19",TvOutlet.MOLOTOV,"2430/novo-19"),Station("tf1series","TF1 Séries Films",TvOutlet.TF1,"tf1-series-films/direct"),
    Station("lequipe","L’Équipe",TvOutlet.MOLOTOV,"56/l-equipe"),Station("6ter","6ter",TvOutlet.M6,"6ter/direct"),
    Station("rmcstory","RMC Story",TvOutlet.MOLOTOV,"48/numero-23"),Station("rmcdecouverte","RMC Découverte",TvOutlet.MOLOTOV,"12/rmc-decouverte"),
    Station("rmclife","RMC Life",TvOutlet.MOLOTOV,"2465/rmc-life"),Station("parispremiere","Paris Première",TvOutlet.MOLOTOV,"21/paris-premiere")
)
internal val defaultChannels=stations.mapIndexed { i,s->
    val alternate=if(s.id in setOf("france2","france3","france4","france5","franceinfo")) listOf("FRANCE","TUNER") else listOf("TUNER")
    LiveChannel(s.id,i+1,s.name,listOf(s.route.name)+alternate)
}
internal fun channelPage(c:LiveChannel,o:TvOutlet):String? {
    val s=stations.find { it.id==c.id && it.route==o } ?: return null
    val path=s.path ?: return null
    return "https://"+o.host+"/"+(if(o==TvOutlet.MOLOTOV) "fr_fr/c/" else "")+path
}
internal fun safeChannelUrl(url:String,outlet:TvOutlet):Boolean=runCatching {
    val uri=URI(url)
    uri.scheme=="https" && uri.host==outlet.host && uri.host!=null && uri.rawUserInfo==null && uri.port==-1 && uri.rawQuery==null && uri.rawFragment==null
}.getOrDefault(false)

internal object ChannelBook {
    private val app=Regex("""app:[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+""")
    private fun clean(value:String,max:Int)=value.isNotBlank() && value.length<=max && value.none { it.isISOControl() }
    fun valid(list:List<LiveChannel>) {
        require(list.size<=256 && list.distinctBy { it.id }.size==list.size)
        val active=list.filter { it.enabled }
        require(active.distinctBy { it.number }.size==active.size)
        require(active.filter { it.guideId.isNotEmpty() }.distinctBy { it.guideId }.size==active.count { it.guideId.isNotEmpty() })
        for(c in list) {
            require(c.id in defaultsById || c.id.matches(Regex("user-[a-zA-Z0-9-]{1,48}")))
            require(c.number in 1..999 && clean(c.name,64) && (c.guideId.isEmpty() || clean(c.guideId,120)))
            require(c.routes.size in 1..12 && c.routes.distinct()==c.routes)
            require(c.routes.all { route->route.length<=200 && (TvOutlet.entries.any { it.name==route } || app.matches(route)) })
        }
    }
    private val defaultsById=defaultChannels.associateBy { it.id }
    fun encode(list:List<LiveChannel>):String {
        valid(list)
        val a=JSONArray()
        for(c in list.filter { it!=defaultsById[it.id] }) a.put(JSONObject().put("id",c.id).put("number",c.number)
            .put("name",c.name).put("routes",JSONArray(c.routes)).put("enabled",c.enabled).put("favorite",c.favorite).put("epg",c.guideId))
        return JSONObject().put("format","nova-tv-channels").put("version",1).put("channels",a).toString().also { require(it.toByteArray().size<=510000) }
    }
    private val switches get()=SettingsTransfer.tvSwitches
    fun backup(list:List<LiveChannel>,prefs:Map<String,*>):String {
        val values=mutableMapOf<String,Any>("tv_book" to encode(list))
        for(k in switches) values[k]=prefs[k] ?: (k=="tv_keys" || k=="tv_wrap")
        values["tv_timeout"]=prefs["tv_timeout"] ?: 900
        return SettingsTransfer.encode(values).toString(Charsets.UTF_8)
    }
    fun restore(text:String):Pair<List<LiveChannel>,Map<String,Any>> {
        require(text.length<=SettingsTransfer.TV_LIMIT)
        if(SettingsTransfer.document(text).optString("format")=="plume-settings") {
            val values=SettingsTransfer.decode(text.toByteArray())
            return decode(values["tv_book"] as? String ?: throw IllegalArgumentException()) to
                values.filterKeys { it in switches || it=="tv_timeout" }
        }
        val channels=decode(text)
        val settings=JSONObject(text).optJSONObject("settings") ?: return channels to emptyMap()
        val controls=mutableMapOf<String,Any>()
        for(k in settings.keys()) {
            val v=settings.get(k)
            require((k in switches && v is Boolean) || (k=="tv_timeout" && v is Int && v in setOf(600,900,1200,1500)))
            controls[k]=v
        }
        return channels to controls
    }
    fun decode(text:String):List<LiveChannel> {
        require(text.length<=512_000)
        val root=SettingsTransfer.document(text)
        require(root.getString("format")=="nova-tv-channels" && root.getInt("version")==1)
        val rows=root.getJSONArray("channels");require(rows.length()<=256)
        val edits=(0 until rows.length()).map { i->
            val j=rows.getJSONObject(i);val r=j.getJSONArray("routes");require(r.length() in 1..12)
            require(j.keys().asSequence().all { it in setOf("id","number","name","routes","enabled","favorite","epg") })
            val num=j.get("number");require(num is Int && j.get("enabled") is Boolean && j.get("favorite") is Boolean)
            LiveChannel(j.getString("id"),num,j.getString("name"),(0 until r.length()).map(r::getString),
                j.getBoolean("enabled"),j.getBoolean("favorite"),j.getString("epg"))
        }
        valid(edits)
        val defaults=defaultChannels.filter { d->edits.none { it.id==d.id } }
        return (edits+defaults).sortedBy { it.number }.also(::valid)
    }
}

internal class ChannelDigits(private val clock:()->Long) {
    var buffer="";private set
    var deadline=0L;private set
    sealed class Result { object Pending:Result();object Invalid:Result(); data class Selected(val channel:LiveChannel):Result() }
    fun cancel() {buffer="";deadline=0}
    fun delete() { buffer=buffer.dropLast(1);if(buffer.isEmpty()) cancel() }
    fun enter(d:Int,channels:List<LiveChannel>,timeout:Int):Result {
        require(d in 0..9)
        if(clock()>=deadline || buffer.length>=3) cancel()
        buffer+=d;deadline=clock()+timeout
        val n=buffer.trimStart('0')
        if(n.isEmpty() && buffer.length<3) return Result.Pending
        val matches=channels.filter { it.enabled && it.number.toString().startsWith(n) }
        return if(matches.isEmpty() || buffer.length==3 || matches.none { it.number.toString()!=n }) finish(channels) else Result.Pending
    }
    fun appendVirtual(digit:Int) {
        require(digit in 0..9)
        if(buffer.length<3) buffer+=digit
        deadline=0
    }
    fun finish(channels:List<LiveChannel>):Result {
        val selected=channels.find { it.enabled && it.number==buffer.toIntOrNull() }
        cancel();return selected?.let(Result::Selected) ?: Result.Invalid
    }
}
internal fun adjacentChannel(channels:List<LiveChannel>,current:Int?,up:Boolean,wrap:Boolean):LiveChannel? {
    val ordered=channels.filter { it.enabled }.sortedBy { it.number }
    return if(up) ordered.firstOrNull { current==null || it.number>current } ?: ordered.firstOrNull()?.takeIf { wrap }
    else ordered.lastOrNull { current==null || it.number<current } ?: ordered.lastOrNull()?.takeIf { wrap }
}
