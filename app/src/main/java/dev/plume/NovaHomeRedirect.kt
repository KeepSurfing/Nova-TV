package dev.plume

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/** Only the stock Home activity is eligible. No window retrieval or key filtering. */
class NovaHomeRedirect : AccessibilityService() {
    companion object {
        const val STOCK="com.google.android.apps.tv.launcherx"
        const val ACTIVE="assist_home"
        internal fun freshHomeEvent(eventTime:Long, handledThrough:Long, uptime:Long)=
            eventTime>handledThrough && uptime-eventTime in 0..250
        var connected=false
            private set
        /** The notice about a cut assistance shows once for each NOVA process. */
        var announced=false
    }
    private var handledThrough=-1L
    override fun onServiceConnected(){ connected=true }
    override fun onDestroy(){
        connected=false
        super.onDestroy()
    }
    override fun onInterrupt() {}
    override fun onAccessibilityEvent(event:AccessibilityEvent?) {
        if(event?.eventType!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.packageName?.toString()!=STOCK || event.className?.toString()!="$STOCK.home.HomeActivity")return
        val uptime=SystemClock.uptimeMillis()
        // No delay after standby: the stock Home can appear by itself there, and a later Home press on it
        // sends no new window event. Its first appearance is the only chance to open NOVA.
        if(SystemClock.elapsedRealtime()<90000 || !freshHomeEvent(event.eventTime,handledThrough,uptime))return
        if(!getSharedPreferences("nova.v1",MODE_PRIVATE).getBoolean(ACTIVE,false) ||
            getSystemService(PowerManager::class.java)?.isInteractive!=true ||
            getSystemService(KeyguardManager::class.java)?.isKeyguardLocked!=false ||
            Settings.Global.getInt(contentResolver,Settings.Global.DEVICE_PROVISIONED,0)!=1 ||
            Settings.Secure.getInt(contentResolver,"user_setup_complete",0)!=1)return
        val home=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(this,NovaHomeActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {startActivity(home)}.onSuccess { handledThrough=uptime }
    }
}

internal const val assistNoticeDelayMs=2000L

/**
 * On some TVs the system refuses to start NOVA for its assistance after a reboot or an update, while the
 * switch in Accessibility can still look on. It accepts the binding once NOVA runs: say how to restore it.
 */
internal fun NovaHomeActivity.warnAssistanceOff() {
    if(NovaHomeRedirect.announced || NovaHomeRedirect.connected || !prefs.getBoolean(NovaHomeRedirect.ACTIVE,false))return
    NovaHomeRedirect.announced=true
    menu(words("Assistance Accueil coupée","Home assistance is off"),
        words("La touche Accueil ne ramène plus à NOVA. Dans Accessibilité, ouvrez Assistance Accueil NOVA, désactivez-la puis réactivez-la, même si elle paraît active.",
            "The Home button no longer returns to NOVA. In Accessibility, open NOVA Home assistance, turn it off, then turn it on again, even if it looks on."),
        listOf(words("Ouvrir Accessibilité","Open Accessibility settings") to {
            if(!launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) message(R.string.n_unavailable)
        },getString(R.string.n_close) to {}))
}
