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
        override fun onCreate() = true
        override fun query(uri: Uri,p: Array<out String>?,where: String?,args: Array<out String>?,sort: String?): Cursor {
            queries += uri
            if (deny) throw SecurityException()
            val columns=p ?: error("Expected a narrow projection")
            val result=MatrixCursor(columns)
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
    @Test fun sameResolverAsLiveHomeReadsAndFiltersBothPublishedSources() {
        val fake=Listings()
        ShadowContentResolver.registerProviderInternal("android.media.tv",fake)
        val provider=NovaProvider(RuntimeEnvironment.getApplication())
        val data=provider.read(emptySet(), CancellationSignal(),98)
        assertEquals(listOf("Published","Episode"),data.items.map { it.title })
        assertEquals(NovaProgram.Source.CHANNEL,data.items.last().source)
        assertNull(data.items.last().minutesLeft)
        assertEquals(1,fake.queries.count { it.pathSegments.first()=="preview_program" })
        fake.deny=true
        assertEquals(ListingStatus.RESTRICTED,provider.read(emptySet(),CancellationSignal(),98).status)
    }
}
