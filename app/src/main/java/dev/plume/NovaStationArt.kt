package dev.plume

import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import android.widget.ImageView

internal fun stationSurface(bitmap:Bitmap):Int {
    var brightness=0L;var weight=0L
    for(y in 0 until bitmap.height step maxOf(1,bitmap.height/24)) for(x in 0 until bitmap.width step maxOf(1,bitmap.width/40)) {
        val pixel=bitmap.getPixel(x,y);val alpha=Color.alpha(pixel)
        brightness+=(Color.red(pixel)*299L+Color.green(pixel)*587L+Color.blue(pixel)*114L)*alpha
        weight+=alpha
    }
    return if(weight>0 && brightness/weight<120000) 0xffe9edf0.toInt() else 0xff182331.toInt()
}

internal fun NovaLive.paintLogo(c:LiveChannel,view:ImageView,width:Int,stage:NovaStage=a.ui,onShown:(Boolean)->Unit={}) {
    val keys=logoSources(c)
    view.scaleType=ImageView.ScaleType.FIT_CENTER
    val pad=stage.px(if(width>140) 9 else 4)
    view.setPadding(pad,pad,pad,pad)
    fun tryArt(at:Int) {
        if(at>=keys.size){view.visibility=View.GONE;onShown(false);return}
        a.art.load(keys[at],"tv:"+c.id,a.online,stage.px(width)){image->
            if(!stage.released) {
                if(image==null) tryArt(at+1) else {
                    val color=when(prefs.getString("tv_plate:"+c.id,null)){"dark"->0xff182331.toInt();"light"->0xffe9edf0.toInt();else->stationSurface(image)}
                    view.background=stage.shape(color,9);view.setImageBitmap(image);view.visibility=View.VISIBLE;onShown(true)
                }
            }
        }
    }
    tryArt(0)
}

internal val bundledStationArt = mapOf(
    "tf1" to R.drawable.station_tf1,
    "france2" to R.drawable.station_france2,
    "france3" to R.drawable.station_france3,
    "france4" to R.drawable.station_france4,
    "france5" to R.drawable.station_france5,
    "arte" to R.drawable.station_arte,
    "m6" to R.drawable.station_m6,
    "bfmtv" to R.drawable.station_bfmtv,
    "cnews" to R.drawable.station_cnews,
    "gulli" to R.drawable.station_gulli,
    "w9" to R.drawable.station_w9,
    "tmc" to R.drawable.station_tmc,
    "6ter" to R.drawable.station_6ter,
    "t18" to R.drawable.station_t18,
    "lci" to R.drawable.station_lci,
    "franceinfo" to R.drawable.station_franceinfo,
    "cstar" to R.drawable.station_cstar,
    "lequipe" to R.drawable.station_lequipe,
    "novo19" to R.drawable.station_novo19,
    "rmcstory" to R.drawable.station_rmcstory,
    "parispremiere" to R.drawable.station_parispremiere,
    "tfx" to R.drawable.station_tfx,
    "tf1series" to R.drawable.station_tf1series,
    "rmcdecouverte" to R.drawable.station_rmcdecouverte,
    "rmclife" to R.drawable.station_rmclife,
    "lcp" to R.drawable.station_lcp
)
