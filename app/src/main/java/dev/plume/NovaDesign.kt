package dev.plume

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.roundToInt

internal object NovaDesign {
    val obsidian = Color.rgb(8,11,17)
    val slate = Color.rgb(33,43,55)
    val pearl = Color.rgb(247,246,241)
    val muted = Color.rgb(184,192,202)
    val accent = Color.rgb(235,193,140)
    const val edge = 76
    const val cardRadius = 19
    const val focusMs = 160L
    const val heroMs = 260
    val ease = DecelerateInterpolator()
}

/** Fixed composition in reference units, fitted to the measured window. Never requests a panel mode. */
internal class NovaStage(c: Context, val unit: Float, val motion: Boolean) : FrameLayout(c) {
    val body=FrameLayout(c).apply { clipChildren=false;clipToPadding=false }
    val chrome=FrameLayout(c).apply { clipChildren=false; clipToPadding=false }
    var buildingHeader=false
    var retiring=false
    var canvasWidth=0;private set
    var canvasHeight=0;private set
    init { super.addView(body,-1,LayoutParams(-1,-1));super.addView(chrome,-1,LayoutParams(-1,-1)) }
    override fun addView(child:View,index:Int,params:android.view.ViewGroup.LayoutParams) {
        if(buildingHeader) chrome.addView(child,index,params) else body.addView(child,index,params)
    }
    override fun setBackgroundColor(color:Int) { body.setBackgroundColor(color) }
    override fun onInterceptTouchEvent(ev:android.view.MotionEvent)=retiring || super.onInterceptTouchEvent(ev)
    override fun dispatchDraw(canvas:Canvas){
        canvasWidth=canvas.width;canvasHeight=canvas.height
        super.dispatchDraw(canvas)
    }
    val glass = c.getSharedPreferences("nova.v1", Context.MODE_PRIVATE).getBoolean("glass", false)
    var insetX=0; var insetY=0
    fun px(n: Int) = (n * unit).roundToInt()
    fun frame() = FrameLayout(context).apply { clipChildren = false; clipToPadding = false }
    fun roundedFrame(radius: Int) = object : FrameLayout(context) {
        private val path=Path()
        override fun onSizeChanged(w: Int,h: Int,ow: Int,oh: Int) {
            super.onSizeChanged(w,h,ow,oh); path.reset()
            val r=px(radius).toFloat(); path.addRoundRect(0f,0f,w.toFloat(),h.toFloat(),r,r,Path.Direction.CW)
        }
        override fun dispatchDraw(canvas: Canvas) {
            val save=canvas.save(); canvas.clipPath(path); super.dispatchDraw(canvas); canvas.restoreToCount(save)
        }
    }
    fun place(parent: FrameLayout, v: View, x: Int, y: Int, w: Int, h: Int) {
        parent.addView(v, LayoutParams(px(w), px(h)).apply { leftMargin = px(x)+(if(parent===this@NovaStage) insetX else 0); topMargin = px(y)+(if(parent===this@NovaStage) insetY else 0) })
    }
    fun label(value: String, size: Int, color: Int = NovaDesign.pearl, face: String = "sans-serif", lines: Int = 1) =
        TextView(context).apply {
            text = value; setTextColor(color); typeface = Typeface.create(face, Typeface.NORMAL)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size).toFloat() * resources.configuration.fontScale.coerceIn(.85f,1.3f))
            gravity = Gravity.CENTER_VERTICAL; includeFontPadding = false
            maxLines = lines; ellipsize = TextUtils.TruncateAt.END
        }
    fun art(radius: Int = 0) = object : ImageView(context) {
        private val crop = Path()
        init { scaleType = ScaleType.CENTER_CROP; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w,h,oldw,oldh)
            crop.reset()
            val r = px(radius).toFloat()
            crop.addRoundRect(0f,0f,w.toFloat(),h.toFloat(),r,r,Path.Direction.CW)
        }
        override fun onDraw(canvas: Canvas) {
            val saved = canvas.save()
            if (radius == 0) canvas.clipRect(0,0,width,height) else canvas.clipPath(crop)
            super.onDraw(canvas)
            canvas.restoreToCount(saved)
        }
    }
    fun shape(color: Int, radius: Int, stroke: Int = 0, width: Int = 1) = GradientDrawable().apply {
        cornerRadius = px(radius).toFloat(); setColor(color)
        if (stroke != 0) setStroke(px(width).coerceAtLeast(1), stroke)
    }
    fun fade(vararg colors: Int, horizontal: Boolean = false) =
        GradientDrawable(if (horizontal) GradientDrawable.Orientation.LEFT_RIGHT else GradientDrawable.Orientation.TOP_BOTTOM, colors)
    fun interactive(v: View, key: String, radius: Int, selected: () -> Unit = {}, lift: Boolean = true, click: () -> Unit) {
        v.id = View.generateViewId(); v.tag = key; v.isFocusableInTouchMode = true; v.isFocusable = true; v.isClickable = true
        v.defaultFocusHighlightEnabled = false
        v.setOnClickListener { click() }
        v.setOnFocusChangeListener { view, focused ->
            val tile=key.startsWith("dock:") || key.startsWith("app:") || key.startsWith("station:")
            view.foreground=when {
                focused && tile->android.graphics.drawable.LayerDrawable(arrayOf(shape(Color.TRANSPARENT,radius,0xff101722.toInt(),9),
                    shape(Color.TRANSPARENT,radius-2,NovaDesign.pearl,4))).apply {val inset=px(2);setLayerInset(1,inset,inset,inset,inset)}
                focused->shape(Color.TRANSPARENT,radius,NovaDesign.pearl,3)
                else->null
            }
            val scale = if (focused && lift) { if(tile) 1.08f else 1.035f } else 1f
            view.translationZ = if (focused) px(5).toFloat() else 0f
            view.animate().cancel()
            if (motion && ValueAnimator.areAnimatorsEnabled()) view.animate().scaleX(scale).scaleY(scale)
                .setInterpolator(NovaDesign.ease).setDuration(NovaDesign.focusMs).start()
            else { view.scaleX = scale; view.scaleY = scale }
            if (focused) selected()
        }
    }
    fun button(title: String, key: String, primary: Boolean = false, icon: Int = 0, lift: Boolean = true, click: () -> Unit): TextView {
        val ink = if (primary) NovaDesign.obsidian else NovaDesign.pearl
        return label(title, 24, ink, "sans-serif-medium").apply {
            gravity = Gravity.CENTER
            background = shape(if (primary) NovaDesign.pearl else if (glass) 0xAB526475.toInt() else 0xB3313943.toInt(), 12,
                if (glass && !primary) 0x677E92A6 else 0)
            if (icon != 0) {
                val drawable = context.getDrawable(icon)!!.mutate()
                drawable.setTint(ink); drawable.setBounds(0,0,px(25),px(25))
                setPadding(px(22),0,px(18),0); compoundDrawablePadding = px(8)
                setCompoundDrawables(drawable,null,null,null)
            }
            interactive(this,key,12,lift=lift,click=click)
        }
    }
    fun linkRows(rows: List<List<View>>) {
        val populated = rows.filter { it.isNotEmpty() }
        for ((r,row) in populated.withIndex()) for ((i,v) in row.withIndex()) {
            v.nextFocusLeftId = row.getOrElse(i-1) { v }.id
            v.nextFocusRightId = row.getOrElse(i+1) { v }.id
            v.nextFocusUpId = populated.getOrNull(r-1)?.let { it[i.coerceAtMost(it.lastIndex)].id } ?: v.id
            if(r==1 && populated.first().any {it.isSelected && it.tag.toString().startsWith("nav:")})
                v.nextFocusUpId=populated.first().first {it.isSelected}.id
            v.nextFocusDownId = populated.getOrNull(r+1)?.let { it[i.coerceAtMost(it.lastIndex)].id } ?: v.id
        }
    }
    fun focus(key: String?, fallback: View) {
        val target = key?.let { findViewWithTag<View>(it) }?.takeIf { it.isFocusable } ?: fallback
        target.requestFocus()
    }
}
