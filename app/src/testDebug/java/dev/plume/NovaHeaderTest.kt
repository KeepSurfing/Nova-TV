package dev.plume

import android.os.Looper
import android.view.View
import android.widget.TextClock
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Audit step C: one header for the life of the activity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaHeaderTest {
    private fun withHome(block:(NovaHomeActivity,(Long)->Unit)->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val clock=shadowOf(Looper.getMainLooper())
            val settle={ms:Long -> clock.idleFor(Duration.ofMillis(ms))}
            settle(380)
            block(ctrl.get(),settle)
        } finally { ctrl.pause().stop().destroy() }
    }
    private fun clocks(a:NovaHomeActivity)=(0 until a.ui.chrome.childCount).map {a.ui.chrome.getChildAt(it)}.filterIsInstance<TextClock>()
    private fun tabs(a:NovaHomeActivity)=novaSections.map {requireNotNull(a.ui.findViewWithTag<View>("nav:"+it)) {"tab "+it+" on "+a.page}}

    @Test fun tenTabChangesKeepTheSameHeaderViews()=withHome { a,settle->
        val firstClocks=clocks(a);val firstTabs=tabs(a);val children=a.ui.chrome.childCount
        assertEquals(2,firstClocks.size)
        for(section in listOf("tv","nba","apps","settings","apps","nba","tv","home","tv","home")) {
            a.go(section,restore="nav:"+section);settle(380)
            assertEquals("one header on "+section,children,a.ui.chrome.childCount)
            clocks(a).forEachIndexed {i,v->assertSame(firstClocks[i],v)}
            tabs(a).forEachIndexed {i,v->assertSame(firstTabs[i],v)}
            assertEquals(listOf("nav:"+section),tabs(a).filter {it.isSelected}.map {it.tag})
            assertEquals("nav:"+section,a.ui.findFocus()?.tag)
        }
    }

    @Test fun subPagesAndTheNumberPadKeepTheHeaderUsable()=withHome { a,settle->
        val tab=tabs(a)[0]
        for(page in listOf("settings:history","settings:walls","settings:cinema","diag:watch","tv:guide")) {
            a.go(page);settle(380)
            assertSame("header on "+page,tab,tabs(a)[0])
        }
        a.go("home",restore="nav:home");settle(380)
        a.go("tv:pad");settle(380)
        assertNull("the pad page has no header of its own",a.ui.findViewWithTag<View>("nav:home"))
        a.closeKeypad();settle(380)
        assertSame(tab,tabs(a)[0])
    }

    /** The tabs outlive the pages: nothing a page adds to them may keep that page in memory once replaced. */
    @Test fun replacedHomePagesCanBeCollected()=withHome { a,settle->
        val left=mutableListOf<java.lang.ref.WeakReference<View>>()
        repeat(3) {
            a.go("home",restore="nav:home");settle(600)
            left+=java.lang.ref.WeakReference<View>(a.ui)
            a.draw();settle(600)
            a.go("apps",restore="nav:apps");settle(600)
        }
        a.go("tv",restore="nav:tv");settle(600)
        val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(15)
        while(left.any {it.get()!=null} && System.nanoTime()<end) { settle(100);System.gc();Thread.sleep(50) }
        assertEquals("Home pages still reachable",0,left.count {it.get()!=null})
    }

    @Test fun aClockSettingBuildsANewHeader()=withHome { a,settle->
        val before=tabs(a)[0]
        a.prefs.edit().putBoolean("clock_date",false).apply();a.draw();settle(380)
        assertEquals(1,clocks(a).size)
        assertNotSame(before,tabs(a)[0])
        a.prefs.edit().putBoolean("clock_date",true).apply()
    }
}
