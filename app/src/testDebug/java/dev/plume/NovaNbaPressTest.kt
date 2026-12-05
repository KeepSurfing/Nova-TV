package dev.plume

import android.content.Intent
import android.content.pm.*
import android.net.Uri
import android.view.KeyEvent
import android.view.View
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Instant

/** Down from the menu enters the games; a short press opens an application and a held press opens the sheet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class NovaNbaPressTest {
    private val live=NbaGame("501",Instant.parse("2026-11-29T21:00:00Z"),NbaTeam("2","Boston Celtics","BOS"),NbaTeam("24","San Antonio Spurs","SA"),GameState.LIVE)
    private val other=NbaGame("502",Instant.parse("2026-11-29T23:00:00Z"),NbaTeam("9","Golden State Warriors","GS"),NbaTeam("13","Los Angeles Lakers","LAL"),GameState.UPCOMING)

    private fun idle()=shadowOf(android.os.Looper.getMainLooper()).idle()

    private fun run(body:(NovaHomeActivity)->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java,Intent().putExtra("nova_scenario","real")).setup().visible()
        val a=ctrl.get()
        try {
            ctrl.windowFocusChanged(true)
            fun layout() {
                val decor=a.window.decorView
                decor.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY))
                decor.layout(0,0,1920,1080);idle()
            }
            layout()
            val deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
            while(!a.loaded && System.nanoTime()<deadline) {idle();Thread.sleep(10)}
            assertTrue(a.loaded)
            a.go("nba");a.nba.stop();layout()
            body(a)
        } finally {ctrl.pause().stop().destroy()}
    }

    private fun NovaHomeActivity.board(vararg games:NbaGame,stale:Boolean=false) {
        nba.emit(NbaBoard(games.toList(),System.currentTimeMillis(),stale))
        val decor=window.decorView
        decor.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY))
        decor.layout(0,0,1920,1080);idle()
    }
    private fun NovaHomeActivity.view(tag:String)=ui.findViewWithTag<View>(tag)!!
    private fun NovaHomeActivity.focused()=window.decorView.findFocus()?.tag as? String
    private fun NovaHomeActivity.down() {
        dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_DOWN))
        dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_DOWN));idle()
    }
    private fun NovaHomeActivity.up() { assertTrue(window.decorView.findFocus().focusSearch(View.FOCUS_UP).requestFocus());idle() }

    private fun NovaHomeActivity.install(pkg:String,vararg views:Uri) {
        val pm=shadowOf(packageManager)
        val app=ApplicationInfo().apply { packageName=pkg;enabled=true }
        val act=ActivityInfo().apply { packageName=pkg;name=pkg+".Main";exported=true;enabled=true;applicationInfo=app }
        pm.installPackage(PackageInfo().apply { packageName=pkg;applicationInfo=app;activities=arrayOf(act) })
        val info=ResolveInfo().apply { activityInfo=act }
        pm.addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg),info)
        for(uri in views) pm.addResolveInfoForIntent(Intent(Intent.ACTION_VIEW,uri).setPackage(pkg),info)
    }
    private fun NovaHomeActivity.started()=shadowOf(this).nextStartedActivity
    private fun noSheet() { assertFalse(ShadowDialog.getLatestDialog()?.isShowing==true) }

    @Test fun downFromTheMenuEntersTheFirstGameAndUpPassesThroughTheOptions()=run { a->
        a.board(live,other)
        a.view("nav:nba").requestFocus();idle()
        a.down();assertEquals("game:501",a.focused())
        a.up();assertTrue(a.focused(),a.focused()!!.startsWith("nba:filter:"))
        a.up();assertTrue(a.focused(),a.focused()!!.startsWith("nba:date:") || a.focused()=="nba:prev")
        a.up();assertEquals("nba:options",a.focused())
        a.up();assertEquals("nav:nba",a.focused())
        // An option used before is not where the menu goes back to.
        a.down();assertEquals("game:501",a.focused())
        a.view("game:502").requestFocus();idle()
        a.view("nav:nba").requestFocus();idle()
        a.down();assertEquals("game:501",a.focused())
    }

    @Test fun withoutAGameDownStillReachesTheOptions()=run { a->
        a.board()
        a.view("nav:nba").requestFocus();idle()
        a.down();assertEquals("nba:options",a.focused())
    }

    @Test fun aShortPressOpensTheApplicationForEveryStateAndAHeldPressTheSheet()=run { a->
        a.install(NbaService.NBA.pkg)
        for(game in listOf(live,other,live.copy(state=GameState.FINAL),live.copy(state=GameState.CANCELLED))) {
            a.board(game);a.view("game:501".takeIf { game.id=="501" } ?: "game:502").performClick();idle()
            assertEquals(game.state.name,NbaService.NBA.pkg,a.started()?.let { it.`package` ?: it.component?.packageName })
            noSheet()
        }
        a.board(live.copy(state=GameState.FINAL))
        assertTrue(a.view("game:501").contentDescription.toString().contains("League Pass"))
        a.view("game:501").performLongClick();idle()
        assertTrue(ShadowDialog.getLatestDialog().isShowing);assertNull(a.started())
    }

    @Test fun aListedGameOpensItsLinkAndCachedScoresStillOpenTheApplication()=run { a->
        val match=Uri.parse("https://www.canalplus.com/sport/fixture")
        val replay=Uri.parse("https://www.canalplus.com/sport/replay")
        a.install(NbaService.BEIN.pkg,match,replay)
        val entry=JSONObject().put("region","FR").put("competition","NBA").put("away",live.away.id).put("home",live.home.id)
            .put("start",live.start.toString()).put("service","BEIN").put("event",match.toString()).put("replay",replay.toString()).put("source",match.toString())
        a.prefs.edit().putString("nba_mappings",JSONArray().put(entry).toString()).apply()
        a.board(live);a.view("game:501").performClick();idle()
        assertEquals(match,a.started()?.data);noSheet()
        a.board(live.copy(state=GameState.FINAL));a.view("game:501").performClick();idle()
        assertEquals(replay,a.started()?.data);noSheet()
        a.board(live,stale=true);a.view("game:501").performClick();idle()
        val app=a.started()!!
        assertNull("A cached state opens the application, not the match",app.data)
        assertEquals(NbaService.BEIN.pkg,app.`package` ?: app.component?.packageName);noSheet()
    }
}
