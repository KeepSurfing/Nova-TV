package dev.plume

import android.content.Context
import android.content.Intent
import android.content.pm.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaLiveViewTest {
    private fun render(width:Int,height:Int,block:(NovaHomeActivity,(String)->Unit)->Unit) {
        RuntimeEnvironment.getApplication().getSharedPreferences("nova.v1",Context.MODE_PRIVATE)
            .edit().clear().putBoolean("reduced",true).commit()
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get()
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(15)
            while(System.nanoTime()<end) {
                shadowOf(Looper.getMainLooper()).idle()
                if(a.loaded && a.ui.width==width) break
                Thread.sleep(15)
            }
            fun exact(n:Int)=View.MeasureSpec.makeMeasureSpec(n,View.MeasureSpec.EXACTLY)
            fun snap(name:String){
                val until=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(220)
                do {shadowOf(Looper.getMainLooper()).idle();Thread.sleep(5)} while(System.nanoTime()<until)
                val stage=a.ui
                stage.measure(exact(width),exact(height));stage.layout(0,0,width,height)
                assertEquals(width,stage.width);assertEquals(height,stage.height)
                val bmp=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
                val canvas=Canvas(bmp);stage.draw(canvas)
                a.dialog?.takeIf { it.isShowing && !name.startsWith("number-") }?.let { d->
                    val v=d.window!!.decorView
                    v.measure(exact(stage.px(680)),View.MeasureSpec.makeMeasureSpec(height-stage.px(80),View.MeasureSpec.AT_MOST))
                    val h=v.measuredHeight;v.layout(0,0,stage.px(680),h)
                    canvas.drawColor(0x66000000);canvas.save();canvas.translate((width-v.width)/2f,(height-h)/2f);v.draw(canvas);canvas.restore()
                }
                val folder=File("build/reports/nova-live-views").apply {mkdirs()}
                File(folder,name+".png").outputStream().use {assertTrue(bmp.compress(Bitmap.CompressFormat.PNG,100,it))}
                bmp.recycle()
            }
            a.go("tv");block(a,::snap)
        }finally{ctrl.pause().stop().destroy()}
    }

    @Test fun fullHdGridGuideRemoteAndProviderStates()=render(1920,1080){a,snap->
        val live=a.live
        fun close(){a.dialog?.dismiss();shadowOf(Looper.getMainLooper()).idle()}
        fun click(key:String){assertTrue(a.ui.findViewWithTag<View>(key).performClick())}
        live.replace(defaultChannels.map {if(it.number in listOf(1,15,21)) it.copy(favorite=true) else it}+
            LiveChannel("user-gallery",110,"Chaîne locale",listOf("TUNER"),guideId=""))
        a.draw(false)
        snap("tv-home")
        click("tv:next");assertTrue(a.ui.findViewWithTag<View>("station:lci").requestFocus());assertEquals("lci",live.selected)
        snap("tv-all");click("tv:next");snap("tv-all-final");click("tv:next")
        click("tv:favorites");snap("favorites")
        assertTrue(a.ui.findViewWithTag<View>("station:lci").performLongClick());snap("details");close()
        click("tv:favorites");click("tv:manage");snap("manage")
        a.go("tv:guide");snap("guide");click("guide:next");assertTrue(live.guideTime>0);click("guide:now")
        a.go("tv:pad");snap("pad");click("digit:1");assertEquals("1",live.pending);snap("number-1")
        click("digit:5");click("digit:OK");assertEquals("lci",live.attempt?.id);snap("number-15");close()
        click("digit:1");click("digit:1");click("digit:0");click("digit:OK");assertEquals("user-gallery",live.attempt?.id);snap("number-110");close()
        assertFalse(a.prefs.contains("tv_requested"))
        a.go("tv:remote");snap("remote-settings");click("opt:9");snap("key-123-menu");close()
        click("opt:10");snap("app-keys-menu");close()
        val appKeys=Robolectric.buildService(NovaAppKeys::class.java).create()
        android.accessibilityservice.AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").apply {isAccessible=true}.invoke(appKeys.get())
        a.prefs.edit().putBoolean(NovaAppKeys.ACTIVE,true).commit();a.draw(false)
        click("opt:10");snap("app-keys-list");close();a.prefs.edit().remove(NovaAppKeys.ACTIVE).commit();appKeys.destroy()
        live.recording=true
        for(k in listOf(KeyEvent.KEYCODE_NUMPAD_1,KeyEvent.KEYCODE_CHANNEL_UP,KeyEvent.KEYCODE_CHANNEL_DOWN))
            for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) live.key(KeyEvent(action,k))
        snap("remote-test");assertEquals(6,live.events.size)
        a.prefs.edit().putBoolean("demo",false).commit();a.go("tv:guide");snap("guide-empty")
        live.open(defaultChannels[5]);assertEquals("missing",live.attempt?.strategy);snap("missing");close()
        val pkg=TvOutlet.TF1.pkg!!;val app=ApplicationInfo().apply {packageName=pkg;enabled=true}
        val act=ActivityInfo().apply {packageName=pkg;name=pkg+".Tv";applicationInfo=app;exported=true;enabled=true}
        val pm=shadowOf(a.packageManager)
        pm.installPackage(PackageInfo().apply {packageName=pkg;applicationInfo=app;activities=arrayOf(act)})
        pm.addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg),ResolveInfo().apply {activityInfo=act;isDefault=true})
        live.open(defaultChannels.first());assertEquals("app",live.attempt?.strategy);assertTrue(live.attempt!!.opened)
        assertFalse(a.prefs.contains("tv_confirmed"));a.go("tv:status");snap("fallback")
        a.go("tv:test");live.selected="france2";live.testOutlet=TvOutlet.MOLOTOV;a.draw();snap("test-destination")
        val actual=File("../.gradle/share-051.gz")
        if(actual.exists()){
            val instant=java.time.Instant.parse("2026-11-30T19:05:00Z")
            live.guideClock=java.time.Clock.fixed(instant,java.time.ZoneOffset.UTC)
            a.go("tv:settings");live.switchGuide(true)
            val cache=File(a.cacheDir,"nova-epg-fr-v1");actual.copyTo(cache,overwrite=true);cache.setLastModified(instant.toEpochMilli())
            val started=System.nanoTime();live.loadGuide(null,false)
            val until=System.nanoTime()+TimeUnit.SECONDS.toNanos(35)
            while(live.guideInfo==null && System.nanoTime()<until){shadowOf(Looper.getMainLooper()).idle();Thread.sleep(15)}
            val data=live.guideInfo!!
            assertEquals(574,data.channelCount);assertEquals(48918,data.programmeCount);assertEquals(26,data.matched)
            val playing=data.shows.filter {instant.toEpochMilli() in it.start until it.end}
            assertEquals(25,playing.map {it.channel}.distinct().size)
            assertFalse(playing.any {it.channel=="lci"})
            val upcoming=data.shows.filter {it.start>instant.toEpochMilli()}.map {it.channel}.distinct()
            assertEquals(25,upcoming.size)
            File("build/reports/nova51-epg.txt").writeText("channels=${data.channelCount} programmes=${data.programmeCount} mapped=${data.matched} retained=${data.shows.size} now=${playing.size} next=${upcoming.size} cacheReadAndParseMs=${(System.nanoTime()-started)/1000000}")
            val originalZone=java.util.TimeZone.getDefault()
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Paris"))
            try {
            a.go("tv");a.ui.findViewWithTag<View>("station:france2").requestFocus();snap("tv-real")
            a.go("tv:guide");snap("guide-real")
            a.go("tv:status");snap("diagnostic-real");click("status:guide");snap("guide-report");close()
            } finally {java.util.TimeZone.setDefault(originalZone)}
        }
    }
    @Test @Config(qualifiers="fr-w1920dp-h1080dp-land-television-xhdpi")
    fun uhdUsesNativeWindowAndKeepsFocusedCardInsideIt()=render(3840,2160){a,snap->
        assertEquals(3840,a.window.decorView.width);assertTrue(a.ui.findViewWithTag<View>("station:gulli").requestFocus())
        snap("tv-3840x2160")
        val focused=a.ui.findFocus();assertTrue(focused.right<a.ui.width && focused.bottom<a.ui.height)
        a.go("tv:guide");snap("guide-3840x2160")
    }
}
