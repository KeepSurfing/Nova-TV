package dev.plume

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import dev.plume.accel.DepthModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** The depth planes on Home, with a model made for the test: only the focused card moves. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaReliefHomeTest {
    private class Engine:DepthEngine {
        var asked=0;var closed=0
        private val side=DepthModel.SIZE
        override fun compute(rgb:ByteArray,done:(ByteArray?)->Unit) {
            asked++
            assertEquals(side*side*3,rgb.size)
            done(ByteArray(side*side) {i->(if(i%side>170) 230 else if(i/side>180) 120 else 15).toByte()})
        }
        override fun close() {closed++}
    }

    private class Home(val a:NovaHomeActivity,val ctrl:ActivityController<NovaHomeActivity>,val engine:Engine) {
        val cards get()=a.homeItems().map {"card:"+it.stableKey}
        fun view(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag)) {"no view $tag"}
        val relief get()=a.ui.findViewWithTag<View>("relief")
        fun frames(ms:Long) {
            var left=ms
            while(left>0) {shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16));left-=16}
        }
        /** Pictures are decoded on a thread of their own. */
        fun settle() {
            for(i in 0 until 200) {frames(50);if(!a.art.loading) break;Thread.sleep(10)}
            frames(900)
        }
        fun focusOn(tag:String) {assertTrue(tag,view(tag).requestFocus());settle()}
    }

    private fun home(offered:Boolean=true,prepare:(android.content.SharedPreferences.Editor)->Unit={},block:Home.()->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get()
            File(a.cacheDir,"nova-depth-v1").deleteRecursively()
            val engine=Engine()
            a.depth.offered=offered;a.depth.engine=engine;a.depth.worker={it.run()}
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
            a.prefs.edit().putBoolean("reduced",false).putString("visible_cards","3").putString("fx_quality","balanced").also(prepare).commit()
            val examples=NovaDemo.feed(a,"cinema",emptySet()).items
            a.feed=NovaFeed(examples,ListingStatus.READY)
            a.selected=null;a.focusKey=null;a.carouselFirst=0;a.draw(false)
            val screen=Home(a,ctrl,engine);screen.settle();screen.block()
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun onlyTheFocusedCardIsPartedAfterTheRowSettled()=home {
        assertNull("none while the Home tab has the focus",relief)
        assertEquals(0,engine.asked)
        val at=android.os.SystemClock.uptimeMillis()
        assertTrue(view(cards[0]).requestFocus())
        assertNull(relief)
        while(relief==null && android.os.SystemClock.uptimeMillis()-at<3000) frames(16)
        assertTrue("the card waits for the row",android.os.SystemClock.uptimeMillis()-at>=reliefAfterMs)
        settle()
        assertEquals(view(cards[0]),relief!!.parent)
        assertEquals("above the still picture, under the words",1,(view(cards[0]) as ViewGroup).indexOfChild(relief))
        assertEquals(1f,relief!!.alpha,.01f)
        // The two cards that may come next are prepared.
        assertEquals(3,engine.asked)
        focusOn(cards[1])
        assertEquals(view(cards[1]),relief!!.parent)
        assertEquals("one at a time",1,(view(cards[0]) as ViewGroup).let {box->1-(0 until box.childCount).count {box.getChildAt(it).tag=="relief"}})
        focusOn("all")
        assertNull(relief)
        val asked=engine.asked
        focusOn(cards[0])
        assertNotNull(relief)
        assertEquals("a map is computed once for a picture",asked,engine.asked)
        val root=a.window.decorView
        val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        File("build/reports/nova-qa").apply {mkdirs()}.resolve("relief-home.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
    }

    @Test fun aPictureAskedTwiceIsComputedOnce() {
        val depth=NovaDepth(org.robolectric.RuntimeEnvironment.getApplication())
        File(org.robolectric.RuntimeEnvironment.getApplication().cacheDir,"nova-depth-v1").deleteRecursively()
        val held=mutableListOf<(ByteArray?)->Unit>()
        depth.engine=object:DepthEngine {
            override fun compute(rgb:ByteArray,done:(ByteArray?)->Unit) {held+=done}
            override fun close() {}
        }
        depth.worker={it.run()}
        val picture=Bitmap.createBitmap(480,270,Bitmap.Config.ARGB_8888)
        var answered=false
        depth.prepare(picture,480,270)
        depth.planes(picture,480,270) {answered=it!=null}
        assertEquals(1,held.size)
        held.single()(ByteArray(DepthModel.SIZE*DepthModel.SIZE) {(it%DepthModel.SIZE).toByte()})
        assertTrue(answered)
    }

    @Test fun leavingNovaGivesEverythingBack()=home {
        focusOn(cards[0]);assertNotNull(relief)
        assertTrue(a.depth.bytes>0)
        val closed=engine.closed
        ctrl.pause()
        assertTrue("the model's process is let go",engine.closed>closed)
        assertEquals(0,a.depth.bytes)
        ctrl.stop()
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        assertNull(relief)
        ctrl.restart().start().resume();settle()
        assertNotNull("back on the same card",relief)
    }

    private fun Home.nothing() {
        focusOn(cards[0])
        assertNull(relief);assertEquals(0,engine.asked)
    }
    @Test fun stillWhenAnimationsAreReduced()=home(prepare={it.putBoolean("reduced",true)}) {nothing()}
    @Test fun stillInTheEconomyLevel()=home(prepare={it.putString("fx_quality","economy")}) {nothing()}
    @Test fun stillWhenTheHouseholdTurnedItOff()=home(prepare={it.putBoolean(RELIEF_PREF,false)}) {nothing()}
    @Test fun stillInABuildWithoutTheModel()=home(offered=false) {nothing()}

    @Test fun theSwitchIsOfferedOnlyWithTheModelAndTurningItOffForgetsTheMaps()=home {
        focusOn(cards[0])
        val kept={File(a.cacheDir,"nova-depth-v1").list()?.size ?: 0}
        assertTrue(kept()>0)
        assertTrue("no title or address in a name",File(a.cacheDir,"nova-depth-v1").list()!!.all {it.matches(Regex("[0-9a-f]{64}"))})
        a.go("settings");frames(900)
        view(RELIEF_PREF).performClick();frames(900)
        assertEquals(false,a.prefs.getBoolean(RELIEF_PREF,true))
        assertEquals(0,kept())
        a.depth.offered=false;a.draw(false);frames(900)
        assertNull(a.ui.findViewWithTag<View>(RELIEF_PREF))
    }
}
