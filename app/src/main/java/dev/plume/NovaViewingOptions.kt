package dev.plume

import org.json.JSONObject

internal const val PRIME_GLOBAL_RIGHTS="https://www.aboutamazon.com/news/entertainment/prime-video-nba-wnba-streaming-deal"
internal const val PASS_RULES="https://support.watch.nba.com/hc/fr/articles/115002481154-Restrictions-du-League-Pass"
internal enum class AccessKind { PRIME_INCLUDED, EXTRA_SUBSCRIPTION, UNSPECIFIED }
internal enum class Evidence { LISTING, GLOBAL_PACKAGE, REGIONAL_RULE }

/** Only the named US national Prime regular-season package is distributed globally.
 * The France-only extra games require separate French listings. Playoff rights vary by season. */
internal fun globalPrimeListing(event:JSONObject,competition:JSONObject):Boolean {
    val season=event.optJSONObject("season") ?: return false
    if(season.optString("slug")!="regular-season" || season.optInt("type")!=2 || season.optInt("year") !in 2026..2036) return false
    val carriers=competition.optJSONArray("geoBroadcasts") ?: return false
    return (0 until carriers.length()).any { i->
        val c=carriers.optJSONObject(i)
        c?.optString("region")=="us" && c.optJSONObject("market")?.optString("type").equals("National",true) &&
            c.optJSONObject("media")?.optString("shortName").equals("Prime Video",true) &&
            c.optJSONObject("type")?.optString("shortName").equals("Streaming",true)
    }
}
internal fun primeOffer(g:NbaGame):Broadcast? =
    if(g.primeGlobal && g.state !in setOf(GameState.CANCELLED,GameState.POSTPONED) && g.id.matches(Regex("[0-9]{1,16}")))
        Broadcast(NbaService.PRIME,null,"https://www.espn.com/nba/game/_/gameId/"+g.id,access=AccessKind.PRIME_INCLUDED,evidence=Evidence.GLOBAL_PACKAGE) else null

internal fun passAlternative(g:NbaGame,region:String="FR"):Broadcast? =
    if(region=="FR" && g.state in setOf(GameState.UPCOMING,GameState.LIVE,GameState.DELAYED))
        Broadcast(NbaService.NBA,null,PASS_RULES,access=AccessKind.EXTRA_SUBSCRIPTION,evidence=Evidence.REGIONAL_RULE) else null

internal fun liveChoice(offers:List<Broadcast>,preferred:String?):Broadcast? {
    if(offers.size==1) return offers.first()
    val group=offers.filter { it.service.name==preferred }
    return group.singleOrNull()
}

internal data class PrimeSeason(val endYear:Int,val checked:java.time.Instant,val validUntil:java.time.Instant,val entries:List<BroadcastSlot>) {
    fun offers(g:NbaGame,now:java.time.Instant)=if(now>=checked && now<validUntil)
        entries.filter { it.matches(g) }.map { it.broadcast } else emptyList()
}

internal fun parsePrimeSeason(text:String):PrimeSeason {
    val obj=JSONObject(text)
    require(obj.getString("format")=="nova-prime-fr-v1" && obj.getString("region")=="FR")
    val end=obj.getInt("seasonEnd")
    require(end in 2020..2100)
    val start=java.time.LocalDate.of(end-1,7,1)
    val until=start.plusYears(1)
    val checked=java.time.Instant.parse(obj.getString("checked"))
    val expires=java.time.Instant.parse(obj.getString("validUntil"))
    require(checked<expires && expires<=until.atStartOfDay(java.time.ZoneOffset.UTC).toInstant())
    val slots=broadcastSlots(obj.getJSONArray("events").toString())
    require(slots.all { it.broadcast.service in setOf(NbaService.PRIME,NbaService.PASS) &&
        it.start.atZone(java.time.ZoneOffset.UTC).toLocalDate().let { day->day>=start && day<until } })
    return PrimeSeason(end,checked,expires,slots)
}
