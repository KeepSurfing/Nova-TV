package dev.plume

import android.content.Context
import android.content.Intent
import android.content.pm.*
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.net.InetAddress
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaIntegrationTest {
    private val ctx:Context get()=RuntimeEnvironment.getApplication()

    @Test fun publisherImagesRetryWithIndependentConsentAndSanitizedOutcomes() {
        val bytes=ctx.resources.openRawResource(R.drawable.nova_meridian).use { it.readBytes() }
        val attempts=mutableListOf<String>()
        val started=CountDownLatch(1)
        val delay=CountDownLatch(1)
        val loader=NovaArtwork(ctx) { url ->
            attempts+=url.substringAfterLast('/')
            when {
                url.endsWith("denied") -> throw ArtFailure("HTTP 403")
                url.endsWith("invalid") -> byteArrayOf(1,2,3)
                url.endsWith("slow") -> { started.countDown(); delay.await(5,TimeUnit.SECONDS); bytes }
                else -> bytes
            }
        }
        val p=NovaProgram(ctx.packageName,"7","Published",NovaProgram.Source.WATCH_NEXT,
            thumbnail="https://cdn.example/denied",poster="https://cdn.example/picture")
        fun result(row:NovaProgram,hero:Boolean=false,online:Boolean=true):ArtTrace {
            var done=false
            loader.program(row,hero,online,320) { done=true }
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(8)
            while(!done && System.nanoTime()<end) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
            assertTrue(done)
            return loader.traces.get(row.stableKey+if(hero) "|hero" else "|card")
        }
        try {
            assertEquals("opt_in",result(p,online=false).result); assertTrue(attempts.isEmpty())
            val card=result(p)
            assertEquals("HTTP 403",card.previous); assertEquals("ok",card.result)
            val warm=result(p,true);assertTrue(warm.cache); assertEquals(listOf("denied","picture"),attempts)
            assertEquals("format",result(p.copy(thumbnail=null,poster="https://cdn.example/invalid")).result)
            val resource="android.resource://"+ctx.packageName+"/"+R.drawable.nova_meridian
            assertEquals("ok",result(p.copy(thumbnail=null,poster=resource),online=false).result)
            val local=Uri.parse("content://android.media.tv/test-art")
            shadowOf(ctx.contentResolver).registerInputStreamSupplier(local) { bytes.inputStream() }
            assertEquals("ok",result(p.copy(thumbnail="android.resource://wrong.owner/123",poster=local.toString())).result)
            assertEquals("owner",loader.traces.get(p.stableKey+"|card").previous)
            assertEquals("absent",result(p.copy(thumbnail=null,poster=null)).result)
            var obsolete=false
            val ticket=loader.program(p.copy(thumbnail="https://cdn.example/slow",poster=null),true,true,600) { obsolete=true }
            assertTrue(started.await(2,TimeUnit.SECONDS)); ticket.cancel(); delay.countDown()
            result(p,true); shadowOf(Looper.getMainLooper()).idle(); assertFalse(obsolete)
            loader.clear()
            val disk=result(p)
            assertFalse(disk.cache);assertEquals("disk",disk.via)
            assertEquals(1,attempts.count {it=="picture"})
            val report=java.io.File("build/reports/nova51-art.txt")
            report.parentFile.mkdirs()
            report.writeText(listOf(card,warm,disk).joinToString("\n") { trace->
                "${trace.via} ${trace.original} -> ${trace.size} fetchMs=${trace.fetchMs} decodeMs=${trace.decodeMs} elapsedMs=${trace.elapsedMs}"
            }+"\ncompressedBytes=${loader.disk.occupancy} memoryBytes=${loader.memoryBytes}")
            assertThrows(ArtFailure::class.java) { readArt(ByteArray(6*1024*1024+1).inputStream()) }
            assertFalse(artHost(URL("http://cdn.example/image"))); assertFalse(artHost(URL("https://user@cdn.example/image")))
            assertFalse(publicArtAddress(InetAddress.getByAddress(byteArrayOf(127,0,0,1))))
        } finally { delay.countDown();loader.close() }
    }

    @Test fun frenchGuideIncludesOnlyIdentifiedLiveFixturesAtThePublishedInstant() {
        val text=listOf("BEGIN:VCALENDAR","BEGIN:VEVENT","DTSTART:20261025T013000Z",
            "SUMMARY:Clippers de Los Angeles – Warriors (beIN SPORTS 1 / Prime Video)",
            "DESCRIPTION:[En direct] Basket-ball - NBA","END:VEVENT","BEGIN:VEVENT",
            "SUMMARY:Basket NBA (beIN SPORTS 1)","DESCRIPTION:[En direct] NBA","END:VEVENT","END:VCALENDAR").joinToString("\r\n")
        val data=parseGuide(text)
        assertEquals(2,data.total);assertEquals(2,data.entries.size)
        val t=Instant.parse("2026-10-25T01:30:00Z")
        val game=NbaGame("id",t,NbaTeam("gs","Golden State Warriors","GSW"),NbaTeam("lac","LA Clippers","LAC"),GameState.UPCOMING)
        val snap=GuideSnapshot(data,1000,"ok")
        assertEquals(setOf(NbaService.BEIN,NbaService.PRIME),snap.offers(game,2000).map { it.service }.toSet())
        assertTrue(snap.offers(game.copy(start=t.plusSeconds(901)),2000).isEmpty())
        assertTrue(snap.offers(game.copy(home=game.away),2000).isEmpty())
        assertTrue(snap.offers(game.copy(state=GameState.POSTPONED),2000).isEmpty())
        assertTrue(snap.offers(game,1000+GUIDE_TTL).isEmpty())
        assertTrue(parseGuide(text.replace("[En direct]","[Rediffusion]")).entries.isEmpty())
    }

    @Test fun newlyInstalledTvActivityIsDiscoveredWithItsUpdatedLabelAndRemoved() {
        val pm=shadowOf(ctx.packageManager)
        val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val pkg="tv.publisher.newapp"
        val info=ApplicationInfo().apply { packageName=pkg; enabled=true }
        val activity=ActivityInfo().apply { packageName=pkg; name=pkg+".Main"; exported=true;enabled=true;applicationInfo=info;nonLocalizedLabel="New station" }
        pm.installPackage(PackageInfo().apply { packageName=pkg; applicationInfo=info;activities=arrayOf(activity) })
        fun register()=pm.addResolveInfoForIntent(intent,ResolveInfo().apply { activityInfo=activity })
        register()
        assertEquals("New station",installedTvApps(ctx).single { it.pkg==pkg }.label)
        pm.removeResolveInfosForIntent(intent,pkg); activity.nonLocalizedLabel="Updated station"; register()
        assertEquals("Updated station",installedTvApps(ctx).single { it.pkg==pkg }.label)
        pm.removeResolveInfosForIntent(intent,pkg)
        assertFalse(installedTvApps(ctx).any { it.pkg==pkg })
    }
}
