package dev.plume

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** The neutral Home hero greets the viewer according to the hour in France. */
internal val welcomeZone:ZoneId=ZoneId.of("Europe/Paris")

internal enum class Greeting(val from:Int,val french:String,val english:String) {
    MORNING(5,"Bonjour.","Good morning."),
    AFTERNOON(12,"Bon après-midi.","Good afternoon."),
    EVENING(18,"Bonsoir.","Good evening.")
}

/** The evening lasts until the first morning hour. */
internal fun greetingAt(now:Instant):Greeting {
    val hour=now.atZone(welcomeZone).hour
    return Greeting.entries.lastOrNull {hour>=it.from} ?: Greeting.EVENING
}

/** Delay until the greeting next changes, so that one delayed task is enough while the hero is neutral. */
internal fun millisToNextGreeting(now:Instant):Long {
    val today=now.atZone(welcomeZone).toLocalDate()
    return listOf(today,today.plusDays(1))
        .flatMap {day->Greeting.entries.map {day.atTime(it.from,0).atZone(welcomeZone).toInstant()}}
        .first {it.isAfter(now)}
        .let {Duration.between(now,it).toMillis()}
}
