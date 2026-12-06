package dev.plume

import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 0.12.0 stage A: motion roles and the coordinator that keeps transitions interruptible, retargetable and reversible. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class NovaMotionTest {
    private fun view()=View(RuntimeEnvironment.getApplication())

    @Test fun everyDurationNovaUsesStaysInsideItsRole() {
        val table=listOf(
            MotionRole.EMPHASIS to listOf(NovaDesign.focusMs,glowMs,pillMs,ZapMotion.focusMs,ZapMotion.shadeMs),
            MotionRole.FEEDBACK to listOf(ZapMotion.fadeMs),
            MotionRole.TAB_SWIPE to listOf(pageSlideMs,ZapMotion.closeMs,180L),
            MotionRole.GLASS to listOf(revealMs,closeMs,ZapMotion.revealMs),
            MotionRole.SHARED to listOf(NovaDesign.heroMs.toLong(),280L),
        )
        for((role,values) in table) for(v in values) assertTrue("$v ms is outside ${role.name} ${role.min}-${role.max}",v in role.min..role.max)
    }

    @Test fun roleRangesAreTheTargetsOfTheSpecification() {
        assertEquals(80L..120L,MotionRole.FEEDBACK.min..MotionRole.FEEDBACK.max)
        assertEquals(100L..150L,MotionRole.EMPHASIS.min..MotionRole.EMPHASIS.max)
        assertEquals(160L..200L,MotionRole.TAB_SWIPE.min..MotionRole.TAB_SWIPE.max)
        assertEquals(180L..220L,MotionRole.GLASS.min..MotionRole.GLASS.max)
        assertEquals(220L..300L,MotionRole.SHARED.min..MotionRole.SHARED.max)
        for(r in MotionRole.entries) {assertTrue(r.standard in r.min..r.max);assertEquals(r.max,r.clamp(10_000L));assertEquals(r.min,r.clamp(1L))}
    }

    @Test fun withoutMotionTheEndStateIsAppliedAtOnceAndEndRuns() {
        val m=NovaMotion {false};val v=view();var ended=0
        m.run(v,"open",MotionRole.GLASS,MotionTarget(alpha=0f,scale=.9f,y=40f)) {ended++}
        assertEquals(0f,v.alpha,0f);assertEquals(.9f,v.scaleX,0f);assertEquals(.9f,v.scaleY,0f);assertEquals(40f,v.translationY,0f)
        assertEquals(1,ended);assertEquals(1,m.immediate);assertEquals(0,m.started);assertFalse(m.running(v))
    }

    @Test fun reverseReturnsToWhereTheTransitionStarted() {
        val m=NovaMotion {false};val v=view().apply {alpha=.8f;translationX=12f;scaleX=1.1f;scaleY=1.1f}
        m.run(v,"open",MotionRole.GLASS,MotionTarget(alpha=0f,scale=2f,x=300f))
        assertEquals(0f,v.alpha,0f)
        assertTrue(m.reverse(v,"open",MotionRole.GLASS))
        assertEquals(.8f,v.alpha,0f);assertEquals(12f,v.translationX,0f);assertEquals(1.1f,v.scaleX,0f)
        assertEquals(1,m.reversed)
        assertFalse("the transition is forgotten once reversed",m.reverse(v,"open",MotionRole.GLASS))
    }

    @Test fun anotherTransitionOfTheSameViewInterruptsAndTheSameIdRetargets() {
        val m=NovaMotion {true};val v=view()
        m.run(v,"open",MotionRole.GLASS,MotionTarget(alpha=1f))
        assertTrue(m.running(v,"open"));assertEquals(1,m.started)
        m.run(v,"open",MotionRole.GLASS,MotionTarget(alpha=.5f))
        assertEquals("same id: retargeted, not interrupted",1,m.retargeted);assertEquals(0,m.interrupted)
        m.run(v,"close",MotionRole.GLASS,MotionTarget(alpha=0f))
        assertEquals("another id: the first one is interrupted",1,m.interrupted)
        assertFalse(m.running(v,"open"));assertTrue(m.running(v,"close"))
        m.cancel(v);assertFalse(m.running(v))
    }

    @Test fun reversingAnOtherViewsTransitionDoesNothing() {
        val m=NovaMotion {false};val a=view();val b=view()
        m.run(a,"open",MotionRole.GLASS,MotionTarget(alpha=0f))
        assertFalse(m.reverse(b,"open",MotionRole.GLASS))
        assertFalse(m.reverse(a,"other",MotionRole.GLASS))
        assertEquals(0,m.reversed)
    }
}
