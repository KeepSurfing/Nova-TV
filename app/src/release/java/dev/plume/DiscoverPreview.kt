package dev.plume

/** Release carries no sample members, titles or recommendations. */
internal object DiscoverPreview {
    const val available=false
    fun rows(fr:Boolean)=emptyList<Pair<String,String>>()
}
