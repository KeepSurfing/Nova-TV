package dev.plume

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import java.util.Locale

/** The test patterns of the Quality Lab, drawn on a buffer of exactly 3840 × 2160. Pure drawing: nothing here reads the screen. */
internal object LabPatterns {
    const val width=3840
    const val height=2160
    val names=listOf("grid" to ("Quadrillage 1 pixel" to "One-pixel grid"),"ramp" to ("Dégradé de gris" to "Grey ramp"),
        "bars" to ("Barres et noirs" to "Bars and blacks"),"chart" to ("Mire de résolution" to "Resolution chart"))

    fun draw(kind:String,canvas:Canvas,w:Int=width,h:Int=height) {
        val paint=Paint()
        when(kind) {
            "grid"->{
                // Alternate pixels: any scaling between the buffer and the panel turns this into grey.
                val tile=Bitmap.createBitmap(2,2,Bitmap.Config.ARGB_8888).apply {
                    setPixel(0,0,Color.WHITE);setPixel(1,1,Color.WHITE);setPixel(1,0,Color.BLACK);setPixel(0,1,Color.BLACK)}
                paint.shader=BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
                canvas.drawRect(0f,0f,w.toFloat(),h.toFloat(),paint)
            }
            "ramp"->{
                paint.shader=LinearGradient(0f,0f,w.toFloat(),0f,Color.BLACK,Color.WHITE,Shader.TileMode.CLAMP)
                canvas.drawRect(0f,0f,w.toFloat(),h/2f,paint)
                paint.shader=null;paint.color=Color.BLACK;canvas.drawRect(0f,h/2f,w.toFloat(),h.toFloat(),paint)
                // Near black and near white, in steps of one level: what a display crushes or clips.
                for(i in 0 until 16) {
                    paint.color=Color.rgb(i,i,i);canvas.drawRect(i*w/32f,h*.6f,(i+1)*w/32f,h*.8f,paint)
                    val up=240+i;paint.color=Color.rgb(up,up,up);canvas.drawRect(w/2f+i*w/32f,h*.6f,w/2f+(i+1)*w/32f,h*.8f,paint)
                }
            }
            "bars"->{
                val colors=intArrayOf(Color.WHITE,Color.YELLOW,Color.CYAN,Color.GREEN,Color.MAGENTA,Color.RED,Color.BLUE,Color.BLACK)
                for((i,c) in colors.withIndex()) {paint.color=c;canvas.drawRect(i*w/8f,0f,(i+1)*w/8f,h*.7f,paint)}
                paint.color=Color.rgb(16,16,16);canvas.drawRect(0f,h*.7f,w/2f,h.toFloat(),paint)
                paint.color=Color.rgb(235,235,235);canvas.drawRect(w/2f,h*.7f,w.toFloat(),h.toFloat(),paint)
            }
            else->{
                canvas.drawColor(Color.rgb(24,24,24))
                paint.color=Color.WHITE;paint.strokeWidth=1f
                var x=0f;var step=4f
                // Lines one, two, four… pixels apart: the first pair that is no longer separated is the limit of what is shown.
                while(x<w/2f && step<512f) {canvas.drawLine(x,0f,x,h/3f,paint);x+=step;step+=1f}
                paint.style=Paint.Style.STROKE;canvas.drawRect(0f,0f,w-1f,h-1f,paint)
                paint.style=Paint.Style.FILL;paint.textSize=h/12f;paint.typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);paint.textAlign=Paint.Align.CENTER
                canvas.drawText("$w × $h",w/2f,h*.6f,paint)
                paint.textSize=h/30f;canvas.drawText("NOVA Quality Lab",w/2f,h*.7f,paint)
            }
        }
    }
}

/**
 * The patterns and the diagnostic player of the Quality Lab. They open over the page on the household's request, in the
 * foreground, and close with Back or when NOVA leaves the screen. Neither changes the display mode, and neither reads
 * the screen: the pattern is drawn by NOVA into its own buffer, the player plays a file the household chose.
 */
internal class NovaLabSurface(private val a:NovaHomeActivity) {
    var last:String?=null;private set
    var playerLast:String?=null;private set
    private var root:FrameLayout?=null
    private var player:MediaPlayer?=null
    private var stats:TextView?=null
    private var kind=0
    private val handler=Handler(Looper.getMainLooper())
    private val tick=object:Runnable {override fun run() {report();handler.postDelayed(this,1000)}}
    val open get()=root!=null

    private fun french()=a.words("fr","en")=="fr"
    private fun label(text:String)=TextView(a).apply {
        setTextColor(Color.WHITE);setBackgroundColor(0xB0000000.toInt());textSize=18f;setPadding(24,12,24,12);this.text=text
    }

    /** Shows the pattern [index] of [LabPatterns.names]. */
    fun pattern(index:Int) {
        val host=a.overlayHost() ?: return
        close()
        kind=index.mod(LabPatterns.names.size)
        val name=LabPatterns.names[kind]
        val frame=FrameLayout(a).apply {setBackgroundColor(Color.BLACK);isFocusable=false}
        val surface=SurfaceView(a)
        frame.addView(surface,FrameLayout.LayoutParams(-1,-1))
        val note=label((if(french()) name.second.first else name.second.second)+"   ·   ← →   ·   "+(if(french()) "Retour pour fermer" else "Back to close")).apply {tag="lab:note"}
        frame.addView(note,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.START).apply {setMargins(32,24,0,0)})
        surface.holder.setFixedSize(LabPatterns.width,LabPatterns.height)
        surface.holder.addCallback(object:SurfaceHolder.Callback {
            override fun surfaceCreated(holder:SurfaceHolder) {}
            override fun surfaceChanged(holder:SurfaceHolder,format:Int,w:Int,h:Int) {
                val canvas=runCatching {if(android.os.Build.VERSION.SDK_INT>=26) holder.lockHardwareCanvas() else holder.lockCanvas()}.getOrNull() ?: run {
                    last=LabPatterns.names[kind].first+" : "+(if(french()) "surface refusée" else "surface refused");return
                }
                try {LabPatterns.draw(LabPatterns.names[kind].first,canvas,w,h)} finally {holder.unlockCanvasAndPost(canvas)}
                last=String.format(Locale.ROOT,"%s · %s %d × %d · %s %d × %d",LabPatterns.names[kind].first,
                    if(french()) "buffer demandé" else "buffer asked",LabPatterns.width,LabPatterns.height,if(french()) "obtenu" else "got",w,h)
                (frame.findViewWithTag<TextView>("lab:note"))?.text=(if(french()) name.second.first else name.second.second)+"   ·   "+w+" × "+h+"   ·   ← →"
            }
            override fun surfaceDestroyed(holder:SurfaceHolder) {}
        })
        host.addView(frame,FrameLayout.LayoutParams(-1,-1));root=frame
    }

    /** Plays a video the household chose, and shows what the player reports of it. */
    fun play(uri:Uri) {
        val host=a.overlayHost() ?: return
        close()
        val frame=FrameLayout(a).apply {setBackgroundColor(Color.BLACK)}
        val surface=SurfaceView(a)
        frame.addView(surface,FrameLayout.LayoutParams(-1,-1))
        val text=label("…").apply {tag="lab:stats"}
        frame.addView(text,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.START).apply {setMargins(32,24,0,0)})
        stats=text
        surface.holder.addCallback(object:SurfaceHolder.Callback {
            override fun surfaceCreated(holder:SurfaceHolder) {
                val p=MediaPlayer()
                player=p
                runCatching {
                    p.setDataSource(a,uri);p.setDisplay(holder);p.isLooping=true
                    p.setOnErrorListener {_,what,extra->playerLast="error $what/$extra";report();true}
                    p.setOnPreparedListener {it.start();handler.removeCallbacks(tick);handler.post(tick)}
                    p.prepareAsync()
                }.onFailure {playerLast=(if(french()) "lecture impossible : " else "cannot play: ")+it.javaClass.simpleName;text.text=playerLast}
            }
            override fun surfaceChanged(holder:SurfaceHolder,format:Int,w:Int,h:Int) {}
            override fun surfaceDestroyed(holder:SurfaceHolder) {handler.removeCallbacks(tick);runCatching {player?.release()};player=null}
        })
        host.addView(frame,FrameLayout.LayoutParams(-1,-1));root=frame
    }

    private fun report() {
        val p=player ?: return
        val m=runCatching {p.metrics}.getOrNull()
        fun s(key:String)=m?.get(key)?.toString() ?: "—"
        val line=String.format(Locale.ROOT,"%s × %s · %s · %s %s / %s %s",s("android.media.mediaplayer.width"),s("android.media.mediaplayer.height"),s("android.media.mediaplayer.video.codec").ifEmpty {"—"},
            if(french()) "images" else "frames",s("android.media.mediaplayer.frames"),if(french()) "perdues" else "dropped",s("android.media.mediaplayer.dropped"))
        playerLast=line;stats?.text=line+"   ·   "+(if(french()) "Retour pour fermer" else "Back to close")
    }

    /** Back closes. Left and right change the pattern. Every other key is kept from the page behind. */
    fun key(event:KeyEvent):Boolean {
        if(!open) return false
        if(event.action==KeyEvent.ACTION_DOWN) when(event.keyCode) {
            KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_ESCAPE,KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER->{close();return true}
            KeyEvent.KEYCODE_DPAD_RIGHT->if(player==null) {pattern(kind+1);return true}
            KeyEvent.KEYCODE_DPAD_LEFT->if(player==null) {pattern(kind-1);return true}
        }
        return true
    }

    fun close() {
        handler.removeCallbacks(tick)
        runCatching {player?.release()};player=null;stats=null
        root?.let {(it.parent as? android.view.ViewGroup)?.removeView(it)};root=null
    }
}

/** The ten-second measurement of the Quality Lab: frame times while the household uses the remote, kept in memory only. */
internal class NovaLabMeter(private val a:NovaHomeActivity) {
    var last:FrameStats?=null;private set
    var measuring=false;private set
    private val handler=Handler(Looper.getMainLooper())
    private var listener:android.view.Window.OnFrameMetricsAvailableListener?=null
    private val samples=FloatArray(2048)
    private var count=0
    private var budget=16.7f
    private val finish=Runnable {stop(true)}

    fun measure(ms:Long=10_000L) {
        stop(false)
        count=0;measuring=true
        budget=1000f/(a.windowManager.defaultDisplay.refreshRate.takeIf {it>0f} ?: 60f)
        listener=android.view.Window.OnFrameMetricsAvailableListener {_,metrics,_->
            if(count<samples.size) samples[count]=metrics.getMetric(android.view.FrameMetrics.TOTAL_DURATION)/1e6f
            count++
        }.also {a.window.addOnFrameMetricsAvailableListener(it,handler)}
        handler.postDelayed(finish,ms)
        if(a.page.startsWith("diag:lab")) a.draw()
    }

    fun stop(keep:Boolean) {
        handler.removeCallbacks(finish)
        listener?.let {a.window.removeOnFrameMetricsAvailableListener(it)};listener=null
        if(measuring && keep) last=FrameStats.of(samples,count,budget)
        measuring=false
        if(keep && a.page.startsWith("diag:lab") && !a.isDestroyed) a.draw()
    }
}
