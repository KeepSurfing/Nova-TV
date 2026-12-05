package dev.plume

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.asin

/** The decorative court of the NBA page, in its own 740 x 205 composition. */
internal object NovaCourt {
    const val width=740f
    const val height=205f
    const val tilt=-12f
    const val pivotX=455f
    const val pivotY=100f
    val bounds=RectF(10f,-135f,723f,280f)
    private const val axis=72f
    private const val basketDepth=50f
    private const val arcRadius=154f
    /** As on a real court: the straight corners lie 22 feet from the basket's axis, the arc 23.75 feet from it. */
    private const val cornerHalf=arcRadius*22f/23.75f
    /** A three-point line: a straight corner from the baseline, the arc around the basket, the other corner. */
    fun threePoint(left:Boolean):Path {
        val base=if(left) bounds.left else bounds.right
        val basket=if(left) base+basketDepth else base-basketDepth
        val angle=Math.toDegrees(asin((cornerHalf/arcRadius).toDouble())).toFloat()
        val circle=RectF(basket-arcRadius,axis-arcRadius,basket+arcRadius,axis+arcRadius)
        return Path().apply {
            moveTo(base,axis-cornerHalf)
            if(left) arcTo(circle,-angle,2*angle) else arcTo(circle,180f+angle,-2*angle)
            lineTo(base,axis+cornerHalf)
        }
    }
    fun draw(canvas:Canvas,pen:Paint) {
        val state=canvas.save()
        canvas.rotate(tilt,pivotX,pivotY)
        val edge=pen.strokeWidth/2
        canvas.clipRect(bounds.left-edge,bounds.top-edge,bounds.right+edge,bounds.bottom+edge)
        canvas.drawRect(bounds,pen)
        val middle=bounds.centerX()
        canvas.drawLine(middle,bounds.top,middle,bounds.bottom,pen)
        canvas.drawCircle(middle,axis,55f,pen)
        canvas.drawPath(threePoint(true),pen);canvas.drawPath(threePoint(false),pen)
        canvas.drawRect(bounds.left,28f,143f,116f,pen)
        canvas.drawRect(590f,28f,bounds.right,116f,pen)
        canvas.restoreToCount(state)
    }
}
