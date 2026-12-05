package dev.plume

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable

/**
 * NOVA's own visual for NBA Extra, with the programme's exact title: it is not beIN SPORTS artwork.
 * Drawn as shapes on a 960 x 540 composition, so that the card and the backdrop stay sharp at any display size.
 * The card shows the title large; the backdrop keeps it on the upper right, clear of the hero's text and the row.
 */
internal class NovaExtraArt(private val panorama:Boolean):Drawable() {
    private val ground=Paint(Paint.DITHER_FLAG).apply {
        shader=LinearGradient(0f,0f,960f,540f,intArrayOf(0xff0b1424.toInt(),0xff18324d.toInt(),0xff0a101b.toInt()),
            floatArrayOf(0f,.58f,1f),Shader.TileMode.CLAMP)
    }
    private val court=Paint(Paint.ANTI_ALIAS_FLAG).apply {style=Paint.Style.STROKE;strokeWidth=3f;color=0x4a8fb4c8}
    private val seam=Paint(Paint.ANTI_ALIAS_FLAG).apply {style=Paint.Style.STROKE;color=0xe61c100a.toInt()}
    private val leather=Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val word=Paint(Paint.ANTI_ALIAS_FLAG).apply {typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)}
    private val cx=if(panorama) 842f else 742f
    private val cy=if(panorama) 134f else 168f
    private val radius=if(panorama) 108f else 214f
    private val ball=Path().apply {addCircle(cx,cy,radius,Path.Direction.CW)}
    private val seams=Path().apply {
        moveTo(cx,cy-radius);lineTo(cx,cy+radius);moveTo(cx-radius,cy);lineTo(cx+radius,cy)
        for(side in intArrayOf(-1,1)) {
            moveTo(cx+side*radius*.66f,cy-radius*.76f)
            cubicTo(cx+side*radius*.24f,cy-radius*.34f,cx+side*radius*.24f,cy+radius*.34f,cx+side*radius*.66f,cy+radius*.76f)
        }
    }
    init {
        leather.shader=RadialGradient(cx-radius*.35f,cy-radius*.4f,radius*1.5f,
            intArrayOf(0xffd6853f.toInt(),0xff9b5025.toInt(),0xff341b11.toInt()),floatArrayOf(0f,.5f,1f),Shader.TileMode.CLAMP)
        seam.strokeWidth=radius*.032f
    }
    override fun draw(canvas:Canvas) {
        val box=bounds
        if(box.isEmpty) return
        val state=canvas.save()
        canvas.clipRect(box)
        val scale=maxOf(box.width()/960f,box.height()/540f)
        canvas.translate(box.exactCenterX()-480*scale,box.exactCenterY()-270*scale);canvas.scale(scale,scale)
        canvas.drawRect(0f,0f,960f,540f,ground)
        canvas.drawCircle(cx,cy,radius*1.42f,court)
        canvas.drawLine(0f,cy+radius*1.42f,960f,cy+radius*.5f,court)
        canvas.drawPath(ball,leather)
        val clip=canvas.save();canvas.clipPath(ball);canvas.drawPath(seams,seam);canvas.restoreToCount(clip)
        canvas.drawPath(ball,seam)
        if(panorama) title(canvas,610f,134f,86f,198f,58f) else title(canvas,54f,252f,164f,356f,100f)
        canvas.restoreToCount(state)
    }
    private fun title(canvas:Canvas,x:Float,first:Float,large:Float,second:Float,small:Float) {
        word.setShadowLayer(16f,0f,4f,0xcc070b12.toInt())
        word.color=NovaDesign.pearl;word.textSize=large;word.letterSpacing=.02f
        canvas.drawText("NBA",x,first,word)
        word.color=NovaDesign.accent;word.textSize=small;word.letterSpacing=.16f
        canvas.drawText("Extra".uppercase(java.util.Locale.ROOT),x+4,second,word)
    }
    override fun getIntrinsicWidth()=960
    override fun getIntrinsicHeight()=540
    override fun setAlpha(alpha:Int) {}
    override fun setColorFilter(filter:ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity()=PixelFormat.OPAQUE
}
