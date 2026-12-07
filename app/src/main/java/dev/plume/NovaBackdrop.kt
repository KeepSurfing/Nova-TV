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
internal data class BackdropInfo(val focus:String,val state:String,val preset:String,val size:String,val source:String,val transform:String,val rects:String,val covers:Boolean,val motion:String="")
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
    // The camera: a short slide as a picture arrives, when asked for, then one slow movement over it. The two add up.
    var motionMode=BackgroundMotionMode.NONE
        private set
    var directional=false
        private set
    private var motionGate:(()->Boolean)?=null
    private var camera=CameraPose.REST
    private var cameraOn=false
    private var cameraBegan=0L
    private var cameraPausedAt=0L
    private val cameraFrame=Runnable {stepCamera()}
    private var cameraPlan:CameraPlan?=null
    private val cameraStart=Runnable {startCamera()}
    private var curFrom=CameraPose.REST
    private var curTo=CameraPose.REST
    private var prevFrom=CameraPose.REST
    private var prevTo=CameraPose.REST
    private var seed=0
    private var slideDirection=0
    private var fadeMs=280L
    /** How many slow movements have begun. Read by the tests and the Quality Lab. */
    var cameraStarts=0
        private set
    val cameraRunning:Boolean get()=cameraOn
    val cameraPose:CameraPose get()=currentPose()
    /** True while a slide between two pictures runs. */
    val sliding:Boolean get()=fraction<1f && slideDirection!=0
    /**
     * The slow movement that applies now, the question that must still be answered yes for it to move, and whether pictures slide in.
     * Stopping or changing the movement stops it at once.
     */
    fun motion(mode:BackgroundMotionMode,gate:(()->Boolean)?,slide:Boolean=false) {
        val changed=mode!=motionMode
        motionMode=mode;motionGate=gate;directional=slide
        if(changed || mode==BackgroundMotionMode.NONE) stopCamera(true)
    }
    private fun layoutOf(b:Bitmap?,g:BackdropGeometry?)=if(b!=null && g!=null && width>0 && height>0) BackgroundMotion.Layout(g,b.width,b.height,width,height) else null
    private fun currentPose()=if(current==null) CameraPose.REST else if(fraction<1f) curFrom.mix(curTo,fraction) else camera
    private fun previousPose()=prevFrom.mix(prevTo,fraction)
    private fun stopCamera(reset:Boolean) {
        removeCallbacks(cameraStart);removeCallbacks(cameraFrame)
        cameraOn=false;cameraPausedAt=0;cameraPlan=null
        if(reset && camera!=CameraPose.REST) {camera=CameraPose.REST;invalidate()}
    }
    private fun scheduleCamera() {
        removeCallbacks(cameraStart)
        val l=layoutOf(current,geometry) ?: return
        val plan=when(motionMode) {
            BackgroundMotionMode.CINEMATIC_ZOOM->BackgroundMotion.zoom(l)
            BackgroundMotionMode.CINEMATIC_DRIFT->BackgroundMotion.drift(l,seed)
            else->null
        } ?: return
        cameraPlan=plan
        postDelayed(cameraStart,plan.delayMs)
    }
    private fun startCamera() {
        val plan=cameraPlan ?: return
        if(current==null) return
        if(fraction<1f) {postDelayed(cameraStart,100);return}
        if(motionGate?.invoke()==false || !isShown || !hasWindowFocus() || !ValueAnimator.areAnimatorsEnabled()) {cameraPlan=null;return}
        cameraOn=true;cameraBegan=SystemClock.uptimeMillis();cameraStarts++
        postOnAnimation(cameraFrame)
    }
    /** One frame of the slow movement, asked for only while it runs. At its end nothing is asked for any more. */
    private fun stepCamera() {
        val plan=cameraPlan
        val l=layoutOf(current,geometry)
        if(!cameraOn || plan==null || l==null) {stopCamera(false);return}
        // An overlay, another page: the picture stays where it is and nothing is asked for.
        if(motionGate?.invoke()==false) {stopCamera(false);return}
        // Behind another window it waits; the window coming back takes it on.
        if(!hasWindowFocus()) {cameraPausedAt=SystemClock.uptimeMillis();return}
        val f=((SystemClock.uptimeMillis()-cameraBegan).toFloat()/plan.durationMs).coerceIn(0f,1f)
        camera=BackgroundMotion.clamp(l,plan.from.mix(plan.to,BackgroundMotion.ease.getInterpolation(f)));invalidate()
        if(f>=1f) {cameraOn=false;cameraPlan=null;return}
        postOnAnimation(cameraFrame)
    }
    override fun onDetachedFromWindow() {stopCamera(false);super.onDetachedFromWindow()}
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
    val livingBytes get()=living?.bytes ?: 0L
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
    override fun onWindowFocusChanged(hasWindowFocus:Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        // Behind another window the camera waits where it is.
        if(hasWindowFocus && cameraOn && cameraPausedAt!=0L) {cameraBegan+=SystemClock.uptimeMillis()-cameraPausedAt;cameraPausedAt=0;postOnAnimation(cameraFrame)}
        if(hasWindowFocus) next(wallRestMs)
    }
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
    override fun onSizeChanged(w:Int,h:Int,ow:Int,oh:Int) { super.onSizeChanged(w,h,ow,oh);wall?.setBounds(0,0,w,h);measureImages();stopCamera(true) }
    /**
     * [direction] is the way the carousel moved, -1 to the left, 1 to the right, 0 when the change has no horizontal sense: then, as for a
     * picture shown without a neighbour, the pictures only cross. [seed] names the picture, so that its drift is always the same.
     */
    fun show(b:Bitmap?,motion:Boolean,direction:Int=0,seed:Int=0) {
        if(current===b) return
        animation?.cancel()
        // The picture that leaves goes on from where it is on screen, even in the middle of a slide.
        val leavingPose=if(current!=null) currentPose() else if(previous!=null) previousPose() else CameraPose.REST
        stopCamera(false)
        val outgoing=if(current!=null) current else previous
        previousAlpha=if(current!=null) fraction else previousAlpha*(1-fraction)
        previous=outgoing;current=b
        this.seed=seed;slideDirection=0;camera=CameraPose.REST
        measureImages()
        if(motion && ValueAnimator.areAnimatorsEnabled()) {
            // Two very large pictures are not kept together: the one that leaves is let go, the new one still arrives.
            if((previous?.byteCount ?: 0).toLong()+(b?.byteCount ?: 0)>32L*1024*1024) {previous=null;previousGeometry=null}
            fraction=0f
            // Each side slides on its own: a picture that arrives over the wall, late or after a pause, still comes from its side.
            val incoming=layoutOf(b,geometry);val leaving=layoutOf(previous,previousGeometry)
            val slide=if(directional && (incoming!=null || leaving!=null)) direction.coerceIn(-1,1) else 0
            if(slide!=0) {
                slideDirection=slide;fadeMs=BackgroundMotion.SLIDE_MS
                curFrom=incoming?.let {BackgroundMotion.slideAt(it,slide)} ?: CameraPose.REST;curTo=CameraPose.REST
                prevFrom=leavingPose;prevTo=leaving?.let {BackgroundMotion.slideAt(it,-slide)} ?: leavingPose
            } else {
                fadeMs=280L;curFrom=CameraPose.REST;curTo=CameraPose.REST;prevFrom=leavingPose;prevTo=leavingPose
            }
            animation=ValueAnimator.ofFloat(0f,1f).apply { duration=fadeMs
                addUpdateListener { fraction=it.animatedValue as Float; if(fraction>=1f) {previous=null;previousGeometry=null;slideDirection=0};invalidate() };start() }
        } else { previous=null;previousGeometry=null;fraction=1f;invalidate() }
        scheduleCamera()
    }
    /**
     * A larger source of the programme already shown. While its picture is still arriving the new one takes its place, so that
     * the picture that leaves stays on screen and the movement goes on; once it has arrived the two cross.
     */
    fun sharpen(b:Bitmap,motion:Boolean,seed:Int=0) {
        if(current===b) return
        if(current==null || fraction>=1f) {show(b,motion,0,seed);return}
        stopCamera(false)
        current=b;this.seed=seed;geometry=geometryOf(b)
        if(slideDirection!=0) curFrom=layoutOf(b,geometry)?.let {BackgroundMotion.slideAt(it,slideDirection)} ?: CameraPose.REST
        invalidate();scheduleCamera()
    }
    /** Takes over the image of the backdrop this one replaces, opaque on its first frame. */
    fun adopt(other:NovaBackdrop) {
        when(val key=other.wallKey) {
            is Int->wall(key)
            // The factory holds nothing of the page it came from.
            is String->other.programme?.let {programme=it;ground(key,it)}
        }
        stopCamera(true)
        current=other.current
        fraction=1f
        geometry=geometryOf(current) ?: other.geometry
        invalidate()
    }
    fun release() { breathe(null);stopCamera(true);living=null;animation?.cancel();animation=null;previous=null;current=null;geometry=null;previousGeometry=null;invalidate() }
    /** The camera waits where it is: NOVA is leaving the screen or the focus left the card. */
    fun still() {stopCamera(false)}
    /** The page is on screen again with the same picture: the slow movement begins afresh, from rest, once the gate allows it. */
    fun replay() {
        if(motionMode==BackgroundMotionMode.NONE || current==null) return
        stopCamera(true);scheduleCamera()
    }
    override fun onDraw(canvas:Canvas) {
        if(!covered) {
            if(ribbons && mayMove!=null && living==null) living=NovaLivingWall()
            val still=wall
            val cloth=living
            // A page that is leaving keeps the shape its wall had: it does not jump back to the still one.
            if(cloth!=null && still!=null && ribbons) cloth.draw(canvas,still,width,height,lean*wallParallaxReach) else still?.draw(canvas)
            if(ribbons) next(wallFrameMs-8)
        }
        fun layer(b:Bitmap?,g:BackdropGeometry?,alpha:Float,pose:CameraPose) {
            if(b==null || g==null || alpha<=0) return
            matrix.setScale(g.scale,g.scale);matrix.postTranslate(g.dx,g.dy)
            if(pose!=CameraPose.REST) {
                // Whatever the pose, the picture covers the view: the limits are applied where it is drawn.
                val p=layoutOf(b,g)?.takeIf {it.usable}?.let {BackgroundMotion.clamp(it,pose)}
                // A fitted portrait does not cover the view to begin with: it only takes the sideways move of a slide.
                if(p==null) matrix.postTranslate(pose.x,0f) else {matrix.postScale(p.scale,p.scale,0f,0f);matrix.postTranslate(p.x,p.y)}
            }
            paint.alpha=(255*alpha).toInt();canvas.drawBitmap(b,matrix,paint)
        }
        val save=canvas.save();canvas.clipRect(0,0,width,height)
        // In a slide the leaving picture fades as the new one comes; otherwise the new one fades over it.
        layer(previous,previousGeometry,previousAlpha*(if(current==null || geometry?.fit==true || slideDirection!=0) 1-fraction else 1f),previousPose())
        layer(current,geometry,fraction,currentPose());canvas.restoreToCount(save)
    }
    fun info(focus:String,state:String,preset:String):BackdropInfo {
        val g=geometry;val b=current
        fun n(v:Float)=String.format(Locale.ROOT,"%.2f",v)
        fun rect(r:RectF)=listOf(r.left,r.top,r.right,r.bottom).joinToString(","){n(it)}
        return BackdropInfo(focus,state,preset,"${width} × ${height}",if(b==null) "—" else "${b.width} × ${b.height} · "+n(b.width.toFloat()/b.height),
            if(g==null) "—" else (if(g.fit) "FIT_END" else "CENTER_CROP")+" · ×"+n(g.scale)+" · Δ "+n(g.dx)+", "+n(g.dy),
            if(g==null) "—" else rect(g.source)+" → "+rect(g.destination),g!=null && !g.fit,
            motionMode.name+(if(directional) " + SLIDE" else "")+(if(cameraRunning) " · en cours" else "")+" · ×"+n(currentPose().scale))
    }
}
