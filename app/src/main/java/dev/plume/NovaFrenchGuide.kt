package dev.plume

import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import java.text.Normalizer
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future

internal const val FRENCH_CALENDAR="https://tv-sports.fr/calendrier/competition/149/nba?direct=1"
internal const val GUIDE_TTL=6*3600000L
private fun nameKey(s:String)=Normalizer.normalize(s,Normalizer.Form.NFD).lowercase(Locale.ROOT)
    .replace(Regex("\\p{M}+"),"").replace(Regex("[^a-z0-9]+")," ").trim()
private fun teamMatches(text:String,team:NbaTeam):Boolean {
    val full=nameKey(team.name); val words=full.split(' ')
    val aliases=mutableSetOf(full,nameKey(team.abbr))
    if(words.size>=2) { aliases+=words.last(); aliases+=words.last()+" de "+words.dropLast(1).joinToString(" ") }
    if("trail blazers" in full) aliases+=listOf("blazers","trail blazers","trail blazers de portland")
    if(full=="la clippers" || full=="los angeles clippers") aliases+=listOf("los angeles clippers","la clippers","clippers de los angeles")
    if(full=="los angeles lakers") aliases+="la lakers"
    if(full=="philadelphia 76ers") aliases+=listOf("philadelphie 76ers","76ers de philadelphie","sixers","sixers de philadelphie")
    val key=nameKey(text)
    return key in aliases
}
internal data class GuideEvent(val teams:Pair<String,String>,val time:Instant,val broadcast:Broadcast) {
    fun teamsMatch(g:NbaGame)=teamMatches(teams.first,g.away) && teamMatches(teams.second,g.home) ||
        teamMatches(teams.second,g.away) && teamMatches(teams.first,g.home)
    fun matches(g:NbaGame):Boolean = g.state !in setOf(GameState.CANCELLED,GameState.POSTPONED) &&
        kotlin.math.abs(Duration.between(time,g.start).seconds)<=900 && teamsMatch(g)
}
internal data class GuideData(val entries:List<GuideEvent>,val total:Int)
internal fun parseGuide(text:String):GuideData {
    require(text.trimStart().startsWith("BEGIN:VCALENDAR") && text.contains("END:VCALENDAR"))
    val lines=text.replace("\r","").replace(Regex("\n[ \t]"),"").lines()
    val result=mutableListOf<GuideEvent>(); var total=0
    var row:MutableMap<String,String>?=null
    fun event(r:Map<String,String>) {
        val summary=r["SUMMARY"].orEmpty(); val desc=r["DESCRIPTION"].orEmpty()
        if(r["STATUS"]=="CANCELLED" || !desc.startsWith("[En direct]",true) || !desc.contains("NBA",true)) return
        val pattern=Regex("""^(.+?)\s+(?:–|—|-|/|vs\.?)\s+(.+?)\s+\(([^()]+)\)$""",RegexOption.IGNORE_CASE)
        val m=pattern.matchEntire(summary) ?: return
        val (first,second,channel)=m.destructured
        val time=runCatching { LocalDateTime.parse(r["DTSTART"],DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")).toInstant(ZoneOffset.UTC) }.getOrNull() ?: return
        val source=r["URL"]?.takeIf { official(it,setOf("tv-sports.fr","www.tv-sports.fr")) } ?: FRENCH_CALENDAR
        for(label in channel.split(Regex("\\s*(?:/|,|\\+| et )\\s*")).map { it.trim() }) {
            val service=when {
                label.matches(Regex("beIN SPORTS(?: MAX)?(?: [0-9]{1,2})?",RegexOption.IGNORE_CASE))->NbaService.BEIN
                label.equals("Prime Video",true) || label.equals("Amazon Prime Video",true)->NbaService.PRIME
                label.equals("NBA League Pass",true)->NbaService.NBA
                else->continue
            }
            result+=GuideEvent(first to second,time,Broadcast(service,label,source,section=if(service==NbaService.BEIN) "https://www.canalplus.com/sport/" else null))
        }
    }
    for(line in lines) when(line.trimEnd()) {
        "BEGIN:VEVENT"->{ row=mutableMapOf(); total++; require(total<=2000) }
        "END:VEVENT"->{ row?.let(::event); row=null }
        else->{ val split=line.indexOf(':'); if(split>0) row?.put(line.substring(0,split),line.substring(split+1).replace("\\, ",", ").trim()) }
    }
    return GuideData(result.distinct(),total)
}
internal data class GuideSnapshot(val data:GuideData=GuideData(emptyList(),0),val saved:Long=0,val status:String="idle") {
    fun fresh(now:Long)=saved>0 && now-saved in 0 until GUIDE_TTL
    fun offers(g:NbaGame,now:Long)=if(fresh(now)) data.entries.filter { it.matches(g) }.map { it.broadcast }.distinct() else emptyList()
}
internal class FrenchGuide(private val source:SportsSource,private val update:()->Unit) {
    var state=GuideSnapshot()
        private set
    private val io=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private var task:Future<*>?=null
    private var signal:CancellationSignal?=null
    private var retryAt=0L
    private var lastAttempt=0L
    private var failures=0
    private var active=false
    private var online=false
    private val next=Runnable { start(online) }
    fun start(network:Boolean,manual:Boolean=false) {
        active=true; online=network
        if(task!=null) return
        main.removeCallbacks(next)
        val now=System.currentTimeMillis()
        val force=manual && network && now-lastAttempt>=60_000
        if(state.fresh(now) && !force) { main.postDelayed(next,(state.saved+GUIDE_TTL-now).coerceAtLeast(1000)); return }
        if(network && now<retryAt) { main.postDelayed(next,retryAt-now); return }
        if(network) lastAttempt=now
        val c=CancellationSignal(); signal=c
        task=io.submit {
            var data=GuideSnapshot(); var delay=0L
            try {
                val old=source.read(FRENCH_CALENDAR)
                if(old!=null) data=GuideSnapshot(parseGuide(old.bytes.toString(Charsets.UTF_8)),old.saved,"cache")
                if(network && (force || !data.fresh(System.currentTimeMillis()))) {
                    val f=source.fetch(FRENCH_CALENDAR,old,c) { parseGuide(it.toString(Charsets.UTF_8)) }
                    data=GuideSnapshot(parseGuide(f.bytes.toString(Charsets.UTF_8)),f.saved,"ok")
                } else if(!network) data=data.copy(status="offline")
            } catch(e:Exception) {
                data=data.copy(status=when(e) { is SportsHttp->"HTTP "+e.code; is IllegalArgumentException->"format"; else->"network" })
                delay=(e as? SportsHttp)?.retryMs ?: 0
            }
            main.post {
                if(signal===c && active && !c.isCanceled) {
                    task=null; signal=null; state=data
                    val current=System.currentTimeMillis()
                    if(network && !data.fresh(current)) { failures=(failures+1).coerceAtMost(6);retryAt=current+maxOf(delay,60_000L*(1 shl failures)) }
                    else { failures=0;retryAt=0 }
                    update()
                    if(network) main.postDelayed(next,maxOf(retryAt-current,data.saved+GUIDE_TTL-current,1000L))
                }
            }
        }
    }
    fun stop() { active=false;main.removeCallbacks(next);signal?.cancel();signal=null;task?.cancel(true);task=null }
    fun close() { stop();io.shutdownNow() }
}
