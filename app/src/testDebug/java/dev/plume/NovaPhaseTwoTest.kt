package dev.plume

import android.content.Context
import android.os.Looper
import android.os.CancellationSignal
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class NovaPhaseTwoTest {
    private val json="""{"events":[{"id":"g","date":"2026-11-28T22:00Z","status":{"period":5,"displayClock":"01:05","type":{"state":"in","name":"STATUS_IN_PROGRESS"}},"competitions":[{"competitors":[{"homeAway":"home","score":"108","team":{"id":"27","displayName":"Washington Wizards","abbreviation":"WSH"}},{"homeAway":"away","score":"110","team":{"id":"19","displayName":"Orlando Magic","abbreviation":"ORL","logo":"https://a.espncdn.com/i/teamlogos/nba/500/orl.png"}}]}]}]}"""
    @Test fun explicitEpisodesAndNewReleasesRankWithoutInventingProgress() {
        val s=NovaProgram("app","1","Series",NovaProgram.Source.WATCH_NEXT,"ep4","series","2","4",duration=100,position=50,engaged=5,continueType=0,mediaType=3)
        val next=s.copy(rowId="2",contentId="ep5",continueType=1,episode="5",engaged=15,position=0)
        val fresh=next.copy(rowId="3",contentId="other",seriesId="other",continueType=2,engaged=50)
        val watchlist=s.copy(contentId="wishlist",continueType=3)
        assertEquals(listOf(s,fresh),rankedPrograms(listOf(next,s,fresh,watchlist,next),emptySet(),100000))
        val season=next.copy(season="3",episode="1")
        assertEquals(listOf(season),rankedPrograms(listOf(s.copy(position=100),season),emptySet(),100000))
        assertNull(season.progress); assertNull(season.minutesLeft)
        assertTrue(rankedPrograms(listOf(s.copy(position=100)),emptySet(),100000).isEmpty())
        assertEquals(listOf(next),rankedPrograms(listOf(s,s.copy(position=100,engaged=10),next),emptySet(),100000))
    }
    @Test fun providerStatusAndPresentationNeverLeakHiddenScores() {
        val g=parseNba(json).single()
        assertEquals("19",g.away.id); assertNull(g.home.logo); assertNotNull(g.away.logo)
        val zone=ZoneId.of("Europe/Paris")
        val live=gameText(g,ScoreOptions(),zone,true)
        assertEquals("110 – 108",live.center); assertTrue(live.clock.contains("OT 1"))
        val protected=gameText(g,ScoreOptions(true,true,true),zone,true)
        assertEquals("Score masqué",protected.center); assertTrue(protected.clock.isEmpty())
        val final=g.copy(state=GameState.FINAL)
        assertFalse(gameText(final,ScoreOptions(),zone,false).status.contains("OT"))
        assertEquals("110 – 108",gameText(final,ScoreOptions(final=true),zone,false).center)
        assertEquals("23:00",gameText(g.copy(state=GameState.UPCOMING),ScoreOptions(),zone,false).center)
        for((name,state) in listOf("STATUS_CANCELED" to GameState.CANCELLED,"STATUS_POSTPONED" to GameState.POSTPONED,"STATUS_SUSPENDED" to GameState.SUSPENDED)) {
            assertEquals(state,parseNba(json.replace("STATUS_IN_PROGRESS",name)).single().state)
        }
        assertTrue(parseNba("""{"events":[]}""").isEmpty())
        assertTrue(runCatching { parseNba("""{"events":[{}]}""") }.isFailure)
        assertNull(parseNba(json.replace("110","null")).single().awayScore)
        assertFalse(allowedLogo("https://a.espncdn.com.bad.example/i/teamlogos/test"))
    }
    @Test fun activityBannerApplicationBannerLogoIconAndFallbackUseAvailableResources() {
        val a=android.content.pm.ActivityInfo().apply {
            banner=1; logo=3; icon=5; applicationInfo=android.content.pm.ApplicationInfo().apply { banner=2; logo=4; icon=6 }
        }
        val expected=listOf(AppArt.BANNER,AppArt.BANNER,AppArt.LOGO,AppArt.LOGO,AppArt.ICON,AppArt.ICON)
        expected.forEachIndexed { i,kind ->
            val calls=mutableListOf<Int>()
            val resolved=resolveAppArt(a) { id -> calls+=id; if(id==i+1) android.graphics.drawable.ColorDrawable(id) else null }
            assertEquals(kind,resolved?.second); assertEquals((1..i+1).toList(),calls)
        }
        assertNull(resolveAppArt(a) { null })
    }
    @Test fun parisCivilDatesAndNightSpanDstBoundaries() {
        val z=ZoneId.of("Europe/Paris")
        for(day in listOf(LocalDate.of(2026,3,29),LocalDate.of(2026,10,25))) {
            val early=day.atTime(6,59).atZone(z).toInstant()
            assertEquals(day,nbaDay(early,z,false)); assertEquals(day.minusDays(1),nbaDay(early,z,true))
            assertTrue(early.atZone(ZoneId.of("America/New_York")).toLocalDate() in espnDates(day.minusDays(1),z,true))
            assertEquals(day,nbaDay(day.atTime(8,0).atZone(z).toInstant(),z,true))
        }
    }
    @Test fun frenchBroadcastRequiresRegionPairAndTimeAndConstrainsLinks() {
        val g=parseNba(json).single().copy(id="401910046")
        val matched=publishedFrenchSlots.filter { it.matches(g) }; assertEquals(2,matched.size)
        val b=matched.single { it.broadcast.service==NbaService.PASS }
        assertFalse(b.matches(g.copy(start=g.start.plusSeconds(3600))))
        assertFalse(b.matches(g.copy(home=g.away)))
        assertEquals(1,b.broadcast.links(GameState.LIVE).size); assertTrue(b.broadcast.links(GameState.FINAL).isEmpty())
        val row="""[{"region":"FR","competition":"NBA","away":"19","home":"27","start":"2026-11-28T22:00:00Z","service":"BEIN","source":"https://www.beinsports.com/fr-fr/tv-guide","liveChannel":"https://www.canalplus.com/test"}]"""
        assertTrue(broadcastSlots(row).single().matches(g))
        assertTrue(runCatching { broadcastSlots(row.replace("FR","US")) }.isFailure)
        assertTrue(runCatching { broadcastSlots(row.replace("www.canalplus.com","bad.example")) }.isFailure)
        assertEquals(120000L,retryDelay("120",0))
        assertEquals(25000L,nbaInterval(listOf(g),g.start,g.start.atZone(ZoneOffset.UTC).toLocalDate(),ZoneOffset.UTC))
    }
    @Test fun offlineStoreAndCancelledNetworkDoNotUpdateAnotherDate() {
        val act=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        val a=act.get()
        a.prefs.edit().putBoolean("demo",false).putBoolean("nba_network",true).commit()
        val entered=CountDownLatch(1); val ended=CountDownLatch(1)
        val cache=SportsFile(json.toByteArray(),1L)
        val source=object: SportsSource {
            override fun read(key: String)=cache
            override fun fetch(key: String,old: SportsFile?,signal: CancellationSignal,validate: (ByteArray)->Unit): SportsFile {
                entered.countDown()
                try { while(!signal.isCanceled) Thread.sleep(10) } finally { ended.countDown() }
                signal.throwIfCanceled(); return cache
            }
        }
        val controller=NovaNbaController(a,source) { true }
        try {
            controller.day=LocalDate.of(2026,11,28); controller.enter()
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(controller.board.stale); assertEquals("g",controller.board.games.single().id)
            controller.stop(); assertTrue(ended.await(2,TimeUnit.SECONDS))
        } finally { controller.close(); act.pause().stop().destroy(); a.prefs.edit().clear().commit() }
    }
}

private val publishedFrenchSlots by lazy {
    val source="https://www.aboutamazon.fr/actualites/divertissement/comment-regarder-la-nba-en-france-sur-prime-video-calendrier-2025-26"
    val listing="https://www.primevideo.com/-/fr/detail/0GG0LD2NZ2UGRTQNG4L1H2TJTA?tr=fr"
    listOf(BroadcastSlot("401809816","15","18",Instant.parse("2025-11-29T00:30:00Z"),Broadcast(NbaService.PRIME,null,source)),
        BroadcastSlot("401809820","6","13",Instant.parse("2025-11-29T03:00:00Z"),Broadcast(NbaService.PRIME,null,source)),
        BroadcastSlot("401910046","19","27",Instant.parse("2026-11-28T22:00:00Z"),Broadcast(NbaService.BEIN,"beIN SPORTS 1",
            "https://tv-programme.com/basket-ball-nba-sport/washington-wizards-orlando-magic-e1178474",section="https://www.canalplus.com/sport/")),
        BroadcastSlot("401910046","19","27",Instant.parse("2026-11-28T22:00:00Z"),Broadcast(NbaService.PASS,null,listing,
            event="https://www.primevideo.com/-/fr/detail/0NDXETFQPGO0JCTQGZBZ9DOJ2S")))
}
