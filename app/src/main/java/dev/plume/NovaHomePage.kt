package dev.plume

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.*
import java.time.Instant
import java.util.Locale

private const val backdropHoldMs=1000L

internal class NovaHomePage(private val a: NovaHomeActivity):NovaSectionPage {
    private val u = a.ui
    private val left = NovaDesign.edge
    private val hero = NovaBackdrop(a)
    private var contextFocus="—"
    private var backgroundState="neutral"
    private var requested:String?=null
    private var lastCardIndex:Int?=null
    /** What the household chose, unless motion is reduced or the quality level leaves no room for it: the choice itself is kept. */
    private fun moveBackground() {
        val chosen=BackgroundMotionChoice.read(a.prefs)
        val allowed=!returning && u.motion && ValueAnimator.areAnimatorsEnabled() && a.fx.level!=FxLevel.ESSENTIAL
        hero.motion(if(allowed) chosen.effect else BackgroundMotionMode.NONE,motionGate,allowed && chosen.directional)
    }
    private val motionGate:()->Boolean={a.active && a.ui===u && !a.zapping.covering && a.dialog==null && contextFocus=="card"}
    private val preset=a.prefs.getString("cinema_dim","balanced") ?: "balanced"
    private val behavior=a.prefs.getString("cinema_behavior","focus")
    private fun snapshot() {
        val info=hero.info(contextFocus,backgroundState,preset);a.backdropInfo=info
        if(info.state=="media" && info.rects!="—") {
            a.lastMediaGeometry=info
            a.lastMediaOriginal=a.art.traces.get(requested+"|hero")?.original
        }
    }
    /** True while a kept page comes back: it changes at once, nothing fades while it slides in. */
    private var returning=false
    // Top Shelf: the content a focused favorite application offers, only when the household asked for it.
    private var shelfTag:String?=null
    private var shelfContent:ShelfContent?=null
    private var shelfBitmap=false
    private var shelfRequest:ArtRequest?=null
    private val shelfTask=Runnable {shelfNow()}
    @android.annotation.SuppressLint("SetTextI18n")
    private fun shelfTexts(c:ShelfContent) {
        timer.removeCallbacks(greetingTick)
        eyebrow.text=(c.providerName+"   /   "+when(c.type) {ShelfType.CONTINUE->a.words("REPRISE","RESUME");ShelfType.NEXT->a.words("ÉPISODE SUIVANT","NEXT EPISODE");ShelfType.NEW->a.words("NOUVEL ÉPISODE","NEW EPISODE")}).uppercase(Locale.ROOT)
        title.text=c.title
        metadata.text=c.subtitle.orEmpty()
        summary.text=c.attribution
        action.text=if(c.launch==ShelfLaunch.RESUME) a.words("OK : reprendre dans ","OK: resume in ")+c.providerName else a.words("OK : ouvrir ","OK: open ")+c.providerName
        action.visibility=View.VISIBLE
    }
    private fun clearShelf() {
        timer.removeCallbacks(shelfTask);shelfRequest?.cancel();shelfRequest=null
        val had=shelfBitmap
        shelfContent=null;shelfBitmap=false
        if(had) {hero.tag=null;backgroundState="neutral";hero.show(null,u.motion && !returning);snapshot()}
    }
    private fun shelfFocus(tag:String?) {
        val dockTag=tag?.takeIf {it.startsWith("dock:")}
        if(shelfTag!=dockTag || !a.prefs.getBoolean("topshelf",false)) clearShelf()
        shelfTag=dockTag
        if(dockTag==null || !a.prefs.getBoolean("topshelf",false)) return
        // A refresh under the same favorite keeps what is shown: nothing is asked again.
        if(shelfContent!=null) return
        timer.removeCallbacks(shelfTask);timer.postDelayed(shelfTask,TopShelf.delayMs)
    }
    private fun shelfNow() {
        val tag=shelfTag ?: return
        if(dropped || a.ui!==u || u.findFocus()?.tag!=tag) return
        val pkg=tag.removePrefix("dock:")
        val name=a.apps.find {it.pkg==pkg}?.label ?: pkg
        val c=TopShelf.pick(pkg,items,a.wallClock(),name,a::canResume,{a.meta(it)},{p,observed->
            if(observed) a.words("Observé sur ce téléviseur","Seen on this TV") else a.words("Publié par ","Published by ")+name
        }) ?: return
        shelfContent=c;shelfTexts(c)
        val generation=++heroVersion
        shelfRequest?.cancel()
        shelfRequest=a.art.program(c.program,true,a.online,maxOf(hero.width,a.window.decorView.width,u.px(1920))) {bitmap->
            if(a.ui===u && generation==heroVersion && shelfContent===c && bitmap!=null) {
                shelfBitmap=true;hero.tag=c.program.stableKey;backgroundState="shelf";hero.show(bitmap,u.motion && !returning);snapshot()
            }
        }
    }
    /** The picture on screen waits this long for its successor, so that the slide goes straight from one to the other. */
    private var held=false
    private var heldDirection=0
    private val letGo=Runnable {if(held) {held=false;hero.show(null,u.motion,heldDirection);snapshot()}}
    private fun dropHold() {held=false;timer.removeCallbacks(letGo)}
    private fun focusBackground(tag:String?) {
        // The shelf lets go first, so that it never clears a picture the core has just put up.
        shelfFocus(tag)
        focusBackgroundCore(tag)
        shelfContent?.let {if(shelfTag!=null) shelfTexts(it)}
    }
    private fun focusBackgroundCore(tag:String?) {
        val motion=u.motion && !returning
        val media=tag?.startsWith("card:")==true
        contextFocus=when { media -> "card"; tag?.startsWith("dock:")==true || tag=="all"->"dock";tag?.startsWith("nav:")==true->"navigation";else->"other" }
        val p=a.selected
        showHero(media)
        if(media && p!=null) a.lastBackdropKey=p.stableKey
        // The way the carousel moved. A focus that is restored, or that comes from elsewhere, has none.
        val index=if(media && p!=null) items.indexOfFirst {it.stableKey==p.stableKey} else -1
        val before=lastCardIndex
        val direction=if(index>=0 && before!=null && !returning) Integer.signum(index-before) else 0
        lastCardIndex=index.takeIf {it>=0}
        moveBackground()
        relief.focus(if(index>=0) reliefCard(index) else null,direction) {listOfNotNull(reliefCard(index+1),reliefCard(index+2))}
        val show=p!=null && behavior!="wall" && media
        val key=if(show) p?.stableKey else null
        if(requested==key) { snapshot();return }
        requested=key;val generation=++heroVersion;heroRequest?.cancel();heroRequest=null
        // NOVA's own NBA Extra visual stands in only where the broadcaster's picture is not to be had.
        val shortcut=show && p?.source==NovaProgram.Source.SHORTCUT
        fun drawnWall()=hero.programmeWall("nba-extra") {NovaExtraArt(true)}
        if(shortcut && !a.online) drawnWall() else hero.wall(neutralWall(a))
        if(!show) {
            dropHold();backgroundState="neutral";hero.tag=null;hero.show(null,motion);snapshot();return
        }
        backgroundState="loading";hero.tag=null;snapshot()
        val focusStarted=android.os.SystemClock.elapsedRealtime()
        resolving=true
        heroRequest=a.art.program(p,true,a.online,maxOf(hero.width,a.window.decorView.width,u.px(1920))) { bitmap ->
            if(a.ui===u && generation==heroVersion && requested==p.stableKey) {
                // A second answer for the same title is a larger source of its picture, not a new one.
                val better=hero.tag==p.stableKey && hero.bitmap!=null && bitmap!=null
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
                if(bitmap==null && shortcut) drawnWall()
                dropHold()
                val arrive=motion && !(resolving && firstBackdrop)
                if(better) hero.sharpen(bitmap!!,arrive,p.stableKey.hashCode()) else hero.show(bitmap,arrive,direction,p.stableKey.hashCode())
                if(!resolving) firstBackdrop=false
                snapshot()
            }
        }
        resolving=false
        if(backgroundState!="loading") firstBackdrop=false
        else if(hero.directional && direction!=0 && hero.bitmap!=null) {
            // The wait is counted from the first picture it is late for: quick keys do not stretch it.
            heldDirection=direction
            if(!held) {held=true;timer.postDelayed(letGo,backdropHoldMs)}
        } else {dropHold();hero.show(null,motion,direction)}
    }
    private val title = u.label("",82,NovaDesign.pearl,"sans-serif-light")
    private val eyebrow = u.label("",23,NovaDesign.accent,"sans-serif-medium")
    private val metadata = u.label("",27)
    private val summary = u.label("",25,NovaDesign.muted,lines=2)
    /** What OK does on the focused card. Not focusable: the card is the control. */
    private val action = u.label("",24,NovaDesign.pearl,"sans-serif-medium")
    private val heroText get()=listOf(eyebrow,title,metadata,summary,action)
    /** Null until the first focus decides between the welcome message and a title. */
    private var heroMedia:Boolean?=null
    private var fades=emptyList<ObjectAnimator>()
    // Posted on the main handler, not on a view: a view removed from the window could no longer take it back,
    // and the waiting task would keep a dropped page in memory for hours.
    private val timer=Handler(Looper.getMainLooper())
    private val greetingTick=Runnable { if(heroMedia==false && shelfContent==null) fillWelcome() }
    private var dropped=false
    private var glide:ValueAnimator?=null
    private var rowTicket=0
    private val cards = mutableListOf<View>()
    private val dock = mutableListOf<View>()
    private var heroVersion = 0
    private var resolving=false
    private var firstBackdrop=true
    private var heroRequest: ArtRequest?=null
    private val warm=mutableMapOf<Int,ArtRequest>()
    private val thumbs=mutableMapOf<Int,ArtRequest>()
    private var items=a.homeItems()
    private lateinit var nav:List<View>
    private val artworkAllowed=a.online
    private class CardViews(val box:FrameLayout,val image:ImageView,val provider:TextView,val title:TextView,
                            val meta:TextView,val badge:TextView,val track:View,val progress:View) {
        /** The title's picture while the card shows one, not a placeholder. */
        var picture:Bitmap?=null
    }
    private val cardViews=mutableMapOf<String,CardViews>()
    private var first=a.carouselFirst
    private val relief=NovaCardRelief(a,u)
    private fun reliefCard(i:Int):NovaCardRelief.Card? {
        val p=items.getOrNull(i)?.takeIf {it.source!=NovaProgram.Source.SHORTCUT} ?: return null
        val v=cardViews[p.stableKey] ?: return null
        return NovaCardRelief.Card(v.box) {v.picture}
    }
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
    private fun cinema(on:Boolean,animate:Boolean=u.motion && !returning) {
        if(immersive==on || !::rail.isInitialized)return
        immersive=on
        val scale=if(on)1.18f else 1f
        span.minimumWidth=spanWidth(scale)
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
            if(animate) v.animate().translationY(y).scaleX(s).scaleY(s).alpha(alpha).setDuration(180).setInterpolator(NovaDesign.ease).start()
            else {v.translationY=y;v.scaleX=s;v.scaleY=s;v.alpha=alpha}
        }
        // The header frame fills the window. Its controls occupy the first 110 design units.
        move(chrome,off);move(strip,0f,scale)
        move(shade,0f,alpha=if(on)1f else 0f);move(hint,0f,alpha=if(on)1f else 0f)
        fun shiftY(v:View,units:Int){
            val y=if(on)u.px(units).toFloat() else 0f
            v.animate().cancel()
            if(animate) v.animate().translationY(y).setInterpolator(NovaDesign.ease).setDuration(180).start() else v.translationY=y
        }
        for(v in heroText) shiftY(v,-62)
        shiftY(rowLabel,-64);shiftY(rail,-64)
        val shift=if(on)u.px((width*9/16*.18f).toInt()-64).toFloat() else 0f
        for(v in dockLabels+dock) slide(v,shift,animate)
    }
    /**
     * The row of favourites moves with an animator of its own. A tile's zoom and its glow run on the view's
     * animator, and cancelling that one left a favourite lifted and lit after the focus had gone.
     */
    private val slides=mutableMapOf<View,ObjectAnimator>()
    private fun slide(v:View,y:Float,animate:Boolean) {
        slides.remove(v)?.cancel()
        if(animate && v.translationY!=y) slides[v]=ObjectAnimator.ofFloat(v,View.TRANSLATION_Y,y).apply {
            duration=180;interpolator=NovaDesign.ease;start()
        } else v.translationY=y
    }
    private lateinit var rowLabel:View
    private val dockLabels=mutableListOf<View>()
    fun restoreMenu() {
        cinema(false)
        u.findViewWithTag<View>("nav:home")?.requestFocus()
    }
    /** Room after the last card, so that the row can bring any card to its first place. */
    private fun spanWidth(scale:Float):Int {
        val total=items.size*(width+gap)-gap
        val reach=((items.size-1).coerceAtLeast(0)*(width+gap)*scale).toInt()+(1920-2*left+40)
        return u.px(maxOf((total*scale).toInt()+40,reach))
    }
    private fun loadWindow(index:Int) {
        val scale=if(immersive)1.18f else 1f
        // The focus stays on the first place of the row: the cards move under it.
        first=index.coerceIn(0,(cards.size-1).coerceAtLeast(0))
        a.carouselFirst=first
        val x=u.px((first*(width+gap)*scale).toInt())
        val ticket=++rowTicket
        // The row always glides, from wherever it is: a quick second key takes it on from there.
        fun place() = scrollRow(x,u.motion && !returning)
        if(rail.width==0) rail.post { if(ticket==rowTicket) scrollRow(x,false) } else {
            place()
            // The cinema mode widens the row at the next layout. A scroll asked before it is cut to the old width,
            // which left a card near the end of the row partly off screen: ask again once the row is wide.
            if(span.isLayoutRequested) rail.post { if(ticket==rowTicket) place() }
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
            if(items[i].source!=NovaProgram.Source.SHORTCUT) {
                cards[i].findViewWithTag<ImageView>("art:"+items[i].stableKey)?.setImageResource(R.drawable.nova_wall)
                cardViews[items[i].stableKey]?.picture=null
            }
        }
        for(i in range) if(i !in thumbs) {
            val p=items[i]; val img=cards[i].findViewWithTag<ImageView>("art:"+p.stableKey)
            thumbs[i]=a.art.program(p,false,a.online,u.px(width)) {
                if(it!=null && a.ui===u) {
                    if(p.source==NovaProgram.Source.SHORTCUT) img.setImageDrawable(NovaExtraCover(it)) else {
                        img.setImageBitmap(it);cardViews[p.stableKey]?.picture=it;relief.pictures()
                    }
                }
            }
        }
    }
    private fun scrollRow(x:Int,smooth:Boolean) {
        glide?.cancel();glide=null
        if(!smooth || rail.scrollX==x) { rail.scrollTo(x,0);return }
        glide=ValueAnimator.ofInt(rail.scrollX,x).apply {
            duration=rowGlideMs;interpolator=NovaDesign.ease
            addUpdateListener { rail.scrollTo(it.animatedValue as Int,0) }
            start()
        }
    }
    private fun cancelRequests() {
        ++heroVersion; heroRequest?.cancel();heroRequest=null
        warm.values.forEach {it.cancel()};warm.clear(); thumbs.values.forEach { it.cancel() }; thumbs.clear()
        // A picture kept for a successor that will not come now does not stay under another title.
        if(held) {dropHold();hero.show(null,false)}
        // A backdrop that had not arrived is asked for again on the next focus.
        if(backgroundState=="loading") { requested=null;hero.tag=null;backgroundState="neutral" }
    }
    override fun leave() { relief.stop();snapshot();hero.still();cancelRequests();timer.removeCallbacks(shelfTask);timer.removeCallbacks(greetingTick);hero.breathe(null) }
    private fun wake() {
        hero.breathe(if(u.motion && a.prefs.getBoolean("wall_motion",true))
            ({a.active && !a.zapping.covering && android.os.SystemClock.uptimeMillis()-a.keyAt>=wallAfterKeyMs}) else null)
    }
    override fun release() {
        dropped=true;relief.stop();cancelRequests();timer.removeCallbacks(shelfTask);shelfRequest?.cancel();timer.removeCallbacks(greetingTick);glide?.cancel();fades.forEach { it.cancel() }
        slides.values.forEach { it.cancel() };slides.clear();hero.release()
    }
    /** The greeting may be hours old when NOVA comes back. */
    fun refreshWelcome() { if(heroMedia==false) fillWelcome() }
    val livingBytes get()=hero.livingBytes
    /** NOVA is off screen from this page: the picture of the moving wall is given back, and drawn again on return. */
    fun rest() {relief.rest();hero.still();hero.rest()}
    fun wakeRelief()=relief.wake()
    /** NOVA is off screen: the cards outside the visible window give their picture back. */
    override fun trim() {
        relief.rest();hero.still();hero.rest()
        for(i in cards.indices) if(i !in first until first+count && items[i].source!=NovaProgram.Source.SHORTCUT)
            cardViews[items[i].stableKey]?.let {it.image.setImageResource(R.drawable.nova_wall);it.picture=null}
    }
    override fun enter(tabs:List<View>) {
        nav=tabs
        returning=true
        // The cinema mode stays only when the focus goes back to a card.
        if(a.focusKey?.startsWith("card:")!=true) cinema(false)
        val next=a.homeItems()
        if(next!=items) update(next)
        if(items.isNotEmpty()) {
            val selection=items.firstOrNull {it.stableKey==a.selected?.stableKey} ?: items.first()
            bind(selection)
            loadWindow(items.indexOf(selection))
        }
        focusPage()
        returning=false
        wake()
        // Back from another app or page: the picture is the same and nothing asks for a new one, so the movement is restarted here.
        moveBackground()
        hero.replay()
    }
    private fun t(id: Int) = a.getString(id)
    fun show() {
        u.clipChildren = false
        u.setBackgroundColor(NovaDesign.obsidian)
        u.addView(hero,FrameLayout.LayoutParams(-1,-1))
        wake()
        hero.addOnLayoutChangeListener { _,_,_,_,_,_,_,_,_->snapshot() }
        if(!NovaDemo.available || !a.rawBackdrop) {
            NovaCinema(u,u).apply(preset,a.prefs.getInt("cinema_effect",-1))
        }
        nav = novaHeader(a)
        eyebrow.letterSpacing=.16f
        eyebrow.tag="hero-eyebrow";title.tag="hero-title";metadata.tag="hero-meta";summary.tag="hero-summary";action.tag="hero-action"
        u.place(u,eyebrow,left,137,1100,36)
        u.place(u,title,left,173,1220,104)
        u.place(u,metadata,left,284,1040,42)
        u.place(u,summary,left,334,900,64)
        action.setCompoundDrawables(a.getDrawable(R.drawable.ic_play)!!.mutate().apply {setTint(NovaDesign.pearl);setBounds(0,0,u.px(25),u.px(25))},null,null,null)
        action.compoundDrawablePadding=u.px(14)
        u.place(u,action,left,419,1100,61)
        a.selected=items.firstOrNull {it.stableKey==a.selected?.stableKey} ?: items.firstOrNull()
        if (a.selected != null) {
            rowLabel=u.label(t(R.string.n_continue),34,NovaDesign.pearl,"sans-serif-medium")
            u.place(u,rowLabel,left,512,1200,49)
            rail=object:HorizontalScrollView(a) {
                // The framework scrolls toward the unscaled position of a card, which ignores the cinema scale,
                // and its scroller kept running after NOVA had placed the row: the first card ended partly hidden.
                override fun executeKeyEvent(event:KeyEvent)=false
                override fun computeScrollDeltaToGetChildRectOnScreen(rect:Rect)=0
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
            span.minimumWidth=spanWidth(1f)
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
        }
        val top = if (cards.isEmpty()) 552 else 560+width*9/16+12
        val favoritesTitle=u.label(t(R.string.n_favorites),28,NovaDesign.pearl,"sans-serif-medium")
        dockLabels+=favoritesTitle;u.place(u,favoritesTitle,left,top,1100,39)
        var x=left
        val favorites=a.favoriteApps()
        val appWidth=minOf(190,(1920-2*left-270-19*favorites.size)/favorites.size.coerceAtLeast(1))
        // Every glow lies under every banner: the light of one favourite never washes over its neighbour.
        val halos=favorites.mapIndexed { i,app ->
            FavoriteHalo(u,app.halo,appWidth,appWidth*9/16).apply {tag="halo:"+app.pkg}.also {
                dockLabels+=it
                u.place(u,it,x+i*(appWidth+19)-glowReachX,top+51-glowReachY,appWidth+2*glowReachX,appWidth*9/16+2*glowReachY)
            }
        }
        for ((i,app) in favorites.withIndex()) {
            val tile = appTile(a,app,appWidth,appWidth*9/16,true,halos[i])
            u.place(u,tile,x,top+51,appWidth,appWidth*9/16); dock += tile; x+=appWidth+19
        }
        val all = u.button(t(R.string.n_all),"all",icon=R.drawable.ic_apps) { a.go("apps") }
        u.place(u,all,x,top+61,270,70); dock+=all
        val takesFocus={view:View->cinema(false);focusBackground(view.tag as? String)}
        u.onTabFocus=takesFocus
        dock.forEach { v->
            val original=v.onFocusChangeListener
            v.setOnFocusChangeListener { view,on->original?.onFocusChange(view,on); if(on) takesFocus(view) }
        }
        focusPage()
    }
    private fun focusPage() {
        linkRows()
        // A card keeps the focus it had. Everything else starts on the Home tab, under the welcome message.
        val tab=nav.first { it.tag=="nav:home" }
        val fallback=if(a.focusKey?.startsWith("card:")==true)
            cards.firstOrNull { it.tag == "card:"+a.selected?.stableKey } ?: cards.firstOrNull() ?: tab else tab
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
    /** Down from the menu and Up from a favorite both enter the row at its first card. */
    private fun linkRows() {
        u.linkRows(listOf(nav,cards,dock))
        val first=cards.firstOrNull()
        val tab=nav.first { it.tag=="nav:home" }
        nav.forEach { it.nextFocusDownId=(first ?: dock.first()).id }
        cards.forEach { it.nextFocusUpId=tab.id }
        dock.forEach { it.nextFocusUpId=(first ?: tab).id }
    }
    private fun bindCard(p:NovaProgram) {
        val v=cardViews.getValue(p.stableKey)
        val platform=a.platform(p)
        v.provider.text=platform
        val labelWidth=u.px((platform.length*12+38).coerceIn(85,width-48))
        if(v.provider.layoutParams.width!=labelWidth) v.provider.layoutParams=v.provider.layoutParams.apply {width=labelWidth}
        v.title.text=p.title;v.meta.text=a.meta(p)
        // The NBA Extra visual already carries the title.
        v.title.visibility=if(p.source==NovaProgram.Source.SHORTCUT) View.INVISIBLE else View.VISIBLE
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
            span.minimumWidth=spanWidth(if(immersive)1.18f else 1f)
            rail.layoutParams=rail.layoutParams.apply {height=u.px((h*1.18f).toInt()+40)}
            for(v in dockLabels+dock) {
                v.layoutParams=(v.layoutParams as FrameLayout.LayoutParams).apply {topMargin+=u.px(h)-u.px(oldHeight)}
                if(immersive) slide(v,u.px((h*.18f).toInt()-64).toFloat(),false)
            }
            relief.stop();cards.clear();cardViews.clear();strip.removeAllViews()
            for((i,p) in next.withIndex()) {
                val v=card(p,width,i)
                u.place(strip,v,20+i*(width+gap),18,width,h);cards+=v
            }
        } else {
            for((i,p) in next.withIndex()) if(old[i]!=p) {
                bindCard(p)
                if(old[i].images(false)!=p.images(false)) {
                    thumbs.remove(i)?.cancel()
                    cardViews.getValue(p.stableKey).let {placeholder(it.image,p);it.picture=null;relief.pictures()}
                }
                if(old[i].images(true)!=p.images(true)) warm.remove(i)?.cancel()
            }
        }
        if(requested!=null && old.firstOrNull {it.stableKey==requested}?.images(true)!=next.firstOrNull {it.stableKey==requested}?.images(true)) {
            dropHold();requested=null;heroRequest?.cancel();heroVersion++;hero.tag=null
            backgroundState="neutral";hero.show(null,false)
        }
        linkRows();bind(selection)
        val i=next.indexOf(selection)
        loadWindow(i)
        if(oldIndex>=0 && structural) cards[i].requestFocus()
        focusBackground(u.findFocus()?.tag as? String)
        return true
    }
    private fun bind(p: NovaProgram) {
        a.selected=p
        hero.parallax(if(a.fx.level>=FxLevel.SPATIAL && cards.size>1) cards.indexOfFirst {it.tag=="card:"+p.stableKey}.let {if(it<0) 0f else it*2f/(cards.size-1)-1f} else 0f)
        if(heroMedia==true) fillTitle(p)
    }
    /** The hero follows the focus: a title while a card has it, the welcome message everywhere else. */
    private fun showHero(media:Boolean) {
        val p=a.selected
        val title=media && p!=null
        val changed=heroMedia!=null && heroMedia!=title
        heroMedia=title
        if(title) fillTitle(p!!) else {fillWelcome();hero.parallax(0f)}
        if(changed) {
            fades.forEach { it.cancel() }
            fades=if(u.motion && !returning) heroText.map { ObjectAnimator.ofFloat(it,View.ALPHA,0f,1f).apply { duration=NovaDesign.focusMs;start() } }
                else emptyList<ObjectAnimator>().also { heroText.forEach { it.alpha=1f } }
        }
    }
    private fun fillWelcome() {
        val now=Instant.ofEpochMilli(a.wallClock())
        val greeting=greetingAt(now)
        eyebrow.text=""
        title.text=a.words(greeting.french,greeting.english)
        metadata.text=a.words("Votre prochaine séance commence ici.","Your next session starts here.")
        // With nothing to resume, say why.
        summary.text=if(items.isNotEmpty()) "" else if (!a.loaded) t(R.string.n_loading) else t(when(a.feed.status) {
            ListingStatus.RESTRICTED -> R.string.n_denied
            ListingStatus.UNAVAILABLE -> R.string.n_provider_unavailable
            ListingStatus.PRIVATE -> R.string.n_private_home
            else -> R.string.n_empty
        })
        action.visibility=View.GONE
        timer.removeCallbacks(greetingTick)
        if(!dropped) timer.postDelayed(greetingTick,millisToNextGreeting(now))
    }
    private fun fillTitle(p:NovaProgram) {
        timer.removeCallbacks(greetingTick)
        val platform=a.platform(p)
        eyebrow.text=listOfNotNull(platform.uppercase(Locale.ROOT),p.genre?.uppercase(Locale.ROOT)).joinToString("   /   ")
        title.text=p.title
        metadata.text=listOfNotNull(p.year,a.meta(p).takeIf(String::isNotBlank)).joinToString("   ·   ")
        summary.text=p.description.orEmpty()
        val exact = p.source == NovaProgram.Source.DEMO || a.canResume(p)
        val verb = when {
            p.source==NovaProgram.Source.SHORTCUT -> a.extra.actionLabel(p.live)
            !exact -> t(R.string.n_open_source)
            p.isEpisodeOffer -> a.words("Regarder l’épisode suivant","Watch next episode")
            else -> t(R.string.n_resume)
        }
        val more = if(a.artworkMissing(p)) a.words("OK long : options et illustrations","Hold OK: options and artwork")
            else a.words("OK long : options","Hold OK: options")
        action.text=SpannableStringBuilder(verb).append("       ").append(more).apply {
            setSpan(ForegroundColorSpan(NovaDesign.muted),length-more.length,length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        action.visibility=View.VISIBLE
    }
    private fun placeholder(image:ImageView,p:NovaProgram) {
        if(p.source==NovaProgram.Source.SHORTCUT) image.setImageDrawable(NovaExtraArt(false)) else image.setImageResource(R.drawable.nova_wall)
    }
    private fun card(p: NovaProgram,w: Int,index:Int): FrameLayout {
        val h=w*9/16
        val box=u.frame().apply { background=u.shape(NovaDesign.slate,NovaDesign.cardRadius); clipToOutline=true }
        val img=u.art(NovaDesign.cardRadius).apply { tag="art:"+p.stableKey; placeholder(this,p) }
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
                bind(items[index]);focusBackground(box.tag as? String)
            }
        }) { a.resume(items[index]) }
        box.setOnLongClickListener { a.itemMenu(items[index]); true }
        return box
    }
}

internal const val rowGlideMs=220L

internal fun visibleCards(value:String?,layout:String?):Int = value?.toIntOrNull()?.takeIf { it in 3..6 } ?: when(layout) {
    "balanced"->4; "compact"->5; else->3
}

internal fun novaHeader(a: NovaHomeActivity): List<View> = a.attachHeader(a.ui)

internal val novaSections=listOf("home","tv","nba","today","apps","settings")
internal fun novaSection(page:String)=if(page.startsWith("diag:")) "settings" else page.substringBefore(':')

internal fun carouselCardWidth(available:Int,primary:Int,gap:Int,size:Int):Int {
    return if(size<=primary) (available-(primary-1)*gap)/primary
    else ((available-primary*gap)/(primary+.22)).toInt()
}
