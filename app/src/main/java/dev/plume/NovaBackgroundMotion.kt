package dev.plume

import android.content.SharedPreferences
import android.graphics.RectF
import android.view.animation.PathInterpolator

/** The slow movement over a picture once it has arrived. One at a time; the way it arrives is a choice of its own. */
internal enum class BackgroundMotionMode {
    NONE, CINEMATIC_DRIFT, CINEMATIC_ZOOM;
    companion object {
        const val PREF="bg_motion"
        /** An unknown or missing value is the static background that existing installations already have. */
        fun of(value:String?)=entries.firstOrNull {it.name==value} ?: NONE
    }
}

/** The household's two choices: the movement that follows a picture, and whether it slides in with the carousel. */
internal data class BackgroundMotionChoice(val effect:BackgroundMotionMode,val directional:Boolean) {
    companion object {
        const val SLIDE_PREF="bg_slide"
        fun read(prefs:SharedPreferences):BackgroundMotionChoice {
            val stored=prefs.getString(BackgroundMotionMode.PREF,null)
            // 0.13.0 offered the slide as a fourth, exclusive mode: it becomes the switch, with no slow movement.
            if(stored=="DIRECTIONAL_TRANSITION") prefs.edit().putString(BackgroundMotionMode.PREF,BackgroundMotionMode.NONE.name).putBoolean(SLIDE_PREF,true).apply()
            return BackgroundMotionChoice(BackgroundMotionMode.of(stored),stored=="DIRECTIONAL_TRANSITION" || prefs.getBoolean(SLIDE_PREF,false))
        }
    }
}

/**
 * Where a picture lies in the view: a point p goes to scale*p+(x,y), in view pixels. Written about the origin so that
 * two poses that each cover the view still cover it at every blend between them (the limits are linear in all three).
 */
internal data class CameraPose(val scale:Float,val x:Float,val y:Float) {
    fun mix(to:CameraPose,f:Float)=CameraPose(scale+(to.scale-scale)*f,x+(to.x-x)*f,y+(to.y-y)*f)
    companion object {
        val REST=CameraPose(1f,0f,0f)
        /** A scale about the point (ax,ay), then a move of (tx,ty). */
        fun about(scale:Float,ax:Float,ay:Float,tx:Float=0f,ty:Float=0f)=CameraPose(scale,ax*(1-scale)+tx,ay*(1-scale)+ty)
    }
}

/** A slow movement between two poses. [delayMs] is the wait for the focus to settle and for the picture to arrive. */
internal data class CameraPlan(val from:CameraPose,val to:CameraPose,val delayMs:Long,val durationMs:Long)

internal object BackgroundMotion {
    const val ZOOM_END=1.07f
    const val DRIFT_END=1.08f
    const val STABILISE_MS=500L
    const val ZOOM_MS=15_000L
    const val DRIFT_MS=16_500L
    const val SLIDE_MS=220L
    /** The share of the view width the background moves while the carousel changes card. */
    const val SLIDE_SHARE=.02f
    /** The picture is never drawn larger than this many times its decoded size: beyond it the movement would show the lack of detail. */
    const val MAX_UPSCALE=1.5f
    /** Slow and soft at both ends. */
    val ease=PathInterpolator(.45f,0f,.55f,1f)

    /** The decoded picture as laid by the cover geometry: its size in view pixels and its corner. */
    class Layout(val g:BackdropGeometry,val bw:Int,val bh:Int,val w:Int,val h:Int) {
        val width get()=bw*g.scale
        val height get()=bh*g.scale
        val usable get()=!g.fit && g.scale>0f && w>0 && h>0
    }

    /** The limits of the pose's move for [scale]: left, right, top, bottom of where its origin may go. */
    fun limits(l:Layout,scale:Float):RectF {
        // The edges of the picture after the pose: scale*g.dx+x ≤ 0 and scale*(g.dx+W)+x ≥ w.
        val minX=l.w-scale*(l.g.dx+l.width);val maxX=-scale*l.g.dx
        val minY=l.h-scale*(l.g.dy+l.height);val maxY=-scale*l.g.dy
        return RectF(minX,minY,maxX,maxY)
    }
    fun clamp(l:Layout,p:CameraPose):CameraPose {
        val r=limits(l,p.scale)
        return CameraPose(p.scale,p.x.coerceIn(minOf(r.left,r.right),maxOf(r.left,r.right)),p.y.coerceIn(minOf(r.top,r.bottom),maxOf(r.top,r.bottom)))
    }
    fun covers(l:Layout,p:CameraPose,tolerance:Float=.5f):Boolean {
        val left=p.scale*l.g.dx+p.x;val right=p.scale*(l.g.dx+l.width)+p.x
        val top=p.scale*l.g.dy+p.y;val bottom=p.scale*(l.g.dy+l.height)+p.y
        return left<=tolerance && right>=l.w-tolerance && top<=tolerance && bottom>=l.h-tolerance
    }

    /** The largest zoom the picture's detail allows, at most [wanted]. Below 1.02 there is no movement worth making. */
    fun zoomLimit(l:Layout,wanted:Float)=minOf(wanted,MAX_UPSCALE/l.g.scale)

    /** Where the camera looks: right of centre, away from the title that stands on the left of Home. */
    fun anchorOf(l:Layout)=(l.w*.62f) to (l.h*.45f)

    /** The slow zoom, or null when the picture cannot carry it. */
    fun zoom(l:Layout):CameraPlan? {
        if(!l.usable) return null
        val end=zoomLimit(l,ZOOM_END)
        if(end<1.02f) return null
        val (ax,ay)=anchorOf(l)
        return CameraPlan(CameraPose.REST,clamp(l,CameraPose.about(end,ax,ay)),STABILISE_MS,ZOOM_MS)
    }

    /** One of four gentle trajectories, the same for the same picture (the seed is its identity). */
    fun drift(l:Layout,seed:Int):CameraPlan? {
        if(!l.usable) return null
        val limit=zoomLimit(l,DRIFT_END)
        if(limit<1.04f) return null
        val sx=floatArrayOf(1f,-1f,1f,-1f)[Math.floorMod(seed,4)]
        val sy=floatArrayOf(0f,0f,-1f,1f)[Math.floorMod(seed,4)]
        val ax=l.w*.55f;val ay=l.h*.5f
        // It sets off from the picture as it is shown, then travels up to 2 % of the width and 1 % of the height, inside the overscan.
        val to=clamp(l,CameraPose.about(limit,ax,ay,l.w*.02f*sx,l.h*.01f*sy))
        return CameraPlan(CameraPose.REST,to,STABILISE_MS,DRIFT_MS)
    }

    /**
     * The extra scale a picture needs so that moving it by [offset] pixels sideways shows no edge, about the view's centre.
     * One when its own overscan is enough.
     */
    fun slideScale(l:Layout,offset:Float):Float {
        if(!l.usable) return 1f
        val a=l.w/2f
        val left=(offset+a)/(a-l.g.dx)
        val right=(offset+l.w-a)/(l.g.dx+l.width-a)
        return maxOf(1f,left,right)
    }
    /** The pose at which a picture waits, or leaves, at [dir] times the slide; the scale covers it. */
    fun slidePose(l:Layout,dir:Int,offset:Float):CameraPose {
        val s=slideScale(l,offset)
        return clamp(l,CameraPose.about(s,l.w/2f,l.h/2f,dir*offset,0f))
    }
    /** Where a picture waits or leaves in a slide. A fitted portrait has the wall around it: it is moved, never enlarged. */
    fun slideAt(l:Layout,dir:Int):CameraPose = if(l.usable) slidePose(l,dir,slideOffset(l)) else CameraPose(1f,dir*l.w*SLIDE_SHARE,0f)
    /** The offset used for this picture: the share of the width, lowered when the cover would have to grow more than a tenth. */
    fun slideOffset(l:Layout):Float {
        val wanted=l.w*SLIDE_SHARE
        val a=l.w/2f
        val room=1.1f*minOf(a-l.g.dx,l.g.dx+l.width-a)-a
        return wanted.coerceAtMost(room.coerceAtLeast(0f))
    }
}
