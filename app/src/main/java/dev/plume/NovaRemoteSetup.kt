package dev.plume

import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent

internal class NovaRemoteSetup(private val a:NovaHomeActivity) {
    companion object { const val YOUTUBE="com.google.android.youtube.tv" }
    private val homeIntent get()=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    private fun roles()=if(Build.VERSION.SDK_INT>=29) a.getSystemService(RoleManager::class.java) else null
    val roleAvailable get()=Build.VERSION.SDK_INT>=29 && roles()?.isRoleAvailable(RoleManager.ROLE_HOME)==true
    val defaultHome get()=a.packageManager.resolveActivity(homeIntent,PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    val holdsHomeRole get()=Build.VERSION.SDK_INT>=29 && roleAvailable && roles()?.isRoleHeld(RoleManager.ROLE_HOME)==true
    val isHome get()=defaultHome==a.packageName
    val candidates get()=a.packageManager.queryIntentActivities(homeIntent,PackageManager.MATCH_DEFAULT_ONLY).map {it.activityInfo.packageName}
    val stockAvailable get()="com.google.android.apps.tv.launcherx" in candidates
    fun systemHome() {
        if(!a.launch(Intent(Settings.ACTION_HOME_SETTINGS)) && !a.launch(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)))
            if(!a.launch(Intent(Settings.ACTION_SETTINGS))) a.message(R.string.n_unavailable)
    }
    fun configureHome() {
        if(Build.VERSION.SDK_INT>=29 && roleAvailable && roles()?.isRoleHeld(RoleManager.ROLE_HOME)!=true) {
            val request=runCatching {roles()?.createRequestRoleIntent(RoleManager.ROLE_HOME)}.getOrNull()
            if(request!=null && runCatching {a.startActivityForResult(request,683);true}.getOrDefault(false)) return
        }
        systemHome()
    }
    fun testHome(){ if(!a.launch(homeIntent)) a.message(R.string.n_unavailable) }
    val mapping get()=a.prefs.getString("youtube_key",null)
    var learning=false
        private set
    private var held:Pair<Int,String>?=null
    private var captured=false
    fun learn(){reset();learning=true;a.draw()}
    fun reset(){held=null;captured=false;learning=false}
    /** Same as reset() but keeps an ongoing learning session. Audit B3. */
    fun releaseKeys(){held=null;captured=false}
    fun native(){reset();a.prefs.edit().remove("youtube_key").apply();a.draw()}
    fun safeKey(k:Int)=k==KeyEvent.KEYCODE_TV_NUMBER_ENTRY || k==KeyEvent.KEYCODE_GUIDE ||
        Build.VERSION.SDK_INT>=34 && k in KeyEvent.KEYCODE_MACRO_1..KeyEvent.KEYCODE_MACRO_4 || k in KeyEvent.KEYCODE_PROG_RED..KeyEvent.KEYCODE_PROG_BLUE ||
        k in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 || Build.VERSION.SDK_INT>=33 && k in KeyEvent.KEYCODE_VIDEO_APP_1..KeyEvent.KEYCODE_VIDEO_APP_8
    private val prefix="shortcut:"
    val assigned get()=a.prefs.all.keys.filter {it.startsWith(prefix)}.sorted()
    fun label(action:String)=when(action) {
        "zap"->"NOVA Zapping"
        "pad"->a.words("Pavé numérique","Number pad")
        "guide"->a.words("Guide TV","TV guide")
        "tv"->"NOVA Live"
        "native"->a.words("Commande native","Native shortcut")
        else->a.apps.find {it.pkg==action}?.label ?: action
    }
    fun perform(action:String) {
        when(action){
            "zap"->a.zapping.toggle()
            "pad"->a.go("tv:pad")
            "guide"->a.go("tv:guide")
            "tv"->a.go("tv",fromTab=true)
            "native"->Unit
            else->a.launchApp(action)
        }
    }
    internal fun choose(id:String) {
        fun save(action:String){
            val edit=a.prefs.edit().putString(prefix+id,action)
            if(mapping==id) edit.remove("youtube_key")
            edit.apply();a.draw()
        }
        val choices=listOf("zap","pad","guide","tv","native").map {value->label(value) to {save(value)}}.toMutableList()
        choices+=a.words("Application installée","Installed application") to {
            val apps=a.apps.filter {it.component!=null && it.pkg!=a.packageName}
            a.menu(label("tv"),"",apps.map {app->app.label to {save(app.pkg)}}+
                (a.getString(R.string.n_close) to {}))
        }
        a.menu(a.words("Action du raccourci","Shortcut action"),id,choices)
    }
    fun manage(pref:String) {
        val action=a.prefs.getString(pref,"native") ?: "native"
        a.menu(label(action),pref.removePrefix(prefix),listOf(
            a.words("Tester","Test") to {perform(action)},
            a.words("Changer l’action","Change action") to {choose(pref.removePrefix(prefix))},
            a.words("Rendre la touche au système","Return key to system") to {a.prefs.edit().putString(pref,"native").apply();a.draw()},
            a.words("Rétablir le réglage initial","Restore default") to {a.prefs.edit().remove(pref).apply();a.draw()}))
    }
    private fun action(id:String,k:Int):String? = a.prefs.getString(prefix+id,null) ?: when {
        mapping==id -> YOUTUBE
        !a.prefs.getBoolean("tv_keys",true) -> null
        // Since 0.10.0 the number key opens NOVA Zapping unless the keypad is chosen in its settings.
        k==KeyEvent.KEYCODE_TV_NUMBER_ENTRY -> if(a.prefs.getString("zap_key","zap")=="pad") "pad" else "zap"
        k==KeyEvent.KEYCODE_GUIDE -> "guide"
        else -> null
    }
    /** The number key, or any key given to NOVA Zapping: pressed again on the row, it opens the keypad. */
    fun opensZapping(e:KeyEvent)=isNumberKey(e) || e.keyCode==KeyEvent.KEYCODE_TV_NUMBER_ENTRY ||
        safeKey(e.keyCode) && action(KeyIdentity.id(e),e.keyCode)=="zap"
    fun key(e:KeyEvent):Boolean {
        val physical=isNumberKey(e)
        if(a.live.recording || (!physical && !safeKey(e.keyCode)) || e.isPrintingKey || a.currentFocus is android.widget.EditText) return false
        val id=KeyIdentity.id(e);val press=e.deviceId to id
        val mappedKey=if(physical) KeyEvent.KEYCODE_TV_NUMBER_ENTRY else e.keyCode
        if(e.action==KeyEvent.ACTION_DOWN){
            if(press==held) return true
            val learnHere=learning && a.page in setOf("settings:youtube","settings:shortcuts")
            if(held!=null || e.isCanceled || e.repeatCount!=0 || (!learnHere && action(id,mappedKey) in listOf(null,"native"))) return false
            held=press;captured=learnHere;return true
        }
        if(e.action!=KeyEvent.ACTION_UP || press!=held) return false
        held=null
        val assign=captured;captured=false
        if(e.isCanceled) return true
        if(assign){
            learning=false
            if(a.page=="settings:shortcuts") {choose(id);return true}
            a.menu("YouTube",KeyEvent.keyCodeToString(e.keyCode),listOf(
                a.words("Associer à YouTube dans NOVA","Assign to YouTube inside NOVA") to {
                    a.prefs.edit().putString("youtube_key",id).remove(prefix+id).apply();a.draw()
                }, a.getString(R.string.n_close) to {a.draw()}))
        } else action(id,mappedKey)?.let(::perform)
        return true
    }
}

internal object KeyIdentity {
    fun id(e: KeyEvent) = id(e.keyCode, e.scanCode)

    internal fun id(keyCode: Int, scanCode: Int) = when {
        keyCode == KeyEvent.KEYCODE_UNKNOWN -> "s$scanCode"
        scanCode != 0 -> "k${keyCode}s$scanCode"
        else -> "k$keyCode"
    }
}
