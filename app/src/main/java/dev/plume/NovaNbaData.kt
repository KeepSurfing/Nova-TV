package dev.plume

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

internal enum class GameState { LIVE, UPCOMING, FINAL, POSTPONED, SUSPENDED, CANCELLED, DELAYED, UNKNOWN }
internal data class NbaTeam(val id: String,val name: String,val abbr: String,val logo: String? = null,val color: String? = null)
internal data class NbaGame(val id: String,val start: Instant,val away: NbaTeam,val home: NbaTeam,val state: GameState,
    val awayScore: Int? = null,val homeScore: Int? = null,val period: Int? = null,val clock: String? = null,val venue: String? = null,val primeGlobal:Boolean=false,val listingSaved:Long?=null)
internal data class ScoreOptions(val live: Boolean = true,val final: Boolean = false,val protect: Boolean = false)
internal data class GameText(val status: String,val center: String,val clock: String)
internal fun gameText(g: NbaGame,o: ScoreOptions,zone: ZoneId,fr: Boolean): GameText {
    fun txt(f: String,e: String) = if(fr) f else e
    val live = g.state == GameState.LIVE
    val period = g.period?.takeIf { it > 0 }?.let { if(it>4) "OT "+(it-4) else "Q"+it }
    val status = when(g.state) {
        GameState.LIVE -> txt("EN DIRECT","LIVE")
        GameState.UPCOMING -> txt("À VENIR","UPCOMING")
        GameState.FINAL -> if(!o.protect && o.final && (g.period ?: 0)>4) txt("TERMINÉ · PROL.","FINAL · OT") else txt("TERMINÉ","FINAL")
        GameState.CANCELLED -> txt("ANNULÉ","CANCELLED")
        GameState.POSTPONED -> txt("REPORTÉ","POSTPONED")
        GameState.SUSPENDED -> txt("SUSPENDU","SUSPENDED")
        GameState.DELAYED -> txt("RETARDÉ","DELAYED")
        GameState.UNKNOWN -> txt("STATUT INCONNU","UNKNOWN STATUS")
    }
    val show = !o.protect && (live && o.live || g.state==GameState.FINAL && o.final)
    val center = when {
        show && g.awayScore != null && g.homeScore != null -> "${g.awayScore} – ${g.homeScore}"
        g.state == GameState.UPCOMING || g.state == GameState.DELAYED -> DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(g.start)
        live || g.state==GameState.FINAL -> if(show) "—" else txt("Score masqué","Score hidden")
        else -> "—"
    }
    return GameText(status,center,if(live && !o.protect) listOfNotNull(period,g.clock).joinToString("  ·  ") else "")
}

internal fun nbaDay(time: Instant,zone: ZoneId,night: Boolean): LocalDate = time.atZone(zone).let {
    if(night && it.hour < 8) it.toLocalDate().minusDays(1) else it.toLocalDate()
}
internal fun espnDates(day: LocalDate,zone: ZoneId,night: Boolean): List<LocalDate> {
    val hour=if(night) 8 else 0
    val east=ZoneId.of("America/New_York")
    fun boundary(d: LocalDate) = d.atTime(hour,0).atZone(zone).toInstant()
    val start=boundary(day).atZone(east).toLocalDate()
    val end=boundary(day.plusDays(1)).minusNanos(1).atZone(east).toLocalDate()
    return generateSequence(start) { it.plusDays(1) }.takeWhile { it<=end }.toList()
}

private fun JSONObject.field(key: String) = if(isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() }
internal fun allowedLogo(url: String): Boolean = runCatching {
    val uri=URI(url)
    uri.scheme=="https" && uri.host=="a.espncdn.com" && uri.userInfo==null && uri.port == -1 && uri.path.startsWith("/i/teamlogos/")
}.getOrDefault(false)
internal fun nbaState(type: JSONObject?): GameState {
    val name=type?.field("name").orEmpty().uppercase(Locale.ROOT)
    return when {
        "POSTPON" in name -> GameState.POSTPONED
        "CANCEL" in name -> GameState.CANCELLED
        "SUSPEND" in name -> GameState.SUSPENDED
        "DELAY" in name -> GameState.DELAYED
        type?.field("state")=="in" -> GameState.LIVE
        type?.field("state")=="post" -> GameState.FINAL
        type?.field("state")=="pre" -> GameState.UPCOMING
        else -> GameState.UNKNOWN
    }
}
internal fun parseNba(json: String): List<NbaGame> {
    val events=JSONObject(json).getJSONArray("events")
    val games=mutableListOf<NbaGame>()
    for(i in 0 until events.length()) {
        val e=events.optJSONObject(i) ?: continue
        val c=e.optJSONArray("competitions")?.optJSONObject(0) ?: continue
        val teams=c.optJSONArray("competitors") ?: continue
        fun side(key: String): Pair<NbaTeam,Int?>? {
            val side=(0 until teams.length()).mapNotNull { teams.optJSONObject(it) }.firstOrNull { it.field("homeAway")==key } ?: return null
            val t=side.optJSONObject("team") ?: return null
            return NbaTeam(t.field("id") ?: return null,t.field("displayName") ?: t.field("name") ?: return null,
                t.field("abbreviation").orEmpty(),t.field("logo")?.takeIf(::allowedLogo),t.field("color")?.takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) }) to
                side.field("score")?.toIntOrNull()?.takeIf { it>=0 }
        }
        val away=side("away") ?: continue
        val home=side("home") ?: continue
        val s=c.optJSONObject("status") ?: e.optJSONObject("status")
        val state=nbaState(s?.optJSONObject("type"))
        val start=sportsTime(e.field("date").orEmpty()).takeIf { it>0 } ?: continue
        games+=NbaGame(e.field("id") ?: continue,Instant.ofEpochMilli(start),away.first,home.first,state,away.second,home.second,
            s?.field("period")?.toIntOrNull(),s?.field("displayClock")?.takeIf { it.matches(Regex("[0-9:.]{1,10}")) },c.optJSONObject("venue")?.field("fullName"),globalPrimeListing(e,c))
    }
    require(events.length()==0 || games.isNotEmpty()) { "Unrecognized scoreboard" }
    return games.distinctBy { it.id }
}

internal enum class NbaService(val label: String,val pkg: String,val hosts: Set<String>) {
    CANAL("CANAL+","com.canal.android.canal",setOf("www.canalplus.com","www.canalplus.fr")),
    BEIN("beIN SPORTS · CANAL+","com.canal.android.canal",setOf("www.canalplus.com","www.canalplus.fr")),
    PRIME("Prime Video","com.amazon.amazonvideo.livingroom",setOf("www.primevideo.com","www.amazon.fr")),
    PASS("League Pass · Prime Video","com.amazon.amazonvideo.livingroom",setOf("www.primevideo.com","www.amazon.fr")),
    NBA("NBA League Pass","com.nbaimd.gametime.nba2011",setOf("www.nba.com","www.watch.nba.com"))
}
internal data class Broadcast(val service: NbaService,val channel: String?,val source: String,
    val event: String?=null,val liveChannel: String?=null,val section: String?=null,val replay: String?=null,
    val access:AccessKind=if(service in setOf(NbaService.PASS,NbaService.NBA)) AccessKind.EXTRA_SUBSCRIPTION else AccessKind.UNSPECIFIED,
    val evidence:Evidence=Evidence.LISTING) {
    fun links(state: GameState) = when(state) {
        GameState.LIVE -> listOfNotNull(event,liveChannel,section)
        GameState.FINAL -> listOfNotNull(replay,section)
        GameState.UPCOMING -> listOfNotNull(event,section)
        else -> listOfNotNull(section)
    }.filter { official(it,service.hosts) }.distinct()
}
internal fun official(value: String,hosts: Set<String>): Boolean = runCatching {
    val u=URI(value)
    value.length<=2048 && u.scheme=="https" && u.host in hosts && u.port == -1 && u.userInfo==null
}.getOrDefault(false)
internal data class BroadcastSlot(val id: String?,val away: String,val home: String,val start: Instant,val broadcast: Broadcast) {
    fun matches(g: NbaGame) = g.state !in setOf(GameState.CANCELLED,GameState.POSTPONED) && (id==null || id==g.id) && g.away.id==away && g.home.id==home && abs(Duration.between(start,g.start).seconds)<=900
}
internal fun broadcastSlots(json: String): List<BroadcastSlot> {
    val array=JSONArray(json); require(array.length()<=300)
    return (0 until array.length()).map { i ->
        val row=array.getJSONObject(i)
        require(row.getString("region")=="FR" && row.getString("competition")=="NBA")
        val svc=NbaService.valueOf(row.getString("service"))
        val access=when {
            svc==NbaService.PRIME && row.optString("entitlement")=="included" -> AccessKind.PRIME_INCLUDED
            svc in setOf(NbaService.PASS,NbaService.NBA) -> AccessKind.EXTRA_SUBSCRIPTION
            else -> AccessKind.UNSPECIFIED
        }
        val source=row.getString("source"); require(official(source,svc.hosts+setOf("www.aboutamazon.fr","www.beinsports.com","www.nba.com")))
        fun link(key: String)=row.field(key)?.also { require(official(it,svc.hosts)) }
        val away=row.getString("away"); val home=row.getString("home")
        require(away.isNotBlank() && home.isNotBlank() && away!=home)
        BroadcastSlot(row.field("id"),away,home,Instant.parse(row.getString("start")),
            Broadcast(svc,row.field("channel")?.take(60),source,link("event"),link("liveChannel"),link("section"),link("replay"),access))
    }
}

internal const val ESPN_SPORTS_BASE = "https://site.api.espn.com/apis/site/v2/sports"

internal fun sportsTime(iso: String): Long =
    try { OffsetDateTime.parse(iso).toInstant().toEpochMilli() } catch (e: Exception) { 0L }

internal fun sportsQuery(query: String, day: String?): String =
    listOfNotNull(query.ifEmpty { null }, day?.let { "dates=$it" }).joinToString("&").let { if (it.isEmpty()) "" else "?$it" }
