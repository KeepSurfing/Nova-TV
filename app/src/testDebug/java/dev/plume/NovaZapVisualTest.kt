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
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Offscreen captures of NOVA Zapping with the fictional demonstration data, written to build/reports/nova-zap.
 * They show the layout of the Views. They say nothing about what a television actually outputs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaZapVisualTest {
    @Test @Config(qualifiers="fr-w640dp-h360dp-land-television-xhdpi") fun zappingAt720()=gallery(1280,"720p")
    @Test @Config(qualifiers="fr-w960dp-h540dp-land-television-xhdpi") fun zappingAt1080()=gallery(1920,"1080p")
    @Test @Config(qualifiers="fr-w1280dp-h720dp-land-television-xhdpi") fun zappingAt1440()=gallery(2560,"1440p")
    @Test @Config(qualifiers="fr-w960dp-h540dp-land-television-xxxhdpi") fun zappingAt2160()=gallery(3840,"2160p")

    private class Screen(val a:NovaHomeActivity) {
        val looper get()=shadowOf(Looper.getMainLooper())
        fun settle(ms:Long=600) { looper.idleFor(Duration.ofMillis(ms)) }
        /** Pictures are decoded on worker threads: give them real time as well as test time. */
        fun quiet() { repeat(60) {Thread.sleep(10);settle(20)} }
        fun press(code:Int,times:Int=1) {
            repeat(times) {
                val down=SystemClock.uptimeMillis()
                for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(down,down,action,code,0))
                settle(300)
            }
        }
        fun open() { press(KeyEvent.KEYCODE_TV_NUMBER_ENTRY);assertTrue(a.zapping.open);quiet() }
        fun right(n:Int=1)=press(KeyEvent.KEYCODE_DPAD_RIGHT,n)
        /** A held key as Android delivers it: a press, then repeats until the release. */
        fun held(code:Int,marks:List<Long>,at:(Int)->Unit) {
            val down=SystemClock.uptimeMillis();var repeats=0;var mark=0
            fun send(action:Int,repeat:Int)=a.dispatchKeyEvent(KeyEvent(down,SystemClock.uptimeMillis(),action,code,repeat))
            send(KeyEvent.ACTION_DOWN,0);settle(400)
            while(mark<marks.size) {
                send(KeyEvent.ACTION_DOWN,++repeats);settle(50)
                if(SystemClock.uptimeMillis()-down>=marks[mark]) at(mark++)
            }
            send(KeyEvent.ACTION_UP,0);settle(300)
        }
        fun snap(name:String) {
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            val dir=File("build/reports/nova-zap").apply {mkdirs()}
            File(dir,"$name.png").outputStream().use {assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))};bitmap.recycle()
        }
    }

    private fun withActivity(block:Screen.()->Unit) {
        RuntimeEnvironment.getApplication().getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear().commit()
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup().visible()
        try {
            val screen=Screen(ctrl.get());ctrl.windowFocusChanged(true)
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(20)
            while(!screen.a.loaded && System.nanoTime()<end) {Thread.sleep(10);screen.settle(20)}
            assertTrue(screen.a.loaded);screen.settle()
            screen.block()
        } finally { ctrl.pause().stop().destroy() }
    }

    private fun gallery(width:Int,size:String)=withActivity {
        assertEquals(width,a.window.decorView.width)
        a.ui.findViewWithTag<View>("card:"+a.homeItems()[1].stableKey).requestFocus();quiet();settle(1_000);quiet()
        snap("$size-00-home-before")
        open();snap("$size-01-over-home-first")
        right(10);quiet();snap("$size-02-middle")
        press(KeyEvent.KEYCODE_DPAD_DOWN);quiet();snap("$size-03-after-jump")
        press(KeyEvent.KEYCODE_DPAD_DOWN,4);quiet();snap("$size-04-last")
        right();snap("$size-05-boundary")
        press(KeyEvent.KEYCODE_BACK);settle(800);quiet();snap("$size-06-restored")
        a.go("nba",true,"nav:nba");settle(1_500);quiet();open();snap("$size-07-over-nba");press(KeyEvent.KEYCODE_BACK)
        a.go("today",true,"nav:today");settle(1_500);quiet();open();snap("$size-08-over-today");press(KeyEvent.KEYCODE_BACK)
        a.go("home",true,"nav:home");settle(1_500);quiet()
        a.prefs.edit().putString("scenario","missing").apply();open()
        while(a.zapping.selected!!.number%2!=0) right()
        quiet();snap("$size-09-no-listings");press(KeyEvent.KEYCODE_BACK)
        a.prefs.edit().putString("scenario","cinema").putString("zap_info","compact").apply();open();snap("$size-10-compact");press(KeyEvent.KEYCODE_BACK)
        a.prefs.edit().remove("zap_info").putBoolean("zap_wrap",true).putString("zap_start","first").apply();open();snap("$size-11-circular-first")
        press(KeyEvent.KEYCODE_DPAD_LEFT);quiet();snap("$size-12-circular-turned")
        press(KeyEvent.KEYCODE_TV_NUMBER_ENTRY);settle(800);quiet();assertEquals("tv:pad",a.page);snap("$size-13-keypad")
        a.onBackPressed();settle(800);quiet();assertTrue(a.zapping.open);snap("$size-14-back-from-keypad")
        press(KeyEvent.KEYCODE_BACK);settle(800)
        a.go("settings:zapping");settle(1_500);quiet();snap("$size-15-settings")
        a.prefs.edit().remove("zap_wrap").remove("zap_selected").apply();a.go("home",true,"nav:home");settle(1_500);quiet()
        open();right(5);quiet();assertEquals(6,a.zapping.selected!!.number);snap("$size-16-white-logo")
        right(20);quiet();assertEquals(26,a.zapping.selected!!.number);snap("$size-17-dark-logo")
        press(KeyEvent.KEYCODE_BACK);settle(800)
        a.prefs.edit().putString("zap_start","first").apply();open()
        held(KeyEvent.KEYCODE_DPAD_RIGHT,listOf(600L,1_400L,2_400L)) {snap("$size-18-held-${it+1}")}
        quiet();snap("$size-18-held-released")
        press(KeyEvent.KEYCODE_BACK);settle(800)
    }

    /** A few frames of the opening and of the closing, to look at the motion. */
    @Test @Config(qualifiers="fr-w960dp-h540dp-land-television-xhdpi") fun theRowRisesAndLeaves()=withActivity {
        a.prefs.edit().putBoolean("reduced",false).apply();a.draw(false);settle(1_000);quiet()
        open();settle(1_000);press(KeyEvent.KEYCODE_BACK);settle(1_000)
        fun frames(prefix:String,total:Long) {
            for(mark in 1..3) {settle(total/4);snap("$prefix-$mark")}
        }
        val down=SystemClock.uptimeMillis()
        for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(down,down,action,KeyEvent.KEYCODE_TV_NUMBER_ENTRY,0))
        frames("motion-opening",ZapMotion.revealMs);settle(600);snap("motion-open")
        val back=SystemClock.uptimeMillis()
        for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(back,back,action,KeyEvent.KEYCODE_BACK,0))
        frames("motion-closing",ZapMotion.closeMs);settle(600);snap("motion-closed")
        assertNull(a.zapping.view)
    }
}
