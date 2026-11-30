package dev.plume

import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class NovaHardeningTest {
    @Test fun historicalRoutesArePackageBoundAndManualEvidenceExpiresOnUpgrade() {
        val channel=defaultChannels.single { it.id=="france2" }
        val outlet=TvOutlet.MOLOTOV
        val link=StationLinks.historical(channel)!!
        assertEquals(12,defaultChannels.count {StationLinks.historical(it)!=null})
        val request=StationLinks.intent(link,outlet)!!
        assertEquals(outlet.pkg,request.getPackage())
        assertEquals(0,request.flags);assertNull(request.component);assertNull(request.extras)
        listOf(link+"&token=x",link.replace("19&","-2&"),"https://www.molotov.tv.attacker.invalid/fr_fr/c/19/france-2",
            "intent://deeplink#Intent;scheme=molotov;end","file:///storage/19").forEach {assertNull(StationLinks.intent(it,outlet))}
        assertNull(StationLinks.intent(link,TvOutlet.M6))
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get()
            a.prefs.edit().putBoolean("demo",false).commit()
            val pkg=outlet.pkg!!
            val application=ApplicationInfo().apply {packageName=pkg;enabled=true}
            val activity=ActivityInfo().apply {packageName=pkg;name=pkg+".Public";applicationInfo=application;enabled=true;exported=true}
            val pm=shadowOf(a.packageManager)
            fun install(version:String) {pm.installPackage(PackageInfo().apply {
                packageName=pkg;versionName=version;applicationInfo=application;activities=arrayOf(activity)
            })}
            install("1")
            pm.addResolveInfoForIntent(request,ResolveInfo().apply {activityInfo=activity;isDefault=true})
            val live=a.live
            live.test(channel,outlet,link)
            assertTrue(live.attempt!!.opened);assertEquals("pending",live.evidence(channel,outlet))
            assertFalse(a.prefs.contains("tv_confirmed"))
            val key=live.evidenceKey(channel,outlet)
            a.prefs.edit().putString(key+"result","home").apply()
            assertNull(live.testedLink(channel,outlet))
            install("2")
            assertEquals("",live.evidence(channel,outlet));assertEquals(link,live.testedLink(channel,outlet))
            val page=channelPage(channel,outlet)!!
            a.prefs.edit().putString(key+"saved",page).putString(key+"savedVersion",live.providerVersion(outlet)).putString(key+"savedResult","page").apply()
            assertEquals(page,live.testedLink(channel,outlet));assertEquals("page",live.savedOutcome(channel,outlet,page))
            assertNull(live.savedOutcome(channel,outlet,link))
            live.resetLink(channel,outlet);assertEquals(link,live.testedLink(channel,outlet))
        } finally {ctrl.pause().stop().destroy()}
    }

    @Test fun nationalIdsKeepRegionalAndUhdStationsSeparateAcrossAnOffsetChange() {
        val xml="""<tv><channel id="France.3.fr"><display-name>France 3</display-name></channel>
            <programme channel="France.3.fr" start="20261025023000 +0200" stop="20261025023000 +0100"><title>National</title><category>Information</category><episode-num>7</episode-num></programme>
            <programme channel="France.3.Paris.fr" start="20261025023000 +0200" stop="20261025023000 +0100"><title>Regional</title></programme>
            <programme channel="France.3.UHD.fr" start="20261025023000 +0200" stop="20261025023000 +0100"><title>UHD</title></programme></tv>"""
        val result=parseGuide(xml.toByteArray(),defaultChannels,Instant.parse("2026-10-25T01:00:00Z").toEpochMilli(),true)
        val show=result.shows.single()
        assertEquals("france3",show.channel);assertEquals(3600000L,show.end-show.start);assertEquals("Information",show.category)
        assertEquals("France 3",result.names["france3"]);assertEquals(3,result.programmeCount);assertEquals(1,result.matched)
    }

    @Test fun cacheReusesValidatedBytesBetweenWorkersAndRecoversFromCorruptionAndExpiry() {
        val dir=java.nio.file.Files.createTempDirectory("nova-stills-test").toFile()
        val pool=Executors.newFixedThreadPool(2)
        try {
            val cache=NovaArtDisk(dir);val calls=AtomicInteger();val gate=CountDownLatch(1)
            fun request(instance:NovaArtDisk)=instance.load("provider","https://images.example/still",{
                calls.incrementAndGet();gate.await(2,TimeUnit.SECONDS);byteArrayOf(42)
            }) { bytes->require(bytes.contentEquals(byteArrayOf(42)));42 }
            val first=pool.submit<Pair<Int,String>> {request(cache)}
            val second=pool.submit<Pair<Int,String>> {request(cache)}
            gate.countDown()
            assertEquals(setOf("disk","https"),setOf(first.get().second,second.get().second));assertEquals(1,calls.get())
            val cold=NovaArtDisk(dir);assertEquals("disk",request(cold).second)
            val file=dir.listFiles()!!.single();assertTrue(file.name.matches(Regex("[a-f0-9]{64}")))
            file.writeBytes(byteArrayOf(0));assertEquals("https",request(cold).second)
            file.setLastModified(System.currentTimeMillis()-90000000);assertEquals("https",request(cold).second)
            cold.invalidate();cold.purge();assertEquals(0,cold.occupancy);assertTrue(dir.listFiles()!!.isEmpty())
        } finally {pool.shutdownNow();dir.deleteRecursively()}
    }

    @Test fun stationContrastIgnoresTransparentPadding() {
        fun surface(color:Int):Int {
            val image=Bitmap.createBitmap(20,20,Bitmap.Config.ARGB_8888)
            image.setPixel(10,10,color)
            return stationSurface(image)
        }
        assertEquals(0xff182331.toInt(),surface(Color.WHITE))
        assertEquals(0xffe9edf0.toInt(),surface(Color.BLACK))
        assertEquals(defaultChannels.map { it.id }.toSet(),bundledStationArt.keys)
    }
}
