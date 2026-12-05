package dev.plume

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaEightTest {
    @Test fun secondHomePressCanRedirectAsSoonAsGoogleHomeReturns(){
        assertFalse(NovaHomeRedirect.freshHomeEvent(9900,10000,10025))
        assertFalse(NovaHomeRedirect.freshHomeEvent(10000,10000,10025))
        assertTrue(NovaHomeRedirect.freshHomeEvent(10023,10000,10025))
        assertFalse(NovaHomeRedirect.freshHomeEvent(10023,10000,10300))
    }
    @Test fun tabsCinemaPadAndGlowStayWithTheFocusedItem(){
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try{
            val a=ctrl.get()
            val clock=shadowOf(Looper.getMainLooper())
            fun settle(){clock.idleFor(Duration.ofMillis(380))}
            fun view(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag))
            fun key(k:Int){for(action in listOf(0,1))a.dispatchKeyEvent(KeyEvent(action,k));settle()}
            fun snap(name:String){
                val root=a.window.decorView
                val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
                root.draw(android.graphics.Canvas(bitmap))
                val dir=java.io.File("build/reports/nova-views").apply {mkdirs()}
                java.io.File(dir,"v80-$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,98,it)};bitmap.recycle()
            }
            settle();a.prefs.edit().putBoolean("reduced",true).putString("zap_key","pad").apply()
            val examples=NovaDemo.feed(a,"cinema",emptySet()).items
            a.feed=NovaFeed((0 until 8).map {examples[it%examples.size].copy(contentId="gallery-$it",rowId=it.toString())})
            a.draw(false);settle()
            view("nav:home").requestFocus();snap("normal")
            key(KeyEvent.KEYCODE_DPAD_RIGHT);assertEquals("tv",a.page);assertEquals("nav:tv",a.ui.findFocus()?.tag)
            val ui=a.ui;key(KeyEvent.KEYCODE_DPAD_CENTER);assertSame(ui,a.ui)
            key(KeyEvent.KEYCODE_DPAD_RIGHT);key(KeyEvent.KEYCODE_DPAD_LEFT);key(KeyEvent.KEYCODE_DPAD_LEFT)
            assertEquals("nav:home",a.ui.findFocus()?.tag)
            val item=a.homeItems()[2];val card=view("card:"+item.stableKey);card.requestFocus();settle()
            assertTrue(a.ui.chrome.translationY < -a.ui.px(109));assertEquals(1f,view("menu-hint").alpha)
            assertEquals(1.18f,(card.parent as View).scaleX);snap("cinema")
            key(KeyEvent.KEYCODE_TV_NUMBER_ENTRY);assertEquals("tv:pad",a.page);snap("pad")
            a.onBackPressed();assertEquals("card:"+item.stableKey,a.ui.findFocus()?.tag)
            key(KeyEvent.KEYCODE_DPAD_UP);settle();assertEquals("nav:home",a.ui.findFocus()?.tag);assertEquals(0f,a.ui.chrome.translationY);snap("restored")
            a.favoriteApps().firstOrNull()?.let {app->
                view("dock:"+app.pkg).requestFocus();settle();assertTrue(view("halo:"+app.pkg).alpha>0f);snap("glow")
            }
            a.go("settings:homebutton");settle();snap("home-settings")
        }finally{ctrl.pause().stop().destroy()}
    }
    @Test fun transparentAndDarkPixelsDoNotHideTheBrand(){
        val bmp=Bitmap.createBitmap(12,12,Bitmap.Config.ARGB_8888)
        try{
            bmp.eraseColor(Color.TRANSPARENT);assertEquals(NovaGlow.neutral,NovaGlow.sample(bmp))
            bmp.eraseColor(Color.BLACK);bmp.setPixel(4,4,Color.CYAN);assertEquals(Color.CYAN,NovaGlow.sample(bmp))
        }finally{bmp.recycle()}
    }
}
