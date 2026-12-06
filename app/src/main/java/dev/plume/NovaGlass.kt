package dev.plume

import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity

/** How much of the picture shows through. A panel with text on it takes Standard or Deep. */
internal enum class GlassVariant(val alpha:Int) {LIGHT(0xB0),STANDARD(0xCC),DEEP(0xEC)}

/**
 * NOVA's own glass: smoked midnight blue, drawn as a translucent vertical gradient with a thin edge and, from the Spatial
 * level, a soft light along the top. It never samples what is behind it, so it costs no more than the flat panels it
 * replaces: no blur, no render effect, no capture of the screen.
 */
internal object NovaGlass {
    /** The top and the bottom of the smoke, before translucency. */
    val top=Color.rgb(32,45,66)
    val bottom=Color.rgb(13,19,31)
    /** The thin edge, in every level above Essential. */
    const val edge=0x40a6bbd8
    private const val sheen=0x30ffffff

    private fun withAlpha(color:Int,alpha:Int)=Color.argb(alpha,Color.red(color),Color.green(color),Color.blue(color))

    fun colors(variant:GlassVariant)=intArrayOf(withAlpha(top,variant.alpha),withAlpha(bottom,variant.alpha))

    /** [edgeColor] lets a surface keep an edge of its own, for instance the gold of the keypad. */
    fun drawable(u:NovaStage,variant:GlassVariant,radius:Int,level:FxLevel=FxLevel.BALANCED,edgeColor:Int=edge):Drawable {
        val c=colors(variant)
        // Essential: one flat translucent colour, the average of the smoke.
        if(level==FxLevel.ESSENTIAL) return u.shape(withAlpha(Color.rgb((Color.red(top)+Color.red(bottom))/2,(Color.green(top)+Color.green(bottom))/2,
            (Color.blue(top)+Color.blue(bottom))/2),variant.alpha),radius)
        val body=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,c).apply {
            cornerRadius=u.px(radius).toFloat();setStroke(u.px(1).coerceAtLeast(1),edgeColor)
        }
        if(level<FxLevel.SPATIAL) return body
        val light=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(sheen,0x00ffffff)).apply {cornerRadii=floatArrayOf(
            u.px(radius).toFloat(),u.px(radius).toFloat(),u.px(radius).toFloat(),u.px(radius).toFloat(),0f,0f,0f,0f)}
        return LayerDrawable(arrayOf(body,light)).apply {
            setLayerGravity(1,Gravity.TOP);setLayerHeight(1,u.px(maxOf(radius*2,24)));setLayerInset(1,u.px(1),u.px(1),u.px(1),0)
        }
    }
}
