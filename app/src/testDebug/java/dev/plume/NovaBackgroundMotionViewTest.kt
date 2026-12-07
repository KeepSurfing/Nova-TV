package dev.plume

import android.graphics.Bitmap
import android.os.Looper
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The slow movements and the slide on a real view: when each moves, when it stops, and that nothing keeps asking for frames afterwards. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaBackgroundMotionViewTest {
    private fun picture(w:Int=1920,h:Int=1080)=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
    private var focus:(Boolean)->Unit={}
    private fun nothingLeft()=shadowOf(Looper.getMainLooper()).nextScheduledTaskTime==Duration.ZERO
    /** A gate that lets [frames] frames of the movement pass and then takes the window focus away: the camera waits where it is. */
    private fun pausingAfter(frames:Int):()->Boolean {var calls=0;return {if(++calls==frames) focus(false);true}}
    private fun run(block:(NovaBackdrop,(Long)->Unit)->Unit) {
        val ctrl=Robolectric.buildActivity(android.app.Activity::class.java).setup()
        try {
            val view=NovaBackdrop(ctrl.get())
            ctrl.get().setContentView(view,android.view.ViewGroup.LayoutParams(1920,1080))
            val clock=shadowOf(Looper.getMainLooper())
            focus={ctrl.windowFocusChanged(it)}
            ctrl.windowFocusChanged(true)
            clock.idleFor(Duration.ofMillis(100))
            assertTrue("the view is on screen and has the window focus",view.isShown && view.hasWindowFocus())
            view.measure(android.view.View.MeasureSpec.makeMeasureSpec(1920,android.view.View.MeasureSpec.EXACTLY),android.view.View.MeasureSpec.makeMeasureSpec(1080,android.view.View.MeasureSpec.EXACTLY))
            view.layout(0,0,1920,1080)
            block(view) {clock.idleFor(Duration.ofMillis(it))}
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun theStaticModeNeverMovesAnything() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true})
        v.show(picture(),true,1,7);wait(1000)
        assertEquals(0,v.cameraStarts);assertFalse(v.cameraRunning);assertFalse(v.sliding)
        assertEquals(CameraPose.REST,v.cameraPose)
        v.show(picture(),true,1,8);wait(30_000)
        assertEquals(0,v.cameraStarts);assertEquals(CameraPose.REST,v.cameraPose)
    }
    @Test fun theZoomWaitsForTheFocusThenRunsOnceAndStops() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,{true})
        v.show(picture(),true,0,1);wait(300)
        assertEquals("not before the focus settles",0,v.cameraStarts);assertEquals(CameraPose.REST,v.cameraPose)
        wait(1_000)
        assertEquals(1,v.cameraStarts);assertFalse("it has run its course",v.cameraRunning)
        assertEquals(BackgroundMotion.ZOOM_END,v.cameraPose.scale,.001f)
        val held=v.cameraPose;wait(20_000)
        assertEquals("it stays where it ended",held,v.cameraPose);assertEquals(1,v.cameraStarts)
        assertTrue("no callback is left to run",nothingLeft())
    }
    @Test fun comingBackWithTheSamePictureRestartsTheMovementFromRest() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,{true})
        v.show(picture(),true,0,1);wait(20_000)
        assertEquals(1,v.cameraStarts);assertEquals(BackgroundMotion.ZOOM_END,v.cameraPose.scale,.001f)
        v.still()
        v.replay();wait(300)
        assertEquals("rest again, the movement has not begun",CameraPose.REST,v.cameraPose)
        wait(1_000)
        assertEquals(2,v.cameraStarts)
        wait(20_000)
        assertEquals(BackgroundMotion.ZOOM_END,v.cameraPose.scale,.001f);assertTrue(nothingLeft())
    }
    @Test fun replayDoesNothingInTheStaticModeOrWithoutAPicture() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true});v.show(picture(),true,0,1);v.replay();wait(5_000)
        assertEquals(0,v.cameraStarts)
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,{true});v.show(null,true,0,2);v.replay();wait(5_000)
        assertEquals(0,v.cameraStarts)
    }
    @Test fun theMovementIsGradualAndCanWaitBehindAnotherWindow() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,pausingAfter(300))
        v.show(picture(),true,0,1);wait(1_000)
        assertTrue("it waits, not stopped",v.cameraRunning)
        assertTrue("part of the way: ${v.cameraPose}",v.cameraPose.scale>1.005f && v.cameraPose.scale<1.065f)
        val waiting=v.cameraPose;wait(30_000);assertEquals("nothing moves while another window has the focus",waiting,v.cameraPose)
        assertTrue("nothing is asked for",nothingLeft())
        focus(true);wait(20_000)
        assertFalse(v.cameraRunning);assertEquals(BackgroundMotion.ZOOM_END,v.cameraPose.scale,.001f)
    }
    @Test fun theDriftTravelsAndIsTheSameForTheSameKey() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_DRIFT,{true})
        v.show(picture(),true,0,"s1".hashCode());wait(2_000)
        val first=v.cameraPose;assertFalse(v.cameraRunning);assertTrue(first.scale>1.07f)
        v.show(picture(),true,0,"s2".hashCode());wait(2_000)
        assertTrue("another picture goes its own way",v.cameraPose!=first)
        v.show(picture(),true,0,"s1".hashCode());wait(2_000)
        assertEquals(first,v.cameraPose)
    }
    @Test fun aNewFocusCancelsTheMovementAndStartsAgainFromTheNewPicture() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,pausingAfter(300))
        v.show(picture(),true,0,1);wait(1_000)
        assertTrue(v.cameraRunning);assertTrue(v.cameraPose.scale>1f)
        val second=picture();v.show(second,true,1,2)
        assertSame(second,v.bitmap);assertFalse("the old movement is gone",v.cameraRunning)
        assertEquals("the new picture starts from the cover scale",CameraPose.REST,v.cameraPose)
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,{true});focus(true);wait(1_500)
        assertEquals(2,v.cameraStarts);assertEquals(BackgroundMotion.ZOOM_END,v.cameraPose.scale,.001f)
    }
    @Test fun rapidFocusStartsOnlyTheLastMovement() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_DRIFT,{true})
        var last=picture()
        repeat(6) {last=picture();v.show(last,true,1,it);wait(120)}
        assertSame(last,v.bitmap);assertEquals("no stale timer fired",0,v.cameraStarts)
        wait(1_000);assertEquals(1,v.cameraStarts)
    }
    @Test fun changingTheModeOrReducingMotionStopsAtOnce() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,pausingAfter(300))
        v.show(picture(),true,0,1);wait(1_000);assertTrue(v.cameraRunning)
        v.motion(BackgroundMotionMode.NONE,{true})
        assertFalse(v.cameraRunning);assertEquals(CameraPose.REST,v.cameraPose)
        focus(true);wait(20_000);assertEquals(1,v.cameraStarts);assertEquals(CameraPose.REST,v.cameraPose)
    }
    @Test fun aClosedGateKeepsThePictureWhereItIs() = run {v,wait->
        var calls=0
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,{++calls<300})
        v.show(picture(),true,0,1);wait(1_000)
        assertFalse(v.cameraRunning);val held=v.cameraPose;assertTrue("it moved a little: $held",held.scale>1f && held.scale<BackgroundMotion.ZOOM_END)
        wait(20_000);assertEquals(held,v.cameraPose);assertTrue(nothingLeft())
    }
    @Test fun aGateClosedBeforeTheStartMeansNoMovement() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_DRIFT,{false})
        v.show(picture(),true,0,1);wait(2_000);assertEquals(0,v.cameraStarts)
    }
    @Test fun aSmallPictureIsNotMovedAndNothingIsScheduled() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,{true})
        v.show(picture(780,439),true,0,1);wait(2_000)
        assertEquals(0,v.cameraStarts);assertEquals(CameraPose.REST,v.cameraPose)
    }
    @Test fun aSlideRunsOnTheNextPictureOnlyAndSettlesWithNothingLeft() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true},true)
        v.show(picture(),true,0,1);wait(400)
        val next=picture();v.show(next,true,1,2)
        assertTrue(v.sliding)
        // Scaled about the centre and moved right: a point on the right edge sits further out than the cover alone puts it.
        val pose=v.cameraPose;assertTrue("entering from the right: $pose",pose.scale>1f && pose.x>960f*(1-pose.scale)-1f)
        wait(300)
        assertFalse(v.sliding);assertEquals(CameraPose.REST,v.cameraPose);assertSame(next,v.bitmap)
        assertEquals(0,v.cameraStarts);assertTrue(nothingLeft())
    }
    @Test fun aSlideWithoutAHorizontalSenseIsTheOrdinaryCrossfade() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true},true)
        v.show(picture(),true,0,1);wait(400)
        v.show(picture(),true,0,2);assertFalse(v.sliding);assertTrue(v.fading)
        wait(400);assertFalse(v.fading)
    }
    @Test fun withoutTheSwitchNothingSlides() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,{true})
        v.show(picture(),true,0,1);wait(400);v.show(picture(),true,-1,2);assertFalse(v.sliding)
    }
    @Test fun reversingInTheMiddleOfASlideGoesOnFromWhereThePictureIs() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true},true)
        v.show(picture(),true,0,1);wait(400)
        v.show(picture(),true,1,2)
        val entering=v.cameraPose
        assertTrue("the new picture waits to the right, a little enlarged: $entering",entering.scale>1f)
        val last=picture();v.show(last,true,-1,3)
        assertTrue(v.sliding);assertSame(last,v.bitmap)
        val other=v.cameraPose
        assertTrue("the third waits to the other side: $other",other!=entering && other.scale>1f)
        wait(300);assertFalse(v.sliding);assertEquals(CameraPose.REST,v.cameraPose);assertSame(last,v.bitmap)
    }
    @Test fun theDriftSetsOffFromThePictureAsShownWithoutAJump() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_DRIFT,pausingAfter(4))
        v.show(picture(),true,0,3);wait(400)
        assertEquals(CameraPose.REST,v.cameraPose)
        wait(600)
        assertTrue(v.cameraRunning)
        val pose=v.cameraPose
        assertTrue("barely under way: $pose",pose.scale-1f<.001f && Math.abs(pose.x)<1f && Math.abs(pose.y)<1f)
    }
    @Test fun theSlideAddsUpWithEitherSlowMovement() = run {v,wait->
        for(mode in listOf(BackgroundMotionMode.CINEMATIC_DRIFT,BackgroundMotionMode.CINEMATIC_ZOOM)) {
            v.motion(mode,{true},true)
            v.show(picture(),true,0,1);wait(20_000)
            val starts=v.cameraStarts
            v.show(picture(),true,1,2)
            assertTrue("$mode slides in",v.sliding)
            wait(300)
            assertFalse(v.sliding);assertEquals("it lands where the movement begins",CameraPose.REST,v.cameraPose);assertEquals(starts,v.cameraStarts)
            wait(20_000)
            assertEquals(starts+1,v.cameraStarts);assertTrue(v.cameraPose.scale>1.06f);assertTrue(nothingLeft())
        }
    }
    @Test fun aPictureThatArrivesLateStillSlidesIn() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true},true)
        v.show(picture(),true,0,1);wait(400)
        // Asked for and not there yet: the old one goes its way.
        v.show(null,true,1);assertTrue(v.sliding)
        wait(1_000)
        v.show(picture(),true,1,2)
        assertTrue(v.sliding);assertTrue(v.cameraPose.scale>1f)
        wait(300);assertEquals(CameraPose.REST,v.cameraPose)
    }
    @Test fun aPortraitPictureSlidesWithoutBeingEnlarged() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true},true)
        v.show(picture(),true,0,1);wait(400)
        v.show(picture(800,1200),true,1,2)
        assertTrue(v.sliding);assertEquals(1f,v.cameraPose.scale,0f);assertTrue(v.cameraPose.x>0f)
    }
    @Test fun twoVeryLargePicturesStillArriveWithATransition() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true},true)
        v.show(picture(3840,2160),true,0,1);wait(400)
        v.show(picture(3840,2160),true,1,2)
        assertTrue(v.sliding);assertEquals("the one that leaves is let go",null,kept(v))
        wait(300);assertFalse(v.fading)
    }
    @Test fun aLargerSourceAnsweredAtOnceKeepsThePictureThatLeavesAndTheSlide() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true},true)
        val shown=picture();v.show(shown,true,0,1);wait(400)
        v.show(picture(1280,720),true,1,2)
        val larger=picture();v.sharpen(larger,true,2)
        assertSame(larger,v.bitmap);assertSame("the picture on screen is not dropped",shown,kept(v))
        val alpha=NovaBackdrop::class.java.getDeclaredField("previousAlpha").apply {isAccessible=true}
        assertEquals(1f,alpha.getFloat(v),0f)
        assertTrue(v.sliding)
        wait(300);assertEquals(CameraPose.REST,v.cameraPose);assertEquals(null,kept(v))
    }
    @Test fun aLargerSourceThatComesAfterwardsCrossesWithoutSliding() = run {v,wait->
        v.motion(BackgroundMotionMode.CINEMATIC_ZOOM,{true},true)
        v.show(picture(1280,720),true,1,2);wait(2_000)
        assertEquals("too little detail to move",0,v.cameraStarts)
        v.sharpen(picture(),true,2)
        assertTrue(v.fading);assertFalse(v.sliding)
        wait(20_000);assertEquals(1,v.cameraStarts)
    }
    private fun kept(v:NovaBackdrop)=NovaBackdrop::class.java.getDeclaredField("previous").apply {isAccessible=true}.get(v)
    @Test fun theViewHoldsOnlyTheLiveBitmapsAfterATransition() = run {v,wait->
        v.motion(BackgroundMotionMode.NONE,{true},true)
        v.show(picture(),true,0,1);wait(400);v.show(picture(),true,1,2);wait(400)
        val field=NovaBackdrop::class.java.getDeclaredField("previous").apply {isAccessible=true}
        assertEquals(null,field.get(v))
    }
}
