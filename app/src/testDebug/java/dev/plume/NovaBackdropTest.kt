package dev.plume

import android.graphics.*
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaBackdropTest {
    private val output=File("build/reports/nova-views").apply { mkdirs() }
    private fun write(b:Bitmap,name:String) {
        File(output,"v4-"+name+".png").outputStream().use { assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }
    private fun render(v:View,w:Int,h:Int):Bitmap {
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY))
        v.layout(0,0,w,h)
        return Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
    }
    @Test fun adoptedBitmapIsOpaqueOnTheFirstFrame() {
        val ctx=RuntimeEnvironment.getApplication()
        val bitmap=Bitmap.createBitmap(32,18,Bitmap.Config.ARGB_8888).apply {eraseColor(Color.CYAN)}
        val old=NovaBackdrop(ctx)
        old.show(bitmap,true)
        val rebuilt=NovaBackdrop(ctx)
        rebuilt.adopt(old)
        old.release()
        rebuilt.show(bitmap,true)
        val first=render(rebuilt,64,36)
        assertEquals(Color.CYAN,first.getPixel(32,18))
        first.recycle();rebuilt.release();bitmap.recycle()
    }
    @Test fun calibrationBoundariesAndCenterSurviveEveryNativeViewport() {
        val ctx=RuntimeEnvironment.getApplication()
        val source=Bitmap.createBitmap(1280,720,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(source);val paint=Paint()
        fun area(l:Int,t:Int,r:Int,b:Int,color:Int) {
            paint.color=color;canvas.drawRect(l.toFloat(),t.toFloat(),r.toFloat(),b.toFloat(),paint)
        }
        area(0,0,640,360,0xffc05447.toInt());area(640,0,1280,360,0xff338c72.toInt())
        area(0,360,640,720,0xff4277ae.toInt());area(640,360,1280,720,0xffdcac4b.toInt())
        area(0,0,1280,7,Color.WHITE);area(0,713,1280,720,Color.CYAN)
        area(637,0,643,720,Color.DKGRAY);area(0,357,1280,363,Color.DKGRAY)
        paint.color=Color.WHITE;canvas.drawCircle(640f,360f,13f,paint)
        write(source,"calibration-source")
        val card=NovaStage(ctx,1f,false).art().apply { setImageBitmap(source) }
        val cardPixels=render(card,576,324);write(cardPixels,"calibration-card")
        assertEquals(Color.CYAN,cardPixels.getPixel(100,323));cardPixels.recycle()
        val hero=NovaBackdrop(ctx);hero.show(source,false)
        for((w,h) in listOf(1280 to 720,1920 to 1080,2560 to 1440,3840 to 2160)) {
            val g=backdropGeometry(1280,720,w,h)
            assertEquals(0f,g.dx,0f);assertEquals(0f,g.dy,0f);assertEquals(RectF(0f,0f,1280f,720f),g.source)
            val b=render(hero,w,h)
            assertEquals(Color.WHITE,b.getPixel(w/4,1));assertEquals(Color.CYAN,b.getPixel(w*3/4,h-2))
            assertEquals(Color.WHITE,b.getPixel(w/2,h/2))
            for(y in listOf(1,3)) for(x in listOf(1,3)) assertEquals(source.getPixel(x*320,y*180),b.getPixel(w*x/4,h*y/4))
            assertTrue(hero.info("card","media","balanced").covers)
            write(b,"calibration-${w}x${h}");b.recycle()
        }
        hero.release();source.recycle()
    }
    @Test fun aspectMismatchesComposePortraitAndCenterTheLandscapeCrop() {
        val ctx=RuntimeEnvironment.getApplication();val hero=NovaBackdrop(ctx)
        for((w,h) in listOf(2160 to 720,640 to 640,480 to 800)) {
            val g=backdropGeometry(w,h,1920,1080)
            if(w<h) {assertTrue(g.fit);assertEquals(1920f,g.destination.right,.01f);assertEquals(h.toFloat(),g.source.bottom,.01f)}
            else {
                assertFalse(g.fit);assertEquals(w/2f,g.source.centerX(),.01f);assertEquals(h/2f,g.source.centerY(),.01f)
            }
        }
        val portrait=Bitmap.createBitmap(480,800,Bitmap.Config.ARGB_8888)
        Canvas(portrait).apply {
            drawColor(0xffb67f55.toInt())
            val paint=Paint().apply { color=0xff484f68.toInt() }
            drawCircle(240f,385f,165f,paint)
        }
        hero.show(portrait,false);val b=render(hero,1920,1080)
        assertNotEquals(b.getPixel(60,500),b.getPixel(1820,500))
        write(b,"portrait");b.recycle();hero.release();portrait.recycle()
    }
}
