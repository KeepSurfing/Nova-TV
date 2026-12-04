package dev.plume

import android.graphics.*
import android.view.View
import android.widget.FrameLayout
import kotlin.math.hypot

/** Three native drawing layers. The first two reproduce the existing dimming preset. */
internal class NovaCinema(private val stage:NovaStage,private val container:FrameLayout) {
    private val horizontal=View(stage.context)
    private val vertical=View(stage.context)
    private val tone=object:View(stage.context) {
        private val edge=Paint()
        private val wash=Paint()
        var strength=0
        override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
            if(w<=0 || h<=0) return
            edge.shader=RadialGradient(w*.63f,h*.39f,hypot(w*.72f,h*.76f),
                intArrayOf(0x00081120,0x00081120,0xaf071326.toInt()),floatArrayOf(0f,.36f,1f),Shader.TileMode.CLAMP)
            wash.shader=LinearGradient(0f,h.toFloat(),w*.86f,0f,
                intArrayOf(0x6c183a50,0x002f3038,0x30482713),null,Shader.TileMode.CLAMP)
        }
        override fun onDraw(canvas:Canvas){
            edge.alpha=strength*255/100;wash.alpha=edge.alpha
            canvas.drawRect(0f,0f,width.toFloat(),height.toFloat(),edge)
            canvas.drawRect(0f,0f,width.toFloat(),height.toFloat(),wash)
        }
    }
    init {for(v in listOf(horizontal,vertical,tone)) container.addView(v,FrameLayout.LayoutParams(-1,-1))}
    fun apply(dim:String,effect:Int){
        val lower=when(dim) {"light"->0x65080b11;"strong"->0xcb080b11.toInt();else->0x97080b11.toInt()}
        val side=when(dim) {"light"->0xa5080b11.toInt();"strong"->0xea080b11.toInt();else->0xc5080b11.toInt()}
        horizontal.background=stage.fade(side,0x69080b11,0x08080b11,horizontal=true)
        vertical.background=stage.fade(0x57080b11,0x08080b11,lower)
        horizontal.alpha=if(effect<0) 1f else .80f
        vertical.alpha=if(effect<0) 1f else .73f
        tone.strength=effect.coerceIn(0,100);tone.invalidate()
        // At strength 0 the tone layer paints two transparent full-screen rectangles: skip it (audit P9).
        tone.visibility=if(tone.strength>0) View.VISIBLE else View.GONE
    }
}

internal fun cinemaSettings(a:NovaHomeActivity){
    val u=a.ui
    fun t(fr:String,en:String)=a.words(fr,en)
    u.setBackgroundColor(NovaDesign.obsidian)
    val rows=mutableListOf<List<View>>(novaHeader(a))
    u.place(u,u.label(t("Fond cinématographique","Cinematic background"),60),76,148,1740,82)
    val preview=u.frame();u.place(u,preview,76,290,1116,628)
    val backdrop=NovaBackdrop(a);preview.addView(backdrop,FrameLayout.LayoutParams(-1,-1))
    val image=a.previewArt?.get()
    backdrop.show(image,false)
    val cinema=NovaCinema(u,preview)
    u.place(preview,u.label(t("Aperçu","Preview"),46,NovaDesign.pearl,"sans-serif-medium"),48,407,570,72)
    u.place(preview,u.label(if(image!=null) t("Illustration en mémoire","Cached artwork") else t("Fond local","Local wallpaper"),30),50,487,800,55)
    u.place(u,u.label(t("Intensité de l’effet cinéma","Cinematic effect intensity"),31),1240,249,600,56)
    val buttons=mutableMapOf<Int,android.widget.TextView>()
    val names=linkedMapOf(-1 to t("Classique · 0.5.2","Classic · 0.5.2"),0 to t("Naturel","Natural"),25 to t("Léger","Light"),55 to t("Cinéma","Cinema"),100 to t("Intense","Intense"))
    val dims=listOf("light","balanced","strong")
    lateinit var dimButton:android.widget.TextView
    fun refresh(){
        val level=a.prefs.getInt("cinema_effect",-1)
        val dim=a.prefs.getString("cinema_dim","balanced") ?: "balanced"
        cinema.apply(dim,level)
        for((n,v) in buttons) {
            val text=if(n<0) names.getValue(n) else a.getString(R.string.n_effect_percent,names.getValue(n),n)
            v.text=if(n==level) a.getString(R.string.n_effect_selected,text) else text
        }
        val label=when(dim){"light"->t("Léger","Light");"strong"->t("Prononcé","Strong");else->t("Équilibré","Balanced")}
        dimButton.text=a.getString(R.string.n_dimming_value,label)
    }
    names.keys.forEachIndexed {i,n->
        val button=u.button(names.getValue(n),"effect:"+n,lift=false){
            a.prefs.edit().putInt("cinema_effect",n).apply();refresh()
        }
        buttons[n]=button;u.place(u,button,1240,320+74*i,586,61);rows+=listOf(button)
    }
    dimButton=u.button("","effect:dim",lift=false){
        val index=dims.indexOf(a.prefs.getString("cinema_dim","balanced"))
        a.prefs.edit().putString("cinema_dim",dims[(index+1)%dims.size]).apply();refresh()
    }
    u.place(u,dimButton,1240,724,586,68);rows+=listOf(dimButton)
    val reset=u.button(t("Rétablir les valeurs par défaut","Restore defaults"),"effect:reset",lift=false){
        a.prefs.edit().remove("cinema_effect").remove("cinema_dim").apply();refresh()
    }
    u.place(u,reset,1240,818,586,68);rows+=listOf(reset);refresh()
    u.linkRows(rows);u.focus(a.focusKey,buttons[a.prefs.getInt("cinema_effect",-1)] ?: reset)
}

private val walls=mapOf("classic" to R.drawable.nova_wall,"horizon" to R.drawable.nova_wall_horizon,"aurora" to R.drawable.nova_wall_aurora)
internal fun neutralWall(context:android.content.Context)=walls[context.getSharedPreferences("nova.v1",0).getString("neutral_wall","classic")] ?: R.drawable.nova_wall
internal fun wallpaperSettings(a:NovaHomeActivity){
    val u=a.ui
    val current=a.prefs.getString("neutral_wall","classic")
    val names=mapOf("classic" to a.words("Classique · par défaut","Classic · default"),"horizon" to "Horizon","aurora" to a.words("Aurore","Aurora"))
    val preview=u.art().apply {setImageResource(neutralWall(a))}
    u.addView(preview,FrameLayout.LayoutParams(-1,-1))
    u.addView(View(a).apply {background=u.fade(0xa6101723.toInt(),0x00101723,0xba101723.toInt())},FrameLayout.LayoutParams(-1,-1))
    val nav=novaHeader(a)
    u.place(u,u.label(a.words("Fonds d’écran","Wallpapers"),62),76,150,1600,88)
    val tiles=walls.entries.mapIndexed {index,(id,resource)->
        val box=u.roundedFrame(16)
        u.place(box,u.art().apply {setImageResource(resource)},0,0,410,230)
        u.place(box,View(a).apply {background=u.fade(0x00080b11,0xdf080b11.toInt())},0,123,410,107)
        u.place(box,u.label(names[id]+if(id==current) "   ✓" else "",29),22,165,369,57)
        u.interactive(box,"wall:"+id,16,selected={preview.setImageResource(resource)}) {
            a.prefs.edit().putString("neutral_wall",id).apply();a.draw()
        }
        box.contentDescription=names[id];u.place(u,box,76+445*index,705,410,230);box
    }
    u.linkRows(listOf(nav,tiles));u.focus(a.focusKey,tiles.getOrNull(walls.keys.indexOf(current)) ?: tiles.first())
}
