package dev.plume

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/** Replaced by the host tests, which cannot register an input device. */
internal var inputDevice:(KeyEvent)->InputDevice?={it.device}

/** The key code that this TCL firmware gives to the "123" key, outside the Android list. */
internal const val tclNumberKey=4056

/** The "123" key of the TCL RC933B: Linux scan code 240, with TCL's key code or with none. */
internal fun isNumberKey(e:KeyEvent):Boolean =
    (e.keyCode==tclNumberKey || e.keyCode==KeyEvent.KEYCODE_UNKNOWN) && fromRc933b(e)

/** Linux scan code 240 from the TCL RC933B remote, whatever Android key code TCL gives it. */
internal fun fromRc933b(e:KeyEvent):Boolean {
    if(e.scanCode!=240) return false
    val remote=inputDevice(e) ?: return false
    return remote.vendorId==0x0417 && remote.productId==0x0304 && remote.name.contains("RC933B",true)
}

/**
 * Optional. The NOVA window receives the "123" key without this service, but TCL then shows its own refusal
 * message as well. An accessibility key filter sees the key before that step. The filter is on only while
 * NOVA is in front. Only that key is kept; every other key goes on unchanged. No window event is requested.
 */
class NovaNumberKey : AccessibilityService() {
    companion object {
        const val ACTIVE="assist_number"
        private var service:NovaNumberKey?=null
        private var front:WeakReference<NovaHomeActivity>?=null
        val connected get()=service!=null
        internal fun front(a:NovaHomeActivity) { front=WeakReference(a);service?.listen() }
        internal fun left(a:NovaHomeActivity) { if(front?.get()===a) { front=null;service?.listen() } }
        /** The option changed while NOVA is in front. */
        internal fun refresh() { service?.listen() }
    }
    override fun onServiceConnected() { service=this;listen() }
    override fun onDestroy() {
        if(service===this) service=null
        super.onDestroy()
    }
    override fun onInterrupt() {}
    override fun onAccessibilityEvent(event:AccessibilityEvent?) {}
    /** Whether the service asks for keys at this moment. */
    internal var filtering=false
        private set
    private fun wanted()=front?.get()?.takeIf {it.prefs.getBoolean(ACTIVE,false)}
    override fun onKeyEvent(event:KeyEvent):Boolean = isNumberKey(event) && wanted()?.numberKey(event)==true
    private fun listen() {
        filtering=wanted()!=null
        val info=serviceInfo ?: return
        val filter=AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        val flags=if(filtering) info.flags or filter else info.flags and filter.inv()
        if(flags!=info.flags) { info.flags=flags;serviceInfo=info }
    }
}

/** The state of the option, then the choice between this TV's Accessibility screen and turning it off. */
internal fun NovaHomeActivity.numberKeyMenu() {
    val title=words("Message TCL sur 123","TCL message on 123")
    fun accessibility() { if(!launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) message(R.string.n_unavailable) }
    val close=getString(R.string.n_close) to {}
    if(!prefs.getBoolean(NovaNumberKey.ACTIVE,false)) {
        menu(title,getString(R.string.n_number_assist_description),listOf(close,
            words("Activer et ouvrir Accessibilité","Enable and open Accessibility") to {
                prefs.edit().putBoolean(NovaNumberKey.ACTIVE,true).apply();NovaNumberKey.refresh();draw();accessibility()
            }),bodyLines=10)
        return
    }
    val open=words("Ouvrir Accessibilité","Open Accessibility settings") to { accessibility() }
    val off=words("Désactiver","Disable") to { prefs.edit().remove(NovaNumberKey.ACTIVE).apply();NovaNumberKey.refresh();draw() }
    menu(title,if(NovaNumberKey.connected) words("La touche 123 répond sans le message de TCL tant que NOVA est à l’écran.","The 123 key works without the TCL message while NOVA is on screen.")
        else words("Dans Accessibilité, ouvrez Touche 123 NOVA et activez-la. Si elle paraît déjà active, désactivez-la puis réactivez-la.",
            "In Accessibility, open NOVA 123 key and turn it on. If it already looks on, turn it off, then on again."),
        if(NovaNumberKey.connected) listOf(close,off,open) else listOf(open,off,close))
}

internal fun NovaHomeActivity.numberKeyState()=when {
    !prefs.getBoolean(NovaNumberKey.ACTIVE,false)->words("Affiché","Shown")
    NovaNumberKey.connected->words("Masqué","Hidden")
    else->words("À autoriser","Needs access")
}
