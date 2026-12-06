package dev.plume

import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The statistics follow a focus that stays this long: crossing the list asks for nothing. */
internal const val statsDelayMs=120L
internal const val revealMs=210L
internal const val closeMs=180L
private const val revealTravel=420
private const val chosenRow=0xff2a3a55.toInt()
private const val liveInk=0xffff9c92.toInt()

private data class Column(val label:String,val key:String,val width:Int,val sortable:Boolean=false)
private fun mainColumns(fr:Boolean)=listOf(Column("MIN",Stat.MIN,112,true),Column("PTS",Stat.PTS,112,true),Column("REB",Stat.REB,112,true),
    Column("AST",Stat.AST,112,true),Column(if(fr) "INT" else "STL",Stat.STL,112),Column(if(fr) "CTR" else "BLK",Stat.BLK,112))
private fun detailColumns(fr:Boolean)=listOf(Column(if(fr) "TIRS" else "FG",Stat.FG,112),Column("3PTS",Stat.THREE,112),Column(if(fr) "LF" else "FT",Stat.FT,112),
    Column(if(fr) "RO" else "OREB",Stat.OREB,66),Column(if(fr) "RD" else "DREB",Stat.DREB,66),Column(if(fr) "BP" else "TO",Stat.TO,66),
    Column(if(fr) "FP" else "PF",Stat.PF,66),Column("+/−",Stat.PM,80))

/** The nickname shown on the cards: « Celtics », « Trail Blazers ». */
internal fun nickname(name:String):String {
    val words=name.trim().split(' ')
    return if(words.size>2 && words[words.size-2].equals("Trail",true)) words.takeLast(2).joinToString(" ") else words.last()
}

/** Results of the night under the weather, and the split view of one game: list on the left, box score on the right. */
internal class NovaNightSection(private val a:NovaHomeActivity,private val page:NovaTodayPage) {
    private val u=a.ui
    private val night get()=a.night
    private val locale=a.resources.configuration.locales[0]
    private val fr=locale.language=="fr"
    private val amber=NovaDesign.accent
    private fun t(french:String,english:String)=a.words(french,english)

    val overview=u.frame()
    val detail=u.frame()
    var open=false
        private set
    var overviewRow=listOf<View>()
        private set
    private var selected:String?=null
    private var shownGame:String?=null
    private var suppressed:String?=null
    private var restoring=false
    private var pending:Runnable?=null
    private var built:Any?=null
    private var listBuilt:Any?=null
    private var panelBuilt:Any?=null
    private var strip:HorizontalScrollView?=null
    private val waiting=mutableListOf<()->Boolean>()

    private var team=0
    private var mode="main"
    private var sort:String?=null
    private val listPanel=u.frame()
    private val rows=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL;clipChildren=false;clipToPadding=false}
    private val listTitle=u.label("",20,NovaDesign.muted)
    private val panel=u.frame()
    private val holder=FrameLayout(a)
    private val wrapper=FrameLayout(a)
    /** The panel is cut at the edge of its holder while it slides out from behind the results, and is let out while it is carried from a game. */
    private fun clipPanel(on:Boolean) {holder.clipChildren=on;wrapper.clipChildren=on}
    private var players:ScrollView?=null
    private var tableOf:Any?=null
    private var panelRows=listOf<List<View>>()

    init {
        listPanel.background=NovaGlass.drawable(u,GlassVariant.STANDARD,22,a.fx.level)
        u.place(detail,listPanel,56,6,580,934)
        u.place(listPanel,u.label(t("Résultats de la nuit","Last night’s results"),30,NovaDesign.pearl,"sans-serif-medium"),28,16,530,44)
        u.place(listPanel,listTitle,28,62,530,28)
        val list=ScrollView(a).apply {isFocusable=false;isVerticalScrollBarEnabled=false;clipToPadding=false
            setPadding(u.px(12),u.px(8),u.px(12),u.px(8));addView(rows)}
        u.place(listPanel,FrameLayout(a).apply {addView(list,-1,-1)},8,100,564,822)
        // The holder starts at the right edge of the list: the panel comes out from behind the results. A plain
        // frame clips its child, here to the bounds of the holder: NOVA frames do not.
        u.place(detail,wrapper.apply {addView(holder,-1,-1)},640,0,1224,946)
        panel.background=NovaGlass.drawable(u,GlassVariant.STANDARD,22,a.fx.level)
        u.place(holder,panel,16,6,1196,934)
        detail.visibility=View.GONE
    }

    private fun games()=night.board.games
    private fun game(id:String?)=games().firstOrNull {it.id==id}
    private fun clock(time:Long)=DateTimeFormatter.ofPattern("HH:mm",locale).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(time))
    private fun hour(time:Instant)=DateTimeFormatter.ofPattern("HH:mm",locale).withZone(ZoneId.systemDefault()).format(time)
    private fun status(g:NbaGame):String {
        val o=night.options
        val base=gameText(g,o,ZoneId.systemDefault(),fr)
        val overtime=(g.period ?: 0)-4
        return when {
            g.state==GameState.FINAL && scoreVisible(g,o) && overtime>0->base.status.substringBefore(" ·")+t(" · PROL."," · OT")+(if(overtime>1) " ×$overtime" else "")
            g.state==GameState.LIVE && base.clock.isNotEmpty()->base.status+" · "+base.clock.replace("  ·  "," ")
            g.state==GameState.UPCOMING->base.status+" · "+hour(g.start)
            else->base.status
        }
    }
    private fun score(g:NbaGame,home:Boolean):String = if(!scoreVisible(g,night.options)) "" else (if(home) g.homeScore else g.awayScore)?.toString() ?: "—"
    private fun winner(g:NbaGame):Boolean? {
        if(g.state!=GameState.FINAL || !scoreVisible(g,night.options)) return null
        val away=g.awayScore ?: return null;val home=g.homeScore ?: return null
        return if(away==home) null else home>away
    }
    private fun tint(team:NbaTeam):Int {
        val ink=runCatching {Color.parseColor("#"+team.color)}.getOrDefault(NovaDesign.navPill)
        // Team colours are only accents: drawn toward a readable middle tone.
        fun mix(c:Int,to:Int)=(c*2+to)/3
        return Color.rgb(mix(Color.red(ink),150),mix(Color.green(ink),165),mix(Color.blue(ink),190))
    }
    private fun crest(box:FrameLayout,team:NbaTeam,x:Int,y:Int,size:Int) {
        val holder=u.frame()
        val ink=runCatching {Color.parseColor("#"+team.color)}.getOrDefault(NovaDesign.slate)
        val text=u.label(team.abbr,size*2/5,NovaDesign.pearl,"sans-serif-condensed-medium").apply {
            gravity=Gravity.CENTER;background=u.shape(Color.rgb(26+Color.red(ink)/5,31+Color.green(ink)/5,40+Color.blue(ink)/5),size/2,0x65798899)}
        u.place(holder,text,0,0,size,size)
        u.place(box,holder,x,y,size,size)
        val url=team.logo ?: return
        // A mark asked for while the page is not entered yet is asked again at the next update.
        fun request():Boolean {
            if(!night.active) return false
            night.logo(url,u.px(size)) {bitmap->
                if(text.visibility!=View.GONE) {text.visibility=View.GONE
                    u.place(holder,ImageView(a).apply {scaleType=ImageView.ScaleType.FIT_CENTER;setImageBitmap(bitmap)},0,0,size,size)}
            }
            return true
        }
        if(!request()) waiting+=::request
    }

    // Overview

    fun update() {
        if(waiting.isNotEmpty() && night.active) {val again=waiting.toList();waiting.clear();again.forEach {if(!it()) waiting+=it}}
        val board=night.board
        val consent=a.demo || night.consent
        val kind=when {
            !consent->"off"
            board.games.isNotEmpty()->"games"
            board.loading->"loading"
            board.failed || board.saved==0L && !night.connected()->"failed"
            board.saved==0L->"loading"
            else->"empty"
        }
        val freshness=when {
            a.demo->t("Démonstration","Demo")
            !consent->""
            board.saved==0L->"ESPN"
            !night.connected()->t("Hors ligne · données de ","Offline · data from ")+clock(board.saved)
            board.failed->t("Actualisation impossible · données de ","Refresh failed · data from ")+clock(board.saved)
            else->"ESPN · "+t("mis à jour ","updated ")+clock(board.saved)
        }+(if(night.options.protect) t(" · Anti-spoiler activé"," · Spoiler protection on") else "")
        val title=(if(night.earlier>0) t("Nuit précédente · ","Previous night · ") else "")+nightTitle(board.session,fr)
        val next=listOf(kind,title,freshness,board.games,night.options,night.earlier)
        if(next!=built) {
            built=next
            val focused=overview.findFocus()?.tag as? String
            val scrolled=strip?.scrollX ?: 0
            restoring=true
            overview.removeAllViews();strip=null
            u.place(overview,u.label(t("NBA · LES RÉSULTATS DE LA NUIT","NBA · LAST NIGHT’S RESULTS"),22,amber,"sans-serif-medium").apply {letterSpacing=.08f},76,6,640,34)
            u.place(overview,u.label(title,24,NovaDesign.pearl).apply {tag="night:title"},720,6,620,34)
            u.place(overview,u.label(freshness,19,NovaDesign.muted).apply {gravity=Gravity.END or Gravity.CENTER_VERTICAL;tag="night:source"},1344,8,500,30)
            overviewRow=when(kind) {
                "games"->cards(board.games)
                "off"->note(t("Activez ESPN pour voir les résultats de la nuit.","Enable ESPN to see last night’s results."),
                    "night:enable",t("Activer ESPN","Enable ESPN")) {night.consentMenu()}
                "loading"->note(t("Chargement des résultats…","Loading results…"),"night:options",t("Options","Options")) {night.consentOrRefresh()}
                "failed"->note(t("Résultats indisponibles pour le moment.","Results are unavailable right now."),"night:retry",t("Réessayer","Try again")) {night.changed()}
                else->if(night.earlier==0) note(t("Aucun match NBA cette nuit.","No NBA game this night."),"night:earlier",t("Nuit précédente","Previous night")) {night.showEarlier(true)}
                    else note(t("Aucun match la nuit précédente non plus.","No game the night before either."),"night:latest",t("Dernière nuit","Latest night")) {night.showEarlier(false)}
            }
            strip?.let {view->view.post {view.scrollTo(scrolled,0)}}
            if(focused!=null && !open && a.todayView===page) {
                page.link()
                u.focus(focused,overviewRow.firstOrNull() ?: page.entry())
            }
            restoring=false
        }
        if(open) {
            if(game(selected)==null) close(true) else {
                listTitle.text=title
                list();render()
                // After NOVA was in the background, the open game is asked for again.
                if(pending==null && night.active && night.box.id!=selected) game(selected)?.let(night::select)
            }
        }
    }

    private fun note(text:String,key:String,label:String,click:()->Unit):List<View> {
        val box=u.frame().apply {background=NovaGlass.drawable(u,GlassVariant.STANDARD,20,a.fx.level)}
        u.place(overview,box,76,48,1768,180)
        u.place(box,u.label(text,28,NovaDesign.pearl,"sans-serif-light"),40,22,1680,48)
        val button=u.button(label,key,lift=false,click=click)
        u.place(box,button,40,94,320,60)
        return listOf(button)
    }

    private fun cards(list:List<NbaGame>):List<View> {
        val row=LinearLayout(a).apply {clipChildren=false;clipToPadding=false;setPadding(u.px(12),u.px(4),u.px(12),u.px(4))}
        val margin=u.px(12)
        val scroll=object:HorizontalScrollView(a) {
            override fun computeScrollDeltaToGetChildRectOnScreen(rect:Rect)=
                super.computeScrollDeltaToGetChildRectOnScreen(Rect(rect.left-margin,rect.top,rect.right+margin,rect.bottom))
        }.apply {isFocusable=false;isHorizontalScrollBarEnabled=false;addView(row)}
        strip=scroll
        u.place(overview,FrameLayout(a).apply {addView(scroll,-1,-1)},64,44,1792,196)
        val cards=list.map {g->
            val box=u.frame().apply {background=NovaGlass.drawable(u,GlassVariant.STANDARD,18,a.fx.level)}
            u.interactive(box,"today:game:"+g.id,18,selected={cardFocused(g.id)},lift=false) {suppressed=null;openDetail(g.id)}
            val focus=box.onFocusChangeListener
            box.setOnFocusChangeListener {v,on->
                focus.onFocusChange(v,on)
                if(!on) {if(suppressed==g.id) suppressed=null;if(!open) cancelPending()}
            }
            row.addView(box,LinearLayout.LayoutParams(u.px(332),u.px(186)).apply {rightMargin=u.px(18)})
            u.place(box,u.label(status(g),17,if(g.state==GameState.LIVE) liveInk else amber,"sans-serif-medium"),18,10,300,28)
            val home=winner(g)
            for((i,side) in listOf(g.away,g.home).withIndex()) {
                val y=46+i*64
                val won=home!=null && home==(i==1)
                val lost=home!=null && !won
                if(won) u.place(box,View(a).apply {background=u.shape(tint(side),2)},6,y+8,4,40)
                crest(box,side,18,y+4,48)
                u.place(box,u.label(nickname(side.name),23,if(lost) NovaDesign.muted else NovaDesign.pearl,if(won) "sans-serif-medium" else "sans-serif"),76,y,152,56)
                u.place(box,u.label(score(g,i==1),42,if(lost) NovaDesign.muted else NovaDesign.pearl,"sans-serif-condensed-medium").apply {
                    gravity=Gravity.END or Gravity.CENTER_VERTICAL;fontFeatureSettings="tnum"},226,y,90,56)
            }
            box.contentDescription=describe(g)
            box as View
        }.toMutableList()
        if(night.earlier>0) {
            val back=u.button(t("Dernière nuit","Latest night"),"night:latest",lift=false) {night.showEarlier(false)}
            row.addView(back,LinearLayout.LayoutParams(u.px(240),u.px(186)));cards+=back
        }
        return cards
    }
    private fun describe(g:NbaGame)=listOf(g.away.name,score(g,false),g.home.name,score(g,true),status(g)).filter {it.isNotEmpty()}.joinToString(", ")

    private fun cancelPending() {pending?.let {detail.removeCallbacks(it);overview.removeCallbacks(it)};pending=null}
    private fun later(view:View,action:()->Unit) {
        cancelPending()
        val task=Runnable {pending=null;action()}
        pending=task;view.postDelayed(task,statsDelayMs)
    }
    private fun cardFocused(id:String) {
        if(restoring || open) return
        selected=id
        if(suppressed==id) return
        later(overview) {if(!open && overview.findFocus()?.tag=="today:game:"+id) openDetail(id)}
    }

    // Split view

    fun openDetail(id:String) {
        if(open || game(id)==null) return
        cancelPending()
        open=true;selected=id;shownGame=id;team=0;listBuilt=null;panelBuilt=null
        listTitle.text=(overview.findViewWithTag<TextView>("night:title"))?.text
        detail.animate().cancel();panel.animate().cancel()
        detail.visibility=View.VISIBLE;detail.alpha=1f;detail.descendantFocusability=ViewGroup.FOCUS_AFTER_DESCENDANTS
        list()
        restoring=true
        rows.findViewWithTag<View>("today:row:"+id)?.requestFocus()
        restoring=false
        page.dim(true)
        game(id)?.let(night::select)
        render()
        page.link()
        if(u.motion && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            // The statistics grow out of the game that was chosen; without that card, or before the panel has a size, they slide in as before.
            // From the row of the results that has the focus, which is next to the panel; from the card of the overview before the rows have a size.
            fun source()=listRow(id)?.takeIf {it.width>0} ?: overview.findViewWithTag<View>("today:game:"+id)
            val card=source()
            fun slide() {
                clipPanel(true);panel.translationX=-u.px(revealTravel).toFloat();panel.translationY=0f;panel.scaleX=1f;panel.scaleY=1f;panel.alpha=0f
                panel.animate().translationX(0f).alpha(1f).setDuration(revealMs).setInterpolator(NovaDesign.ease).start()
            }
            if(card!=null && panel.width==0) {
                // First opening: the panel has no size before its first layout, so the carry starts there.
                clipPanel(false);panel.alpha=0f
                panel.addOnLayoutChangeListener(object:View.OnLayoutChangeListener {
                    override fun onLayoutChange(v:View,l:Int,t:Int,r:Int,b:Int,ol:Int,ot:Int,or:Int,ob:Int) {
                        if(r-l<=0) return
                        v.removeOnLayoutChangeListener(this)
                        if(open && !a.fx.motion.carryIn(panel,"nba:detail",source() ?: card) {clipPanel(true)}) slide()
                    }
                })
            } else if(card!=null) {clipPanel(false);if(!a.fx.motion.carryIn(panel,"nba:detail",card) {clipPanel(true)}) slide()} else slide()
            listPanel.alpha=0f;listPanel.animate().alpha(1f).setDuration(closeMs).start()
        } else {a.fx.motion.cancel(panel);panel.translationX=0f;panel.translationY=0f;panel.scaleX=1f;panel.scaleY=1f;panel.alpha=1f;listPanel.alpha=1f}
    }

    /** Back to the overview. The game just closed does not reopen by itself when the focus returns to its card. */
    fun close(animate:Boolean,focus:Boolean=true) {
        cancelPending()
        if(!open) {detail.animate().cancel();panel.animate().cancel();detail.visibility=View.GONE;return}
        open=false;night.release()
        val id=selected
        suppressed=id
        page.dim(false)
        if(focus) {
            restoring=true
            page.link()
            u.focus("today:game:"+id,overviewRow.firstOrNull() ?: page.entry())
            restoring=false
        }
        detail.descendantFocusability=ViewGroup.FOCUS_BLOCK_DESCENDANTS
        detail.animate().cancel();panel.animate().cancel()
        if(animate && u.motion && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            val back=a.fx.motion.reverse(panel,"nba:detail",MotionRole.SHARED,end={clipPanel(true)})
            if(!back) {clipPanel(true);panel.animate().translationX(-u.px(revealTravel).toFloat()).alpha(0f).setDuration(closeMs).setInterpolator(NovaDesign.ease).start()}
            detail.animate().alpha(0f).setDuration(if(back) MotionRole.SHARED.standard else closeMs).withEndAction {if(!open) detail.visibility=View.GONE}.start()
        } else {a.fx.motion.cancel(panel);detail.visibility=View.GONE}
    }
    fun leave() {close(false,focus=false);suppressed=null;strip?.scrollTo(0,0)}
    fun enter() {built=null}

    private fun listRow(id:String?)=rows.findViewWithTag<View>("today:row:"+id)
    fun focusTarget():View?=listRow(selected)

    private fun list() {
        val list=games()
        val next=listOf(list,night.options)
        if(next!=listBuilt) {
            listBuilt=next
            val focused=rows.findFocus()?.tag as? String
            val before=restoring;restoring=true
            rows.removeAllViews()
            val built=list.map {g->
                val box=u.frame()
                u.interactive(box,"today:row:"+g.id,16,selected={rowFocused(g.id)},lift=false) {enterPanel()}
                rows.addView(box,LinearLayout.LayoutParams(u.px(540),u.px(104)).apply {bottomMargin=u.px(10)})
                val home=winner(g)
                for((i,side) in listOf(g.away,g.home).withIndex()) {
                    val y=12+i*42
                    val lost=home!=null && home!=(i==1)
                    crest(box,side,16,y+1,36)
                    u.place(box,u.label(nickname(side.name),23,if(lost) NovaDesign.muted else NovaDesign.pearl,if(home!=null && !lost) "sans-serif-medium" else "sans-serif"),64,y,216,38)
                    u.place(box,u.label(score(g,i==1),30,if(lost) NovaDesign.muted else NovaDesign.pearl,"sans-serif-condensed-medium").apply {
                        gravity=Gravity.END or Gravity.CENTER_VERTICAL;fontFeatureSettings="tnum"},282,y,78,38)
                }
                u.place(box,u.label(status(g).replace(" · ","\n"),16,if(g.state==GameState.LIVE) liveInk else NovaDesign.muted,lines=3).apply {gravity=Gravity.CENTER},376,12,150,80)
                box.contentDescription=describe(g)
                box as View
            }
            u.linkRows(built.map {listOf(it)})
            built.forEachIndexed {i,v->
                v.setOnKeyListener {_,code,event->listKey(i,code,event)}
                v.nextFocusRightId=v.id
            }
            if(focused!=null) rows.findViewWithTag<View>(focused)?.requestFocus()
            restoring=before
        }
        mark()
    }
    private fun mark() {
        for(i in 0 until rows.childCount) {
            val row=rows.getChildAt(i)
            val chosen=row.tag=="today:row:"+selected
            row.isSelected=chosen
            row.background=u.shape(if(chosen) chosenRow else 0x66101824,16)
        }
    }
    private fun listKey(index:Int,code:Int,event:KeyEvent):Boolean {
        val down=event.action==KeyEvent.ACTION_DOWN
        return when {
            code==KeyEvent.KEYCODE_DPAD_RIGHT->{if(down) enterPanel();true}
            code==KeyEvent.KEYCODE_DPAD_LEFT->true
            // Up from the first result leaves the split view for the weather: the list is never a trap.
            code==KeyEvent.KEYCODE_DPAD_UP && index==0->{if(down && event.repeatCount==0) {close(true,focus=false);page.focusAboveResults()};true}
            else->false
        }
    }
    private fun rowFocused(id:String) {
        if(restoring || !open) return
        if(id==selected && shownGame==id) {cancelPending();return}
        selected=id;mark()
        later(detail) {show(id)}
    }
    private fun show(id:String) {
        val g=game(id) ?: return
        val changed=shownGame!=id
        shownGame=id;team=0;panelBuilt=null
        night.select(g)
        render()
        if(changed && u.motion && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            // The two panels stay: only the content of the box score fades over.
            for(i in 0 until panel.childCount) panel.getChildAt(i).apply {alpha=.2f;animate().alpha(1f).setDuration(closeMs).start()}
        }
    }
    private fun flush() {if(pending!=null) {cancelPending();selected?.let(::show)}}
    private fun enterPanel() {
        flush()
        val target=panel.findViewWithTag<View>("today:panel:team:$team") ?: panelRows.firstOrNull()?.firstOrNull()
        target?.requestFocus()
    }
    fun boxChanged() {if(open) render()}
    fun boxAllowed() {if(open) game(shownGame)?.let {panelBuilt=null;night.select(it);render()}}

    private fun render() {
        val g=game(shownGame) ?: return
        val state=night.box.takeIf {it.id==g.id} ?: BoxState(g.id,loading=true)
        val box=state.box
        val consent=a.demo || night.boxConsent
        val visible=scoreVisible(g,night.options) || !hasStatistics(g)
        val freshness=when {
            box==null->""
            a.demo->t("Démonstration · joueurs et chiffres fictifs","Demo · fictional players and figures")
            state.failed->t("Actualisation impossible · statistiques ESPN de ","Refresh failed · ESPN statistics from ")+clock(state.saved)
            !night.connected()->t("Hors ligne · statistiques ESPN de ","Offline · ESPN statistics from ")+clock(state.saved)
            else->t("Statistiques ESPN · mises à jour ","ESPN statistics · updated ")+clock(state.saved)
        }
        val next=listOf(g,box,state.loading,state.failed,freshness,team,mode,sort,consent,visible)
        if(next==panelBuilt) return
        panelBuilt=next
        val focused=panel.findFocus()?.tag as? String
        // A refresh keeps the reading position; another game, team, column set or order starts at the top.
        val table=listOf(g.id,team,mode,sort)
        val scrolled=if(table==tableOf) players?.scrollY ?: 0 else 0
        if(players!=null || box!=null) tableOf=table
        val before=restoring;restoring=true
        // A focused control is about to go: the list row holds the focus while the panel is rebuilt.
        if(focused!=null) listRow(selected)?.requestFocus()
        panel.removeAllViews();players=null;panelRows=emptyList()
        header(g,box.takeIf {visible && consent})
        when {
            !hasStatistics(g)->message(when(g.state) {
                GameState.POSTPONED->t("Match reporté : aucune statistique.","Postponed game: no statistics.")
                GameState.CANCELLED->t("Match annulé : aucune statistique.","Cancelled game: no statistics.")
                else->t("Les statistiques apparaîtront après le début du match.","Statistics appear after the game starts.")
            })
            !visible->message(t("Vos réglages NBA masquent les scores et les statistiques de ce match.","Your NBA settings hide the scores and statistics of this game."))
            !consent->message(t("Les statistiques détaillées demandent votre accord.","Detailed statistics need your consent."),
                "today:panel:consent",t("Activer les statistiques","Enable statistics")) {night.boxConsentMenu()}
            box==null && state.loading->placeholder()
            box==null->message(t("Statistiques indisponibles pour le moment.","Statistics are unavailable right now."),
                "today:panel:retry",t("Réessayer","Try again")) {panelBuilt=null;night.select(g)}
            else->statistics(box)
        }
        if(freshness.isNotEmpty()) u.place(panel,u.label(freshness,17,NovaDesign.muted).apply {tag="today:panel:source"},40,900,1110,26)
        link()
        players?.let {view->if(scrolled>0) view.post {view.scrollTo(0,scrolled)}}
        if(focused!=null) (panel.findViewWithTag<View>(focused) ?: panel.findViewWithTag<View>("today:panel:team:$team") ?: panelRows.firstOrNull()?.firstOrNull())?.requestFocus()
        restoring=before
    }
    private fun link() {
        u.linkRows(panelRows)
        val back=listRow(selected) ?: return
        for(row in panelRows) row.firstOrNull()?.nextFocusLeftId=back.id
    }

    private fun header(g:NbaGame,box:BoxScore?) {
        for((i,side) in listOf(g.away,g.home).withIndex()) {
            val left=i==0
            crest(panel,side,if(left) 36 else 1076,26,84)
            u.place(panel,u.label(nickname(side.name),32,NovaDesign.pearl,"sans-serif-medium").apply {gravity=(if(left) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
                tag="today:panel:name:$i"},if(left) 136 else 840,38,220,44)
            u.place(panel,u.label(if(left) t("Visiteurs","Away") else t("Domicile","Home"),18,NovaDesign.muted).apply {gravity=(if(left) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL},
                if(left) 136 else 840,82,220,26)
        }
        val shown=scoreVisible(g,night.options)
        val total=if(shown) (g.awayScore?.toString() ?: "—")+" – "+(g.homeScore?.toString() ?: "—") else "—"
        u.place(panel,u.label(total,68,NovaDesign.pearl,"sans-serif-condensed-medium").apply {gravity=Gravity.CENTER;fontFeatureSettings="tnum";tag="today:panel:score"},366,18,464,86)
        u.place(panel,u.label(status(g),19,if(g.state==GameState.LIVE) liveInk else amber,"sans-serif-medium").apply {gravity=Gravity.CENTER},366,106,464,30)
        if(box==null) return
        val count=maxOf(box.away.periods.size,box.home.periods.size)
        if(count==0) return
        val width=minOf(68,720/(count+1))
        val start=598-(110+width*count+84)/2
        fun cell(value:String,x:Int,y:Int,w:Int,color:Int=NovaDesign.pearl,face:String="sans-serif") =
            u.place(panel,u.label(value,20,color,face).apply {gravity=Gravity.CENTER;fontFeatureSettings="tnum"},x,y,w,28)
        for(i in 0 until count) cell(if(i<4) "Q"+(i+1) else t("PR","OT")+(i-3),start+110+i*width,150,width,NovaDesign.muted)
        cell("T",start+110+count*width,150,84,NovaDesign.muted)
        for((row,side) in listOf(box.away,box.home).withIndex()) {
            val y=180+row*30
            cell(side.team.abbr,start,y,110,NovaDesign.pearl,"sans-serif-medium")
            for(i in 0 until count) cell(side.periods.getOrNull(i)?.toString() ?: "—",start+110+i*width,y,width)
            cell(side.score?.toString() ?: "—",start+110+count*width,y,84,NovaDesign.pearl,"sans-serif-medium")
        }
    }
    private fun message(text:String,key:String?=null,label:String="",click:()->Unit={}) {
        u.place(panel,u.label(text,28,NovaDesign.muted,lines=3).apply {gravity=Gravity.CENTER;tag="today:panel:message"},120,370,956,130)
        if(key!=null) {
            val button=u.button(label,key,primary=false,lift=false,click=click)
            u.place(panel,button,418,530,360,62);panelRows=listOf(listOf(button))
        }
    }
    /** Same shape as the table to come, so that nothing jumps when the figures arrive. */
    private fun placeholder() {
        u.place(panel,u.label(t("Chargement des statistiques…","Loading statistics…"),22,NovaDesign.muted).apply {tag="today:panel:loading"},40,340,700,34)
        for(i in 0..9) {
            u.place(panel,View(a).apply {background=u.shape(0x332b3a52,8)},40,394+i*48,420,26)
            u.place(panel,View(a).apply {background=u.shape(0x222b3a52,8)},492,394+i*48,664,26)
        }
    }
    private fun toggle(label:String,key:String,on:Boolean,x:Int,w:Int,click:()->Unit):View {
        val button=u.button(label,key,lift=false,click=click)
        button.isSelected=on
        button.setTextColor(if(on) Color.WHITE else NovaDesign.navInk)
        button.background=u.shape(if(on) NovaDesign.navPill else NovaDesign.navResting,14)
        button.maxLines=1
        u.place(panel,button,x,254,w,56)
        return button
    }
    /** A mark of the team colour inside its selector; it follows the button when the button is raised. */
    private fun accent(button:View,team:NbaTeam) {
        val layers=LayerDrawable(arrayOf(button.background,u.shape(tint(team),3)))
        layers.setLayerSize(1,u.px(6),u.px(26));layers.setLayerGravity(1,Gravity.START or Gravity.CENTER_VERTICAL);layers.setLayerInsetStart(1,u.px(16))
        button.background=layers
    }
    private fun statistics(box:BoxScore) {
        val sides=listOf(box.away,box.home)
        val controls=sides.mapIndexed {i,side->toggle(nickname(side.team.name),"today:panel:team:$i",team==i && mode!="team",36+i*246,234) {
            team=i;if(mode=="team") mode="main";render()}.also {accent(it,side.team)}}+
            listOf(Triple("main",t("Essentiel","Key"),600),Triple("detail",t("Détail","Detail"),786),Triple("team",t("Équipes","Teams"),972)).map {(id,label,x)->
                toggle(label,"today:panel:mode:$id",mode==id,x,174) {mode=id;render()}}
        panelRows=listOf(controls)
        if(mode=="team") {comparison(box);return}
        val side=sides[team]
        if(side.players.isEmpty()) {
            u.place(panel,u.label(t("ESPN ne publie pas encore les statistiques de ces joueurs.","ESPN has not published these player statistics yet."),26,NovaDesign.muted,lines=3)
                .apply {gravity=Gravity.CENTER;tag="today:panel:message"},120,420,956,130)
            return
        }
        val columns=if(mode=="main") mainColumns(fr) else detailColumns(fr)
        val nameWidth=1124-columns.sumOf {it.width}
        val active=sort?.takeIf {key->mode=="main" && columns.any {it.key==key && it.sortable}}
        u.place(panel,u.label(t("Joueur","Player")+(active?.let {key->t(" · tri "," · sorted by ")+columns.first {it.key==key}.label} ?: ""),19,NovaDesign.muted).apply {tag="today:panel:heading"},
            52,322,nameWidth,40)
        val headings=mutableListOf<View>()
        var x=36+nameWidth
        for(column in columns) {
            if(column.sortable) {
                val on=active==column.key
                val cell=u.button(column.label+if(on) " ▼" else "","today:panel:sort:"+column.label,lift=false) {sort=if(sort==column.key) null else column.key;render()}
                cell.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u.px(19).toFloat())
                cell.setTextColor(if(on) amber else NovaDesign.muted);cell.background=u.shape(if(on) chosenRow else Color.TRANSPARENT,10)
                u.place(panel,cell,x+4,322,column.width-8,40);headings+=cell
            } else u.place(panel,u.label(column.label,19,NovaDesign.muted,"sans-serif-medium").apply {gravity=Gravity.CENTER},x,322,column.width,40)
            x+=column.width
        }
        if(headings.isNotEmpty()) panelRows=panelRows+listOf(headings)
        val table=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL;clipChildren=false;clipToPadding=false}
        val scroll=ScrollView(a).apply {isFocusable=false;isVerticalScrollBarEnabled=false;clipToPadding=false;setPadding(u.px(8),u.px(4),u.px(8),u.px(4));addView(table)}
        players=scroll
        u.place(panel,FrameLayout(a).apply {addView(scroll,-1,-1)},28,368,1140,524)
        var group=""
        val lines=mutableListOf<List<View>>()
        for(p in sortedPlayers(side.players,active)) {
            val belongs=when {!p.played->t("N’ONT PAS JOUÉ","DID NOT PLAY");active!=null->"";p.starter->t("TITULAIRES","STARTERS");else->t("REMPLAÇANTS","BENCH")}
            if(belongs!=group) {
                group=belongs
                if(belongs.isNotEmpty()) table.addView(u.label(belongs,16,amber,"sans-serif-medium").apply {letterSpacing=.1f;setPadding(u.px(16),0,0,0)},LinearLayout.LayoutParams(-1,u.px(34)))
            }
            val line=u.frame().apply {background=u.shape(0x44101824,10)}
            u.interactive(line,"today:panel:player:"+p.id,10,lift=false) {}
            table.addView(line,LinearLayout.LayoutParams(u.px(1124),u.px(46)).apply {bottomMargin=u.px(4)})
            val name=listOfNotNull(p.jersey,p.name).joinToString("  ")
            u.place(line,u.label(name,23,if(p.played) NovaDesign.pearl else NovaDesign.muted),16,0,nameWidth-16,46)
            if(p.played) {
                var at=nameWidth
                for(column in columns) {
                    u.place(line,u.label(p.stats[column.key] ?: "—",23,NovaDesign.pearl,if(column.key==(active ?: Stat.PTS)) "sans-serif-medium" else "sans-serif").apply {
                        gravity=Gravity.CENTER;fontFeatureSettings="tnum"},at,0,column.width,46)
                    at+=column.width
                }
            } else u.place(line,u.label(t("N’a pas joué","Did not play"),20,NovaDesign.muted).apply {gravity=Gravity.CENTER},nameWidth,0,1124-nameWidth,46)
            line.contentDescription=name+", "+if(p.played) columns.joinToString(", ") {it.label+" "+(p.stats[it.key] ?: "—")} else t("N’a pas joué","Did not play")
            lines+=listOf(line)
        }
        panelRows=panelRows+lines
    }
    /** Team totals side by side, with a restrained bar. A line is shown only when both figures were published. */
    private fun comparison(box:BoxScore) {
        val lines=listOf(t("Tirs %","Field goal %") to listOf("fieldGoalPct"),t("3 points %","Three point %") to listOf("threePointFieldGoalPct"),
            t("Lancers francs %","Free throw %") to listOf("freeThrowPct"),t("Rebonds","Rebounds") to listOf("totalRebounds",Stat.REB),
            t("Passes décisives","Assists") to listOf(Stat.AST),t("Interceptions","Steals") to listOf(Stat.STL),t("Contres","Blocks") to listOf(Stat.BLK),
            t("Balles perdues","Turnovers") to listOf("totalTurnovers",Stat.TO))
        var y=340
        for((label,keys) in lines) {
            fun value(side:TeamBox)=keys.firstNotNullOfOrNull {side.totals[it]}
            val away=value(box.away) ?: continue;val home=value(box.home) ?: continue
            val top=maxOf(statNumber(away) ?: 0.0,statNumber(home) ?: 0.0)
            u.place(panel,u.label(label,22,NovaDesign.muted).apply {gravity=Gravity.CENTER},448,y,300,44)
            for((i,pair) in listOf(box.away.team to away,box.home.team to home).withIndex()) {
                val (side,figure)=pair
                u.place(panel,u.label(figure,28,NovaDesign.pearl,"sans-serif-medium").apply {gravity=(if(i==0) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL;fontFeatureSettings="tnum"},
                    if(i==0) 322 else 764,y,110,44)
                val length=if(top>0) (260*((statNumber(figure) ?: 0.0)/top)).toInt() else 0
                if(length>0) u.place(panel,View(a).apply {background=u.shape(tint(side),5)},if(i==0) 306-length else 890,y+17,length,10)
            }
            y+=62
        }
        if(y==340) u.place(panel,u.label(t("ESPN ne publie pas de statistiques d’équipe pour ce match.","ESPN publishes no team statistics for this game."),26,NovaDesign.muted,lines=3)
            .apply {gravity=Gravity.CENTER;tag="today:panel:message"},120,420,956,130)
    }
}
