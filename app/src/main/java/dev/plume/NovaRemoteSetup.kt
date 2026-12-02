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
    val isHome get()=defaultHome==a.packageName || (Build.VERSION.SDK_INT>=29 && roleAvailable && roles()?.isRoleHeld(RoleManager.ROLE_HOME)==true)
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
    fun native(){reset();a.prefs.edit().remove("youtube_key").apply();a.draw()}
    fun safeKey(k:Int)=k in KeyEvent.KEYCODE_PROG_RED..KeyEvent.KEYCODE_PROG_BLUE ||
        k in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 || Build.VERSION.SDK_INT>=33 && k in KeyEvent.KEYCODE_VIDEO_APP_1..KeyEvent.KEYCODE_VIDEO_APP_8
    fun key(e:KeyEvent):Boolean {
        if(a.live.recording || !safeKey(e.keyCode) || e.isPrintingKey || a.currentFocus is android.widget.EditText) return false
        val id=Remap.id(e);val press=e.deviceId to id
        if(e.action==KeyEvent.ACTION_DOWN){
            if(press==held) return true
            val learnHere=learning && a.page=="settings:youtube"
            if(held!=null || e.isCanceled || e.repeatCount!=0 || (!learnHere && mapping!=id)) return false
            held=press;captured=learnHere;return true
        }
        if(e.action!=KeyEvent.ACTION_UP || press!=held) return false
        held=null
        val assign=captured;captured=false
        if(e.isCanceled) return true
        if(assign){
            learning=false
            a.menu("YouTube",KeyEvent.keyCodeToString(e.keyCode),listOf(
                a.words("Associer à YouTube dans NOVA","Assign to YouTube inside NOVA") to {
                    a.prefs.edit().putString("youtube_key",id).apply();a.draw()
                }, a.getString(R.string.n_close) to {a.draw()}))
        } else a.launchApp(YOUTUBE)
        return true
    }
}
