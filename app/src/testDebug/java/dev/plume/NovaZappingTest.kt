package dev.plume

import android.content.Context
import android.content.Intent
import android.content.pm.*
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** NOVA Zapping in the activity: opening over a page, moving, opening a channel and coming back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class NovaZappingTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private val prefs get()=app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE)
    private fun settle(ms:Long=100)=shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private fun run(real:Boolean=false,reduced:Boolean=true,setup:android.content.SharedPreferences.Editor.()->Unit={},
            block:(ActivityController<NovaHomeActivity>,NovaHomeActivity)->Unit) {
        prefs.edit().clear().putBoolean("reduced",reduced).apply(setup).commit()
        ShadowDialog.reset()
        val intent=Intent(app,NovaHomeActivity::class.java)
        if(real) intent.putExtra("nova_scenario","real")
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java,intent).setup().visible()
        try {
            val a=ctrl.get();ctrl.windowFocusChanged(true)
            val end=System.nanoTime()+10_000_000_000L
            while(!a.loaded && System.nanoTime()<end) {settle(20);Thread.sleep(10)}
            assertTrue(a.loaded);settle(400)
            block(ctrl,a)
        } finally { ctrl.pause().stop().destroy() }
    }

    private fun NovaHomeActivity.send(action:Int,code:Int,down:Long,repeat:Int=0)=
        dispatchKeyEvent(KeyEvent(down,SystemClock.uptimeMillis(),action,code,repeat))
    private fun NovaHomeActivity.press(code:Int,times:Int=1) {
        repeat(times) {
            val down=SystemClock.uptimeMillis()
            send(KeyEvent.ACTION_DOWN,code,down);send(KeyEvent.ACTION_UP,code,down);settle(20)
        }
    }
    private fun NovaHomeActivity.right(times:Int=1)=press(KeyEvent.KEYCODE_DPAD_RIGHT,times)
    private fun NovaHomeActivity.left(times:Int=1)=press(KeyEvent.KEYCODE_DPAD_LEFT,times)
    private fun NovaHomeActivity.ok()=press(KeyEvent.KEYCODE_DPAD_CENTER)
    private fun NovaHomeActivity.back()=press(KeyEvent.KEYCODE_BACK)
    private fun NovaHomeActivity.number()=press(KeyEvent.KEYCODE_TV_NUMBER_ENTRY)
    private val NovaHomeActivity.channel get()=zapping.selected?.id
    private fun NovaHomeActivity.focused()=window.decorView.findFocus()?.tag as? String
    private fun NovaHomeActivity.words(tag:String)=(zapping.view!!.findViewWithTag<View>(tag) as TextView).text.toString()
    private fun NovaHomeActivity.install(pkg:String) {
        val pm=shadowOf(packageManager)
        val info=ApplicationInfo().apply { packageName=pkg;enabled=true }
        val act=ActivityInfo().apply { packageName=pkg;name="$pkg.Main";exported=true;enabled=true;applicationInfo=info }
        pm.installPackage(PackageInfo().apply { packageName=pkg;applicationInfo=info;activities=arrayOf(act) })
        pm.addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg),
            ResolveInfo().apply { activityInfo=act })
    }
    private fun NovaHomeActivity.started()=shadowOf(this).nextStartedActivity
    private fun book(count:Int,hidden:Set<Int> =emptySet()):String {
        val defaults=defaultChannels.map {it.copy(enabled=it.number<=count && it.number !in hidden)}
        val extra=(27..count).map {LiveChannel("user-x$it",it+90,"Locale $it",listOf("app:fr.fixture.tv"),it !in hidden,guideId="")}
        return ChannelBook.encode(defaults+extra)
    }

    @Test fun theRowIsBuiltAheadAndShownByTheKey()=run { ctrl,a->
        settle(zapPrepareMs+200)
        val ahead=a.zapping.prepared
        assertNotNull("built while nothing happens",ahead)
        assertNull("outside the window",ahead!!.parent)
        a.number()
        assertSame("the key shows the row already built",ahead,a.zapping.view)
        assertNull(a.zapping.prepared)
        a.back();settle(zapPrepareMs+600)
        val next=a.zapping.prepared
        assertNotNull(next);assertNotSame(ahead,next)
        a.prefs.edit().putString("zap_info","compact").commit()
        assertNull("a changed setting drops the row built before it",a.zapping.prepared)
        settle(zapPrepareMs+200);assertNotNull(a.zapping.prepared)
        ctrl.pause();settle(zapPrepareMs+600)
        assertNull("nothing is kept once NOVA leaves the screen",a.zapping.prepared)
        ctrl.resume();settle(zapPrepareMs+600)
        assertNotNull(a.zapping.prepared)
    }

    @Test fun theNumberKeyOpensTheRowOverThePageAndBackGivesItBack()=run { _,a->
        a.ui.findViewWithTag<View>("dock:"+a.favoriteApps()[1].pkg).requestFocus();settle(400)
        val focus=a.focused();val page=a.ui
        a.number()
        assertTrue(a.zapping.open);assertEquals(ZapState.OPEN,a.zapping.state);assertEquals("home",a.page);assertSame(page,a.ui)
        assertEquals("tf1",a.channel);assertEquals(focus,a.focused())
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,a.ui.importantForAccessibility)
        assertTrue(a.words("zap:name"),a.words("zap:name").startsWith("1"))
        a.right(3);a.left();assertEquals("france3",a.channel);assertEquals("the page behind keeps its focus",focus,a.focused())
        a.back()
        assertEquals(ZapState.CLOSED,a.zapping.state);assertNull(a.zapping.view);assertEquals("home",a.page);assertEquals(focus,a.focused())
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO,a.ui.importantForAccessibility)
        assertNull("nothing was opened",a.started());assertFalse(a.prefs.contains("tv_requested"))
        assertEquals("france3",a.prefs.getString("zap_selected",null))
    }

    @Test fun thePageBehindIsHeldAsOneImageOnlyWhileTheRowIsThere() {
        run { ctrl,a->
            val page=a.ui
            assertEquals(View.LAYER_TYPE_NONE,page.layerType)
            a.number();assertEquals(View.LAYER_TYPE_HARDWARE,page.layerType)
            a.back();assertEquals(View.LAYER_TYPE_NONE,page.layerType)
            a.number();a.number();assertEquals("tv:pad",a.page);assertEquals("the keypad takes the row's place",View.LAYER_TYPE_NONE,page.layerType)
            a.closeKeypad();settle(400);assertTrue(a.zapping.open);val back=a.ui;assertEquals(View.LAYER_TYPE_HARDWARE,back.layerType)
            a.go("tv");settle(500);assertEquals(View.LAYER_TYPE_NONE,back.layerType)
            val tv=a.ui
            a.number();ctrl.pause();assertEquals(View.LAYER_TYPE_NONE,tv.layerType);ctrl.resume();settle(500)
            val shown=a.ui
            a.number();a.ok();assertNull(a.zapping.view);assertEquals(View.LAYER_TYPE_NONE,shown.layerType)
        }
        run(reduced=false) { _,a->
            val page=a.ui
            a.number();settle(600);a.zapping.close()
            assertEquals("kept while the row fades away",View.LAYER_TYPE_HARDWARE,page.layerType)
            settle(600);assertNull(a.zapping.view);assertEquals(View.LAYER_TYPE_NONE,page.layerType)
        }
    }

    @Test fun everyPageOpensTheRowAndKeepsItsState()=run { _,a->
        for(page in listOf("home","tv","tv:guide","nba","today","apps","settings","settings:zapping","tv:remote","diag:hardware")) {
            a.go(page);settle(700)
            val focus=a.focused();val shown=a.ui
            a.number();assertTrue(page,a.zapping.open);assertEquals(page,a.page);assertNull(a.dialog)
            a.press(KeyEvent.KEYCODE_DPAD_DOWN);a.press(KeyEvent.KEYCODE_DPAD_UP);a.right()
            assertEquals(page,a.page);assertEquals(page,focus,a.focused())
            a.back();assertNull(page,a.zapping.view);assertEquals(page,a.page);assertSame(page,shown,a.ui);assertEquals(page,focus,a.focused())
        }
    }

    @Test fun oneAndFivePlacesAndTheOptionalCircle()=run { _,a->
        a.number()
        a.left();assertEquals("tf1",a.channel);assertEquals("Première chaîne",a.words("zap:edge"))
        a.press(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals("m6",a.channel)
        a.press(KeyEvent.KEYCODE_DPAD_UP);assertEquals("tf1",a.channel)
        a.press(KeyEvent.KEYCODE_DPAD_DOWN,6);assertEquals("parispremiere",a.channel)
        a.right();assertEquals("parispremiere",a.channel);assertEquals("Dernière chaîne",a.words("zap:edge"))
        a.zapping.dismiss()
        a.prefs.edit().putBoolean("zap_wrap",true).apply();a.number()
        assertEquals("parispremiere",a.channel);a.right();assertEquals("tf1",a.channel)
        a.left();assertEquals("parispremiere",a.channel);a.press(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals("france5",a.channel)
        a.press(KeyEvent.KEYCODE_DPAD_UP);assertEquals("parispremiere",a.channel)
        a.zapping.dismiss()
        a.prefs.edit().putBoolean("zap_jump",false).apply();a.number()
        a.press(KeyEvent.KEYCODE_DPAD_UP);assertEquals("parispremiere",a.channel);assertTrue(a.zapping.open)
    }

    @Test fun aHeldDirectionAcceleratesAndStopsAtTheRelease()=run { _,a->
        a.number()
        val code=KeyEvent.KEYCODE_DPAD_RIGHT
        val down=SystemClock.uptimeMillis()
        a.send(KeyEvent.ACTION_DOWN,code,down);assertEquals("france2",a.channel)
        settle(400)
        for(n in 1..28) {a.send(KeyEvent.ACTION_DOWN,code,down,n);settle(50)}
        val reached=zapChannels(a.live.channels).indexOfFirst {it.id==a.channel}
        assertTrue("moved $reached places",reached in 8..16);assertEquals(ZapState.FAST_SCROLLING,a.zapping.state)
        assertTrue(a.words("zap:name"),a.words("zap:name").startsWith((reached+1).toString()))
        a.send(KeyEvent.ACTION_UP,code,down);assertEquals(ZapState.OPEN,a.zapping.state)
        val stopped=a.channel;settle(3_000);assertEquals(stopped,a.channel)
        assertNull(a.started())
    }

    @Test fun theRowStartsOnTheLastOpenedThenTheLastChosenChannel() {
        run(setup={putString("tv_opened","lequipe")}) { ctrl,a->
            a.number();assertEquals("lequipe",a.channel)
            val view=a.zapping.view!!
            val card=view.card(view.position)!!
            assertEquals("placed before the first frame",(ZapRow.left+ZapRow.anchor*ZapRow.pitch)*a.ui.unit,card.translationX,1f)
            a.right();a.back()
            a.number();assertEquals("the last opened channel comes first","lequipe",a.channel);a.back()
            a.prefs.edit().remove("tv_opened").putString("zap_selected","arte").apply()
            ctrl.recreate();settle(500)
            val next=ctrl.get();next.number();assertEquals("arte",next.channel);next.back()
            next.prefs.edit().putString("zap_start","first").apply();next.number();assertEquals("tf1",next.channel)
        }
        run(setup={putString("tv_opened","m6").putString("tv_book",ChannelBook.encode(defaultChannels.map {if(it.id=="m6") it.copy(enabled=false) else it}))}) { _,a->
            a.number();assertEquals("tf1",a.channel);assertNull(a.zapping.view!!.findViewWithTag<View>("zap:m6"))
        }
    }

    @Test fun aSecondPressOrAHeldOkOpensTheKeypadAndBackReturns()=run { _,a->
        a.ui.findViewWithTag<View>("nav:home").requestFocus();settle()
        a.number();a.right(3);assertEquals("france4",a.channel)
        val down=SystemClock.uptimeMillis()
        a.send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_TV_NUMBER_ENTRY,down);assertEquals("one press is not two",ZapState.OPEN,a.zapping.state)
        a.send(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_TV_NUMBER_ENTRY,down);settle()
        assertEquals("tv:pad",a.page);assertEquals(ZapState.NUMERIC_KEYPAD,a.zapping.state);assertNull(a.zapping.view)
        a.onBackPressed();settle(400)
        assertEquals("home",a.page);assertTrue(a.zapping.open);assertEquals("france4",a.channel)
        // OK held: the keypad, and its release opens nothing.
        val held=SystemClock.uptimeMillis()
        a.send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER,held);settle(700)
        a.send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER,held,1)
        assertEquals("tv:pad",a.page)
        a.send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER,held,2);a.send(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_CENTER,held);settle()
        assertEquals("",a.live.pending);assertEquals("tv:pad",a.page);assertNull(a.started())
        a.closeKeypad();settle(400);assertTrue(a.zapping.open);assertEquals("france4",a.channel)
        a.back();assertEquals("nav:home",a.focused())
    }

    @Test fun anExternalNumberFromTheKeypadOpensItsChannelWithoutBringingTheRowBack()=run(real=true) { _,a->
        a.install("tv.molotov.app")
        a.number();a.number();assertEquals("tv:pad",a.page)
        for(tag in listOf("digit:2","digit:1","digit:OK")) a.ui.findViewWithTag<View>(tag).performClick()
        settle(400)
        assertEquals("tv.molotov.app",a.started()?.let {it.`package` ?: it.component?.packageName})
        assertEquals("home",a.page);assertEquals(ZapState.CLOSED,a.zapping.state)
        assertEquals("lequipe",a.prefs.getString("tv_opened",null));assertEquals("lequipe",a.prefs.getString("zap_selected",null))
    }

    @Test fun okOpensTheChannelOnceThroughTheExistingResolver()=run(real=true,setup={putString("zap_selected","lequipe")}) { ctrl,a->
        a.install("tv.molotov.app")
        val book=a.prefs.getString("tv_book",null)
        a.number();assertEquals("lequipe",a.channel);a.ok()
        assertEquals("tv.molotov.app",a.started()?.let {it.`package` ?: it.component?.packageName})
        assertNull(a.zapping.view);assertEquals("home",a.page)
        assertEquals("lequipe",a.prefs.getString("tv_requested",null));assertEquals("lequipe",a.prefs.getString("tv_opened",null))
        assertFalse(a.prefs.contains("tv_confirmed"));assertEquals(book,a.prefs.getString("tv_book",null))
        assertEquals("app",a.live.attempt?.strategy);assertTrue(a.live.attempt!!.opened)
        assertTrue("a second OK just after is kept",a.send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER,SystemClock.uptimeMillis()))
        a.ok();assertNull(a.started())
        ctrl.pause();ctrl.resume();settle(500)
        assertNull("coming back does not reopen the row",a.zapping.view)
    }

    @Test fun aChannelThatCannotOpenSaysSoAndOffersTheRowAgain()=run(real=true,setup={putString("zap_selected","arte")}) { _,a->
        a.number();a.ok()
        assertNull(a.zapping.view);assertNull(a.started())
        val dialog=ShadowDialog.getLatestDialog();assertTrue(dialog.isShowing)
        assertEquals("arte",a.prefs.getString("tv_requested",null));assertFalse(a.prefs.contains("tv_opened"))
        val rows=generateSequence(0) {it+1}.map {dialog.window!!.decorView.findViewWithTag<TextView>("menu:$it")}.takeWhile {it!=null}.toList()
        rows.first {it!!.text=="Revenir au Zapping"}!!.performClick();settle(400)
        assertTrue(a.zapping.open);assertEquals("arte",a.channel)
    }

    @Test fun movingNeverOpensOrDownloadsAnything()=run(real=true,setup={putBoolean("tv_epg_fr",true).putBoolean("tv_epg_network",true)}) { _,a->
        a.install("tv.molotov.app")
        a.number();repeat(30) {a.right()};settle(2_000);Thread.sleep(200);settle(2_000)
        assertNull(a.started());assertFalse(a.prefs.contains("tv_requested"))
        assertFalse("the row asks for no guide download",a.prefs.contains("tv_epg_attempt"))
        assertEquals("Programme en cours indisponible",a.words("zap:now"));assertEquals("Programme suivant indisponible",a.words("zap:next"))
    }

    @Test fun listingsFollowTheSelectedChannel()=run { _,a->
        a.number()
        val now=a.live.guideClock.millis()
        repeat(4) {
            a.right()
            val shows=a.live.programmes(a.zapping.selected!!)
            assertEquals(shows.first {now in it.start until it.end}.title,a.words("zap:now"))
            assertEquals(shows.first {it.start>now}.title,a.words("zap:next"))
            assertTrue(a.words("zap:now:time"),a.words("zap:now:time").contains("restante"))
        }
        a.zapping.dismiss();a.prefs.edit().putString("scenario","missing").apply();a.number()
        while(a.zapping.selected!!.number%2!=0) a.right()
        assertEquals("Programme en cours indisponible",a.words("zap:now"));assertEquals("",a.words("zap:now:time"))
        assertEquals(View.GONE,a.zapping.view!!.findViewWithTag<View>("zap:progress").visibility)
    }

    @Test fun aRebuildOfThePageWaitsUntilTheRowCloses()=run { _,a->
        a.go("settings");settle(500)
        val focus=a.focused();val page=a.ui
        a.number();a.draw();assertSame(page,a.ui);assertTrue(a.zapping.open)
        a.back()
        assertNotSame(page,a.ui);assertEquals(focus,a.focused())
    }

    @Test fun navigationAndLeavingNovaRemoveTheRow()=run { ctrl,a->
        a.number();a.go("tv");settle(500);assertNull(a.zapping.view);assertEquals(ZapState.CLOSED,a.zapping.state)
        a.number();ctrl.pause();assertNull(a.zapping.view);ctrl.resume();settle(500);assertNull(a.zapping.view)
        a.number();a.menu("Test","",listOf("OK" to {}));assertNull(a.zapping.view);a.dialog?.dismiss();settle()
        a.number();ctrl.recreate();settle(500)
        assertNull(ctrl.get().zapping.view)
    }

    @Test fun backAndOkDuringTheOpeningAnimationActOnce() {
        run(reduced=false) { _,a->
            a.number();val first=a.zapping.view
            a.number()
            // The second press during the opening goes to the keypad; it never stacks a second row.
            assertEquals("tv:pad",a.page);assertNull(first!!.parent)
        }
        run(reduced=false) { _,a->
            a.number();a.back();settle(600)
            assertEquals(ZapState.CLOSED,a.zapping.state);assertNull(a.zapping.view)
            a.number();a.back();a.number();settle(600)
            assertTrue("reopened while closing",a.zapping.open);assertNotNull(a.zapping.view!!.parent)
            assertEquals(1,(a.zapping.view!!.parent as android.view.ViewGroup).let {host->(0 until host.childCount).count {host.getChildAt(it) is NovaZapView}})
        }
    }

    @Test fun oneChannelNoneAndMoreThanAHundred() {
        run(setup={putString("tv_book",book(1))}) { _,a->
            a.number();assertEquals("tf1",a.channel);a.right();a.press(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals("tf1",a.channel)
        }
        run(setup={putString("tv_book",book(0))}) { _,a->
            a.number();assertTrue(a.zapping.open);assertNull(a.channel);a.right();a.ok()
            assertTrue(a.zapping.open);assertEquals("Aucune chaîne active",a.words("zap:name"));assertNull(a.started())
            a.back();assertNull(a.zapping.view)
        }
        run(setup={putString("tv_book",book(140,setOf(3,30)))}) { _,a->
            a.number();a.press(KeyEvent.KEYCODE_DPAD_DOWN,40);settle(500)
            val view=a.zapping.view!!
            assertEquals(138,view.channels.size);assertEquals("user-x140",a.channel);assertEquals(230,a.zapping.selected!!.number)
            val card=view.card(view.position)!!
            val right=card.translationX+ZapRow.cardWidth*a.ui.unit
            assertTrue("the last card is whole",right<=(ZapRow.left+ZapRow.width)*a.ui.unit+1)
            assertTrue("only the cards near the window exist: "+view.built().size,view.built().size<=12)
            a.press(KeyEvent.KEYCODE_DPAD_UP,40);assertEquals("tf1",a.channel)
            assertEquals(ZapRow.left*a.ui.unit,view.card(0)!!.translationX,1f)
        }
    }

    @Test fun okDuringTheOpeningOpensOneChannel()=run(real=true,reduced=false,setup={putString("zap_selected","lequipe")}) { _,a->
        a.install("tv.molotov.app")
        val down=SystemClock.uptimeMillis()
        a.send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_TV_NUMBER_ENTRY,down);a.send(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_TV_NUMBER_ENTRY,down)
        assertEquals(ZapState.OPENING,a.zapping.state)
        for(n in 0..2) {a.send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER,down+n);a.send(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_CENTER,down+n)}
        assertNotNull(a.started());assertNull(a.started())
    }

    @Test fun aCustomDestinationIsTheOneThatOpens()=run(real=true,setup={
        putString("tv_book",ChannelBook.encode(defaultChannels.map {if(it.id=="tf1") it.copy(number=214,routes=listOf("app:fr.fixture.tv","TF1")) else it}))
        putString("zap_selected","tf1")
    }) { _,a->
        a.install("fr.fixture.tv");a.install("fr.tf1.mytf1")
        val book=a.prefs.getString("tv_book",null)
        a.number();assertEquals("the number moved the channel to the end",a.zapping.view!!.channels.last().id,a.channel);a.ok()
        assertEquals("fr.fixture.tv",a.started()?.let {it.`package` ?: it.component?.packageName})
        assertEquals(book,a.prefs.getString("tv_book",null))
    }

    @Test fun anOldGuideSaysSoAndKeepsTheChannelSelectable()=run(real=true) { _,a->
        a.number();assertEquals("",a.words("zap:notice"))
        a.live.guideState="stale";a.zapping.dataChanged()
        assertEquals("Guide TV non actualisé",a.words("zap:notice"));a.right();assertEquals("france2",a.channel)
    }

    @Test fun theCinematicCardAndTheNbaGameComeBackAsTheyWere()=run { _,a->
        a.go("home");settle(500)
        val card="card:"+a.homeItems()[2].stableKey
        a.ui.findViewWithTag<View>(card).requestFocus();settle(800)
        val lifted=a.ui.chrome.translationY;assertTrue(lifted<0)
        a.number();settle(1_000);a.right(2);a.back();settle(800)
        assertEquals(card,a.focused());assertEquals(lifted,a.ui.chrome.translationY,0f)
        a.go("nba");a.nba.stop();settle(800)
        val team=NbaTeam("2","Boston Celtics","BOS")
        a.nba.emit(NbaBoard(listOf(NbaGame("501",java.time.Instant.parse("2026-11-29T21:00:00Z"),team,NbaTeam("24","San Antonio Spurs","SA"),GameState.UPCOMING),
            NbaGame("502",java.time.Instant.parse("2026-11-29T23:00:00Z"),team,NbaTeam("9","Golden State Warriors","GS"),GameState.UPCOMING)),System.currentTimeMillis(),false))
        settle(300);a.ui.findViewWithTag<View>("game:502").requestFocus();settle()
        a.number();a.press(KeyEvent.KEYCODE_DPAD_DOWN);a.back();settle(300)
        assertEquals("nba",a.page);assertEquals("game:502",a.focused())
    }

    @Test fun channelKeysAndDigitsKeepTheirUsualAction()=run { _,a->
        a.number();a.press(KeyEvent.KEYCODE_CHANNEL_UP);assertNull(a.zapping.view);assertNotNull(a.dialog);a.dialog?.dismiss();settle()
        a.number();a.press(KeyEvent.KEYCODE_2);assertNull(a.zapping.view);assertEquals("2",a.live.pending);a.live.cancelNumber()
        a.number();assertFalse("volume stays with the system",a.send(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_VOLUME_UP,SystemClock.uptimeMillis()))
        assertTrue(a.zapping.open)
    }

    @Test fun theSettingsChooseTheKeypadAndTheStartingChannel()=run { _,a->
        a.go("settings:zapping");settle(500)
        for(tag in listOf("zap_key","zap_start","zap_accel","zap_jump","zap_wrap","zap_info","zap:open")) assertNotNull(tag,a.ui.findViewWithTag<View>(tag))
        a.ui.findViewWithTag<View>("zap_wrap").performClick();settle();assertTrue(a.prefs.getBoolean("zap_wrap",false))
        a.ui.findViewWithTag<View>("zap_key").performClick();settle()
        assertEquals("pad",a.prefs.getString("zap_key",null));assertNull("no dialog",a.dialog)
        a.go("home");settle(500);a.number();assertEquals("tv:pad",a.page);assertNull(a.zapping.view)
    }

    @Test fun clearingRecentChannelsForgetsTheRow()=run { _,a->
        a.number();a.right();a.back()
        assertTrue(a.prefs.contains("zap_selected"));a.live.clearHistory();assertFalse(a.prefs.contains("zap_selected"))
        a.number();assertEquals("tf1",a.channel)
    }
}
