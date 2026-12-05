package dev.plume

import android.content.Context

/** Release has no sample assets, records or command-line scenario handling. */
internal object NovaDemo {
    const val available = false
    val scenarios = emptyList<String>()
    fun apps() = emptyList<NovaApp>()
    fun scenarioLabel(mode: String,fr: Boolean) = ""
    fun board(day: java.time.LocalDate,zone: java.time.ZoneId,night: Boolean,mode: String)=NbaBoard()
    fun broadcasts(g: NbaGame)=emptyList<Broadcast>()
    fun weather(now: java.time.Instant,place: WeatherPlace): Forecast? = null
    fun night(session: java.time.LocalDate)=emptyList<NbaGame>()
    internal fun box(g: NbaGame): BoxScore? = null
    fun feed(c: Context, mode: String, hidden: Set<String>): NovaFeed = NovaFeed(emptyList(), ListingStatus.EMPTY)
}
