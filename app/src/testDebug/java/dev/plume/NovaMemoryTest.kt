package dev.plume

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What NOVA gives back when Android asks for memory. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaMemoryTest {
    private fun idle(ms:Long)=shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Test fun leavingNovaFromHomeGivesTheMovingWallBack() {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get();idle(500)
            a.go("home");idle(1500)
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888);root.draw(Canvas(bitmap));bitmap.recycle()
            val before=a.livingBytes
            assertTrue("the Home of this build moves its wall",before>0)
            a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
            assertEquals("nothing is taken from the screen NOVA is showing",before,a.livingBytes)
            a.onLowMemory()
            assertEquals(before,a.livingBytes)
            NovaMemory.hidden(a,ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
            assertEquals(0L,a.livingBytes)
            assertTrue(NovaMemory.held(a).all {it.bytes>=0})
        } finally {ctrl.pause().stop().destroy()}
    }
}
