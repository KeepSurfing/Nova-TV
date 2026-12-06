package dev.plume

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/** 0.11.0: textless backdrops from TMDB, only after consent and with the viewer's own credential. No real request. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaTmdbTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private val prefs get()=app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE)
    /** A made-up value with the shape of a key. */
    private val fake="0123456789abcdef".repeat(2)

    private fun program(title:String="La Maison des brumes",series:Boolean=true,year:String?=null)=NovaProgram("tv.example.player",title,title,
        NovaProgram.Source.WATCH_NEXT,contentId=title,continueType=0,position=10,duration=100,mediaType=if(series) 3 else 0,
        season=if(series) "2" else null,episode=if(series) "5" else null,episodeTitle=if(series) "Le phare" else null,year=year,
        poster="https://cdn.example/poster",posterAspect=0)
    private fun hit(id:Int,name:String,votes:Int,date:String="2021-03-01",series:Boolean=true)=
        """{"id":$id,"${if(series) "name" else "title"}":"$name","vote_count":$votes,"${if(series) "first_air_date" else "release_date"}":"$date"}"""
    private fun results(vararg hits:String)="""{"results":[${hits.joinToString(",")}]}""".toByteArray()
    private fun backdrop(path:String,width:Int,language:String?,score:Double=5.0,votes:Int=5)=
        """{"file_path":"$path","width":$width,"height":${width*9/16},"iso_639_1":${language?.let {"\"$it\""}},"vote_average":$score,"vote_count":$votes}"""
    private fun images(vararg list:String)="""{"backdrops":[${list.joinToString(",")}]}""".toByteArray()

    private inner class Fake:TmdbSource {
        val asked=CopyOnWriteArrayList<Pair<String,String>>()
        var failure:Exception?=null
        override fun fetch(path:String,query:List<Pair<String,String>>,credential:String):ByteArray {
            asked+=path to query.joinToString("&") {it.first+"="+it.second}
            assertEquals(fake,credential)
            failure?.let {throw it}
            return when {
                path=="/configuration" -> "{}".toByteArray()
                path.startsWith("/search/") -> results(hit(7,"La Maison des brumes",900))
                else -> images(backdrop("/clean.jpg",3840,null),backdrop("/written.jpg",3840,"fr",9.0,50))
            }
        }
    }

    @Test fun onlyTheTwoShapesOfCredentialAreAccepted() {
        assertEquals(fake,tmdbCredential("  $fake "))
        val token="eyJhbGciOi.eyJhdWQiOi.c2lnbmF0dXJl"
        assertEquals(token,tmdbCredential(token))
        for(wrong in listOf("","abc",fake+"0","$fake&x=1","eyJ only")) assertNull(wrong,tmdbCredential(wrong))
        assertTrue(tmdbCall("/search/tv",listOf("query" to "a b&c"),fake).url.endsWith("/search/tv?query=a+b%26c&api_key=$fake"))
        val call=tmdbCall("/configuration",emptyList(),token)
        assertEquals(TMDB_API+"/configuration",call.url);assertEquals("Bearer $token",call.authorization)
    }

    @Test fun onlyAnEqualAndUnambiguousTitleMatches() {
        val series=tmdbQuery(program())!!
        assertEquals("tv",series.kind);assertNull(series.year)
        assertEquals(TmdbHit("tv",2),tmdbMatch(results(hit(1,"La Maison des brumes : le retour",5000),hit(2,"La maison des Brumes",3)),series))
        assertNull(tmdbMatch(results(hit(1,"Une autre maison",5000)),series))
        assertNull("two works nobody can tell apart",tmdbMatch(results(hit(1,"La Maison des brumes",80),hit(2,"La Maison des brumes",60)),series))
        assertEquals(TmdbHit("tv",1),tmdbMatch(results(hit(2,"La Maison des brumes",12),hit(1,"La Maison des brumes",900)),series))
        val film=tmdbQuery(program(series=false,year="1998"))!!
        assertEquals("movie",film.kind)
        assertNull(tmdbMatch(results(hit(1,"La Maison des brumes",900,"2021-01-01",false)),film))
        assertEquals(TmdbHit("movie",2),tmdbMatch(results(hit(1,"La Maison des brumes",900,"2021-01-01",false),hit(2,"La Maison des brumes",4,"1998-06-01",false)),film))
        assertNull(tmdbQuery(program().copy(pkg="com.google.android.youtube.tv")))
        assertNull(tmdbQuery(program().copy(source=NovaProgram.Source.DEMO)))
        assertNull(tmdbQuery(program().copy(mediaType=5)))
    }

    @Test fun onlyAPictureWithoutLanguageIsTaken() {
        assertEquals("/big.jpg",tmdbBackdrop(images(backdrop("/small.jpg",1280,null,9.0,90),backdrop("/fr.jpg",3840,"fr",9.0,90),backdrop("/big.jpg",1920,null))))
        assertNull(tmdbBackdrop(images(backdrop("/fr.jpg",3840,"fr"))))
        assertNull(tmdbBackdrop(images(backdrop("/../x.jpg",3840,null))))
    }

    private fun settle(ms:Long) {repeat((ms/100).toInt()) {shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));Thread.sleep(3)}}
    private fun until(done:()->Boolean):Boolean {
        val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(15)
        while(System.nanoTime()<end) {settle(200);if(done()) return true}
        return false
    }
    private fun activity(block:(NovaHomeActivity,Fake)->Unit) {
        prefs.edit().clear().putBoolean("reduced",true).commit()
        app.getSharedPreferences("nova.tmdb",Context.MODE_PRIVATE).edit().clear().commit()
        File(app.noBackupFilesDir,"nova-tmdb.json").delete()
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java,Intent(app,NovaHomeActivity::class.java).putExtra("nova_scenario","real")).setup()
        try {
            val a=ctrl.get();val source=Fake();a.tmdb.source=source;a.tmdb.connected={true}
            assertTrue(until {a.loaded})
            block(a,source)
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun nothingLeavesWithoutConsentAndKey() = activity {a,source->
        val p=program()
        a.tmdb.want(listOf(p));settle(tmdbDelayMs+500)
        a.tmdb.enable(true);a.tmdb.want(listOf(p));settle(tmdbDelayMs+500)
        a.tmdb.enable(false);assertTrue(a.tmdb.key(fake));a.tmdb.want(listOf(p));a.tmdb.test();settle(tmdbDelayMs+500)
        assertTrue(source.asked.isEmpty())
        assertEquals(p,a.tmdb.enrich(p))
    }

    @Test fun aFoundBackdropIsShownKeptAsADigestAndErasedWithTheConsent() = activity {a,source->
        a.tmdb.enable(true);assertTrue(a.tmdb.key(fake))
        assertFalse(a.tmdb.key("not a key"))
        assertFalse("the key stays out of the settings",a.prefs.all.values.any {fake==it})
        assertFalse(SettingsTransfer.portable(a.prefs.all).keys.any {"tmdb" in it})
        val p=program()
        a.tmdb.want(listOf(p,p.copy(episode="6")))
        assertTrue(source.asked.isEmpty())
        assertTrue(until {a.tmdb.enrich(p).textlessHero!=null})
        val shown=a.tmdb.enrich(p)
        assertEquals(TMDB_IMAGES+"original/clean.jpg",shown.textlessHero);assertEquals(TMDB_IMAGES+"w780/clean.jpg",shown.textlessCard)
        assertEquals(shown.textlessHero,shown.images(true).first());assertEquals(shown.textlessCard,shown.images(false).first())
        assertEquals(p,shown.plain())
        assertEquals("one search and one list for the two episodes",listOf("/search/tv","/tv/7/images"),source.asked.map {it.first})
        assertTrue("neither episode nor progress is sent",source.asked.none {"phare" in it.second || "=5" in it.second})
        val kept=File(a.noBackupFilesDir,"nova-tmdb.json").readText()
        assertFalse(kept.contains("brumes",true));assertFalse(kept.contains(fake))
        a.tmdb.want(listOf(p));settle(tmdbDelayMs+500);assertEquals(2,source.asked.size)

        a.feed=NovaFeed(listOf(p));a.tmdbChanged();assertNotNull(a.feed.items.single().textlessCard)
        a.tmdb.refuse(p);a.tmdbChanged();assertNull(a.feed.items.single().textlessCard)
        a.tmdb.want(listOf(p));settle(tmdbDelayMs+500);assertEquals("a refused title is left alone",2,source.asked.size)

        a.tmdb.enable(false)
        assertFalse(File(a.noBackupFilesDir,"nova-tmdb.json").exists());assertEquals(0,a.tmdb.found)
    }

    @Test fun aRefusedKeyStopsTheRequestsUntilItChanges() = activity {a,source->
        a.tmdb.enable(true);a.tmdb.key(fake);source.failure=TmdbHttp(401)
        a.tmdb.want(listOf(program(),program("Un autre titre")))
        assertTrue(until {a.tmdb.status=="refused"})
        assertEquals(1,source.asked.size)
        a.tmdb.want(listOf(program()));settle(tmdbDelayMs+500);assertEquals(1,source.asked.size)
        source.failure=null;a.tmdb.key(fake);a.tmdb.test()
        // Titles offered while the key is being tested are asked for once it has answered.
        a.tmdb.want(listOf(program()))
        assertTrue(until {a.tmdb.status=="ok" && a.tmdb.enrich(program()).textlessHero!=null})
        a.tmdb.eraseKey();assertFalse(a.tmdb.hasKey)
    }

    @Test fun theTextlessPictureNeedsNoPublisherConsentAndIsNeverCopiedToTheHistory() {
        val asked=CopyOnWriteArrayList<String>()
        // Made on the test thread: the native graphics runtime cannot start from a loader thread.
        val bitmap=Bitmap.createBitmap(1920,1080,Bitmap.Config.ARGB_8888);Canvas(bitmap).drawColor(Color.BLUE)
        val bytes=ByteArrayOutputStream().also {bitmap.compress(Bitmap.CompressFormat.PNG,100,it);bitmap.recycle()}.toByteArray()
        val art=NovaArtwork(app) {url->asked+=url;bytes}
        try {
            art.disk.purge();art.tmdbDisk.purge();art.stills.clear()
            val p=program().copy(textlessHero=TMDB_IMAGES+"original/clean.jpg",textlessCard=TMDB_IMAGES+"w780/clean.jpg")
            art.stills.retain(setOf(p.archiveKey!!));art.stills.settle()
            var shown:Bitmap?=null
            art.program(p,true,false,1920) {shown=it}
            assertTrue(until {shown!=null && !art.loading})
            art.stills.settle()
            assertEquals(listOf(p.textlessHero),asked.toList())
            assertEquals(0,art.stills.count)
            assertTrue("kept in its own space",art.tmdbDisk.occupancy>0 && art.disk.occupancy==0L)
        } finally {art.close()}
    }
}
