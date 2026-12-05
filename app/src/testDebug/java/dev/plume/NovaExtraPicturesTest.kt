package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 0.10.2: the broadcaster's logo on the NBA Extra card and its studio behind the focused card. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaExtraPicturesTest {
    @Test fun theCardAndTheBackdropEachHaveTheirOwnPicture() {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val card=ctrl.get().extra.card()
            assertEquals(listOf(EXTRA_COVER),card.images(false))
            assertEquals(listOf(EXTRA_STUDIO),card.images(true))
            for(address in listOf(EXTRA_COVER,EXTRA_STUDIO)) assertTrue(address,artHost(java.net.URL(address)))
            ctrl.get().prefs.edit().putBoolean("demo",false).putBoolean("publisher_art",false).apply()
            assertEquals("the card's own menu cannot enable artwork",false,ctrl.get().artworkMissing(card))
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun theWallOfTheSquareCoverGoesOnAroundItWithoutItsColoursOrItsFoot() {
        val light=Color.rgb(200,200,200);val dim=Color.rgb(120,120,120)
        val cover=Bitmap.createBitmap(400,400,Bitmap.Config.ARGB_8888)
        Canvas(cover).apply {
            val paint=Paint()
            paint.color=light;drawRect(0f,0f,200f,400f,paint)
            paint.color=dim;drawRect(200f,0f,400f,400f,paint)
            // A ribbon that reaches almost to both edges, and the channel's name at the foot.
            paint.color=Color.BLUE;drawRect(4f,150f,396f,250f,paint)
            paint.color=Color.RED;drawRect(150f,370f,250f,390f,paint)
        }
        val card=Bitmap.createBitmap(640,360,Bitmap.Config.ARGB_8888)
        NovaExtraCover(cover).apply {setBounds(0,0,640,360);draw(Canvas(card))}
        for(y in listOf(1,170,358)) {
            assertEquals("left at $y",light,card.getPixel(1,y))
            assertEquals("right at $y",dim,card.getPixel(638,y))
        }
        assertEquals(Color.BLUE,card.getPixel(320,172))
        for(y in 330 until 360) assertTrue("no foot at $y",card.getPixel(320,y).let {it==light || it==dim})
    }
}
