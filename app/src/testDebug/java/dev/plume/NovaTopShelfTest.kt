package dev.plume

import android.os.Looper
import android.view.View
import android.widget.TextView
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 0.12.0: the content a focused favorite application may show, and only when the household asked for it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaTopShelfTest {
    private val now=1_800_000_000_000L
    private fun program(title:String,type:Int?=0,pkg:String="p.one",source:NovaProgram.Source=NovaProgram.Source.WATCH_NEXT,position:Long?=100,duration:Long?=1000,
                        engaged:Long?=now-86_400_000L,observed:Long?=null)=
        NovaProgram(pkg,title,title,source,contentId=title,continueType=type,mediaType=3,position=position,duration=duration,engaged=engaged,observedAt=observed)
    private fun pick(pkg:String,items:List<NovaProgram>)=TopShelf.pick(pkg,items,now,"Fournisseur",{it.title=="exact"},{"S1 · E2"},{_,seen->if(seen) "Vu ici" else "Publié"})

    @Test fun onlyWhatTheProviderPublishedForThisFavoriteIsOffered() {
        val items=listOf(program("watchlist",3),program("done",0,position=1000,duration=1000),program("other",0,pkg="p.two"),
            program("own",0,source=NovaProgram.Source.SHORTCUT),program("unknown",null,position=null),program("first",0),program("second",0))
        assertEquals("the first of the order Home already gave",("first"),pick("p.one",items)?.title)
        assertNull("nothing from a provider that published nothing",pick("p.none",items))
        assertNull(pick("p.one",items.filter {it.title in setOf("watchlist","done","own","unknown")}))
    }

    @Test fun theContentIsDescribedWithoutAnyProviderRule() {
        val c=pick("p.one",listOf(program("exact",0)))!!
        assertEquals("p.one",c.provider);assertEquals("Fournisseur",c.providerName);assertEquals("exact",c.contentId)
        assertEquals(ShelfType.CONTINUE,c.type);assertEquals("S1 · E2",c.subtitle)
        assertEquals(ShelfLaunch.RESUME,c.launch);assertEquals("watch-next",c.source);assertEquals(ShelfConfidence.PROVIDER_PUBLISHED,c.confidence);assertEquals("Publié",c.attribution)
        assertEquals(ShelfLaunch.OPEN_PUBLISHER,pick("p.one",listOf(program("other",0)))!!.launch)
        assertEquals(ShelfType.NEXT,pick("p.one",listOf(program("n",1)))!!.type)
        assertEquals(ShelfType.NEW,pick("p.one",listOf(program("n",2)))!!.type)
        val seen=pick("p.one",listOf(program("n",0,observed=now-1000)))!!
        assertEquals(ShelfConfidence.LOCALLY_OBSERVED,seen.confidence);assertEquals("Vu ici",seen.attribution)
    }

    @Test fun freshnessIsReadFromTheLatestTimeAndFromSecondsAsWellAsMilliseconds() {
        val day=86_400_000L
        assertEquals(ShelfFreshness.CURRENT,TopShelf.freshness(program("a",engaged=now-2*day),now))
        assertEquals(ShelfFreshness.RECENT,TopShelf.freshness(program("a",engaged=now-10*day),now))
        assertEquals(ShelfFreshness.STALE,TopShelf.freshness(program("a",engaged=now-90*day),now))
        assertEquals(ShelfFreshness.UNKNOWN,TopShelf.freshness(program("a",engaged=null),now))
        assertEquals("a time in the future says nothing",ShelfFreshness.UNKNOWN,TopShelf.freshness(program("a",engaged=now+day),now))
        assertEquals("seconds",ShelfFreshness.CURRENT,TopShelf.freshness(program("a",engaged=(now-day)/1000),now))
        assertEquals("observed time wins",ShelfFreshness.CURRENT,TopShelf.freshness(program("a",engaged=now-90*day,observed=now-day),now))
    }

    @Test fun theFocusMustRestBetween150And250Ms() {assertTrue(TopShelf.delayMs in 150L..250L)}

    private fun home(enabled:Boolean,block:(NovaHomeActivity,()->String,(String)->Unit,(Long)->Unit)->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get()
            val clock=shadowOf(Looper.getMainLooper())
            clock.idleFor(Duration.ofMillis(500))
            a.prefs.edit().putBoolean("reduced",true).putString("visible_cards","3").putBoolean("topshelf",enabled).commit()
            val favorite=a.favoriteApps().first().pkg
            val examples=NovaDemo.feed(a,"cinema",emptySet()).items
            a.feed=NovaFeed((0 until 6).map {examples[it%examples.size].copy(pkg=favorite,contentId="shelf-$it",rowId="$it",title="Titre $it",continueType=0,position=100,duration=1000,engaged=a.wallClock()-1000)},ListingStatus.READY)
            a.selected=null;a.focusKey=null;a.carouselFirst=0;a.draw(false);clock.idleFor(Duration.ofMillis(500))
            fun text(tag:String)=(a.ui.findViewWithTag<View>(tag) as TextView).text.toString()
            fun focus(tag:String) {assertTrue(tag,requireNotNull(a.ui.findViewWithTag<View>(tag)).requestFocus())}
            block(a,{text("hero-title")},{focus(it)},{clock.idleFor(Duration.ofMillis(it))})
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun disabledByDefaultTheWelcomeHeroStaysWhateverTheFavorite() {
        assertFalse(NovaHomeActivity::class.java.name.isEmpty())
        home(false) {a,title,focus,wait->
            focus("nav:home");wait(300);val welcome=title()
            focus("dock:"+a.favoriteApps().first().pkg);wait(600)
            assertEquals(welcome,title())
        }
    }

    @Test fun enabledTheContentAppearsAfterTheDelayAndOnlyIfTheFocusStaysThere() {
        home(true) {a,title,focus,wait->
            focus("nav:home");wait(300);val welcome=title();val selected=a.selected
            val first="dock:"+a.favoriteApps().first().pkg
            focus(first);wait(TopShelf.delayMs-80)
            assertEquals("before the delay the welcome is still there",welcome,title())
            wait(160)
            assertTrue("after the delay: "+title(),title().startsWith("Titre"))
            assertSame("the selected content is untouched",selected,a.selected)
            val root=a.window.decorView
            val bitmap=android.graphics.Bitmap.createBitmap(root.width,root.height,android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(bitmap))
            java.io.File("build/reports/nova-qa").apply {mkdirs()}.resolve("topshelf-focused-favorite.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
            bitmap.recycle()
            focus("nav:home");wait(50)
            assertEquals("leaving the favorite restores the welcome",welcome,title())
            focus(first);wait(TopShelf.delayMs-120)
            focus("nav:home");wait(600)
            assertEquals("a focus that does not stay shows nothing",welcome,title())
        }
    }

    @Test fun aFavoriteWithoutPublishedContentKeepsTheWelcome() {
        home(true) {a,title,focus,wait->
            val other=a.favoriteApps().firstOrNull {it.pkg!=a.feed.items.first().pkg} ?: return@home
            focus("nav:home");wait(300);val welcome=title()
            focus("dock:"+other.pkg);wait(600)
            assertEquals(welcome,title())
            assertNotEquals("",title())
        }
    }
}
