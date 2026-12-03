package dev.plume

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.SystemClock
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Test APK only. The normal window and the independent buffer draw the same pattern. */
internal fun Instrumentation.surfaceProbe() {
    val result=Bundle()
    var activity:NovaHomeActivity?=null
    fun pattern(canvas:Canvas){
        val w=canvas.width;val h=canvas.height;val p=Paint()
        canvas.drawColor(Color.rgb(17,24,33))
        p.color=Color.WHITE
        for(x in 0 until w step 2) canvas.drawRect(x.toFloat(),h*.15f,x+1f,h*.38f,p)
        for(i in 0 until 96) for(j in 0 until 96) if((i+j)%2==0)
            canvas.drawRect(w*.45f+i,h*.48f+j,w*.45f+i+1,h*.48f+j+1,p)
        p.strokeWidth=1f
        canvas.drawLine(0f,h-1f,w-1f,h*.41f,p)
        p.isAntiAlias=true;p.textSize=16f
        canvas.drawText("NOVA  •  ${w} × ${h}  •  1 px",36f,44f,p)
    }
    fun capture(name:String){
        val bitmap=checkNotNull(uiAutomation.takeScreenshot())
        val dir=File(targetContext.getExternalFilesDir(null),"surface-probe").apply {mkdirs()}
        File(dir,"$name.png").outputStream().use {check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))};bitmap.recycle()
        sendStatus(1,Bundle().apply {putString("phase",name)})
        SystemClock.sleep(9000)
    }
    try{
        val intent=Intent(Intent.ACTION_MAIN).setClassName(targetContext.packageName,"dev.plume.NovaHomeActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val a=startActivitySync(intent) as NovaHomeActivity
        activity=a
        val frame=android.widget.FrameLayout(a)
        val plain=CountDownLatch(1)
        runOnMainSync {
            a.addContentView(frame,android.view.ViewGroup.LayoutParams(-1,-1))
            frame.addView(object:View(a){
                override fun onDraw(canvas:Canvas){
                    pattern(canvas);result.putString("view_canvas","${canvas.width}x${canvas.height}");plain.countDown()
                }
            })
        }
        check(plain.await(8,TimeUnit.SECONDS));SystemClock.sleep(450);capture("framework-view")
        val latched=CountDownLatch(1)
        runOnMainSync {
            frame.removeAllViews()
            val layer=SurfaceView(a)
            layer.holder.setFixedSize(3840,2160)
            layer.holder.addCallback(object:SurfaceHolder.Callback{
                override fun surfaceCreated(holder:SurfaceHolder){}
                override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){
                    val c=holder.lockHardwareCanvas()
                    try{pattern(c);result.putString("surface_canvas","${c.width}x${c.height}")}finally{holder.unlockCanvasAndPost(c)}
                    result.putString("surface_frame","${holder.surfaceFrame.width()}x${holder.surfaceFrame.height()}")
                    result.putString("surface_view","${layer.width}x${layer.height}");latched.countDown()
                }
                override fun surfaceDestroyed(holder:SurfaceHolder){}
            })
            frame.addView(layer,android.widget.FrameLayout.LayoutParams(-1,-1))
        }
        check(latched.await(8,TimeUnit.SECONDS));SystemClock.sleep(550);capture("fixed-surface")
        result.putString("stream","OK")
    }catch(t:Throwable){result.putString("stream",t.toString())}
    finally{runOnMainSync{activity?.finish()}}
    finish(if(result.getString("stream")=="OK")Activity.RESULT_OK else Activity.RESULT_CANCELED,result)
}
