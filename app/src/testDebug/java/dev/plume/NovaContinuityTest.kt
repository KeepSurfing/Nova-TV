package dev.plume

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 0.12.0: a panel opened from a card, a channel or an application banner comes out of it and goes back into it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaContinuityTest {
    private fun texts(v:View,out:MutableList<String> = mutableListOf()):List<String> {
        if(v is TextView) out+=v.text.toString()
        if(v is ViewGroup) for(i in 0 until v.childCount) texts(v.getChildAt(i),out)
        return out
    }
    private fun home(block:(NovaHomeActivity,(String)->Unit,(Long)->Unit)->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get();val clock=shadowOf(Looper.getMainLooper())
            clock.idleFor(Duration.ofMillis(500))
            a.prefs.edit().putBoolean("reduced",true).putString("visible_cards","3").commit()
            val examples=NovaDemo.feed(a,"cinema",emptySet()).items
            val favorite=a.favoriteApps().first().pkg
            a.feed=NovaFeed((0 until 4).map {examples[it%examples.size].copy(pkg=favorite,contentId="c-$it",rowId="$it",title="Titre $it",continueType=0,position=100,duration=1000,engaged=a.wallClock()-1000)})
            a.selected=null;a.focusKey=null;a.carouselFirst=0;a.draw(false);clock.idleFor(Duration.ofMillis(500))
            block(a,{tag->assertTrue(tag,requireNotNull(a.ui.findViewWithTag<View>(tag)).requestFocus())},{clock.idleFor(Duration.ofMillis(it))})
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun aCarriedPanelIsCarriedInAndBackOutToTheViewThatHadTheFocus() {
        home {a,focus,wait->
            val tile="dock:"+a.favoriteApps().first().pkg
            focus(tile);wait(100)
            val before=a.fx.motion.started+a.fx.motion.immediate
            a.menu("Titre","Corps",listOf("Fermer" to {}),carry=true);wait(300)
            assertNotNull("a window holds the panel",a.dialog)
            assertTrue("the panel was carried in from the focused tile",a.fx.motion.started+a.fx.motion.immediate>before)
            val reversed=a.fx.motion.reversed
            a.dialog!!.onBackPressed();wait(600)
            assertEquals("Back reverses to the origin",reversed+1,a.fx.motion.reversed)
            assertNull("the panel is gone",a.dialog)
            assertEquals("the focus is back on the tile",tile,a.ui.findFocus()?.tag)
        }
    }

    @Test fun aPlainMenuIsNotCarried() {
        home {a,focus,wait->
            focus("dock:"+a.favoriteApps().first().pkg);wait(100)
            val before=a.fx.motion.started+a.fx.motion.immediate
            a.menu("Titre","Corps",listOf("Fermer" to {}));wait(300)
            assertEquals(before,a.fx.motion.started+a.fx.motion.immediate)
            a.dialog!!.dismiss();wait(100)
        }
    }

    @Test fun theApplicationBannerShowsItsLocalContextAndKeepsItsMenu() {
        home {a,focus,wait->
            val pkg=a.favoriteApps().first().pkg
            focus("dock:"+pkg);wait(100)
            assertTrue(a.ui.findViewWithTag<View>("dock:"+pkg).performLongClick());wait(300)
            val shown=texts(a.dialog!!.window!!.decorView)
            assertTrue("its place: $shown",shown.any {it.contains("favorite") || it.contains("favorite".replaceFirstChar(Char::uppercase)) || it.contains("Application favorite")})
            assertTrue("what it published: $shown",shown.any {it.contains("4 reprises") || it.contains("4 items")})
            assertTrue("the former actions stay: $shown",shown.size>3)
            val root=a.dialog!!.window!!.decorView
            val bitmap=android.graphics.Bitmap.createBitmap(root.width.coerceAtLeast(1),root.height.coerceAtLeast(1),android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(bitmap))
            java.io.File("build/reports/nova-qa").apply {mkdirs()}.resolve("continuity-app-context.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
            bitmap.recycle()
            a.dialog!!.onBackPressed();wait(600)
        }
    }

    @Test fun aLongPressOnAContinueWatchingCardOpensTheCarriedMenuWhileOkStillResumes() {
        home {a,focus,wait->
            val card=requireNotNull(a.ui.findViewWithTag<View>("card:"+a.feed.items.first().stableKey))
            focus("card:"+a.feed.items.first().stableKey);wait(100)
            val before=a.fx.motion.started+a.fx.motion.immediate
            assertTrue(card.performLongClick());wait(300)
            assertNotNull(a.dialog)
            assertTrue("carried from the card",a.fx.motion.started+a.fx.motion.immediate>before)
            a.dialog!!.onBackPressed();wait(600)
            assertNull(a.dialog)
            assertTrue("the card keeps its short press",card.hasOnClickListeners())
        }
    }
}
