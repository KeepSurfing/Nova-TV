package dev.plume

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Duration
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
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

private fun picture(width:Int,height:Int):ByteArray {
    val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
    val out=ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.PNG,100,out);bitmap.recycle()
    return out.toByteArray()
}

/** Pictures that the owner saw missing in 0.9.0: team marks, and resume points of another profile. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaReturnsTest {
    private val ctx:Context get()=RuntimeEnvironment.getApplication()

    private fun wait(done:()->Boolean):Boolean {
        val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10)
        while(System.nanoTime()<end) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50));Thread.sleep(10)
            if(done()) return true
        }
        return false
    }

    private fun texts(v:View):List<TextView> = if(v is TextView) listOf(v) else if(v is ViewGroup) (0 until v.childCount).flatMap {texts(v.getChildAt(it))} else emptyList()

    @Test fun teamMarksAppearWhenAKeptScheduleIsShownOnARebuiltPage() {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        val a=ctrl.get()
        try {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
            a.prefs.edit().putBoolean("demo",false).putBoolean("nba_network",true).putBoolean("reduced",true).commit()
            val zone=ZoneId.systemDefault()
            val day=nbaDay(java.time.Instant.now(),zone,false)
            val start=day.atTime(12,0).atZone(zone).toInstant().atZone(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm'Z'"))
            val logo="https://a.espncdn.com/i/teamlogos/nba/500/orl.png"
            val json="""{"events":[{"id":"g","date":"$start","status":{"type":{"state":"post","name":"STATUS_FINAL"}},"competitions":[{"competitors":[{"homeAway":"home","score":"108","team":{"id":"27","displayName":"Washington Wizards","abbreviation":"WSH"}},{"homeAway":"away","score":"110","team":{"id":"19","displayName":"Orlando Magic","abbreviation":"ORL","logo":"$logo"}}]}]}]}"""
            // Everything is on disk and fresh: nothing is asked of the network.
            val cache=SportsCache(File(a.cacheDir,"nba-v2"))
            val now=System.currentTimeMillis()
            for(date in espnDates(day,zone,false)) cache.save(ESPN_SPORTS_BASE+"/basketball/nba/scoreboard"+sportsQuery("",date.format(DateTimeFormatter.BASIC_ISO_DATE)),SportsFile(json.toByteArray(),now))
            cache.save(logo,SportsFile(picture(64,64),now))
            fun marked():Boolean {
                val card=a.ui.findViewWithTag<View>("game:g") ?: return false
                return texts(card).single {it.text.toString()=="ORL"}.visibility==View.GONE
            }
            a.go("nba");assertTrue("first visit",wait(::marked))
            a.go("home")
            ctrl.pause();a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN);ctrl.resume()
            // From the tabs, the page is built with the schedule already known, before the section is entered.
            a.go("nba",true,"nav:nba")
            assertTrue("rebuilt page",wait(::marked))
        } finally { a.prefs.edit().clear().commit();ctrl.pause().stop().destroy() }
    }

    private fun loader()=NovaArtwork(ctx) {url->
        val size=url.substringAfterLast('-').substringBefore('?').split('x').map {it.toInt()}
        picture(size[0],size[1])
    }

    private fun NovaArtwork.show(p:NovaProgram,hero:Boolean):Pair<Bitmap?,ArtTrace> {
        var answered=false;var image:Bitmap?=null
        program(p,hero,true,if(hero) 1920 else 560) {answered=true;image=it}
        assertTrue("an answer",wait {answered && !loading})
        stills.settle()
        return image to traces.get(p.stableKey+if(hero) "|hero" else "|card")
    }

    @Test fun aWithdrawnTitleKeepsThePicturesNovaShowed() {
        val storage=ctx.getSharedPreferences("stills-history",Context.MODE_PRIVATE);storage.edit().clear().commit()
        val art=loader()
        try {
            art.stills.clear();art.stills.settle()
            val history=ObservedHistory(storage,art.stills)
            val at=1_800_000_000_000L
            // Signed addresses are never archived, so the history alone cannot show these pictures again.
            val live=NovaProgram("tv.example.player","1","A film",NovaProgram.Source.WATCH_NEXT,contentId="film",continueType=0,position=10,duration=100,
                thumbnail="https://cdn.example/card-640x360?signature=private",backdrop="https://cdn.example/back-1920x1080?signature=private")
            fun merge(rows:List<NovaProgram>,now:Long):List<NovaProgram> {
                val ranked=rankedPrograms(rows,emptySet(),now,24)
                return history.merge(NovaFeed(ranked,checked=now,publication=Publication(rows,emptySet(),ranked)),emptySet(),emptySet(),24,now)
            }
            art.show(live,false);assertEquals("nothing is copied while the history is off",0,art.stills.count)
            history.enable(true);merge(listOf(live),at);art.clear()
            art.show(live,false);art.show(live,true);assertEquals(2,art.stills.count)
            art.show(live.copy(contentId="not-kept"),false);assertEquals(2,art.stills.count)

            val old=merge(emptyList(),at+1000).single()
            assertTrue(old.images(true).isEmpty());assertFalse(storage.all.toString().contains("signature"))
            art.clear()
            val hero=art.show(old,true);assertEquals(1920,hero.first!!.width);assertEquals("still",hero.second.field)
            val card=art.show(old,false);assertEquals(640,card.first!!.width);assertEquals("still",card.second.scheme)

            val forged=art.show(live.copy(contentId="forged",thumbnail="still:"+art.stills.find(old.archiveKey!!,false),backdrop=null),false)
            assertNull(forged.first);assertEquals("scheme",forged.second.result)

            history.forget(old.hiddenKey);art.stills.settle();assertEquals("a removed title leaves no picture",0,art.stills.count)
            merge(listOf(live.copy(position=20)),at+2000);art.clear();art.show(live.copy(position=20),false);assertEquals(1,art.stills.count)
            art.clearPersistent();art.stills.settle();assertEquals("withdrawing the consent erases the copies",0,art.stills.count)
            merge(listOf(live.copy(position=30)),at+3000);art.clear();art.show(live.copy(position=30),false);assertEquals(1,art.stills.count)
            history.enable(false);art.stills.settle();assertEquals("turning the history off erases the copies",0,art.stills.count)
        } finally { art.close() }
    }

    @Test fun theCopiesStayWithinTheirBudget() {
        val directory=File(ctx.cacheDir,"stills-budget");directory.deleteRecursively()
        val probe=NovaStills(directory)
        val keys=(1..6).map {"title-$it"}
        val bitmap=Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888)
        probe.retain(keys.toSet());probe.save(keys[0],false,bitmap,"a");probe.settle()
        val one=probe.occupancy;assertTrue(one>0)
        val small=NovaStills(directory,one*3)
        small.retain(keys.toSet())
        for(key in keys) small.save(key,false,bitmap,key)
        small.settle()
        assertTrue("${small.occupancy} <= ${one*3}",small.occupancy<=one*3);assertTrue(small.count in 1..3)
        assertNull(small.read("../escape"))
        small.clear();small.settle();assertEquals(0,small.count)
    }
}
