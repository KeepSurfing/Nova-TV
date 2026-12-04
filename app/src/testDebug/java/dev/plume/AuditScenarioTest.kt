package dev.plume

import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Audit 0.8.0, activity scenarios. Same setup as NovaEightTest (debug variant, demo data, TV qualifiers).
 * Copy into app/src/testDebug/java/dev/plume/ once patches 02, 04, 05 and 06 are applied.
 * Each test names the patch it checks; without that patch the test fails on the assertion marked "fails in 0.8.0".
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class AuditScenarioTest {
    private fun <T> withHome(block:(NovaHomeActivity,()->Unit)->T):T {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val clock=shadowOf(Looper.getMainLooper())
            val settle={clock.idleFor(Duration.ofMillis(380))}
            settle()
            return block(ctrl.get(),settle)
        } finally { ctrl.pause().stop().destroy() }
    }

    @Test fun feedRefreshRetainsStageSelectedCardAndLatestTitle()=withHome {a,settle->
        val deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
        while(!a.loaded && System.nanoTime()<deadline) { Thread.sleep(10);settle() }
        assertTrue(a.loaded)
        val original=a.feed.items
        val selected=original[2]
        val tag="card:"+selected.stableKey
        val stage=a.ui
        val card=stage.findViewWithTag<View>(tag)
        card.requestFocus()
        val renamed=original.toMutableList().apply {set(2,selected.copy(title="Titre actualisé"))}
        fun refresh(list:List<NovaProgram>) {
            a.feed=a.feed.copy(items=list)
            assertTrue(a.updateHome(a.homeItems()))
            assertSame(stage,a.ui)
        }
        refresh(renamed)
        assertSame(card,stage.findFocus())
        assertEquals("Titre actualisé",a.selected?.title)
        assertTrue(card.contentDescription.startsWith("Titre actualisé"))
        refresh(renamed.drop(1))
        assertEquals(tag,stage.findFocus()?.tag)
        assertEquals(selected.stableKey,a.selected?.stableKey)
        refresh(renamed.take(2))
        assertEquals("card:"+renamed[1].stableKey,stage.findFocus()?.tag)
        assertFalse(a.updateHome(emptyList()))
    }

    /** B3 · patch 04. In demo mode, completing a number opens a dialog while the key is still pressed. */
    @Test fun digitPressedAfterADialogIsNotSwallowed()=withHome {a,settle->
        assertTrue("debug variant runs on demo data",a.demo)
        fun down(k:Int)=a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,k))
        fun up(k:Int)=a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP,k))
        down(KeyEvent.KEYCODE_2);up(KeyEvent.KEYCODE_2)
        down(KeyEvent.KEYCODE_1)                       // "21" is complete: open() shows the demo dialog
        assertNotNull("channel 21 opened a dialog",a.dialog)
        up(KeyEvent.KEYCODE_1)                         // on the TV this release goes to the dialog window
        a.dialog!!.dismiss();settle()
        down(KeyEvent.KEYCODE_1)
        assertEquals("fails in 0.8.0: the second press of 1 is swallowed","1",a.live.pending)
        up(KeyEvent.KEYCODE_1);a.live.cancelNumber()
    }

    /** B5 · patch 06. A refresh deferred during the tab slide must survive onPause/onResume. */
    @Test fun refreshDeferredDuringASlideSurvivesPause(){
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get();shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(380))
            assertTrue("motion enabled",a.ui.motion)
            requireNotNull(a.ui.findViewWithTag<View>("nav:home")).requestFocus()
            a.go("apps",fromTab=true)                      // 250 ms slide starts
            assertNotEquals("slide in progress",0f,a.ui.body.translationX)
            val sliding=a.ui
            a.draw()                                       // new data during the slide: deferred
            assertSame(sliding,a.ui)
            a.art.cancelPending() // Isolate deferred data from the independent artwork-resume redraw.
            ctrl.pause()                                   // e.g. an app is launched: the slide is cancelled
            ctrl.resume()
            // Checked before the main looper runs again, so the asynchronous provider read cannot redraw first.
            assertNotSame("fails in 0.8.0: the deferred refresh is lost",sliding,a.ui)
        } finally { ctrl.pause().stop().destroy() }
    }

    /** P4/B6 · patch 02. Holding Right during a slide moves one tab, not one tab per key repeat. */
    @Test fun heldRightDoesNotRunThroughEveryTab():Unit=withHome {a,settle->
        assertTrue("motion enabled",a.ui.motion)
        requireNotNull(a.ui.findViewWithTag<View>("nav:home")).requestFocus()
        val start=SystemClock.uptimeMillis()
        fun right(repeat:Int,at:Long)=a.dispatchKeyEvent(KeyEvent(start,at,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT,repeat))
        right(0,start)
        assertEquals("tv",a.page)
        for(i in 1..5) right(i,start+50L*i)              // auto-repeat every 50 ms while the slide runs
        assertEquals("fails in 0.8.0: the repeats reach settings","tv",a.page)
        settle()                                         // slide finished
        right(6,start+400)
        assertEquals("nba",a.page)
        a.dispatchKeyEvent(KeyEvent(start,start+420,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_RIGHT,0))
    }

    /** B4 · patch 05. The hidden order survives the SharedPreferences round trip used by itemMenu(). */
    @Test fun hiddenOrderRoundTripsThroughPreferences()=withHome {a,_->
        val k="demo_hidden"
        a.prefs.edit().putStringSet(k,setOf("legacy")).remove(hiddenOrderKey(k)).apply()
        var set=a.prefs.getStringSet(k,emptySet()).orEmpty()
        for(key in listOf("x","y")) {
            val (s,order)=appendHidden(set,decodeHiddenOrder(a.prefs.getString(hiddenOrderKey(k),null)),key)
            a.prefs.edit().putStringSet(k,s).putString(hiddenOrderKey(k),encodeHiddenOrder(order)).apply()
            set=a.prefs.getStringSet(k,emptySet()).orEmpty()
        }
        assertEquals(listOf("legacy","x","y"),decodeHiddenOrder(a.prefs.getString(hiddenOrderKey(k),null)))
        assertEquals(emptyList<String>(),decodeHiddenOrder("not json"))
        a.prefs.edit().remove(k).remove(hiddenOrderKey(k)).apply()
    }
}
