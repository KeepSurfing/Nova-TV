package dev.plume

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal class NovaPanels(private val a: NovaHomeActivity) {
    private val u=a.ui
    private val prefs=a.prefs
    private fun t(id: Int)=a.getString(id)
    private val tabs=ArrayList<View>()
    private val rows=ArrayList<List<View>>()
    private lateinit var content: LinearLayout
    fun show() {
        u.setBackgroundColor(NovaDesign.obsidian)
        u.place(u,u.art().apply { setImageResource(R.drawable.nova_wall); alpha=.32f },0,0,1920,1080)
        tabs+=novaHeader(a)
        val title=when(a.page) { "nba"->R.string.n_nba; "apps"->R.string.n_apps; else->R.string.n_settings }
        u.place(u,u.label(t(title),66,NovaDesign.pearl,"sans-serif-light"),76,158,1730,86)
        val scroller=ScrollView(a).apply { isVerticalScrollBarEnabled=false; clipToPadding=false; isFocusable=false; setPadding(u.px(12),u.px(10),u.px(12),u.px(20)) }
        content=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL; clipChildren=false; clipToPadding=false }
        scroller.addView(content)
        u.place(u,scroller,64,276,1792,735)
        when(a.page) {
            "apps" -> library()
            "nba" -> sports()
            else -> settings()
        }
        u.linkRows(listOf(tabs)+rows)
        u.focus(a.focusKey,rows.firstOrNull()?.firstOrNull() ?: tabs.first { it.tag=="nav:"+a.page })
    }
    private fun line(text: String) {
        val label=u.label(text,26,NovaDesign.muted,lines=3)
        content.addView(label,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=u.px(24) })
    }
    private fun row(key: String, name: String, value: String="", action: () -> Unit) {
        val box=u.frame().apply { background=u.shape(if(prefs.getBoolean("glass",false)) 0x8A415366.toInt() else NovaDesign.slate,14) }
        u.place(box,u.label(name,27),25,0,790,72)
        u.place(box,u.label(value,24,NovaDesign.muted).apply { gravity=Gravity.RIGHT or Gravity.CENTER_VERTICAL },820,0,375,72)
        u.interactive(box,key,14,lift=false,click=action)
        box.contentDescription=listOf(name,value).filter(String::isNotBlank).joinToString(", ")
        content.addView(box,LinearLayout.LayoutParams(u.px(1220),u.px(72)).apply { bottomMargin=u.px(13) }); rows+=listOf(box)
    }
    private fun library() {
        if (a.apps.isEmpty()) line(t(R.string.n_no_apps))
        for(group in a.apps.chunked(5)) {
            val strip=LinearLayout(a).apply { clipToPadding=false; clipChildren=false }
            val tiles=group.map { app ->
                appTile(a,app,326,128,false).also { strip.addView(it,LinearLayout.LayoutParams(u.px(326),u.px(128)).apply { rightMargin=u.px(27) }) }
            }
            content.addView(strip,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=u.px(24) }); rows+=tiles
        }
    }
    private fun sports() {
        line(t(if (a.demo) R.string.n_nba_demo else R.string.n_nba_local))
        if (a.demo) {
            val fmt=DateTimeFormatter.ofPattern("EEE d MMM  ·  HH:mm",a.resources.configuration.locales[0]).withZone(ZoneId.systemDefault())
            for ((teams,utc) in NovaDemo.games()) line(teams+"     "+fmt.format(Instant.parse(utc)))
        }
        row("canal",t(R.string.n_canal)) { a.launchApp(preferredPackages[2]) }
    }
    private fun settings() {
        fun toggle(key: String, label: Int, default: Boolean=false, after: () -> Unit={a.draw()}) {
            val v=prefs.getBoolean(key,default)
            row(key,t(label),t(if(v) R.string.nova_enabled else R.string.nova_disabled)) { prefs.edit().putBoolean(key,!v).apply(); after() }
        }
        row("language",t(R.string.n_language),if(prefs.getString("language","fr")=="en") "English" else "Français") {
            a.menu(t(R.string.n_language),"",listOf("Français" to { prefs.edit().putString("language","fr").apply(); a.recreate() },
                "English" to { prefs.edit().putString("language","en").apply(); a.recreate() }))
        }
        row("theme",t(R.string.n_theme),t(if (prefs.getBoolean("glass",false)) R.string.n_glass else R.string.n_obsidian)) {
            prefs.edit().putBoolean("glass",!prefs.getBoolean("glass",false)).apply(); a.draw()
        }
        toggle("reduced",R.string.n_motion); toggle("clock",R.string.n_clock,true)
        toggle("private",R.string.n_privacy,after={a.privacyChanged()})
        row("publisher_art",t(R.string.n_network_art),t(if(a.online) R.string.nova_enabled else R.string.nova_disabled)) {
            if (prefs.getBoolean("publisher_art",false)) { prefs.edit().putBoolean("publisher_art",false).apply(); a.privacyChanged() }
            else a.menu(t(R.string.n_network_art),t(R.string.n_art_notice),listOf(t(R.string.n_enable) to { prefs.edit().putBoolean("publisher_art",true).apply(); a.privacyChanged() },t(R.string.n_close) to {}))
        }
        row("restore",t(R.string.n_restore)) { prefs.edit().remove(if(a.demo) "demo_hidden" else "hidden").apply(); a.read(); a.message(R.string.n_restored) }
        row("threshold",t(R.string.n_threshold),prefs.getInt("threshold",98).toString()+" %") {
            a.menu(t(R.string.n_threshold),"",listOf(95,98,100).map { n -> "$n %" to { prefs.edit().putInt("threshold",n).apply(); a.draw(); a.read() } })
        }
        row("refresh",t(R.string.n_refresh)) { a.read(); a.go("home") }
        if (!a.demo && a.checkSelfPermission("android.permission.READ_TV_LISTINGS")!=PackageManager.PERMISSION_GRANTED)
            row("permission",t(R.string.n_permission)) { a.requestPermissions(arrayOf("android.permission.READ_TV_LISTINGS"),1) }
        if (NovaDemo.available) row("demo",t(R.string.n_demo_mode),t(if(a.demo) R.string.nova_enabled else R.string.nova_disabled)) {
            val names=listOf(R.string.n_cinema,R.string.n_empty_case,R.string.n_missing,R.string.n_denied_case,R.string.n_offline,R.string.n_slow,R.string.n_long,R.string.n_invalid)
            val actions=NovaDemo.scenarios.zip(names).map { (mode,id) -> t(id) to { a.toggleDemo(mode) } }
            a.menu(t(R.string.n_demo_mode),"",listOf(t(R.string.n_real) to { a.toggleDemo("real") })+actions)
        }
        row("stock",t(R.string.n_stock)) {
            val i=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val homes=a.packageManager.queryIntentActivities(i,0).filter { it.activityInfo.packageName!=a.packageName && it.activityInfo.exported }
            if(homes.isEmpty()) a.message(R.string.n_unavailable) else a.menu(t(R.string.n_stock),"",homes.map { info ->
                info.loadLabel(a.packageManager).toString() to { if(!a.launch(Intent(i).setComponent(ComponentName(info.activityInfo.packageName,info.activityInfo.name)))) a.message(R.string.n_unavailable) }
            })
        }
        row("defaults",t(R.string.n_default_home)) { if (!a.launch(Intent(Settings.ACTION_HOME_SETTINGS))) a.message(R.string.n_unavailable) }
        row("system",t(R.string.n_system)) { if (!a.launch(Intent(Settings.ACTION_SETTINGS))) a.message(R.string.n_unavailable) }
    }
}
