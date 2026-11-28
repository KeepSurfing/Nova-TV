package dev.plume

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.graphics.drawable.BitmapDrawable
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.util.concurrent.TimeUnit

/** Native Skia rendering of the actual Activity, distinct from a device framebuffer capture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaViewTest {
    @Test fun restoreSelectionAfterRecreationAndClearDemoOnLiveIntent() {
        val ctx=RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear().commit()
        fun ready(a: NovaHomeActivity) {
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(15)
            do {
                shadowOf(Looper.getMainLooper()).idle()
                if(a.loaded && a.feed.items.size==3 && a.ui.width>0) return
                Thread.sleep(20)
            } while(System.nanoTime()<end)
            error("Home failed to load")
        }
        val original=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        val first=original.get()
        val state=android.os.Bundle()
        val key: String
        try {
            ready(first)
            key=first.feed.items[1].stableKey
            assertTrue(first.ui.findViewWithTag<View>("card:"+key).requestFocus())
            original.saveInstanceState(state)
        } finally { original.pause().stop().destroy() }
        val restored=Robolectric.buildActivity(NovaHomeActivity::class.java).setup(state)
        try {
            val a=restored.get()
            ready(a)
            assertEquals(key,a.selected?.stableKey)
            assertEquals("card:"+key,a.ui.findFocus()?.tag)
            restored.newIntent(Intent(Intent.ACTION_MAIN).putExtra("nova_scenario","real"))
            assertFalse(a.demo)
            assertFalse(a.feed.items.any { it.source==NovaProgram.Source.DEMO })
            assertFalse(a.apps.any { it.component==null })
        } finally { restored.pause().stop().destroy() }
    }

    @Test
    @Config(qualifiers="en-w640dp-h360dp-land-television-xhdpi")
    fun english720p() = checkEnglishDisplay(1280,720)

    @Test
    @Config(qualifiers="en-w1920dp-h1080dp-land-television-xhdpi")
    fun english4k() = checkEnglishDisplay(3840,2160)

    @Test
    @Config(qualifiers="en-w2560dp-h1440dp-land-television-mdpi")
    fun english1440p() = checkEnglishDisplay(2560,1440)

    private fun checkEnglishDisplay(width: Int,height: Int) {
        val app=RuntimeEnvironment.getApplication()
        app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear()
            .putString("language","en").putBoolean("reduced",true).commit()
        val controller=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        val activity=controller.get()
        try {
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(15)
            do {
                shadowOf(Looper.getMainLooper()).idle()
                if (activity.loaded && activity.ui.width>0) break
                Thread.sleep(20)
            } while(System.nanoTime()<end)
            val stage=activity.ui
            assertEquals(width,stage.width)
            assertEquals(height,stage.height)
            assertEquals("Resume",stage.findViewWithTag<android.widget.TextView>("hero").text)
            assertEquals(3,activity.feed.items.size)
            val all=stage.findViewWithTag<View>("all")
            assertTrue(all.right<=width-stage.px(NovaDesign.edge) && all.bottom<height)
            val out=File("build/reports/nova-views").apply { mkdirs() }
            val endArt=System.nanoTime()+TimeUnit.SECONDS.toNanos(10)
            while((stage.getChildAt(0).tag!=activity.selected?.stableKey || activity.feed.items.any { stage.findViewWithTag<ImageView>("art:"+it.stableKey)?.drawable !is BitmapDrawable }) && System.nanoTime()<endArt) {
                shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(15)
            }
            assertEquals(activity.selected?.stableKey,stage.getChildAt(0).tag)
            val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
            stage.draw(Canvas(bitmap))
            File(out,"home-${width}x${height}.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            bitmap.recycle()
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun renderAndNavigate() {
        val ctx=RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear().putBoolean("reduced",true).commit()
        val controller=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        val a=controller.get()
        val out=File("build/reports/nova-views").apply { mkdirs() }
        fun settle(check: ()->Boolean) {
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(25)
            while(System.nanoTime()<end) {
                shadowOf(Looper.getMainLooper()).idle()
                if (check()) return
                Thread.sleep(20)
            }
            assertTrue("View state did not settle",check())
        }
        fun layout(v: View,w: Int,h: Int) {
            v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY))
            v.layout(0,0,w,h)
        }
        fun write(view: View,name: String) {
            assertTrue(view.width>0 && view.height>0)
            val bmp=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            File(out,"$name.png").outputStream().use { assertTrue(bmp.compress(Bitmap.CompressFormat.PNG,100,it)) }; bmp.recycle()
        }
        fun snap(name: String) {
            if (a.page == "home") settle { a.feed.items.all { p ->
                p.artwork == null || a.ui.findViewWithTag<ImageView>("art:"+p.stableKey)?.drawable is BitmapDrawable
            } }
            layout(a.ui,1920,1080); write(a.ui,name)
        }
        fun waitHero() {
            settle { val hero=a.ui.getChildAt(0) as? ImageView; hero?.drawable is BitmapDrawable && hero.tag==a.selected?.stableKey }
        }
        try {
            layout(a.window.decorView,1920,1080)
            settle { a.loaded && a.ui.width>0 && a.feed.items.size==3 }
            waitHero()
            a.ui.findViewWithTag<View>("hero").requestFocus(); snap("home")
            val keys=a.feed.items.map { "card:"+it.stableKey }
            keys.forEachIndexed { i,key ->
                val v=a.ui.findViewWithTag<View>(key)
                assertTrue(v.requestFocus()); assertEquals(key,"card:"+a.selected!!.stableKey)
                waitHero(); snap("focus-"+(i+1))
            }
            val last=requireNotNull(a.ui.findFocus())
            for (i in 0..12) for (dir in listOf(View.FOCUS_LEFT,View.FOCUS_RIGHT))
                assertTrue(requireNotNull(a.ui.findFocus()).focusSearch(dir).requestFocus())
            assertEquals(last.tag,requireNotNull(a.ui.findFocus()).tag)
            requireNotNull(a.ui.findFocus()).performLongClick()
            val modal=ShadowDialog.getLatestDialog(); assertTrue(modal.isShowing)
            val panel=modal.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0)
            layout(panel,680,420); write(panel,"context-menu"); modal.dismiss()
            a.read(); settle { !a.isFinishing }; assertEquals(last.tag,requireNotNull(a.ui.findFocus()).tag)
            for((i,pkg) in preferredPackages.withIndex()) {
                assertTrue(a.ui.findViewWithTag<View>("dock:"+pkg).requestFocus()); snap("dock-"+i)
            }
            a.go("apps"); snap("apps")
            val missing=a.ui.findViewWithTag<View>("app:demo.studio"); missing.requestFocus(); snap("apps-fallback")
            missing.performLongClick(); val appMenu=ShadowDialog.getLatestDialog()
            assertTrue(appMenu.isShowing)
            val hide=appMenu.window!!.decorView.findViewWithTag<View>("menu:1")
            hide.performClick(); assertNull(a.ui.findViewWithTag<View>("app:demo.studio"))
            a.ui.findViewWithTag<View>("library:hidden").performClick()
            assertNotNull(a.ui.findViewWithTag<View>("app:demo.studio"))
            a.ui.findViewWithTag<View>("library:all").performClick()
            for (page in listOf("settings","nba")) { a.go(page); snap(page) }
            a.nba.select(java.time.LocalDate.of(2026,11,28)); snap("nba")
            val live=a.nba.board.games.first { it.state==GameState.LIVE }
            val game=a.ui.findViewWithTag<View>("game:"+live.id)
            assertTrue(game.requestFocus()); snap("nba-live")
            val recorded=a.nba.board
            a.nba.emit(recorded.copy(games=recorded.games.map { if(it.id==live.id) it.copy(awayScore=29) else it }))
            assertSame(game,a.ui.findFocus()); assertTrue(game.contentDescription.contains("29 – 24"))
            a.nba.emit(recorded.copy(games=recorded.games.map { if(it.id==live.id) it.copy(state=GameState.FINAL) else it }))
            assertEquals("game:"+live.id,a.ui.findFocus().tag)
            a.nba.emit(recorded)
            val liveCard=a.ui.findViewWithTag<View>("game:"+live.id)
            fun sheet(name: String) {
                val dialog=ShadowDialog.getLatestDialog(); assertTrue(dialog.isShowing)
                val view=dialog.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0)
                val width=a.ui.px(680)
                view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(a.ui.px(800),View.MeasureSpec.AT_MOST))
                view.layout(0,0,width,view.measuredHeight); write(view,name); dialog.dismiss()
            }
            liveCard.performClick(); sheet("nba-broadcasters")
            a.ui.findViewWithTag<View>("nba:filter:upcoming").performClick(); snap("nba-upcoming")
            a.ui.findViewWithTag<View>("game:"+a.nba.board.games.first { it.state==GameState.UPCOMING }.id).performClick(); sheet("nba-details")
            a.nba.filter="all"; a.prefs.edit().putBoolean("nba_protect",true).apply(); a.draw(); snap("nba-protected")
            assertFalse(a.ui.findViewWithTag<View>("game:"+live.id).contentDescription.contains("27 – 24"))
            a.toggleDemo("nba_stale"); settle { a.loaded }; a.go("nba"); snap("nba-stale")
            a.toggleDemo("nba_empty"); settle { a.loaded }; a.go("nba"); snap("nba-empty")
            a.toggleDemo("episodes"); settle { a.loaded }; snap("mixed")
            val next=a.feed.items.first { it.isEpisodeOffer }
            a.ui.findViewWithTag<View>("card:"+next.stableKey).requestFocus(); waitHero(); snap("next-episode")
            for (mode in listOf("empty","denied","missing","offline","long","slow","invalid")) {
                a.toggleDemo(mode); settle { a.loaded }
                if (mode!="missing" && a.selected!=null) waitHero()
                snap(mode)
            }
            a.prefs.edit().putBoolean("glass",true).commit()
            a.toggleDemo("cinema"); settle { a.loaded }; waitHero(); snap("glass")
            val capture=File("../.gradle/nba-qa")
            if(capture.isDirectory) {
                // Optional render of a recorded provider response. Air-gapped CI still exercises the fixture suite.
                val cache=SportsCache(File(a.cacheDir,"nba-v2"))
                fun seed(url: String): SportsFile {
                    val hash=java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
                    val file=File(capture,"$hash.raw")
                    return SportsFile(file.readBytes(),file.lastModified()).also { cache.save(url,it) }
                }
                listOf("20261127","20261128").forEach { date ->
                    val data=seed(CueSports.BASE+"/basketball/nba/scoreboard?dates="+date)
                    parseNba(data.bytes.toString(Charsets.UTF_8)).flatMap { listOfNotNull(it.away.logo,it.home.logo) }.distinct().forEach(::seed)
                }
                a.prefs.edit().putBoolean("nba_protect",false).putBoolean("nba_network",false).apply()
                a.toggleDemo("real"); settle { a.loaded }
                a.nba.filter="upcoming"; a.nba.day=java.time.LocalDate.of(2026,11,28); a.go("nba")
                settle { a.nba.board.games.any { it.id=="401910046" } }
                val real=a.ui.findViewWithTag<View>("game:401910046")
                assertTrue(real.requestFocus())
                fun loadedImages(v: View): Int = when(v) {
                    is ImageView -> if(v.drawable is BitmapDrawable) 1 else 0
                    is android.view.ViewGroup -> (0 until v.childCount).sumOf { loadedImages(v.getChildAt(it)) }
                    else -> 0
                }
                settle { loadedImages(real)>=2 }
                snap("nba-published")
            }
            val foreign=Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://example.com")).setPackage("other.app").toUri(Intent.URI_INTENT_SCHEME)
            assertNull(safeResume("app.one",foreign))
            val unsafe=Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://example.com")).putExtra("tracking","opaque")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).toUri(Intent.URI_INTENT_SCHEME)
            val safe=safeResume("app.one",unsafe)!!
            assertNull(safe.extras); assertEquals(0,safe.flags); assertEquals("app.one",safe.`package`)
        } finally { controller.pause().stop().destroy() }
    }
}
