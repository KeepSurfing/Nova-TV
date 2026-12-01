package dev.plume

import android.content.Intent
import android.content.pm.*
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
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.zip.GZIPOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class NovaLiveTest {
    private val custom=LiveChannel("user-local",110,"Locale",listOf("app:fr.fixture.tv"),guideId="local.fr")
    @Test fun editedCatalogueMigratesOntoDefaultsAndRestoresOnlyPortableControls(){
        assertEquals((1..26).toList(),defaultChannels.map { it.number })
        assertEquals("rmclife",defaultChannels[24].id)
        defaultChannels.forEach { c->val outlet=TvOutlet.valueOf(c.preferred);assertTrue(safeChannelUrl(channelPage(c,outlet)!!,outlet)) }
        val edited=defaultChannels.map { if(it.id=="tf1") it.copy(number=101,enabled=false,favorite=true,routes=listOf("TUNER","TF1")) else it }+custom
        val archive=ChannelBook.backup(edited,mapOf("tv_timeout" to 1500,"tv_wrap" to false,"tv_confirmed" to "secret"))
        assertFalse(archive.contains("secret"))
        val (restored,options)=ChannelBook.restore(archive)
        assertEquals(edited.toSet(),restored.toSet());assertEquals(1500,options["tv_timeout"]);assertEquals(false,options["tv_wrap"])
        assertEquals(26,ChannelBook.decode(ChannelBook.encode(restored-custom)).size)
        assertThrows(IllegalArgumentException::class.java){ChannelBook.encode(edited+custom.copy(id="user-other"))}
        assertThrows(IllegalArgumentException::class.java){ChannelBook.encode(defaultChannels+custom.copy(guideId="tf1"))}
        assertThrows(IllegalArgumentException::class.java){ChannelBook.restore(archive.replace("\"version\": 1","\"version\": 99"))}
        assertThrows(IllegalArgumentException::class.java){ChannelBook.restore(archive.replace("\"tv_timeout\": 1500","\"tv_timeout\": 0"))}
        assertThrows(IllegalArgumentException::class.java){ChannelBook.encode(defaultChannels+custom.copy(routes=listOf("intent:arbitrary")))}
    }
    @Test fun numericInputUsesTheEditedCatalogueAndMonotonicDeadline(){
        var now=5L;val input=ChannelDigits { now };val all=defaultChannels+custom
        fun enter(d:Int)=input.enter(d,all,900)
        fun number(r:ChannelDigits.Result)=(r as ChannelDigits.Result.Selected).channel.number
        assertEquals(ChannelDigits.Result.Pending,enter(1));assertEquals(905L,input.deadline);assertEquals(1,number(input.finish(all)))
        for((n,seq) in listOf(10 to "10",15 to "15",21 to "21",110 to "110",8 to "8",1 to "001")) {
            var result:ChannelDigits.Result=ChannelDigits.Result.Invalid
            for(v in seq){now+=150;result=enter(v.digitToInt())}
            assertEquals(n,number(result));assertEquals("",input.buffer)
        }
        enter(1);enter(1);input.delete();assertEquals("1",input.buffer);input.cancel();assertEquals("",input.buffer)
        enter(1);now+=901;assertEquals(8,number(enter(8)))
        enter(0);enter(0);assertEquals(ChannelDigits.Result.Invalid,enter(0))
        assertEquals(ChannelDigits.Result.Invalid,input.enter(9,listOf(custom),900))
    }
    @Test fun zapSkipsHiddenAndHandlesEdgesAcrossOutlets(){
        val rows=defaultChannels.take(3).map { it.copy(enabled=it.number!=2,favorite=it.number==3) }
        assertEquals("france3",adjacentChannel(rows,1,true,false)?.id);assertEquals("tf1",adjacentChannel(rows,3,false,false)?.id)
        assertNull(adjacentChannel(rows,3,true,false));assertEquals(1,adjacentChannel(rows,3,true,true)?.number)
        assertEquals(3,adjacentChannel(rows,null,false,true)?.number);assertEquals(3,adjacentChannel(rows.filter { it.favorite },null,true,true)?.number)
        assertNull(adjacentChannel(emptyList(),1,true,true))
    }
    @Test fun xmltvMapsOnlyEnabledIdsAndKeepsAbsoluteTimesAcrossAutumnClockChange(){
        val now=Instant.parse("2026-10-25T00:45:00Z").toEpochMilli()
        fun row(id:String,start:String,stop:String,title:String)="<programme channel='$id' start='$start' stop='$stop'><title>$title</title></programme>"
        val first=row("local.fr","20261025023000 +0200","20261025023000 +0100","A &amp; B")
        val next=row("local.fr","20261025023000 +0100","20261025043000 +0100","Suite")
        val xml="<tv>"+next+first+first+row("other", "20261025023000 +0200","20261025023000 +0100","Hidden")+row("local.fr","bad","bad","Missing")+"</tv>"
        val zipped=ByteArrayOutputStream().apply {GZIPOutputStream(this).use {it.write(xml.toByteArray())} }.toByteArray()
        val shows=readXmlGuide(zipped,listOf(custom),now)
        assertEquals(listOf("A & B","Suite"),shows.map { it.title });assertTrue(shows.all { it.channel==custom.id })
        assertTrue(now in shows.first().start until shows.first().end);assertEquals(3600000L,shows.first().end-shows.first().start)
        assertEquals(shows.first().end,shows.last().start)
        assertTrue(readXmlGuide(zipped,listOf(custom.copy(enabled=false)),now).isEmpty())
        assertTrue(readXmlGuide(zipped,listOf(custom),now+11*86400000L).isEmpty())
        assertNull(xmltvTime("20260230000000 Z"))
        assertEquals(Instant.parse("2026-11-29T23:15:00Z").toEpochMilli(),xmltvTime("20261130001500 +0100"))
    }
    @Test fun xmltvRejectsDoctypesOversizedFilesAndWrongRoots(){
        for(input in listOf("<!DOCTYPE tv [<!ENTITY x 'a'>]><tv/>","<html/>","<tv>\u0000</tv>")){
            assertThrows(IllegalArgumentException::class.java){readXmlGuide(input.toByteArray(),defaultChannels,0)}
        }
        assertThrows(IllegalArgumentException::class.java){readXmlGuide(ByteArray(6*1024*1024+1),defaultChannels,0)}
        assertThrows(IllegalArgumentException::class.java){boundedTvBytes(ByteArray(9).inputStream(),8)}
        assertFalse(safeChannelUrl("https://www.tf1.fr@example.com/tf1/direct",TvOutlet.TF1))
        assertFalse(safeChannelUrl("http://www.tf1.fr/tf1/direct",TvOutlet.TF1))
    }
    @Test fun foregroundXmltvImportKeepsValidCacheOfflineAndExpiresOldData(){
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get();shadowOf(Looper.getMainLooper()).idle()
            a.prefs.edit().putBoolean("demo",false).commit()
            val now=Instant.now()
            val fmt=java.time.format.DateTimeFormatter.ofPattern("uuuuMMddHHmmss Z").withZone(java.time.ZoneOffset.UTC)
            val xml="<tv><programme channel='tf1' start='"+fmt.format(now.minusSeconds(600))+"' stop='"+fmt.format(now.plusSeconds(600))+"'><title>A</title></programme></tv>"
            val file=java.io.File(a.filesDir,"guide-test.xml").apply {writeText(xml)}
            fun awaitState(state:String) {
                val end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(7)
                do {shadowOf(Looper.getMainLooper()).idle();if(a.live.guideState==state) return;Thread.sleep(15)} while(System.nanoTime()<end)
                assertEquals(state,a.live.guideState)
            }
            a.live.document(94,android.net.Uri.fromFile(file));awaitState("ok")
            assertEquals("A",a.live.programmes(defaultChannels.first()).single().title)
            file.writeText("<bad/>");a.live.document(94,android.net.Uri.fromFile(file));awaitState("error")
            a.live.loadGuide(null,true);assertEquals("error",a.live.guideState)
            a.live.loadGuide(null,false);awaitState("ok");assertEquals(1,a.live.programmes(defaultChannels.first()).size)
            val cache=java.io.File(a.cacheDir,"nova-xmltv-v1")
            assertTrue(cache.setLastModified(System.currentTimeMillis()-49*3600000L))
            a.live.loadGuide(null,false);awaitState("stale");assertTrue(a.live.programmes(defaultChannels.first()).isEmpty())
            assertFalse(cache.exists())
        } finally {ctrl.pause().stop().destroy()}
    }
    @Test fun tunerNeverSelectsAnUnrelatedOrAmbiguousRowByNumber(){
        val c=defaultChannels[1].copy(number=110)
        val rows=listOf(NativeStation(5,"t","2","Autre"), NativeStation(6,"t","2","France 2"))
        assertEquals(6L,tunerMatch(c,rows)?.row)
        assertNull(tunerMatch(c,rows.take(1)));assertNull(tunerMatch(c,rows+NativeStation(9,"t2","2","France 2")))
    }
    @Test fun providerRequiresExportedMatchingPackageAndSeparatesRequestedFromOpened(){
        val controller=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try{
            val a=controller.get();shadowOf(Looper.getMainLooper()).idle()
            a.prefs.edit().putBoolean("demo",false).commit();val c=defaultChannels.first()
            val candidate=a.live.candidate(c,c.preferred)!!;val pkg="fr.tf1.mytf1"
            assertEquals(pkg,candidate.getPackage());assertEquals(Intent.ACTION_VIEW,candidate.action);assertNull(candidate.component)
            val pm=shadowOf(a.packageManager);val app=ApplicationInfo().apply {packageName=pkg;enabled=true}
            val act=ActivityInfo().apply {packageName=pkg;name=pkg+".Test";applicationInfo=app;exported=true;enabled=true}
            pm.installPackage(PackageInfo().apply {packageName=pkg;applicationInfo=app;activities=arrayOf(act)})
            val info=ResolveInfo().apply {activityInfo=act;isDefault=true}
            val probe=defaultChannels[9];val denied=a.live.candidate(probe,probe.preferred)!!
            pm.addResolveInfoForIntent(denied,ResolveInfo().apply {activityInfo=ActivityInfo(act).apply {exported=false};isDefault=true})
            assertFalse(a.live.canResolve(probe,probe.preferred))
            pm.addResolveInfoForIntent(candidate,info)
            a.live.open(c);assertEquals("page",a.live.attempt?.strategy);assertTrue(a.live.attempt!!.opened)
            assertEquals(pkg,shadowOf(a).nextStartedActivity.getPackage());assertEquals("tf1",a.prefs.getString("tv_opened",null))
            assertFalse(a.prefs.contains("tv_confirmed"))
            a.live.open(defaultChannels[5]);assertEquals("missing",a.live.attempt?.strategy)
            assertEquals("m6",a.prefs.getString("tv_requested",null));assertEquals("tf1",a.prefs.getString("tv_opened",null))
        }finally{controller.pause().stop().destroy()}
    }
    @Test fun catalogueEntryAndReturnKeepTheFirstEnabledChannelSeparateFromZapHistory() {
        val controller=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=controller.get();val live=a.live
            shadowOf(Looper.getMainLooper()).idle()
            live.replace(defaultChannels.map {if(it.number==1) it.copy(enabled=false) else it})
            a.go("home");a.prefs.edit().putBoolean("demo",false).apply()
            live.digit(2);live.digit(1)
            assertEquals("lequipe",a.prefs.getString("tv_requested",null))
            a.dialog?.dismiss();a.go("tv")
            fun firstPage(){assertEquals(0,live.group);assertEquals("station:france2",a.ui.findFocus()?.tag)}
            firstPage()
            live.zap(true);assertEquals("6ter",a.prefs.getString("tv_requested",null));a.dialog?.dismiss()
            live.zap(false);assertEquals("lequipe",a.prefs.getString("tv_requested",null));a.dialog?.dismiss()
            fun pageTwo(){
                a.ui.findViewWithTag<View>("tv:next").performClick()
                assertTrue(a.ui.findViewWithTag<View>("station:lequipe").requestFocus());assertEquals(1,live.group)
            }
            pageTwo();a.draw();assertEquals(1,live.group);assertEquals("station:lequipe",a.ui.findFocus().tag)
            a.go("tv:guide");live.guideTime=1800000;a.go("tv");assertEquals(1,live.group);assertEquals("station:lequipe",a.ui.findFocus().tag)
            a.go("apps");a.go("tv");firstPage()
            pageTwo();a.ui.findViewWithTag<View>("nav:tv").performClick();firstPage()
            pageTwo()
            val channel=defaultChannels.single {it.id=="lequipe"}
            val intent=StationLinks.intent(StationLinks.historical(channel),TvOutlet.MOLOTOV)!!
            val pkg=TvOutlet.MOLOTOV.pkg!!;val application=ApplicationInfo().apply {packageName=pkg;enabled=true}
            val activity=ActivityInfo().apply {packageName=pkg;name=pkg+".Public";applicationInfo=application;enabled=true;exported=true}
            val pm=shadowOf(a.packageManager);pm.installPackage(PackageInfo().apply {packageName=pkg;applicationInfo=application;activities=arrayOf(activity)})
            pm.addResolveInfoForIntent(intent,ResolveInfo().apply {activityInfo=activity;isDefault=true})
            live.open(channel);assertTrue(live.attempt!!.opened);assertTrue(a.returnToFirstChannel)
            controller.pause().resume();firstPage()
            assertEquals("lequipe",a.prefs.getString("tv_requested",null));assertEquals("lequipe",a.prefs.getString("tv_opened",null))
            assertEquals(1800000L,live.guideTime)
        } finally {controller.pause().stop().destroy()}
    }

    @Test fun localKeysPairRepeatsCancelAndRespectKeypadAndUnrelatedKeys(){
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try{
            val a=ctrl.get();shadowOf(Looper.getMainLooper()).idle();a.go("tv")
            fun event(k:Int,action:Int=KeyEvent.ACTION_DOWN,repeat:Int=0)=a.live.key(KeyEvent(0,1,action,k,repeat))
            assertTrue(event(KeyEvent.KEYCODE_NUMPAD_1));assertTrue(event(KeyEvent.KEYCODE_NUMPAD_1,repeat=2));assertTrue(event(KeyEvent.KEYCODE_NUMPAD_1,KeyEvent.ACTION_UP))
            assertEquals("1",a.live.pending);assertTrue(event(KeyEvent.KEYCODE_BACK));assertEquals("",a.live.pending)
            a.live.digit(1);NovaLivePage(a).details(defaultChannels.first());assertEquals("",a.live.pending)
            a.dialog?.dismiss();shadowOf(Looper.getMainLooper()).idle()
            a.go("tv:pad");a.live.digit(1);assertFalse(event(KeyEvent.KEYCODE_DPAD_CENTER));assertEquals("1",a.live.pending)
            for(k in listOf(KeyEvent.KEYCODE_VOLUME_UP,KeyEvent.KEYCODE_POWER,KeyEvent.KEYCODE_HOME,KeyEvent.KEYCODE_DPAD_DOWN)) assertFalse(event(k))
            a.live.pause();assertEquals("",a.live.pending)
            a.prefs.edit().putBoolean("tv_keys",false).commit();assertFalse(event(KeyEvent.KEYCODE_2))
        }finally{ctrl.pause().stop().destroy()}
    }
}
