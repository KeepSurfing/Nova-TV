package dev.plume

import android.os.Looper
import android.view.View
import android.widget.HorizontalScrollView
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Continue Watching row keeps the focus on its first place and slides under it; the background mode follows the household's choice. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaCarouselMotionTest {
    private var windowFocus:(Boolean)->Unit={}
    private fun home(reduced:Boolean,mode:String?=null,slide:Boolean=false,block:(NovaHomeActivity,(String)->Unit,(Long)->Unit)->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get();val clock=shadowOf(Looper.getMainLooper())
            windowFocus={ctrl.windowFocusChanged(it)}
            clock.idleFor(Duration.ofMillis(500))
            val edit=a.prefs.edit().putBoolean("reduced",reduced).putString("visible_cards","3").putString("fx_quality","balanced")
            if(mode!=null) edit.putString(BackgroundMotionMode.PREF,mode)
            if(slide) edit.putBoolean(BackgroundMotionChoice.SLIDE_PREF,true)
            edit.commit()
            val examples=NovaDemo.feed(a,"cinema",emptySet()).items
            val favorite=a.favoriteApps().first().pkg
            a.feed=NovaFeed((0 until 7).map {examples[it%examples.size].copy(pkg=favorite,contentId="c-$it",rowId="$it",title="Titre $it",continueType=0,position=100,duration=1000,engaged=a.wallClock()-1000*it)})
            a.selected=null;a.focusKey=null;a.carouselFirst=0;a.draw(false);clock.idleFor(Duration.ofMillis(500))
            block(a,{tag->assertTrue(tag,requireNotNull(a.ui.findViewWithTag<View>(tag)).requestFocus())},{clock.idleFor(Duration.ofMillis(it))})
        } finally {ctrl.pause().stop().destroy()}
    }
    private fun cards(a:NovaHomeActivity):List<View> {
        val out=mutableListOf<View>()
        fun walk(v:View) {if((v.tag as? String)?.startsWith("card:")==true) out+=v;if(v is android.view.ViewGroup) for(i in 0 until v.childCount) walk(v.getChildAt(i))}
        walk(a.ui);return out
    }
    private fun rail(card:View)=generateSequence(card.parent) {it.parent}.filterIsInstance<HorizontalScrollView>().first()
    private fun left(v:View)=IntArray(2).also(v::getLocationInWindow)[0]

    @Test fun theFocusStaysOnTheFirstPlaceAndTheCardsSlideUnderIt() = home(true) {a,focus,wait->
        val all=cards(a);assertTrue(all.size>=7)
        focus(all[0].tag as String);wait(300)
        val first=left(all[0])
        for(i in 1..6) {
            focus(all[i].tag as String);wait(300)
            assertEquals("card $i has the focus at the first place",first.toFloat(),left(all[i]).toFloat(),3f)
            assertTrue(all[i].isFocused)
        }
        focus(all[3].tag as String);wait(300)
        assertEquals("and back: card 3 at the first place",first.toFloat(),left(all[3]).toFloat(),3f)
        focus(all[0].tag as String);wait(300)
        assertEquals(0,rail(all[0]).scrollX)
    }
    @Test fun aKeyPressMovesTheFocusToTheNextCardAndTheRowMovesWithAnAnimation() = home(false) {a,focus,wait->
        val all=cards(a);focus(all[0].tag as String);wait(600)
        val rail=rail(all[0]);assertEquals(0,rail.scrollX);val first=left(all[0])
        focus(all[1].tag as String)
        val target=(all[1].layoutParams as android.widget.FrameLayout.LayoutParams).leftMargin
        assertTrue("it has not jumped: scrollX ${rail.scrollX} of ~$target",rail.scrollX<target-20)
        wait(600)
        assertTrue("and it arrived: ${rail.scrollX}",rail.scrollX>0)
        assertEquals("card 1 is where card 0 was",first.toFloat(),left(all[1]).toFloat(),3f)
    }
    @Test fun theBackgroundModeIsStaticUntilTheHouseholdChoosesAndFollowsTheChoice() {
        for((choice,slide,expected) in listOf(Triple(null,false,BackgroundMotionMode.NONE to false),Triple("garbage",false,BackgroundMotionMode.NONE to false),
            Triple("CINEMATIC_ZOOM",false,BackgroundMotionMode.CINEMATIC_ZOOM to false),Triple("CINEMATIC_DRIFT",true,BackgroundMotionMode.CINEMATIC_DRIFT to true),
            Triple("DIRECTIONAL_TRANSITION",false,BackgroundMotionMode.NONE to true)))
            home(false,choice,slide) {a,focus,wait->
                val all=cards(a);focus(all[0].tag as String);wait(500)
                assertEquals(choice.toString(),expected,hero(a).motionMode to hero(a).directional)
            }
    }
    @Test fun reducedMotionKeepsTheChoiceButSuspendsTheMovement() = home(true,"CINEMATIC_DRIFT",true) {a,focus,wait->
        val all=cards(a);focus(all[0].tag as String);wait(500)
        assertEquals(BackgroundMotionMode.NONE,hero(a).motionMode);assertTrue(!hero(a).directional)
        assertTrue(a.prefs.getBoolean(BackgroundMotionChoice.SLIDE_PREF,false))
        assertEquals("the choice itself stays","CINEMATIC_DRIFT",a.prefs.getString(BackgroundMotionMode.PREF,null))
    }
    @Test fun theEconomyLevelSuspendsTheMovementWithoutChangingTheChoice() = home(false,"CINEMATIC_ZOOM") {a,focus,wait->
        a.prefs.edit().putString("fx_quality","economy").commit();a.draw(false);wait(500)
        val all=cards(a);focus(all[0].tag as String);wait(500)
        assertEquals(BackgroundMotionMode.NONE,hero(a).motionMode)
        assertEquals("CINEMATIC_ZOOM",a.prefs.getString(BackgroundMotionMode.PREF,null))
    }
    @Test fun leavingTheRowStopsTheCameraAndForgetsTheDirection() = home(false,"CINEMATIC_ZOOM") {a,focus,wait->
        val all=cards(a);focus(all[0].tag as String);wait(300);focus(all[1].tag as String);wait(300)
        assertEquals(1,lastIndex(a))
        focus("dock:"+a.favoriteApps().first().pkg);wait(300)
        assertNull(lastIndex(a));assertTrue(!hero(a).cameraRunning)
        assertEquals(CameraPose.REST,hero(a).cameraPose)
    }
    @Test fun theSettingsPageOffersTheSliderTheSwitchAndAPreviewThatFollowsThem() = home(false) {a,focus,wait->
        a.go("settings");wait(500)
        a.settingsCategory="appearance";a.draw(false);wait(500)
        fun preview()=a.ui.findViewWithTag<View>("motion:preview") as NovaBackdrop
        fun row(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag)) {tag}
        assertTrue("a picture is there to be moved",preview().bitmap!=null)
        // Three positions in order: none, drift, zoom, then round again.
        for(expected in listOf("CINEMATIC_DRIFT","CINEMATIC_ZOOM","NONE","CINEMATIC_DRIFT")) {
            row(BackgroundMotionMode.PREF).performClick();wait(100)
            assertEquals(expected,a.prefs.getString(BackgroundMotionMode.PREF,null))
            assertEquals(expected,preview().motionMode.name)
        }
        assertEquals("Mouvement de l’image, Drift",row(BackgroundMotionMode.PREF).contentDescription)
        row(BackgroundMotionChoice.SLIDE_PREF).performClick();wait(500)
        assertTrue(a.prefs.getBoolean(BackgroundMotionChoice.SLIDE_PREF,false))
        assertEquals("the slider keeps its value",BackgroundMotionMode.CINEMATIC_DRIFT,preview().motionMode);assertTrue(preview().directional)
        windowFocus(true);focus(BackgroundMotionMode.PREF);wait(20_000)
        assertTrue("the preview played the movement",preview().cameraStarts>0)
        // The preview and both rows are in view together.
        glide(a,wait)
        val seen=android.graphics.Rect()
        for(v in listOf(preview(),row(BackgroundMotionMode.PREF),row(BackgroundMotionChoice.SLIDE_PREF)))
            assertTrue(v.tag.toString(),v.getGlobalVisibleRect(seen) && seen.height()==v.height)
        val shot=android.graphics.Bitmap.createBitmap(a.ui.width,a.ui.height,android.graphics.Bitmap.Config.ARGB_8888);a.ui.draw(android.graphics.Canvas(shot))
        java.io.File("build/reports/nova-views").apply {mkdirs()}.resolve("motion-settings.png").outputStream().use {shot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
    }
    @Test fun theRemoteBringsThePreviewAndBothRowsIntoViewTogether() = home(false) {a,focus,wait->
        a.go("settings");wait(500)
        a.settingsCategory="appearance";a.draw(false);wait(500)
        focus("cinema_effect");wait(300)
        // Down with the keys, as a remote does: the list scrolls by itself on the way.
        repeat(8) {
            if(a.ui.findFocus()?.tag!=BackgroundMotionMode.PREF) {
                for(action in listOf(android.view.KeyEvent.ACTION_DOWN,android.view.KeyEvent.ACTION_UP))
                    a.dispatchKeyEvent(android.view.KeyEvent(action,android.view.KeyEvent.KEYCODE_DPAD_DOWN))
                glide(a,wait)
            }
        }
        assertEquals(BackgroundMotionMode.PREF,a.ui.findFocus()?.tag)
        val seen=android.graphics.Rect()
        for(tag in listOf("motion:preview",BackgroundMotionMode.PREF,BackgroundMotionChoice.SLIDE_PREF)) {
            val v=requireNotNull(a.ui.findViewWithTag<View>(tag))
            assertTrue(tag,v.getGlobalVisibleRect(seen) && seen.height()==v.height)
        }
    }
    @Test fun withTheSlideThePictureOnScreenWaitsForItsSuccessor() = home(false,null,true) {a,focus,wait->
        val all=cards(a);focus(all[0].tag as String)
        repeat(200) {if(hero(a).bitmap==null) {Thread.sleep(20);wait(50)}}
        val shown=requireNotNull(hero(a).bitmap)
        focus(all[1].tag as String)
        assertTrue("still there while the next one loads",hero(a).bitmap===shown)
        repeat(200) {if(hero(a).bitmap===shown) {Thread.sleep(20);wait(50)}}
        assertTrue("the next one took its place",hero(a).bitmap!=null && hero(a).bitmap!==shown)
        // Too long: it leaves all the same.
        focus(all[2].tag as String)
        val page=a.javaClass.getDeclaredField("homePage").apply {isAccessible=true}.get(a)!!
        (page.javaClass.getDeclaredField("letGo").apply {isAccessible=true}.get(page) as Runnable).run()
        assertNull(hero(a).bitmap)
    }
    /** Drawn frame by frame: a gliding list only moves as it is drawn. */
    private fun glide(a:NovaHomeActivity,wait:(Long)->Unit) {
        val canvas=android.graphics.Canvas(android.graphics.Bitmap.createBitmap(a.ui.width,a.ui.height,android.graphics.Bitmap.Config.ARGB_8888))
        repeat(30) {wait(20);a.ui.draw(canvas)}
    }
    private fun hero(a:NovaHomeActivity):NovaBackdrop {
        val page=a.javaClass.getDeclaredField("homePage").apply {isAccessible=true}.get(a)!!
        return page.javaClass.getDeclaredField("hero").apply {isAccessible=true}.get(page) as NovaBackdrop
    }
    private fun lastIndex(a:NovaHomeActivity):Int? {
        val page=a.javaClass.getDeclaredField("homePage").apply {isAccessible=true}.get(a)!!
        return page.javaClass.getDeclaredField("lastCardIndex").apply {isAccessible=true}.get(page) as Int?
    }
}
