package dev.plume

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import kotlin.math.abs

/** 0.11.1: the wallpaper of Home moves slowly, and only while it can be seen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaLivingWallTest {
    private val app get()=RuntimeEnvironment.getApplication()

    @Test fun theClothStartsFlatKeepsItsBorderAndNeverFolds() {
        val w=1920;val h=1080
        val points=FloatArray((wallColumns+1)*(wallRows+1)*2)
        fun x(c:Int,r:Int)=points[(r*(wallColumns+1)+c)*2]
        fun y(c:Int,r:Int)=points[(r*(wallColumns+1)+c)*2+1]
        wallMesh(points,w,h,0)
        for(r in 0..wallRows) for(c in 0..wallColumns) {
            assertEquals(c*w/wallColumns.toFloat(),x(c,r),.01f);assertEquals(r*h/wallRows.toFloat(),y(c,r),.01f)
        }
        var furthest=0f
        for(time in 0L..400_000L step 700L) {
            wallMesh(points,w,h,time)
            for(r in 0..wallRows) {assertEquals(0f,x(0,r),.01f);assertEquals(w.toFloat(),x(wallColumns,r),.01f)}
            for(c in 0..wallColumns) {assertEquals(0f,y(c,0),.01f);assertEquals(h.toFloat(),y(c,wallRows),.01f)}
            for(r in 0..wallRows) for(c in 0..wallColumns) {
                if(c>0) assertTrue(x(c,r)>x(c-1,r))
                if(r>0) assertTrue(y(c,r)>y(c,r-1))
                furthest=maxOf(furthest,abs(y(c,r)-r*h/wallRows.toFloat()),abs(x(c,r)-c*w/wallColumns.toFloat()))
            }
        }
        assertTrue("it moves, within its reach: $furthest",furthest>15f && furthest<=wallReach)
    }

    private fun pass(ms:Long) {repeat((ms/20).toInt()) {shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))}}
    private fun home(reduced:Boolean=false,moving:Boolean=true,block:(NovaHomeActivity,ActivityController<NovaHomeActivity>)->Unit) {
        app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear().putBoolean("reduced",reduced).putBoolean("wall_motion",moving).commit()
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java,Intent(app,NovaHomeActivity::class.java).putExtra("nova_scenario","cinema")).setup()
        try {
            val a=ctrl.get();val end=System.nanoTime()+15_000_000_000L
            while(!a.loaded && System.nanoTime()<end) {Thread.sleep(10);pass(40)}
            assertTrue(a.loaded);ctrl.windowFocusChanged(true)
            a.ui.findViewWithTag<View>("nav:home").requestFocus();pass(1200)
            block(a,ctrl)
        } finally {ctrl.pause().stop().destroy()}
    }
    private fun moved(ms:Long=1000):Long {val before=wallTime;pass(ms);return wallTime-before}

    @Test fun theWallMovesUnderTheMenuAndStopsUnderAPictureAnOverlayOrAnotherWindow() = home {a,ctrl->
        assertTrue(moved()>600)
        for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(action,KeyEvent.KEYCODE_DPAD_LEFT))
        pass(100);assertEquals("the remote is in use",0L,moved(500));pass(800);assertTrue(moved()>600)
        a.zapping.show();pass(600);assertTrue(a.zapping.covering);assertEquals(0L,moved())
        a.zapping.dismiss();pass(800);assertTrue(moved()>600)
        ctrl.windowFocusChanged(false);pass(200);assertEquals(0L,moved())
        ctrl.windowFocusChanged(true);pass(800);assertTrue(moved()>600)
        a.go("apps");pass(800);assertEquals(0L,moved())
        a.go("home");pass(1500);a.ui.findViewWithTag<View>("nav:home").requestFocus();pass(1200);assertTrue(moved()>600)
        a.ui.findViewWithTag<View>("card:"+a.selected!!.stableKey).requestFocus()
        val end=System.nanoTime()+15_000_000_000L
        while(a.backdropInfo?.state!="media" && System.nanoTime()<end) {Thread.sleep(10);pass(40)}
        pass(1500);assertEquals("a picture covers the wall",0L,moved())
    }

    @Test fun reducedAnimationsKeepTheWallStill() = home(reduced=true) {_,_->assertEquals(0L,moved())}

    @Test fun theSwitchKeepsTheWallStill() = home(moving=false) {_,_->assertEquals(0L,moved())}

    @Test fun theMovingWallIsCaptured() = home {a,ctrl->
        ctrl.windowFocusChanged(false);pass(200)
        val folder=File("build/reports/nova-wall").apply {mkdirs()}
        for(time in listOf(0L,6000L,14000L)) {
            wallTime=time
            val shot=Bitmap.createBitmap(1920,1080,Bitmap.Config.ARGB_8888)
            a.window.decorView.draw(Canvas(shot))
            File(folder,"home-$time.png").outputStream().use {shot.compress(Bitmap.CompressFormat.PNG,100,it)}
            shot.recycle()
        }
        wallTime=0
    }
}
