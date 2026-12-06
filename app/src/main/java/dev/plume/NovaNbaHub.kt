package dev.plume

import android.app.Dialog
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.net.Uri
import android.view.KeyEvent
import android.view.ViewConfiguration
import android.view.Gravity
import android.view.View
import android.widget.*
import java.time.*
import java.time.format.DateTimeFormatter
import org.json.JSONArray

internal class NovaNbaHub(private val a: NovaHomeActivity):NovaSectionPage {
    private val u=a.ui
    private val n=a.nba
    private val locale=a.resources.configuration.locales[0]
    private val fr=locale.language=="fr"
    private val amber=NovaDesign.accent
    private val rows=mutableListOf<List<View>>()
    private val content=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL; clipChildren=false; clipToPadding=false }
    private val stamp=u.label("",21,NovaDesign.muted)
    private val widgets=linkedMapOf<String,MatchCard>()
    private var structure: List<Pair<String,GameState>>?=null
    private var emptyKey=""
    private var grid=listOf<List<View>>()
    private val crests=mutableListOf<Pair<View,()->Unit>>()
    private lateinit var scroll:ScrollView
    private lateinit var firstDate:View
    private fun t(fr: String,en: String)=a.words(fr,en)
    private fun format(pattern: String,time: Instant)=DateTimeFormatter.ofPattern(pattern,locale).withZone(n.zone).format(time)
    private fun btn(label: String,key: String,on: Boolean=false,click: ()->Unit)=u.button(label,key,lift=false,click=click).apply {
        setTextColor(if(on) amber else NovaDesign.pearl); background=u.shape(if(on) 0xff363336.toInt() else 0xff182029.toInt(),10,if(on) 0xff776451.toInt() else 0x33465462)
    }
    private var heldView:View?=null
    private var heldKey=KeyEvent.KEYCODE_UNKNOWN
    private val holdTimeout get()=ViewConfiguration.getLongPressTimeout().toLong()
    private val longPress=Runnable {
        val view=heldView
        cancelPress()
        if(view!=null && view.isAttachedToWindow && a.nbaView===this) view.performLongClick()
    }
    fun cancelPress(){
        heldView?.removeCallbacks(longPress)
        heldView=null;heldKey=KeyEvent.KEYCODE_UNKNOWN
    }
    private fun matchKey(view:View,key:Int,event:KeyEvent):Boolean {
        if(key!=KeyEvent.KEYCODE_DPAD_CENTER && key!=KeyEvent.KEYCODE_ENTER && key!=KeyEvent.KEYCODE_NUMPAD_ENTER) return false
        if(event.isCanceled){cancelPress();return true}
        when(event.action){
            KeyEvent.ACTION_DOWN->if(event.repeatCount==0){
                cancelPress();heldView=view;heldKey=key
                view.postDelayed(longPress,holdTimeout)
            } else if(heldView===view && key==heldKey && event.isLongPress) longPress.run()
            KeyEvent.ACTION_UP->if(heldView===view && key==heldKey){
                cancelPress()
                if(event.eventTime-event.downTime>=holdTimeout) view.performLongClick() else view.performClick()
            }
        }
        return true
    }
    fun show() {
        u.setBackgroundColor(NovaDesign.obsidian)
        u.place(u,View(a).apply { background=u.fade(0xff28303a.toInt(),0xff131a25.toInt(),NovaDesign.obsidian) },0,0,1920,440)
        u.place(u,object: View(a) {
            private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=0x285e7585; style=Paint.Style.STROKE; strokeWidth=2.8f }
            override fun onDraw(canvas: Canvas) {
                canvas.save();canvas.scale(width/NovaCourt.width,height/NovaCourt.height);NovaCourt.draw(canvas,pen);canvas.restore()
            }
        },1120,108,740,160)
        rows+=novaHeader(a)
        val eyebrow=u.label("NOVA  /  SPORTS",20,amber,"sans-serif-medium").apply { letterSpacing=.19f }
        u.place(u,eyebrow,76,130,500,34)
        u.place(u,u.label("NBA",73,NovaDesign.pearl,"sans-serif-medium"),73,162,450,94)
        val selected=u.label(n.day.format(DateTimeFormatter.ofPattern("EEEE d MMMM",locale)).replaceFirstChar { it.titlecase(locale) },33)
        u.place(u,selected,313,182,900,61)
        val settings=btn(t("Options NBA","NBA options"),"nba:options") { settings() }
        u.place(u,settings,1576,177,268,58); settings.contentDescription=settings.text
        val today=n.nowDay
        val start=if(n.day in today..today.plusDays(6)) today else n.day
        val dates=mutableListOf<View>()
        fun dateButton(x: Int,w: Int,label: String,key: String,on: Boolean=false,action: ()->Unit) {
            btn(label,key,on,action).also { u.place(u,it,x,276,w,58); dates+=it }
        }
        dateButton(76,70,"‹","nba:prev") { n.select(n.day.minusDays(1)) }
        for(i in 0..6) {
            val day=start.plusDays(i.toLong())
            val label=when(day) { today->t("Aujourd’hui","Today"); today.plusDays(1)->t("Demain","Tomorrow"); else->day.format(DateTimeFormatter.ofPattern("EEE d",locale)) }
            dateButton(158+i*195,183,label,"nba:date:"+i,n.day==day) { n.select(day) }
        }
        dates.first().contentDescription=t("Jour précédent","Previous day")
        dateButton(1526,70,"›","nba:next") { n.select(n.day.plusDays(1)) }
        dates.last().contentDescription=t("Jour suivant","Next day")
        dateButton(1608,236,t("Calendrier","Calendar"),"nba:calendar") {
            a.menu(t("Calendrier NBA","NBA calendar"),n.day.toString(),listOf(
                t("Aujourd’hui","Today") to { n.select(today) },t("Semaine précédente","Previous week") to { n.select(n.day.minusWeeks(1)) },
                t("Semaine suivante","Next week") to { n.select(n.day.plusWeeks(1)) },
                t("Choisir une date","Choose date") to { android.app.DatePickerDialog(a,{ _,y,m,d -> n.select(LocalDate.of(y,m+1,d)) },n.day.year,n.day.monthValue-1,n.day.dayOfMonth).show() }))
        }
        rows+=listOf(settings); rows+=dates
        val filters=listOf("all" to t("Tous","All"),"live" to t("En direct","Live"),"upcoming" to t("À venir","Upcoming"),
            "favorites" to t("Mes équipes","My teams"),"services" to t("Mes diffuseurs","My services"))
        val tabs=mutableListOf<View>()
        filters.forEachIndexed { i,(key,label) ->
            btn(label,"nba:filter:"+key,n.filter==key) { n.filter=key; a.draw() }.also { u.place(u,it,76+i*207,356,193,51); tabs+=it }
        }
        if(!a.demo && !n.guideEnabled) {
            val guide=btn(t("Activer le guide TV","Enable TV guide"),"nba:guide") { guideConsent() }
            u.place(u,guide,1195,356,355,51); tabs+=guide
        }
        val network=btn(if(!a.demo && n.consent) t("Actualiser","Refresh") else t("Activer ESPN","Enable ESPN"),"nba:network") {
            if(!a.demo && n.consent) n.manual() else networkConsent()
        }
        u.place(u,network,1598,356,246,51); tabs+=network; rows+=tabs
        u.place(u,stamp,76,421,1750,38)
        scroll=ScrollView(a).apply { isFocusable=false; isVerticalScrollBarEnabled=false; clipToPadding=false
            setPadding(u.px(18),u.px(12),u.px(18),u.px(23)); addView(content) }
        u.place(u,scroll,58,465,1804,582)
        update()
        firstDate=dates.firstOrNull { it.tag=="nba:date:"+java.time.temporal.ChronoUnit.DAYS.between(start,n.day) } ?: dates[1]
        u.focus(a.focusKey,firstDate)
    }
    override fun enter(tabs:List<View>) {
        rows[0]=tabs
        update()
        wantCrests()
        linkGames()
        if(a.focusKey?.startsWith("nav:")!=false) scroll.scrollTo(0,0)
        u.focus(a.focusKey,firstDate)
    }
    /** Down from the menu goes to the first game; the options above the games stay on the way back up. */
    private fun linkGames() {
        u.linkRows(rows+grid)
        grid.firstOrNull()?.firstOrNull()?.let { first->rows[0].forEach { it.nextFocusDownId=first.id } }
    }
    fun scrollToFirstGame() { scroll.scrollTo(0,0) }
    override fun leave()=cancelPress()
    override fun release()=cancelPress()
    fun update() {
        val board=n.board
        val games=board.games.filter { g -> when(n.filter) {
            "live"->g.state==GameState.LIVE; "upcoming"->g.state==GameState.UPCOMING
            "favorites"->g.home.id in n.favorites || g.away.id in n.favorites
            "services"->n.broadcasts(g).any { it.service.name in n.services }; else->true
        } }.sortedWith(compareBy<NbaGame> { group(it) }.thenBy { it.start })
        val source=when {
            a.demo -> t("Démonstration","Demo")
            board.failed -> t("ESPN indisponible","ESPN unavailable")
            !n.consent -> t("Accès ESPN désactivé","ESPN access off")
            board.loading -> t("Chargement ESPN…","Loading ESPN…")
            else -> "ESPN"
        }
        stamp.text=listOfNotNull(source,if(n.night) t("Nuit NBA · 08 h à 08 h","NBA night · 08:00 to 08:00") else n.zone.id,
            if(board.stale && board.saved>0) t("Données en cache","Cached data") else null,
            if(board.saved>0) t("Mis à jour ","Updated ")+format("d MMM HH:mm",Instant.ofEpochMilli(board.saved)) else null,
            if(games.isNotEmpty()) t("OK maintenu : détails","Hold OK for details") else null).joinToString("   ·   ")
        val ids=games.map { it.id to it.state }
        val empty=if(games.isEmpty()) when {
            board.loading -> t("Chargement du calendrier…","Loading schedule…")
            !a.demo && !n.consent && board.saved==0L -> t("Activez ESPN pour consulter le calendrier.","Enable ESPN to load the schedule.")
            board.failed || board.stale && board.saved==0L -> t("Calendrier indisponible","Schedule unavailable")
            else -> t("Aucun match pour cette sélection","No games for this selection")
        } else ""
        if(structure==ids && emptyKey==empty) {
            games.forEach { widgets[it.id]?.bind(it) }
            return
        }
        val focus=u.findFocus()?.tag as? String
        cancelPress();structure=ids; emptyKey=empty; widgets.clear(); content.removeAllViews();crests.clear()
        val grid=mutableListOf<List<View>>()
        if(games.isEmpty()) content.addView(u.label(empty,34,NovaDesign.muted),LinearLayout.LayoutParams(-1,u.px(115)))
        for((section,list) in games.groupBy(::group)) {
            val label=when(section) { 0->if(board.stale) t("Dernier pointage","Last known scores") else t("En direct","Live games"); 1->t("À venir","Upcoming"); 2->t("Matchs terminés","Completed games"); else->t("Autres rencontres","Other games") }
            content.addView(u.label(label,30,NovaDesign.pearl,"sans-serif-medium"),LinearLayout.LayoutParams(-1,u.px(55)))
            for(pair in list.chunked(2)) {
                val strip=LinearLayout(a).apply { clipChildren=false; clipToPadding=false }
                val line=pair.map { game ->
                    val card=MatchCard(game)
                    widgets[game.id]=card; strip.addView(card.box,LinearLayout.LayoutParams(u.px(866),u.px(card.height)).apply { rightMargin=u.px(32) })
                    card.box
                }
                grid+=line
                content.addView(strip,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=u.px(18) })
            }
        }
        this.grid=grid
        linkGames()
        if(focus?.startsWith("game:")==true) u.focus(focus,grid.firstOrNull()?.firstOrNull() ?: rows.last().first())
    }
    /**
     * Asks again for the marks still missing. A request made before the section was entered, or cancelled when it
     * was left, was dropped: the page is told each time it may ask.
     */
    fun wantCrests() { crests.filter { it.first.visibility!=View.GONE }.forEach { it.second() } }
    private fun group(g: NbaGame)=when(g.state) { GameState.LIVE->0; GameState.UPCOMING->1; GameState.FINAL->2; else->3 }
    private fun crest(team: NbaTeam,size: Int): FrameLayout {
        val box=u.frame()
        val ink=runCatching { Color.parseColor("#"+team.color) }.getOrDefault(NovaDesign.slate)
        val text=u.label(team.abbr,if(size<70) 22 else 38,NovaDesign.pearl,"sans-serif-condensed-medium").apply {
            gravity=Gravity.CENTER; background=u.shape(Color.rgb(26+Color.red(ink)/5,31+Color.green(ink)/5,40+Color.blue(ink)/5),size/2,0x65798899)
        }
        u.place(box,text,0,0,size,size)
        fun request() { n.logo(team.logo,u.px(size)) { bm ->
            if(a.nbaView===this && text.visibility!=View.GONE) { text.visibility=View.GONE
                val image=ImageView(a).apply { scaleType=ImageView.ScaleType.FIT_CENTER; setImageBitmap(bm) }; u.place(box,image,0,0,size,size) }
        } }
        crests+=text to { request() };request()
        return box
    }
    private inner class MatchCard(initial: NbaGame) {
        var game=initial
        val height=when(a.prefs.getString("layout","cinema")) { "compact"->219; "balanced"->237; else->258 }
        val box=u.roundedFrame(18).apply { background=NovaGlass.drawable(u,GlassVariant.STANDARD,18,a.fx.level); clipToOutline=true }
        val state=u.label("",19,amber,"sans-serif-medium")
        val value=u.label("",48,NovaDesign.pearl,"sans-serif-condensed-medium").apply { gravity=Gravity.CENTER; fontFeatureSettings="tnum" }
        val time=u.label("",20,NovaDesign.muted).apply { gravity=Gravity.CENTER }
        val action=u.label("",21,amber,"sans-serif-medium").apply { gravity=Gravity.END or Gravity.CENTER_VERTICAL }
        val network=u.label("",21,NovaDesign.muted)
        init {
            val mark=if(height<230) 75 else 90
            u.place(box,View(a).apply { background=u.fade(0xff293846.toInt(),0xff1b2632.toInt(),0xff17212c.toInt(),horizontal=true) },0,0,866,height)
            u.place(box,state,24,12,375,31)
            val arena=u.label(initial.venue.orEmpty(),18,NovaDesign.muted).apply { gravity=Gravity.END or Gravity.CENTER_VERTICAL }
            u.place(box,arena,397,12,444,31)
            for((team,x) in listOf(initial.away to 156,initial.home to 710)) {
                u.place(box,crest(team,mark),x-mark/2,47,mark,mark)
                u.place(box,u.label(team.name,23,NovaDesign.pearl,"sans-serif-medium",2).apply { gravity=Gravity.CENTER },x-147,47+mark,294,48)
            }
            u.place(box,value,289,55,288,65); u.place(box,time,285,122,296,34)
            u.place(box,View(a).apply { setBackgroundColor(0x394f6272) },22,height-51,822,1)
            u.place(box,network,24,height-47,518,43); u.place(box,action,546,height-47,294,43)
            u.interactive(box,"game:"+initial.id,18,lift=false) { open(game) }
            box.setOnLongClickListener { details(game); true }
            val focus=box.onFocusChangeListener
            box.setOnFocusChangeListener {v,focused->
                if(!focused && heldView===v) cancelPress()
                focus.onFocusChange(v,focused)
            }
            box.setOnKeyListener(::matchKey)
            bind(initial)
        }
        fun bind(g: NbaGame) {
            game=g; val p=gameText(g,n.options,n.zone,fr)
            val stale=n.board.stale
            val badge=if(stale && g.state==GameState.LIVE) t("DERNIER POINTAGE","LAST UPDATE") else p.status
            if(state.text!=badge) state.text=badge
            state.setTextColor(if(g.state==GameState.LIVE && !stale) 0xffff9c92.toInt() else amber)
            if(value.text!=p.center) {
                value.text=p.center; value.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u.px(if(p.center.length>9) 30 else 48).toFloat())
            }
            val secondary=p.clock.ifEmpty { format("EEE d MMM",g.start) }
            if(time.text!=secondary) time.text=secondary
            val offers=n.broadcasts(g)
            val label=if(offers.isEmpty() && passAlternative(g)!=null) t("League Pass · Abonnement requis","League Pass · Subscription required") else broadcastNames(offers)
            if(network.text!=label) network.text=label
            val choice=targets(g).singleOrNull()
            val cta=when {
                choice==null -> t("Choisir  ›","Choose  ›")
                options(g).isEmpty() -> t("Ouvrir League Pass  ›","Open League Pass  ›")
                stale -> t("Ouvrir l’application  ›","Open app  ›")
                g.state==GameState.UPCOMING -> t("Ouvrir le diffuseur  ›","Open provider  ›")
                g.state==GameState.LIVE && (choice.event!=null || choice.liveChannel!=null) -> t("Regarder  ›","Watch  ›")
                g.state==GameState.FINAL && choice.replay!=null -> t("Voir le replay  ›","Watch replay  ›")
                choice.section!=null -> t("Rubrique sport  ›","Sports section  ›")
                else -> t("Ouvrir l’application  ›","Open app  ›")
            }
            if(action.text!=cta) action.text=cta
            box.contentDescription=listOf(g.away.name,g.home.name,badge,p.center,secondary,label,cta).joinToString(", ")
        }
    }
    private fun offerName(b:Broadcast)=when {
        b.service==NbaService.BEIN && b.channel!=null -> b.channel+" · CANAL+"
        b.access==AccessKind.PRIME_INCLUDED -> t("Prime Video · Inclus avec Prime","Prime Video · Included with Prime")
        b.service==NbaService.PRIME -> t("Prime Video · Offre à vérifier","Prime Video · Check subscription")
        else -> b.channel ?: b.service.label
    }
    private fun broadcastNames(b:List<Broadcast>)=b.joinToString("  /  ",transform=::offerName).ifEmpty { t("Diffuseur non identifié","Broadcaster unidentified") }
    private fun options(g:NbaGame):List<Broadcast> {
        val confirmed=n.broadcasts(g)
        return if(confirmed.all { it.service==NbaService.PASS }) confirmed+listOfNotNull(passAlternative(g)) else confirmed
    }
    private fun guideConsent() {
        a.menu("TV Sports",t("Synchroniser le calendrier NBA des diffusions françaises, au plus toutes les six heures, quand NOVA est à l’écran.",
            "Sync the French NBA broadcast calendar, at most every six hours, while NOVA is on screen."),listOf(t("Activer","Enable") to {
                a.prefs.edit().putBoolean("nba_guide",true).apply(); n.changed()
            },a.getString(R.string.n_close) to {}))
    }
    private fun networkConsent() {
        fun enable(withGuide:Boolean) {
            val settings=a.prefs.edit().putBoolean("nba_network",true)
            if(withGuide) settings.putBoolean("nba_guide",true)
            settings.apply()
            if(a.demo) { a.toggleDemo("real"); a.go("nba") } else n.changed()
        }
        a.menu(t("Données NBA","NBA data"),(if(a.demo) t("Passer aux données du téléviseur. ","Switch to TV data. ") else "")+
            t("ESPN fournit les matchs et les logos. TV Sports fournit les diffusions françaises. NOVA les prépare quand il est à l’écran.",
              "ESPN provides games and logos. TV Sports provides French listings. NOVA prepares them while it is on screen."),listOf(
            t("Activer ESPN et le guide TV","Enable ESPN and TV guide") to { enable(true) },
            t("Activer ESPN","Enable ESPN") to { enable(false) },
            a.getString(R.string.n_close) to {}))
    }
    /**
     * A short press opens the broadcaster's application, on the game itself when a listing gives its link. The
     * sheet is kept for a held press.
     */
    private fun open(g: NbaGame) {
        val found=targets(g)
        found.singleOrNull()?.let { launch(g,it);return }
        a.menu(t("Choisir le diffuseur","Choose broadcaster"),"",found.map { offer->offerName(offer) to { launch(g,offer) } })
    }
    /** The offer to open, or every offer when neither the preference nor the chosen services name one application. */
    private fun targets(g: NbaGame): List<Broadcast> {
        val offers=options(g).ifEmpty { listOf(leaguePass()) }
        val preference=a.prefs.getString("nba_preferred",null)
        val pool=offers.filter { it.service.name==preference }
            .ifEmpty { offers.filter { it.service.name in n.services }.ifEmpty { offers } }
        if(pool.distinctBy { it.service.pkg }.size>1) return offers
        return listOf(pool.firstOrNull { !n.board.stale && it.links(g.state).isNotEmpty() } ?: pool.first())
    }
    /** Without an identified broadcaster, as for most finished games, League Pass is the application to open. */
    private fun leaguePass()=Broadcast(if("PASS" in n.services && "NBA" !in n.services) NbaService.PASS else NbaService.NBA,
        null,PASS_RULES,evidence=Evidence.REGIONAL_RULE)
    private fun launch(g: NbaGame,b: Broadcast) {
        if(a.demo) { a.menu(b.service.label,t("Simulation de diffusion","Simulated viewing option"),listOf(a.getString(R.string.n_close) to {})); return }
        val pkg=b.service.pkg
        if(!n.board.stale) for(url in b.links(g.state)) {
            val intent=Intent(Intent.ACTION_VIEW,Uri.parse(url)).setPackage(pkg)
            if(intent.resolveActivity(a.packageManager)?.packageName==pkg && a.launch(intent)) return
        }
        val pm=a.packageManager
        if(pm.getLeanbackLaunchIntentForPackage(pkg)==null && pm.getLaunchIntentForPackage(pkg)==null) {
            val store=Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+pkg)).setPackage("com.android.vending")
            val actions=mutableListOf<Pair<String,()->Unit>>()
            if(store.resolveActivity(pm)?.packageName=="com.android.vending") actions+=t("Voir sur Google Play","View on Google Play") to {a.launch(store)}
            for(other in options(g).filter { it.service.pkg!=pkg && pm.getLeanbackLaunchIntentForPackage(it.service.pkg)!=null })
                actions+=offerName(other) to {launch(g,other)}
            actions+=a.getString(R.string.n_close) to {}
            a.menu(b.service.label,t("Application indisponible sur cet appareil.","Application unavailable on this device."),actions)
            return
        }
        android.widget.Toast.makeText(a,t("Ouverture de l’application officielle","Opening the official app"),android.widget.Toast.LENGTH_SHORT).show(); a.launchApp(pkg)
    }
    fun details(g: NbaGame) {
        val b=n.broadcasts(g); val p=gameText(g,n.options,n.zone,fr)
        val body=listOfNotNull(format("EEEE d MMMM · HH:mm",g.start),g.venue,if(n.board.stale) t("Données en cache","Cached data") else p.status,
            if(g.state==GameState.LIVE || g.state==GameState.FINAL) p.center+"  "+p.clock else null,broadcastNames(b),
            if(b.isEmpty() && passAlternative(g)!=null) t("NBA League Pass · France · Abonnement requis","NBA League Pass · France · Subscription required") else null,
            if(b.any { it.evidence==Evidence.GLOBAL_PACKAGE }) t("Sélection mondiale Prime · France","Global Prime package · France") else null,if(b.any { official(it.source,setOf("tv-sports.fr","www.tv-sports.fr")) }) "Guide · TV Sports" else null).joinToString("\n")
        val actions=mutableListOf<Pair<String,()->Unit>>()
        for(offer in options(g)) {
            val label=when {
                !n.board.stale && g.state==GameState.LIVE && offer.event!=null -> t("Ouvrir le match","Open event")
                !n.board.stale && g.state==GameState.LIVE && offer.liveChannel!=null -> t("Ouvrir la chaîne","Open channel")
                !n.board.stale && g.state==GameState.FINAL && offer.replay!=null -> t("Ouvrir le replay","Open replay")
                !n.board.stale && offer.section!=null -> t("Rubrique sport","Sports section")
                else -> t("Ouvrir l’application","Open app")
            }
            actions+=("$label · "+(if(offer.service==NbaService.BEIN) "CANAL+" else offer.service.label)) to { launch(g,offer) }
        }
        actions+=a.getString(R.string.n_close) to {}
        a.menu(g.away.name+"  /  "+g.home.name,body,actions)
    }
    private fun settings() {
        val actions=mutableListOf<Pair<String,()->Unit>>()
        fun toggle(key: String,label: String,default: Boolean=false) {
            val on=a.prefs.getBoolean(key,default)
            actions+=(label+"   "+(if(on) "✓" else "○")) to { a.prefs.edit().putBoolean(key,!on).apply(); n.changed() }
        }
        toggle("nba_live",t("Scores en direct","Live scores"),true)
        toggle("nba_final",t("Résultats finaux","Final scores"))
        toggle("nba_protect",t("Anti-spoiler intégral","Full spoiler protection"))
        actions+=t("Statistiques des matchs · ESPN","Match statistics · ESPN")+"   "+(if(a.night.boxConsent) "✓" else "○") to {
            if(a.night.boxConsent) a.night.disableBoxes() else a.night.boxConsentMenu()
        }
        toggle("nba_night",t("Nuit NBA · jusqu’à 08 h","NBA night · until 08:00"))
        val pref=t("Ouverture en direct","Live opening preference")
        actions+=pref to { a.menu(pref,"",(listOf("" to t("Choisir en cas de conflit","Ask when several options exist"))+
            NbaService.entries.map { it.name to it.label }).map { (id,label)->
            (label+if(id==a.prefs.getString("nba_preferred","")) "  ✓" else "") to {
                a.prefs.edit().putString("nba_preferred",id).apply();a.draw()
            }
        }) }
        actions+=t("Mes équipes","My teams") to { teamPicker() }
        actions+=t("Mes diffuseurs","My services") to { servicePicker() }
        actions+=t("Importer une grille France","Import French listings") to { a.pickDocument(null) }
        if(n.guideEnabled) toggle("nba_guide","Guide TV · TV Sports") else actions+=t("Activer le guide TV","Enable TV guide") to { guideConsent() }
        if(n.consent) toggle("nba_network",t("Accès ESPN","ESPN access")) else actions+=t("Activer ESPN","Enable ESPN") to { networkConsent() }
        a.menu(t("Options NBA","NBA options"),"",actions)
    }
    private fun servicePicker() {
        a.menu(t("Mes diffuseurs","My services"),"",NbaService.entries.map { svc ->
            (svc.label+if(svc.name in n.services) "  ✓" else "  ○") to {
                val ids=n.services
                a.prefs.edit().putStringSet("nba_services",if(svc.name in ids) ids-svc.name else ids+svc.name).apply(); a.draw()
            }
        })
    }
    private fun teamPicker() {
        val dialog=Dialog(a); val grid=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL; setPadding(u.px(30),u.px(24),u.px(30),u.px(24)); background=NovaGlass.drawable(u,GlassVariant.DEEP,18,a.fx.level) }
        val list=JSONArray(a.assets.open("nba_teams.json").bufferedReader().use { it.readText() })
        grid.addView(u.label(t("Mes équipes","My teams"),36),LinearLayout.LayoutParams(-1,u.px(68)))
        val lines=mutableListOf<List<View>>()
        (0 until list.length()).chunked(4).forEach { indices ->
            val strip=LinearLayout(a)
            val cells=indices.map { i ->
                val j=list.getJSONObject(i); val team=NbaTeam(j.getString("id"),j.getString("displayName"),j.getString("abbreviation"),j.optString("logo"),j.optString("color"))
                val tile=u.frame(); u.place(tile,crest(team,52),10,8,52,52)
                val label=u.label("",21,lines=2)
                fun updateLabel() { label.text=team.name+if(team.id in n.favorites) " ✓" else ""; tile.contentDescription=label.text }
                updateLabel(); u.place(tile,label,72,0,155,68)
                u.interactive(tile,"team:"+team.id,9,lift=false) {
                    val ids=n.favorites
                    a.prefs.edit().putStringSet("nba_teams",if(team.id in ids) ids-team.id else ids+team.id).apply(); updateLabel()
                }
                strip.addView(tile,LinearLayout.LayoutParams(u.px(237),u.px(70))); tile
            }
            lines+=cells; grid.addView(strip)
        }
        u.linkRows(lines); dialog.setContentView(ScrollView(a).apply { addView(grid) }); dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setOnDismissListener { a.draw() }; dialog.show(); dialog.window?.setLayout(u.px(1020),-2); lines.first().first().requestFocus()
    }
}
