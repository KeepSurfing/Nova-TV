package dev.plume

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.LruCache
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

internal const val glowPeak=.24f
internal const val paleGlowPeak=.18f
internal const val glowMs=150L
/** How far the glow reaches beyond its banner, in reference units. */
internal const val glowReachX=44
internal const val glowReachY=34
/** The focused tile grows by this factor: the light starts at its visible edge. */
private const val tileLift=1.08f

internal object NovaGlow {
    private val cache=LruCache<String,Int>(96)
    val neutral=Color.rgb(190,205,225)
    private fun brand(pkg:String):Int?=when(pkg){
        "com.netflix.ninja","com.google.android.youtube.tv" -> Color.rgb(252,52,61)
        "com.amazon.amazonvideo.livingroom" -> Color.rgb(23,182,242)
        "com.canal.android.canal" -> Color.rgb(228,233,241)
        else -> null
    }
    fun sample(bitmap:Bitmap):Int {
        if(bitmap.isRecycled || bitmap.config==Bitmap.Config.HARDWARE)return neutral
        // A white ground or white lettering would drown the brand colour: it only counts when nothing else does.
        return dominant(bitmap,false) ?: dominant(bitmap,true) ?: neutral
    }
    private fun dominant(bitmap:Bitmap,white:Boolean):Int? {
        val weights=IntArray(512);val reds=IntArray(512);val greens=IntArray(512);val blues=IntArray(512)
        for(y in 0 until 12) for(x in 0 until 12){
            val c=bitmap.getPixel((2*x+1)*bitmap.width/24,(2*y+1)*bitmap.height/24)
            val r=Color.red(c);val g=Color.green(c);val b=Color.blue(c);val light=maxOf(r,g,b)
            if(Color.alpha(c)<96 || light<48 || !white && minOf(r,g,b)>232)continue
            val bin=(r/32)*64+(g/32)*8+b/32
            val weight=1+(light-minOf(r,g,b))/32
            weights[bin]+=weight;reds[bin]+=r*weight;greens[bin]+=g*weight;blues[bin]+=b*weight
        }
        val index=weights.indices.maxBy {weights[it]};val n=weights[index]
        return if(n==0) null else Color.rgb(reds[index]/n,greens[index]/n,blues[index]/n)
    }
    private fun washedOut(hsv:FloatArray)=hsv[1]<.18f && hsv[2]>.8f
    /** The colour as light: saturation and brightness are held back, whatever the banner. */
    fun restrained(color:Int):Int {
        val hsv=FloatArray(3);Color.colorToHSV(color,hsv)
        val pale=washedOut(hsv)
        hsv[1]=minOf(hsv[1],.74f);hsv[2]=minOf(hsv[2],if(pale).82f else .92f)
        return Color.HSVToColor(hsv)
    }
    /** Strongest opacity of the glow. A white or grey one is weaker: it reads brighter than a colour. */
    fun peak(color:Int):Float {
        val hsv=FloatArray(3);Color.colorToHSV(color,hsv)
        return if(washedOut(hsv)) paleGlowPeak else glowPeak
    }
    fun custom(key:String,bitmap:Bitmap):Int=cache.get(key) ?: sample(bitmap).also {cache.put(key,it)}
    // App discovery runs on the provider worker. Only the small sample is created here.
    fun banner(pkg:String,updated:Long,icon:Drawable?):Int {
        brand(pkg)?.let {return it}
        val key="$pkg/$updated"
        cache.get(key)?.let {return it}
        val drawable=icon?.constantState?.newDrawable()?.mutate() ?: return neutral
        val pixels=Bitmap.createBitmap(24,16,Bitmap.Config.ARGB_8888)
        return try{
            drawable.setBounds(0,0,24,16);drawable.draw(Canvas(pixels));sample(pixels).also {cache.put(key,it)}
        }finally{pixels.recycle()}
    }
    fun fallback(pkg:String)=brand(pkg) ?: neutral
}

/**
 * Soft ambient light behind a favourite banner. The falloff is a small opacity map, computed once for a banner
 * size and drawn with the application's colour: no blur and no per frame work.
 */
internal class FavoriteHalo(private val stage:NovaStage,color:Int,private val bannerWidth:Int,private val bannerHeight:Int):View(stage.context) {
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val area=RectF()
    private val map=falloff(bannerWidth,bannerHeight)
    var tint=color
        set(value){if(value!=field){field=value;colour();invalidate()}}
    init{alpha=0f;importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO;colour()}
    private fun colour(){
        val light=NovaGlow.restrained(tint)
        paint.color=(light and 0xffffff) or ((NovaGlow.peak(tint)*255).toInt() shl 24)
    }
    override fun hasOverlappingRendering()=false
    override fun onDraw(canvas:Canvas){
        area.set(0f,0f,width.toFloat(),height.toFloat());canvas.drawBitmap(map,null,area,paint)
    }
    fun light(on:Boolean){
        animate().cancel()
        val target=if(on)1f else 0f
        if(stage.motion && ValueAnimator.areAnimatorsEnabled()) animate().alpha(target).setDuration(glowMs).start() else alpha=target
    }
    companion object {
        private const val step=3
        private val maps=LruCache<Long,Bitmap>(8)
        private fun falloff(w:Int,h:Int):Bitmap {
            val key=(w.toLong() shl 32) or h.toLong()
            maps.get(key)?.let {return it}
            val fullWidth=w+2*glowReachX;val fullHeight=h+2*glowReachY
            val columns=(fullWidth+step-1)/step;val rows=(fullHeight+step-1)/step
            val halfWidth=w*tileLift/2;val halfHeight=h*tileLift/2;val corner=14f
            // The same distance on every side, short enough to end inside the view: no hard boundary.
            val reach=minOf(fullWidth/2f-halfWidth,fullHeight/2f-halfHeight)-step
            val pixels=IntArray(columns*rows)
            for(row in 0 until rows) for(column in 0 until columns) {
                val x=abs((column+.5f)*fullWidth/columns-fullWidth/2f)-(halfWidth-corner)
                val y=abs((row+.5f)*fullHeight/rows-fullHeight/2f)-(halfHeight-corner)
                val distance=(hypot(maxOf(x,0f),maxOf(y,0f))-corner).coerceAtLeast(0f)
                val near=(1f-distance/reach).coerceIn(0f,1f)
                pixels[row*columns+column]=(near.pow(1.7f)*255).roundToInt() shl 24
            }
            val full=Bitmap.createBitmap(pixels,columns,rows,Bitmap.Config.ARGB_8888)
            val opacity=full.extractAlpha();full.recycle()
            maps.put(key,opacity)
            return opacity
        }
    }
}
