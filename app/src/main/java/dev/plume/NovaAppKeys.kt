package dev.plume

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/** The Netflix and Prime Video key codes that this TCL firmware gives outside the Android list (read on 9 December). */
internal const val tclNetflixKey=4062
internal const val tclPrimeKey=4099

/**
 * The three application keys of the TCL RC933B, all on Linux scan code 240. TCL hands them to the stock launcher,
 * which Android 14 stops from starting an activity while another application holds the Home role. The package
 * is the default action; a shortcut learned in NOVA for the same key replaces it, "native" gives the key back.
 */
internal fun appKeyPackage(e:KeyEvent):String? {
    val pkg=when(e.keyCode) {
        tclNetflixKey->"com.netflix.ninja"
        tclPrimeKey->"com.amazon.amazonvideo.livingroom"
        KeyEvent.KEYCODE_BUTTON_3->NovaRemoteSetup.YOUTUBE
        else->return null
    }
    return pkg.takeIf {fromRc933b(e)}
}

/**
 * Optional, separate from the 123 key service. Without it the three keys do nothing while NOVA is the Home app.
 * The filter is on only while NOVA is in front. Only these three keys of this remote are kept; every other key
 * goes on unchanged. No window event or content is requested.
 */
class NovaAppKeys : AccessibilityService() {
    companion object {
        const val ACTIVE="assist_apps"
        private var service:NovaAppKeys?=null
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
    override fun onKeyEvent(event:KeyEvent):Boolean = appKeyPackage(event)!=null && wanted()?.appKey(event)==true
    private fun listen() {
        filtering=wanted()!=null
        val info=serviceInfo ?: return
        val filter=AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        val flags=if(filtering) info.flags or filter else info.flags and filter.inv()
        if(flags!=info.flags) { info.flags=flags;serviceInfo=info }
    }
}

/** The key whose press started an application: its repeats and its release belong to that press. */
private var appKeyHeld:Int?=null

/** An application key taken from the system by the filter: only for the focused NOVA window, never during the key test. */
internal fun NovaHomeActivity.appKey(e:KeyEvent):Boolean {
    val pkg=appKeyPackage(e) ?: return false
    if(!hasWindowFocus() || live.recording) return false
    val action=appKeyAction(KeyIdentity.id(e),pkg)
    if(action=="native") return false
    when(e.action) {
        KeyEvent.ACTION_DOWN->{
            if(e.repeatCount!=0) return appKeyHeld==e.keyCode
            appKeyHeld=e.keyCode;remote.perform(action)
        }
        KeyEvent.ACTION_UP->{ if(appKeyHeld!=e.keyCode) return false;appKeyHeld=null }
        else->return false
    }
    return true
}

/** The three keys: the scan code is the same for all of them, so each is named by its Android key identity. */
internal val appKeyList=listOf(
    Triple("Netflix",KeyIdentity.id(tclNetflixKey,240),"com.netflix.ninja"),
    Triple("Prime Video",KeyIdentity.id(tclPrimeKey,240),"com.amazon.amazonvideo.livingroom"),
    Triple("YouTube",KeyIdentity.id(KeyEvent.KEYCODE_BUTTON_3,240),NovaRemoteSetup.YOUTUBE))

/** What a key does now: the application it opens, the action learned in NOVA, or the system. */
internal fun NovaHomeActivity.appKeyAction(id:String,pkg:String)=prefs.getString("shortcut:$id",null) ?: pkg

/** The key's own application is named by the key when the application list does not know it yet. */
private fun NovaHomeActivity.appKeyLabel(action:String,name:String,pkg:String)=when(action) {
    "native"->words("Système","System")
    pkg->apps.find {it.pkg==pkg}?.label ?: name
    else->remote.label(action)
}

/** The state of the option, then the choice between this TV's Accessibility screen and turning it off. */
internal fun NovaHomeActivity.appKeysMenu() {
    val title=words("Touches Netflix, Prime, YouTube","Netflix, Prime, YouTube keys")
    fun accessibility() { if(!launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) message(R.string.n_unavailable) }
    val close=getString(R.string.n_close) to {}
    val armed=prefs.getBoolean(NovaAppKeys.ACTIVE,false)
    if(!armed) {
        // The service can already be on in Accessibility: only NOVA's own option is missing, so Accessibility stays closed.
        val enable=if(NovaAppKeys.connected) words("Activer","Enable") to {
            prefs.edit().putBoolean(NovaAppKeys.ACTIVE,true).apply();NovaAppKeys.refresh();draw();appKeysMenu()
        } else words("Activer et ouvrir Accessibilité","Enable and open Accessibility") to {
            prefs.edit().putBoolean(NovaAppKeys.ACTIVE,true).apply();NovaAppKeys.refresh();draw();accessibility()
        }
        menu(title,getString(R.string.n_app_keys_description),listOf(close,enable),bodyLines=10)
        return
    }
    val open=words("Ouvrir Accessibilité","Open Accessibility settings") to { accessibility() }
    val off=words("Désactiver","Disable") to { prefs.edit().remove(NovaAppKeys.ACTIVE).apply();NovaAppKeys.refresh();draw() }
    if(!NovaAppKeys.connected) {
        menu(title,words("Dans Accessibilité, ouvrez Touches applications NOVA et activez-la. Si elle paraît déjà active, désactivez-la puis réactivez-la.",
            "In Accessibility, open NOVA app keys and turn it on. If it already looks on, turn it off, then on again."),listOf(open,off,close))
        return
    }
    val keys=appKeyList.map {(name,id,pkg)->
        val action=appKeyAction(id,pkg)
        (name+"   →   "+appKeyLabel(action,name,pkg)) to {appKeyMenu(name,id,pkg)}
    }
    menu(title,words("Chaque touche ouvre son application tant que NOVA est à l’écran. Choisissez une touche pour changer son action.",
        "Each key opens its application while NOVA is on screen. Choose a key to change its action."),keys+listOf(off,open,close),bodyLines=3)
}

/** One key: test its action, give it another, return it to the system or restore the application. */
internal fun NovaHomeActivity.appKeyMenu(name:String,id:String,pkg:String) {
    val action=appKeyAction(id,pkg)
    menu(name,words("Action actuelle : ","Current action: ")+(if(action=="native") words("la touche reste au système","the key stays with the system") else appKeyLabel(action,name,pkg)),listOf(
        words("Tester","Test") to {if(action!="native") remote.perform(action)},
        words("Changer l’action","Change action") to {remote.choose(id)},
        words("Rendre la touche au système","Return key to system") to {prefs.edit().putString("shortcut:$id","native").apply();draw();appKeysMenu()},
        words("Rétablir l’application d’origine","Restore the application") to {prefs.edit().remove("shortcut:$id").apply();draw();appKeysMenu()},
        getString(R.string.n_close) to {}))
}

internal fun NovaHomeActivity.appKeysState()=when {
    !prefs.getBoolean(NovaAppKeys.ACTIVE,false)->if(NovaAppKeys.connected) words("Service actif, option coupée","Service on, option off") else words("Inactives","Off")
    NovaAppKeys.connected->words("Actives","On")
    else->words("À autoriser","Needs access")
}
