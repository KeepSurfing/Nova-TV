package dev.plume

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.os.Looper
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
import java.time.Duration
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.InputDeviceBuilder

/**
 * The Netflix, Prime Video and YouTube keys of the RC933B open their application from NOVA, because the stock
 * launcher cannot while NOVA is Home. The codes are the ones read in the TV log on 9 December.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class NovaAppKeysTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private fun settle(ms:Long=100)=shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private val netflix="com.netflix.ninja"
    private val prime="com.amazon.amazonvideo.livingroom"
    private val youtube="com.google.android.youtube.tv"

    private val devices=HashMap<Int,InputDevice>()
    private val framework=inputDevice
    @Before fun forget() { NovaHomeRedirect.announced=false;inputDevice={devices[it.deviceId]} }
    @After fun restore() { inputDevice=framework }

    private fun remote(vendor:Int=0x0417,name:String="BT_RC933B_B1 Consumer Control"):Int {
        val id=700+vendor%97+name.length
        devices[id]=InputDeviceBuilder.newBuilder().setId(id).setName(name).setVendorId(vendor).setProductId(0x0304).build()
        return id
    }
    private fun key(action:Int,device:Int,code:Int,scan:Int=240,repeat:Int=0)=
        KeyEvent(1L,2L,action,code,repeat,0,device,scan,0,InputDevice.SOURCE_KEYBOARD)

    private fun install(pkg:String) {
        val info=ApplicationInfo().apply {packageName=pkg;enabled=true}
        val act=ActivityInfo().apply {packageName=pkg;name=pkg+".Main";applicationInfo=info;exported=true;enabled=true}
        val pm=shadowOf(app.packageManager)
        pm.installPackage(PackageInfo().apply {packageName=pkg;applicationInfo=info;activities=arrayOf(act)})
        pm.addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg),
            ResolveInfo().apply {activityInfo=act;isDefault=true})
    }
    private fun opened()=shadowOf(app).nextStartedActivity?.component?.packageName

    private fun run(armed:Boolean=true,block:(ActivityController<NovaHomeActivity>,NovaAppKeys)->Unit) {
        app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear()
            .putBoolean("reduced",true).putBoolean(NovaAppKeys.ACTIVE,armed).commit()
        val service=Robolectric.buildService(NovaAppKeys::class.java).create()
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").apply {isAccessible=true}.invoke(service.get())
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup().visible()
        try { ctrl.windowFocusChanged(true);settle();shadowOf(app).clearNextStartedActivities();block(ctrl,service.get()) }
        finally { ctrl.pause().stop().destroy();service.destroy() }
    }

    private fun NovaAppKeys.press(device:Int,code:Int,scan:Int=240):Pair<Boolean,Boolean> {
        val filter=NovaAppKeys::class.java.getDeclaredMethod("onKeyEvent",KeyEvent::class.java).apply {isAccessible=true}
        fun send(action:Int)=filter.invoke(this,key(action,device,code,scan)) as Boolean
        return (send(KeyEvent.ACTION_DOWN) to send(KeyEvent.ACTION_UP)).also {settle()}
    }

    @Test fun eachKeyOpensItsOwnApplication()=run {_,service->
        listOf(netflix,prime,youtube).forEach(::install)
        val own=remote()
        for((code,pkg) in listOf(tclNetflixKey to netflix,tclPrimeKey to prime,KeyEvent.KEYCODE_BUTTON_3 to youtube)) {
            assertEquals(pkg,true to true,service.press(own,code))
            assertEquals(pkg,pkg,opened());assertNull("one press starts one application",opened())
        }
    }

    @Test fun aHeldKeyStartsTheApplicationOnce()=run {_,service->
        install(netflix);val own=remote()
        val filter=NovaAppKeys::class.java.getDeclaredMethod("onKeyEvent",KeyEvent::class.java).apply {isAccessible=true}
        fun send(action:Int,repeat:Int)=filter.invoke(service,key(action,own,tclNetflixKey,repeat=repeat)) as Boolean
        assertTrue(send(KeyEvent.ACTION_DOWN,0));assertTrue(send(KeyEvent.ACTION_DOWN,1));assertTrue(send(KeyEvent.ACTION_DOWN,2));assertTrue(send(KeyEvent.ACTION_UP,0))
        assertEquals(netflix,opened());assertNull(opened())
        assertFalse("a release that no press started is not ours",send(KeyEvent.ACTION_UP,0))
    }

    @Test fun anApplicationThatIsNotInstalledShowsTheVisibleFallback()=run {ctrl,service->
        assertEquals(true to true,service.press(remote(),tclPrimeKey))
        assertNull(opened());assertEquals("home",ctrl.get().page)
    }

    @Test fun everyOtherKeyAndRemoteGoOnUnchanged()=run {_,service->
        listOf(netflix,prime,youtube).forEach(::install);val own=remote()
        for(code in listOf(KeyEvent.KEYCODE_HOME,KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_BUTTON_1,KeyEvent.KEYCODE_BUTTON_2,tclNumberKey,4056+1,KeyEvent.KEYCODE_DPAD_CENTER))
            assertEquals(KeyEvent.keyCodeToString(code),false to false,service.press(own,code))
        assertEquals("another scan code",false to false,service.press(own,tclNetflixKey,scan=241))
        assertEquals("another vendor",false to false,service.press(remote(vendor=0x1234),tclNetflixKey))
        assertEquals("another remote",false to false,service.press(remote(name="Another remote"),KeyEvent.KEYCODE_BUTTON_3))
        assertNull(opened())
    }

    @Test fun theKeyStaysWithTheSystemWhenNovaIsNotInFrontOrIsRecording()=run {ctrl,service->
        install(netflix);val own=remote()
        ctrl.windowFocusChanged(false);settle()
        assertEquals("a panel has the focus",false to false,service.press(own,tclNetflixKey))
        ctrl.windowFocusChanged(true);ctrl.pause();settle()
        assertEquals("another application is in front",false to false,service.press(own,tclNetflixKey))
        ctrl.resume();settle()
        val a=ctrl.get();a.live.recording=true
        assertEquals("the key test records it",false to false,service.press(own,tclNetflixKey))
        a.live.recording=false
        assertNull(opened());assertEquals(true to true,service.press(own,tclNetflixKey));assertEquals(netflix,opened())
    }

    @Test fun theFilterIsOnlyAskedForWhileNovaIsInFront()=run {ctrl,service->
        assertTrue(service.filtering)
        ctrl.pause();assertFalse(service.filtering)
        ctrl.resume();assertTrue(service.filtering)
        ctrl.get().prefs.edit().remove(NovaAppKeys.ACTIVE).apply();NovaAppKeys.refresh();assertFalse(service.filtering)
    }

    @Test fun nothingIsKeptWhenTheOptionIsOff()=run(armed=false) {_,service->
        install(netflix);assertEquals(false to false,service.press(remote(),tclNetflixKey));assertNull(opened())
    }

    @Test fun aLearnedShortcutReplacesTheApplicationAndNativeGivesTheKeyBack()=run {ctrl,service->
        install(netflix);install(youtube);val a=ctrl.get();val own=remote()
        a.prefs.edit().putString("shortcut:k4062s240","guide").apply()
        assertEquals(true to true,service.press(own,tclNetflixKey));assertEquals("tv:guide",a.page);assertNull(opened())
        a.prefs.edit().putString("shortcut:k4062s240",youtube).apply()
        assertEquals(true to true,service.press(own,tclNetflixKey));assertEquals(youtube,opened())
        a.prefs.edit().putString("shortcut:k4062s240","native").apply()
        assertEquals(false to false,service.press(own,tclNetflixKey));assertNull(opened())
    }

    private fun NovaHomeActivity.choose(tag:String)=dialog!!.window!!.decorView.findViewWithTag<View>(tag).performClick().also {settle()}
    private fun NovaHomeActivity.dialogTexts():List<String> {
        fun texts(v:View):List<String> = if(v is android.widget.TextView) listOf(v.text.toString()) else
            (v as? android.view.ViewGroup)?.let {g->(0 until g.childCount).flatMap {texts(g.getChildAt(it))}}.orEmpty()
        return texts(dialog!!.window!!.decorView)
    }

    @Test fun anActiveServiceOnlyNeedsNovasOwnOptionAndAccessibilityStaysClosed()=run(armed=false) {ctrl,_->
        val a=ctrl.get();a.go("tv:remote");settle()
        assertTrue(a.appKeysState(),a.appKeysState().startsWith("Service actif"))
        assertTrue(a.ui.findViewWithTag<View>("opt:10").performClick());settle()
        assertFalse(a.prefs.getBoolean(NovaAppKeys.ACTIVE,false))
        assertTrue(a.dialogTexts().toString(),"Activer" in a.dialogTexts())
        a.choose("menu:1")
        assertTrue(a.prefs.getBoolean(NovaAppKeys.ACTIVE,false))
        assertNull("Accessibility is not opened again",shadowOf(app).nextStartedActivity)
        assertEquals("Actives",a.appKeysState())
        assertTrue(a.dialogTexts().toString(),a.dialogTexts().any {it.startsWith("Netflix")})
    }

    @Test fun theRemotePageEnablesTheKeysAndOpensAccessibilityWhenTheServiceIsOff() {
        app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear().putBoolean("reduced",true).commit()
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup().visible()
        try {
            ctrl.windowFocusChanged(true);settle();val a=ctrl.get();a.go("tv:remote");settle()
            assertEquals("Inactives",a.appKeysState())
            assertTrue(a.ui.findViewWithTag<View>("opt:10").performClick());settle()
            a.choose("menu:1")
            assertTrue(a.prefs.getBoolean(NovaAppKeys.ACTIVE,false))
            assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS,shadowOf(app).nextStartedActivity?.action)
            assertEquals("À autoriser",a.appKeysState())
        } finally { ctrl.pause().stop().destroy() }
    }

    @Test fun eachKeyShowsItsApplicationAndCanBeGivenToTheSystemOrRestored()=run {ctrl,service->
        install(netflix);install(prime);val a=ctrl.get();val own=remote()
        a.appKeysMenu();settle()
        val rows=a.dialogTexts().filter {"→" in it}
        assertEquals(rows.toString(),3,rows.size)
        assertTrue(rows.toString(),rows.any {it.startsWith("Netflix") && it.endsWith("Netflix")})
        assertTrue(rows.toString(),rows.any {it.startsWith("YouTube")})
        a.choose("menu:0");a.choose("menu:2")   // Netflix, then "Return key to system"
        assertEquals("native",a.prefs.getString("shortcut:k4062s240",null))
        assertEquals(false to false,service.press(own,tclNetflixKey));assertNull(opened())
        assertTrue(a.dialogTexts().toString(),a.dialogTexts().any {it.startsWith("Netflix") && it.endsWith("Système")})
        a.choose("menu:0");a.choose("menu:3")   // "Restore the application"
        assertNull(a.prefs.getString("shortcut:k4062s240",null))
        assertEquals(true to true,service.press(own,tclNetflixKey));assertEquals(netflix,opened())
    }
}
