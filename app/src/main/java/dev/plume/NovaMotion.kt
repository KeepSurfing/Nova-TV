package dev.plume

import android.animation.ValueAnimator
import android.view.View
import android.view.animation.Interpolator
import java.util.WeakHashMap

/** What an animation is for. Each role keeps its duration inside a range that was chosen for a TV at living-room distance. */
internal enum class MotionRole(val min:Long,val max:Long,val standard:Long) {
    /** A press or a first reaction to a key. */
    FEEDBACK(80,120,100),
    /** A card or a pill that takes the focus. */
    EMPHASIS(100,150,150),
    /** A tab change and the slide of a page. */
    TAB_SWIPE(160,200,180),
    /** A panel or a glass overlay that opens or closes. */
    GLASS(180,220,200),
    /** An element that is carried from one place to the next. */
    SHARED(220,300,260);
    fun clamp(ms:Long)=ms.coerceIn(min,max)
}

/** The properties of a view an animation can reach. Null leaves the property alone. */
internal class MotionTarget(val alpha:Float?=null,val scale:Float?=null,val x:Float?=null,val y:Float?=null)

/**
 * One place that starts, retargets, reverses and interrupts the transitions of views.
 *
 * A transition has a stable [id] per view. Asking for the same id again retargets the animation from the values the view
 * has now. Asking for another id interrupts the one in flight and starts from the values the view has now. [reverse]
 * returns to where the transition started. When motion is not allowed the end state is applied at once, so that the
 * layout never depends on an animation having run.
 */
internal class NovaMotion(private val allowed:()->Boolean) {
    private class Origin(val alpha:Float,val scale:Float,val x:Float,val y:Float)
    private class Track(val id:String,val origin:Origin) {var flying=false}
    private val tracks=WeakHashMap<View,Track>()

    var started=0;private set
    var retargeted=0;private set
    var interrupted=0;private set
    var reversed=0;private set
    var immediate=0;private set

    private fun origin(v:View)=Origin(v.alpha,v.scaleX,v.translationX,v.translationY)

    fun running(view:View,id:String?=null):Boolean=tracks[view]?.let {it.flying && (id==null || it.id==id)} ?: false

    fun run(view:View,id:String,role:MotionRole,to:MotionTarget,ease:Interpolator=NovaDesign.ease,ms:Long=role.standard,end:(()->Unit)?=null) {
        val before=tracks[view]
        val track=when {
            before==null -> Track(id,origin(view)).also {tracks[view]=it}
            before.id==id && before.flying -> before.also {retargeted++}
            else -> {if(before.flying) interrupted++;Track(id,origin(view)).also {tracks[view]=it}}
        }
        go(view,track,to,role,ease,ms,end)
    }

    /** Back to where the transition [id] started. False when this view has no such transition. */
    fun reverse(view:View,id:String,role:MotionRole,ease:Interpolator=NovaDesign.ease,ms:Long=role.standard,end:(()->Unit)?=null):Boolean {
        val track=tracks[view]?.takeIf {it.id==id} ?: return false
        reversed++
        val o=track.origin
        go(view,track,MotionTarget(o.alpha,o.scale,o.x,o.y),role,ease,ms) {
            if(tracks[view]===track) tracks.remove(view)
            end?.invoke()
        }
        return true
    }

    /**
     * Carries [view] in from where [source] is: it starts over the source, smaller, and grows into its own place while it
     * appears. No picture of the source is taken. False, with the view untouched, when either has no size to carry from.
     */
    fun carryIn(view:View,id:String,source:View,role:MotionRole=MotionRole.SHARED,end:(()->Unit)?=null):Boolean {
        view.animate().cancel()
        view.translationX=0f;view.translationY=0f;view.scaleX=1f;view.scaleY=1f
        val carry=NovaCarry.between(source,view) ?: return false
        view.translationX=carry.dx;view.translationY=carry.dy;view.scaleX=carry.scale;view.scaleY=carry.scale;view.alpha=0f
        run(view,id,role,MotionTarget(alpha=1f,scale=1f,x=0f,y=0f),end=end)
        return true
    }

    /** Stops the view where it is and forgets its transition. */
    fun cancel(view:View) {view.animate().cancel();tracks.remove(view)}

    private fun apply(view:View,to:MotionTarget) {
        to.alpha?.let {view.alpha=it}
        to.scale?.let {view.scaleX=it;view.scaleY=it}
        to.x?.let {view.translationX=it}
        to.y?.let {view.translationY=it}
    }

    private fun go(view:View,track:Track,to:MotionTarget,role:MotionRole,ease:Interpolator,ms:Long,end:(()->Unit)?) {
        view.animate().cancel()
        if(!allowed() || !ValueAnimator.areAnimatorsEnabled()) {
            apply(view,to);track.flying=false;immediate++;end?.invoke();return
        }
        started++;track.flying=true
        val animator=view.animate().setDuration(role.clamp(ms)).setInterpolator(ease)
        to.alpha?.let {animator.alpha(it)}
        to.scale?.let {animator.scaleX(it).scaleY(it)}
        to.x?.let {animator.translationX(it)}
        to.y?.let {animator.translationY(it)}
        animator.withEndAction {track.flying=false;end?.invoke()}.start()
    }
}
