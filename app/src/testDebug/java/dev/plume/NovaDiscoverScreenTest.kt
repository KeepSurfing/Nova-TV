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
    private val asked=java.util.Collections.synchronizedList(mutableListOf<Pair<String,List<Pair<String,String>>>>())
    private val names=listOf("Les Marées","Le Phare","Station Nord","La Cour des miracles","Orbite","Sel et Cendre","Minuit à Brest","Le Verger","Faux Jour","La Traversée",
        "Port-Salut","Les Veilleurs","Hiver bleu","Canal 9","La Brèche","Terminus Sud","Deux Rives","Le Grand Large","Poussière d’or","Les Sentinelles")

    private fun series(id:Int,name:String,genre:Int,rating:Double)=JSONObject().put("id",id).put("name",name).put("original_name",name)
        .put("backdrop_path","/b$id.jpg").put("first_air_date","2024-01-01").put("genre_ids",JSONArray(listOf(genre)))
        .put("vote_average",rating).put("vote_count",500).put("overview","Un récit inventé pour les essais, avec assez de mots pour tenir sur deux lignes d’une carte et trois sous le titre.")
    /** Comedy, drama and science fiction in turn: Netflix lists series 1 to 30, Prime Video 101 to 130. */
    private val genreOf=listOf(35,18,10765)
    private val catalogue=TmdbSource {path,query,_->
        asked+=path to query
        val base=if(query.any {it==("with_watch_providers" to "8")}) 0 else 100
        val general=query.none {it.first=="with_genres" || it.first=="vote_count.gte"} && query.first {it.first=="page"}.second=="1"
        val list=if(!general) emptyList() else (1..30).map {i->
            series(base+i,names[(i-1)%names.size]+(if(base==0) "" else " II")+(if(i>names.size) " bis" else ""),genreOf[i%3],6.0+(i%5)*.5)
        }
        JSONObject().put("results",JSONArray(list)).toString().toByteArray()
    }
    private fun picture(url:String):Bitmap {
        val b=Bitmap.createBitmap(480,270,Bitmap.Config.ARGB_8888)
        val hue=(url.substringAfterLast('/').hashCode() and 0xffff)%360f
        Canvas(b).apply {
            drawColor(Color.HSVToColor(floatArrayOf(hue,.55f,.45f)))
            drawCircle(350f,100f,70f,Paint().apply {color=Color.HSVToColor(floatArrayOf((hue+40)%360,.4f,.85f))})
        }
        return b
    }
    /** Watched series that TMDB's lists do not hold keep no genre: these two are in them, one comedy, one science fiction. */
    private fun resumes()=listOf(
        NovaProgram(netflix,"w1",names[2],NovaProgram.Source.WATCH_NEXT,contentId="w1",season="1",episode="2",engaged=3000,duration=1000,position=500),
        NovaProgram(netflix,"w2",names[1],NovaProgram.Source.WATCH_NEXT,contentId="w2",season="1",episode="1",engaged=2000,duration=1000,position=500),
        NovaProgram(netflix,"w3",names[5],NovaProgram.Source.WATCH_NEXT,contentId="w3",season="2",episode="1",engaged=1000,duration=1000,position=500))

    private class Run(val a:NovaHomeActivity,val ctrl:org.robolectric.android.controller.ActivityController<NovaHomeActivity>) {
        fun settle(ms:Long=900) {shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))}
        fun view(tag:String):View?=a.ui.findViewWithTag(tag)
        fun click(tag:String) {requireNotNull(view(tag)) {tag}.performClick();settle()}
        fun tags(prefix:String):List<String> {
            val found=mutableListOf<String>()
            fun walk(v:View) {(v.tag as? String)?.takeIf {it.startsWith(prefix)}?.let(found::add);if(v is ViewGroup) for(i in 0 until v.childCount) walk(v.getChildAt(i))}
            walk(a.ui);return found
        }
        fun text(tag:String)=(view(tag) as TextView).text.toString()
        fun focused()=a.ui.findFocus()?.tag as? String ?: ""
        /** What a key of the remote does: the activity first, then the framework's focus move when it leaves the key. */
        fun key(code:Int) {
            val handled=a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,code))
            a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,code))
            if(!handled) a.ui.findFocus()?.focusSearch(when(code) {
                android.view.KeyEvent.KEYCODE_DPAD_UP->View.FOCUS_UP;android.view.KeyEvent.KEYCODE_DPAD_DOWN->View.FOCUS_DOWN
                android.view.KeyEvent.KEYCODE_DPAD_LEFT->View.FOCUS_LEFT;else->View.FOCUS_RIGHT
            })?.requestFocus()
            settle()
        }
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
            r.a.discover.pictures={url,_,apply->apply(picture(url))}
            r.a.discover.programs={emptyList()}
            r.settle();r.block()
        } finally {ctrl.pause().stop().destroy()}
    }
    private fun Run.ready(watched:List<NovaProgram> = resumes()) {
        a.discover.programs={watched}
        assertTrue(a.tmdb.key(key));a.discover.allowSeries(true)
        a.go("discover");until("lists") {tags("series:card:").isNotEmpty()};settle()
    }
    private fun Run.rows()=tags("series-row:").map {it.removePrefix("series-row:")}
    private fun Run.cards(row:String)=tags("series:card:$row:")
    private fun Run.block(row:String)=view("series-row:$row")!!.parent as View
    private fun Run.enterFirstRow() {requireNotNull(view("nav:discover")).requestFocus();settle();key(android.view.KeyEvent.KEYCODE_DPAD_DOWN)}

    @Test fun theTabAsksNothingBeforeTheAgreementAndTheKey()=run {
        assertNotNull(view("nav:discover"))
        a.go("discover");settle()
        assertNotNull(view("series:allow"));snap("discover-01-agreement")
        click("series:allow")
        assertNotNull("no key yet",view("series:key"))
        assertTrue("nothing was asked",asked.isEmpty())
    }

    @Test fun rowsFollowTheGenresWatchedAndTheRequestsNameNothingWatched()=run {
        ready()
        assertEquals("comedy is watched twice, science fiction once",listOf("35","10765"),rows())
        val pool=a.discover.pool()!!.items.associateBy {it.title.id.key}
        for(row in rows()) {
            val items=cards(row).map {pool.getValue(it.substringAfterLast(':'))}
            assertTrue(items.size in DiscoverRows.LEAST..DiscoverRows.LENGTH)
            assertTrue(items.all {row in it.title.genres && it.providers.all {p->p==ProviderId.NETFLIX || p==ProviderId.PRIME}})
            assertFalse("what is being watched is not a discovery",items.any {i->resumes().any {it.title==i.title.display}})
        }
        assertTrue((view("series-row:35") as TextView).text.toString().contains(names[2]))
        assertEquals(26,asked.size)
        val sent=asked.joinToString {(path,query)->path+query}
        for(secret in listOf(names[1],names[2],names[5],key)) assertFalse(secret,sent.contains(secret))
        assertTrue(asked.all {(path,query)->path=="/discover/tv" && query.any {it==("watch_region" to "FR")}})
        assertEquals("Découvrir",text("series-title"))
        snap("discover-02-menu")
    }

    @Test fun nothingWatchedGivesTheGeneralLists()=run {
        ready(emptyList())
        assertEquals(listOf("popular","rated"),rows())
    }

    @Test fun theFocusedRowStaysInPlaceAndTheMenuLeavesAsOnHome()=run {
        ready(resumes()+NovaProgram(netflix,"w4",names[0],NovaProgram.Source.WATCH_NEXT,season="1",episode="1",engaged=10))
        val order=rows();assertTrue(order.toString(),order.size>=3)
        val screen=a.ui.page as NovaDiscoverScreen
        val title=text("series-title")
        enterFirstRow()
        assertEquals(cards(order[0]).first(),focused());assertTrue(screen.immersive)
        assertTrue("the menu is off screen",a.ui.chrome.translationY<0)
        assertFalse(text("series-title")==title)
        val place=block(order[0]).translationY
        assertEquals("the next row shows below, dimmed",.62f,block(order[1]).alpha,.01f)
        val peek=block(order[1]).translationY
        val top=IntArray(2).also {view(cards(order[1]).first())!!.getLocationOnScreen(it)}[1]
        val screenHeight=a.window.decorView.height
        assertTrue("only its top edge: $top of $screenHeight",top<screenHeight*97/100 && top>screenHeight*92/100)
        assertEquals(0f,block(order[2]).alpha,.01f)
        fun built(row:String)=cards(row).count {(view(it) as ViewGroup).childCount>0}
        assertEquals("the cards in view are built",4,built(order[0]));assertEquals(4,built(order[1]))
        assertEquals("a row out of sight waits",0,built(order[2]))
        snap("discover-03-first-row")

        key(android.view.KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(cards(order[0])[1],focused())
        val second=text("series-title")
        key(android.view.KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(focused(),focused().startsWith("series:card:${order[1]}:"))
        assertEquals("the focused row stands where the first one stood",place,block(order[1]).translationY,1f)
        assertEquals(1f,block(order[1]).alpha,.01f)
        assertTrue("the first row left upwards",block(order[0]).translationY<place)
        assertEquals(0f,block(order[0]).alpha,.01f)
        assertEquals(peek,block(order[2]).translationY,1f)
        snap("discover-04-second-row")

        key(android.view.KeyEvent.KEYCODE_DPAD_UP)
        assertEquals("back on the card left in that row",cards(order[0])[1],focused())
        assertEquals(second,text("series-title"))
        assertEquals(place,block(order[0]).translationY,1f);assertEquals(1f,block(order[0]).alpha,.01f)
        assertEquals(peek,block(order[1]).translationY,1f)

        key(android.view.KeyEvent.KEYCODE_DPAD_UP)
        assertEquals("nav:discover",focused());assertFalse(screen.immersive)
        assertEquals(0f,a.ui.chrome.translationY,.01f)
        assertEquals("Découvrir",text("series-title"))
        key(android.view.KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(cards(order[0])[1],focused())
        a.onBackPressed();settle()
        assertEquals("Back gives the menu back first","discover",a.page);assertEquals("nav:discover",focused())
        a.onBackPressed();settle();assertEquals("home",a.page)
    }

    @Test fun aRebuildKeepsTheCardAndASetAsideSeriesLeaves()=run {
        ready()
        enterFirstRow()
        repeat(6) {key(android.view.KeyEvent.KEYCODE_DPAD_RIGHT)}
        val far=focused()
        a.draw();settle()
        assertEquals(far,focused())
        val card=a.ui.findFocus();val rail=card.parent.parent.parent as android.widget.HorizontalScrollView
        val x=IntArray(2).also {card.getLocationOnScreen(it)}[0]
        assertTrue("at the first place of its row: $x, scroll ${rail.scrollX}",x in 0..a.window.decorView.width/8)
        // The row goes down a row and comes back: the card is still at the first place.
        key(android.view.KeyEvent.KEYCODE_DPAD_DOWN);key(android.view.KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(far,focused())
        assertEquals(x,IntArray(2).also {a.ui.findFocus().getLocationOnScreen(it)}[0])
        snap("discover-05-far-card")
        val id=far.substringAfterLast(':')
        a.discover.hide(a.discover.pool()!!.items.first {it.title.id.key==id});a.draw();settle()
        assertTrue(cards("35").none {it.endsWith(":$id")})
        assertTrue("a neighbour takes the focus",focused().startsWith("series:card:35:"))
        a.discover.showHidden();a.draw();settle()
        assertTrue(cards("35").any {it.endsWith(":$id")})
    }

    @Test fun aSeriesAlreadySeenLeavesTheListsAndCountsInTheTastes()=run {
        ready()
        assertEquals(listOf("35","10765"),rows())
        enterFirstRow()
        val first=focused();val id=first.substringAfterLast(':')
        val item=a.discover.pool()!!.items.first {it.title.id.key==id}
        view(first)!!.performLongClick();settle()
        val dialog=requireNotNull(a.dialog) {"the options of the card"}
        fun buttons(v:View):List<TextView> = if(v is ViewGroup) (0 until v.childCount).flatMap {buttons(v.getChildAt(it))} else listOfNotNull(v as? TextView)
        buttons(dialog.window!!.decorView).first {it.text.toString()=="Déjà vue"}.performClick();settle()
        assertTrue(tags("series:card:").none {it.endsWith(":$id")})
        assertTrue("a neighbour takes the focus",focused().startsWith("series:card:35:"))
        assertTrue(a.discover.watched().any {it.name==item.title.display && it.genres==item.title.genres})
        val kept=DiscoverFile.load(File(a.noBackupFilesDir,"discover.json")).seen.single()
        assertEquals(id,kept.id);assertEquals(item.title.genres,kept.genres)
        // Science fiction watched once, then marked twice more: it now leads.
        a.discover.pool()!!.items.filter {"10765" in it.title.genres && it.title.display !in resumes().map {r->r.title}}.take(2).forEach {a.discover.markSeen(it)}
        a.draw();settle()
        assertEquals(listOf("10765","35"),rows())
        a.discover.forgetSeen();a.draw();settle()
        assertTrue(tags("series:card:").any {it.endsWith(":$id")})
    }

    @Test fun animationHasItsOwnRowAndNoSeriesShowsTwice()=run {
        val cartoons=(1..6).map {i->series(500+i,"Dessin $i",16,7.0).put("genre_ids",JSONArray(listOf(16,35))).put("original_language",if(i>3) "en" else "ja")}
        // The same comedy listed under a second identifier.
        val twin=series(900,names[8],35,9.0)
        a.discover.source=TmdbSource {path,query,secret->
            val answer=JSONObject(String(catalogue.fetch(path,query,secret)))
            val list=answer.getJSONArray("results")
            if(list.length()>0 && query.any {it==("with_watch_providers" to "8")}) {cartoons.forEach {list.put(it)};list.put(twin)}
            answer.toString().toByteArray()
        }
        ready()
        val animation=DiscoverFeed.ANIMATION
        assertEquals("nothing of it watched: it closes the page",listOf("35","10765",animation),rows())
        fun shown(row:String)=cards(row).map {tag->a.discover.pool()!!.items.first {it.title.id.key==tag.substringAfterLast(':')}}
        assertEquals("Japanese or not",6,shown(animation).size);assertTrue(shown(animation).all {animation in it.title.genres})
        assertTrue((rows()-animation).flatMap(::shown).none {animation in it.title.genres})
        val all=rows().flatMap(::shown)
        assertEquals("no card twice",all.size,all.map {it.title.display}.distinct().size)
        assertEquals(1,all.count {it.title.display==names[8]})
        // Two of them watched: the row comes up, level with comedy and ahead of science fiction.
        a.discover.programs={resumes()+(1..2).map {NovaProgram(netflix,"d$it","Dessin $it",NovaProgram.Source.WATCH_NEXT,season="1",episode="1",engaged=4000L+it)}}
        a.draw();settle()
        assertEquals(listOf("35",animation,"10765"),rows())
        assertTrue((view("series-row:$animation") as TextView).text.toString().let {it.contains("Animation et mangas") && it.contains("Dessin 2")})
        assertFalse("animation watched says nothing about comedy",(view("series-row:35") as TextView).text.toString().contains("Dessin"))
        snap("discover-06-animation")
    }

    @Test fun theListsAreKeptForADayAndErasedWithTheAgreement()=run {
        ready()
        val file=File(a.noBackupFilesDir,"discover-catalog.json")
        assertTrue(file.isFile);assertFalse("the key is not in the lists",file.readText().contains(key))
        for(secret in resumes().map {it.title}) assertTrue("the catalogue is not a history",asked.none {it.second.toString().contains(secret)})
        asked.clear();a.go("home");settle();a.go("discover");settle()
        assertTrue("a recent list is not asked again",asked.isEmpty())
        a.discover.allowSeries(false);a.draw();settle()
        assertFalse(file.exists());assertTrue(tags("series:card:").isEmpty());assertNotNull(view("series:allow"))
    }

    @Test fun aRefusedKeyIsSaidAndNotRetriedByItself()=run {
        a.discover.source=TmdbSource {_,_,_->asked+="x" to emptyList();throw TmdbHttp(401)}
        assertTrue(a.tmdb.key(key));a.discover.allowSeries(true)
        a.go("discover");until("refused") {view("series:key")!=null}
        a.draw();settle()
        assertEquals(1,asked.size)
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
