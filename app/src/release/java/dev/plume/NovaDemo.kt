package dev.plume

import android.content.Context

/** Release has no sample assets, records or command-line scenario handling. */
internal object NovaDemo {
    const val available = false
    val scenarios = emptyList<String>()
    fun apps() = emptyList<NovaApp>()
    fun games() = emptyList<Pair<String, String>>()
    fun feed(c: Context, mode: String, hidden: Set<String>): NovaFeed = NovaFeed(emptyList(), ListingStatus.EMPTY)
}
