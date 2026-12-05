package dev.plume

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import kotlin.math.cos
import kotlin.math.sin

/** Weather symbols drawn locally on a 100 × 100 grid, with a moon in place of the sun at night. */
internal class NovaSkyIcon(val sky:Sky,val night:Boolean):Drawable() {
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply {strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
    private var shade=255
    private fun fill(color:Int):Paint { pen.style=Paint.Style.FILL;pen.color=color;pen.alpha=shade;return pen }
    private fun line(color:Int,width:Float):Paint { pen.style=Paint.Style.STROKE;pen.strokeWidth=width;pen.color=color;pen.alpha=shade;return pen }

    override fun draw(canvas:Canvas) {
        val side=minOf(bounds.width(),bounds.height())
        if(side<=0) return
        canvas.save()
        canvas.translate(bounds.exactCenterX()-side/2f,bounds.exactCenterY()-side/2f)
        canvas.scale(side/100f,side/100f)
        when(sky) {
            Sky.CLEAR -> light(canvas,50f,50f,24f)
            Sky.MOSTLY_CLEAR -> { light(canvas,45f,42f,22f);cloud(canvas,62f,68f,.6f,pale) }
            Sky.PARTLY -> { light(canvas,36f,34f,19f);cloud(canvas,57f,60f,.92f,pale) }
            Sky.OVERCAST -> { cloud(canvas,62f,38f,.72f,deep);cloud(canvas,46f,60f,1f,pale) }
            Sky.FOG -> { cloud(canvas,50f,38f,.92f,deep);for((i,y) in listOf(66f,77f,88f).withIndex()) canvas.drawLine(20f+i*4,y,80f-(2-i)*5,y,line(pale,5f)) }
            Sky.DRIZZLE -> { cloud(canvas,50f,42f,1f,pale);for(x in listOf(34f,50f,66f)) canvas.drawLine(x,74f,x-3,80f,line(water,5f)) }
            Sky.RAIN -> { cloud(canvas,50f,42f,1f,deep);for(x in listOf(34f,50f,66f)) canvas.drawLine(x,71f,x-7,88f,line(water,6f)) }
            Sky.SLEET -> { cloud(canvas,50f,42f,1f,deep);canvas.drawLine(36f,71f,30f,86f,line(water,6f));flake(canvas,53f,80f);canvas.drawLine(72f,71f,66f,86f,line(water,6f)) }
            Sky.SNOW -> { cloud(canvas,50f,42f,1f,pale);flake(canvas,32f,77f);flake(canvas,51f,86f);flake(canvas,70f,77f) }
            Sky.SHOWERS -> { light(canvas,34f,30f,17f);cloud(canvas,56f,52f,.9f,deep);for(x in listOf(44f,62f)) canvas.drawLine(x,77f,x-6,91f,line(water,6f)) }
            Sky.SNOW_SHOWERS -> { light(canvas,34f,30f,17f);cloud(canvas,56f,52f,.9f,pale);flake(canvas,43f,83f);flake(canvas,66f,83f) }
            Sky.STORM -> { cloud(canvas,50f,40f,1f,deep)
                val bolt=Path().apply {moveTo(55f,58f);lineTo(40f,78f);lineTo(50f,78f);lineTo(44f,96f);lineTo(66f,71f);lineTo(55f,71f);lineTo(62f,58f);close()}
                canvas.drawPath(bolt,fill(sun)) }
            Sky.UNKNOWN -> { canvas.drawPath(cloudPath(50f,52f,1f),line(deep,4f));canvas.drawLine(40f,53f,60f,53f,line(deep,5f)) }
        }
        canvas.restore()
    }

    private fun light(canvas:Canvas,x:Float,y:Float,r:Float) {
        if(night) {
            val moon=Path().apply {addCircle(x,y,r*1.12f,Path.Direction.CW)}
            moon.op(Path().apply {addCircle(x+r*.62f,y-r*.42f,r*.98f,Path.Direction.CW)},Path.Op.DIFFERENCE)
            canvas.drawPath(moon,fill(moonlight))
        } else {
            canvas.drawCircle(x,y,r*.74f,fill(sun))
            for(i in 0 until 8) {
                val angle=Math.PI*i/4
                val dx=cos(angle).toFloat();val dy=sin(angle).toFloat()
                canvas.drawLine(x+dx*r*1.08f,y+dy*r*1.08f,x+dx*r*1.46f,y+dy*r*1.46f,line(sun,r*.19f))
            }
        }
    }
    private fun cloudPath(x:Float,y:Float,scale:Float):Path {
        val path=Path().apply {addRoundRect(x-34,y-4,x+34,y+22,13f,13f,Path.Direction.CW)}
        path.op(Path().apply {addCircle(x-12,y-2,17f,Path.Direction.CW)},Path.Op.UNION)
        path.op(Path().apply {addCircle(x+11,y-8,21f,Path.Direction.CW)},Path.Op.UNION)
        path.transform(android.graphics.Matrix().apply {setScale(scale,scale,x,y)})
        return path
    }
    private fun cloud(canvas:Canvas,x:Float,y:Float,scale:Float,color:Int) { canvas.drawPath(cloudPath(x,y,scale),fill(color)) }
    private fun flake(canvas:Canvas,x:Float,y:Float) {
        for(i in 0 until 3) {
            val angle=Math.PI*i/3
            val dx=cos(angle).toFloat()*6;val dy=sin(angle).toFloat()*6
            canvas.drawLine(x-dx,y-dy,x+dx,y+dy,line(snow,3f))
        }
    }
    override fun setAlpha(alpha:Int) { shade=alpha;invalidateSelf() }
    override fun setColorFilter(filter:ColorFilter?) { pen.colorFilter=filter;invalidateSelf() }
    @Deprecated("Drawable contract")
    override fun getOpacity()=PixelFormat.TRANSLUCENT
    private companion object {
        const val sun=0xfff2c16b.toInt()
        const val moonlight=0xffd5def0.toInt()
        const val pale=0xffd3dce8.toInt()
        const val deep=0xff8f9fb6.toInt()
        const val water=0xff79b4f2.toInt()
        const val snow=0xffeaf2ff.toInt()
    }
}
