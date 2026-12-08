package dev.plume

import android.content.ComponentCallbacks2

/**
 * The memory governor: one place that knows what NOVA holds and can rebuild, and what it gives back at each level. It
 * runs only when Android asks and never calls the collector. Pages that are not on screen are dropped by the activity
 * itself, which owns them.
 */
internal object NovaMemory {
    class Held(val fr:String,val en:String,val bytes:Long)

    /** What is held now, by category. A part of NOVA that was never used holds nothing and is not created to say so. */
    fun held(a:NovaHomeActivity):List<Held> =listOf(
        Held("Images décodées","Decoded pictures",a.art.memoryBytes.toLong()),
        Held("Fond animé","Moving wall",a.livingBytes),
        Held("Plans de relief","Depth planes",a.reliefBytes),
        Held("Logos NBA","NBA marks",a.logoBytes),
    )

    /** NOVA is off screen, from [ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN] up: only what a quick return needs stays. */
    fun hidden(a:NovaHomeActivity,level:Int) {
        a.art.trim(level>=ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        a.restBackdrop()
        a.trimLogos()
        a.releaseAccel()
        a.releaseDepth()
    }

    /** Android is short of memory while NOVA is in front: what is not on screen goes, the picture on screen stays. */
    fun low(a:NovaHomeActivity) {
        a.art.trim(false)
        a.trimLogos()
        a.releaseAccel()
        a.releaseDepth()
    }
}
