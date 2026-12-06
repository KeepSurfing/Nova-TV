package dev.plume

import android.content.Context
import android.content.Intent
import android.os.CancellationSignal
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList

/** 0.10.3: NBA and Today data are brought up to date once when NOVA comes to the front, after consent only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class NovaWarmTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private val prefs get()=app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE)
    private fun settle(ms:Long) {repeat((ms/100).toInt()) {shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));Thread.sleep(3)}}

    private class Espn:SportsSource {
        val files=HashMap<String,SportsFile>()
        val asked=CopyOnWriteArrayList<String>()
        override fun read(key:String)=synchronized(files) {files[key]}
        override fun fetch(key:String,old:SportsFile?,signal:CancellationSignal,validate:(ByteArray)->Unit):SportsFile {
            asked+=key
            val bytes=(if(key==FRENCH_CALENDAR) "" else """{"events":[]}""").toByteArray()
            return SportsFile(bytes,System.currentTimeMillis()).also {synchronized(files) {files[key]=it}}
        }
    }
    private class Sky:WeatherSource {
        val asked=CopyOnWriteArrayList<String>()
        override fun fetch(url:String):ByteArray {asked+=url;throw java.io.IOException("offline")}
    }

    private fun run(setup:android.content.SharedPreferences.Editor.()->Unit,block:(ActivityController<NovaHomeActivity>,NovaHomeActivity,Espn,Sky)->Unit) {
        prefs.edit().clear().putBoolean("reduced",true).apply(setup).commit()
        val intent=Intent(app,NovaHomeActivity::class.java).putExtra("nova_scenario","real")
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java,intent)
        ctrl.create()
        val a=ctrl.get();val espn=Espn();val sky=Sky()
        // Injected before the first resume: this test never reaches a provider.
        a.warm.source=espn;a.warm.connected={true};a.weather.source=sky;a.weather.connected={true}
        try {
            ctrl.start().postCreate(null).resume().visible()
            block(ctrl,a,espn,sky)
        } finally { ctrl.pause().stop().destroy() }
    }

    @Test fun nothingIsPreparedWithoutConsentNorBehindAnotherWindow()=run({}) { ctrl,a,espn,sky->
        // The other tests of the suite never give the window the focus: none of them prepares anything.
        settle(500);assertFalse(a.hasWindowFocus())
        ctrl.windowFocusChanged(true);settle(warmDelayMs+1000)
        assertTrue(espn.asked.isEmpty());assertTrue(sky.asked.isEmpty())
        a.prefs.edit().putBoolean("nba_network",true).putBoolean("weather_network",true).commit()
        ctrl.pause();ctrl.windowFocusChanged(false);ctrl.resume();settle(warmDelayMs+1000)
        assertFalse(a.hasWindowFocus())
        assertTrue("another window is in front",espn.asked.isEmpty() && sky.asked.isEmpty())
    }

    @Test fun consentedDataIsPreparedOnceAndNotWhileFresh()=run({putBoolean("nba_network",true).putBoolean("weather_network",true)}) { ctrl,a,espn,sky->
        ctrl.windowFocusChanged(true);settle(warmDelayMs-1000)
        assertTrue("the page loads first",espn.asked.isEmpty() && sky.asked.isEmpty())
        settle(2000)
        assertTrue(espn.asked.isNotEmpty())
        assertTrue("only scoreboards without the guide consent",espn.asked.all {it.startsWith(ESPN_SPORTS_BASE+"/basketball/nba/scoreboard")})
        assertEquals("each file once",espn.asked.size,espn.asked.toSet().size)
        assertTrue(espn.asked.contains(scoreboardKey(nbaSession(java.time.Instant.now()))))
        assertEquals(1,sky.asked.size)
        val before=espn.asked.size
        ctrl.pause();ctrl.resume();ctrl.windowFocusChanged(true);settle(warmDelayMs+1000)
        assertEquals("what is fresh is not asked for again",before,espn.asked.size)
        assertEquals("a failed forecast waits",1,sky.asked.size)
        assertEquals("home",a.page)
    }

    @Test fun theGuideNeedsItsOwnConsent()=run({putBoolean("nba_network",true).putBoolean("nba_guide",true)}) { ctrl,_,espn,sky->
        ctrl.windowFocusChanged(true);settle(warmDelayMs+1000)
        assertEquals(1,espn.asked.count {it==FRENCH_CALENDAR})
        assertTrue(sky.asked.isEmpty())
    }
}
