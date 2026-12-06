package dev.plume

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/** 0.10.3: a title the history keeps gets its copies as soon as it is read, even if its card was never on screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaKeeperTest {
    private val ctx:Context get()=RuntimeEnvironment.getApplication()
    private val asked=CopyOnWriteArrayList<String>()

    private fun picture(width:Int,height:Int):ByteArray {
        val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);Canvas(bitmap).drawColor(Color.BLUE)
        return ByteArrayOutputStream().also {bitmap.compress(Bitmap.CompressFormat.PNG,100,it);bitmap.recycle()}.toByteArray()
    }
    private fun loader():NovaArtwork {
        // Made on the test thread: the native graphics runtime cannot start from a loader thread.
        val bytes=picture(1920,1080)
        return NovaArtwork(ctx) {url->
            asked+=url
            require("broken" !in url)
            bytes
        }
    }
    private fun pass(ms:Long) {
        val end=ms/50
        repeat(end.toInt()) {shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50));Thread.sleep(2)}
    }
    private fun until(done:()->Boolean):Boolean {
        val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(20)
        while(System.nanoTime()<end) {pass(100);if(done()) return true}
        return false
    }
    private fun title(id:String,address:String="https://cdn.example/$id")=NovaProgram("tv.example.player",id,"A film $id",
        NovaProgram.Source.WATCH_NEXT,contentId=id,continueType=0,position=10,duration=100,poster=address,posterAspect=0)

    @Test fun everyKeptTitleGetsItsTwoCopiesWithoutBeingShown() {
        val art=loader();var allowed=true
        val keeper=NovaKeeper(art) {allowed}
        try {
            art.disk.purge();art.stills.clear();art.stills.settle()
            val titles=(1..7).map {title("far$it")}
            val broken=title("broken")
            val stranger=title("stranger")
            art.stills.retain((titles+broken).mapTo(HashSet()) {it.archiveKey!!})
            keeper.want(titles+broken+stranger,640,1920)
            assertTrue("two copies each",until {keeper.waiting==0 && !art.loading && run {art.stills.settle();art.stills.count==14}})
            for(p in titles) for(hero in listOf(false,true)) assertNotNull(art.stills.find(p.archiveKey!!,hero))
            assertEquals("a copy is not kept decoded",0,art.memoryBytes)
            assertTrue("a title the history does not keep is not asked for",asked.none {"stranger" in it})

            val before=asked.size
            keeper.want(titles+broken,640,1920);pass(3000)
            assertEquals("neither the copied nor the unavailable are asked for again",before,asked.size)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(keeperRetryMs))
            keeper.want(titles+broken,640,1920)
            assertTrue("the unavailable is tried again later",until {keeper.waiting==0 && !art.loading && asked.size>before})
            assertTrue("only the unavailable",asked.drop(before).all {"broken" in it})

            art.stills.clear();art.stills.retain(setOf(titles[0].archiveKey!!));art.disk.purge()
            keeper.want(titles.take(1),640,1920)
            assertTrue("wanted again once every copy was erased",until {run {art.stills.settle();art.stills.count==2}})
        } finally {keeper.stop();art.close()}
    }

    @Test fun nothingIsAskedWithoutTheConsentNorAfterThePause() {
        val art=loader();var allowed=false
        val keeper=NovaKeeper(art) {allowed}
        try {
            art.disk.purge();art.stills.clear();art.stills.settle()
            val one=title("one")
            art.stills.retain(setOf(one.archiveKey!!))
            keeper.want(listOf(one),640,1920);pass(3000);assertTrue(asked.isEmpty())
            allowed=true;keeper.want(listOf(one),640,1920);allowed=false;pass(3000);assertTrue("withdrawn before the first request",asked.isEmpty())
            allowed=true;keeper.want(listOf(one),640,1920);keeper.stop();pass(3000);assertTrue(asked.isEmpty());assertEquals(false,art.loading)
            keeper.want(listOf(one),640,1920);pass(keeperDelayMs-200);assertTrue("the page loads first",asked.isEmpty())
            assertTrue(until {asked.isNotEmpty()})
        } finally {keeper.stop();art.close()}
    }
}
