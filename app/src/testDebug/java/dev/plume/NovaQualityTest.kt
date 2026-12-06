package dev.plume

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.12.0 stage A: the quality policy steps down quickly, comes back slowly and never oscillates. */
class NovaQualityTest {
    private val budget=1000f/60f
    private fun smooth()=FrameWindow(120,1,budget*.9f,budget)
    private fun rough()=FrameWindow(120,30,budget*2f,budget)
    private fun middling()=FrameWindow(120,6,budget*1.2f,budget)

    @Test fun startsBalancedAndNeverBelowEssentialOrAboveSpatial() {
        val p=FxPolicy(recoverAfterMs=0)
        assertEquals(FxLevel.BALANCED,p.level)
        var now=0L
        repeat(40) {p.observe(rough(),now);now+=1000}
        assertEquals(FxLevel.ESSENTIAL,p.level)
        repeat(80) {p.observe(smooth(),now);now+=1000}
        assertEquals(FxLevel.SPATIAL,p.level)
    }

    @Test fun oneBadWindowChangesNothingButTwoStepDown() {
        val p=FxPolicy()
        assertNull(p.observe(rough(),0));assertEquals(FxLevel.BALANCED,p.level)
        assertEquals(FxLevel.ESSENTIAL,p.observe(rough(),1000))
    }

    @Test fun aWindowInBetweenInterruptsTheStreak() {
        val p=FxPolicy()
        p.observe(rough(),0);p.observe(middling(),1000);p.observe(rough(),2000)
        assertEquals(FxLevel.BALANCED,p.level)
    }

    @Test fun recoveryNeedsManyGoodWindowsAndTime() {
        val p=FxPolicy(recoverAfterMs=30_000)
        p.observe(rough(),0);p.observe(rough(),1000);assertEquals(FxLevel.ESSENTIAL,p.level)
        for(i in 0 until 7) assertNull(p.observe(smooth(),2000L+i*1000))
        assertEquals("eight good windows but under 30 s: still essential",FxLevel.ESSENTIAL,p.level)
        assertEquals(FxLevel.BALANCED,p.observe(smooth(),35_000))
        assertEquals("recovery is one step at a time",FxLevel.BALANCED,p.level)
    }

    @Test fun smallWindowsSayNothing() {
        val p=FxPolicy()
        repeat(10) {p.observe(FrameWindow(10,10,budget*5,budget),it*1000L)}
        assertEquals(FxLevel.BALANCED,p.level)
    }

    @Test fun theCeilingOfADeviceHoldsTheAutomaticLevelBack() {
        val p=FxPolicy(recoverAfterMs=0)
        p.observe(smooth(),0,FxLevel.ESSENTIAL)
        assertEquals(FxLevel.ESSENTIAL,p.level)
    }

    @Test fun theSettingDecidesAndOnlyTheLabReachesExperimental() {
        val caps=FxCapabilities(34,true,true,false,256,60f)
        assertEquals(FxLevel.ESSENTIAL,FxResolve.level(FxSetting.ECONOMY,FxLevel.SPATIAL,true,caps))
        assertEquals(FxLevel.BALANCED,FxResolve.level(FxSetting.BALANCED,FxLevel.SPATIAL,true,caps))
        assertEquals(FxLevel.SPATIAL,FxResolve.level(FxSetting.IMMERSIVE,FxLevel.ESSENTIAL,false,caps))
        assertEquals(FxLevel.EXPERIMENTAL,FxResolve.level(FxSetting.IMMERSIVE,FxLevel.ESSENTIAL,true,caps))
        assertEquals(FxLevel.BALANCED,FxResolve.level(FxSetting.AUTO,FxLevel.BALANCED,true,caps))
        assertTrue("automatic never reaches the lab level",FxResolve.level(FxSetting.AUTO,FxLevel.SPATIAL,true,caps)<FxLevel.EXPERIMENTAL)
    }

    @Test fun aWeakDeviceIsKeptEssentialInAutomaticMode() {
        val weak=FxCapabilities(30,false,false,true,64,60f)
        assertEquals(FxLevel.ESSENTIAL,weak.ceiling)
        assertEquals(FxLevel.ESSENTIAL,FxResolve.level(FxSetting.AUTO,FxLevel.SPATIAL,false,weak))
    }

    @Test fun unknownSettingFallsBackToAutomatic() {
        assertEquals(FxSetting.AUTO,FxSetting.of(null));assertEquals(FxSetting.AUTO,FxSetting.of("turbo"));assertEquals(FxSetting.ECONOMY,FxSetting.of("economy"))
    }
}
