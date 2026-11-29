package dev.plume

import android.content.*
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.CancellationSignal
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class NovaProviderTest {
    private class Listings(var deny: Boolean = false) : ContentProvider() {
        val queries = mutableListOf<Uri>()
        var empty=false
        var unavailable=false
        var partialSchema=false
        override fun onCreate() = true
        override fun query(uri: Uri,p: Array<out String>?,where: String?,args: Array<out String>?,sort: String?): Cursor {
            queries += uri
            if (deny) throw SecurityException()
            val columns=p ?: error("Expected a narrow projection")
            if(unavailable) throw IllegalStateException("offline provider")
            if(partialSchema && "series_id" in columns) throw IllegalArgumentException("unknown column")
            val result=MatrixCursor(columns)
            if(empty) return result
            fun row(vararg fields: Pair<String,Any?>) {
                val values=mapOf(*fields)
                result.addRow(columns.map { values[it] }.toTypedArray())
            }
            when (uri.pathSegments.first()) {
                "channel" -> {
                    row("_id" to 9,"package_name" to "app.two","display_name" to "Reprendre la lecture")
                    row("_id" to 10,"package_name" to "app.ad","display_name" to "Featured")
                }
                "watch_next_program" -> {
                    row("package_name" to "app.one","title" to "Published","content_id" to "stable","watch_next_type" to 0,"type" to 0)
                    row("package_name" to "app.one","title" to "Suggestion","watch_next_type" to 1)
                }
                "preview_program" -> {
                    row("package_name" to "app.two","title" to "Episode","last_playback_position_millis" to 120000,"type" to 3)
                    row("package_name" to "app.other","title" to "Wrong owner","last_playback_position_millis" to 120000)
                }
            }
            return result
        }
        override fun insert(u:Uri,v:ContentValues?):Uri?=null
        override fun update(u:Uri,v:ContentValues?,w:String?,s:Array<out String>?)=0
        override fun delete(u:Uri,w:String?,s:Array<out String>?)=0
        override fun getType(u:Uri):String?=null
    }
    @Test fun unavailableReadPreservesOnlyVisibleRealEntriesUntilAnAuthoritativeRead() {
        val row=NovaProgram("com.netflix.ninja","1","Episode",NovaProgram.Source.WATCH_NEXT,continueType=0,mediaType=27)
        val prime=row.copy(pkg="com.amazon.amazonvideo.livingroom",rowId="2")
        val results=rankedPrograms(listOf(row,prime),emptySet(),1000)
        assertEquals(2,results.size)
        val previous=NovaFeed(results)
        val failure=NovaFeed(emptyList(),ListingStatus.UNAVAILABLE)
        val recovered=failure.recover(previous,setOf(prime.hiddenKey),12)
        assertEquals(listOf(row),recovered.items);assertTrue(recovered.stale)
        for(status in listOf(ListingStatus.EMPTY,ListingStatus.RESTRICTED,ListingStatus.PRIVATE))
            assertTrue(NovaFeed(emptyList(),status).recover(previous,emptySet(),12).items.isEmpty())
    }

    @Test fun sameResolverAsLiveHomeReadsAndFiltersBothPublishedSources() {
        val fake=Listings()
        ShadowContentResolver.registerProviderInternal("android.media.tv",fake)
        val provider=NovaProvider(RuntimeEnvironment.getApplication())
        val data=provider.read(emptySet(), CancellationSignal(),98)
        assertEquals(listOf("Published","Episode"),data.items.map { it.title })
        assertEquals(NovaProgram.Source.CHANNEL,data.items.last().source)
        assertNull(data.items.last().minutesLeft)
        assertEquals(1,fake.queries.count { it.pathSegments.first()=="preview_program" })
        assertEquals(2,data.counts["watch"])
        assertEquals(2,data.counts["preview"])
        assertEquals(3,data.counts["normalized"])
        assertEquals(1,data.counts["why:app.one:no_resume"])
        fake.partialSchema=true
        assertEquals(data.items,provider.read(emptySet(),CancellationSignal(),12).items)
        val firstCount=fake.queries.size
        assertEquals(data.items,provider.read(emptySet(),CancellationSignal(),12).items)
        assertEquals(3,fake.queries.size-firstCount)
        fake.empty=true
        val empty=provider.read(emptySet(),CancellationSignal(),12)
        assertEquals(ListingStatus.EMPTY,empty.status)
        assertEquals(ListingStatus.READY,empty.watchAccess)
        fake.unavailable=true
        assertEquals(ListingStatus.UNAVAILABLE,provider.read(emptySet(),CancellationSignal(),12).status)
        fake.deny=true
        assertEquals(ListingStatus.RESTRICTED,provider.read(emptySet(),CancellationSignal(),98).status)
    }
}
