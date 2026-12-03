package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.util.LruCache
import android.view.View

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
        val weights=IntArray(512);val reds=IntArray(512);val greens=IntArray(512);val blues=IntArray(512)
        for(y in 0 until 12) for(x in 0 until 12){
            val c=bitmap.getPixel((2*x+1)*bitmap.width/24,(2*y+1)*bitmap.height/24)
            val r=Color.red(c);val g=Color.green(c);val b=Color.blue(c);val light=maxOf(r,g,b)
            if(Color.alpha(c)<96 || light<48)continue
            val bin=(r/32)*64+(g/32)*8+b/32
            val weight=1+(light-minOf(r,g,b))/32
            weights[bin]+=weight;reds[bin]+=r*weight;greens[bin]+=g*weight;blues[bin]+=b*weight
        }
        val index=weights.indices.maxBy {weights[it]};val n=weights[index]
        return if(n==0) neutral else Color.rgb(reds[index]/n,greens[index]/n,blues[index]/n)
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

internal class FavoriteHalo(private val stage:NovaStage,color:Int):View(stage.context) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    var tint=color
        set(value){if(value!=field){field=value;shader();invalidate()}}
    init{alpha=0f;importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO}
    private fun shader(){
        paint.shader=RadialGradient(.5f,.5f,.5f,intArrayOf(tint,tint,(tint and 0xffffff) or 0x66000000,tint and 0xffffff),
            floatArrayOf(0f,.65f,.84f,1f),Shader.TileMode.CLAMP)
    }
    override fun onSizeChanged(w:Int,h:Int,ow:Int,oh:Int){shader()}
    override fun onDraw(canvas:Canvas){
        val id=canvas.save();canvas.scale(width.toFloat(),height.toFloat());canvas.drawRect(0f,0f,1f,1f,paint);canvas.restoreToCount(id)
    }
    fun light(on:Boolean){
        animate().cancel()
        if(stage.motion) animate().alpha(if(on).94f else 0f).setDuration(135).start() else alpha=if(on).94f else 0f
    }
}
