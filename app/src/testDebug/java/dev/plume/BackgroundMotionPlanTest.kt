package dev.plume

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The geometry of the cinematic camera: every pose it takes keeps the picture over the whole view. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class BackgroundMotionPlanTest {
    private fun layout(bw:Int,bh:Int,w:Int=1920,h:Int=1080)=BackgroundMotion.Layout(backdropGeometry(bw,bh,w,h),bw,bh,w,h)
    private val shapes=listOf(1920 to 1080,3840 to 2160,2560 to 1080,1920 to 1280,1600 to 1200,2000 to 900,1920 to 1100)
    private fun fractions()=(0..40).map {it/40f}

    @Test fun theChoiceIsStaticUntilTheHouseholdMakesOne() {
        assertEquals(BackgroundMotionMode.NONE,BackgroundMotionMode.of(null))
        assertEquals(BackgroundMotionMode.NONE,BackgroundMotionMode.of("garbage"))
        for(mode in BackgroundMotionMode.entries) assertEquals(mode,BackgroundMotionMode.of(mode.name))
        assertEquals(listOf("NONE","CINEMATIC_DRIFT","CINEMATIC_ZOOM"),BackgroundMotionMode.entries.map {it.name})
    }
    @Test fun theSlideIsASwitchOfItsOwnAndTheOldFourthModeBecomesIt() {
        val prefs=org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("bg-test",0)
        fun read()=BackgroundMotionChoice.read(prefs)
        assertEquals(BackgroundMotionChoice(BackgroundMotionMode.NONE,false),read())
        prefs.edit().putString("bg_motion","CINEMATIC_ZOOM").putBoolean("bg_slide",true).commit()
        assertEquals("the two add up",BackgroundMotionChoice(BackgroundMotionMode.CINEMATIC_ZOOM,true),read())
        prefs.edit().clear().putString("bg_motion","DIRECTIONAL_TRANSITION").commit()
        assertEquals(BackgroundMotionChoice(BackgroundMotionMode.NONE,true),read())
        assertEquals("NONE",prefs.getString("bg_motion",null));assertTrue(prefs.getBoolean("bg_slide",false))
        // Moving the slider afterwards leaves the switch as it was.
        prefs.edit().putString("bg_motion","CINEMATIC_DRIFT").commit()
        assertEquals(BackgroundMotionChoice(BackgroundMotionMode.CINEMATIC_DRIFT,true),read())
    }
    @Test fun theZoomPushesInSlowlyAndNeverUncoversAnEdge() {
        for((bw,bh) in shapes) {
            val l=layout(bw,bh);val plan=BackgroundMotion.zoom(l)
            assertNotNull("$bw×$bh",plan)
            assertEquals(CameraPose.REST,plan!!.from)
            assertEquals(BackgroundMotion.ZOOM_END,plan.to.scale,.001f)
            assertEquals(15_000L,plan.durationMs);assertTrue(plan.delayMs in 400..600)
            for(f in fractions()) assertTrue("$bw×$bh at $f",BackgroundMotion.covers(l,plan.from.mix(plan.to,BackgroundMotion.ease.getInterpolation(f))))
        }
    }
    @Test fun theZoomAnchorsAwayFromTheTitleAndMovesNothingElse() {
        val l=layout(1920,1080);val plan=BackgroundMotion.zoom(l)!!
        // Scale about a fixed point: that point does not move.
        val (ax,ay)=BackgroundMotion.anchorOf(l)
        assertTrue(ax>l.w/2f)
        assertEquals(ax,plan.to.scale*ax+plan.to.x,.01f);assertEquals(ay,plan.to.scale*ay+plan.to.y,.01f)
    }
    @Test fun theDriftTravelsBetweenTwoValidPosesWithinItsAmplitude() {
        for((bw,bh) in shapes) for(seed in 0..7) {
            val l=layout(bw,bh);val plan=BackgroundMotion.drift(l,seed)
            assertNotNull("$bw×$bh seed $seed",plan)
            assertEquals("it sets off from the picture as shown",CameraPose.REST,plan!!.from);assertTrue(plan.to.scale in 1.07f..1.09f)
            assertTrue(plan.durationMs in 15_000..18_000);assertTrue(plan.delayMs in 400..600)
            for(f in fractions()) assertTrue("$bw×$bh seed $seed at $f",BackgroundMotion.covers(l,plan.from.mix(plan.to,BackgroundMotion.ease.getInterpolation(f))))
            // A point of the picture moves by at most 2 % of the width and 1 % of the height (the scale moves it too, so measure the anchor).
            val ax=l.w*.55f;val ay=l.h*.5f
            val moveX=(plan.to.scale*ax+plan.to.x)-(plan.from.scale*ax+plan.from.x);val moveY=(plan.to.scale*ay+plan.to.y)-(plan.from.scale*ay+plan.from.y)
            assertTrue("x $moveX",Math.abs(moveX)<=l.w*.02f+.5f);assertTrue("y $moveY",Math.abs(moveY)<=l.h*.01f+.5f)
        }
    }
    @Test fun theSamePictureAlwaysDriftsTheSameWayAndFourWaysExist() {
        val l=layout(1920,1080)
        assertEquals(BackgroundMotion.drift(l,"série".hashCode()),BackgroundMotion.drift(l,"série".hashCode()))
        assertEquals(4,(0..3).map {BackgroundMotion.drift(l,it)!!.to}.toSet().size)
    }
    @Test fun aPictureWithTooLittleDetailStaysStill() {
        // 780 wide: laid at ×2.46, it is already enlarged past what a movement may add to.
        assertNull(BackgroundMotion.zoom(layout(780,439)));assertNull(BackgroundMotion.drift(layout(780,439),0))
        // ×1.5 exactly: no room left.
        assertNull(BackgroundMotion.zoom(layout(1280,720)))
        // ×1.2: the zoom is kept to what the detail allows.
        val plan=BackgroundMotion.zoom(layout(1600,900))!!
        assertTrue(plan.to.scale<=BackgroundMotion.ZOOM_END && plan.to.scale*1.2f<=BackgroundMotion.MAX_UPSCALE+.001f)
        assertEquals(1.25f,BackgroundMotion.zoomLimit(layout(1600,900),9f),.001f)
    }
    @Test fun aPortraitPictureIsFittedNotMoved() {
        val l=layout(800,1200)
        assertFalse(l.usable);assertNull(BackgroundMotion.zoom(l));assertNull(BackgroundMotion.drift(l,1))
        assertEquals(1f,BackgroundMotion.slideScale(l,40f),0f)
        // In a slide it is moved sideways, never enlarged.
        assertEquals(CameraPose(1f,-l.w*.02f,0f),BackgroundMotion.slideAt(l,-1))
    }
    @Test fun aSlideGrowsTheCoverJustEnoughAndKeepsItOverTheView() {
        for((bw,bh) in shapes) {
            val l=layout(bw,bh);val offset=BackgroundMotion.slideOffset(l)
            assertTrue("$bw×$bh offset $offset",offset>=l.w*.015f && offset<=l.w*.025f)
            for(dir in listOf(-1,1)) {
                val pose=BackgroundMotion.slidePose(l,dir,offset)
                assertTrue(BackgroundMotion.covers(l,pose));assertTrue(pose.scale<=1.1001f)
                // It really is shifted toward its side.
                assertTrue(dir*(pose.x-l.w/2f*(1-pose.scale))>0)
                for(f in fractions()) assertTrue(BackgroundMotion.covers(l,pose.mix(CameraPose.REST,f)))
            }
        }
        // A 16:9 picture on a 16:9 view has no overscan of its own: the cover grows by 4 % to move by 2 %.
        val l=layout(1920,1080)
        assertEquals(1.04f,BackgroundMotion.slideScale(l,l.w*.02f),.001f)
    }
    @Test fun aSlideThatWouldNeedAHugeCoverIsShortened() {
        val l=layout(1920,1080)
        val off=BackgroundMotion.slideOffset(l)
        assertTrue(off<=l.w*.02f+.01f)
        assertTrue(BackgroundMotion.slideScale(l,off)<=1.1001f)
    }
    @Test fun anyPoseIsBroughtBackOverTheView() {
        val l=layout(2560,1080)
        val wild=BackgroundMotion.clamp(l,CameraPose(1.03f,500f,-400f))
        assertTrue(BackgroundMotion.covers(l,wild))
        assertTrue(BackgroundMotion.covers(l,BackgroundMotion.clamp(l,CameraPose(1f,-9000f,9000f))))
    }
}
