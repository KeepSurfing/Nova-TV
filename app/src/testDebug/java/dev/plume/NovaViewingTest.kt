package dev.plume

import android.content.Intent
import android.content.pm.*
import android.net.Uri
import android.view.View
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class NovaViewingTest {
    private val game=NbaGame("123",Instant.parse("2026-11-29T21:00:00Z"),NbaTeam("2","Boston Celtics","BOS"),NbaTeam("24","San Antonio Spurs","SA"),GameState.LIVE)
    @Test fun nationalPrimePackageExcludesRegionalCarriersPlayoffsAndChannelSubscriptions() {
        val event=JSONObject("""{"season":{"year":2027,"type":2,"slug":"regular-season"}}""")
        val raw="""{"geoBroadcasts":[{"region":"us","market":{"type":"National"},"type":{"shortName":"Streaming"},"media":{"shortName":"Prime Video"}}]}"""
        assertTrue(globalPrimeListing(event,JSONObject(raw)))
        for(invalid in listOf(raw.replace("National","Away"),raw.replace("Prime Video","NBA League Pass on Prime"),raw.replace("us","ca")))
            assertFalse(globalPrimeListing(event,JSONObject(invalid)))
        assertFalse(globalPrimeListing(JSONObject(event.toString().replace("regular-season","post-season")),JSONObject(raw)))
        val prime=primeOffer(game.copy(primeGlobal=true))!!
        assertEquals(AccessKind.PRIME_INCLUDED,prime.access);assertEquals(Evidence.GLOBAL_PACKAGE,prime.evidence)
        val pass=passAlternative(game)!!
        assertEquals(Evidence.REGIONAL_RULE,pass.evidence);assertEquals(AccessKind.EXTRA_SUBSCRIPTION,pass.access)
        assertNull(passAlternative(game,"US"));assertNull(passAlternative(game.copy(state=GameState.CANCELLED)))
        val bein=Broadcast(NbaService.BEIN,"beIN SPORTS 1","source")
        assertEquals(bein,liveChoice(listOf(bein),null));assertNull(liveChoice(listOf(prime,bein),null))
        assertEquals(prime,liveChoice(listOf(bein,prime),"PRIME"));assertEquals(pass,liveChoice(listOf(pass),null))
        val season="""{"format":"nova-prime-fr-v1","region":"FR","seasonEnd":2027,"checked":"2026-11-01T00:00:00Z","validUntil":"2026-12-01T00:00:00Z","events":[{"region":"FR","competition":"NBA","away":"2","home":"24","start":"2026-11-29T21:00:00Z","service":"PRIME","source":"https://www.primevideo.com/detail/example"}]}"""
        assertEquals(AccessKind.UNSPECIFIED,parsePrimeSeason(season).offers(game,game.start).single().access)
        assertTrue(parsePrimeSeason(season).offers(game,game.start.plusSeconds(200000)).isEmpty())
        assertEquals(AccessKind.EXTRA_SUBSCRIPTION,parsePrimeSeason(season.replace("\"PRIME\"","\"PASS\"")).offers(game,game.start).single().access)
    }

    @Test fun directMatchActionsUseTheResolvedEventAndKeepDetailsAndStoreUserInitiated() {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java,Intent().putExtra("nova_scenario","real")).setup()
        val a=ctrl.get()
        try {
            val decor=a.window.decorView
            decor.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY))
            decor.layout(0,0,1920,1080);shadowOf(android.os.Looper.getMainLooper()).idle()
            val deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
            while(!a.loaded && System.nanoTime()<deadline) {shadowOf(android.os.Looper.getMainLooper()).idle();Thread.sleep(10)}
            assertTrue(a.loaded)
            a.go("nba");a.nba.stop()
            val uri=Uri.parse("https://www.canalplus.com/sport/fixture")
            val pkg=NbaService.BEIN.pkg;val pm=shadowOf(a.packageManager)
            val app=ApplicationInfo().apply { packageName=pkg;enabled=true }
            val act=ActivityInfo().apply { packageName=pkg;name=pkg+".Main";exported=true;enabled=true;applicationInfo=app }
            pm.installPackage(PackageInfo().apply { packageName=pkg;applicationInfo=app;activities=arrayOf(act) })
            pm.addResolveInfoForIntent(Intent(Intent.ACTION_VIEW,uri).setPackage(pkg),ResolveInfo().apply { activityInfo=act })
            val entry=JSONObject().apply {
                put("region","FR");put("competition","NBA");put("away",game.away.id);put("home",game.home.id)
                put("start",game.start.toString());put("service","BEIN");put("event",uri.toString());put("source",uri.toString())
            }
            fun mapping(enabled:Boolean) { a.prefs.edit().putString("nba_mappings",if(enabled) org.json.JSONArray().put(entry).toString() else "[]").apply() }
            fun tile(match:NbaGame):View {
                a.nba.emit(NbaBoard(listOf(match),System.currentTimeMillis()))
                return a.ui.findViewWithTag("game:"+match.id)
            }
            fun dialog()=org.robolectric.shadows.ShadowDialog.getLatestDialog()
            fun next()=shadowOf(a).nextStartedActivity
            mapping(true)
            val liveTile=tile(game)
            fun center(view:View,action:Int,repeat:Int=0,flags:Int=0) {
                val now=android.os.SystemClock.uptimeMillis()
                val key=android.view.KeyEvent(now,now,action,android.view.KeyEvent.KEYCODE_DPAD_CENTER,repeat,0,-1,0,flags)
                assertTrue(view.dispatchKeyEvent(key))
            }
            decor.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY))
            decor.layout(0,0,1920,1080)
            assertTrue(liveTile.requestFocus());assertTrue(liveTile.isAttachedToWindow)
            center(liveTile,android.view.KeyEvent.ACTION_DOWN)
            center(liveTile,android.view.KeyEvent.ACTION_DOWN,1)
            assertNull(next())
            center(liveTile,android.view.KeyEvent.ACTION_UP)
            assertEquals(uri,next()?.data);assertNull(next())
            val cancelledTile=tile(game);assertTrue(cancelledTile.requestFocus())
            center(cancelledTile,android.view.KeyEvent.ACTION_DOWN)
            center(cancelledTile,android.view.KeyEvent.ACTION_UP,flags=android.view.KeyEvent.FLAG_CANCELED)
            assertNull(next())
            val longTile=tile(game);assertTrue(longTile.requestFocus())
            center(longTile,android.view.KeyEvent.ACTION_DOWN)
            center(longTile,android.view.KeyEvent.ACTION_DOWN,1,android.view.KeyEvent.FLAG_LONG_PRESS)
            val release=android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,android.view.KeyEvent.KEYCODE_DPAD_CENTER)
            dialog().dispatchKeyEvent(release)
            assertTrue(dialog().isShowing);assertNull(next());dialog().dismiss()
            tile(game.copy(state=GameState.UPCOMING)).performClick();assertEquals(uri,next()?.data);assertNull(next())
            val both=game.copy(primeGlobal=true)
            tile(both).performClick();assertTrue(dialog().isShowing);assertNull(next());dialog().dismiss()
            a.prefs.edit().putString("nba_preferred","BEIN").apply()
            tile(both).performClick();assertEquals(uri,next()?.data)
            mapping(false)
            tile(game).performClick();assertTrue(dialog().isShowing);assertNull(next());dialog().dismiss()
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun publisherLinkKeepsBoundedContentIdentifiersAndRecordsTheActualLaunchPath() {
        val pkg="com.amazon.amazonvideo.livingroom"
        val uri=Uri.parse("https://www.primevideo.com/detail/example?ref=published")
        val raw=Intent(Intent.ACTION_VIEW,uri).putExtra("asin","B012345678").putExtra("untrusted","private").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK).toUri(Intent.URI_INTENT_SCHEME)
        val safe=safeResume(pkg,raw)!!
        assertEquals(uri,safe.data);assertEquals(pkg,safe.`package`);assertEquals(0,safe.flags)
        assertEquals("B012345678",safe.getStringExtra("asin"));assertFalse(safe.hasExtra("untrusted"))
        assertNull(safeResume(pkg,Intent(Intent.ACTION_VIEW,uri).setPackage("other.app").toUri(Intent.URI_INTENT_SCHEME)))
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup();val a=ctrl.get()
        try {
            val pm=shadowOf(a.packageManager)
            val application=ApplicationInfo().apply { packageName=pkg;enabled=true }
            val act=ActivityInfo().apply { packageName=pkg;name=pkg+".Main";exported=true;enabled=true;applicationInfo=application }
            pm.installPackage(PackageInfo().apply { packageName=pkg;applicationInfo=application;activities=arrayOf(act) })
            val info=ResolveInfo().apply { activityInfo=act }
            pm.addResolveInfoForIntent(safe,info)
            pm.addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg),info)
            val p=NovaProgram(pkg,"id","Test",NovaProgram.Source.WATCH_NEXT,resume=raw)
            a.resume(p);val link=a.lastPlayback!!
            assertTrue(link.resolved && link.usedLink && link.launched);assertFalse(link.fallback)
            assertFalse(link.toString().contains("ref=published"));assertFalse(link.toString().contains("B012345678"))
            a.resume(p.copy(resume=null));val generic=a.lastPlayback!!
            assertEquals("missing",generic.reason);assertTrue(generic.fallback);assertFalse(generic.usedLink)
            a.resume(p,true);assertEquals("manual_app",a.lastPlayback!!.reason)
        } finally {ctrl.pause().stop().destroy()}
    }
}
