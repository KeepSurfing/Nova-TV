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
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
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
            runOnMainSync { home.ui.findViewWithTag<View>("hero").requestFocus() }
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
