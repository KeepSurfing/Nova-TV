package dev.plume

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class NovaObservedHistoryTest {
    private val storage=RuntimeEnvironment.getApplication().getSharedPreferences("history-test",Context.MODE_PRIVATE)
    private val history=ObservedHistory(storage)
    private val start=1_800_000_000_000L
    private val day=86_400_000L
    private val first=NovaProgram("tv.example.player","100","A series",NovaProgram.Source.WATCH_NEXT,contentId="episode:A",
        seriesId="private-series",season="1",episode="1",continueType=0,position=12000,duration=25000,
        resume="https://example.test/stream?token=private",backdrop="https://example.test/image?token=also-private")
    private val second=first.copy(rowId="101",contentId="episode:B",episode="2")
    private fun merge(rows:List<NovaProgram>,now:Long=start,hide:Set<String> = emptySet(),dismissed:Set<String> = emptySet(),
                      absent:Set<String> = emptySet(),store:ObservedHistory=history):List<NovaProgram> {
        val feed=NovaFeed(rankedPrograms(rows,hide,now,24),checked=now,publication=Publication(rows,dismissed))
        return store.merge(feed,hide,absent,24,now)
    }
    @Test fun retentionIsOptionalAndHistoricalTitlesAreDistinctSafeAndSecondary() {
        storage.edit().clear().commit()
        assertFalse(history.enabled);merge(listOf(first));assertTrue(merge(emptyList()).isEmpty())
        history.enable(true);assertEquals(14,history.days)
        assertEquals(first,merge(listOf(first)).single())
        val result=merge(listOf(second),start+1,store=ObservedHistory(storage))
        assertEquals(second,result.first());val old=result.last()
        assertEquals(first.hiddenKey,old.hiddenKey);assertEquals(start,old.observedAt)
        assertNull(old.progress);assertNull(old.position);assertNull(old.resume);assertTrue(old.images(true).isEmpty())
        assertFalse(storage.all.toString().contains("token="));assertFalse(storage.all.toString().contains("private-series"))
        assertFalse(storage.all.toString().contains("episode:A"))
        val current=first.copy(position=15000,rowId="200")
        assertEquals(current,merge(listOf(current,second),start+2).single {it.hiddenKey==first.hiddenKey})
        assertFalse(String(SettingsTransfer.encode(storage.all)).contains(first.title))
        history.enable(false);assertFalse(storage.contains("entries"))
    }

    @Test fun completionDismissalHideAndPublishedNextPreventHistoricalResurrection() {
        storage.edit().clear().commit();history.enable(true)
        fun record(){merge(listOf(first))}
        record();merge(listOf(first.copy(position=first.duration)));assertTrue(merge(emptyList()).isEmpty())
        record();merge(emptyList(),dismissed=setOf(first.hiddenKey));assertTrue(merge(emptyList()).isEmpty())
        record();merge(listOf(first),hide=setOf(first.hiddenKey));assertTrue(merge(emptyList()).isEmpty())
        record();merge(listOf(first.copy(continueType=3)));assertTrue(merge(emptyList()).isEmpty())
        record();assertEquals(1,merge(listOf(second.copy(continueType=1))).size);assertTrue(merge(emptyList()).isEmpty())
        merge(listOf(first,second.copy(continueType=1)));assertTrue(merge(emptyList()).isEmpty())
        record();val unrelated=second.copy(seriesId="unrelated",continueType=1)
        assertEquals(2,merge(listOf(unrelated)).size)
        history.forget(first.hiddenKey);assertTrue(merge(emptyList()).isEmpty())
        merge(listOf(first.copy(contentId=null)));assertTrue(merge(emptyList()).isEmpty())
    }

    @Test fun retentionSurvivesRestartWithinBoundsAndClearsOnLossOfAuthority() {
        storage.edit().clear().commit();history.enable(true);history.keep(7)
        merge(listOf(first),start)
        assertTrue(merge(emptyList(),start+6*day).isNotEmpty());assertTrue(merge(emptyList(),start+7*day).isEmpty())
        for(i in 0..55) merge(listOf(first.copy(contentId="entry-"+i)),start+i)
        assertEquals(ObservedHistory.LIMIT,org.json.JSONArray(storage.getString("entries","[]")).length())
        val absent=setOf(first.pkg)
        merge(emptyList(),start+100,absent=absent);assertFalse(storage.contains("entries"))
        merge(listOf(first));history.uninstall(first.pkg);assertTrue(merge(emptyList()).isEmpty())
        merge(listOf(first));history.merge(NovaFeed(emptyList(),ListingStatus.RESTRICTED),emptySet(),emptySet(),12,start)
        assertFalse(storage.contains("entries"))
        merge(listOf(first));history.clear();assertTrue(merge(emptyList()).isEmpty())
    }

    @Test fun consecutivePublicationsCountAddsRemovalsAndChangesByPublisher() {
        val comparison=PublicationComparison()
        val other=first.copy(pkg="another.app")
        comparison.accept(Publication(listOf(first,second,other)),100)
        assertTrue(comparison.latest.isEmpty())
        val update=second.copy(position=15000)
        val new=first.copy(rowId="102",contentId="c")
        val latest=Publication(listOf(new,update))
        comparison.accept(latest,200)
        assertEquals(PublicationDelta(2,2,1,1,1),comparison.latest[first.pkg])
        assertEquals(PublicationDelta(1,0,0,1,0),comparison.latest[other.pkg])
        comparison.accept(latest,300)
        assertEquals(PublicationDelta(2,2,0,0,0),comparison.latest[first.pkg]);assertEquals(200L,comparison.changedAt)
        comparison.accept(Publication(emptyList()),400)
        comparison.accept(Publication(emptyList()),500)
        assertTrue(comparison.hasComparison);assertTrue(comparison.latest.isEmpty())
        assertEquals(500L,comparison.refreshedAt);assertEquals(400L,comparison.changedAt)
        comparison.clear();assertTrue(comparison.lastChange.isEmpty());assertFalse(comparison.hasComparison)
    }
}
