package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable

/*
 * The broadcaster's pictures of NBA Extra, fetched with the publisher artwork consent and never bundled: the show's
 * logo on its beIN SPORTS podcast page for the card, and the studio picture of the French TV guide for the backdrop.
 */
internal const val EXTRA_COVER="https://artworks.360.audion.fm/f159764d-c16c-4b11-b7b5-0d7d774736c9.png?width=800&height=800"
internal const val EXTRA_STUDIO="https://static-cdn.tv.sfr.net/data/img/pl/7/0/4/16008407.jpg"

/**
 * The square cover on a wide card. It is shown a little larger than the card is high and raised, so that the logo
 * stays above the caption, and its foot, with the channel's name the card already carries, is left out. Around it
 * the wall goes on: each line takes the shade of the uncoloured pixels near the cover's own edge.
 */
internal class NovaExtraCover(private val cover:Bitmap):Drawable() {
    private fun wall(from:Int,band:Int):Bitmap {
        val line=IntArray(band);val column=IntArray(cover.height)
        var shade=0xff808080.toInt()
        for(y in column.indices) {
            cover.getPixels(line,0,band,from,y,band,1)
            var red=0;var green=0;var blue=0;var count=0
            for(pixel in line) {
                val r=pixel shr 16 and 255;val g=pixel shr 8 and 255;val b=pixel and 255
                if(maxOf(r,g,b)-minOf(r,g,b)<24) {red+=r;green+=g;blue+=b;count++}
            }
            if(count>0) shade=(255 shl 24) or (red/count shl 16) or (green/count shl 8) or (blue/count)
            column[y]=shade
        }
        return Bitmap.createBitmap(column,1,cover.height,Bitmap.Config.ARGB_8888)
    }
    private val band=maxOf(1,cover.width*18/100)
    private val left=wall(0,band)
    private val right=wall(cover.width-band,band)
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val middle=RectF()
    private val side=RectF()
    private val column=Rect(0,0,1,cover.height)
    private val shown=Rect(0,0,cover.width,cover.height*885/1000)
    override fun onBoundsChange(box:Rect) {
        val high=box.height()*1.08f;val wide=high*cover.width/cover.height
        val x=box.exactCenterX()-wide/2;val y=box.top-box.height()*.06f
        middle.set(x,y,x+wide,y+high*shown.height()/cover.height)
    }
    override fun draw(canvas:Canvas) {
        val box=bounds
        if(box.isEmpty) return
        val state=canvas.save()
        canvas.clipRect(box)
        val foot=middle.top+box.height()*1.08f
        side.set(box.left.toFloat(),middle.top,box.exactCenterX(),foot);canvas.drawBitmap(left,column,side,paint)
        side.set(box.exactCenterX(),middle.top,box.right.toFloat(),foot);canvas.drawBitmap(right,column,side,paint)
        canvas.drawBitmap(cover,shown,middle,paint)
        canvas.restoreToCount(state)
    }
    override fun setAlpha(alpha:Int) {}
    override fun setColorFilter(filter:ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity()=PixelFormat.OPAQUE
}

/**
 * NOVA's own visual for NBA Extra, with the programme's exact title: it is not beIN SPORTS artwork. It stands in
 * while publisher artwork is off or the broadcaster pictures cannot be fetched.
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
