package dev.plume

import android.accessibilityservice.AccessibilityService
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.io.File
import java.time.Duration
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** NOVA says once that its selected Home assistance is off, and opens Accessibility. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaAssistNoticeTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private fun settle(ms:Long)=shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Before fun forget() { NovaHomeRedirect.announced=false;ShadowDialog.reset() }

    private fun withHome(armed:Boolean,block:(ActivityController<NovaHomeActivity>)->Unit) {
        app.getSharedPreferences("nova.v1",Context.MODE_PRIVATE).edit().clear()
            .putBoolean("reduced",true).putBoolean(NovaHomeRedirect.ACTIVE,armed).commit()
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try { settle(100);block(ctrl) } finally { ctrl.pause().stop().destroy() }
    }

    private fun shown():Dialog? = ShadowDialog.getLatestDialog()?.takeIf {it.isShowing}

    private fun texts(v:View):List<TextView> =
        if(v is TextView) listOf(v) else (v as? ViewGroup)?.let {g->(0 until g.childCount).flatMap {texts(g.getChildAt(it))}}.orEmpty()

    @Test fun aSelectedAssistanceThatIsOffIsAnnouncedAndOpensAccessibility()=withHome(armed=true) {
        assertNull("the system gets time to connect the assistance",shown())
        settle(assistNoticeDelayMs)
        val dialog=requireNotNull(shown())
        val root=requireNotNull(dialog.window).decorView
        val words=texts(root).map {it.text.toString()}
        assertTrue(words.toString(),"Assistance Accueil coupée" in words)
        val open=texts(root).first {it.text.toString()=="Ouvrir Accessibilité"}
        assertEquals("menu:0",open.tag)
        assertTrue("the first button has the focus",open.hasFocus())
        val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        File("build/reports/nova-views").apply {mkdirs()}.resolve("assist-off.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
        bitmap.recycle()
        open.performClick();settle(100)
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS,shadowOf(app).nextStartedActivity?.action)
    }

    @Test fun theNoticeShowsOnceForEachProcess()=withHome(armed=true) {ctrl->
        settle(assistNoticeDelayMs)
        requireNotNull(shown()).dismiss();settle(100)
        ctrl.pause().resume();settle(assistNoticeDelayMs*2)
        assertNull(shown())
    }

    @Test fun nothingShowsWhenTheAssistanceIsNotSelected()=withHome(armed=false) {
        settle(assistNoticeDelayMs*2)
        assertNull(shown())
    }

    @Test fun nothingShowsWhenNovaLeavesBeforeTheCheck()=withHome(armed=true) {ctrl->
        ctrl.pause();settle(assistNoticeDelayMs*2)
        assertNull(shown())
        assertFalse(NovaHomeRedirect.announced)
        ctrl.resume()
    }

    @Test fun nothingShowsWhenTheAssistanceIsConnected() {
        val service=Robolectric.buildService(NovaHomeRedirect::class.java).create()
        try {
            AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").apply {isAccessible=true}.invoke(service.get())
            withHome(armed=true) {
                settle(assistNoticeDelayMs*2)
                assertNull(shown())
            }
        } finally { service.destroy() }
    }
}
