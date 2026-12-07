package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import kotlin.math.PI
import kotlin.math.sin

/** One frame of the moving wall every other refresh of a 60 Hz television. */
internal const val wallFrameMs=33L
/** The page settles before its wall starts; a wall that is covered by an overlay looks again this often. */
internal const val wallStartMs=700L
internal const val wallRestMs=300L
/** The wall holds still while the remote is used: the frames then belong to the focus. */
internal const val wallAfterKeyMs=700L
internal const val wallColumns=32
internal const val wallRows=18
/** No point of the wall travels further than this, in pixels of a 1920 wide window. */
internal const val wallReach=38f
/** The subtle depth given to the wall by the focus: how far its interior leans, in pixels of a 1920 wide window. */
internal const val wallParallaxReach=14f

/** How long the walls have moved. Shared, so that a rebuilt Home takes the movement up where it was. */
internal var wallTime=0L

/**
 * Where the points of the mesh are at a time. The cloth is flat at time 0, so the movement starts from the still
 * wall. Points of the border only slide along it: no gap can open at an edge of the window.
 */
internal fun wallMesh(points:FloatArray,width:Int,height:Int,time:Long,lean:Double=0.0) {
    val scale=width/1920.0
    val seconds=time/1000.0
    fun ease(x:Double):Double { val t=x.coerceIn(0.0,1.0);return t*t*(3-2*t) }
    fun wave(place:Double,turns:Double)=sin(2*PI*(place+turns))-sin(2*PI*place)
    var i=0
    for(row in 0..wallRows) {
        val v=row.toDouble()/wallRows
        val upright=ease(minOf(v/.25,(1-v)/.14))
        for(column in 0..wallColumns) {
            val u=column.toDouble()/wallColumns
            val sideways=ease(minOf(u,1-u)/.12)
            val swell=13*wave(1.1*u+.35*v,-seconds/13)+6*wave(2.0*u-.6*v,seconds/22)
            val drift=9*wave(.5*u+.8*v,-seconds/18)
            points[i++]=(u*width+(drift+lean)*sideways*scale).toFloat()
            points[i++]=(v*height+swell*upright*scale).toFloat()
        }
    }
}

/**
 * The neutral wall as one picture of the window's size, drawn through the mesh: one textured pass, like the still
 * wall, and no path is rasterised again.
 */
internal class NovaLivingWall {
    private var picture:Bitmap?=null
    val bytes get()=picture?.allocationByteCount?.toLong() ?: 0L
    private val points=FloatArray((wallColumns+1)*(wallRows+1)*2)
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
    fun draw(canvas:Canvas,still:Drawable,width:Int,height:Int,lean:Float=0f) {
        if(width<=0 || height<=0) return
        val image=picture?.takeIf {it.width==width && it.height==height} ?: Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also {
            still.setBounds(0,0,width,height);still.draw(Canvas(it));picture=it
        }
        wallMesh(points,width,height,wallTime,lean.toDouble())
        canvas.drawBitmapMesh(image,wallColumns,wallRows,points,0,null,0,paint)
    }
}
