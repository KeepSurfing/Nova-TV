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
 * On some TVs the system refuses to start NOVA for its assistances after a reboot or an update, while the
 * switch in Accessibility can still look on. It accepts the binding once NOVA runs: say how to restore it.
 */
internal fun NovaHomeActivity.warnAssistanceOff() {
    val home=prefs.getBoolean(NovaHomeRedirect.ACTIVE,false) && !NovaHomeRedirect.connected
    val number=prefs.getBoolean(NovaNumberKey.ACTIVE,false) && !NovaNumberKey.connected
    val apps=prefs.getBoolean(NovaAppKeys.ACTIVE,false) && !NovaAppKeys.connected
    if(NovaHomeRedirect.announced || !home && !number && !apps)return
    NovaHomeRedirect.announced=true
    val title=if(apps) words(if(home || number) "Assistances NOVA coupées" else "Touches applications coupées",
        if(home || number) "NOVA assistances are off" else "App keys service is off") else when {
        home && number->words("Assistances NOVA coupées","NOVA assistances are off")
        home->words("Assistance Accueil coupée","Home assistance is off")
        else->words("Service Touche 123 coupé","123 key service is off")
    }
    val body=if(apps) {
        val fr=listOfNotNull("Assistance Accueil NOVA".takeIf {home},"Touche 123 NOVA".takeIf {number},"Touches applications NOVA")
        val en=listOfNotNull("NOVA Home assistance".takeIf {home},"NOVA 123 key".takeIf {number},"NOVA app keys")
        words("Les touches Netflix, Prime et YouTube n’ouvrent plus rien depuis NOVA. Dans Accessibilité, ouvrez ${fr.joinToString(", ")} : désactivez puis réactivez chacune, même si elle paraît active.",
            "The Netflix, Prime and YouTube keys no longer open anything from NOVA. In Accessibility, open ${en.joinToString(", ")}: turn each off, then on again, even if it looks on.")
    } else when {
        home && number->words("La touche Accueil ne ramène plus à NOVA et TCL affiche de nouveau son message sur 123. Dans Accessibilité, ouvrez Assistance Accueil NOVA puis Touche 123 NOVA : désactivez puis réactivez chacune, même si elle paraît active.",
            "The Home button no longer returns to NOVA, and TCL shows its message on 123 again. In Accessibility, open NOVA Home assistance and NOVA 123 key: turn each off, then on again, even if it looks on.")
        home->words("La touche Accueil ne ramène plus à NOVA. Dans Accessibilité, ouvrez Assistance Accueil NOVA, désactivez-la puis réactivez-la, même si elle paraît active.",
            "The Home button no longer returns to NOVA. In Accessibility, open NOVA Home assistance, turn it off, then turn it on again, even if it looks on.")
        else->words("La touche 123 ouvre encore le pavé, mais TCL affiche de nouveau son message. Dans Accessibilité, ouvrez Touche 123 NOVA, désactivez-la puis réactivez-la, même si elle paraît active.",
            "The 123 key still opens the keypad, but TCL shows its message again. In Accessibility, open NOVA 123 key, turn it off, then turn it on again, even if it looks on.")
    }
    menu(title,body,
        listOf(words("Ouvrir Accessibilité","Open Accessibility settings") to {
            if(!launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) message(R.string.n_unavailable)
        },getString(R.string.n_close) to {}))
}
