package dev.plume

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import java.io.File

/** Runs only against a debug APK. D-pad delivery and display captures go through Android itself. */
class NovaHomeTest : Instrumentation() {
    private var mode:String?=null
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments);mode=arguments?.getString("mode"); start() }
    private fun installedDeviceCheck() {
        var problem:Throwable?=null
        val metrics=Bundle()
        try {
            val ctx=targetContext
            val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                .setClassName(ctx.packageName,"dev.plume.NovaHomeActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val a=startActivitySync(intent) as NovaHomeActivity
            fun waitPage(page:String){
                val end=SystemClock.uptimeMillis()+6000
                while(SystemClock.uptimeMillis()<end){
                    var ready=false
                    runOnMainSync {ready=a.page==page && a.ui.width>0 && a.ui.body.alpha==1f && a.ui.body.translationX==0f}
                    if(ready)return
                    SystemClock.sleep(30)
                }
                var state=""
                runOnMainSync { state="page=${a.page}, windowFocus=${a.hasWindowFocus()}" }
                error("Expected $page, observed $state")
            }
            waitPage("home")
            val access=a.checkSelfPermission("android.permission.READ_TV_LISTINGS")==android.content.pm.PackageManager.PERMISSION_GRANTED
            metrics.putString("listings_permission",access.toString())
            metrics.putString("local_history",a.history.enabled.toString())
            if(access && !a.prefs.getBoolean("private",false)){
                val signal=android.os.CancellationSignal()
                val netflix="com.netflix.ninja"
                metrics.putString("netflix_channels",runCatching {plumeChannels(a.contentResolver,a.packageName,signal).count {it.second==netflix}.toString()}.getOrDefault("unavailable"))
                metrics.putString("previews",a.tvProvider.previewCounts(signal).let {c->c.state+" "+c.apps})
                val watch=runCatching {
                    a.contentResolver.query(android.media.tv.TvContract.WatchNextPrograms.CONTENT_URI,arrayOf("package_name","watch_next_type"),null,null,null,signal)?.use {cursor->
                        var rows=0;var resumes=0
                        while(cursor.moveToNext())if(cursor.getString(0)==netflix) {rows++;if(!cursor.isNull(1) && cursor.getInt(1)==0)resumes++}
                        "$rows/$resumes"
                    }
                }.getOrNull()
                metrics.putString("netflix_watch_rows_continue",watch ?: "unavailable")
            }
            runOnMainSync {a.go("tv",true);a.go("nba",true);a.go("apps",true);a.go("home",true)}
            waitPage("home")
            runOnMainSync {a.ui.findViewWithTag<View>("nav:home").requestFocus()}
            sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT);waitPage("tv")
            runOnMainSync {check(a.currentFocus?.tag=="nav:tv")}
            sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_CENTER)
            runOnMainSync {check(a.currentFocus?.tag=="nav:tv")}
            sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
            runOnMainSync {check(a.currentFocus?.tag?.toString()?.startsWith("station:")==true)}
            runOnMainSync {a.go("home",restore="nav:home")}
            waitPage("home")
            metrics.putString("tab_right_ok_down","passed")
            if(a.homeItems().isNotEmpty()){
                val item=a.homeItems().first()
                runOnMainSync {check(a.ui.findViewWithTag<View>("card:"+item.stableKey).requestFocus())}
                SystemClock.sleep(280)
                runOnMainSync {
                    check(a.ui.chrome.translationY < -a.ui.px(109))
                    check(a.ui.findViewWithTag<View>("menu-hint").alpha==1f)
                    metrics.putString("extra_first",(item.source==NovaProgram.Source.SHORTCUT).toString())
                }
                sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_UP)
                SystemClock.sleep(300)
                runOnMainSync {check(a.currentFocus?.tag=="nav:home" && a.ui.chrome.translationY==0f)}
                metrics.putString("immersive_restore","passed")
            }
            sendKeyDownUpSync(KeyEvent.KEYCODE_TV_NUMBER_ENTRY)
            waitPage("tv:pad")
            fun press(d:String)=runOnMainSync {check(a.ui.findViewWithTag<View>("digit:"+d).performClick())}
            press("2");SystemClock.sleep(1700);press("1")
            runOnMainSync {check(a.live.pending=="21")}
            press("⌫");runOnMainSync {check(a.live.pending=="2")}
            sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            waitPage("home")
            runOnMainSync {
                check(a.currentFocus?.tag=="nav:home");check(a.hasWindowFocus())
                for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP))
                    check(a.dispatchKeyEvent(KeyEvent(action,KeyEvent.KEYCODE_GUIDE)))
            }
            waitPage("tv:guide")
            metrics.putString("guide_foreground_dispatch","opened")
            runOnMainSync {a.go("diag:display")}
            waitPage("diag:display")
            runOnMainSync {
                metrics.putString("window","${a.window.decorView.width}x${a.window.decorView.height}")
                metrics.putString("root","${a.ui.width}x${a.ui.height}")
                metrics.putString("canvas",a.lastCanvas)
                a.go("home")
            }
            waitPage("home")
            sendKeyDownUpSync(KeyEvent.KEYCODE_GUIDE)
            SystemClock.sleep(900)
            runOnMainSync {
                metrics.putString("guide_system_injection","page=${a.page}, windowFocus=${a.hasWindowFocus()}")
                if(a.hasWindowFocus()) a.go("home")
            }
        } catch(e:Throwable) {problem=e}
        metrics.putString("stream",problem?.stackTraceToString() ?: "OK: navigation, keypad, EPG and display")
        finish(if(problem==null) Activity.RESULT_OK else Activity.RESULT_CANCELED,metrics)
    }
    override fun onStart() {
        if(mode=="uhd"){surfaceProbe();return}
        if(mode=="tcl"){installedDeviceCheck();return}
        var a: NovaHomeActivity?=null
        var error: Throwable?=null
        try {
            val ctx=targetContext
            val i=Intent().setClassName(ctx.packageName,"dev.plume.NovaHomeActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("nova_scenario","cinema")
            val home=startActivitySync(i) as NovaHomeActivity
            a=home
            fun await(check: ()->Boolean) {
                val end=SystemClock.uptimeMillis()+20000
                while(SystemClock.uptimeMillis()<end) {
                    var ok=false; runOnMainSync { ok=check() }; if(ok) return
                    SystemClock.sleep(60)
                }
                error("TV view state timed out")
            }
            val dir=File(ctx.getExternalFilesDir(null),"visual-qa").apply { mkdirs() }
            fun snap(name: String) {
                waitForIdleSync(); SystemClock.sleep(400)
                val bitmap=checkNotNull(uiAutomation.takeScreenshot())
                File(dir,"$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }; bitmap.recycle()
            }
            await { home.loaded && home.feed.items.size==3 && home.ui.width>0 }
            runOnMainSync { home.ui.findViewWithTag<View>("card:"+home.selected!!.stableKey).requestFocus() }
            snap("home")
            sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
            for(n in 0..2) {
                if(n>0) sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT)
                await { home.currentFocus?.tag=="card:"+home.feed.items[n].stableKey && home.selected==home.feed.items[n] }
                snap("card-"+(n+1))
            }
            runOnMainSync { requireNotNull(home.currentFocus).performLongClick() }; snap("context-menu")
            sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            for(page in listOf("apps","settings","nba")) { runOnMainSync { home.go(page) }; snap(page) }
            runOnMainSync { home.go("tv") };snap("tv-catalogue")
            sendKeyDownUpSync(KeyEvent.KEYCODE_1)
            await { home.live.pending=="1" }
            sendKeyDownUpSync(KeyEvent.KEYCODE_5)
            await { home.live.attempt?.id=="lci" }
            sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            for(page in listOf("tv:pad","tv:guide","tv:remote")) {
                runOnMainSync {home.go(page)};snap(page.replace(':','-'))
            }
            for(mode in listOf("empty","missing","offline","denied")) {
                runOnMainSync { home.toggleDemo(mode) }; await { home.loaded }; snap(mode)
            }
            runOnMainSync { home.prefs.edit().putBoolean("glass",true).apply(); home.toggleDemo("cinema") }
            await { home.loaded }; snap("glass")
            runOnMainSync { home.prefs.edit().putBoolean("glass",false).apply() }
        } catch (e: Throwable) { error=e }
        finally { runOnMainSync { a?.finish() } }
        if(error!=null) sendStatus(-2, Bundle().apply { putString("stack",error.stackTraceToString()) })
        finish(if(error==null) Activity.RESULT_OK else Activity.RESULT_CANCELED,Bundle().apply {
            putString("stream",if(error==null) "\nOK (1 TV navigation suite)\n" else "\nFAILURE\n"+error.stackTraceToString())
        })
    }
}
