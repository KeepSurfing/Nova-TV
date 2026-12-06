package dev.plume

/** What the content on show says it is, in terms that no provider owns. */
internal enum class ShelfType {CONTINUE,NEXT,NEW}
internal enum class ShelfFreshness {CURRENT,RECENT,STALE,UNKNOWN}
/** Who vouches for the entry: the publisher through Watch Next or a channel, or NOVA from what it saw on this TV. */
internal enum class ShelfConfidence {PROVIDER_PUBLISHED,LOCALLY_OBSERVED}
internal enum class ShelfLaunch {RESUME,OPEN_PUBLISHER}

/**
 * One entry the focused favorite application may show in the hero. It is built only from what a provider published
 * or NOVA observed, never invented, and it is described the same way whoever the provider is.
 */
internal data class ShelfContent(
    val provider:String,
    val providerName:String,
    val contentId:String?,
    val type:ShelfType,
    val title:String,
    val subtitle:String?,
    val artwork:String?,
    val source:String,
    val freshness:ShelfFreshness,
    val confidence:ShelfConfidence,
    val launch:ShelfLaunch,
    val attribution:String,
    /** The programme itself, for its artwork. Not part of what is shown. */
    val program:NovaProgram,
)

internal object TopShelf {
    /** The focus must rest this long on a favorite before its content appears. */
    const val delayMs=200L
    private const val day=86_400_000L

    fun freshness(program:NovaProgram,now:Long):ShelfFreshness {
        // The provider writes its time in seconds or in milliseconds.
        val seen=program.observedAt ?: program.engaged?.let {if(it in 1..99_999_999_999L) it*1000 else it} ?: return ShelfFreshness.UNKNOWN
        val age=now-seen
        return when {age<0 -> ShelfFreshness.UNKNOWN;age<=3*day -> ShelfFreshness.CURRENT;age<=30*day -> ShelfFreshness.RECENT;else -> ShelfFreshness.STALE}
    }

    /**
     * The first entry of [pkg] in the order Home already gives: a resume, a next episode or a new episode. A watchlist
     * entry, a finished title, an entry of unknown state and NOVA's own cards are never offered. Null when the provider has nothing.
     */
    fun pick(pkg:String,items:List<NovaProgram>,now:Long,providerName:String,canResume:(NovaProgram)->Boolean,subtitle:(NovaProgram)->String?,
             attribution:(NovaProgram,Boolean)->String):ShelfContent? {
        val p=items.firstOrNull {it.pkg==pkg && it.source!=NovaProgram.Source.SHORTCUT && it.title.isNotBlank() &&
            it.state in setOf(NovaProgram.State.IN_PROGRESS,NovaProgram.State.NEXT_EPISODE,NovaProgram.State.NEW_EPISODE)} ?: return null
        val observed=p.observedAt!=null
        return ShelfContent(pkg,providerName,p.contentId,when(p.state) {NovaProgram.State.NEXT_EPISODE->ShelfType.NEXT;NovaProgram.State.NEW_EPISODE->ShelfType.NEW;else->ShelfType.CONTINUE},
            p.title,subtitle(p)?.takeIf {it.isNotBlank()},p.backdrop ?: p.thumbnail ?: p.artwork,
            when(p.source) {NovaProgram.Source.WATCH_NEXT->"watch-next";NovaProgram.Source.CHANNEL->"channel";else->"demo"},
            freshness(p,now),if(observed) ShelfConfidence.LOCALLY_OBSERVED else ShelfConfidence.PROVIDER_PUBLISHED,
            if(canResume(p)) ShelfLaunch.RESUME else ShelfLaunch.OPEN_PUBLISHER,attribution(p,observed),p)
    }
}
