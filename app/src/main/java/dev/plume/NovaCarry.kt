package dev.plume

import android.view.View
import kotlin.math.min

/** Where a view must start, moved and shrunk evenly about its centre, to cover another view. */
internal class Carry(val dx:Float,val dy:Float,val scale:Float)

internal object NovaCarry {
    /** The least a carried view may shrink to: below it the source is only a point. */
    const val smallest=.15f

    fun between(sx:Float,sy:Float,sw:Float,sh:Float,tx:Float,ty:Float,tw:Float,th:Float):Carry? {
        if(sw<=0f || sh<=0f || tw<=0f || th<=0f) return null
        return Carry((sx+sw/2f)-(tx+tw/2f),(sy+sh/2f)-(ty+th/2f),min(sw/tw,sh/th).coerceIn(smallest,1f))
    }

    /** Both views are measured on the screen, so that they may live in two windows (a dialog opened over a page). [target] has no transform of its own. */
    fun between(source:View,target:View):Carry? {
        if(!source.isAttachedToWindow || !target.isAttachedToWindow || source.width<=0 || target.width<=0) return null
        val s=IntArray(2);val t=IntArray(2)
        source.getLocationOnScreen(s);target.getLocationOnScreen(t)
        return between(s[0].toFloat(),s[1].toFloat(),source.width*source.scaleX,source.height*source.scaleY,t[0].toFloat(),t[1].toFloat(),target.width.toFloat(),target.height.toFloat())
    }
}
