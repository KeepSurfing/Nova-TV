package dev.plume

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.CancellationSignal
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun paris(local:String):Instant=ZonedDateTime.parse(local+"[Europe/Paris]").toInstant()

private fun competitor(side:String,id:String,name:String,score:Int?,lines:List<Int> =emptyList())=JSONObject()
    .put("homeAway",side).put("score",score?.toString() ?: JSONObject.NULL)
    .put("linescores",JSONArray().apply {lines.forEach {put(JSONObject().put("displayValue",it.toString()))}})
    .put("team",JSONObject().put("id",id).put("displayName",name).put("abbreviation",name.take(3).uppercase()))

private fun board(vararg games:Triple<String,String,String>):ByteArray=JSONObject().put("events",JSONArray().apply {
    for((id,date,state) in games) put(JSONObject().put("id",id).put("date",date).put("competitions",JSONArray().put(JSONObject()
        .put("status",JSONObject().put("period",4).put("type",JSONObject().put("state",state)))
        .put("competitors",JSONArray().put(competitor("away","1","Away "+id,if(state=="pre") null else 101))
            .put(competitor("home","2","Home "+id,if(state=="pre") null else 99))))))
}).toString().toByteArray()

/** The keys are deliberately in an unusual order: statistics are found by key, never by position. */
private val statKeys=listOf("points","minutes","rebounds","assists","steals","blocks","fieldGoalsMade-fieldGoalsAttempted","plusMinus")
private fun summary(id:String,points:Int=31,state:String="post"):ByteArray {
    fun athlete(i:Int,name:String,starter:Boolean,stats:List<String>?,absent:Boolean=false)=JSONObject()
        .put("athlete",JSONObject().put("id","p$i").put("displayName",name).put("jersey",i.toString()))
        .put("starter",starter).put("didNotPlay",absent).put("stats",JSONArray(stats ?: emptyList<String>()))
    fun block(team:String)=JSONObject().put("team",JSONObject().put("id",team)).put("statistics",JSONArray().put(JSONObject()
        .put("keys",JSONArray(statKeys)).put("athletes",JSONArray()
            .put(athlete(1,"Starter $team",true,listOf(points.toString(),"36","8","6","2","1","12-20","+7")))
            .put(athlete(2,"Bench $team",false,listOf("40","12:30","--","0","","0","5-9","-3")))
            .put(athlete(3,"Second $team",true,listOf("4","30","11","2","0","3","2-7","0")))
            .put(athlete(4,"Absent $team",false,null,true)))))
    fun totals(team:String)=JSONObject().put("team",JSONObject().put("id",team)).put("statistics",JSONArray()
        .put(JSONObject().put("name","fieldGoalPct").put("displayValue",if(team=="1") "48" else "44"))
        .put(JSONObject().put("name","totalRebounds").put("displayValue",if(team=="1") "45" else "51")))
    return JSONObject()
        .put("header",JSONObject().put("id",id).put("competitions",JSONArray().put(JSONObject()
            .put("status",JSONObject().put("period",5).put("type",JSONObject().put("state",state)))
            .put("competitors",JSONArray().put(competitor("home","2","Home $id",99,listOf(20,25,22,22,10)))
                .put(competitor("away","1","Away $id",101,listOf(24,21,23,21,12)))))))
        .put("boxscore",JSONObject().put("players",JSONArray().put(block("2")).put(block("1"))).put("teams",JSONArray().put(totals("1")).put(totals("2"))))
        .toString().toByteArray()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaNightTest {
    @Test fun theNightShownIsTheOneJustPlayedAndNeverTheOneToCome() {
        fun session(local:String)=nbaSession(paris(local)).toString()
        assertEquals("2026-12-04",session("2026-12-05T07:30+01:00"))
        assertEquals("2026-12-04",session("2026-12-05T15:00+01:00"))
        assertEquals("2026-12-04",session("2026-12-05T23:30+01:00"))
        assertEquals("2026-12-05",session("2026-12-06T00:30+01:00"))
        assertEquals("2026-12-05",session("2026-12-06T06:00+01:00"))
        // Between the French and the American clock changes, the night turns over an hour earlier in France.
        assertEquals("2026-10-27",session("2026-10-28T22:30+01:00"))
        assertEquals("2026-10-28",session("2026-10-28T23:30+01:00"))
    }

    @Test fun aSessionGroupsGamesByTheirAmericanDate() {
        val games=parseNba(board(Triple("late","2026-12-05T03:30Z","post"),Triple("evening","2026-12-05T00:00Z","post"),
            Triple("matinee","2026-12-05T18:00Z","pre"),Triple("before","2026-12-04T02:00Z","post")).toString(Charsets.UTF_8))
        assertEquals(listOf("evening","late"),sessionGames(games,LocalDate.parse("2026-12-04")).map {it.id})
        assertEquals(listOf("matinee"),sessionGames(games,LocalDate.parse("2026-12-05")).map {it.id})
        assertTrue(sessionGames(games,LocalDate.parse("2026-12-01")).isEmpty())
        assertTrue(scoreboardKey(LocalDate.parse("2026-12-04")).endsWith("/basketball/nba/scoreboard?dates=20261204"))
    }

    @Test fun theNightIsNamedInFrench() {
        assertEquals("Nuit du 2 au 3 décembre",nightTitle(LocalDate.parse("2026-12-02"),true))
        assertEquals("Nuit du 30 novembre au 1er décembre",nightTitle(LocalDate.parse("2026-11-30"),true))
        assertEquals("Nuit du 1er au 2 décembre",nightTitle(LocalDate.parse("2026-12-01"),true))
        assertEquals("Nuit du 31 décembre au 1er janvier",nightTitle(LocalDate.parse("2026-12-31"),true))
        assertEquals("Night of 2–3 December",nightTitle(LocalDate.parse("2026-12-02"),false))
    }

    @Test fun aBoxScoreIsReadByKeyWithMissingFiguresLeftMissing() {
        val box=parseBox(summary("77").toString(Charsets.UTF_8),"77")
        assertEquals(GameState.FINAL,box.state);assertEquals(5,box.period)
        assertEquals("Away 77",box.away.team.name);assertEquals(101,box.away.score);assertEquals(listOf(24,21,23,21,12),box.away.periods)
        assertEquals(4,box.away.players.size);assertEquals("Starter 1",box.away.players[0].name)
        val bench=box.away.players[1]
        assertEquals("40",bench.stats[Stat.PTS]);assertEquals("12:30",bench.stats[Stat.MIN])
        assertNull("no invented zero",bench.stats[Stat.REB]);assertNull(bench.stats[Stat.STL]);assertEquals("0",bench.stats[Stat.AST])
        val absent=box.away.players[3]
        assertFalse(absent.played);assertTrue(absent.stats.isEmpty())
        assertEquals("48",box.away.totals["fieldGoalPct"]);assertEquals("51",box.home.totals["totalRebounds"])
        assertThrows(Exception::class.java) {parseBox(summary("77").toString(Charsets.UTF_8),"78")}
        assertThrows(Exception::class.java) {parseBox("<html>denied</html>","77")}
        val before=parseBox("""{"header":{"id":"9","competitions":[{"competitors":[{"homeAway":"home","team":{"id":"2","displayName":"B"}},{"homeAway":"away","team":{"id":"1","displayName":"A"}}]}]}}""","9")
        assertTrue(before.away.players.isEmpty());assertNull(before.away.score);assertEquals(GameState.UNKNOWN,before.state)
        assertThrows(Exception::class.java) {summaryKey("../../x")}
    }

    @Test fun sortingReordersAndNeverRemoves() {
        val players=parseBox(summary("77").toString(Charsets.UTF_8),"77").away.players
        fun names(key:String?)=sortedPlayers(players,key).map {it.name.substringBefore(' ')}
        assertEquals(listOf("Starter","Second","Bench","Absent"),names(null))
        assertEquals(listOf("Bench","Starter","Second","Absent"),names(Stat.PTS))
        assertEquals("unknown rebounds come after known ones",listOf("Second","Starter","Bench","Absent"),names(Stat.REB))
        assertEquals(listOf("Starter","Second","Bench","Absent"),names(Stat.MIN))
        assertEquals(12.5,statNumber("12:30")!!,.001);assertEquals(7.0,statNumber("+7")!!,0.0);assertNull(statNumber("12-20"))
    }

    @Test fun finishedGamesAreKeptLongerThanRunningOnes() {
        val now=paris("2026-12-05T09:00+01:00")
        fun game(state:GameState,hoursAgo:Long)=NbaGame("g",now.minusSeconds(hoursAgo*3600),NbaTeam("1","A","A"),NbaTeam("2","B","B"),state)
        assertEquals(30_000L,boxInterval(game(GameState.LIVE,1),now));assertEquals(300_000L,boxInterval(game(GameState.FINAL,3),now))
        assertEquals(3600_000L,boxInterval(game(GameState.FINAL,20),now));assertEquals(86_400_000L,boxInterval(game(GameState.FINAL,60),now))
        assertEquals(30_000L,nightInterval(listOf(game(GameState.LIVE,1)),now))
        assertEquals(60_000L,nightInterval(listOf(game(GameState.UPCOMING,0)),now))
        assertEquals(600_000L,nightInterval(listOf(game(GameState.FINAL,6)),now))
        assertEquals(6*3600_000L,nightInterval(listOf(game(GameState.FINAL,48)),now))
        assertFalse(hasStatistics(game(GameState.UPCOMING,0)));assertFalse(hasStatistics(game(GameState.POSTPONED,0)));assertTrue(hasStatistics(game(GameState.FINAL,1)))
    }

    @Test fun theScoreChoiceIsAppliedOnceAndTouchesNothingElse() {
        val prefs=RuntimeEnvironment.getApplication().getSharedPreferences("score-test",Context.MODE_PRIVATE)
        prefs.edit().clear().putBoolean("nba_final",false).putBoolean("nba_protect",true).putString("nba_preferred","PRIME").putBoolean("nba_night",true).commit()
        applyScoreChoice(prefs)
        assertTrue(prefs.getBoolean("nba_final",false));assertFalse(prefs.getBoolean("nba_protect",true));assertTrue(prefs.getBoolean("nba_live",false))
        assertEquals("PRIME",prefs.getString("nba_preferred",null));assertTrue(prefs.getBoolean("nba_night",false))
        // The viewer may hide the scores again: the choice stays theirs.
        prefs.edit().putBoolean("nba_protect",true).commit();applyScoreChoice(prefs)
        assertTrue(prefs.getBoolean("nba_protect",false))
    }

    private class Screen(val a:NovaHomeActivity) {
        fun settle(ms:Long=600) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)) }
        fun until(what:String,condition:()->Boolean) {
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10)
            while(!condition() && System.nanoTime()<end) { Thread.sleep(10);settle(20) }
            assertTrue(what,condition())
        }
        fun quiet() { repeat(15) {Thread.sleep(10);settle(20)} }
        fun view(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag)) {tag+" on "+a.page}
        fun has(tag:String)=a.ui.findViewWithTag<View>(tag)!=null
        fun focused()=a.ui.findFocus()?.tag?.toString()
        fun key(code:Int,wait:Long=600) { for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(action,code))
            settle(wait) }
        /** A key the focused view handles itself, else the framework's own focus movement. */
        fun press(code:Int,wait:Long=600) {
            val focus=a.ui.findFocus()
            val handled=focus!=null && focus.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,code))
            if(handled) focus!!.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP,code))
            else if(code==KeyEvent.KEYCODE_DPAD_CENTER) focus?.performClick()
            else focus?.focusSearch(when(code) {KeyEvent.KEYCODE_DPAD_UP->View.FOCUS_UP;KeyEvent.KEYCODE_DPAD_DOWN->View.FOCUS_DOWN
                KeyEvent.KEYCODE_DPAD_LEFT->View.FOCUS_LEFT;else->View.FOCUS_RIGHT})?.requestFocus()
            settle(wait)
        }
        fun texts(v:View):List<String> = if(v is TextView) listOf(v.text.toString()) else if(v is ViewGroup) (0 until v.childCount).flatMap {texts(v.getChildAt(it))} else emptyList()
        fun tags(prefix:String):List<String> {
            fun collect(v:View):List<String> = listOfNotNull(v.tag?.toString()?.takeIf {it.startsWith(prefix)})+
                if(v is ViewGroup) (0 until v.childCount).flatMap {collect(v.getChildAt(it))} else emptyList()
            return collect(a.ui)
        }
        fun detailShown()=view("today:panel:score").isShown
        /** Without motion no animation frame moves the test clock past the delays under test. */
        fun still() { a.prefs.edit().putBoolean("reduced",true).apply() }
        fun open() { a.go("today",true,"nav:today");settle();until("results") {tags("today:game:").isNotEmpty()} }
        fun snap(name:String) {
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap));save(bitmap,name)
        }
    }
    private fun withActivity(block:Screen.()->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val screen=Screen(ctrl.get())
            screen.until("demo feed loaded") {screen.a.loaded}
            screen.settle()
            screen.block()
        } finally { ctrl.pause().stop().destroy() }
    }

    @Test fun aSettledFocusOpensTheGameBesideTheResults()=withActivity {
        still();open()
        assertEquals(8,tags("today:game:").size);snap("v90-night-overview")
        key(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals("today:now",focused())
        press(KeyEvent.KEYCODE_DPAD_DOWN);assertTrue(focused(),focused()!!.startsWith("today:day:"))
        press(KeyEvent.KEYCODE_DPAD_DOWN,wait=80)
        val card=focused()!!;assertTrue(card,card.startsWith("today:game:"))
        assertFalse("not before the focus settles",has("today:panel:score"))
        settle(60)
        val id=card.removePrefix("today:game:")
        assertTrue(a.todayView!!.back());settle()
        // Back leaves the focus on the same card without opening it again.
        assertEquals(card,focused());settle(1_000);assertEquals(card,focused())
        // OK opens it again on purpose.
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("today:row:$id",focused());assertTrue(detailShown())
        assertFalse(view("today:now").isShown);snap("v90-night-detail")
    }

    @Test fun theSplitViewIsCrossedWithTheRemote()=withActivity {
        still();open()
        view("today:game:night-0").requestFocus();settle()
        assertEquals("today:row:night-0",focused());assertTrue(view("today:row:night-0").isSelected)
        press(KeyEvent.KEYCODE_DPAD_DOWN,wait=50)
        assertEquals("today:row:night-1",focused())
        assertTrue("marked at once",view("today:row:night-1").isSelected)
        assertEquals("Celtics",(view("today:panel:name:0") as TextView).text.toString())
        settle(120)
        assertEquals("Thunder",(view("today:panel:name:0") as TextView).text.toString())
        assertEquals("124 – 116",(view("today:panel:score") as TextView).text.toString())
        // Right enters the panel on the chosen team, Left returns to the same result.
        press(KeyEvent.KEYCODE_DPAD_RIGHT);assertEquals("today:panel:team:0",focused())
        press(KeyEvent.KEYCODE_DPAD_RIGHT);assertEquals("today:panel:team:1",focused())
        press(KeyEvent.KEYCODE_DPAD_CENTER);assertEquals("today:panel:team:1",focused());assertTrue(view("today:panel:team:1").isSelected)
        val all=tags("today:panel:player:");assertEquals(13,all.size)
        press(KeyEvent.KEYCODE_DPAD_DOWN);assertTrue(focused(),focused()!!.startsWith("today:panel:sort:"))
        view("today:panel:sort:PTS").requestFocus();press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("today:panel:sort:PTS",focused());assertTrue((view("today:panel:heading") as TextView).text.contains("tri PTS"))
        assertEquals("every player stays",all.sorted(),tags("today:panel:player:").sorted());snap("v90-night-sorted")
        press(KeyEvent.KEYCODE_DPAD_DOWN);assertTrue(focused()!!.startsWith("today:panel:player:"))
        repeat(12) {press(KeyEvent.KEYCODE_DPAD_DOWN,wait=40)}
        assertTrue(focused()!!.startsWith("today:panel:player:"));snap("v90-night-bench")
        press(KeyEvent.KEYCODE_DPAD_LEFT);assertEquals("today:row:night-1",focused())
        view("today:panel:mode:detail").requestFocus();press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("another column set starts at the top",0,(view(tags("today:panel:player:").first()).parent.parent as ScrollView).scrollY)
        assertTrue(texts(a.ui).containsAll(listOf("TIRS","3PTS","LF","RO","RD","BP","FP","+/−")));snap("v90-night-extended")
        view("today:panel:mode:team").requestFocus();press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(texts(a.ui).contains("Rebonds"));assertTrue(tags("today:panel:player:").isEmpty());snap("v90-night-teams")
        // Back closes; the card keeps the focus; moving to a neighbour opens that one.
        a.onBackPressed();settle()
        assertEquals("today",a.page);assertEquals("today:game:night-1",focused());assertTrue(view("today:now").isShown)
        press(KeyEvent.KEYCODE_DPAD_RIGHT);assertEquals("today:row:night-2",focused())
        // Up from the first result leaves for the weather.
        view("today:row:night-0").requestFocus();settle();press(KeyEvent.KEYCODE_DPAD_UP)
        assertTrue(focused(),focused()!!.startsWith("today:day:"));assertTrue(view("today:now").isShown)
        a.onBackPressed();settle();assertEquals("a second Back leaves the page",'h',a.page.first())
    }

    @Test fun theAnimatedViewEndsInPlace()=withActivity {
        open();snap("v90-night-overview-motion")
        view("today:game:night-0").requestFocus();settle(1_000)
        assertTrue(detailShown());snap("v90-night-detail-motion")
        assertTrue(a.todayView!!.back());settle(1_000)
        assertFalse(view("today:panel:score").isShown);assertTrue(view("today:now").isShown)
    }

    @Test fun leavingThePageClosesTheGameAndAPostponedGameHasNoFigures()=withActivity {
        open()
        view("today:game:night-6").requestFocus();settle()
        assertEquals("—",(view("today:panel:score") as TextView).text.toString())
        assertTrue((view("today:panel:message") as TextView).text.contains("reporté"))
        view("today:row:night-4").requestFocus();settle()
        assertTrue(texts(view("today:panel:score").parent as View).any {it.startsWith("EN DIRECT")});snap("v90-night-live")
        a.go("apps",true,"nav:apps");settle();a.go("today",true,"nav:today");settle()
        assertFalse(view("today:panel:score").isShown);assertTrue(view("today:now").isShown)
    }

    @Test fun scoresAreShownOnTheNbaTabAndHiddenAgainOnRequest()=withActivity {
        open()
        assertTrue(texts(view("today:game:night-0")).containsAll(listOf("118","112")))
        a.go("nba",true,"nav:nba");settle()
        assertTrue("final scores on the NBA tab",texts(a.ui).any {it=="110 – 113"})
        a.prefs.edit().putBoolean("nba_protect",true).apply()
        a.go("today",true,"nav:today");settle()
        assertFalse(texts(view("today:game:night-0")).contains("118"))
        view("today:game:night-0").requestFocus();settle()
        assertEquals("—",(view("today:panel:score") as TextView).text.toString());assertTrue(tags("today:panel:player:").isEmpty())
    }

    private class Espn(private val clock:()->Long):SportsSource {
        val calls=java.util.Collections.synchronizedList(mutableListOf<String>())
        val files=java.util.concurrent.ConcurrentHashMap<String,SportsFile>()
        val held=java.util.concurrent.ConcurrentHashMap<String,CountDownLatch>()
        var broken=false
        var reply:(String)->ByteArray={key->
            if("scoreboard" in key) board(Triple("11","2026-12-05T00:00Z","post"),Triple("22","2026-12-05T01:00Z","post"),Triple("33","2026-12-05T03:30Z","pre"))
            else summary(key.substringAfter("event="),points=key.substringAfter("event=").toInt())
        }
        override fun read(key:String)=files[key]
        override fun fetch(key:String,old:SportsFile?,signal:CancellationSignal,validate:(ByteArray)->Unit):SportsFile {
            calls+=key
            held[key]?.await(10,TimeUnit.SECONDS)
            if(broken) throw java.io.IOException("blocked")
            val bytes=reply(key);validate(bytes)
            return SportsFile(bytes,clock()).also {files[key]=it}
        }
        fun summaries()=calls.filter {"summary" in it}.map {it.substringAfter("event=")}
    }
    private fun Screen.live(clock:LongArray):Espn {
        a.toggleDemo("real");settle()
        a.wallClock={clock[0]}
        val espn=Espn {clock[0]}
        a.night.source=espn;a.night.boxSource=espn;a.night.connected={true};a.weather.connected={false}
        return espn
    }

    @Test fun resultsAndStatisticsEachNeedTheirOwnConsent()=withActivity {
        val clock=longArrayOf(paris("2026-12-05T09:00+01:00").toEpochMilli())
        val espn=live(clock)
        a.go("today",true,"nav:today");quiet()
        assertTrue(espn.calls.isEmpty());assertTrue(has("night:enable"))
        a.prefs.edit().putBoolean("nba_network",true).apply();a.night.changed()
        until("results") {has("today:game:11")}
        assertEquals(listOf(scoreboardKey(LocalDate.parse("2026-12-04"))),espn.calls.toList())
        assertEquals("Nuit du 4 au 5 décembre",(view("night:title") as TextView).text.toString())
        view("today:game:11").requestFocus();until("asks for consent") {has("today:panel:consent")}
        quiet();assertTrue("no box score without consent",espn.summaries().isEmpty());snap("v90-night-consent")
        a.prefs.edit().putBoolean("nba_box",true).apply();a.todayView!!.boxAllowed()
        until("statistics") {has("today:panel:player:p1")}
        assertEquals(listOf("11"),espn.summaries())
        // A finished box score is not asked again on every visit of its row.
        view("today:row:22").requestFocus();until("second game") {texts(a.ui).contains("1  Starter 1") && espn.summaries().size==2};quiet()
        view("today:row:11").requestFocus();quiet()
        assertEquals(listOf("11","22"),espn.summaries())
        view("today:row:33").requestFocus();quiet()
        assertEquals("an upcoming game has no box score",listOf("11","22"),espn.summaries())
        a.night.disableBoxes();quiet();assertFalse(a.night.boxConsent)
        assertFalse(String(SettingsTransfer.encode(a.prefs.all)).contains("nba_box"))
    }

    @Test fun aLateAnswerForAnotherGameNeverReachesThePanel()=withActivity {
        val clock=longArrayOf(paris("2026-12-05T09:00+01:00").toEpochMilli())
        val espn=live(clock)
        a.prefs.edit().putBoolean("nba_network",true).putBoolean("nba_box",true).apply()
        val slow=CountDownLatch(1);espn.held[summaryKey("11")]=slow
        a.go("today",true,"nav:today");until("results") {has("today:game:11")}
        view("today:game:11").requestFocus();until("asked") {espn.summaries()==listOf("11")}
        assertTrue(has("today:panel:loading"));snap("v90-night-loading")
        view("today:row:22").requestFocus();until("the second game") {texts(a.ui).contains("22") && has("today:panel:player:p1")}
        slow.countDown();quiet()
        assertEquals("22",a.night.box.id)
        assertEquals("Away 22",a.night.box.box!!.away.team.name)
        assertEquals("22",(view("today:panel:name:0") as TextView).text.toString())
        assertTrue(view("today:panel:player:p1").contentDescription.contains("PTS 22"))
    }

    @Test fun aBlockedProviderIsSaidAndNotHammered()=withActivity {
        val clock=longArrayOf(paris("2026-12-05T09:00+01:00").toEpochMilli())
        val espn=live(clock);espn.broken=true
        a.prefs.edit().putBoolean("nba_network",true).putBoolean("nba_box",true).apply()
        a.go("today",true,"nav:today");until("failure") {has("night:retry")}
        quiet();assertEquals(1,espn.calls.size);snap("v90-night-failed")
        // Within the delay, asking again reads nothing from the provider.
        a.night.changed();quiet();assertEquals(1,espn.calls.size)
        espn.broken=false;clock[0]+=60_000;a.night.changed();until("recovered") {has("today:game:11")}
        espn.broken=true
        view("today:game:11").requestFocus();until("box failure") {has("today:panel:retry")}
    }

    @Test fun anEmptyNightIsSaidAndTheEarlierOneIsNamed()=withActivity {
        val clock=longArrayOf(paris("2026-12-05T09:00+01:00").toEpochMilli())
        val espn=live(clock)
        espn.reply={key->if(key.endsWith("20261204")) """{"events":[]}""".toByteArray() else board(Triple("7","2026-12-04T00:00Z","post"))}
        a.prefs.edit().putBoolean("nba_network",true).apply()
        a.go("today",true,"nav:today");until("empty") {has("night:earlier")}
        assertTrue(texts(a.ui).contains("Aucun match NBA cette nuit."));assertTrue(tags("today:game:").isEmpty());snap("v90-night-empty")
        view("night:earlier").performClick();until("earlier night") {has("today:game:7")}
        assertEquals("Nuit précédente · Nuit du 3 au 4 décembre",(view("night:title") as TextView).text.toString())
        assertTrue(has("night:latest"))
    }
}

private fun save(bitmap:Bitmap,name:String) {
    val dir=File("build/reports/nova-views").apply {mkdirs()}
    File(dir,"$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
}
