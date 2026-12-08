package dev.plume

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout

/** The card waits this long: the row has settled, and a key held down starts no work. */
internal const val reliefAfterMs=450L

/** The picture of one card with its three planes swaying. It draws inside its own bounds; the card rounds the corners. */
internal class NovaDepthView(context:Context):View(context) {
    private var planes:DepthPlanes?=null
    private var direction=1
    private var gate:()->Boolean={false}
    private var started=0L
    private var time=0L
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
    private val points=FloatArray((reliefColumns+1)*(reliefRows+1)*2)
    var clock:()->Long={SystemClock.uptimeMillis()}
    private val tick=object:Runnable {
        override fun run() {
            val moving=gate()
            if(moving) advance()
            postDelayed(this,if(moving) wallFrameMs else wallRestMs)
        }
    }
    /** The planes take the place they have now. */
    fun advance() {time=clock()-started;invalidate()}
    init {importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO}

    fun show(planes:DepthPlanes,direction:Int,gate:()->Boolean) {
        this.planes=planes;this.direction=direction;this.gate=gate
        started=clock();time=0L
        removeCallbacks(tick);post(tick);invalidate()
    }

    override fun onDraw(canvas:Canvas) {
        val p=planes ?: return
        val save=canvas.save()
        canvas.clipRect(0,0,width,height)
        reliefMesh(points,p.levels,reliefPose(time,direction,width.toFloat()),width.toFloat(),height.toFloat())
        canvas.drawBitmapMesh(p.picture,reliefColumns,reliefRows,points,0,null,0,paint)
        canvas.restoreToCount(save)
    }

    override fun onDetachedFromWindow() {removeCallbacks(tick);super.onDetachedFromWindow()}
    override fun onAttachedToWindow() {super.onAttachedToWindow();if(planes!=null) {removeCallbacks(tick);post(tick)}}
}

/** One Home's depth effect: it follows the focused card and leaves every other card as it is. */
internal class NovaCardRelief(private val a:NovaHomeActivity,private val u:NovaStage) {
    /** A card and its picture, when it has one. */
    class Card(val box:FrameLayout,val picture:()->Bitmap?)

    private val main=Handler(Looper.getMainLooper())
    private var card:Card?=null
    private var ahead:()->List<Card> ={emptyList()}
    private var direction=1
    private var shown:Bitmap?=null
    private var asked:Bitmap?=null
    private var view:NovaDepthView?=null
    private var ticket=0
    private val start=Runnable {begin()}

    private fun allowed()=a.depth.offered && a.prefs.getBoolean(RELIEF_PREF,true) && u.motion &&
        ValueAnimator.areAnimatorsEnabled() && a.fx.level!=FxLevel.ESSENTIAL

    private fun holds(c:Card)=a.active && a.ui===u && a.dialog==null && !a.zapping.covering && c.box.isFocused

    /** The focus is on [next], or on no card. [ahead] are the cards that may come after it. */
    fun focus(next:Card?,moved:Int,ahead:()->List<Card>) {
        this.ahead=ahead
        if(next?.box!==card?.box) {stop();card=next;if(moved!=0) direction=moved}
        if(next!=null && view==null && allowed()) {main.removeCallbacks(start);main.postDelayed(start,reliefAfterMs)}
    }

    /** A card's picture arrived or changed. */
    fun pictures() {
        val c=card ?: return
        val now=c.picture()
        if(view!=null && shown!==now) {remove()}
        if(view==null && now!=null && now!==asked && allowed()) {main.removeCallbacks(start);main.postDelayed(start,reliefAfterMs)}
    }

    private fun begin() {
        val c=card ?: return
        if(!allowed() || !holds(c)) return
        val picture=c.picture() ?: return
        if(view!=null && shown===picture) return
        val mine=++ticket
        asked=picture
        a.depth.planes(picture,c.box.width,c.box.height) {planes->
            if(mine!=ticket || card!==c || !allowed() || !holds(c) || c.picture()!==picture) return@planes
            if(planes!=null) attach(c,picture,planes)
            for(other in ahead()) other.picture()?.let {a.depth.prepare(it,other.box.width,other.box.height)}
        }
    }

    private fun attach(c:Card,picture:Bitmap,planes:DepthPlanes) {
        remove()
        val made=NovaDepthView(a).apply {tag="relief";alpha=0f}
        // Just above the still picture, under the shade and the words.
        c.box.addView(made,1,FrameLayout.LayoutParams(-1,-1))
        made.show(planes,direction) {holds(c) && allowed()}
        view=made;shown=picture
        a.fx.motion.run(made,"relief",MotionRole.SHARED,MotionTarget(alpha=1f))
    }

    private fun remove() {
        view?.let {a.fx.motion.cancel(it);(it.parent as? FrameLayout)?.removeView(it)}
        view=null;shown=null
    }

    /** Back to the still picture, at once; the card is remembered for [wake]. */
    fun rest() {
        ticket++;main.removeCallbacks(start);remove();asked=null
    }

    /** NOVA is on screen again with the focus where it was. */
    fun wake() {
        if(card!=null && view==null && allowed()) {main.removeCallbacks(start);main.postDelayed(start,reliefAfterMs)}
    }

    /** The focus left, or the page did. */
    fun stop() {rest();card=null}
}
