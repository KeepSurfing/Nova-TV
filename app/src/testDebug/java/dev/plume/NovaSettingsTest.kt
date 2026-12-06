package dev.plume

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import java.io.File
import java.time.Duration
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The two-column settings: browsing categories, entering a panel, changing values and coming back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaSettingsTest {
    private class Screen(val a:NovaHomeActivity) {
        fun settle(ms:Long=400) {shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))}
        fun view(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag)) {tag+" on "+a.page}
        fun focused()=a.ui.findFocus()?.tag?.toString()
        fun send(action:Int,code:Int,repeat:Int=0):Boolean {
            val now=SystemClock.uptimeMillis();return a.dispatchKeyEvent(KeyEvent(now,now,action,code,repeat))
        }
        /** The views take the key first, then the framework moves the focus: the host does the second part. */
        fun press(code:Int,times:Int=1) {
            repeat(times) {
                val direction=when(code) {KeyEvent.KEYCODE_DPAD_UP->View.FOCUS_UP;KeyEvent.KEYCODE_DPAD_DOWN->View.FOCUS_DOWN
                    KeyEvent.KEYCODE_DPAD_LEFT->View.FOCUS_LEFT;else->View.FOCUS_RIGHT}
                if(!send(KeyEvent.ACTION_DOWN,code)) a.ui.findFocus()?.focusSearch(direction)?.requestFocus(direction)
                send(KeyEvent.ACTION_UP,code);settle()
            }
        }
        fun up()=press(KeyEvent.KEYCODE_DPAD_UP)
        fun down(times:Int=1)=press(KeyEvent.KEYCODE_DPAD_DOWN,times)
        fun left(times:Int=1)=press(KeyEvent.KEYCODE_DPAD_LEFT,times)
        fun right(times:Int=1)=press(KeyEvent.KEYCODE_DPAD_RIGHT,times)
        fun ok() {assertTrue(a.ui.findFocus().performClick());settle()}
        fun back() {@Suppress("DEPRECATION") a.onBackPressed();settle()}
        fun snap(name:String) {
            repeat(8) {Thread.sleep(10);settle(50)}
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            val dir=File("build/reports/nova-settings").apply {mkdirs()}
            File(dir,"$name.png").outputStream().use {assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))};bitmap.recycle()
        }
        fun open() {a.go("settings",true,"nav:settings");settle(1_000)}
    }

    private fun run(block:Screen.()->Unit) {
        RuntimeEnvironment.getApplication().getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear().putBoolean("reduced",true).commit()
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup().visible()
        try {
            val screen=Screen(ctrl.get());ctrl.windowFocusChanged(true)
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(20)
            while(!screen.a.loaded && System.nanoTime()<end) {Thread.sleep(10);screen.settle(20)}
            assertTrue(screen.a.loaded);screen.settle()
            screen.block()
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun categoriesFillThePanelAndBackReturnsThroughThem()=run {
        open();assertEquals("nav:settings",focused())
        down();assertEquals("set:home",focused());assertNotNull(view("history_limit"))
        down();assertEquals("set:appearance",focused());assertNotNull(view("cinema_effect"))
        assertNull("one panel at a time",a.ui.findViewWithTag<View>("history_limit"))
        right();assertEquals("cinema_effect",focused())
        right();assertEquals(0,a.prefs.getInt("cinema_effect",-9));assertEquals("cinema_effect",focused())
        left(3);assertEquals(-1,a.prefs.getInt("cinema_effect",-9));assertEquals("the end of a track holds",  "cinema_effect",focused())
        down();assertEquals("cinema_dim",focused());right();assertEquals("strong",a.prefs.getString("cinema_dim",null))
        down();assertEquals("cinema_behavior",focused());right();assertEquals("wall",a.prefs.getString("cinema_behavior",null))
        back();assertEquals("set:appearance",focused())
        right();assertEquals("the panel remembers its row","cinema_behavior",focused())
        back();back();assertEquals("home",a.page)
    }

    @Test fun upFromThePanelReachesTheMenuAndComesBackDown()=run {
        open();down(3);assertEquals("set:clock",focused())
        right();assertEquals("clock",focused())
        left();assertEquals("left on a switch returns to the categories","set:clock",focused())
        right();up();assertEquals("nav:settings",focused())
        down();assertEquals("clock",focused())
    }

    @Test fun switchesAndChoicesApplyWithoutAnyDialog()=run {
        open();down(3);right();ok()
        assertEquals(false,a.prefs.getBoolean("clock",true));assertEquals("clock",focused());assertNull(a.dialog)
        assertTrue(view("clock").contentDescription.toString().endsWith("Désactivé"))
        down();assertEquals("clock_size",focused());right();assertEquals("xl",a.prefs.getString("clock_size",null));assertEquals("clock_size",focused())
        view("set:zapping").requestFocus();settle();right();assertEquals("zap_key",focused())
        right();assertEquals("pad",a.prefs.getString("zap_key",null))
        left();assertEquals("zap",a.prefs.getString("zap_key",null));assertNull(a.dialog)
    }

    @Test fun aKeyHeldFromTheCategoryDoesNotChangeTheValueItReaches()=run {
        open();down(2);assertEquals("set:appearance",focused())
        send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT);view("cinema_effect").requestFocus();settle()
        repeat(4) {send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT,it+1)}
        send(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_RIGHT);settle()
        assertEquals(-1,a.prefs.getInt("cinema_effect",-1))
        right();assertEquals(0,a.prefs.getInt("cinema_effect",-1))
    }

    @Test fun aShorterRetentionWaitsForOk()=run {
        a.go("settings:history");settle(800)
        view("history:days").requestFocus();settle()
        val before=a.history.days
        left();assertEquals("only the thumb moved",before,a.history.days)
        view("history:capacity").requestFocus();settle();view("history:days").requestFocus();settle()
        assertTrue("leaving the row gives the thumb back",view("history:days").contentDescription.toString().contains(before.toString()))
        left();ok();assertTrue(a.history.days<before);assertEquals("history:days",focused())
    }

    @Test fun subPanelsAndPagesReturnToTheRowThatOpenedThem()=run {
        open();down();right();view("history").requestFocus();ok()
        assertEquals("settings:history",a.page);assertEquals("history:enable",focused())
        back();assertEquals("settings",a.page);assertEquals("history",focused())
        view("set:remote").requestFocus();settle();view("open:homebutton").requestFocus();ok()
        assertEquals("settings:homebutton",a.page);assertEquals("home:configure",focused())
        back();assertEquals("settings",a.page);assertEquals("open:homebutton",focused())
        view("set:appearance").requestFocus();settle();view("walls").requestFocus();ok()
        assertEquals("settings:walls",a.page);back();assertEquals("walls",focused())
        view("set:device").requestFocus();settle();view("hardware").requestFocus();ok()
        assertEquals("diag:hardware",a.page);back();assertEquals("settings",a.page);assertEquals("hardware",focused())
        a.go("tv:remote");settle();a.go("settings:homebutton");settle();back();assertEquals("tv:remote",a.page)
    }

    @Test fun theWeatherConsentIsReadNextToItsSwitch()=run {
        open();view("set:today").requestFocus();settle()
        val row=view("weather") as android.view.ViewGroup
        val words=(0 until row.childCount).map {row.getChildAt(it)}.filterIsInstance<android.widget.TextView>().joinToString {it.text}
        assertTrue(words.contains("Open-Meteo reçoit") || words.contains("reçoit votre adresse IP"))
        assertEquals(false,a.prefs.getBoolean("weather_network",false))
    }

    @Test fun everyPanelIsCaptured()=run {
        open();down()
        for((i,c) in settingsCategories.withIndex()) {
            view("set:"+c.id).requestFocus();settle();snap("%02d-%s".format(i,c.id))
        }
        view("set:appearance").requestFocus();settle();right();snap("20-appearance-inside")
        view("language").requestFocus();settle();snap("21-appearance-end")
        view("set:zapping").requestFocus();settle();right();snap("22-zapping-inside")
        view("set:today").requestFocus();settle();right();snap("23-today-inside")
        view("set:privacy").requestFocus();settle();view("tmdb").requestFocus();settle();snap("28-tmdb")
        view("tmdb:key").requestFocus();settle();snap("29-tmdb-key")
        a.go("settings:history");settle(800);view("history:days").requestFocus();settle();left();snap("24-history-pending")
        a.go("settings:homebutton");settle(800);snap("25-home-button")
        a.go("settings:youtube");settle(800);snap("26-youtube")
        a.prefs.edit().putBoolean("glass",true).apply();a.go("settings");settle(800);view("set:appearance").requestFocus();settle();right();snap("27-glass")
    }
}
