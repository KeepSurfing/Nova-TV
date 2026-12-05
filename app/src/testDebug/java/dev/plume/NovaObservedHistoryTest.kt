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
        val feed=NovaFeed(rankedPrograms(rows,hide,now,24),checked=now,publication=Publication(rows,dismissed,rankedPrograms(rows,hide,now,24)))
        return store.merge(feed,hide,absent,24,now)
    }
    @Test fun retentionIsOptionalAndHistoricalTitlesAreDistinctSafeAndSecondary() {
        storage.edit().clear().commit()
        assertFalse(history.enabled);merge(listOf(first));assertTrue(merge(emptyList()).isEmpty())
        history.enable(true);assertEquals(30,history.days)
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
        // A watch list entry says nothing about the end of the title: the resume point is kept.
        record();merge(listOf(first.copy(continueType=3)));assertEquals(1,merge(emptyList()).size);history.clear()
        record();assertEquals(1,merge(listOf(second.copy(continueType=1))).size);assertTrue(merge(emptyList()).single().observedOffer);history.clear()
        // A pending offer leaves the episode in progress as the resume point.
        merge(listOf(first,second.copy(continueType=1)));assertEquals(first.episode,merge(emptyList()).single().episode);history.clear()
        record();val unrelated=second.copy(seriesId="unrelated",continueType=1)
        assertEquals(2,merge(listOf(unrelated)).size)
        history.forget(first.hiddenKey);assertTrue(merge(emptyList()).none {it.archiveKey==first.archiveKey});history.clear()
        merge(listOf(first.copy(contentId=null,seriesId=null)));assertTrue(merge(emptyList()).isEmpty())
        val numbered=first.copy(contentId=null)
        merge(listOf(numbered));assertEquals(numbered.archiveKey,merge(emptyList()).single().archiveKey)
        assertEquals(1,merge(listOf(numbered.copy(rowId="changed"))).size)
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

    @Test fun archivePrecedesHomeLimitKeepsEngagementAndSurvivesUnavailableRead() {
        storage.edit().clear().commit();history.enable(true);history.resize(96);history.keep(90)
        val a=(1..30).map {first.copy(contentId="public-"+it,rowId=it.toString(),title="Episode "+it)}
        fun publish(items:List<NovaProgram>,at:Long):List<NovaProgram> {
            var published:Publication?=null
            val subset=rankedPrograms(items,emptySet(),at,6) {current,candidates->published=Publication(items,emptySet(),current,candidates)}
            return ObservedHistory(storage).merge(NovaFeed(subset,checked=at,publication=published),emptySet(),emptySet(),6,at)
        }
        assertEquals(30,publish(a,start).size)
        publish(a,start+day)
        val newer=second.copy(contentId="different",rowId="500",engaged=start+2*day)
        val combined=publish(listOf(newer),start+2*day)
        assertEquals(newer,combined.first());assertEquals(31,combined.size)
        assertEquals(start,combined.last().engaged)
        val inaccessible=history.merge(NovaFeed(emptyList(),ListingStatus.UNAVAILABLE),emptySet(),emptySet(),6,start+3*day)
        assertEquals(31,inaccessible.size);assertTrue(inaccessible.all {it.observedAt!=null})
        val again=publish(a.map {it.copy(rowId="new"+it.rowId)},start+3*day)
        assertEquals(31,again.size);assertEquals(30,again.count {it.observedAt==null})
        history.resize(24);assertEquals(24,history.counts().values.sum())
    }

    @Test fun removedHistoryRequiresFreshEngagementToBeArchivedAgain(){
        storage.edit().clear().commit();history.enable(true)
        val now=System.currentTimeMillis()
        merge(listOf(first),now);merge(emptyList(),now);history.forget(first.hiddenKey)
        assertEquals(first,merge(listOf(first),now+1).single())
        assertTrue(merge(emptyList(),now+2).isEmpty())
        merge(listOf(first.copy(position=16000)),now+3)
        assertNotNull(merge(emptyList(),now+4).single().observedAt)
        history.forget(first.hiddenKey);history.enable(false);assertFalse(storage.contains("removed"))
    }

    @Test fun onlyCanonicalCatalogueIdentifiersCanRebuildPublisherPages() {
        storage.edit().clear().commit();history.enable(true)
        val url="https://www.netflix.com/title/123456"
        val p=first.copy(pkg=preferredPackages[0],resume=url)
        merge(listOf(p));assertEquals(url,merge(emptyList()).single().resume)
        merge(listOf(p.copy(resume=url+"?session=secret")));assertNull(merge(emptyList()).single().resume)
        assertFalse(storage.all.toString().contains("https://"))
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
