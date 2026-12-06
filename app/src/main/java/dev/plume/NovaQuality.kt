package dev.plume

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window

/** How much visual work NOVA may do. Each level includes the one before it. */
internal enum class FxLevel {
    /** Focus, text and pictures. No decoration. */
    ESSENTIAL,
    /** Light glass, soft focus emphasis, cinematic lighting. What NOVA already does. */
    BALANCED,
    /** Layered depth and the subtle movement of the wall. */
    SPATIAL,
    /** Only the Quality Lab turns it on. */
    EXPERIMENTAL;
}

/** The household's choice in Settings, "Qualité des effets visuels". */
internal enum class FxSetting(val key:String) {
    AUTO("auto"),ECONOMY("economy"),BALANCED("balanced"),IMMERSIVE("immersive");
    companion object {fun of(key:String?)=entries.firstOrNull {it.key==key} ?: AUTO}
}

/** What was measured over a stretch of interaction. */
internal class FrameWindow(val frames:Int,val slow:Int,val p95Ms:Float,val budgetMs:Float) {
    val jank:Float get()=if(frames==0) 0f else slow.toFloat()/frames
}

/**
 * Moves the automatic level with hysteresis. A level is given up after two bad windows in a row and taken back only after
 * five good ones, more after a drop and not before [recoverAfterMs]. It never goes above SPATIAL and never below ESSENTIAL,
 * and starts at BALANCED. Windows with too few frames say nothing.
 */
internal class FxPolicy(private val minFrames:Int=45,private val recoverAfterMs:Long=30_000L) {
    var level=FxLevel.BALANCED;private set
    private var bad=0
    private var good=0
    private var needed=5
    private var changedAt=Long.MIN_VALUE/2

    private fun isBad(w:FrameWindow)=w.jank>.08f || w.p95Ms>w.budgetMs*1.5f
    private fun isGood(w:FrameWindow)=w.jank<.02f && w.p95Ms<=w.budgetMs*1.1f

    /** Returns the new level when it changed. */
    fun observe(w:FrameWindow,nowMs:Long,ceiling:FxLevel=FxLevel.SPATIAL):FxLevel? {
        val before=level
        if(level>ceiling) level=ceiling
        if(w.frames>=minFrames) {
            when {
                isBad(w) -> {good=0;if(++bad>=2 && level>FxLevel.ESSENTIAL) {level=FxLevel.entries[level.ordinal-1];bad=0;needed=8;changedAt=nowMs}}
                isGood(w) -> {bad=0;if(++good>=needed && nowMs-changedAt>=recoverAfterMs && level<ceiling && level<FxLevel.SPATIAL) {
                    level=FxLevel.entries[level.ordinal+1];good=0;needed=5;changedAt=nowMs}}
                else -> {bad=0;good=0}
            }
        }
        return if(level!=before) level else null
    }
}

/** What the device says it can draw. Presence of a feature is not a measure of what it costs on this TV. */
internal data class FxCapabilities(
    val sdk:Int,
    /** AGSL runtime shaders, API 33. */
    val runtimeShader:Boolean,
    /** RenderEffect blur, API 31. NOVA uses none: it would blur the whole window. */
    val renderEffect:Boolean,
    val lowRam:Boolean,
    val memoryClassMb:Int,
    val refreshHz:Float,
) {
    /** The highest level this device is allowed to reach by itself. */
    val ceiling:FxLevel get()=if(lowRam || memoryClassMb<96) FxLevel.ESSENTIAL else FxLevel.SPATIAL

    companion object {
        fun probe(c:Context,refreshHz:Float):FxCapabilities {
            val memory=c.getSystemService(ActivityManager::class.java)
            return FxCapabilities(Build.VERSION.SDK_INT,Build.VERSION.SDK_INT>=33,Build.VERSION.SDK_INT>=31,memory.isLowRamDevice,memory.memoryClass,refreshHz)
        }

        /** Builds a trivial AGSL shader to learn whether the platform accepts one. Nothing is drawn. */
        fun shaderProbe():String {
            if(Build.VERSION.SDK_INT<33) return "absent"
            return runCatching {android.graphics.RuntimeShader("half4 main(float2 c){return half4(0.5);}");"compiled"}.getOrElse {"refused: "+it.javaClass.simpleName}
        }
    }
}

/** Resolves the household's setting and the automatic policy into one level. */
internal object FxResolve {
    fun level(setting:FxSetting,auto:FxLevel,lab:Boolean,caps:FxCapabilities?):FxLevel {
        val ceiling=caps?.ceiling ?: FxLevel.SPATIAL
        val wanted=when(setting) {
            FxSetting.ECONOMY -> FxLevel.ESSENTIAL
            FxSetting.BALANCED -> FxLevel.BALANCED
            FxSetting.IMMERSIVE -> if(lab) FxLevel.EXPERIMENTAL else FxLevel.SPATIAL
            FxSetting.AUTO -> auto
        }
        // A device that cannot afford more is held back unless the household asked for it by name.
        return if(setting==FxSetting.AUTO && wanted>ceiling) ceiling else wanted
    }
}

/**
 * Feeds the policy from real frame times, only while the remote is in use: it listens from a key press until 2 s after the
 * last one, and never in the background or at rest. Frames and the 95th percentile are kept in memory, never written down.
 */
internal class NovaFx(private val a:NovaHomeActivity) {
    val policy=FxPolicy()
    val motion=NovaMotion {a.motionAllowed()}
    val capabilities by lazy {FxCapabilities.probe(a,a.windowManager.defaultDisplay.refreshRate)}
    var windows=0;private set
    var last:FrameWindow?=null;private set

    val setting:FxSetting get()=FxSetting.of(a.prefs.getString("fx_quality","auto"))
    val level:FxLevel get()=FxResolve.level(setting,policy.level,a.prefs.getBoolean("fx_lab",false),capabilities)

    private val handler=Handler(Looper.getMainLooper())
    private var listener:Window.OnFrameMetricsAvailableListener?=null
    private val sample=FloatArray(256)
    private var count=0
    private var slow=0
    private var budgetMs=16.7f
    private var startedAt=0L
    private val close=Runnable {finish()}

    /** Called for every key. A no-op unless the level follows the measurements. */
    fun touch() {
        if(setting!=FxSetting.AUTO) return
        val now=android.os.SystemClock.uptimeMillis()
        if(listener==null) begin(now) else if(now-startedAt>5_000L) {finish();begin(now)}
        handler.removeCallbacks(close);handler.postDelayed(close,2_000L)
    }

    private fun begin(now:Long) {
        count=0;slow=0;startedAt=now
        val hz=a.windowManager.defaultDisplay.refreshRate.takeIf {it>0f} ?: 60f
        budgetMs=1000f/hz
        listener=Window.OnFrameMetricsAvailableListener {_,metrics,_->
            val ms=metrics.getMetric(FrameMetrics.TOTAL_DURATION)/1e6f
            if(count<sample.size) sample[count]=ms
            count++;if(ms>budgetMs) slow++
        }.also {a.window.addOnFrameMetricsAvailableListener(it,handler)}
    }

    /** Ends the window and gives it to the policy. */
    fun finish() {
        handler.removeCallbacks(close)
        listener?.let {a.window.removeOnFrameMetricsAvailableListener(it)};listener=null
        val n=minOf(count,sample.size)
        if(n==0) return
        val sorted=sample.copyOf(n).also {it.sort()}
        val window=FrameWindow(count,slow,sorted[((n-1)*0.95f).toInt()],budgetMs)
        last=window;windows++
        policy.observe(window,android.os.SystemClock.uptimeMillis(),capabilities.ceiling)
    }

    fun pause() {finish()}
}
