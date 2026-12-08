package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import dev.plume.discover.*
import java.io.File
import java.time.Duration
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Discover tab. Every series, name and picture here is invented: nothing reaches TMDB. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaDiscoverScreenTest {
    private val key="0123456789abcdef0123456789abcdef"
    private val netflix="com.netflix.ninja"
    private val profiles=listOf(mapOf(ProviderId.PRIME to "Alice P",ProviderId.NETFLIX to "Alice N"),mapOf(ProviderId.PRIME to "Bruno P",ProviderId.NETFLIX to "Bruno N"))
    private val asked=java.util.Collections.synchronizedList(mutableListOf<Pair<String,List<Pair<String,String>>>>())
    private val names=listOf("Les Marées","Le Phare","Station Nord","La Cour des miracles","Orbite","Sel et Cendre","Minuit à Brest","Le Verger","Faux Jour","La Traversée",
        "Port-Salut","Les Veilleurs","Hiver bleu","Canal 9","La Brèche","Terminus Sud","Deux Rives","Le Grand Large","Poussière d’or","Les Sentinelles")

    private fun series(id:Int,name:String,genre:Int,rating:Double)=JSONObject().put("id",id).put("name",name).put("original_name",name)
        .put("poster_path","/p$id.jpg").put("first_air_date","2024-01-01").put("genre_ids",JSONArray(listOf(genre)))
        .put("vote_average",rating).put("vote_count",500).put("overview","Un récit inventé pour les essais, qui tient en une phrase.")
    /** Netflix lists series 1 to 20, Prime Video 101 to 120; their genres alternate drama and comedy. */
    private val catalogue=TmdbSource {path,query,_->
        asked+=path to query
        val base=if(query.any {it==("with_watch_providers" to "8")}) 0 else 100
        val page=query.first {it.first=="page"}.second.toInt()
        val list=if(query.any {it.first=="vote_count.gte"} || page>1) emptyList() else (1..20).map {i->
            series(base+i,if(base==0) names[i-1] else names[i-1]+" II",if(i%2==0) 35 else 18,6.0+(i%5)*.5)
        }
        JSONObject().put("results",JSONArray(list)).toString().toByteArray()
    }
    private fun poster(url:String):Bitmap {
        val b=Bitmap.createBitmap(171,256,Bitmap.Config.ARGB_8888)
        val hue=(url.hashCode() and 0xffff)%360f
        Canvas(b).apply {
            drawColor(Color.HSVToColor(floatArrayOf(hue,.55f,.55f)))
            drawCircle(85f,100f,48f,Paint().apply {color=Color.HSVToColor(floatArrayOf((hue+40)%360,.4f,.85f))})
        }
        return b
    }

    private class Run(val a:NovaHomeActivity,val ctrl:org.robolectric.android.controller.ActivityController<NovaHomeActivity>) {
        fun settle(ms:Long=600) {shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))}
        fun view(tag:String):View?=a.ui.findViewWithTag(tag)
        fun click(tag:String) {requireNotNull(view(tag)) {tag}.performClick();settle()}
        fun tags(prefix:String):List<String> {
            val found=mutableListOf<String>()
            fun walk(v:View) {(v.tag as? String)?.takeIf {it.startsWith(prefix)}?.let(found::add);if(v is ViewGroup) for(i in 0 until v.childCount) walk(v.getChildAt(i))}
            walk(a.ui);return found
        }
        fun text(tag:String)=(view(tag) as TextView).text.toString()
        fun until(what:String,done:()->Boolean) {
            val end=System.nanoTime()+10_000_000_000L
            while(!done() && System.nanoTime()<end) {settle(50);Thread.sleep(10)}
            assertTrue(what,done())
        }
        fun snap(name:String) {
            settle()
            val root=a.window.decorView
            val b=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888);root.draw(Canvas(b))
            val file=File("build/reports/nova-views/$name.png");file.parentFile!!.mkdirs()
            file.outputStream().use {b.compress(Bitmap.CompressFormat.PNG,100,it)}
        }
    }
    private fun run(block:Run.()->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            ctrl.windowFocusChanged(true)
            val r=Run(ctrl.get(),ctrl)
            r.a.discover.source=catalogue;r.a.discover.connected={true}
            r.a.discover.posters={url,_,apply->apply(poster(url))}
            r.settle();r.block()
        } finally {ctrl.pause().stop().destroy()}
    }
    private fun Run.ready() {
        a.discover.enable(true);a.discover.saveHousehold(listOf("Alice","Bruno"),profiles)
        assertTrue(a.tmdb.key(key));a.discover.allowSeries(true)
        a.go("discover");until("lists") {tags("series:card:").isNotEmpty()};settle()
    }
    private fun Run.alice()=a.discover.household!!.members[0].id
    private fun Run.cards(provider:String)=tags("series:card:$provider:")

    @Test fun theTabIsInTheHeaderAndAsksNothingUntilEveryAgreementIsGiven()=run {
        assertNotNull(view("nav:discover"))
        a.go("discover");settle()
        assertNotNull(view("series:enable"));snap("discover-01-off")
        click("series:enable")
        assertEquals("the household form opens","settings:discover",a.page)
        a.discover.saveHousehold(listOf("Alice","Bruno"),profiles);a.onBackPressed();settle()
        assertEquals("Back returns to the tab","discover",a.page)
        assertNotNull(view("series:allow"));snap("discover-02-agreement")
        click("series:allow")
        assertNotNull("no key yet",view("series:key"))
        assertTrue("nothing was asked",asked.isEmpty())
    }

    @Test fun bothProvidersShowSeriesAndTheRequestsNameNobodyAndNothingWatched()=run {
        a.discover.enable(true);a.discover.saveHousehold(listOf("Alice","Bruno"),profiles)
        a.discover.observe(listOf(NovaProgram(netflix,"w1",names[0],NovaProgram.Source.WATCH_NEXT,contentId="w1",duration=1000,position=500)))
        a.discover.assign(a.discover.data.store.unattributed().single().id,alice(),false)
        ready()
        assertEquals(15,cards("netflix").size);assertTrue(cards("prime").isNotEmpty())
        assertFalse("a series she is watching is not a discovery","series:card:netflix:1" in cards("netflix"))
        assertTrue(text("series-title").isNotBlank());assertTrue(text("series-reason").isNotBlank())
        assertEquals(10,asked.size)
        val sent=asked.joinToString {(path,query)->path+query}
        for(secret in listOf("Alice","Bruno",names[0],key)) assertFalse(secret,sent.contains(secret))
        assertTrue(asked.all {(path,query)->path=="/discover/tv" && query.any {it==("watch_region" to "FR")}})
        snap("discover-03-member")
    }

    @Test fun whatAMemberSaysChangesOnlyTheirLists()=run {
        ready()
        val first=cards("netflix").first();val id=first.substringAfterLast(':')
        val entry=a.discover.pool()!!.items.first {it.title.id.key==id}
        a.discover.judge(entry,alice(),false);a.draw();settle()
        assertFalse(first in cards("netflix"))
        click("series:who:"+a.discover.household!!.members[1].id.value)
        assertTrue("the other member still has it",first in cards("netflix"))
        click("series:who:"+alice().value)
        val wanted=cards("netflix").last();val kept=a.discover.pool()!!.items.first {it.title.id.key==wanted.substringAfterLast(':')}
        a.discover.want(kept,alice(),true);a.draw();settle()
        assertEquals("what she keeps comes first",wanted,cards("netflix").first())
    }

    @Test fun aLikedGenreLeadsAndAnAvoidedOneLeaves()=run {
        ready()
        click("series:taste")
        assertNotNull(view("series:genre:35"))
        click("series:genre:35")
        click("series:genre:18");click("series:genre:18")
        snap("discover-04-tastes")
        a.onBackPressed();settle()
        assertEquals("discover",a.page);assertNull("the editor is closed",view("series:genre:35"))
        val pool=a.discover.pool()!!.items.associateBy {it.title.id.key}
        val shown=cards("netflix").map {pool.getValue(it.substringAfterLast(':'))}
        assertTrue("comedies only once drama is avoided",shown.isNotEmpty() && shown.all {"35" in it.title.genres})
        requireNotNull(view(cards("netflix").first())).requestFocus();settle()
        assertEquals("Dans vos goûts : Comédie",text("series-reason"))
        val back=DiscoverFile.load(File(a.noBackupFilesDir,"discover.json")).household!!.members[0].preferences
        assertEquals(setOf("35"),back.likedGenres);assertEquals(setOf("18"),back.avoidedGenres)
    }

    @Test fun togetherLeavesOutWhatEitherSetAside()=run {
        ready()
        click("series:who:ensemble")
        assertTrue(cards("netflix").isNotEmpty());snap("discover-05-together")
        val first=cards("netflix").first();val entry=a.discover.pool()!!.items.first {it.title.id.key==first.substringAfterLast(':')}
        a.discover.setAside(entry,a.discover.household!!.members[1].id);a.draw();settle()
        assertFalse(first in cards("netflix"))
        assertNull("no personal tastes button for two",view("series:taste"))
    }

    @Test fun theListsAreKeptForADayAndErasedWithTheAgreement()=run {
        ready()
        val file=File(a.noBackupFilesDir,"discover-catalog.json")
        assertTrue(file.isFile);assertFalse("the key is not in the lists",file.readText().contains(key))
        asked.clear();a.go("home");settle();a.go("discover");settle()
        assertTrue("a recent list is not asked again",asked.isEmpty())
        a.discover.allowSeries(false);a.draw();settle()
        assertFalse(file.exists());assertTrue(cards("netflix").isEmpty());assertNotNull(view("series:allow"))
    }

    @Test fun aRefusedKeyIsSaidAndNotRetriedByItself()=run {
        a.discover.source=TmdbSource {_,_,_->asked+="x" to emptyList();throw TmdbHttp(401)}
        a.discover.enable(true);a.discover.saveHousehold(listOf("Alice","Bruno"),profiles)
        assertTrue(a.tmdb.key(key));a.discover.allowSeries(true)
        a.go("discover");until("refused") {view("series:key")!=null}
        a.draw();settle()
        assertEquals(1,asked.size)
    }

    @Test fun theRemoteCrossesTheRowsAndAFarPosterStaysInViewAfterARebuild()=run {
        ready()
        fun focused()=a.ui.findFocus()?.tag as String
        fun move(direction:Int) {val next=requireNotNull(a.ui.findFocus().focusSearch(direction));next.requestFocus();settle()}
        requireNotNull(view("nav:discover")).requestFocus();settle()
        move(View.FOCUS_DOWN);assertEquals("series:who:"+alice().value,focused())
        move(View.FOCUS_DOWN);assertEquals(cards("netflix").first(),focused())
        repeat(14) {move(View.FOCUS_RIGHT)}
        assertEquals(cards("netflix").last(),focused())
        val far=focused()
        a.draw();settle()
        assertEquals("the rebuild keeps the poster",far,focused())
        val card=a.ui.findFocus();val scroller=card.parent.parent as android.widget.HorizontalScrollView
        assertTrue("whole in its row: ${card.left}..${card.right} in ${scroller.scrollX}+${scroller.width}",card.left>=scroller.scrollX && card.right<=scroller.scrollX+scroller.width)
        val strip=card.parent as ViewGroup
        for(i in 0 until strip.childCount) {
            val box=strip.getChildAt(i) as ViewGroup
            if(box.right>scroller.scrollX) assertNotNull("poster $i has its picture",(box.getChildAt(1) as android.widget.ImageView).drawable)
        }
        snap("discover-06-end-of-row")
        move(View.FOCUS_DOWN);assertTrue(focused(),focused().startsWith("series:card:prime:"))
        move(View.FOCUS_UP);assertTrue(focused(),focused().startsWith("series:card:netflix:"))
        a.onBackPressed();settle();assertEquals("home",a.page)
    }

    @Test fun theHeaderKeepsItsBadgeClearOfTheSevenTabs()=run {
        a.go("discover");settle()
        val pill=requireNotNull(view("nav-pill"))
        val badge=(0 until a.ui.chrome.childCount).map {a.ui.chrome.getChildAt(it)}.filterIsInstance<TextView>().single {it.text.toString()=="Démo"}
        assertTrue("pill ${pill.right}, badge ${badge.left}",pill.right<=badge.left)
        for(section in novaSections-"settings") {
            val tab=view("nav:$section") as TextView
            assertTrue("the name fits: $section",tab.paint.measureText(tab.text.toString())<tab.width)
        }
    }
}
