package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.TextView
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun paris(year:Int,month:Int,day:Int,hour:Int,minute:Int)=
    LocalDateTime.of(year,month,day,hour,minute).atZone(welcomeZone).toInstant().toEpochMilli()

/** Remote paths between the Home tab, Continue Watching and the favorite applications. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaHomeFocusTest {
    private class Home(val a:NovaHomeActivity,val ctrl:ActivityController<NovaHomeActivity>) {
        var now=paris(2026,12,5,9,0)
        fun text(tag:String)=(view(tag) as TextView).text.toString()
        val shown get()=view("hero-action").visibility==View.VISIBLE
        fun assertWelcome(greeting:String,context:String) {
            assertEquals(context,greeting,text("hero-title"))
            assertEquals(context,"Votre prochaine séance commence ici.",text("hero-meta"))
            assertEquals(context,"",text("hero-eyebrow"))
            assertFalse(context,shown)
            assertEquals(context,1f,view("hero-title").alpha)
        }
        fun snap(name:String) {
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            File("build/reports/nova-views").apply {mkdirs()}.resolve("v88-$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            bitmap.recycle()
        }
        fun view(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag)) {"no view $tag"}
        val focus get()=a.ui.findFocus()?.tag as String?
        val cards get()=a.homeItems().map {"card:"+it.stableKey}
        val rail:HorizontalScrollView get()=view(cards.first()).parent.parent.parent as HorizontalScrollView
        val dock get()=a.favoriteApps().map {"dock:"+it.pkg}+"all"
        /** Frames, with the scroller advanced as drawing the row does. */
        fun frames(ms:Long) {
            var left=ms
            while(left>0) {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16));left-=16
                a.ui.findViewWithTag<View>(cards.firstOrNull() ?: "none")?.let {rail.computeScroll()}
            }
        }
        /** A remote press. A key no view consumes moves the focus, as the window root does. */
        fun press(code:Int,wait:Long=420) {
            val handled=a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,code))
            if(!handled) {
                val direction=when(code) {KeyEvent.KEYCODE_DPAD_UP->View.FOCUS_UP;KeyEvent.KEYCODE_DPAD_DOWN->View.FOCUS_DOWN
                    KeyEvent.KEYCODE_DPAD_LEFT->View.FOCUS_LEFT;else->View.FOCUS_RIGHT}
                val from=a.ui.findFocus()
                from?.focusSearch(direction)?.takeIf {it!==from}?.requestFocus(direction)
            }
            a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP,code))
            frames(wait)
        }
        fun focusOn(tag:String) { assertTrue(tag,view(tag).requestFocus());frames(420) }
        fun assertFirstCardWhole(context:String) {
            assertEquals(context,cards.first(),focus)
            assertEquals("$context: row at its start",0,rail.scrollX)
            val card=IntArray(2).also(view(cards.first())::getLocationInWindow)
            val row=IntArray(2).also(rail::getLocationInWindow)
            assertTrue("$context: card starts at ${card[0]}, row at ${row[0]}",card[0]>=row[0])
        }
    }

    private fun home(entries:Int=8,visible:Int=3,motion:Boolean=true,block:Home.()->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
            a.prefs.edit().putBoolean("reduced",!motion).putString("visible_cards",visible.toString()).commit()
            val examples=NovaDemo.feed(a,"cinema",emptySet()).items
            a.feed=NovaFeed((0 until entries).map {examples[it%examples.size].copy(contentId="focus-$it",rowId=it.toString())},
                if(entries==0) ListingStatus.EMPTY else ListingStatus.READY)
            a.selected=null;a.focusKey=null;a.carouselFirst=0;a.draw(false)
            val screen=Home(a,ctrl);a.wallClock={screen.now};a.draw(false);screen.frames(500);screen.block()
        } finally { ctrl.pause().stop().destroy() }
    }

    @Test fun downFromTheHomeTabAlwaysEntersTheFirstCard()=home {
        focusOn("nav:home");press(KeyEvent.KEYCODE_DPAD_DOWN);assertFirstCardWhole("first entry")
        focusOn(dock[2]);focusOn("nav:home");press(KeyEvent.KEYCODE_DPAD_DOWN);assertFirstCardWhole("after a favorite")
        focusOn(cards[5]);press(KeyEvent.KEYCODE_DPAD_UP);assertEquals("nav:home",focus)
        press(KeyEvent.KEYCODE_DPAD_DOWN);assertFirstCardWhole("after the sixth card")
    }

    @Test fun upFromAnyFavoriteGoesToTheFirstCard()=home {
        for(tag in dock) { focusOn(cards[4]);focusOn(tag);press(KeyEvent.KEYCODE_DPAD_UP);assertFirstCardWhole(tag) }
    }

    @Test fun aFavoriteReturnsToRestAsSoonAsTheFocusLeaves()=home {
        fun assertTile(tag:String,scale:Float,light:Float,context:String) {
            assertEquals("$context: zoom of $tag",scale,view(tag).scaleX,.001f)
            assertEquals("$context: glow of $tag",light,view("halo:"+tag.removePrefix("dock:")).alpha,.001f)
        }
        press(KeyEvent.KEYCODE_DPAD_DOWN);press(KeyEvent.KEYCODE_DPAD_DOWN)
        val first=focus!!;assertEquals(dock.first(),first)
        assertTile(first,1.08f,1f,"coming down from a card")
        press(KeyEvent.KEYCODE_DPAD_UP);assertFirstCardWhole("up from a favorite");frames(600)
        assertTile(first,1f,0f,"after going up");snap("favorite-at-rest")
        press(KeyEvent.KEYCODE_DPAD_DOWN);press(KeyEvent.KEYCODE_DPAD_RIGHT)
        val second=focus!!;assertEquals(dock[1],second)
        assertTile(second,1.08f,1f,"moving along the favorites");assertTile(first,1f,0f,"left behind")
        // A press shorter than the animations must not freeze them either.
        press(KeyEvent.KEYCODE_DPAD_UP,48);frames(900)
        assertTile(second,1f,0f,"after a quick move up")
    }

    @Test fun anEmptyRowLinksTheTabAndTheFavorites()=home(entries=0) {
        focusOn("nav:home");press(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals(dock.first(),focus)
        press(KeyEvent.KEYCODE_DPAD_RIGHT);press(KeyEvent.KEYCODE_DPAD_UP);assertEquals("nav:home",focus)
    }

    @Test fun theHeroGreetsUnlessACardHasTheFocus()=home {
        assertEquals("nav:home",focus);assertWelcome("Bonjour.","first opening");assertEquals("",text("hero-summary"));snap("welcome-morning")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        val first=a.homeItems().first()
        assertEquals(first.title,text("hero-title"));assertTrue(shown);assertEquals(1f,view("hero-title").alpha);snap("card")
        press(KeyEvent.KEYCODE_DPAD_UP);assertEquals("nav:home",focus);assertWelcome("Bonjour.","back on the tab")
        press(KeyEvent.KEYCODE_DPAD_DOWN);press(KeyEvent.KEYCODE_DPAD_DOWN);assertTrue(focus!!.startsWith("dock:"));assertWelcome("Bonjour.","on a favorite")
        focusOn("all");assertWelcome("Bonjour.","on all applications")
    }

    @Test fun theGreetingFollowsTheHourWhileTheWelcomeShows()=home {
        now=paris(2026,12,5,11,59)+59_000
        a.draw(false);frames(100);assertWelcome("Bonjour.","before noon")
        now=paris(2026,12,5,12,0);frames(1100);assertWelcome("Bon après-midi.","noon reached")
        snap("welcome-afternoon")
        ctrl.pause();now=paris(2026,12,5,21,0);ctrl.resume();frames(500);assertWelcome("Bonsoir.","back after hours")
        snap("welcome-evening")
    }

    @Test fun anEmptyRowStillGreetsAndSaysWhy()=home(entries=0) {
        assertEquals("nav:home",focus);assertWelcome("Bonjour.","nothing to resume")
        assertEquals(a.getString(R.string.n_empty),text("hero-summary"));snap("welcome-empty")
    }

    @Test fun greetingHoursAreFrenchLocalHours() {
        fun at(h:Int,m:Int=0)=greetingAt(Instant.ofEpochMilli(paris(2026,12,5,h,m)))
        assertEquals(Greeting.EVENING,at(4,59));assertEquals(Greeting.MORNING,at(5));assertEquals(Greeting.MORNING,at(11,59))
        assertEquals(Greeting.AFTERNOON,at(12));assertEquals(Greeting.AFTERNOON,at(17,59));assertEquals(Greeting.EVENING,at(18));assertEquals(Greeting.EVENING,at(0))
        fun wait(day:Int,month:Int,h:Int,m:Int)=millisToNextGreeting(Instant.ofEpochMilli(paris(2026,month,day,h,m)))
        assertEquals(60_000L,wait(5,12,11,59));assertEquals(6*3_600_000L,wait(5,12,12,0));assertEquals(11*3_600_000L,wait(5,12,18,0))
        // The clocks move forward during the night of 29 March 2026 and back during that of 25 October.
        assertEquals(210*60_000L,wait(29,3,0,30));assertEquals(330*60_000L,wait(25,10,0,30))
    }

    private fun Home.travel(far:Int,wait:Long) {
        // A card holds the menu back: Up brings it again.
        if(focus!!.startsWith("card:")) press(KeyEvent.KEYCODE_DPAD_UP) else focusOn("nav:home")
        press(KeyEvent.KEYCODE_DPAD_DOWN,wait)
        repeat(far) {press(KeyEvent.KEYCODE_DPAD_RIGHT,wait)}
        assertEquals(cards[far],focus)
        repeat(far) {press(KeyEvent.KEYCODE_DPAD_LEFT,wait)}
        frames(900)
        assertFirstCardWhole("$far cards, $wait ms between presses")
    }

    @Test fun theFirstCardIsWholeAfterUnhurriedTravel()=home { travel(4,500);travel(7,500) }
    @Test fun theFirstCardIsWholeAfterRapidTravel()=home { travel(4,48);travel(7,48);travel(7,128);travel(1,32) }
    @Test fun theFirstCardIsWholeWithSixVisibleCards()=home(entries=14,visible=6) { travel(9,48);travel(13,500) }
    @Test fun theFirstCardIsWholeWithoutAnimation()=home(motion=false) { travel(4,48);travel(7,500) }

    @Test fun theLastCardStaysFullyReachable()=home {
        focusOn("nav:home");press(KeyEvent.KEYCODE_DPAD_DOWN)
        repeat(7) {press(KeyEvent.KEYCODE_DPAD_RIGHT,48)};frames(900)
        assertEquals(cards.last(),focus)
        val card=view(cards.last())
        val at=IntArray(2).also(card::getLocationInWindow);val row=IntArray(2).also(rail::getLocationInWindow)
        assertTrue("starts ${at[0]}",at[0]>=row[0])
        val shown=card.width*card.scaleX*(card.parent as View).scaleX
        assertTrue("ends ${at[0]+shown}, row ends ${row[0]+rail.width}",at[0]+shown<=row[0]+rail.width+1)
    }
}
