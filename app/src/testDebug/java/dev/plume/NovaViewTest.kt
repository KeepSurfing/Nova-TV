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
            assertTrue(stage.findViewWithTag<View>("card:"+activity.selected!!.stableKey).requestFocus());shadowOf(Looper.getMainLooper()).idle()
            assertTrue(stage.findViewWithTag<android.widget.TextView>("hero-action").text.startsWith("Resume"))
            assertEquals(3,activity.feed.items.size)
            val all=stage.findViewWithTag<View>("all")
            assertTrue(all.right<=width-stage.px(NovaDesign.edge) && all.bottom<height)
            val out=File("build/reports/nova-views").apply { mkdirs() }
            val endArt=System.nanoTime()+TimeUnit.SECONDS.toNanos(10)
            while((stage.body.getChildAt(0).tag!=activity.selected?.stableKey || activity.feed.items.any { stage.findViewWithTag<ImageView>("art:"+it.stableKey)?.drawable !is BitmapDrawable }) && System.nanoTime()<endArt) {
                shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(15)
            }
            assertEquals(activity.selected?.stableKey,stage.body.getChildAt(0).tag)
            val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
            stage.draw(Canvas(bitmap))
            File(out,"home-${width}x${height}.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            bitmap.recycle()
            if(width==3840){
                activity.prefs.edit().putInt("cinema_effect",100).apply();activity.draw()
                activity.ui.findViewWithTag<View>("card:"+activity.selected!!.stableKey).requestFocus();shadowOf(Looper.getMainLooper()).idle()
                val native=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
                activity.ui.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY))
                activity.ui.layout(0,0,width,height);activity.ui.draw(Canvas(native))
                File(out,"v60-intense-uhd.png").outputStream().use {native.compress(Bitmap.CompressFormat.PNG,100,it)};native.recycle()
            }
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun frenchClockCrossesMidnightAndTheDateCanBeHiddenIndependently() {
        val ctx=RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear().commit()
        val start=java.time.Instant.parse("2026-08-23T21:59:50Z").toEpochMilli()
        android.os.SystemClock.setCurrentTimeMillis(start)
        val screen=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=screen.get()
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10)
            while((!a.loaded || a.ui.width==0) && System.nanoTime()<end) { shadowOf(Looper.getMainLooper()).idle();Thread.sleep(10) }
            fun clocks()=(0 until a.ui.chrome.childCount).map { a.ui.chrome.getChildAt(it) }.filterIsInstance<android.widget.TextClock>()
            val date=clocks().single { it.format24Hour.toString().contains("EEEE") }
            date.timeZone="Europe/Paris"
            assertEquals("dimanche 23 août",date.text.toString())
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(20))
            assertEquals("lundi 24 août",date.text.toString())
            a.prefs.edit().putBoolean("clock_date",false).apply();a.draw()
            assertEquals(1,clocks().size)
        } finally { screen.pause().stop().destroy() }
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
                // A card the row has slid out of sight gives its picture back: only the cards that can be seen are asked for theirs.
                p.artwork == null || a.ui.findViewWithTag<ImageView>("art:"+p.stableKey)?.let {!it.getGlobalVisibleRect(android.graphics.Rect()) || it.drawable is BitmapDrawable} != false
            } }
            layout(a.ui,1920,1080); write(a.ui,name)
        }
        fun waitHero() {
            settle { val hero=a.ui.body.getChildAt(0) as? NovaBackdrop; hero?.bitmap!=null && hero.tag==a.selected?.stableKey }
        }
        try {
            layout(a.window.decorView,1920,1080)
            settle { a.loaded && a.ui.width>0 && a.feed.items.size==3 }
            snap("home-welcome")
            a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus();waitHero(); snap("home")
            a.rawBackdrop=true;a.draw()
            assertEquals(a.selected?.stableKey,a.ui.body.getChildAt(0).tag)
            a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus();waitHero();snap("v4-raw-home")
            write(a.ui.body.getChildAt(0),"v4-raw-layer")
            write(a.ui.findViewWithTag<View>("art:"+a.selected!!.stableKey),"v4-card-art")
            a.rawBackdrop=false
            for(preset in listOf("light","balanced","strong")) {
                a.prefs.edit().putString("cinema_dim",preset).apply();a.draw()
                a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus();waitHero();snap("v4-"+preset)
                if(preset=="balanced") {
                    val result=Bitmap.createBitmap(a.ui.width,a.ui.height,Bitmap.Config.ARGB_8888)
                    val c=Canvas(result)
                    (0..2).forEach { a.ui.body.getChildAt(it).draw(c) }
                    File(out,"v4-composited-layer.png").outputStream().use { result.compress(Bitmap.CompressFormat.PNG,100,it) };result.recycle()
                }
            }
            a.prefs.edit().remove("cinema_dim").apply();a.draw()
            for(level in listOf(0,55,100)){
                a.prefs.edit().putInt("cinema_effect",level).apply();a.draw()
                a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus();waitHero();snap("v60-effect-"+level)
            }
            a.ui.findViewWithTag<View>("card:"+a.feed.items[1].stableKey).requestFocus();waitHero();snap("v60-dark")
            for(page in listOf("settings:cinema","settings:history","settings:homebutton","settings:youtube","diag:hardware","diag:display")){
                a.go(page);layout(a.ui,1920,1080);write(a.ui,"v60-"+page.substringAfter(':'))
            }
            a.go("settings:walls");snap("v60-wallpapers")
            for(id in listOf("horizon","aurora")){
                val tile=a.ui.findViewWithTag<View>("wall:"+id)
                assertTrue(tile.requestFocus());assertTrue(tile.performClick())
                assertEquals(id,a.prefs.getString("neutral_wall",null));snap("v60-wall-"+id)
            }
            a.ui.findViewWithTag<View>("wall:classic").performClick()
            a.prefs.edit().remove("cinema_effect").apply();a.go("home")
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
            assertNull(a.ui.body.getChildAt(0).tag)
            a.ui.findViewWithTag<View>("nav:home").requestFocus();snap("v4-nav-neutral")
            a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus();waitHero()
            a.prefs.edit().putString("cinema_behavior","wall").apply();a.draw()
            for(tag in listOf("card:"+a.selected!!.stableKey,"all")) {
                assertTrue(a.ui.findViewWithTag<View>(tag).requestFocus());assertNull(a.ui.body.getChildAt(0).tag)
            }
            a.prefs.edit().remove("cinema_behavior").apply()
            a.go("apps"); snap("apps")
            val white=Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888).apply {
                eraseColor(android.graphics.Color.WHITE)
                val ink=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color=0xffc81c27.toInt();textSize=48f;textAlign=android.graphics.Paint.Align.CENTER
                }
                Canvas(this).drawText("Netflix",160f,106f,ink)
            }
            val appList=a.apps
            a.apps=appList.map {if(it.pkg==preferredPackages[0]) it.copy(icon=BitmapDrawable(a.resources,white),kind=AppArt.BANNER) else it}
            a.draw()
            val whiteTile=a.ui.findViewWithTag<View>("app:"+preferredPackages[0])
            assertTrue(whiteTile.requestFocus());assertTrue(whiteTile.scaleX>=1.075f);snap("v51-white-focus")
            a.apps=appList;a.draw()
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
            a.prefs.edit().putString("nba_preferred","BEIN").apply()
            liveCard.performClick();sheet("v51-nba-direct")
            a.prefs.edit().remove("nba_preferred").apply()
            a.ui.findViewWithTag<View>("nba:filter:upcoming").performClick(); snap("nba-upcoming")
            a.ui.findViewWithTag<View>("game:"+a.nba.board.games.first { it.state==GameState.UPCOMING }.id).performLongClick(); sheet("nba-details")
            a.nba.filter="all"; a.prefs.edit().putBoolean("nba_protect",true).apply(); a.draw(); snap("nba-protected")
            assertFalse(a.ui.findViewWithTag<View>("game:"+live.id).contentDescription.contains("27 – 24"))
            a.toggleDemo("nba_stale"); settle { a.loaded }; a.go("nba"); snap("nba-stale")
            a.toggleDemo("nba_empty"); settle { a.loaded }; a.go("nba"); snap("nba-empty")
            a.toggleDemo("episodes"); settle { a.loaded }; snap("mixed")
            val next=a.feed.items.first { it.isEpisodeOffer }
            a.ui.findViewWithTag<View>("card:"+next.stableKey).requestFocus(); waitHero(); snap("next-episode")
            for (mode in listOf("empty","denied","missing","offline","long","slow","invalid")) {
                a.toggleDemo(mode); settle { a.loaded }
                if (mode!="missing" && a.homeItems().isNotEmpty()) { a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus(); waitHero() }
                snap(mode)
            }
            a.prefs.edit().putBoolean("glass",true).commit()
            a.toggleDemo("cinema"); settle { a.loaded }; a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus(); waitHero(); snap("glass")
            val originals=a.feed.items
            val old=NovaProgram(preferredPackages[1],"local-fixture","Les Profondeurs",NovaProgram.Source.WATCH_NEXT,
                season="1",episode="3",observedAt=1700000000000)
            a.feed=NovaFeed(listOf(originals.first(),old));a.selected=old;a.focusKey="card:"+old.stableKey;a.draw(false)
            assertTrue(a.ui.findViewWithTag<View>("card:"+old.stableKey).requestFocus())
            assertTrue(a.meta(old).contains("Dernière reprise connue"));assertNull(old.progress)
            snap("v52-observed")
            val historicalCard=a.ui.findViewWithTag<View>("card:"+old.stableKey)
            assertTrue("The last card needs space for its focus outline",
                (historicalCard.parent as View).width-historicalCard.right>=a.ui.px(18))
            a.ui.findViewWithTag<View>("card:"+old.stableKey).performLongClick()
            sheet("v52-observed-actions")
            val many=(0 until 12).map { i->originals[i%3].copy(contentId="gallery-$i",rowId=i.toString()) }
            a.feed=NovaFeed(many); a.selected=many.first()
            for(n in 3..6) {
                a.prefs.edit().putString("visible_cards",n.toString()).apply(); a.focusKey=null; a.selected=many.first(); a.draw(false)
                settle { many.take(n).all { a.ui.findViewWithTag<ImageView>("art:"+it.stableKey)?.drawable is BitmapDrawable } }
                layout(a.ui,1920,1080); write(a.ui,"cards-$n")
                if(n==3){
                    a.ui.findViewWithTag<View>("nav:tv").requestFocus()
                    write(a.ui,"v70-nav-focus")
                }
                val edge=a.ui.findViewWithTag<View>("card:"+many[n-1].stableKey)
                assertTrue(edge.requestFocus())
                val beyond=edge.focusSearch(View.FOCUS_RIGHT)
                assertEquals("card:"+many[n].stableKey,beyond.tag)
                assertTrue(beyond.requestFocus()); waitHero()
                val rail=generateSequence(beyond.parent) {it.parent}.filterIsInstance<android.widget.HorizontalScrollView>().first()
                assertTrue("The selected card must enter the viewport",rail.scrollX>0)
                val favorite=beyond.focusSearch(View.FOCUS_DOWN); assertTrue(favorite.requestFocus())
                assertEquals("Up from a favorite enters the row at its first card","card:"+many.first().stableKey,favorite.focusSearch(View.FOCUS_UP).tag)
                assertTrue(beyond.requestFocus())
                assertEquals(many[n].stableKey,a.selected?.stableKey)
            }
            a.ui.findViewWithTag<View>("card:"+many.last().stableKey).requestFocus()
            write(a.ui,"v70-carousel-last")
            a.ui.findViewWithTag<View>("card:"+many[3].stableKey).requestFocus()
            write(a.ui,"v70-carousel-back")
            a.prefs.edit().putBoolean("nba_extra",true).putString("visible_cards","3").apply()
            a.draw();layout(a.ui,1920,1080)
            a.ui.findViewWithTag<View>("card:"+a.extra.card().stableKey).requestFocus()
            write(a.ui,"v70-extra-replay")
            val guideCache=File(a.cacheDir,"nova-epg-fr-v1")
            val stamp=java.time.Instant.parse("2026-12-02T12:06:00Z")
            a.live.guideClock=java.time.Clock.fixed(stamp,java.time.ZoneOffset.UTC)
            guideCache.writeText("""<tv><channel id="beIN.SPORTS.1.fr"><display-name>beIN SPORTS 1</display-name></channel><programme channel="beIN.SPORTS.1.fr" start="20261202124500 +0100" stop="20261202133000 +0100"><title>NBA Extra</title></programme></tv>""")
            guideCache.setLastModified(stamp.toEpochMilli())
            a.prefs.edit().putBoolean("tv_epg_fr",true).apply();a.live.loadGuide(null,false)
            settle {a.extra.card().live}
            a.draw();layout(a.ui,1920,1080);a.ui.findViewWithTag<View>("card:"+a.extra.card().stableKey).requestFocus()
            write(a.ui,"v70-extra-live")
            a.prefs.edit().remove("nba_extra").remove("tv_epg_fr").apply();guideCache.delete()
            a.live.guideClock=java.time.Clock.systemUTC()
            a.prefs.edit().putString("clock_size","xl").apply(); a.draw(); layout(a.ui,1920,1080); write(a.ui,"clock-xl")
            val prime=originals.first().copy(pkg=preferredPackages[1],source=NovaProgram.Source.WATCH_NEXT,artwork=null,
                thumbnail="content://unavailable.publisher/item",poster="content://android.media.tv/nova-art-fixture")
            val bytes=a.resources.openRawResource(R.drawable.nova_meridian).use { it.readBytes() }
            shadowOf(a.contentResolver).registerInputStreamSupplier(android.net.Uri.parse(prime.poster)) { bytes.inputStream() }
            a.feed=NovaFeed(listOf(prime)+originals.drop(1),counts=mapOf("watch" to 3,"normalized" to 3,"eligible" to 3,
                "watch:"+prime.pkg to 1,"eligible:"+prime.pkg to 1,"retained:"+prime.pkg to 1,"type:0" to 3))
            a.selected=prime
            a.prefs.edit().remove("visible_cards").remove("clock_size").apply()
            a.focusKey=null; a.draw(false); a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus(); waitHero()
            settle { a.ui.findViewWithTag<ImageView>("art:"+prime.stableKey)?.drawable is BitmapDrawable }
            snap("publisher-fixture")
            val publisherFeed=a.feed
            val art=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size)
            val crop=Bitmap.createBitmap(art,(art.width-art.height/2)/2,0,art.height/2,art.height)
            val portrait=java.io.ByteArrayOutputStream().use { stream->crop.compress(Bitmap.CompressFormat.PNG,100,stream);stream.toByteArray() }
            crop.recycle();art.recycle()
            val tall=prime.copy(contentId="portrait",thumbnail=null,poster="content://android.media.tv/nova-portrait")
            shadowOf(a.contentResolver).registerInputStreamSupplier(android.net.Uri.parse(tall.poster)) { portrait.inputStream() }
            a.feed=NovaFeed(listOf(tall));a.selected=tall;a.draw(false);a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus()
            waitHero();snap("v4-portrait-home")
            a.prefs.edit().putInt("cinema_effect",100).apply();a.draw();a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus();waitHero();snap("v60-portrait")
            a.prefs.edit().remove("cinema_effect").apply()
            a.feed=publisherFeed;a.selected=prime;a.draw(false);a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus();waitHero()
            a.resume(prime.copy(resume="https://www.primevideo.com/detail/fixture"))
            a.go("diag:play");layout(a.ui,1920,1080);write(a.ui,"v4-diag-play")

            a.prefs.edit().remove("visible_cards").remove("clock_size").apply()
            for(section in listOf("watch","art","nba")) { a.go("diag:"+section); layout(a.ui,1920,1080); write(a.ui,"diag-"+section) }
            val originalApps=a.apps
            a.apps=originalApps+NovaApp("tv.fixture.stream","Studio TV", component=android.content.ComponentName("tv.fixture.stream","tv.fixture.stream.Main"))
            val previousPins=a.favoriteApps().map { it.pkg }
            a.setPins(listOf("tv.fixture.stream")+previousPins)
            assertEquals("tv.fixture.stream",a.favoriteApps().first().pkg)
            a.go("apps"); a.ui.findViewWithTag<View>("app:tv.fixture.stream").requestFocus(); snap("apps-new")
            a.setPins(previousPins)
            a.apps=originalApps
            a.go("diag:display");layout(a.ui,1920,1080);write(a.ui,"v4-geometry")
            a.go("home")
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
                    val data=seed(ESPN_SPORTS_BASE+"/basketball/nba/scoreboard?dates="+date)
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
            val probe=File("../.gradle/nova3-probe")
            if(File(probe,"guide.ics").isFile) {
                val cache=SportsCache(File(a.cacheDir,"nba-v2"))
                val now=System.currentTimeMillis()
                val calendar=File(probe,"guide.ics").readBytes()
                cache.save(FRENCH_CALENDAR,SportsFile(calendar,now))
                val guide=GuideSnapshot(parseGuide(calendar.toString(Charsets.UTF_8)),now)
                val games=probe.listFiles().orEmpty().filter { it.extension=="json" }.flatMap { file->
                    val bytes=file.readBytes()
                    cache.save(ESPN_SPORTS_BASE+"/basketball/nba/scoreboard?dates="+file.nameWithoutExtension,SportsFile(bytes,now))
                    parseNba(bytes.toString(Charsets.UTF_8))
                }.distinctBy { it.id }.sortedBy { it.start }
                val matched=games.filter { guide.offers(it,now).isNotEmpty() }
                val paris=java.time.ZoneId.of("Europe/Paris")
                File(out.parentFile,"nova3-guide.txt").printWriter().use { report->
                    report.println("Listings="+guide.data.total+" identified="+guide.data.entries.size)
                    games.groupBy { it.start.atZone(paris).toLocalDate() }.forEach { (date,rows)->
                        report.println("$date "+rows.size+" games, "+rows.count { it in matched }+" matched")
                    }
                    for(g in matched) report.println(g.start.atZone(paris).toString()+" "+g.away.abbr+" @ "+g.home.abbr+" "+guide.offers(g,now).joinToString { it.channel.orEmpty() })
                    for(e in guide.data.entries.filter { entry->games.none { entry.matches(it) } }) report.println("Unmatched listing "+e.time+" "+e.teams)
                }
                assertTrue(matched.isNotEmpty())
                if(a.demo) { a.toggleDemo("real"); settle { a.loaded } }
                a.go("home"); a.prefs.edit().putBoolean("nba_guide",true).putBoolean("nba_network",false).apply()
                val g=matched.first()
                a.nba.filter="all"; a.nba.day=nbaDay(g.start,a.nba.zone,false); a.go("nba")
                settle { a.nba.board.games.any { it.id==g.id } && a.nba.broadcasts(g).isNotEmpty() }
                val tile=a.ui.findViewWithTag<View>("game:"+g.id)
                tile.requestFocus(); snap("nba-automatic"); tile.performClick(); sheet("nba-automatic-details")
                val unknown=a.nba.board.games.first { a.nba.broadcasts(it).isEmpty() }
                a.ui.findViewWithTag<View>("game:"+unknown.id).performClick(); sheet("nba-unknown")
                a.go("diag:nba"); layout(a.ui,1920,1080); write(a.ui,"diag-nba")
            }
            val current=File("../.gradle/nova4-probe")
            if(File(current,"guide.ics").exists()) {
                val cache=SportsCache(File(a.cacheDir,"nba-v2"));val now=System.currentTimeMillis()
                val cal=File(current,"guide.ics").readBytes()
                cache.save(FRENCH_CALENDAR,SportsFile(cal,now))
                val guide=GuideSnapshot(parseGuide(cal.toString(Charsets.UTF_8)),now)
                val all=current.listFiles().orEmpty().filter { it.extension=="json" }.flatMap { file ->
                    val bytes=file.readBytes()
                    cache.save(ESPN_SPORTS_BASE+"/basketball/nba/scoreboard?dates="+file.nameWithoutExtension,SportsFile(bytes,now))
                    parseNba(bytes.toString(Charsets.UTF_8))
                }.distinctBy { it.id }
                val primes=all.filter { primeOffer(it)!=null }
                val french=all.filter { guide.offers(it,now).isNotEmpty() }
                File(out.parentFile,"nova4-coverage.txt").printWriter().use { file->
                    file.println("games="+all.size+" TVSports="+french.size+" globalPrime="+primes.size+" confirmed="+(french+primes).distinctBy { it.id }.size)
                    for(g in primes.sortedBy { it.start }) file.println(g.id+" "+g.start+" "+g.away.abbr+" @ "+g.home.abbr)
                }
                if(a.demo) {a.toggleDemo("real");settle { a.loaded }}
                a.go("home");a.prefs.edit().putBoolean("nba_guide",true).putBoolean("nba_network",false).apply()
                val prior=java.util.TimeZone.getDefault()
                try {
                    java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Paris"))
                    val g=primes.first { it.id=="401910334" }
                    a.nba.filter="all";a.go("nba");a.nba.select(nbaDay(g.start,a.nba.zone,a.nba.night))
                    settle { a.nba.board.games.any { it.id==g.id } }
                    val published=a.nba.board.games.first { it.id==g.id }
                    assertTrue("Expected Prime: response="+published.listingSaved+" cache="+now+" day="+a.nba.day+" now="+System.currentTimeMillis()+" global="+published.primeGlobal,a.nba.broadcasts(published).any { it.access==AccessKind.PRIME_INCLUDED })
                    val tile=a.ui.findViewWithTag<View>("game:"+g.id);tile.requestFocus();snap("v4-prime");tile.performLongClick();sheet("v4-prime-details")
                    a.go("diag:nba");layout(a.ui,1920,1080);write(a.ui,"v4-diag-nba")
                } finally { java.util.TimeZone.setDefault(prior) }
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
