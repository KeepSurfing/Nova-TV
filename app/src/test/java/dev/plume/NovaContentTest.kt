package dev.plume

import org.junit.Assert.*
import org.junit.Test
import java.net.URI

class NovaContentTest {
    private val now=1_800_000_000_000L
    private val p=NovaProgram("app.one","1","A",NovaProgram.Source.WATCH_NEXT,contentId="A",continueType=0,mediaType=0)
    @Test fun explicitContinueCanLackProgressAndKeepNearEnd() {
        val a=p.copy(position=98,duration=100)
        assertEquals(listOf(a),rankedPrograms(listOf(a),emptySet(),now))
        assertEquals(null,p.progress)
        assertEquals(listOf(p),rankedPrograms(listOf(p),emptySet(),now))
        assertEquals(null,p.copy(position=-1,duration=20).minutesLeft)
        assertEquals(2L,p.copy(position=0,duration=61000).minutesLeft)
    }
    @Test fun suggestionsLiveTrailersAndFinishedNeverAppear() {
        val bad=listOf(p.copy(continueType=1),p.copy(continueType=null),p.copy(live=true),p.copy(mediaType=4),p.copy(position=10,duration=10))
        assertTrue(rankedPrograms(bad,emptySet(),now).isEmpty())
    }
    @Test fun channelNeedsActualPlaybackAndKeepsNearCompleteEntries() {
        val c=p.copy(source=NovaProgram.Source.CHANNEL,position=96,duration=100)
        assertEquals(listOf(c),rankedPrograms(listOf(c),emptySet(),now,98))
        assertEquals(listOf(c),rankedPrograms(listOf(c,c.copy(position=null)),emptySet(),now))
        val unknown=c.copy(duration=null)
        assertEquals(listOf(unknown),rankedPrograms(listOf(unknown),emptySet(),now))
    }
    @Test fun normalizedTimesDedupSeriesHiddenAndCap() {
        val newest=p.copy(engaged=1_799_999_999,seriesId="series")
        val old=newest.copy(contentId="other episode",engaged=1000)
        val b=p.copy(contentId="B",engaged=1_700_000_000_000)
        val future=p.copy(contentId="C",engaged=Long.MAX_VALUE)
        val d=p.copy(contentId="D",engaged=-1)
        assertEquals(listOf(newest,b,old,future,d),rankedPrograms(listOf(old,d,b,future,newest,b),emptySet(),now))
        assertEquals(listOf(newest,future,d),rankedPrograms(listOf(d,newest,b,future),setOf(b.hiddenKey),now))
    }
    @Test fun resumeSchemesAreBoundToPublishers() {
        for (raw in listOf("file:///x","content://app.one/item","http://example.com/x","https://user@example.com/a","javascript:alert(1)"))
            assertFalse(validResumeUri("app.one",URI(raw)))
        assertTrue(validResumeUri("app.one",URI("https://example.com/movie/3")))
        assertTrue(validResumeUri("com.netflix.ninja",URI("nflx://item/1")))
        assertFalse(validResumeUri("app.one",URI("nflx://item/1")))
    }
}
