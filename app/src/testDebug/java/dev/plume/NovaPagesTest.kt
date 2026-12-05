package dev.plume

import android.content.ComponentCallbacks2
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Audit step D: the five section pages are kept between visits. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaPagesTest {
    private class Screen(val a:NovaHomeActivity,private val ctrl:org.robolectric.android.controller.ActivityController<NovaHomeActivity>) {
        fun settle(ms:Long=600) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)) }
        fun key(code:Int) { for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(action,code));settle() }
        fun tab(section:String) { a.go(section,true,"nav:"+section);settle() }
        fun view(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag)) {tag+" on "+a.page}
        /** Focus movement inside a page is the framework's: the host does it with the same focus links. */
        fun move(direction:Int) { a.ui.findFocus()?.focusSearch(direction)?.requestFocus();settle() }
        fun onMenu()=a.ui.findFocus()?.tag.toString().startsWith("nav:")
        fun background(level:Int) {
            // A picture still on its way makes the return rebuild the page, by design: wait for them all.
            val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(15)
            while(a.art.loading && System.nanoTime()<end) { Thread.sleep(10);settle(20) }
            ctrl.pause().stop();a.onTrimMemory(level);ctrl.start().resume();settle()
        }
    }

    private fun withHome(block:Screen.()->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val screen=Screen(ctrl.get(),ctrl)
            val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
            while(!screen.a.loaded && System.nanoTime()<end) { Thread.sleep(10);screen.settle(20) }
            assertTrue("demo feed loaded",screen.a.loaded)
            screen.settle()
            screen.block()
        } finally { ctrl.pause().stop().destroy() }
    }

    private fun stages(a:NovaHomeActivity):List<NovaStage> {
        val host=a.ui.parent as ViewGroup
        return (0 until host.childCount).map {host.getChildAt(it)}.filterIsInstance<NovaStage>()
    }

    @Test fun homeKeepsItsPageAndEntersTheRowAtItsFirstCard()=withHome {
        val card="card:"+a.homeItems()[2].stableKey
        view(card).requestFocus();settle()
        val home=a.ui
        key(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals("nav:home",a.ui.findFocus()?.tag)
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("tv",a.page);assertNotSame(home,a.ui)
        key(KeyEvent.KEYCODE_DPAD_LEFT)
        assertSame(home,a.ui)
        assertEquals("nav:home",a.ui.findFocus()?.tag)
        assertEquals("the header is back",0f,a.ui.chrome.translationY)
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("card:"+a.homeItems().first().stableKey,a.ui.findFocus()?.tag)
        assertTrue("cinema mode returns with the card",a.ui.chrome.translationY<0f)
    }

    @Test fun tenRoundTripsBuildNoNewPage()=withHome {
        val home=a.ui
        tab("tv");val tv=a.ui
        repeat(10) {
            tab("home");assertSame(home,a.ui)
            tab("tv");assertSame(tv,a.ui)
        }
    }

    @Test fun everySectionIsKeptAndOnlyTheShownOneIsVisible()=withHome {
        val first=mutableMapOf("home" to a.ui)
        for(s in listOf("tv","nba","apps","settings")) { tab(s);first[s]=a.ui }
        for(s in listOf("apps","nba","tv","home","tv","nba","apps","settings")) {
            tab(s)
            assertSame("page kept: "+s,first.getValue(s),a.ui)
            assertEquals("nav:"+s,a.ui.findFocus()?.tag)
            assertTrue(a.ui.isShown);assertEquals(0f,a.ui.body.translationX)
            for(other in stages(a).filter {it!==a.ui}) assertEquals(View.GONE,other.visibility)
            // Down enters the content of the page that is shown.
            key(KeyEvent.KEYCODE_DPAD_DOWN)
            val focus=requireNotNull(a.ui.findFocus()) {"no focus on "+s}
            assertFalse("Down stays on the menu of "+s,focus.tag.toString().startsWith("nav:"))
            var steps=0
            while(!onMenu() && steps++<4) if(a.ui.findFocus()?.tag.toString().startsWith("card:")) key(KeyEvent.KEYCODE_DPAD_UP) else move(View.FOCUS_UP)
            assertEquals("Up returns to the menu of "+s,"nav:"+s,a.ui.findFocus()?.tag)
        }
    }

    /** Leaving stops the picture requests: a card still waiting for its picture must get it on the way back. */
    @Test fun cardsStillLoadingWhenLeftGetTheirPictureOnReturn()=withHome {
        val keys=a.homeItems().take(3).map {it.stableKey}
        fun placeholder(key:String)=(view("art:"+key) as android.widget.ImageView).drawable.constantState==a.getDrawable(R.drawable.nova_wall)!!.constantState
        fun loaded():List<String> {
            val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
            while(keys.any(::placeholder) && System.nanoTime()<end) { Thread.sleep(20);settle(20) }
            return keys.filter(::placeholder)
        }
        a.art.clear();a.draw(false)
        a.go("tv",true,"nav:tv");a.go("home",true,"nav:home");settle()
        assertEquals("cards left without a picture",emptyList<String>(),loaded())
        tab("tv");tab("home")
        assertEquals("pictures lost on return",emptyList<String>(),loaded())
        view("card:"+keys[2]).requestFocus();settle()
        assertEquals("pictures lost in cinema mode",emptyList<String>(),loaded())
    }

    /** The row widens for the cinema mode: a card that gets its focus back must not stay cut by the old width. */
    @Test fun aCardNearTheEndOfTheRowIsWhollyVisibleOnReturnFromAnotherScreen()=withHome {
        val examples=a.feed.items
        a.feed=NovaFeed((0 until 8).map {examples[it%examples.size].copy(contentId="row-$it",rowId=it.toString())})
        a.draw(false);settle()
        val items=a.homeItems()
        val card=view("card:"+items[items.size-2].stableKey)
        fun right():Float { val at=IntArray(2);card.getLocationOnScreen(at);return at[0]+card.width*(card.parent as View).scaleX }
        card.requestFocus();settle()
        val width=a.window.decorView.width
        assertTrue("whole when first entered: "+right()+" of "+width,right()<=width)
        a.go("diag:watch");settle();a.go("home");settle()
        assertEquals(card.tag,a.ui.findFocus()?.tag)
        val restored=view(card.tag as String)
        val at=IntArray(2);restored.getLocationOnScreen(at)
        val end=at[0]+restored.width*restored.scaleX*(restored.parent as View).scaleX
        assertTrue("whole on return: "+end+" of "+width,end<=width-a.ui.px(NovaDesign.edge)/2)
    }

    @Test fun aChangedSettingRebuildsTheHiddenPage()=withHome {
        val home=a.ui
        tab("apps")
        a.prefs.edit().putString("visible_cards","5").apply()
        tab("home")
        assertNotSame(home,a.ui)
        assertNull("the replaced page is detached",home.parent)
        a.prefs.edit().remove("visible_cards").apply()
    }

    @Test fun newDataUpdatesTheHiddenHomeInPlace()=withHome {
        val home=a.ui
        val card="card:"+a.homeItems()[1].stableKey
        tab("tv")
        a.feed=a.feed.copy(items=a.feed.items.map {if("card:"+it.stableKey==card) it.copy(title="Titre actualisé") else it})
        tab("home")
        assertSame(home,a.ui)
        assertTrue(view(card).contentDescription.startsWith("Titre actualisé"))
    }

    @Test fun aTabEntryShowsTheFirstChannelOfTheKeptList()=withHome {
        tab("tv");val tv=a.ui
        val first=a.live.selected
        view("station:"+a.live.channels.filter {it.enabled}[5].id).requestFocus();settle()
        assertNotEquals(first,a.live.selected)
        tab("home");tab("tv")
        assertSame(tv,a.ui)
        assertEquals(first,a.live.selected)
        fun texts(v:View):List<String> = when(v) { is TextView->listOf(v.text.toString()); is ViewGroup->(0 until v.childCount).flatMap {texts(v.getChildAt(it))}; else->emptyList() }
        assertTrue("the hero names the first channel",texts(a.ui).count {it==a.live.shown.name}>=2)
        assertNotNull("the kept list refreshes at the minute",a.live.minuteTick)
    }

    @Test fun theApplicationsPageIsReleasedAfterThirtySeconds()=withHome {
        tab("apps");val apps=a.ui
        tab("home");settle(5_000);tab("apps")
        assertSame(apps,a.ui)
        tab("home");settle(31_000)
        assertNull(apps.parent)
        tab("apps")
        assertNotSame(apps,a.ui)
    }

    @Test fun leavingTheScreenReleasesHiddenPages()=withHome {
        val home=a.ui
        tab("tv");val tv=a.ui
        tab("home")
        background(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        assertSame(home,a.ui)
        assertNull(tv.parent)
        tab("tv");val second=a.ui;tab("home")
        background(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        assertNotSame(home,a.ui);assertNull(second.parent)
        assertEquals("home",a.page)
        assertEquals(1,stages(a).size)
    }

    @Test fun theNumberPadOpensOverAKeptPage()=withHome {
        tab("tv");val tv=a.ui
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        val focus=a.ui.findFocus()?.tag
        a.go("tv:pad");settle()
        assertEquals(View.VISIBLE,tv.visibility)
        a.closeKeypad();settle()
        assertSame(tv,a.ui);assertEquals(focus,a.ui.findFocus()?.tag)
        assertEquals(1,stages(a).count {it.visibility==View.VISIBLE})
    }

    @Test fun anInterruptedSlideSettlesOnTheLastTab()=withHome {
        val home=a.ui
        assertTrue("motion enabled",home.motion)
        a.go("tv",true,"nav:tv");a.go("home",true,"nav:home");a.go("tv",true,"nav:tv");a.go("home",true,"nav:home")
        settle(900)
        assertSame(home,a.ui);assertEquals(0f,a.ui.body.translationX);assertEquals(View.VISIBLE,a.ui.visibility)
        for(other in stages(a).filter {it!==a.ui}) assertEquals(View.GONE,other.visibility)
        assertEquals("nav:home",a.ui.findFocus()?.tag)
    }

    @Test fun replacedPagesCanBeCollected()=withHome {
        val left=mutableListOf<java.lang.ref.WeakReference<View>>()
        repeat(3) { i->
            for(s in listOf("tv","apps","settings","home")) tab(s)
            for(s in listOf("tv","apps","settings","home")) { tab(s);left+=java.lang.ref.WeakReference<View>(a.ui);a.draw();settle() }
            tab("settings");a.go("settings:history");settle();left+=java.lang.ref.WeakReference<View>(a.ui);tab("home")
        }
        val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(15)
        while(left.any {it.get()!=null} && System.nanoTime()<end) { settle(100);System.gc();Thread.sleep(50) }
        assertEquals("replaced pages still reachable",0,left.count {it.get()!=null})
    }
}
