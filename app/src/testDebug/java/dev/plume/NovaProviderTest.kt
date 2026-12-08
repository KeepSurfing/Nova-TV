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
        var red=false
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
            if(red) {
                val prime="com.amazon.amazonvideo.livingroom";val netflix="com.netflix.ninja"
                when(uri.pathSegments.first()) {
                    "channel"->row("_id" to 12,"package_name" to netflix,"display_name" to "Popular on Netflix")
                    "watch_next_program"->for(i in 1..2) row("package_name" to prime,"title" to "Entry $i","content_id" to i.toString(),"watch_next_type" to 0,"type" to 0)
                    "preview_program"->row("package_name" to netflix)
                }
                return result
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

    @Test fun netflixRecommendationsAreCountedOnlyOnRequestWhileBothPrimeRowsRemain() {
        val fake=Listings().apply { red=true }
        ShadowContentResolver.registerProviderInternal("android.media.tv",fake)
        val p=NovaProvider(RuntimeEnvironment.getApplication());val data=p.read(emptySet(),CancellationSignal(),12)
        assertEquals(ListingStatus.READY,data.watchAccess)
        assertEquals(2,data.items.count { it.pkg=="com.amazon.amazonvideo.livingroom" })
        assertEquals(0,data.counts["watch:com.netflix.ninja"] ?: 0)
        assertEquals(1,data.counts["channels:com.netflix.ninja"])
        assertFalse(fake.queries.any { it.pathSegments.first()=="preview_program" })
        assertEquals(PreviewCounts("ok",mapOf("com.netflix.ninja" to (1 to 1))),p.previewCounts(CancellationSignal()))
        fake.deny=true;assertEquals(PreviewCounts("permission"),p.previewCounts(CancellationSignal()))
    }

    @Test @Config(qualifiers="fr-w960dp-h540dp-land-television-xhdpi") @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun diagnosticsCountPreviewsByAppOnRequest() {
        ShadowContentResolver.registerProviderInternal("android.media.tv",Listings().apply {red=true})
        org.robolectric.Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions("android.permission.READ_TV_LISTINGS")
        val ctrl=org.robolectric.Robolectric.buildActivity(NovaHomeActivity::class.java,Intent().putExtra("nova_scenario","real")).setup()
        try {
            val a=ctrl.get();val looper=org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
            fun waitFor(condition:()->Boolean) {
                val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(8)
                while(System.nanoTime()<end && !condition()) {looper.idle();Thread.sleep(10)}
                assertTrue(condition())
            }
            waitFor {a.loaded}
            a.go("diag:watch");looper.idle()
            assertTrue(a.ui.findViewWithTag<android.view.View>("diag-action:1").performClick())
            waitFor {a.previewCounts!=null}
            assertEquals(PreviewCounts("ok",mapOf("com.netflix.ninja" to (1 to 1))),a.previewCounts)
            fun texts(v:android.view.View):List<String> = when(v) {
                is android.widget.TextView->listOf(v.text.toString())
                is android.view.ViewGroup->(0 until v.childCount).flatMap {texts(v.getChildAt(it))}
                else->emptyList()
            }
            val shown=texts(a.ui)
            assertTrue(shown.any {it.trim()=="com.amazon.amazonvideo.livingroom"})
            assertTrue("0 / 0" in shown);assertTrue("1 / 1" in shown)
            var last=0;while(a.ui.findViewWithTag<android.view.View>("diag-line:${last+1}")!=null) last++
            a.ui.findViewWithTag<android.view.View>("diag-line:$last").requestFocus();looper.idleFor(java.time.Duration.ofSeconds(1))
            val root=a.window.decorView
            val bitmap=android.graphics.Bitmap.createBitmap(root.width,root.height,android.graphics.Bitmap.Config.ARGB_8888);root.draw(android.graphics.Canvas(bitmap))
            val file=java.io.File("build/reports/nova-views/diagnostics-previews.png");file.parentFile!!.mkdirs()
            file.outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test @Config(qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
    fun settingsConsentAndProviderRefreshDriveTheHistoricalCardAndRemoval() {
        val fake=Listings().apply {red=true}
        ShadowContentResolver.registerProviderInternal("android.media.tv",fake)
        val app=RuntimeEnvironment.getApplication()
        val prime=preferredPackages[1]
        val info=android.content.pm.ApplicationInfo().apply {packageName=prime;enabled=true}
        org.robolectric.Shadows.shadowOf(app.packageManager).installPackage(android.content.pm.PackageInfo().apply {
            packageName=prime;applicationInfo=info
        })
        val ctrl=org.robolectric.Robolectric.buildActivity(NovaHomeActivity::class.java,Intent().putExtra("nova_scenario","real")).setup()
        try {
            val a=ctrl.get()
            fun waitFor(condition:()->Boolean) {
                val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(8)
                while(System.nanoTime()<end){
                    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                    if(condition())return
                    Thread.sleep(10)
                }
                assertTrue(condition())
            }
            fun option(i:Int) {assertTrue(a.dialog!!.window!!.decorView.findViewWithTag<android.view.View>("menu:"+i).performClick())}
            waitFor {a.loaded && a.feed.items.size==2}
            a.go("settings");a.ui.findViewWithTag<android.view.View>("history").performClick();a.ui.findViewWithTag<android.view.View>("history:enable").performClick()
            waitFor {a.history.packages().contains(prime)}
            fake.empty=true;a.read()
            waitFor {a.feed.items.size==2 && a.feed.items.all {it.observedAt!=null}}
            val old=a.feed.items.first()
            assertTrue(a.meta(old).contains("Dernière reprise connue"));assertNull(old.resume)
            a.resume(old);assertEquals("observed_app",a.lastPlayback!!.reason);assertFalse(a.lastPlayback!!.usedLink)
            a.itemMenu(old);option(1);assertEquals(1,a.feed.items.size)
            fake.empty=false;a.read();waitFor {a.feed.items.size==2 && a.feed.items.all {it.observedAt==null}}
            fake.deny=true;a.read()
            waitFor {a.feed.watchAccess==ListingStatus.RESTRICTED}
            assertTrue(a.history.packages().isEmpty());assertTrue(a.comparison.latest.isEmpty())
        } finally {ctrl.pause().stop().destroy()}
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
