package dev.plume

import android.content.Context

internal object NovaDemo {
    const val available = true
    val scenarios = listOf("cinema","empty","missing","denied","offline","slow","long","invalid")
    fun apps() = preferredPackages.zip(listOf("Netflix","Prime Video","CANAL+")).map { NovaApp(it.first,it.second) }
    fun games() = listOf("Boston Celtics  ·  New York Knicks" to "2026-12-05T00:30:00Z", "Los Angeles Lakers  ·  Denver Nuggets" to "2026-12-06T03:00:00Z")
    fun feed(c: Context, mode: String, hidden: Set<String>): NovaFeed {
        val a = NovaProgram(preferredPackages[0], "1", c.getString(R.string.demo_meridian), NovaProgram.Source.DEMO,
            contentId="meridian", description=c.getString(R.string.demo_meridian_desc), artwork="resource:" + R.drawable.nova_meridian,
            duration=6840000, position=3180000, engaged=1760000000000L, continueType=0, mediaType=0, genre=c.getString(R.string.demo_scifi), year="2025")
        val b = a.copy(rowId="2", title=c.getString(R.string.demo_sounding), contentId="sounding-1-4", seriesId="sounding",
            season="1", episode="4", description=c.getString(R.string.demo_sounding_desc), artwork="resource:" + R.drawable.nova_sounding,
            duration=3060000, position=1920000, engaged=1759999900000L, mediaType=3, genre=c.getString(R.string.demo_thriller), year="2024")
        val d = b.copy(pkg=preferredPackages[1], rowId="3", title=c.getString(R.string.demo_glass), contentId="glass-2-1", seriesId="glass",
            season="2", episode="1", description=c.getString(R.string.demo_glass_desc), artwork="resource:" + R.drawable.nova_glasshouse,
            duration=2760000, position=660000, engaged=1759999800000L, genre=c.getString(R.string.demo_drama), year="2025")
        val entries = when(mode) {
            "empty" -> return NovaFeed(emptyList(), ListingStatus.EMPTY)
            "denied" -> return NovaFeed(emptyList(), ListingStatus.RESTRICTED)
            "missing" -> listOf(a.copy(artwork=null,duration=null),b,d)
            "offline" -> return NovaFeed(listOf(a,b,d).filter { it.hiddenKey !in hidden }, ListingStatus.OFFLINE)
            "long" -> listOf(a.copy(title=c.getString(R.string.demo_long)),b,d)
            "invalid" -> listOf(a.copy(resume="file:///invalid"),b,d)
            else -> listOf(a,b,d,b.copy(rowId="duplicate"),a.copy(rowId="finished",contentId="finished",position=a.duration))
        }
        return NovaFeed(rankedPrograms(entries, hidden, 1760000001000L))
    }
}
