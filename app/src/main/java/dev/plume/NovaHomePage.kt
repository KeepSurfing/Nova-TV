package dev.plume

import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

internal class NovaHomePage(private val a: NovaHomeActivity) {
    private val u = a.ui
    private val left = NovaDesign.edge
    private val hero = NovaBackdrop(a)
    private var contextFocus="—"
    private var backgroundState="neutral"
    private var requested:String?=null
    private val preset=a.prefs.getString("cinema_dim","balanced") ?: "balanced"
    private val behavior=a.prefs.getString("cinema_behavior","focus")
    private fun snapshot() {
        val info=hero.info(contextFocus,backgroundState,preset);a.backdropInfo=info
        if(info.state=="media" && info.rects!="—") {
            a.lastMediaGeometry=info
            a.lastMediaOriginal=a.art.traces.get(requested+"|hero")?.original
        }
    }
    private fun focusBackground(tag:String?) {
        val media=tag?.startsWith("card:")==true || tag in listOf("hero","details") && a.selected!=null
        contextFocus=when { media -> if(tag?.startsWith("card:")==true) "card" else "action"; tag?.startsWith("dock:")==true || tag=="all"->"dock";tag?.startsWith("nav:")==true->"navigation";else->"other" }
        val p=a.selected
        if(media && p!=null) a.lastBackdropKey=p.stableKey
        val show=p!=null && behavior!="wall" && (media || behavior=="last" && a.lastBackdropKey==p.stableKey)
        val key=if(show) p?.stableKey else null
        if(requested==key) { snapshot();return }
        requested=key;val generation=++heroVersion;heroRequest?.cancel();heroRequest=null
        hero.wall(if(show && p?.source==NovaProgram.Source.SHORTCUT) R.drawable.nova_extra else neutralWall(a))
        if(!show) {
            backgroundState="neutral";hero.tag=null;hero.show(null,u.motion);snapshot();return
        }
        backgroundState="loading";hero.tag=null;snapshot()
        val focusStarted=android.os.SystemClock.elapsedRealtime()
        resolving=true
        heroRequest=a.art.program(p,true,a.online,maxOf(hero.width,a.window.decorView.width,u.px(1920))) { bitmap ->
            if(a.ui===u && generation==heroVersion && requested==p.stableKey) {
                hero.tag=p.stableKey;backgroundState=if(bitmap==null) "fallback" else "media"
                if(bitmap!=null) {
                    a.previewArt=java.lang.ref.WeakReference(bitmap)
                    hero.viewTreeObserver.addOnPreDrawListener(object:android.view.ViewTreeObserver.OnPreDrawListener {
                        override fun onPreDraw():Boolean {
                            hero.viewTreeObserver.removeOnPreDrawListener(this)
                            if(a.ui===u && generation==heroVersion) a.focusToDrawMs=android.os.SystemClock.elapsedRealtime()-focusStarted
                            return true
                        }
                    })
                }
                // Audit B2: an image already in memory when this page is built appears at once. A rebuilt Home
                // (return from an app, new data) no longer fades its backdrop in again from the neutral wall.
                hero.show(bitmap,u.motion && !(resolving && firstBackdrop));firstBackdrop=false;snapshot()
            }
        }
        resolving=false
        if(backgroundState=="loading") hero.show(null,u.motion)
    }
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
    private var resolving=false
    private var firstBackdrop=true
    private var heroRequest: ArtRequest?=null
    private val warm=mutableMapOf<Int,ArtRequest>()
    private val thumbs=mutableMapOf<Int,ArtRequest>()
    private var items=a.homeItems()
    private lateinit var nav:List<View>
    private var consent:View?=null
    private val artworkAllowed=a.online
    private class CardViews(val box:FrameLayout,val image:ImageView,val provider:TextView,val title:TextView,
                            val meta:TextView,val badge:TextView,val track:View,val progress:View)
    private val cardViews=mutableMapOf<String,CardViews>()
    private var first=a.carouselFirst
    private val count=visibleCards(a.prefs.getString("visible_cards","auto"),a.prefs.getString("layout","cinema"))
    private val gap=if(count>4) 20 else 28
    private var width=carouselCardWidth(1920-2*left,count,gap,items.size)
    private lateinit var rail: HorizontalScrollView
    private lateinit var strip:FrameLayout
    private lateinit var span:FrameLayout
    private val hint=u.label("⌃",38,NovaDesign.pearl).apply {
        gravity=Gravity.CENTER;tag="menu-hint"
        importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val shade=View(a).apply {background=u.fade(0xa0111921.toInt(),0x00111921)}
    var immersive=false
        private set
    private fun cinema(on:Boolean) {
        if(immersive==on || !::rail.isInitialized)return
        immersive=on
        val scale=if(on)1.18f else 1f
        val total=items.size*(width+gap)-gap
        span.minimumWidth=u.px((total*scale).toInt()+40)
        if(!on) {
            val index=items.indexOfFirst {it.stableKey==a.selected?.stableKey}
            if(index>=0)loadWindow(index)
        }
        val chrome=u.chrome
        chrome.descendantFocusability=if(on) android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS else android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS
        chrome.importantForAccessibility=if(on) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        val off=if(on)-u.px(140).toFloat()-u.insetY else 0f
        fun move(v:View,y:Float,s:Float=1f,alpha:Float=1f){
            v.animate().cancel()
            if(u.motion) v.animate().translationY(y).scaleX(s).scaleY(s).alpha(alpha).setDuration(180).setInterpolator(NovaDesign.ease).start()
            else {v.translationY=y;v.scaleX=s;v.scaleY=s;v.alpha=alpha}
        }
        // The header frame fills the window. Its controls occupy the first 110 design units.
        move(chrome,off);move(strip,0f,scale)
        move(shade,0f,alpha=if(on)1f else 0f);move(hint,0f,alpha=if(on)1f else 0f)
        fun shiftY(v:View,units:Int){
            val y=if(on)u.px(units).toFloat() else 0f
            if(u.motion) v.animate().translationY(y).setInterpolator(NovaDesign.ease).setDuration(180).start() else v.translationY=y
        }
        for(v in listOf(eyebrow,title,metadata,summary)+actions) shiftY(v,-62)
        shiftY(rowLabel,-64);shiftY(rail,-64)
        val shift=if(on)u.px((width*9/16*.18f).toInt()-64).toFloat() else 0f
        for(v in dockLabels+dock) {
            if(u.motion) v.animate().translationY(shift).setDuration(180).start() else v.translationY=shift
        }
    }
    private lateinit var rowLabel:View
    private val dockLabels=mutableListOf<View>()
    fun restoreMenu() {
        cinema(false)
        u.findViewWithTag<View>("nav:home")?.requestFocus()
    }
    private fun loadWindow(index:Int) {
        val scale=if(immersive)1.18f else 1f
        val usable=1920-2*left
        val slots=if(immersive)((usable/scale+gap)/(width+gap)).toInt().coerceIn(1,count) else count
        first=when { index<first -> index; index>=first+slots -> index-slots+1; else -> first }.coerceIn(0,(cards.size-slots).coerceAtLeast(0))
        a.carouselFirst=first
        val last=((items.size*(width+gap)-gap)*scale-usable).toInt().coerceAtLeast(0)
        val x=u.px(if(first>0 && first==items.size-slots) last else minOf((first*(width+gap)*scale).toInt(),last))
        if(rail.width==0) rail.post { rail.scrollTo(x,0) } else {
            val leftEdge=u.px((index*(width+gap)*scale).toInt())
            val rightEdge=leftEdge+u.px((width*scale).toInt())
            if(!u.motion || leftEdge<rail.scrollX || rightEdge>rail.scrollX+rail.width) rail.scrollTo(x,0)
            else rail.smoothScrollTo(x,0)
        }
        val range=(first-1).coerceAtLeast(0)..(first+count).coerceAtMost(cards.lastIndex)
        if(!a.demo && behavior!="wall"){
            val heroWidth=maxOf(a.window.decorView.width,u.px(1920))
            val ordered=(listOf(index)+(first until first+count)+(first+count)).distinct().filter {it in cards.indices}
            // At UHD warm one neighbouring decoded hero. Card reads also prime the shared compressed cache.
            val wanted=ordered.take(if(heroWidth>2560) 2 else minOf(count,3))
            for(i in warm.keys.toList()) if(i !in wanted) warm.remove(i)?.cancel()
            for(i in wanted) if(i !in warm) warm[i]=a.art.program(items[i],true,a.online,heroWidth,true){}
        }
        for(i in thumbs.keys.toList()) if(i !in range) {
            thumbs.remove(i)?.cancel()
            if(items[i].source!=NovaProgram.Source.SHORTCUT) cards[i].findViewWithTag<ImageView>("art:"+items[i].stableKey)?.setImageResource(R.drawable.nova_wall)
        }
        for(i in range) if(i !in thumbs) {
            val p=items[i]; val img=cards[i].findViewWithTag<ImageView>("art:"+p.stableKey)
            thumbs[i]=a.art.program(p,false,a.online,u.px(width)) { if(it!=null && a.ui===u) img.setImageBitmap(it) }
        }
    }
    fun dispose(remember:Boolean=true) { if(remember) snapshot(); ++heroVersion; heroRequest?.cancel();warm.values.forEach {it.cancel()};warm.clear(); hero.release(); thumbs.values.forEach { it.cancel() }; thumbs.clear() }
    private fun t(id: Int) = a.getString(id)
    fun show() {
        u.clipChildren = false
        u.setBackgroundColor(NovaDesign.obsidian)
        u.addView(hero,FrameLayout.LayoutParams(-1,-1))
        hero.addOnLayoutChangeListener { _,_,_,_,_,_,_,_,_->snapshot() }
        if(!NovaDemo.available || !a.rawBackdrop) {
            NovaCinema(u,u).apply(preset,a.prefs.getInt("cinema_effect",-1))
        }
        nav = novaHeader(a)
        eyebrow.letterSpacing=.16f
        u.place(u,eyebrow,left,137,1100,36)
        u.place(u,title,left,173,1220,104)
        u.place(u,metadata,left,284,1040,42)
        u.place(u,summary,left,334,900,64)
        play = u.button(t(R.string.n_resume),"hero",true,R.drawable.ic_play) { a.selected?.let(a::resume) ?: a.go("apps") }
        more = u.button(t(R.string.n_details),"details") { a.selected?.let(a::details) }
        u.place(u,play,left,419,222,61); u.place(u,more,left+243,419,265,61)
        actions += play
        a.selected=items.firstOrNull {it.stableKey==a.selected?.stableKey} ?: items.firstOrNull()
        if (a.selected != null) {
            actions += more
            rowLabel=u.label(t(R.string.n_continue),34,NovaDesign.pearl,"sans-serif-medium")
            u.place(u,rowLabel,left,512,1200,49)
            rail=object:HorizontalScrollView(a) {
                override fun dispatchDraw(canvas:android.graphics.Canvas) {
                    val save=canvas.save()
                    canvas.clipRect(scrollX,0,scrollX+this.width,height)
                    super.dispatchDraw(canvas)
                    canvas.restoreToCount(save)
                }
            }.apply { isHorizontalScrollBarEnabled=false; isFocusable=false; overScrollMode=View.OVER_SCROLL_NEVER }
            strip=u.frame()
            strip.pivotX=u.px(20).toFloat();strip.pivotY=u.px(18).toFloat()
            span=u.frame()
            val total=items.size*(width+gap)-gap+40
            strip.minimumWidth=u.px(total)
            span.addView(strip,FrameLayout.LayoutParams(u.px(total),u.px(width*9/16+36)))
            rail.addView(span,FrameLayout.LayoutParams(-2,-1))
            u.place(u,rail,left-20,542,1920-2*left+40,(width*9/16*1.18f).toInt()+40)
            shade.alpha=0f;hint.alpha=0f
            u.place(u,shade,0,0,1920,128);u.place(u,hint,908,7,104,68)
            for ((i,p) in items.withIndex()) {
                val card=card(p,width,i)
                u.place(strip,card,20+i*(width+gap),18,width,width*9/16)
                cards+=card
            }
            loadWindow(items.indexOf(a.selected).coerceAtLeast(0))
            if(!a.demo && !a.online) {
                val opt=u.button(a.words("Activer les illustrations","Enable artwork"),"enable_art") { a.artConsent() }
                u.place(u,opt,810,419,335,61); actions+=opt;consent=opt
                updateConsent()
            }
            bind(a.selected!!)
        } else {
            more.visibility=View.VISIBLE; more.text=a.words("Diagnostic","Diagnostics")
            more.setOnClickListener { a.go("diag:watch") }; actions+=more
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
        val top = if (cards.isEmpty()) 552 else 560+width*9/16+12
        val favoritesTitle=u.label(t(R.string.n_favorites),28,NovaDesign.pearl,"sans-serif-medium")
        dockLabels+=favoritesTitle;u.place(u,favoritesTitle,left,top,1100,39)
        var x=left
        val favorites=a.favoriteApps()
        val appWidth=minOf(190,(1920-2*left-270-19*favorites.size)/favorites.size.coerceAtLeast(1))
        for (app in favorites) {
            val halo=FavoriteHalo(u,app.halo).apply {tag="halo:"+app.pkg};dockLabels+=halo
            u.place(u,halo,x-30,top+27,appWidth+60,appWidth*9/16+48)
            val tile = appTile(a,app,appWidth,appWidth*9/16,true,halo)
            u.place(u,tile,x,top+51,appWidth,appWidth*9/16); dock += tile; x+=appWidth+19
        }
        val all = u.button(t(R.string.n_all),"all",icon=R.drawable.ic_apps) { a.go("apps") }
        u.place(u,all,x,top+61,270,70); dock+=all
        linkRows()
        // Down from any card remembers its column. Up from the corresponding dock tile returns to that card.
        more.nextFocusDownId=cards.firstOrNull { it.tag == "card:"+a.selected?.stableKey }?.id ?: dock.first().id
        val fallback=if (a.selected == null) dock.first() else if (a.focusKey?.startsWith("card:") == true)
            cards.firstOrNull { it.tag == "card:"+a.selected?.stableKey } ?: play else play
        (nav+actions+dock).forEach { v->
            val original=v.onFocusChangeListener
            v.setOnFocusChangeListener { view,on->original?.onFocusChange(view,on); if(on) {cinema(false);focusBackground(view.tag as? String)} }
        }
        u.focus(a.focusKey, fallback)
        focusBackground(u.findFocus()?.tag as? String)
    }
    fun adopt(old:NovaHomePage) {
        val key=old.requested ?: return
        val p=items.firstOrNull { it.stableKey==key } ?: return
        if(artworkAllowed!=old.artworkAllowed || old.backgroundState!="media" ||
            old.items.firstOrNull {it.stableKey==key}?.images(true)!=p.images(true)) return
        hero.adopt(old.hero)
        requested=key;hero.tag=key;backgroundState="media";firstBackdrop=false
    }
    private fun updateConsent() {
        consent?.visibility=if(items.any { it.images(true).any { uri->uri.startsWith("https://",true) } }) View.VISIBLE else View.GONE
    }
    private fun linkRows() = u.linkRows(listOf(nav,actions.filter {it.visibility==View.VISIBLE},cards,dock))
    private fun bindCard(p:NovaProgram) {
        val v=cardViews.getValue(p.stableKey)
        val platform=a.platform(p)
        v.provider.text=platform
        val labelWidth=u.px((platform.length*12+38).coerceIn(85,width-48))
        if(v.provider.layoutParams.width!=labelWidth) v.provider.layoutParams=v.provider.layoutParams.apply {width=labelWidth}
        v.title.text=p.title;v.meta.text=a.meta(p)
        v.badge.visibility=if(p.source==NovaProgram.Source.SHORTCUT && p.live) View.VISIBLE else View.GONE
        val fraction=p.progress
        v.track.visibility=if(fraction==null) View.GONE else View.VISIBLE
        v.progress.visibility=v.track.visibility
        val fill=u.px(((width-52)*(fraction ?: 0f)).toInt())
        if(v.progress.layoutParams.width!=fill) v.progress.layoutParams=v.progress.layoutParams.apply {width=fill}
        v.box.contentDescription=listOf(p.title,platform,a.meta(p)).filter(String::isNotBlank).joinToString(", ")
    }
    fun refreshShortcut() {
        val i=items.indexOfFirst {it.source==NovaProgram.Source.SHORTCUT}
        if(i<0) return
        val p=a.extra.card()
        if(items[i]!=p) {
            items=items.toMutableList().apply {set(i,p)}
            bindCard(p)
        }
        if(a.selected?.stableKey==p.stableKey) bind(p)
    }
    fun update(next:List<NovaProgram>):Boolean {
        if(items.isEmpty() || next.isEmpty()) return false
        val focus=u.findFocus()?.tag as? String
        val old=items
        val oldIndex=old.indexOfFirst {"card:"+it.stableKey==focus}
        val selection=next.firstOrNull {"card:"+it.stableKey==focus} ?: next.firstOrNull {it.stableKey==a.selected?.stableKey}
            ?: next[oldIndex.coerceIn(next.indices)]
        val structural=old.map {it.stableKey}!=next.map {it.stableKey}
        items=next
        if(structural) {
            thumbs.values.forEach {it.cancel()};thumbs.clear()
            warm.values.forEach {it.cancel()};warm.clear()
            val oldHeight=width*9/16
            width=carouselCardWidth(1920-2*left,count,gap,next.size)
            val h=width*9/16
            val total=items.size*(width+gap)-gap
            strip.minimumWidth=u.px(total+40)
            strip.layoutParams=strip.layoutParams.apply {this.width=u.px(total+40);height=u.px(h+36)}
            span.minimumWidth=u.px((total*(if(immersive)1.18f else 1f)).toInt()+40)
            rail.layoutParams=rail.layoutParams.apply {height=u.px((h*1.18f).toInt()+40)}
            for(v in dockLabels+dock) {
                v.layoutParams=(v.layoutParams as FrameLayout.LayoutParams).apply {topMargin+=u.px(h)-u.px(oldHeight)}
                if(immersive) v.translationY=u.px((h*.18f).toInt()-64).toFloat()
            }
            cards.clear();cardViews.clear();strip.removeAllViews()
            for((i,p) in next.withIndex()) {
                val v=card(p,width,i)
                u.place(strip,v,20+i*(width+gap),18,width,h);cards+=v
            }
        } else {
            for((i,p) in next.withIndex()) if(old[i]!=p) {
                bindCard(p)
                if(old[i].images(false)!=p.images(false)) {
                    thumbs.remove(i)?.cancel()
                    cardViews.getValue(p.stableKey).image.setImageResource(if(p.source==NovaProgram.Source.SHORTCUT) R.drawable.nova_extra else R.drawable.nova_wall)
                }
                if(old[i].images(true)!=p.images(true)) warm.remove(i)?.cancel()
            }
        }
        if(requested!=null && old.firstOrNull {it.stableKey==requested}?.images(true)!=next.firstOrNull {it.stableKey==requested}?.images(true)) {
            requested=null;heroRequest?.cancel();heroVersion++;hero.tag=null
            backgroundState="neutral";hero.show(null,false)
        }
        updateConsent();linkRows();bind(selection)
        val i=next.indexOf(selection)
        val v=cards[i]
        loadWindow(i)
        if(oldIndex>=0 && structural) v.requestFocus()
        more.nextFocusDownId=v.id;play.nextFocusDownId=v.id
        dock[i.coerceAtMost(dock.lastIndex)].nextFocusUpId=v.id
        focusBackground(u.findFocus()?.tag as? String)
        return true
    }
    private fun bind(p: NovaProgram) {
        a.selected=p
        val platform=a.platform(p)
        eyebrow.text=listOfNotNull(platform.uppercase(Locale.ROOT),p.genre?.uppercase(Locale.ROOT)).joinToString("   /   ")
        title.text=p.title
        metadata.text=listOfNotNull(p.year,a.meta(p).takeIf(String::isNotBlank)).joinToString("   ·   ")
        summary.text=p.description.orEmpty()
        val exact = p.source == NovaProgram.Source.DEMO || a.canResume(p)
        play.text = when {
            p.source==NovaProgram.Source.SHORTCUT -> a.extra.actionLabel(p.live)
            !exact -> t(R.string.n_open_source)
            p.isEpisodeOffer -> a.words("Regarder l’épisode suivant","Watch next episode")
            else -> t(R.string.n_resume)
        }
        val playWidth = if(p.source==NovaProgram.Source.SHORTCUT) 405 else if (p.isEpisodeOffer && exact) 410 else if (!exact) 310 else 222
        play.layoutParams = (play.layoutParams as FrameLayout.LayoutParams).apply { width = u.px(playWidth) }
        more.layoutParams = (more.layoutParams as FrameLayout.LayoutParams).apply { leftMargin = u.px(left+playWidth+21) }
    }
    private fun card(p: NovaProgram,w: Int,index:Int): FrameLayout {
        val h=w*9/16
        val box=u.frame().apply { background=u.shape(NovaDesign.slate,NovaDesign.cardRadius); clipToOutline=true }
        val img=u.art(NovaDesign.cardRadius).apply { tag="art:"+p.stableKey; setImageResource(if(p.source==NovaProgram.Source.SHORTCUT) R.drawable.nova_extra else R.drawable.nova_wall) }
        u.place(box,img,0,0,w,h)

        u.place(box,View(a).apply { background=u.fade(0x00080B11,0x4A080B11,0xF7080B11.toInt()) },0,h/3,w,h-h/3)
        val provider=u.label(a.platform(p),20,NovaDesign.pearl,"sans-serif-medium").apply {
            gravity=Gravity.CENTER; background=u.shape(0xB6080B11.toInt(),8)
        }
        val tagWidth=(a.platform(p).length*12+38).coerceIn(85,w-48)
        u.place(box,provider,21,20,tagWidth,36)
        val badge=u.label("LIVE",18,NovaDesign.pearl,"sans-serif-medium").apply {gravity=Gravity.CENTER;background=u.shape(0xff9d3439.toInt(),9)}
        u.place(box,badge,w-82,20,64,34)
        val name=u.label("",if(count>4) 25 else 35,NovaDesign.pearl,"sans-serif-medium")
        val meta=u.label("",if(count>4) 18 else 22,NovaDesign.muted)
        u.place(box,name,if(count>4) 13 else 25,h-if(count>4) 79 else 112,w-if(count>4) 26 else 50,if(count>4) 33 else 51)
        u.place(box,meta,if(count>4) 13 else 26,h-if(count>4) 45 else 61,w-if(count>4) 26 else 52,31)
        val track=View(a).apply { background=u.shape(0x65FFFFFF,2) }
        val progress=View(a).apply { background=u.shape(NovaDesign.accent,2) }
        u.place(box,track,26,h-15,w-52,4)
        u.place(box,progress,26,h-15,0,4)
        cardViews[p.stableKey]=CardViews(box,img,provider,name,meta,badge,track,progress)
        bindCard(p)
        u.interactive(box,"card:"+p.stableKey,NovaDesign.cardRadius,{
            if(cards.size==items.size) {
                cinema(true);loadWindow(index)
                dock.getOrNull(index.coerceAtMost(dock.lastIndex))?.nextFocusUpId=box.id
                play.nextFocusDownId=box.id; more.nextFocusDownId=box.id
                bind(items[index]);focusBackground(box.tag as? String)
            }
        }) { a.resume(items[index]) }
        box.setOnLongClickListener { a.itemMenu(items[index]); true }
        return box
    }
}

internal fun visibleCards(value:String?,layout:String?):Int = value?.toIntOrNull()?.takeIf { it in 3..6 } ?: when(layout) {
    "balanced"->4; "compact"->5; else->3
}

internal fun novaHeader(a: NovaHomeActivity): List<View> {
    val u=a.ui; val nav=mutableListOf<View>(); val edge=NovaDesign.edge
    u.buildingHeader=true
    u.place(u,ImageView(a).apply { setImageResource(R.drawable.nova_mark) },edge,49,38,38)
    val word=u.label("NOVA",38,NovaDesign.pearl,"sans-serif-medium").apply { letterSpacing=.20f }
    u.place(u,word,edge+53,41,173,54)
    var x=320
    val entries=listOf(Triple("home",R.string.n_home,142),Triple("tv",R.string.n_tv,83),Triple("nba",R.string.n_nba,113),Triple("apps",R.string.n_apps,198),Triple("settings",R.string.n_settings,161))
    val section=novaSection(a.page)
    val pill=u.frame().apply {background=u.shape(0xed1b252f.toInt(),46,0x645e6e7c);tag="nav-pill"}
    u.place(u,pill,x-13,28,entries.sumOf {it.third}+8*(entries.size-1)+26,81)
    val indicator=View(a).apply {background=u.shape(0xff46545e.toInt(),35);tag="nav-indicator"}
    val current=entries.indexOfFirst {it.first==section}.coerceAtLeast(0)
    val selectedX=entries.take(current).sumOf {it.third+8}
    u.place(pill,indicator,13+selectedX,11,entries[current].third,59)
    if(u.motion && a.previousSection!=null) {
        val old=entries.indexOfFirst {it.first==a.previousSection}
        if(old>=0 && old!=current){
            indicator.translationX=u.px(entries.take(old).sumOf {it.third+8}-selectedX).toFloat()
            indicator.animate().translationX(0f).setDuration(245).setInterpolator(NovaDesign.ease).start()
        }
    }
    for ((key,res,w) in entries) {
        val active=key==section
        val b=u.label(a.getString(res),26,if(active) NovaDesign.pearl else NovaDesign.muted,if(active) "sans-serif-medium" else "sans-serif").apply {
            gravity=Gravity.CENTER;isSelected=active
        }
        u.interactive(b,"nav:"+key,32,lift=false) { if(a.page!=key || a.currentFocus?.tag!="nav:"+key) a.go(key,fromTab=true,restore=if(a.page!=key)"nav:"+key else null) }
        u.place(pill,b,x-320+13,11,w,59);nav+=b;x+=w+8
    }
    val state=listOfNotNull(if(a.demo) a.getString(R.string.n_demo) else null,if(a.feed.status==ListingStatus.OFFLINE || !a.demo && a.offline) a.getString(R.string.n_offline) else null).joinToString("  ·  ")
    val badge=u.label(state,21,NovaDesign.muted).apply { gravity=Gravity.END or Gravity.CENTER_VERTICAL }
    u.place(u,badge,1110,42,if(a.prefs.getBoolean("clock",true)) 292 else 734,48)
    if (a.prefs.getBoolean("clock",true)) {
        val device=a.applicationContext
        val loc=device.resources.configuration.locales[0]
        fun clock(pattern12:String,pattern24:String,size:Int,color:Int)=TextClock(device).apply {
            format12Hour=pattern12; format24Hour=pattern24; gravity=Gravity.END or Gravity.CENTER_VERTICAL
            typeface=android.graphics.Typeface.create("sans-serif-light",android.graphics.Typeface.NORMAL); fontFeatureSettings="tnum"; includeFontPadding=false
            setShadowLayer(u.px(4).toFloat(),0f,u.px(1).toFloat(),0xcc080b11.toInt())
            setTextColor(color); setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u.px(size).toFloat())
        }
        val size=when(a.prefs.getString("clock_size","large")) { "normal"->38; "xl"->65; else->53 }
        val time=clock(android.text.format.DateFormat.getBestDateTimePattern(loc,"hm"),android.text.format.DateFormat.getBestDateTimePattern(loc,"Hm"),size,NovaDesign.pearl)
        u.place(u,time,1432,14,412,74)
        if(a.prefs.getBoolean("clock_date",true)) {
            val pattern=if(loc.language=="fr") "EEEE d MMMM" else android.text.format.DateFormat.getBestDateTimePattern(loc,"EEEEdMMMM")
            u.place(u,clock(pattern,pattern,25,NovaDesign.pearl),1360,86,484,36)
        }
    }
    u.buildingHeader=false
    return nav
}

internal val novaSections=listOf("home","tv","nba","apps","settings")
internal fun novaSection(page:String)=if(page.startsWith("diag:")) "settings" else page.substringBefore(':')

internal fun carouselCardWidth(available:Int,primary:Int,gap:Int,size:Int):Int {
    return if(size<=primary) (available-(primary-1)*gap)/primary
    else ((available-primary*gap)/(primary+.22)).toInt()
}
