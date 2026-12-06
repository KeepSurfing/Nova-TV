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
    val thumbnail: String? = null, val poster: String? = null, val logo: String? = null,
    val thumbAspect: Int? = null, val posterAspect: Int? = null, val backdrop: String? = null,
    val observedAt: Long? = null, val observedOffer:Boolean=false,
    /** Content identifier read from the publisher's own link, for a row published without a content ID. */
    val linkId: String? = null,
    /** Textless pictures found on TMDB after the viewer agreed. Added for display only: never kept in the history. */
    val textlessHero: String? = null, val textlessCard: String? = null,
) {
    /** The programme as its publisher describes it. */
    fun plain()=if(textlessHero==null && textlessCard==null) this else copy(textlessHero=null,textlessCard=null)
    enum class Source { WATCH_NEXT, CHANNEL, DEMO, SHORTCUT }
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
    fun images(hero: Boolean): List<String> {
        // A shortcut has one picture for each use: its square cover never stands in for its backdrop.
        if(source==Source.SHORTCUT) return listOfNotNull(if(hero) backdrop else thumbnail)
        fun landscape(aspect: Int?) = aspect != null && aspect in 0..2
        return buildList {
            (if(hero) textlessHero else textlessCard)?.let(::add)
            if(hero) backdrop?.let(::add)
            if(landscape(thumbAspect) || thumbAspect==null) thumbnail?.let(::add)
            if(landscape(posterAspect)) poster?.let(::add)
            thumbnail?.let(::add); poster?.let(::add); artwork?.let(::add)
        }.distinct()
    }
    val isEpisodeOffer get() = state == State.NEXT_EPISODE || state == State.NEW_EPISODE
    val hiddenKey: String get() = if(observedAt!=null) rowId else mediaDigest(stableKey)
    val archiveKey:String? get()=when {
        observedAt!=null || contentId!=null -> hiddenKey
        !seriesId.isNullOrBlank() && !season.isNullOrBlank() && !episode.isNullOrBlank() ->
            mediaDigest(listOf(pkg,seriesId,season,episode).joinToString(prefix="episode/",separator="") {it.length.toString()+"#"+it})
        // A link may name a series rather than an episode: the numbers stay part of the identity.
        !linkId.isNullOrBlank() ->
            mediaDigest(listOf(pkg,linkId,season.orEmpty(),episode.orEmpty()).joinToString(prefix="link/",separator="") {it.length.toString()+"#"+it})
        else -> null
    }
    val previousHiddenKey: String get() = if(contentId!=null) hiddenKey else mediaDigest(pkg+"/"+listOf(title,season,episode).joinToString("|"))

    val progress: Float? get() = if (!isEpisodeOffer && duration != null && duration > 0 && position != null && position in 0..duration)
        (position.toDouble() / duration).toFloat() else null
    val minutesLeft: Long? get() = if (progress != null) ((duration!! - position!!) / 60000.0).let { kotlin.math.ceil(it).toLong() } else null
}

private val hex="0123456789abcdef".toCharArray()
internal fun mediaDigest(value:String):String {
    val bytes=MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return buildString(bytes.size*2) { for(byte in bytes) {val n=byte.toInt() and 255;append(hex[n ushr 4]);append(hex[n and 15])} }
}

internal enum class ListingStatus { READY, EMPTY, RESTRICTED, UNAVAILABLE, PRIVATE, OFFLINE }
internal data class NovaFeed(val items: List<NovaProgram>, val status: ListingStatus = ListingStatus.READY,
    val counts: Map<String, Int> = emptyMap(), val access: ListingStatus = status,
    val watchAccess: ListingStatus = access, val checked: Long = 0, val stale: Boolean = false,
    val publication:Publication? = null)

internal fun NovaFeed.recover(previous:NovaFeed,hidden:Set<String>,limit:Int):NovaFeed {
    if(status!=ListingStatus.UNAVAILABLE || access==ListingStatus.RESTRICTED || watchAccess==ListingStatus.RESTRICTED) return this
    val retained=previous.items.filter { it.observedAt==null && it.source!=NovaProgram.Source.DEMO && it.hiddenKey !in hidden && it.previousHiddenKey !in hidden }.take(limit.coerceIn(1,24))
    return if(retained.isEmpty()) this else copy(items=retained,stale=true)
}

internal fun rankedPrograms(items: List<NovaProgram>, hidden: Set<String>, now: Long, retained: Int = 12, counts: MutableMap<String,Int> = mutableMapOf(), beforeLimit:(List<NovaProgram>,List<NovaProgram>)->Unit = {_,_->}): List<NovaProgram> {
    fun time(program: NovaProgram): Long {
        val raw = program.engaged ?: return 0L
        val ms = if (raw in 1..99_999_999_999L) raw * 1000 else raw
        return ms.takeIf { it in 1..now } ?: 0L
    }
    val order = compareByDescending<NovaProgram> { time(it) }.thenBy { it.source.ordinal }.thenBy { it.stableKey }.thenBy { it.rowId }
    fun count(key: String) { counts[key]=(counts[key] ?: 0)+1 }
    val completed=items.filter { it.state==NovaProgram.State.COMPLETED && it.contentId!=null }
        .groupBy { it.stableKey }.mapValues { (_,entries) -> entries.maxOf(::time) }
    val eligible=items.filter { p ->
        val reason=when {
            p.live -> "live"
            p.mediaType in 4..12 -> "media_type"
            p.state == NovaProgram.State.COMPLETED -> "completed"
            p.state == NovaProgram.State.WATCHLIST -> "watchlist"
            p.state != NovaProgram.State.IN_PROGRESS && !p.isEpisodeOffer -> "no_resume"
            p.source == NovaProgram.Source.CHANNEL && (p.position ?: 0)<=0 -> "no_position"
            completed[p.stableKey]?.let { it>=time(p) } == true -> "superseded"
            hidden.isNotEmpty() && (p.hiddenKey in hidden || p.previousHiddenKey in hidden) -> "hidden"
            else -> null
        }
        if(reason!=null) { count("reject:"+reason); count("why:"+p.pkg+":"+reason) }
        reason==null
    }
    val sorted=eligible.sortedWith(compareBy<NovaProgram> { it.state.ordinal }.then(order))
    val distinct=sorted.distinctBy { it.stableKey }
    counts["duplicates"]=sorted.size-distinct.size
    val active=distinct.filter { !it.isEpisodeOffer && it.seriesId!=null }.map { it.pkg to it.seriesId }.toSet()
    val list=distinct.filterNot { it.isEpisodeOffer && it.seriesId!=null && it.pkg to it.seriesId in active }
        .sortedWith(compareBy<NovaProgram> { it.state==NovaProgram.State.NEW_EPISODE }.then(order))
    counts["pending_next"]=distinct.size-list.size
    counts["eligible"]=list.size
    list.forEach { count("eligible:"+it.pkg) }
    beforeLimit(list,distinct)
    return list.take(retained.coerceIn(1,24)).also { rows -> rows.forEach { count("retained:"+it.pkg) } }
}
