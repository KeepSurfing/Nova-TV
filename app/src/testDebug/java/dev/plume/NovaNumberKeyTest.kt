package dev.plume

import android.accessibilityservice.AccessibilityService
import android.content.Context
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
import org.robolectric.shadows.ShadowDialog

/** The 123 key reaches the NOVA window with TCL's own key code; the optional key filter keeps only that key. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class NovaNumberKeyTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private fun settle(ms:Long=100)=shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private val devices=HashMap<Int,InputDevice>()
    private val framework=inputDevice
    @Before fun forget() { NovaHomeRedirect.announced=false;ShadowDialog.reset();inputDevice={devices[it.deviceId]} }
    @After fun restore() { inputDevice=framework }

    private fun remote(vendor:Int=0x0417,name:String="BT_RC933B_B1 Consumer Control"):Int {
        val id=900+vendor%97+name.length
        val device=InputDeviceBuilder.newBuilder().setId(id).setName(name).setVendorId(vendor).setProductId(0x0304).build()
        devices[id]=device
        return id
    }
    // The values read in the TV log on 5 December: key code 4056, scan code 240.
    private fun key(action:Int,device:Int,code:Int=4056,scan:Int=240)=
        KeyEvent(1L,2L,action,code,0,0,device,scan,0,InputDevice.SOURCE_KEYBOARD)

    private fun run(armed:Boolean=true,block:(ActivityController<NovaHomeActivity>,NovaNumberKey)->Unit) {
        app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear()
            .putBoolean("reduced",true).putBoolean(NovaNumberKey.ACTIVE,armed).commit()
        val service=Robolectric.buildService(NovaNumberKey::class.java).create()
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").apply {isAccessible=true}.invoke(service.get())
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup().visible()
        try { ctrl.windowFocusChanged(true);settle();block(ctrl,service.get()) }
        finally { ctrl.pause().stop().destroy();service.destroy() }
    }

    private fun NovaNumberKey.press(device:Int,code:Int=4056,scan:Int=240):Pair<Boolean,Boolean> {
        val filter=NovaNumberKey::class.java.getDeclaredMethod("onKeyEvent",KeyEvent::class.java).apply {isAccessible=true}
        fun send(action:Int)=filter.invoke(this,key(action,device,code,scan)) as Boolean
        return (send(KeyEvent.ACTION_DOWN) to send(KeyEvent.ACTION_UP)).also {settle()}
    }

    private fun NovaHomeActivity.type(device:Int,code:Int=4056):Pair<Boolean,Boolean> =
        (dispatchKeyEvent(key(KeyEvent.ACTION_DOWN,device,code)) to dispatchKeyEvent(key(KeyEvent.ACTION_UP,device,code))).also {settle()}

    @Test fun theWindowOpensTheRowWithoutAnyService()=run(armed=false) {ctrl,_->
        val a=ctrl.get();val own=remote()
        for(code in listOf(4056,KeyEvent.KEYCODE_UNKNOWN)) {
            a.go("home");settle()
            assertEquals(true to true,a.type(own,code));assertTrue(a.zapping.open);assertEquals("home",a.page)
        }
        a.go("home");settle()
        assertEquals("TCL's code from another remote is not the number key",false to false,a.type(remote(vendor=0x1234)))
        assertFalse(a.zapping.open);assertEquals("home",a.page)
    }

    @Test fun aSecondPressOpensTheKeypadAndTheChoiceCanReturnToIt()=run {ctrl,service->
        val a=ctrl.get();val own=remote()
        service.press(own);assertTrue(a.zapping.open)
        service.press(own);assertEquals("tv:pad",a.page);assertFalse(a.zapping.open)
        a.onBackPressed();settle();assertEquals("home",a.page);assertTrue(a.zapping.open)
        service.press(own);service.press(own);assertEquals("home",a.page);assertTrue("the key goes back and forth",a.zapping.open)
        a.zapping.dismiss();a.prefs.edit().putString("zap_key","pad").apply()
        service.press(own);assertEquals("tv:pad",a.page);assertFalse(a.zapping.open)
    }

    @Test fun theKeyTestRecordsTheKeyOnceAndLeavesItToTheSystem()=run {ctrl,service->
        val a=ctrl.get();val own=remote();a.go("tv:remote");settle();a.live.recording=true
        assertEquals(false to false,service.press(own));assertEquals(0,a.live.events.size)
        a.type(own)
        assertEquals(2,a.live.events.size);assertTrue(a.live.events.first(),a.live.events.first().contains("scan 240"));assertEquals("tv:remote",a.page)
    }

    @Test fun theNumberKeyOpensTheRowOfTheFocusedWindow()=run {ctrl,service->
        val a=ctrl.get();assertEquals("home",a.page)
        assertEquals(true to true,service.press(remote()))
        assertTrue(a.zapping.open);assertEquals("home",a.page)
    }

    @Test fun everyOtherKeyAndRemoteGoOnUnchanged()=run {ctrl,service->
        val a=ctrl.get();val own=remote()
        for(code in listOf(KeyEvent.KEYCODE_HOME,KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_VOLUME_UP,KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_1,KeyEvent.KEYCODE_TV_NUMBER_ENTRY))
            assertEquals(KeyEvent.keyCodeToString(code),false to false,service.press(own,code,100))
        assertEquals(false to false,service.press(own,scan=241))
        assertEquals(false to false,service.press(remote(vendor=0x1234)))
        assertEquals(false to false,service.press(remote(name="Another remote")))
        assertEquals("home",a.page)
    }

    @Test fun theKeyStaysWithTheSystemWhenNovaIsNotInFront()=run {ctrl,service->
        val own=remote()
        ctrl.windowFocusChanged(false);settle()
        assertEquals("a panel has the focus",false to false,service.press(own))
        ctrl.windowFocusChanged(true);ctrl.pause();settle()
        assertEquals("another application is in front",false to false,service.press(own))
        ctrl.resume();settle()
        assertEquals(true to true,service.press(own))
    }

    @Test fun theFilterIsOnlyAskedForWhileNovaIsInFront()=run {ctrl,service->
        assertTrue(service.filtering)
        ctrl.pause();assertFalse(service.filtering)
        ctrl.resume();assertTrue(service.filtering)
        ctrl.get().prefs.edit().remove(NovaNumberKey.ACTIVE).apply();NovaNumberKey.refresh();assertFalse(service.filtering)
    }

    @Test fun theKeyIsNotKeptWhenTheOptionIsOffOrTheShortcutIsReturned() {
        run(armed=false) {ctrl,service->
            assertEquals(false to false,service.press(remote()));assertEquals("home",ctrl.get().page)
        }
        run {ctrl,service->
            val a=ctrl.get()
            a.prefs.edit().putString("shortcut:k4056s240","native").apply()
            assertEquals(false to false,service.press(remote()));assertEquals("home",a.page)
            a.prefs.edit().putString("shortcut:k4056s240","guide").apply()
            assertEquals(true to true,service.press(remote()));assertEquals("tv:guide",a.page)
        }
    }

    @Test fun theRemotePageEnablesTheKeyAndOpensAccessibility()=run(armed=false) {ctrl,_->
        val a=ctrl.get();a.go("tv:remote");settle()
        val tile=a.ui.findViewWithTag<View>("opt:9")
        assertTrue(tile.performClick());settle()
        assertFalse(a.prefs.getBoolean(NovaNumberKey.ACTIVE,false))
        a.dialog!!.window!!.decorView.findViewWithTag<View>("menu:1").performClick();settle()
        assertTrue(a.prefs.getBoolean(NovaNumberKey.ACTIVE,false))
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS,shadowOf(app).nextStartedActivity?.action)
    }

    @Test fun aSelectedNumberKeyThatIsOffIsAnnounced() {
        app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear()
            .putBoolean("reduced",true).putBoolean(NovaNumberKey.ACTIVE,true).commit()
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            settle(assistNoticeDelayMs*2)
            assertTrue(requireNotNull(ShadowDialog.getLatestDialog()).isShowing)
        } finally { ctrl.pause().stop().destroy() }
    }
}
