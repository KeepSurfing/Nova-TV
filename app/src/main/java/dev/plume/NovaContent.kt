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
    val episodeTitle: String? = null,
) {
    enum class Source { WATCH_NEXT, CHANNEL, DEMO }
    enum class State { IN_PROGRESS, NEXT_EPISODE, NEW_EPISODE, COMPLETED, WATCHLIST, UNKNOWN }
    val stableKey: String get() = pkg + "/" + (contentId ?: source.name + ":" + rowId.ifBlank { listOf(title, season, episode).joinToString("|") })
    val state: State get() = when {
        continueType == 3 -> State.WATCHLIST
        duration != null && duration > 0 && position != null && position >= duration -> State.COMPLETED
        continueType == 1 || continueType == 2 -> if ((mediaType == 3 || seriesId != null || episode != null) && mediaType != 0)
            if (continueType == 1) State.NEXT_EPISODE else State.NEW_EPISODE else State.UNKNOWN
        continueType == 0 || continueType == null && (position ?: 0) > 0 -> State.IN_PROGRESS
        else -> State.UNKNOWN
    }
    val isEpisodeOffer get() = state == State.NEXT_EPISODE || state == State.NEW_EPISODE
    val hiddenKey: String get() = hash(stableKey)
    val previousHiddenKey: String get() = if(contentId!=null) hiddenKey else hash(pkg+"/"+listOf(title,season,episode).joinToString("|"))
    private fun hash(key: String) = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        .joinToString("") { "%02x".format(it) }
    val progress: Float? get() = if (!isEpisodeOffer && duration != null && duration > 0 && position != null && position in 0..duration)
        (position.toDouble() / duration).toFloat() else null
    val minutesLeft: Long? get() = if (progress != null) ((duration!! - position!!) / 60000.0).let { kotlin.math.ceil(it).toLong() } else null
}

internal enum class ListingStatus { READY, EMPTY, RESTRICTED, UNAVAILABLE, PRIVATE, OFFLINE }
internal data class NovaFeed(val items: List<NovaProgram>, val status: ListingStatus = ListingStatus.READY,
    val counts: Map<String, Int> = emptyMap(), val access: ListingStatus = status)

internal fun rankedPrograms(items: List<NovaProgram>, hidden: Set<String>, now: Long, channelLimitPercent: Int = 98): List<NovaProgram> {
    fun time(program: NovaProgram): Long {
        val raw = program.engaged ?: return 0L
        val ms = if (raw in 1..99_999_999_999L) raw * 1000 else raw
        return ms.takeIf { it in 1..now } ?: 0L
    }
    val order = compareByDescending<NovaProgram> { time(it) }.thenBy { it.source.ordinal }.thenBy { it.stableKey }.thenBy { it.rowId }
    val limit = channelLimitPercent.coerceIn(90,100) / 100f
    val completions=items.filter { it.state==NovaProgram.State.COMPLETED && it.contentId != null }
        .groupBy { it.stableKey }.mapValues { (_,entries) -> entries.maxOf(::time) }
    val eligible = items.filter { p ->
        !p.live && (p.mediaType == null || p.mediaType in 0..3) &&
            (p.state == NovaProgram.State.IN_PROGRESS || p.isEpisodeOffer) &&
            (p.source != NovaProgram.Source.CHANNEL || (p.position ?: 0) > 0 && (p.progress ?: 0f) < limit) &&
            (completions[p.stableKey]?.let { it < time(p) } != false) &&
            (hidden.isEmpty() || p.hiddenKey !in hidden && p.previousHiddenKey !in hidden)
    }
    val seriesOrder = compareBy<NovaProgram> { it.state.ordinal }.then(order)
    return eligible.sortedWith(seriesOrder).distinctBy { it.stableKey }
        .distinctBy { it.pkg to (it.seriesId?.let { id -> "series:$id" } ?: "entry:" + it.stableKey) }
        .sortedWith(compareBy<NovaProgram> { it.state == NovaProgram.State.NEW_EPISODE }.then(order)).take(3)
}
