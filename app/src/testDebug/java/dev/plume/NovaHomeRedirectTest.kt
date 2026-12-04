package dev.plume

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The stock Home can appear by itself after standby, and a later Home press on it sends no new event. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class NovaHomeRedirectTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private val home="${NovaHomeRedirect.STOCK}.home.HomeActivity"

    private fun withService(armed:Boolean=true,block:NovaHomeRedirect.()->Unit) {
        app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear().putBoolean(NovaHomeRedirect.ACTIVE,armed).commit()
        Settings.Global.putInt(app.contentResolver,Settings.Global.DEVICE_PROVISIONED,1)
        Settings.Secure.putInt(app.contentResolver,"user_setup_complete",1)
        // Past the boot delay.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(5))
        val ctrl=Robolectric.buildService(NovaHomeRedirect::class.java).create()
        try {
            AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible=true }.invoke(ctrl.get())
            ctrl.get().block()
        } finally { ctrl.destroy() }
    }

    private fun NovaHomeRedirect.window(name:String) {
        val event=AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        event.packageName=NovaHomeRedirect.STOCK
        event.className=name
        event.eventTime=SystemClock.uptimeMillis()
        onAccessibilityEvent(event)
    }

    private fun wake() {
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun opened()=shadowOf(app).nextStartedActivity?.component?.className

    @Test fun stockHomeJustAfterStandbyOpensNova()=withService {
        wake()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100))
        window(home)
        assertEquals(NovaHomeActivity::class.java.name,opened())
    }

    @Test fun otherStockScreensStayAfterStandby()=withService {
        wake()
        window("${NovaHomeRedirect.STOCK}.coreservices.bootmode.DispatchActivity")
        window("${NovaHomeRedirect.STOCK}.dashboard.DashboardHandler")
        assertNull(opened())
    }

    @Test fun stockHomeStaysWhenTheOptionIsOff()=withService(armed=false) {
        wake()
        window(home)
        assertNull(opened())
    }
}
