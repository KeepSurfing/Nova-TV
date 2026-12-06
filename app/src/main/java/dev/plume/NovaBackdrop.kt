package dev.plume

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import java.util.Locale

/** Coordinates are physical pixels of the decoded image and of the measured viewport. */
internal data class BackdropGeometry(val source:RectF,val destination:RectF,val scale:Float,val dx:Float,val dy:Float,val fit:Boolean)
internal fun backdropGeometry(sw:Int,sh:Int,w:Int,h:Int):BackdropGeometry {
    require(minOf(sw,sh,w,h)>0)
    val fit=sh>sw
    val sx=w.toFloat()/sw; val sy=h.toFloat()/sh
    val scale=if(fit) minOf(sx,sy) else maxOf(sx,sy)
    val dx=(w-sw*scale)*(if(fit) 1f else .5f); val dy=(h-sh*scale)*.5f
    val dest=RectF(maxOf(dx,0f),maxOf(dy,0f),minOf(w.toFloat(),dx+sw*scale),minOf(h.toFloat(),dy+sh*scale))
    val src=RectF((dest.left-dx)/scale,(dest.top-dy)/scale,(dest.right-dx)/scale,(dest.bottom-dy)/scale)
    return BackdropGeometry(src,dest,scale,dx,dy,fit)
}
internal data class BackdropInfo(val focus:String,val state:String,val preset:String,val size:String,val source:String,val transform:String,val rects:String,val covers:Boolean)
/**
 * A plain View, not an ImageView (audit P11): the bitmap is drawn by onDraw only, so setImageDrawable() no longer
 * requests a layout of the whole page each time the backdrop switches between an image and none.
 * The neutral wall is skipped while an image covers the whole view (audit P9).
 */
internal class NovaBackdrop(context:Context):View(context) {
    private var current:Bitmap?=null
    /** The image shown, or null when only the neutral wall is visible. */
    val bitmap:Bitmap? get()=current
    /** True while a crossfade runs. Read by the diagnostics and the tests. */
    val fading:Boolean get()=fraction<1f
    private var wallKey:Any?=null
    private var programme:(()->Drawable?)?=null
    private var wall:Drawable?=null
    private var previous:Bitmap?=null
    private var animation:ValueAnimator?=null
    private var fraction=1f
    private var previousAlpha=1f
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
    private val matrix=Matrix()
    private var geometry:BackdropGeometry?=null
    private var previousGeometry:BackdropGeometry?=null
    /** Answers whether the wall may move now. Null while this backdrop is not the Home on screen. */
    private var mayMove:(()->Boolean)?=null
    private var living:NovaLivingWall?=null
    private var waiting=false
    private var leanTarget=0f
    private var lean=0f
    private var movedAt=0L
    private val step=Runnable { waiting=false;advance() }
    private val covered get()=current!=null && geometry?.fit==false && fraction>=1f
    /** Only the walls made of ribbons move: the mountains of Horizon stay where they are. */
    private val ribbons get()=wallKey==R.drawable.nova_wall || wallKey==R.drawable.nova_wall_aurora
    /** The neutral wall moves slowly while [allowed] answers yes and no picture covers it. Null keeps it still. */
    fun breathe(allowed:(()->Boolean)?) {
        removeCallbacks(step);waiting=false;movedAt=0;mayMove=allowed
        next(wallStartMs)
    }
    /**
     * The wall leans a little toward the side of the focus, from -1 to 1. It is eased on the frames the moving wall already draws, once the remote
     * is quiet: no frame is asked for because of it, and nothing moves when the wall does not.
     */
    fun parallax(target:Float) {leanTarget=target.coerceIn(-1f,1f)}
    /** NOVA is off screen: the picture of the moving wall is given back. */
    fun rest() { living=null;invalidate() }
    private fun next(delay:Long) { if(!waiting && mayMove!=null) {waiting=true;postOnAnimationDelayed(step,delay)} }
    private fun advance() {
        val allowed=mayMove ?: return
        // Under a picture, or behind another window, nothing is asked for. A drawing or the focus starts it again.
        if(covered || !ribbons || !isShown || !hasWindowFocus()) {movedAt=0;return}
        if(!allowed()) {movedAt=0;next(wallRestMs);return}
        val now=SystemClock.uptimeMillis()
        if(movedAt!=0L) wallTime+=(now-movedAt).coerceIn(0,100)
        movedAt=now
        lean=if(kotlin.math.abs(leanTarget-lean)<.01f) leanTarget else lean+(leanTarget-lean)*.12f
        invalidate()
        // Asked a little early: the frame then falls on the second refresh, not the third.
        next(wallFrameMs-8)
    }
    override fun onWindowFocusChanged(hasWindowFocus:Boolean) { super.onWindowFocusChanged(hasWindowFocus);if(hasWindowFocus) next(wallRestMs) }
    init { wall(neutralWall(context)); importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO }
    /** Neutral wall drawn under the image. The drawable is created once per resource. */
    fun wall(res:Int) { programme=null;ground(res) {context.getDrawable(res)} }
    /** A visual drawn by NOVA for one programme, in place of the neutral wall. */
    fun programmeWall(key:String,create:()->Drawable) { programme=create;ground(key,create) }
    private fun ground(key:Any,create:()->Drawable?) {
        if(key==wallKey) return
        wallKey=key;living=null;wall=create()?.apply { setBounds(0,0,width,height) };invalidate()
    }
    private fun geometryOf(b:Bitmap?)=if(b!=null && width>0 && height>0) backdropGeometry(b.width,b.height,width,height) else null
    private fun measureImages() { geometry=geometryOf(current);previousGeometry=geometryOf(previous) }
    override fun onSizeChanged(w:Int,h:Int,ow:Int,oh:Int) { super.onSizeChanged(w,h,ow,oh);wall?.setBounds(0,0,w,h);measureImages() }
    fun show(b:Bitmap?,motion:Boolean) {
        if(current===b) return
        animation?.cancel()
        val outgoing=if(current!=null) current else previous
        previousAlpha=if(current!=null) fraction else previousAlpha*(1-fraction)
        previous=outgoing;current=b
        measureImages()
        if(motion && ValueAnimator.areAnimatorsEnabled() && (previous?.byteCount ?: 0).toLong()+(b?.byteCount ?: 0)<=32L*1024*1024) {
            fraction=0f
            animation=ValueAnimator.ofFloat(0f,1f).apply { duration=280
                addUpdateListener { fraction=it.animatedValue as Float; if(fraction>=1f) {previous=null;previousGeometry=null};invalidate() };start() }
        } else { previous=null;previousGeometry=null;fraction=1f;invalidate() }
    }
    /** Takes over the image of the backdrop this one replaces, opaque on its first frame. */
    fun adopt(other:NovaBackdrop) {
        when(val key=other.wallKey) {
            is Int->wall(key)
            // The factory holds nothing of the page it came from.
            is String->other.programme?.let {programme=it;ground(key,it)}
        }
        current=other.current
        fraction=1f
        geometry=geometryOf(current) ?: other.geometry
        invalidate()
    }
    fun release() { breathe(null);living=null;animation?.cancel();animation=null;previous=null;current=null;geometry=null;previousGeometry=null;invalidate() }
    override fun onDraw(canvas:Canvas) {
        if(!covered) {
            if(ribbons && mayMove!=null && living==null) living=NovaLivingWall()
            val still=wall
            val cloth=living
            // A page that is leaving keeps the shape its wall had: it does not jump back to the still one.
            if(cloth!=null && still!=null && ribbons) cloth.draw(canvas,still,width,height,lean*wallParallaxReach) else still?.draw(canvas)
            if(ribbons) next(wallFrameMs-8)
        }
        fun layer(b:Bitmap?,g:BackdropGeometry?,alpha:Float) {
            if(b==null || g==null || alpha<=0) return
            matrix.setScale(g.scale,g.scale);matrix.postTranslate(g.dx,g.dy)
            paint.alpha=(255*alpha).toInt();canvas.drawBitmap(b,matrix,paint)
        }
        val save=canvas.save();canvas.clipRect(0,0,width,height)
        layer(previous,previousGeometry,previousAlpha*(if(current==null || geometry?.fit==true) 1-fraction else 1f))
        layer(current,geometry,fraction);canvas.restoreToCount(save)
    }
    fun info(focus:String,state:String,preset:String):BackdropInfo {
        val g=geometry;val b=current
        fun n(v:Float)=String.format(Locale.ROOT,"%.2f",v)
        fun rect(r:RectF)=listOf(r.left,r.top,r.right,r.bottom).joinToString(","){n(it)}
        return BackdropInfo(focus,state,preset,"${width} × ${height}",if(b==null) "—" else "${b.width} × ${b.height} · "+n(b.width.toFloat()/b.height),
            if(g==null) "—" else (if(g.fit) "FIT_END" else "CENTER_CROP")+" · ×"+n(g.scale)+" · Δ "+n(g.dx)+", "+n(g.dy),
            if(g==null) "—" else rect(g.source)+" → "+rect(g.destination),g!=null && !g.fit)
    }
}
