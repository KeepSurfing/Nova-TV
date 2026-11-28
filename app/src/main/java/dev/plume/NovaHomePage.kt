package dev.plume

import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.TransitionDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

internal class NovaHomePage(private val a: NovaHomeActivity) {
    private val u = a.ui
    private val left = NovaDesign.edge
    private val hero = u.art()
    private val title = u.label("",82,NovaDesign.pearl,"sans-serif-light")
    private val eyebrow = u.label("",23,NovaDesign.accent,"sans-serif-medium")
    private val metadata = u.label("",27)
    private val summary = u.label("",25,NovaDesign.muted,lines=2)
    private val actions = mutableListOf<View>()
    private val cards = mutableListOf<View>()
    private val dock = mutableListOf<View>()
    private lateinit var play: TextView
    private lateinit var more: TextView
    private var heroVersion = 0
    private fun t(id: Int) = a.getString(id)
    fun show() {
        u.clipChildren = false
        u.setBackgroundColor(NovaDesign.obsidian)
        hero.setImageResource(R.drawable.nova_wall); u.place(u,hero,0,0,1920,645)
        val horizontal = View(a).apply { background=u.fade(0xEC080B11.toInt(),0x9E080B11.toInt(),0x00080B11,horizontal=true) }
        u.place(u,horizontal,0,0,1580,645)
        u.place(u,View(a).apply { background=u.fade(0x62080B11,0x00080B11) },0,0,1920,160)
        u.place(u,View(a).apply { background=u.fade(0x00080B11,0x45080B11,NovaDesign.obsidian) },0,280,1920,366)
        val nav = novaHeader(a)
        eyebrow.letterSpacing=.16f
        u.place(u,eyebrow,left,137,1100,36)
        u.place(u,title,left,173,1220,104)
        u.place(u,metadata,left,284,1040,42)
        u.place(u,summary,left,334,900,64)
        play = u.button(t(R.string.n_resume),"hero",true,R.drawable.ic_play) { a.selected?.let(a::resume) ?: a.go("apps") }
        more = u.button(t(R.string.n_details),"details") { a.selected?.let(a::details) }
        u.place(u,play,left,419,222,61); u.place(u,more,left+243,419,265,61)
        actions += play
        if (a.selected != null) {
            actions += more
            u.place(u,u.label(t(R.string.n_continue),34,NovaDesign.pearl,"sans-serif-medium"),left,512,1200,49)
            val gap=28; val width=(1920-2*left-2*gap)/3
            for ((i,p) in a.feed.items.withIndex()) {
                val card=card(p,width)
                u.place(u,card,left+i*(width+gap),579,width,width*9/16)
                cards += card
            }
            bind(a.selected!!,false)
        } else {
            more.visibility=View.GONE
            eyebrow.text = if (a.demo) t(R.string.n_demo) else t(R.string.n_home)
            title.text = t(R.string.n_empty_title)
            metadata.text = if (!a.loaded) t(R.string.n_loading) else t(when(a.feed.status) {
                ListingStatus.RESTRICTED -> R.string.n_denied
                ListingStatus.UNAVAILABLE -> R.string.n_provider_unavailable
                ListingStatus.PRIVATE -> R.string.n_private_home
                else -> R.string.n_empty
            })
            play.text=t(R.string.n_apps); play.setCompoundDrawables(null,null,null,null)
        }
        val top = if (cards.isEmpty()) 552 else 926
        u.place(u,u.label(t(R.string.n_favorites),28,NovaDesign.pearl,"sans-serif-medium"),left,top,1100,39)
        var x=left
        val favorites=a.favoriteApps()
        val appWidth=minOf(214,(1920-2*left-270-19*favorites.size)/favorites.size.coerceAtLeast(1))
        for (app in favorites) {
            val tile = appTile(a,app,appWidth,66,true)
            u.place(u,tile,x,top+51,appWidth,66); dock += tile; x+=appWidth+19
        }
        val all = u.button(t(R.string.n_all),"all",icon=R.drawable.ic_apps) { a.go("apps") }
        u.place(u,all,x,top+51,270,66); dock+=all
        u.linkRows(listOf(nav,actions,cards,dock))
        // Down from any card remembers its column. Up from the corresponding dock tile returns to that card.
        more.nextFocusDownId=cards.firstOrNull { it.tag == "card:"+a.selected?.stableKey }?.id ?: dock.first().id
        val fallback=if (a.selected == null) dock.first() else if (a.focusKey?.startsWith("card:") == true)
            cards.firstOrNull { it.tag == "card:"+a.selected?.stableKey } ?: play else play
        u.focus(a.focusKey, fallback)
    }
    private fun bind(p: NovaProgram, animate: Boolean) {
        a.selected=p
        val platform=a.platform(p)
        eyebrow.text=listOfNotNull(platform.uppercase(Locale.ROOT),p.genre?.uppercase(Locale.ROOT)).joinToString("   /   ")
        title.text=p.title
        metadata.text=listOfNotNull(p.year,a.meta(p).takeIf(String::isNotBlank)).joinToString("   ·   ")
        summary.text=p.description.orEmpty()
        play.text=t(if (p.source != NovaProgram.Source.DEMO && safeResume(p.pkg,p.resume)==null) R.string.n_open_source else R.string.n_resume)
        val version=++heroVersion
        a.art.load(p.artwork,p.pkg,a.online) { bm ->
            if (a.ui !== u || version != heroVersion) return@load
            val next=bm?.let { BitmapDrawable(a.resources,it) } ?: a.getDrawable(R.drawable.nova_wall)!!
            // Always crossfade from a single layer; rapid repeats never chain transitions.
            val prev=hero.drawable.let { if (it is TransitionDrawable) it.getDrawable(it.numberOfLayers-1) else it }
            if (animate && u.motion && ValueAnimator.areAnimatorsEnabled() && prev != null)
                hero.setImageDrawable(TransitionDrawable(arrayOf(prev,next)).apply { isCrossFadeEnabled=true; startTransition(NovaDesign.heroMs) })
            else hero.setImageDrawable(next)
        }
    }
    private fun card(p: NovaProgram,w: Int): FrameLayout {
        val h=w*9/16
        val box=u.frame().apply { background=u.shape(NovaDesign.slate,NovaDesign.cardRadius); clipToOutline=true }
        val img=u.art(NovaDesign.cardRadius).apply { tag="art:"+p.stableKey; setImageResource(R.drawable.nova_wall) }
        u.place(box,img,0,0,w,h)
        a.art.load(p.artwork,p.pkg,a.online) { if (it!=null && a.ui===u) img.setImageBitmap(it) }
        u.place(box,View(a).apply { background=u.fade(0x00080B11,0x4A080B11,0xF7080B11.toInt()) },0,h/3,w,h-h/3)
        val provider=u.label(a.platform(p),20,NovaDesign.pearl,"sans-serif-medium").apply {
            gravity=Gravity.CENTER; background=u.shape(0xB6080B11.toInt(),8)
        }
        val tagWidth=(a.platform(p).length*12+38).coerceIn(85,w-48)
        u.place(box,provider,21,20,tagWidth,36)
        u.place(box,u.label(p.title,35,NovaDesign.pearl,"sans-serif-medium"),25,h-112,w-50,51)
        u.place(box,u.label(a.meta(p),22,NovaDesign.muted),26,h-61,w-52,35)
        p.progress?.let { progress ->
            u.place(box,View(a).apply { background=u.shape(0x65FFFFFF,2) },26,h-15,w-52,4)
            u.place(box,View(a).apply { background=u.shape(NovaDesign.accent,2) },26,h-15,((w-52)*progress).toInt(),4)
        }
        box.contentDescription = listOf(p.title,a.platform(p),a.meta(p)).filter(String::isNotBlank).joinToString(", ")
        u.interactive(box,"card:"+p.stableKey,NovaDesign.cardRadius,{ bind(p,true) }) { a.resume(p) }
        box.setOnLongClickListener { a.itemMenu(p); true }
        return box
    }
}

internal fun novaHeader(a: NovaHomeActivity): List<View> {
    val u=a.ui; val nav=mutableListOf<View>(); val edge=NovaDesign.edge
    u.place(u,ImageView(a).apply { setImageResource(R.drawable.nova_mark) },edge,49,38,38)
    val word=u.label("NOVA",38,NovaDesign.pearl,"sans-serif-medium").apply { letterSpacing=.20f }
    u.place(u,word,edge+53,41,173,54)
    var x=320
    val entries=listOf(Triple("home",R.string.n_home,142),Triple("nba",R.string.n_nba,113),Triple("apps",R.string.n_apps,198),Triple("settings",R.string.n_settings,161))
    for ((key,res,w) in entries) {
        val active=key==a.page
        val b=u.label(a.getString(res),26,if(active) NovaDesign.pearl else NovaDesign.muted,if(active) "sans-serif-medium" else "sans-serif").apply {
            gravity=Gravity.CENTER
            if (active) background=u.shape(0x383C4653,12)
        }
        u.interactive(b,"nav:"+key,12) { a.go(key) }
        u.place(u,b,x,39,w,57); nav+=b; x+=w+8
        if (active) u.place(u,View(a).apply { background=u.shape(NovaDesign.accent,2) },x-w/2-24,94,32,3)
    }
    val state=listOfNotNull(if(a.demo) a.getString(R.string.n_demo) else null,if(a.feed.status==ListingStatus.OFFLINE || !a.demo && a.offline) a.getString(R.string.n_offline) else null).joinToString("  ·  ")
    val badge=u.label(state,21,NovaDesign.muted).apply { gravity=Gravity.RIGHT or Gravity.CENTER_VERTICAL }
    u.place(u,badge,1370,43,if(a.prefs.getBoolean("clock",true)) 305 else 470,47)
    if (a.prefs.getBoolean("clock",true)) {
        val clock=TextClock(a).apply {
            format12Hour="HH:mm"; format24Hour="HH:mm"; gravity=Gravity.RIGHT or Gravity.CENTER_VERTICAL
            setTextColor(NovaDesign.pearl); setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u.px(30).toFloat())
        }
        u.place(u,clock,1690,41,154,52)
    }
    return nav
}

internal fun appTile(a: NovaHomeActivity,app: NovaApp,w: Int,h: Int,dock: Boolean): FrameLayout {
    val u=a.ui
    val color=when(app.pkg) {
        preferredPackages[0] -> Color.rgb(50,28,34)
        preferredPackages[1] -> Color.rgb(26,48,66)
        preferredPackages[2] -> Color.rgb(39,40,45)
        else -> NovaDesign.slate
    }
    val box=u.frame().apply {
        background=if (u.glass) u.shape(android.graphics.Color.rgb((Color.red(color)+70)/2,(Color.green(color)+88)/2,(Color.blue(color)+105)/2),12,0x77899DAB)
            else u.shape(color,12)
        contentDescription=app.label
    }
    val icon=app.icon
    if (icon!=null) u.place(box,ImageView(a).apply { setImageDrawable(icon); scaleType=ImageView.ScaleType.FIT_CENTER },14,(h-40)/2,40,40)
    val label=u.label(app.label,if(dock) 25 else 28,NovaDesign.pearl,"sans-serif-medium").apply { gravity=Gravity.CENTER }
    val offset=if(icon==null) 10 else 60
    u.place(box,label,offset,0,w-offset-10,h)
    u.interactive(box,(if(dock) "dock:" else "app:")+app.pkg,12,lift=dock) { a.launchApp(app.pkg) }
    box.setOnLongClickListener {
        val pins=a.favoriteApps().map { it.pkg }
        val actions=mutableListOf<Pair<String,()->Unit>>()
        if(app.pkg in pins) {
            actions+=a.getString(R.string.n_unpin) to { a.setPins(pins-app.pkg) }
            if(pins.first()!=app.pkg) actions+=a.getString(R.string.n_first) to { a.setPins(listOf(app.pkg)+(pins-app.pkg)) }
        } else if(pins.size<7) actions+=a.getString(R.string.n_pin) to { a.setPins(pins+app.pkg) }
        actions+=a.getString(R.string.n_close) to {}
        a.menu(app.label,"",actions); true
    }
    return box
}
