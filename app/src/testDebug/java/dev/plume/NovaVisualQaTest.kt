package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import java.io.File
import java.time.Duration
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Offscreen captures of the main 0.9.0 screens at four window sizes, written to build/reports/nova-qa.
 * They show the layout of the Views. They say nothing about what a television actually outputs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaVisualQaTest {
    @Test @Config(qualifiers="fr-w640dp-h360dp-land-television-xhdpi") fun screensAt720()=gallery(1280,720,"720p")
    @Test @Config(qualifiers="fr-w960dp-h540dp-land-television-xhdpi") fun screensAt1080()=gallery(1920,1080,"1080p")
    @Test @Config(qualifiers="fr-w1280dp-h720dp-land-television-xhdpi") fun screensAt1440()=gallery(2560,1440,"1440p")
    @Test @Config(qualifiers="fr-w960dp-h540dp-land-television-xxxhdpi") fun screensAt2160()=gallery(3840,2160,"2160p")

    private class Screen(val a:NovaHomeActivity) {
        val looper get()=shadowOf(Looper.getMainLooper())
        fun settle(ms:Long=600) { looper.idleFor(Duration.ofMillis(ms)) }
        fun until(what:String,condition:()->Boolean) {
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(20)
            while(!condition() && System.nanoTime()<end) { Thread.sleep(10);settle(20) }
            assertTrue(what,condition())
        }
        fun find(tag:String):View?=a.ui.findViewWithTag(tag)
        fun view(tag:String)=requireNotNull(find(tag)) {tag+" on "+a.page}
        fun key(code:Int) { for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(action,code));settle() }
        /** Left and Right: the focused view decides, else the framework moves the focus. */
        fun move(code:Int) {
            val focus=requireNotNull(a.ui.findFocus())
            if(!focus.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,code)))
                focus.focusSearch(if(code==KeyEvent.KEYCODE_DPAD_LEFT) View.FOCUS_LEFT else View.FOCUS_RIGHT)?.requestFocus()
            else focus.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP,code))
            settle()
        }
        /** Pictures are decoded on worker threads: give them real time as well as test time. */
        fun quiet() { repeat(60) {Thread.sleep(10);settle(20)} }
        fun artwork()=until("artwork") {a.feed.items.all {p->p.artwork==null || find("art:"+p.stableKey)?.let {!it.getGlobalVisibleRect(android.graphics.Rect()) || (it as ImageView).drawable is BitmapDrawable}!=false}}
        fun snap(name:String) {
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            val dir=File("build/reports/nova-qa").apply {mkdirs()}
            File(dir,"$name.png").outputStream().use {assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))};bitmap.recycle()
        }
    }
    private fun withActivity(block:Screen.()->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val screen=Screen(ctrl.get())
            screen.until("demo feed loaded") {screen.a.loaded}
            screen.settle()
            screen.block()
        } finally { ctrl.pause().stop().destroy() }
    }

    private fun gallery(width:Int,height:Int,size:String)=withActivity {
        assertEquals(width,a.window.decorView.width);assertEquals(height,a.window.decorView.height)
        artwork();settle(1_000);snap("$size-01-home-welcome")
        key(KeyEvent.KEYCODE_DPAD_DOWN);artwork();quiet();snap("$size-02-home-cinema")
        val first=a.ui.findFocus().tag
        repeat(12) {move(KeyEvent.KEYCODE_DPAD_RIGHT)};assertNotEquals("the row was crossed",first,a.ui.findFocus().tag);artwork();quiet();snap("$size-03-home-last-card")
        repeat(12) {move(KeyEvent.KEYCODE_DPAD_LEFT)};assertEquals(first,a.ui.findFocus().tag);artwork();quiet();snap("$size-04-home-first-card-again")
        view("dock:"+a.favoriteApps()[1].pkg).requestFocus();settle(1_000);snap("$size-05-home-favorite")
        a.go("nba",true,"nav:nba");settle(1_500);snap("$size-06-nba")
        a.go("today",true,"nav:today");settle();until("results") {find("today:game:night-0")!=null};settle(1_000);snap("$size-07-today")
        view("today:game:night-1").requestFocus();settle(1_500);snap("$size-08-match")
        view("today:panel:team:1").requestFocus();settle();view("today:panel:team:1").performClick();settle();snap("$size-09-match-second-team")
        view("today:panel:mode:detail").requestFocus();view("today:panel:mode:detail").performClick();settle();snap("$size-10-match-extended")
        view("today:panel:mode:team").requestFocus();view("today:panel:mode:team").performClick();settle();snap("$size-11-match-teams")
        a.go("settings",true,"nav:settings");settle(1_500);snap("$size-12-settings")
    }

    @Test @Config(qualifiers="fr-w960dp-h540dp-land-television-xhdpi") fun theRevealComesOutFromBehindTheResults()=withActivity {
        a.go("today",true,"nav:today");settle();until("results") {find("today:game:night-0")!=null};settle(1_000)
        snap("reveal-0-overview")
        view("today:game:night-0").requestFocus()
        val seen=mutableListOf<String>()
        var step=1
        val marks=listOf(.05f,.5f,.85f,.999f)
        var tasks=0
        while(step<=marks.size && tasks++<2_000) {
            looper.runOneTask()
            val panel=find("today:panel:score")?.parent as? View ?: continue
            if(!a.todayView!!.matchOpen) continue
            if(panel.alpha>=marks[step-1]) {
                seen+="frame $step: offset ${panel.translationX.toInt()} px, opacity ${"%.2f".format(panel.alpha)}"
                snap("reveal-$step");step++
            }
        }
        settle(1_000);snap("reveal-5-settled")
        val panel=view("today:panel:score").parent as View
        assertEquals(0f,panel.translationX,.01f);assertEquals(1f,panel.alpha,.01f)
        File("build/reports/nova-qa/reveal.txt").writeText(seen.joinToString("\n"))
        // Halfway out, nothing of the panel is drawn over the place of the results.
        val results=(panel.parent.parent.parent as ViewGroup).getChildAt(0)
        results.visibility=View.INVISIBLE
        fun left():IntArray {
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            val pixels=IntArray(620*800)
            bitmap.getPixels(pixels,0,620,0,160,620,800);bitmap.recycle()
            return pixels
        }
        panel.visibility=View.INVISIBLE;val bare=left()
        panel.visibility=View.VISIBLE;panel.translationX=-a.ui.px(420).toFloat();val moving=left()
        assertArrayEquals(bare,moving)
        assertTrue(seen.toString(),seen.size>=2)
    }
}
