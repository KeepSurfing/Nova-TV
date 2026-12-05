package dev.plume

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

internal val easternZone:ZoneId=ZoneId.of("America/New_York")

/**
 * The NBA date whose night is shown at [now]. A session is the games of one date in the eastern United States.
 * The next one takes over at 18:00 there, about midnight in France: during a French morning, afternoon or evening
 * the page keeps the night just played and never mixes in the games still to come.
 */
internal fun nbaSession(now:Instant):LocalDate=now.atZone(easternZone).toLocalDateTime().minusHours(18).toLocalDate()
internal fun sessionGames(games:List<NbaGame>,session:LocalDate)=games.filter {it.start.atZone(easternZone).toLocalDate()==session}
    .distinctBy {it.id}.sortedWith(compareBy({it.start},{it.id}))
internal fun scoreboardKey(session:LocalDate)=ESPN_SPORTS_BASE+"/basketball/nba/scoreboard"+sportsQuery("",session.format(DateTimeFormatter.BASIC_ISO_DATE))
internal fun summaryKey(id:String):String {
    require(id.matches(Regex("[0-9A-Za-z-]{1,24}")))
    return "$ESPN_SPORTS_BASE/basketball/nba/summary?event=$id"
}

/** « Nuit du 2 au 3 décembre »: the French evening of the session and the morning that follows. */
internal fun nightTitle(session:LocalDate,fr:Boolean):String {
    val next=session.plusDays(1)
    val locale=if(fr) Locale.FRANCE else Locale.UK
    fun day(d:LocalDate)=if(fr && d.dayOfMonth==1) "1er" else d.dayOfMonth.toString()
    fun month(d:LocalDate)=d.format(DateTimeFormatter.ofPattern("MMMM",locale))
    val first=if(session.month==next.month) day(session) else day(session)+" "+month(session)
    return if(fr) "Nuit du $first au ${day(next)} ${month(next)}" else "Night of $first–${day(next)} ${month(next)}"
}

internal fun nightInterval(games:List<NbaGame>,now:Instant):Long {
    if(games.any {it.state==GameState.LIVE}) return 30_000L
    val pending=games.filter {it.state in setOf(GameState.UPCOMING,GameState.DELAYED,GameState.SUSPENDED,GameState.UNKNOWN)}
    if(pending.any {Duration.between(now,it.start).toMinutes()<=30}) return 60_000L
    if(pending.isNotEmpty() || games.isEmpty()) return 10*60_000L
    return if(games.any {Duration.between(it.start,now).toHours()<18}) 10*60_000L else 6*3600_000L
}
/** A finished box score is kept long, and asked again now and then so that corrections reach it. */
internal fun boxInterval(game:NbaGame,now:Instant):Long=when(game.state) {
    GameState.LIVE->30_000L
    GameState.FINAL->Duration.between(game.start,now).toHours().let {if(it<8) 5*60_000L else if(it<36) 3600_000L else 24*3600_000L}
    else->3600_000L
}
internal fun hasStatistics(game:NbaGame)=game.state in setOf(GameState.LIVE,GameState.FINAL,GameState.SUSPENDED)

internal object Stat {
    const val MIN="minutes"
    const val PTS="points"
    const val REB="rebounds"
    const val AST="assists"
    const val STL="steals"
    const val BLK="blocks"
    const val FG="fieldGoalsMade-fieldGoalsAttempted"
    const val THREE="threePointFieldGoalsMade-threePointFieldGoalsAttempted"
    const val FT="freeThrowsMade-freeThrowsAttempted"
    const val OREB="offensiveRebounds"
    const val DREB="defensiveRebounds"
    const val TO="turnovers"
    const val PF="fouls"
    const val PM="plusMinus"
}

/** [stats] holds the provider's own text per statistic. A missing statistic has no entry: it is never a zero. */
internal data class PlayerLine(val id:String,val name:String,val jersey:String?,val starter:Boolean,val played:Boolean,
    val stats:Map<String,String>)
internal data class TeamBox(val team:NbaTeam,val score:Int?,val periods:List<Int?>,val players:List<PlayerLine>,val totals:Map<String,String>)
internal data class BoxScore(val id:String,val state:GameState,val period:Int?,val clock:String?,val away:TeamBox,val home:TeamBox)

private fun JSONObject.text(key:String)=if(isNull(key)) null else optString(key).trim().takeIf {it.isNotEmpty()}
private fun JSONArray?.objects()=if(this==null) emptyList() else (0 until length()).mapNotNull {optJSONObject(it)}
private val blank=setOf("","-","--","—")

/**
 * The summary of one game. The provider does not document it: statistics are matched by their key, never by their
 * position, and anything absent stays absent. A summary of another game is refused.
 */
internal fun parseBox(json:String,gameId:String):BoxScore {
    val root=JSONObject(json)
    val header=root.getJSONObject("header")
    val competition=header.getJSONArray("competitions").getJSONObject(0)
    require((header.text("id") ?: competition.text("id"))==gameId) {"Another game"}
    val boxscore=root.optJSONObject("boxscore")
    val blocks=boxscore?.optJSONArray("players").objects()
    val totals=boxscore?.optJSONArray("teams").objects()
    val sides=competition.optJSONArray("competitors").objects()
    fun side(key:String):TeamBox {
        val competitor=requireNotNull(sides.firstOrNull {it.text("homeAway")==key}) {"Missing side"}
        val t=competitor.getJSONObject("team")
        val id=requireNotNull(t.text("id") ?: competitor.text("id"))
        val logo=(t.text("logo") ?: t.optJSONArray("logos").objects().firstOrNull()?.text("href"))?.takeIf(::allowedLogo)
        val team=NbaTeam(id,requireNotNull(t.text("displayName") ?: t.text("name")),t.text("abbreviation").orEmpty(),logo,
            t.text("color")?.takeIf {it.matches(Regex("[0-9a-fA-F]{6}"))})
        val periods=competitor.optJSONArray("linescores").objects().take(14).map {(it.text("displayValue") ?: it.text("value"))?.toDoubleOrNull()?.toInt()?.takeIf {v->v>=0}}
        val block=blocks.firstOrNull {it.optJSONObject("team")?.text("id")==id}
        val statistics=block?.optJSONArray("statistics").objects().firstOrNull()
        val keys=statistics?.optJSONArray("keys")
        val players=statistics?.optJSONArray("athletes").objects().take(40).mapNotNull {entry->
            val athlete=entry.optJSONObject("athlete") ?: return@mapNotNull null
            val name=athlete.text("shortName") ?: athlete.text("displayName") ?: return@mapNotNull null
            val values=entry.optJSONArray("stats")
            val stats=if(keys==null || values==null) emptyMap() else (0 until minOf(keys.length(),values.length())).mapNotNull {i->
                val value=if(values.isNull(i)) "" else values.optString(i).trim()
                if(value in blank || value.length>12) null else keys.optString(i) to value
            }.toMap()
            val absent=entry.optBoolean("didNotPlay") || stats.isEmpty()
            PlayerLine(athlete.text("id") ?: name,name,athlete.text("jersey")?.take(3),entry.optBoolean("starter"),!absent,if(absent) emptyMap() else stats)
        }.distinctBy {it.id}
        val sums=totals.firstOrNull {it.optJSONObject("team")?.text("id")==id}?.optJSONArray("statistics").objects().mapNotNull {s->
            val name=s.text("name") ?: return@mapNotNull null
            val value=s.text("displayValue")?.takeIf {it !in blank && it.length<=12} ?: return@mapNotNull null
            name to value
        }.toMap()
        return TeamBox(team,competitor.text("score")?.toIntOrNull()?.takeIf {it>=0},periods,players,sums)
    }
    val status=competition.optJSONObject("status")
    return BoxScore(gameId,nbaState(status?.optJSONObject("type")),status?.text("period")?.toIntOrNull(),
        status?.text("displayClock")?.takeIf {it.matches(Regex("[0-9:.]{1,10}"))},side("away"),side("home"))
}

/** Numeric reading used to order players; minutes may come as « 34 » or « 34:12 ». */
internal fun statNumber(value:String?):Double? {
    if(value==null) return null
    val parts=value.split(':')
    return if(parts.size==2) parts[0].toDoubleOrNull()?.let {m->parts[1].toDoubleOrNull()?.let {s->m+s/60}} else value.removePrefix("+").toDoubleOrNull()
}
/** Sorting reorders and never removes: unknown values come last, and players who did not play stay apart. */
internal fun sortedPlayers(players:List<PlayerLine>,key:String?):List<PlayerLine> {
    val (played,absent)=players.partition {it.played}
    val order=if(key==null) played.sortedByDescending {it.starter} else played.sortedByDescending {statNumber(it.stats[key]) ?: Double.NEGATIVE_INFINITY}
    return order+absent
}
