package dev.plume

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.CancellationSignal
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/**
 * The Continue Watching merge across successive publications: what a publisher stops showing, for instance after
 * a change of streaming profile, stays reachable until the viewer removes it, it ends or it expires.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class NovaHistoryRegressionTest {
    private val storage=RuntimeEnvironment.getApplication().getSharedPreferences("history-regression",Context.MODE_PRIVATE)
    private val history=ObservedHistory(storage)
    // Removals are dated with the real clock.
    private val start=System.currentTimeMillis()
    private val day=86_400_000L
    private val prime="com.amazon.amazonvideo.livingroom"

    @Before fun fresh() { storage.edit().clear().commit();history.enable(true) }

    private fun series(name:String,episode:Int=1,position:Long=12_000,type:Int=0)=NovaProgram(prime,"row-"+name,"Series "+name,
        NovaProgram.Source.WATCH_NEXT,contentId="id-"+name+"-"+episode,seriesId="series-"+name,season="1",episode=episode.toString(),
        continueType=type,mediaType=3,position=position,duration=100_000,episodeTitle="Chapter "+episode)

    private fun publish(rows:List<NovaProgram>,at:Long,dismissed:Set<String> = emptySet(),partial:Boolean=false,store:ObservedHistory=history):List<NovaProgram> {
        var publication:Publication?=null
        val shown=rankedPrograms(rows,emptySet(),at,12) {current,all->publication=Publication(rows,dismissed,current,all,partial)}
        return store.merge(NovaFeed(shown,if(shown.isEmpty()) ListingStatus.EMPTY else ListingStatus.READY,checked=at,publication=publication),
            emptySet(),emptySet(),12,at)
    }
    private fun List<NovaProgram>.titles()=map {it.title}.toSet()

    @Test fun successiveSnapshotsAccumulateSurviveARestartAndHonourADismissal() {
        publish(listOf(series("A"),series("B")),start)
        val b=publish(listOf(series("C"),series("D")),start+day)
        assertEquals(setOf("Series A","Series B","Series C","Series D"),b.titles())
        assertEquals(listOf("Series C","Series D"),b.take(2).map {it.title}.sorted())
        val c=publish(listOf(series("A",position=60_000)),start+2*day)
        assertEquals(4,c.size)
        val a=c.single {it.title=="Series A"}
        assertNull("the current publication wins",a.observedAt);assertEquals(60_000L,a.position);assertEquals("Series A",c.first().title)
        // Restart: another store over the same preferences.
        val restarted=ObservedHistory(storage)
        val after=publish(emptyList(),start+3*day,store=restarted)
        assertEquals(setOf("Series A","Series B","Series C","Series D"),after.titles())
        assertTrue(after.all {it.observedAt!=null && it.progress==null})
        assertEquals("Chapter 1",after.single {it.title=="Series B"}.episodeTitle)
        restarted.forget(after.single {it.title=="Series B"}.hiddenKey)
        assertFalse("Series B" in publish(emptyList(),start+3*day+1,store=restarted).titles())
        // The publisher replaying the same withdrawn row later does not bring it back into the history.
        publish(listOf(series("B")),start+4*day,store=restarted)
        assertFalse("Series B" in publish(emptyList(),start+5*day,store=restarted).titles())
    }

    @Test fun aWatchListEntryFromAnotherProfileKeepsTheResumePoint() {
        publish(listOf(series("A")),start)
        val other=publish(listOf(series("A",type=3,position=0)),start+day)
        assertEquals("Series A",other.single().title);assertNotNull(other.single().observedAt)
    }

    @Test fun aCompletedEpisodeLeavesTheHistory() {
        publish(listOf(series("A")),start)
        assertTrue(publish(listOf(series("A",position=100_000)),start+day).isEmpty())
        assertTrue(publish(emptyList(),start+2*day).isEmpty())
    }

    @Test fun aNextEpisodeOfferReplacesTheEarlierOneButNotAnEpisodeStillInProgress() {
        publish(listOf(series("A",1)),start)
        publish(listOf(series("A",2,type=1,position=0)),start+day)
        assertEquals(listOf("2"),publish(emptyList(),start+2*day).map {it.episode})
        history.clear()
        publish(listOf(series("B",1),series("B",2,type=1,position=0)),start)
        assertEquals("the episode in progress stays the resume point",listOf("1"),publish(emptyList(),start+day).map {it.episode})
    }

    @Test fun aReadThatFailsOrComesBackEmptyErasesNothing() {
        publish(listOf(series("A"),series("B")),start)
        assertEquals(2,publish(emptyList(),start+day).size)
        val failed=history.merge(NovaFeed(emptyList(),ListingStatus.UNAVAILABLE),emptySet(),emptySet(),12,start+day)
        assertEquals(2,failed.size)
        // One refused preview channel while Watch Next answers is not a withdrawn permission.
        val partly=history.merge(NovaFeed(emptyList(),ListingStatus.RESTRICTED,access=ListingStatus.RESTRICTED,watchAccess=ListingStatus.READY),
            emptySet(),emptySet(),12,start+day)
        assertEquals(2,partly.size);assertTrue(history.enabled);assertEquals(2,history.counts().values.sum())
        history.merge(NovaFeed(emptyList(),ListingStatus.RESTRICTED),emptySet(),emptySet(),12,start+day)
        assertTrue(history.counts().isEmpty())
    }

    @Test fun aPartialReadStillRecordsWhatWatchNextPublished() {
        val kept=publish(listOf(series("A")),start,partial=true)
        assertNull(kept.single().observedAt)
        assertEquals(setOf("Series A","Series B"),publish(listOf(series("B")),start+day,partial=true).titles())
    }

    @Test fun aLaggingClockKeepsTheHistoryAndRetentionStillApplies() {
        publish(listOf(series("A")),start)
        // After a power cut, before the clock synchronises.
        assertEquals(1,publish(emptyList(),start-400*day).size)
        history.prune(emptySet(),start-400*day)
        assertEquals(1,history.counts().values.sum())
        assertEquals(1,publish(emptyList(),start+29*day).size)
        assertTrue(publish(emptyList(),start+30*day).isEmpty())
    }

    @Test fun aPackageUpdateKeepsTheHistoryAndOnlyARemovalErasesIt() {
        publish(listOf(series("A")),start)
        // A replaced package is still installed: it is not reported absent.
        assertEquals(1,history.merge(NovaFeed(emptyList(),ListingStatus.EMPTY),emptySet(),emptySet(),12,start+day).size)
        assertTrue(history.merge(NovaFeed(emptyList(),ListingStatus.EMPTY),emptySet(),setOf(prime),12,start+day).isEmpty())
    }

    @Test fun malformedMetadataIsBoundedAndNeverBreaksTheStore() {
        val odd=series("A").copy(title="T".repeat(5_000),episodeTitle="E".repeat(5_000),season="x".repeat(500),episode="y",
            position=-5,duration=0,engaged=Long.MAX_VALUE,thumbnail="not a link",backdrop="https://"+"h".repeat(900))
        publish(listOf(odd),start)
        val card=publish(emptyList(),start+1).single()
        assertEquals(240,card.title.length);assertEquals(240,card.episodeTitle!!.length);assertNull(card.progress)
        assertTrue(card.images(true).isEmpty())
        storage.edit().putString("entries","{broken").commit()
        assertTrue(publish(emptyList(),start+2).isEmpty())
        assertEquals(1,publish(listOf(series("B")),start+3).size)
    }

    @Test fun onlyUnsignedImageAddressesAreKeptAndNeverAPlaybackLink() {
        val row=series("A").copy(thumbnail="https://images.example/I/abc._SX1280_.jpg",
            backdrop="https://images.example/wide.jpg?Expires=1&Signature=secret",poster="https://images.example/token/abc.jpg",
            resume="https://www.primevideo.com/watch?session=secret")
        publish(listOf(row),start)
        val card=publish(emptyList(),start+day).single()
        assertEquals("https://images.example/I/abc._SX1280_.jpg",card.thumbnail)
        assertNull(card.backdrop);assertNull(card.poster);assertNull(card.resume)
        assertFalse(storage.all.toString().contains("secret"))
        // A later publication without images keeps the card's picture.
        publish(listOf(row.copy(thumbnail=null,position=20_000)),start+2*day)
        assertEquals("https://images.example/I/abc._SX1280_.jpg",publish(emptyList(),start+3*day).single().thumbnail)
        for(refused in listOf("http://a.example/x.jpg","https://user@a.example/x.jpg","https://a.example/x.jpg#f","content://x/y","https://a.example/sig=abc/x.jpg"))
            assertNull(refused,ObservedHistory.keptImage(refused))
    }

    @Test fun aPublisherLinkGivesAnIdentityToARowWithoutContentId() {
        val extras=Intent(Intent.ACTION_VIEW,Uri.parse("https://app.primevideo.com/watch")).putExtra("asin","B0ABCDEFGH")
            .setPackage(prime).toUri(Intent.URI_INTENT_SCHEME)
        assertEquals("B0ABCDEFGH",publisherContentId(prime,extras))
        assertEquals("amzn1.dv.gti.1234",publisherContentId(prime,"https://app.primevideo.com/detail?gti=amzn1.dv.gti.1234"))
        assertEquals("81234567",publisherContentId("com.netflix.ninja","https://www.netflix.com/watch/81234567?trackId=1"))
        assertNull(publisherContentId(prime,"https://app.primevideo.com/watch?session=abc"))
        assertNull(publisherContentId("tv.other.app","https://example.test/watch/12345"))
        assertNull(publisherContentId(prime,"nonsense"))
        val film=NovaProgram(prime,"7","A film",NovaProgram.Source.WATCH_NEXT,continueType=0,mediaType=0,position=5_000,duration=9_000)
        assertNull(film.archiveKey)
        val known=film.copy(linkId="B0ABCDEFGH")
        publish(listOf(known),start)
        assertEquals(known.archiveKey,publish(emptyList(),start+day).single().archiveKey)
        assertNotEquals(known.archiveKey,known.copy(season="1",episode="2").archiveKey)
        assertFalse(storage.all.toString().contains("B0ABCDEFGH"))
    }

    private class Listings:ContentProvider() {
        override fun onCreate()=true
        override fun query(uri:Uri,p:Array<out String>?,where:String?,args:Array<out String>?,sort:String?):Cursor {
            val columns=p!!
            val result=MatrixCursor(columns)
            fun row(vararg fields:Pair<String,Any?>) { val values=mapOf(*fields);result.addRow(columns.map {values[it]}.toTypedArray()) }
            when(uri.pathSegments.first()) {
                "channel"->row("_id" to 9,"package_name" to "app.two","display_name" to "Reprendre la lecture")
                "preview_program"->throw IllegalStateException("channel unavailable")
                else->{
                    row("package_name" to "com.amazon.amazonvideo.livingroom","title" to "Film","watch_next_type" to 0,"type" to 0,
                        "last_playback_position_millis" to 5000,"intent_uri" to "https://app.primevideo.com/detail?asin=B0ABCDEFGH")
                    row("package_name" to "tv.unnamed","title" to "Nameless","watch_next_type" to 0,"type" to 0,"last_playback_position_millis" to 5000)
                }
            }
            return result
        }
        override fun insert(u:Uri,v:ContentValues?):Uri?=null
        override fun update(u:Uri,v:ContentValues?,w:String?,s:Array<out String>?)=0
        override fun delete(u:Uri,w:String?,s:Array<out String>?)=0
        override fun getType(u:Uri):String?=null
    }

    @Test fun aFailingResumeChannelStillGivesAPartialPublication() {
        ShadowContentResolver.registerProviderInternal("android.media.tv",Listings())
        val feed=NovaProvider(RuntimeEnvironment.getApplication()).read(emptySet(),CancellationSignal(),12)
        assertEquals(ListingStatus.UNAVAILABLE,feed.access)
        val publication=requireNotNull(feed.publication)
        assertTrue(publication.partial)
        assertEquals(2,publication.candidates.size)
        assertNotNull(publication.candidates.single {it.title=="Film"}.archiveKey)
        assertEquals(1,feed.counts["unidentified:tv.unnamed"])
        assertNull(feed.counts["unidentified:"+prime])
        history.merge(feed,emptySet(),emptySet(),12,System.currentTimeMillis())
        assertEquals(1,history.counts()[prime])
    }
}
