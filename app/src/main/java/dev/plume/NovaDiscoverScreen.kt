package dev.plume

import android.animation.ValueAnimator
import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import dev.plume.discover.*
import java.util.Locale

private const val gap=28
/** The focused row stands lower than on Home, so that only the title and the top edge of the next one show. */
private const val rowTop=624
private const val cardDrop=48
/** The same lift and growth as Home when the menu leaves the screen. */
private const val cinemaLift=-64
private const val cinemaScale=1.18f
private const val peekGap=20
private const val peekAlpha=.62f
/** A picture waits this long for its successor before the wall takes its place. */
private const val holdMs=1000L

/**
 * The “Discover” tab: series of Netflix and Prime Video, in one row per genre the household watches. It is laid out like
 * Home: the focused series fills the screen behind its title and summary, and the menu leaves once a row has the focus.
 * The focused row always stands at the same place. Down sends it up and out and brings the next one, whose top edge
 * showed below it; Up brings it back the way it left. NOVA cannot open a series inside those applications: OK opens the
 * application and says what to search.
 */
internal class NovaDiscoverScreen(private val a:NovaHomeActivity):NovaSectionPage {
    private val u=a.ui
    private val d=a.discover
    private fun t(f:String,e:String)=a.words(f,e)
    private val left=NovaDesign.edge
    private val width=carouselCardWidth(1920-2*NovaDesign.edge,3,gap,DiscoverRows.LENGTH)
    private val height=width*9/16

    private class Row(val key:String,/** True when something watched explains it. */val watched:Boolean,val items:List<PoolTitle>,val block:FrameLayout,val rail:HorizontalScrollView,
                      val strip:FrameLayout,val span:FrameLayout) {
        /** One focusable frame for each series, empty until it comes into view. */
        val cards=mutableListOf<FrameLayout>()
        val pictures=arrayOfNulls<ImageView>(items.size)
        val asked=HashSet<Int>()
        var column=0
        /** Where the rail is going: a row not laid out yet goes there once it is. */
        var target=0
        var glide:ValueAnimator?=null
    }
    private val lists=mutableListOf<Row>()
    private var current=0
    private var tabs=emptyList<View>()
    private var gateButton:View?=null
    /** True while a kept page comes back or a page is built: everything takes its place at once. */
    private var returning=true
    var immersive=false
        private set
    val onFirstRow get()=immersive && current==0
    private val motion=NovaMotion {u.motion && !returning}

    private val hero=NovaBackdrop(a)
    private val eyebrow=u.label("",23,NovaDesign.accent,"sans-serif-medium")
    private val heading=u.label("",82,NovaDesign.pearl,"sans-serif-light")
    private val meta=u.label("",27)
    private val synopsis=u.label("",25,NovaDesign.muted,lines=3)
    private val action=u.label("",24,NovaDesign.pearl,"sans-serif-medium")
    private val heroText get()=listOf(eyebrow,heading,meta,synopsis,action)
    private val shade=View(a).apply {background=u.fade(0xa0111921.toInt(),0x00111921)}
    private val hint=u.label("⌃",38,NovaDesign.pearl).apply {
        gravity=Gravity.CENTER;tag="menu-hint";importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val timer=Handler(Looper.getMainLooper())
    private var wanted=0
    private var shown:ContentId?=null
    private val letGo=Runnable {if(!u.released) hero.show(null,u.motion)}

    fun show() {
        u.clipChildren=false
        u.setBackgroundColor(NovaDesign.obsidian)
        d.refresh()
        val rows=if(d.seriesAllowed && !a.prefs.getBoolean("private",false) && a.tmdb.hasKey) d.rows() else emptyList()
        if(rows.isEmpty()) {
            tabs=novaHeader(a)
            gates()
        } else {
            u.addView(hero,FrameLayout.LayoutParams(-1,-1))
            hero.wall(neutralWall(a))
            NovaCinema(u,u).apply(a.prefs.getString("cinema_dim","balanced") ?: "balanced",a.prefs.getInt("cinema_effect",-1))
            tabs=novaHeader(a)
            build(rows)
        }
        u.onTabFocus={cinema(false);if(lists.isNotEmpty()) intro()}
        focus()
        returning=false
    }

    // Before there is anything to show.

    private fun gates() {
        val pool=d.pool()
        when {
            !d.seriesAllowed->gate(t("Découvrir propose des séries de Netflix et de Prime Video, rangées d’après les genres que vous regardez.\n\nLes listes viennent de The Movie Database (TMDB). Avec votre accord et votre clé, NOVA demande les séries proposées dans votre pays. TMDB reçoit votre adresse IP, ce pays, la langue et votre clé : ces demandes ne contiennent aucun titre regardé. Le tri se fait sur le téléviseur.",
                    "Discover offers series of Netflix and Prime Video, sorted by the genres you watch.\n\nThe lists come from The Movie Database (TMDB). With your agreement and your key, NOVA asks which series are offered in your country. TMDB receives your IP address, that country, the language and your key: these requests hold no title you watched. Sorting happens on the TV."),
                t("Autoriser la recherche sur TMDB","Allow the TMDB search"),"series:allow") {d.allowSeries(true);a.draw()}
            a.prefs.getBoolean("private",false)->gate(t("Le mode privé est actif : NOVA ne demande rien à TMDB et n’affiche pas de listes.",
                "Private mode is on: NOVA asks TMDB nothing and shows no list."),t("Réglages de confidentialité","Privacy settings"),"series:private") {a.go("settings")}
            !a.tmdb.hasKey->gate(t("Il manque votre clé TMDB (themoviedb.org, Paramètres, API). NOVA la garde sur ce téléviseur et ne la réaffiche pas.",
                "Your TMDB key is missing (themoviedb.org, Settings, API). NOVA keeps it on this TV and never shows it again."),
                t("Saisir la clé TMDB","Type the TMDB key"),"series:key") {key()}
            d.problem=="refused" && pool==null->gate(t("TMDB refuse la clé enregistrée.","TMDB refuses the stored key."),
                t("Saisir une autre clé","Type another key"),"series:key") {key()}
            pool==null->gate(when {
                    d.searching->t("Recherche des séries…","Looking for series…")
                    a.demo->t("Aucune recherche en mode démonstration.","No search in demonstration mode.")
                    a.offline->t("Pas de connexion : les listes seront cherchées au retour du réseau.","No connection: the lists will be fetched when the network returns.")
                    else->t("TMDB ne répond pas.","TMDB does not answer.")
                },t("Réessayer","Try again"),"series:retry") {d.forgetProblem();a.draw()}
            else->gate(t("Rien à proposer pour l’instant.","Nothing to offer for now."),t("Actualiser","Refresh"),"series:refresh") {d.refresh(true);a.draw()}
        }
    }

    private fun gate(text:String,button:String,tag:String,click:()->Unit) {
        u.place(u,u.label(t("Découvrir","Discover"),62,NovaDesign.pearl,"sans-serif-light"),left,170,1000,78)
        u.place(u,u.label(text,30,NovaDesign.muted,lines=10).apply {gravity=Gravity.TOP},left,290,1300,420)
        val go=u.button(button,tag,primary=true,lift=false,click=click)
        u.place(u,go,left,750,620,68)
        gateButton=go
    }

    private fun key() {
        val input=EditText(a).apply {setSingleLine();inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD}
        AlertDialog.Builder(a).setTitle(t("Clé TMDB","TMDB key")).setView(input).setPositiveButton("OK") {_,_->
            if(!a.tmdb.key(input.text.toString())) Toast.makeText(a,t("Ce texte n’a pas la forme d’une clé TMDB","This text is not shaped like a TMDB key"),Toast.LENGTH_LONG).show()
            else {d.forgetProblem();a.draw()}
        }.setNegativeButton(android.R.string.cancel,null).show()
    }

    // The rows.

    private fun build(rows:List<DiscoverRow>) {
        eyebrow.letterSpacing=.16f
        eyebrow.tag="series-eyebrow";heading.tag="series-title";meta.tag="series-meta";synopsis.tag="series-synopsis";action.tag="series-action"
        u.place(u,eyebrow,left,137,1500,36)
        u.place(u,heading,left,173,1140,104)
        u.place(u,meta,left,284,1100,42)
        u.place(u,synopsis,left,330,960,102)
        u.place(u,action,left,434,1200,40)
        for(row in rows) lists+=row(row)
        shade.alpha=0f;hint.alpha=0f
        u.place(u,shade,0,0,1920,128);u.place(u,hint,908,7,104,68)
        current=d.place?.let {p->lists.indexOfFirst {it.key==p.first}}?.takeIf {it>=0} ?: 0
        d.place?.let {p->lists[current].column=p.second.coerceIn(0,lists[current].items.lastIndex)}
        arrange()
        intro()
    }

    private fun total(row:Row)=row.items.size*(width+gap)-gap

    private fun row(model:DiscoverRow):Row {
        val block=u.frame()
        val rail=object:HorizontalScrollView(a) {
            // As on Home: the row places itself, the framework does not scroll it.
            override fun executeKeyEvent(event:KeyEvent)=false
            override fun computeScrollDeltaToGetChildRectOnScreen(rect:Rect)=0
            override fun dispatchDraw(canvas:Canvas) {
                val save=canvas.save()
                canvas.clipRect(scrollX,0,scrollX+this.width,this.height)
                super.dispatchDraw(canvas)
                canvas.restoreToCount(save)
            }
        }.apply {isHorizontalScrollBarEnabled=false;isFocusable=false;overScrollMode=View.OVER_SCROLL_NEVER}
        val strip=u.frame().apply {pivotX=u.px(20).toFloat();pivotY=u.px(18).toFloat()}
        val span=u.frame()
        val row=Row(model.key,model.because.isNotEmpty(),model.items,block,rail,strip,span)
        strip.minimumWidth=u.px(total(row)+40)
        // Wide enough for the grown row at all times: a width that shrinks would cut the scroll short mid-way.
        span.minimumWidth=spanWidth(row)
        span.addView(strip,FrameLayout.LayoutParams(u.px(total(row)+40),u.px(height+36)))
        rail.addView(span,FrameLayout.LayoutParams(-2,-1))
        u.place(u,block,0,rowTop,1920,430)
        u.place(block,u.label("",34,NovaDesign.pearl,"sans-serif-medium").apply {text=rowName(model);tag="series-row:"+model.key},left,0,1760,44)
        u.place(block,rail,left-20,cardDrop-18,1920-2*left+40,(height*cinemaScale).toInt()+40)
        model.items.forEachIndexed {i,item->
            val card=shell(row,item,i)
            u.place(strip,card,20+i*(width+gap),18,width,height)
            row.cards+=card
        }
        return row
    }

    private fun genreName(id:String)=DiscoverFeed.genres.firstOrNull {it.first==id}?.let {t(it.second,it.third)}

    private fun rowName(row:DiscoverRow):CharSequence {
        val name=when(row.key) {
            "popular"->t("Populaires en ce moment","Popular right now")
            "rated"->t("Les mieux notées","Best rated")
            else->genreName(row.key) ?: row.key
        }
        if(row.because.isEmpty()) return name
        val why=t("parce que vous avez regardé ","because you watched ")+row.because.joinToString(t(" et "," and "))
        return SpannableStringBuilder(name).append("     ").append(why).apply {
            val from=length-why.length
            setSpan(ForegroundColorSpan(NovaDesign.muted),from,length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(RelativeSizeSpan(.7f),from,length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun providers(item:PoolTitle)=listOf(ProviderId.NETFLIX,ProviderId.PRIME).filter {it in item.providers}
    private fun platforms(item:PoolTitle)=providers(item).joinToString(" · ") {HouseholdSetup.label(it)}

    /** What the remote reaches: cheap to make, so that the tab opens without building every card of every row. */
    private fun shell(row:Row,item:PoolTitle,column:Int):FrameLayout {
        val box=u.frame().apply {background=u.shape(NovaDesign.slate,NovaDesign.cardRadius);clipToOutline=true}
        u.interactive(box,"series:card:${row.key}:${item.title.id.key}",NovaDesign.cardRadius,{focusCard(row,column)}) {open(item)}
        box.setOnLongClickListener {options(item);true}
        box.contentDescription=listOf(item.title.display,platforms(item),item.title.synopsis.orEmpty()).filter(String::isNotBlank).joinToString(", ")
        return box
    }

    /** What a card shows, added once. */
    private fun fill(row:Row,column:Int):ImageView {
        row.pictures[column]?.let {return it}
        val box=row.cards[column];val item=row.items[column]
        val picture=u.art(NovaDesign.cardRadius).apply {setImageResource(R.drawable.nova_wall)}
        u.place(box,picture,0,0,width,height);row.pictures[column]=picture
        u.place(box,View(a).apply {background=u.fade(0x00080B11,0x9A080B11.toInt(),0xF7080B11.toInt())},0,height/4,width,height-height/4)
        val platform=platforms(item)
        u.place(box,u.label(platform,20,NovaDesign.pearl,"sans-serif-medium").apply {gravity=Gravity.CENTER;background=u.shape(0xB6080B11.toInt(),8)},
            21,20,(platform.length*12+38).coerceIn(85,width-48),36)
        u.place(box,u.label(item.title.display,31,NovaDesign.pearl,"sans-serif-medium"),24,height-112,width-48,44)
        u.place(box,u.label(item.title.synopsis.orEmpty(),19,NovaDesign.muted,lines=2).apply {gravity=Gravity.TOP},24,height-64,width-48,52)
        return picture
    }

    private fun focusCard(row:Row,column:Int) {
        val index=lists.indexOf(row)
        if(index<0) return
        // The backdrop slides the way the row moves; between two rows the pictures only cross.
        val direction=if(index==current && immersive && !returning) Integer.signum(column-row.column) else 0
        val moved=index!=current
        current=index;row.column=column
        d.place=row.key to column
        if(!immersive) cinema(true) else if(moved) arrange() else scroll(row,rowGlideMs)
        describe(row.items[column],direction)
        load()
        link()
    }

    /** Room after the last card, so that the row can bring any card to its first place. */
    private fun spanWidth(row:Row):Int {
        val reach=((row.items.size-1)*(width+gap)*cinemaScale).toInt()+(1920-2*left+40)
        return u.px(maxOf((total(row)*cinemaScale).toInt()+40,reach))
    }

    /** The focus stays on the first place of the row: the cards move under it. */
    private fun scroll(row:Row,ms:Long) {
        val scale=if(immersive && lists.indexOf(row)==current) cinemaScale else 1f
        val x=u.px((row.column*(width+gap)*scale).toInt())
        row.target=x
        row.glide?.cancel();row.glide=null
        if(row.rail.width==0) row.rail.post {row.rail.scrollTo(row.target,0)}
        else if(returning || !u.motion || !ValueAnimator.areAnimatorsEnabled() || row.rail.scrollX==x) row.rail.scrollTo(x,0)
        else row.glide=ValueAnimator.ofInt(row.rail.scrollX,x).apply {
            duration=ms;interpolator=NovaDesign.ease
            addUpdateListener {row.rail.scrollTo(it.animatedValue as Int,0)}
            start()
        }
    }

    /** Each row takes the place its distance from the focused one gives it. */
    private fun arrange() {
        val scale=if(immersive) cinemaScale else 1f
        val focus=if(immersive) cinemaLift else 0
        // From the top of one row to the top of the row that shows below it.
        val step=cardDrop+(height*scale).toInt()+peekGap
        for((i,row) in lists.withIndex()) {
            val distance=i-current
            val y=focus+when {
                distance<0->-step
                distance<=1->distance*step
                else->step+height+cardDrop+200
            }
            val alpha=when(distance) {0->1f;1->peekAlpha;else->0f}
            row.block.importantForAccessibility=if(distance==0 || distance==1) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            motion.run(row.block,"row",MotionRole.SHARED,MotionTarget(alpha=alpha,y=u.px(y).toFloat()))
            motion.run(row.strip,"zoom",MotionRole.SHARED,MotionTarget(scale=if(distance==0) scale else 1f))
            // The row grows or shrinks while it travels: the scroll follows at the same pace, so no card jumps sideways.
            scroll(row,MotionRole.SHARED.standard)
        }
    }

    /** The menu leaves the screen once a row has the focus, as on Home. */
    private fun cinema(on:Boolean) {
        if(immersive==on || lists.isEmpty()) return
        immersive=on
        val chrome=u.chrome
        chrome.descendantFocusability=if(on) ViewGroup.FOCUS_BLOCK_DESCENDANTS else ViewGroup.FOCUS_AFTER_DESCENDANTS
        chrome.importantForAccessibility=if(on) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        motion.run(chrome,"menu",MotionRole.TAB_SWIPE,MotionTarget(y=if(on) -u.px(140).toFloat()-u.insetY else 0f))
        motion.run(shade,"shade",MotionRole.TAB_SWIPE,MotionTarget(alpha=if(on) 1f else 0f))
        motion.run(hint,"hint",MotionRole.TAB_SWIPE,MotionTarget(alpha=if(on) 1f else 0f))
        for(v in heroText) motion.run(v,"lift",MotionRole.TAB_SWIPE,MotionTarget(y=if(on) u.px(-62).toFloat() else 0f))
        arrange()
    }

    fun restoreMenu() {
        cinema(false)
        tabs.firstOrNull {it.tag=="nav:discover"}?.requestFocus()
    }

    // The hero.

    /** What stands above the rows while the menu has the focus. */
    private fun intro() {
        eyebrow.text=""
        heading.text=t("Découvrir","Discover")
        meta.text=t("Des séries de Netflix et de Prime Video, d’après ce que vous regardez.","Series of Netflix and Prime Video, from what you watch.")
        val genres=lists.filter {it.watched}.mapNotNull {genreName(it.key)}
        synopsis.text=when {
            genres.isNotEmpty()->t("Vos genres : ","Your genres: ")+genres.joinToString(", ")
            !a.tmdb.consent->t("Pour des listes à votre goût, activez « Fonds sans texte » dans Réglages → Images et confidentialité : NOVA reconnaîtra le genre de vos reprises.",
                "For lists to your taste, turn on “Textless backdrops” in Settings → Pictures and privacy: NOVA will know the genre of your resumes.")
            else->t("Vos listes se préciseront avec vos prochaines reprises.","Your lists will sharpen with your next resumes.")
        }
        action.text=t("Bas : parcourir les listes","Down: browse the lists")
        ++wanted;shown=null;timer.removeCallbacks(letGo)
        moveBackground(false)
        hero.show(null,u.motion && !returning)
    }

    private fun describe(item:PoolTitle,direction:Int) {
        val title=item.title
        val genres=title.genres.mapNotNull(::genreName).take(2)
        eyebrow.text=(listOf(platforms(item))+genres).joinToString("   /   ").uppercase(Locale.ROOT)
        heading.text=title.display
        val rating=title.ratings.firstOrNull()?.let {String.format(a.resources.configuration.locales[0],"%.1f/10 ",it.value)+t("sur TMDB","on TMDB")}
        meta.text=listOfNotNull(title.releaseYear?.toString(),rating).joinToString("   ·   ")
        synopsis.text=title.synopsis.orEmpty()
        val names=providers(item).joinToString(t(" ou "," or ")) {HouseholdSetup.label(it)}
        val verb=t("OK : ouvrir ","OK: open ")+names
        val more=t("OK long : déjà vue, pas intéressé","Hold OK: already seen, not interested")
        action.text=SpannableStringBuilder(verb).append("       ").append(more).apply {
            setSpan(ForegroundColorSpan(NovaDesign.muted),length-more.length,length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        moveBackground(true)
        if(shown==title.id) return
        shown=title.id
        val ticket=++wanted
        timer.removeCallbacks(letGo)
        var arrived=false
        d.pictures(TMDB_IMAGES+"original"+item.backdrop,maxOf(a.window.decorView.width,u.px(1920))) {bitmap->
            arrived=true
            if(ticket==wanted && !u.released) {
                timer.removeCallbacks(letGo)
                hero.show(bitmap,u.motion && !returning,direction,title.id.key.hashCode())
            }
        }
        if(!arrived) timer.postDelayed(letGo,holdMs)
    }

    private fun moveBackground(card:Boolean) {
        val chosen=BackgroundMotionChoice.read(a.prefs)
        val allowed=card && u.motion && ValueAnimator.areAnimatorsEnabled() && a.fx.level!=FxLevel.ESSENTIAL
        hero.motion(if(allowed) chosen.effect else BackgroundMotionMode.NONE,
            {a.active && a.ui===u && !a.zapping.covering && a.dialog==null && immersive},allowed && chosen.directional)
    }

    /** Only the cards in view are filled and their pictures asked for: those of the focused row and of the one showing below it. */
    private fun load() {
        for((i,row) in lists.withIndex()) if(i==current || i==current+1)
            for(c in row.column-1..row.column+3) {
                if(c !in row.items.indices) continue
                val picture=fill(row,c)
                if(!row.asked.add(c)) continue
                d.pictures(TMDB_IMAGES+"w780"+row.items[c].backdrop,u.px(width)) {bitmap->
                    if(bitmap==null) row.asked.remove(c) else if(!u.released) picture.setImageBitmap(bitmap)
                }
            }
    }

    // Focus.

    private fun link() {
        u.linkRows(listOf(tabs))
        val entry=lists.getOrNull(current)?.let {it.cards[it.column]} ?: gateButton ?: return
        tabs.forEach {it.nextFocusDownId=entry.id}
        val tab=tabs.first {it.tag=="nav:discover"}
        gateButton?.let {it.nextFocusUpId=tab.id;it.nextFocusDownId=it.id;it.nextFocusLeftId=it.id;it.nextFocusRightId=it.id}
        for((r,row) in lists.withIndex()) for((c,card) in row.cards.withIndex()) {
            card.nextFocusLeftId=row.cards.getOrElse(c-1) {card}.id
            card.nextFocusRightId=row.cards.getOrElse(c+1) {card}.id
            card.nextFocusUpId=lists.getOrNull(r-1)?.let {it.cards[it.column].id} ?: tab.id
            card.nextFocusDownId=lists.getOrNull(r+1)?.let {it.cards[it.column].id} ?: card.id
        }
    }

    private fun focus() {
        link()
        val tab=tabs.first {it.tag=="nav:discover"}
        val key=a.focusKey
        val kept=key?.let {u.findViewWithTag<View>(it)}?.takeIf {it.isFocusable}
        // The card that had the focus has left its row: its neighbour takes it.
        val place=if(key?.startsWith("series:card:")==true) lists.getOrNull(current)?.let {it.cards[it.column]} else null
        (kept ?: place ?: gateButton?.takeIf {key==null || !key.startsWith("nav:")} ?: tab).requestFocus()
        if(!immersive) load()
    }

    override fun enter(tabs:List<View>) {
        this.tabs=tabs
        returning=true
        val before=d.revision
        d.refresh()
        if(a.focusKey?.startsWith("series:card:")!=true) cinema(false)
        focus()
        if(!immersive && lists.isNotEmpty()) intro()
        returning=false
        hero.replay()
        if(d.revision!=before) u.post {a.discoverChanged()}
    }
    override fun leave() {hero.still();timer.removeCallbacks(letGo)}
    override fun trim() {
        hero.still();hero.rest()
        for((i,row) in lists.withIndex()) if(i!=current) {
            row.asked.clear()
            row.pictures.forEach {it?.setImageResource(R.drawable.nova_wall)}
        }
    }
    override fun release() {
        ++wanted;timer.removeCallbacks(letGo)
        lists.forEach {it.glide?.cancel()}
        hero.release()
    }

    // What a card does.

    private fun launch(item:PoolTitle,provider:ProviderId) {
        val pkg=if(provider==ProviderId.NETFLIX) "com.netflix.ninja" else "com.amazon.amazonvideo.livingroom"
        if(a.launchApp(pkg)) Toast.makeText(a,t("Cherchez « ","Search for “")+item.title.display+t(" » dans ","” in ")+HouseholdSetup.label(provider),Toast.LENGTH_LONG).show()
    }
    private fun open(item:PoolTitle) {
        val on=providers(item)
        if(on.size==1) launch(item,on.single()) else options(item)
    }
    private fun options(item:PoolTitle) {
        // The page is rebuilt while the menu is still closing: it is told which card the choice was made on.
        val from=a.ui.findFocus()?.tag as? String
        fun again() {from?.let {a.focusKey=it};a.draw(false)}
        val actions=providers(item).map {p->(t("Ouvrir ","Open ")+HouseholdSetup.label(p)) to {launch(item,p)}}.toMutableList()
        actions+=t("Déjà vue","Already seen") to {
            d.markSeen(item);again()
            Toast.makeText(a,t("« ","“")+item.title.display+t(" » rejoint vos séries vues","” joins the series you have seen"),Toast.LENGTH_LONG).show()
        }
        actions+=t("Pas intéressé","Not interested") to {d.hide(item);again()}
        actions+=a.getString(R.string.n_close) to {}
        a.menu(item.title.display,t("NOVA ne peut pas ouvrir la fiche : cherchez le titre dans l’application. « Déjà vue » la retire des listes et compte ses genres dans vos goûts.",
            "NOVA cannot open the title’s page: search for it in the app. “Already seen” removes it from the lists and counts its genres in your tastes."),actions,carry=true)
    }
}
