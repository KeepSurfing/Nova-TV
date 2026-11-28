package dev.plume

import java.security.MessageDigest

/** Null values carry through to presentation. A package launch never writes playback history. */
internal data class NovaProgram(
    val pkg: String,
    val rowId: String,
    val title: String,
    val source: Source,
    val contentId: String? = null,
    val seriesId: String? = null,
    val season: String? = null,
    val episode: String? = null,
    val description: String? = null,
    val artwork: String? = null,
    val resume: String? = null,
    val duration: Long? = null,
    val position: Long? = null,
    val engaged: Long? = null,
    val continueType: Int? = null,
    val mediaType: Int? = null,
    val live: Boolean = false,
    val genre: String? = null,
    val year: String? = null,
) {
    enum class Source { WATCH_NEXT, CHANNEL, DEMO }
    val stableKey: String get() = pkg + "/" + (contentId ?: listOf(title, season, episode).joinToString("|"))
    val hiddenKey: String get() = MessageDigest.getInstance("SHA-256").digest(stableKey.toByteArray())
        .joinToString("") { "%02x".format(it) }
    val progress: Float? get() = if (duration != null && duration > 0 && position != null && position in 0..duration)
        (position.toDouble() / duration).toFloat() else null
    val minutesLeft: Long? get() = if (progress != null) ((duration!! - position!!) / 60000.0).let { kotlin.math.ceil(it).toLong() } else null
}

internal enum class ListingStatus { READY, EMPTY, RESTRICTED, UNAVAILABLE, PRIVATE, OFFLINE }
internal data class NovaFeed(val items: List<NovaProgram>, val status: ListingStatus = ListingStatus.READY)

internal fun rankedPrograms(items: List<NovaProgram>, hidden: Set<String>, now: Long, channelLimitPercent: Int = 98): List<NovaProgram> {
    fun time(program: NovaProgram): Long {
        val raw = program.engaged ?: return 0L
        val ms = if (raw in 1..99_999_999_999L) raw * 1000 else raw
        return ms.takeIf { it in 1..now } ?: 0L
    }
    val series = HashSet<Pair<String, String>>()
    val limit = channelLimitPercent.coerceIn(90, 100) / 100f
    return items.asSequence().filter { p ->
        !p.live && (p.mediaType == null || p.mediaType in 0..3) &&
            (p.duration == null || p.duration <= 0 || p.position == null || p.position < p.duration) &&
            when (p.source) {
                NovaProgram.Source.CHANNEL -> (p.position ?: 0) > 0 && (p.progress ?: 0f) < limit
                else -> p.continueType == 0
            }
    }.filter { hidden.isEmpty() || it.hiddenKey !in hidden }
        .sortedWith(compareByDescending<NovaProgram> { time(it) }.thenBy { it.source.ordinal }.thenBy { it.stableKey }.thenBy { it.rowId })
        .distinctBy { it.stableKey }.filter { it.seriesId == null || series.add(it.pkg to it.seriesId) }.take(3).toList()
}
