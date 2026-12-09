package dev.plume

import android.os.Looper
import android.view.KeyEvent
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class NovaSevenTest {
    @Test fun onlyConfirmedProgrammeMarksLiveAcrossParisClockBoundaries(){
        for(day in listOf("2026-03-29","2026-10-25","2026-12-02").map(LocalDate::parse)){
            fun at(h:Int,m:Int)=day.atTime(h,m).atZone(extraZone).toInstant().toEpochMilli()
            val show=TvShow(extraGuideChannel.id,"NBA Extra",at(12,45),at(13,30))
            val guide=listOf(show)
            assertNull(extraOnAir(guide,at(12,44)))
            assertEquals(at(12,45),extraNextChange(guide,at(12,44)))
            assertEquals(show,extraOnAir(guide,at(12,45)))
            assertEquals(show,extraOnAir(guide,at(13,29)))
            assertNull(extraOnAir(guide,at(13,30)))
            assertNull(extraOnAir(emptyList(),at(13,0)))
            assertNull(extraOnAir(listOf(show.copy(title="Basket-ball")),at(13,0)))
            val late=show.copy(start=at(14,15),end=at(15,0))
            assertEquals(late,extraOnAir(listOf(late),at(14,20)))
        }
    }
    @Test fun latestPublishedEpisodeUsesOfficialPageAndRejectsFutureAndUnrelatedLinks(){
        val today=LocalDate.of(2026,12,2)
        val url="https://www.canalplus.com/sport/nba-extra/h/123_50009"
        val html="""<script type="application/ld+json">{"@type":"TVSeries","episode":[
           {"@type":"TVEpisode","datePublished":"2026-11-30","url":"$url"},
           {"@type":"TVEpisode","datePublished":"2026-12-03","url":"$url"}]}</script>"""
        assertEquals(ExtraReplay(today.minusDays(2),url),extraReplays(html,today))
        assertEquals(ExtraReplay(today.minusDays(2),null),extraReplays(html.replace(url,"https://other.invalid/private"),today))
        assertEquals(ExtraReplay(today,null),extraReplays(html+"<h3>Emission du 02 déc. 2026</h3>",today))
        assertNull(extraReplays("<h1>NBA Extra</h1>",today))
    }
    @Test fun theLiveProgrammeOpensTheGridOfLiveChannelsAndOtherwiseTheLatestEdition(){
        val edition="https://www.canalplus.com/sport/nba-extra/h/123_50009"
        assertEquals(EXTRA_LIVE,extraTarget(true,edition));assertEquals(EXTRA_LIVE,extraTarget(true,null))
        assertEquals(edition,extraTarget(false,edition));assertEquals(EXTRA_PAGE,extraTarget(false,null))
        assertTrue("CANAL+ pins the host the same way as the other links",official(EXTRA_LIVE,NbaService.BEIN.hosts))
    }
    @Test fun explicitPadEntrySurvivesNavigationAndStillUsesTheCentralResolver(){
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get();val main=shadowOf(Looper.getMainLooper());main.idle()
            a.prefs.edit().putString("zap_key","pad").apply()
            fun key(k:Int){for(action in listOf(0,1))assertTrue(a.remote.key(KeyEvent(action,k)))}
            key(KeyEvent.KEYCODE_TV_NUMBER_ENTRY);assertEquals("tv:pad",a.page)
            fun press(d:String)=a.ui.findViewWithTag<View>("digit:"+d).performClick()
            press("2");main.idleFor(Duration.ofSeconds(6));assertEquals("2",a.live.pending);assertNull(a.live.attempt)
            press("1");assertEquals("21",a.live.pending);assertNull(a.live.attempt)
            press("OK");assertEquals("lequipe",a.live.attempt?.id)
            a.dialog?.dismiss();a.go("tv:pad");press("1");press("⌫");assertEquals("",a.live.pending)
            key(KeyEvent.KEYCODE_GUIDE);assertEquals("tv:guide",a.page)
            assertFalse(a.remote.key(KeyEvent(0,KeyEvent.KEYCODE_UNKNOWN)))
        } finally {ctrl.pause().stop().destroy()}
    }
    @Test fun carouselHasRealContinuationAndShortcutIsIndependentOfPublication(){
        for(n in 3..6){
            val w=carouselCardWidth(1768,n,20,n+4)
            val peek=1768-n*(w+20)
            assertTrue(peek in (w*.15).toInt()..(w*.3).toInt())
            assertTrue(carouselCardWidth(1768,n,20,n)>w)
        }
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try{
            val a=ctrl.get();shadowOf(Looper.getMainLooper()).idle()
            val row=NovaProgram("test.publisher","a","A",NovaProgram.Source.WATCH_NEXT)
            a.prefs.edit().putBoolean("nba_extra",true).apply()
            val data=listOf(row,row.copy(pkg="com.canal.android.canal",title="NBA Extra"))
            val home=a.homeItems(data)
            assertEquals(listOf(NovaProgram.Source.SHORTCUT,NovaProgram.Source.WATCH_NEXT),home.map {it.source})
            assertNull(home.first().archiveKey);assertNull(home.first().progress)
            assertEquals(2,data.size);assertFalse(a.history.enabled)
            a.prefs.edit().putBoolean("nba_extra",false).apply();assertEquals(data,a.homeItems(data))
        }finally{ctrl.pause().stop().destroy()}
    }
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun navigationSeparatesSelectionAndFocusAndInterruptsInBothDirections(){
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try{
            val a=ctrl.get();shadowOf(Looper.getMainLooper()).idle()
            val old=a.ui.findViewWithTag<View>("nav:home")
            val other=a.ui.findViewWithTag<View>("nav:tv")
            assertTrue(old.isSelected);assertTrue(other.requestFocus());assertFalse(other.isSelected)
            fun tab(key:String){
                a.go(key,true);assertTrue(a.ui.findViewWithTag<View>("nav:"+key).isSelected)
                assertEquals(0f,a.ui.findViewWithTag<View>("nav-pill").translationX)
            }
            fun frame(name:String) {
                val root=a.window.decorView
                val bitmap=android.graphics.Bitmap.createBitmap(root.width,root.height,android.graphics.Bitmap.Config.ARGB_8888)
                root.draw(android.graphics.Canvas(bitmap))
                val dir=java.io.File("build/reports/nova-views").apply {mkdirs()}
                java.io.File(dir,"v70-motion-"+name+".png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
                bitmap.recycle()
            }
            frame("00-home");tab("nba")
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(85))
            frame("01-incoming")
            assertTrue(a.ui.body.translationX>=0f)
            tab("tv");shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(85));frame("02-return");assertTrue(a.ui.body.translationX<=0f)
            tab("settings");tab("home");shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
            assertEquals(1f,a.ui.body.alpha);assertEquals(0f,a.ui.body.translationX);assertTrue(a.ui.hasFocus());frame("03-settled")
        }finally{ctrl.pause().stop().destroy()}
    }
}
