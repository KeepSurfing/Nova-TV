package dev.plume

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A cinema backdrop is chosen on the real size of the retrieved picture; a card keeps any picture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaBackdropQualityTest {
    private val ctx:Context get()=RuntimeEnvironment.getApplication()

    private fun picture(width:Int,height:Int):ByteArray {
        val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.RGB_565)
        val out=ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.PNG,100,out);bitmap.recycle()
        return out.toByteArray()
    }

    /** Addresses name their own size: https://cdn.example/<width>x<height>, whatever the label says. */
    private fun loader(seen:MutableList<String> = mutableListOf())=NovaArtwork(ctx) { url->
        val name=url.substringAfterLast('/')
        synchronized(seen) {seen+=name}
        if(name=="gone") throw ArtFailure("HTTP 404")
        val size=name.substringAfterLast('-').split('x').map {it.toInt()}
        picture(size[0],size[1])
    }

    private class Shown(val images:List<Bitmap?>,val trace:ArtTrace) { val last get()=images.last() }

    private fun NovaArtwork.run(p:NovaProgram,hero:Boolean=true,width:Int=1920):Shown {
        val images=mutableListOf<Bitmap?>()
        program(p,hero,true,width) {images+=it}
        val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(15)
        var quiet=0
        var count=-1
        while(System.nanoTime()<end && quiet<30) {
            shadowOf(Looper.getMainLooper()).idle();Thread.sleep(10)
            if(images.size==count && images.isNotEmpty()) quiet++ else { quiet=0;count=images.size }
        }
        assertTrue("an answer",images.isNotEmpty())
        return Shown(images,traces.get(p.stableKey+if(hero) "|hero" else "|card"))
    }

    private fun row(id:String,backdrop:String?=null,thumbnail:String?=null,poster:String?=null)=NovaProgram(ctx.packageName,id,"Title "+id,
        NovaProgram.Source.WATCH_NEXT,backdrop=backdrop?.let {"https://cdn.example/"+it},thumbnail=thumbnail?.let {"https://cdn.example/"+it},
        poster=poster?.let {"https://cdn.example/"+it})

    @Test fun sourcesAreRankedOnTheirDimensions() {
        assertEquals(BackdropQuality.UHD,backdropQuality(3840,2160,1920,1080))
        assertEquals(BackdropQuality.FULL,backdropQuality(1920,1080,1920,1080))
        assertEquals(BackdropQuality.HD,backdropQuality(1280,720,1920,1080))
        assertEquals(BackdropQuality.HD,backdropQuality(1280,720,3840,2160))
        assertEquals(BackdropQuality.LOW,backdropQuality(960,540,1920,1080))
        assertEquals(BackdropQuality.LOW,backdropQuality(1280,300,1920,1080))
        // A portrait is fitted inside: it needs height, not width.
        assertEquals(BackdropQuality.HD,backdropQuality(600,900,1920,1080))
        assertEquals(BackdropQuality.LOW,backdropQuality(400,600,1920,1080))
        assertEquals(BackdropQuality.LOW,backdropQuality(0,0,1920,1080))
    }

    @Test fun aCardSizedPictureFillsTheScreenWhenNothingBetterExists() {
        val art=loader()
        try {
            val small=row("small",thumbnail="uhd-4k-480x270")
            val hero=art.run(small)
            assertEquals(listOf(480),hero.images.map {it!!.width})
            assertEquals("ok",hero.trace.result);assertEquals(BackdropQuality.LOW,hero.trace.quality)
            assertEquals("480×270",hero.trace.original);assertEquals("1920×1080",hero.trace.surface)
            assertEquals(4f,hero.trace.enlargement,.01f)
            val card=art.run(small,hero=false,width=560)
            assertEquals(480,card.last!!.width)
        } finally { art.close() }
    }

    @Test fun theFirstSufficientBackdropIsShownAndALargerOneReplacesIt() {
        val art=loader()
        try {
            val shown=art.run(row("better",backdrop="b-1280x720",thumbnail="t-1920x1080"))
            assertEquals(listOf(1280,1920),shown.images.map {it!!.width})
            assertEquals(BackdropQuality.FULL,shown.trace.quality);assertEquals("thumbnail",shown.trace.field)
            val seen=mutableListOf<String>()
            val full=loader(seen)
            try {
                full.clearPersistent()
                val first=full.run(row("full",backdrop="c-1920x1080",thumbnail="never-3840x2160"))
                assertEquals(1,first.images.size);assertEquals("a covering source ends the search",listOf("c-1920x1080"),seen)
            } finally { full.close() }
        } finally { art.close() }
    }

    @Test fun aSmallBackdropGivesWayToABetterCandidateAndAFailureKeepsTheEarlierOne() {
        val art=loader()
        try {
            val promoted=art.run(row("promoted",backdrop="s-640x360",thumbnail="l-1280x720"))
            assertEquals(1280,promoted.last!!.width);assertEquals(1,promoted.images.size);assertEquals(BackdropQuality.HD,promoted.trace.quality)
            val kept=art.run(row("kept",backdrop="m-1280x720",thumbnail="gone"))
            assertEquals(listOf(1280),kept.images.map {it!!.width});assertEquals("ok",kept.trace.result)
            val nothing=art.run(row("nothing",thumbnail="gone"))
            assertNull(nothing.last);assertEquals("HTTP 404",nothing.trace.result)
            assertEquals("absent",art.run(row("empty")).trace.result)
        } finally { art.close() }
    }

    @Test fun theLargestOfTheSmallBackdropsIsShownOnce() {
        val art=loader()
        try {
            val larger=art.run(row("larger",backdrop="a-480x270",thumbnail="b-960x540",poster="c-320x180"))
            assertEquals(listOf(960),larger.images.map {it!!.width});assertEquals("thumbnail",larger.trace.field)
            val only=art.run(row("only",backdrop="d-640x360",thumbnail="gone"))
            assertEquals(listOf(640),only.images.map {it!!.width});assertEquals(BackdropQuality.LOW,only.trace.quality)
        } finally { art.close() }
    }

    @Test fun aUhdSourceIsDecodedAtTheSizeOfAFullHdSurface() {
        val art=loader()
        try {
            val shown=art.run(row("uhd",backdrop="u-3840x2160"))
            assertEquals(BackdropQuality.UHD,shown.trace.quality)
            assertEquals("3840×2160",shown.trace.original)
            assertEquals(1920,shown.last!!.width);assertEquals(1080,shown.last!!.height)
        } finally { art.close() }
    }
}
