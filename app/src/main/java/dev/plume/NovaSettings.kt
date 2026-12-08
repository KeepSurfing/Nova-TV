package dev.plume

import android.animation.ValueAnimator
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** One entry of the left column, with the header of its panel. */
internal class SettingsCategory(val id:String,val fr:String,val en:String,val introFr:String,val introEn:String)

internal val settingsCategories=listOf(
    SettingsCategory("home","Accueil et reprises","Home and resume",
        "Ce que l’accueil propose de reprendre, et ce qu’il garde en mémoire.","What Home offers to resume, and what it remembers."),
    SettingsCategory("appearance","Apparence","Appearance",
        "Fond, assombrissement, thème et densité. L’aperçu suit les réglages du fond.","Background, dimming, theme and density. The preview follows the background settings."),
    SettingsCategory("clock","Horloge","Clock",
        "L’heure et la date en haut de chaque page.","Time and date at the top of every page."),
    SettingsCategory("tv","Télévision","Television",
        "Chaînes, numéros, sources, guide et sauvegarde.","Channels, numbers, sources, guide and backup."),
    SettingsCategory("zapping","NOVA Zapping","NOVA Zapping",
        "La rangée de chaînes qui s’ouvre par-dessus la page.","The channel row that opens over the page."),
    SettingsCategory("remote","Télécommande","Remote control",
        "Touches reçues par NOVA, bouton Home et raccourcis.","Keys received by NOVA, Home button and shortcuts."),
    SettingsCategory("today","Aujourd’hui et NBA","Today and NBA",
        "Météo, NBA Extra et affichage des scores. Chaque source demande son accord.","Weather, NBA Extra and score display. Each source asks for its own consent."),
    SettingsCategory("privacy","Images et confidentialité","Artwork and privacy",
        "Ce qui est masqué sur l’écran, et ce qui sort du téléviseur pour les images.","What is hidden on screen, and what leaves the TV for pictures."),
    SettingsCategory("device","Téléviseur et diagnostics","TV and diagnostics",
        "Compatibilité, mesures, applications par défaut et réglages Android.","Compatibility, measurements, default apps and Android settings."))

/** The category a route shows, and the sub-panel it stands for. */
internal fun settingsRoute(page:String,current:String):Pair<String,String?> = when(page) {
    "settings:history"->"home" to "history"
    "settings:homebutton"->"remote" to "homebutton"
    "settings:youtube"->"remote" to "youtube"
    "settings:shortcuts"->"remote" to "shortcuts"
    "settings:zapping"->"zapping" to null
    else->(current.takeIf {id->settingsCategories.any {it.id==id}} ?: settingsCategories.first().id) to null
}

private const val panelWidth=1200
private const val rowHeight=72

/**
 * Two columns: categories on the left, the settings of the focused one on the right.
 * Up and down browse, right or OK enters the panel, Back returns to the category.
 * On a slider or a segmented choice, left and right change the value.
 */
internal class NovaSettings(private val a:NovaHomeActivity):NovaSectionPage {
    private val u=a.ui
    private val prefs=a.prefs
    private val glass=prefs.getBoolean("glass",false)
    private val route=a.page
    private val sub=settingsRoute(a.page,a.settingsCategory).second
    private var category=settingsRoute(a.page,a.settingsCategory).first
    private val tabs=ArrayList<View>()
    private val categories=ArrayList<View>()
    private val controls=ArrayList<View>()
    /** Rows that bring a heading, and the preview under it, into view with them. */
    private val anchors=HashMap<View,View>()
    private val marks=ArrayList<View>()
    private lateinit var title:TextView
    private lateinit var intro:TextView
    private lateinit var hint:TextView
    private lateinit var content:LinearLayout
    private lateinit var scroller:ScrollView
    private val key get()=sub ?: category
    private fun t(fr:String,en:String)=a.words(fr,en)
    private fun s(id:Int)=a.getString(id)
    private fun onOff(on:Boolean)=s(if(on) R.string.nova_enabled else R.string.nova_disabled)

    fun show() {
        a.settingsCategory=category
        u.setBackgroundColor(NovaDesign.obsidian)
        u.place(u,u.art().apply {setImageResource(R.drawable.nova_wall);alpha=.32f},0,0,1920,1080)
        tabs+=novaHeader(a)
        u.place(u,u.label(s(R.string.n_settings),58,NovaDesign.pearl,"sans-serif-light"),76,152,468,80)
        settingsCategories.forEachIndexed {i,c->categoryRow(i,c)}
        u.place(u,View(a).apply {background=u.shape(if(glass) 0x9C26384C.toInt() else 0xD9151D28.toInt(),22)},572,152,1272,904)
        title=u.label("",42,NovaDesign.pearl,"sans-serif-light").also {u.place(u,it,610,170,1196,58)}
        intro=u.label("",22,NovaDesign.muted,lines=2).also {u.place(u,it,610,232,1196,62)}
        hint=u.label("",20,NovaDesign.muted).also {u.place(u,it,610,1012,1196,32)}
        val room=u.px(10)
        scroller=object:ScrollView(a) {
            // The framework brings a focused row flush with an edge: keep a little of its neighbour in view.
            override fun computeScrollDeltaToGetChildRectOnScreen(rect:Rect)=
                super.computeScrollDeltaToGetChildRectOnScreen(Rect(rect.left,rect.top-room*3,rect.right,rect.bottom+room*3))
        }.apply {isVerticalScrollBarEnabled=false;isFocusable=false;clipToPadding=true;setPadding(u.px(32),room,u.px(32),room)}
        content=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL;clipChildren=false;clipToPadding=false}
        scroller.addView(content)
        u.place(u,FrameLayout(a).apply {addView(scroller,-1,-1)},576,304,1264,698)
        build()
        link()
        focusFirst()
    }

    override fun enter(tabs:List<View>) {
        this.tabs.clear();this.tabs+=tabs
        if(category!=a.settingsCategory) {category=a.settingsCategory;build()}
        // A page entered from the menu starts at its top, as a newly built one does.
        if(a.focusKey?.startsWith("nav:")!=false) scroller.scrollTo(0,0)
        link()
        focusFirst()
    }

    private fun focusFirst() {
        val back=a.settingsReturn;a.settingsReturn=null
        val fallback=if(sub!=null) target() else null
        u.focus(a.focusKey ?: back,fallback ?: current())
    }

    /** Back inside a panel returns to its category. A sub-panel leaves its route instead, which the activity does. */
    fun back():Boolean {
        val focused=a.ui.findFocus() ?: return false
        if(sub!=null || focused !in controls) return false
        current().requestFocus()
        return true
    }

    private fun current()=categories[settingsCategories.indexOfFirst {it.id==category}.coerceAtLeast(0)]
    private fun target():View? = a.settingsFocus[key]?.let {tag->controls.firstOrNull {it.tag==tag}} ?: controls.firstOrNull()

    private fun categoryRow(index:Int,c:SettingsCategory) {
        val box=u.frame()
        val mark=View(a).apply {background=u.shape(NovaDesign.accent,3)}
        u.place(box,mark,0,21,6,34);marks+=mark
        u.place(box,u.label(t(c.fr,c.en),26),28,0,424,76)
        u.interactive(box,"set:"+c.id,16,selected={choose(c.id)},lift=false) {target()?.requestFocus()}
        box.contentDescription=t(c.fr,c.en)
        u.place(u,box,76,250+85*index,468,76);categories+=box
    }

    private fun paintCategories() {
        settingsCategories.forEachIndexed {i,c->
            val on=c.id==category
            categories[i].isSelected=on
            categories[i].background=u.shape(if(on) {if(glass) 0xB04A6278.toInt() else 0xFF2A3A50.toInt()} else 0x66212B37,16)
            marks[i].visibility=if(on) View.VISIBLE else View.INVISIBLE
        }
    }

    private fun choose(id:String) {
        if(a.page!=route) return
        hint.text=t("▶ ou OK : ouvrir  ·  Retour : accueil","▶ or OK: open  ·  Back: Home")
        if(id==category) return
        a.settingsCategory=id
        // A sub-panel, or the route of one category, gives way to the settings page itself.
        if(route!="settings") {u.post {if(a.ui===u && a.page==route) a.go("settings",restore="set:"+id)};return}
        category=id
        build();scroller.scrollTo(0,0);link()
    }

    private fun build() {
        content.removeAllViews();controls.clear();anchors.clear()
        val c=settingsCategories.first {it.id==category}
        title.text=t(c.fr,c.en);intro.text=t(c.introFr,c.introEn)
        when(sub) {
            "history"->history()
            "homebutton"->homeButton()
            "youtube"->youtubeButton()
            "shortcuts"->shortcuts()
            else->when(category) {
                "appearance"->appearance()
                "clock"->clock()
                "tv"->television()
                "zapping"->zapping()
                "remote"->remote()
                "today"->today()
                "privacy"->privacy()
                "device"->device()
                else->resumes()
            }
        }
        paintCategories()
    }

    private fun heading(fr:String,en:String,introFr:String,introEn:String) {title.text=t(fr,en);intro.text=t(introFr,introEn)}

    private fun link() {
        u.linkRows(listOf(tabs))
        val nav=tabs.first {it.tag=="nav:settings"}
        val mine=current()
        for(tab in tabs) tab.nextFocusDownId=mine.id
        val inside=target()
        categories.forEachIndexed {i,v->
            v.nextFocusUpId=categories.getOrNull(i-1)?.id ?: nav.id
            v.nextFocusDownId=categories.getOrNull(i+1)?.id ?: v.id
            v.nextFocusLeftId=v.id
            v.nextFocusRightId=inside?.id ?: v.id
        }
        controls.forEachIndexed {i,v->
            v.nextFocusUpId=controls.getOrNull(i-1)?.id ?: nav.id
            v.nextFocusDownId=controls.getOrNull(i+1)?.id ?: v.id
            v.nextFocusLeftId=mine.id
            v.nextFocusRightId=v.id
        }
    }

    private fun focused(view:View,help:String) {
        a.settingsFocus[key]=view.tag.toString()
        current().nextFocusRightId=view.id
        val back=if(sub!=null) t("page précédente","previous page") else t("catégories","categories")
        val line=help+t("  ·  Retour : ","  ·  Back: ")+back
        hint.text=line
        val index=controls.indexOf(view)
        val anchor=anchors[view]
        // The first and the last row bring the text around them into view.
        // After a key the list is already gliding to the row alone: a smooth scroll asked now takes over from it.
        if(anchor!=null) scroller.post {if(view.isFocused) scroller.smoothScrollTo(0,anchor.top)}
        else if(index==0 || index==controls.lastIndex) scroller.post {
            if(view.isFocused) scroller.scrollTo(0,if(index==0) 0 else content.height)
        }
    }

    // Rows. Every focusable one is a full-width card; its explanation sits under its name.

    private fun rowColor()=if(glass) 0x8A415366.toInt() else NovaDesign.slate

    private fun row(tag:String,name:String,description:String?,nameWidth:Int,help:String,click:()->Unit,fill:(FrameLayout)->Unit):LinearLayout {
        val box=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL;background=u.shape(rowColor(),14)}
        val line=u.frame()
        u.place(line,u.label(name,26),26,0,nameWidth,rowHeight)
        fill(line)
        box.addView(line,LinearLayout.LayoutParams(u.px(panelWidth),u.px(rowHeight)))
        if(description!=null) box.addView(u.label(description,21,NovaDesign.muted,lines=8).apply {
            setPadding(u.px(26),0,u.px(26),u.px(18));setLineSpacing(u.px(4).toFloat(),1f)
        },LinearLayout.LayoutParams(u.px(panelWidth),-2))
        u.interactive(box,tag,14,lift=false,click=click)
        val ring=box.onFocusChangeListener
        box.setOnFocusChangeListener {v,has->ring?.onFocusChange(v,has);if(has) focused(v,help)}
        content.addView(box,LinearLayout.LayoutParams(u.px(panelWidth),-2).apply {bottomMargin=u.px(12)})
        controls+=box
        return box
    }

    private fun action(tag:String,name:String,value:String="",description:String?=null,opens:Boolean=false,click:()->Unit) {
        val box=row(tag,name,description,if(value.isEmpty()) 1080 else 660,t("OK : valider","OK: select"),click) {line->
            u.place(line,u.label(value,23,NovaDesign.muted).apply {gravity=Gravity.END or Gravity.CENTER_VERTICAL},700,0,if(opens) 420 else 474,rowHeight)
            if(opens) u.place(line,u.label("›",36,NovaDesign.muted).apply {gravity=Gravity.CENTER},1136,0,40,68)
        }
        box.contentDescription=listOf(name,value).filter(String::isNotBlank).joinToString(", ")
    }

    /** A row that opens another page, and takes the focus back when the viewer returns. */
    private fun opens(tag:String,name:String,page:String,value:String="",description:String?=null) =
        action(tag,name,value,description,opens=true) {
            a.settingsReturn=tag
            if(tag.startsWith("open:")) a.settingsOpened=page
            a.go(page)
        }

    private fun switch(tag:String,name:String,on:Boolean,description:String?=null,change:(Boolean)->Unit):View {
        val box=row(tag,name,description,740,t("OK : activer ou désactiver","OK: turn on or off"),{change(!on)}) {line->
            u.place(line,u.label(onOff(on),22,NovaDesign.muted).apply {gravity=Gravity.END or Gravity.CENTER_VERTICAL},780,0,280,rowHeight)
            u.place(line,View(a).apply {background=u.shape(if(on) NovaDesign.accent else 0xFF4A5563.toInt(),21)},1082,15,92,42)
            u.place(line,View(a).apply {background=u.shape(if(on) NovaDesign.obsidian else NovaDesign.pearl,16)},if(on) 1137 else 1087,20,32,32)
        }
        box.contentDescription=name+", "+onOff(on)
        return box
    }

    private fun toggle(tag:String,name:String,default:Boolean=false,description:String?=null,after:()->Unit={a.draw()}) {
        val on=prefs.getBoolean(tag,default)
        switch(tag,name,on,description) {next->prefs.edit().putBoolean(tag,next).apply();after()}
    }

    /** Left and right act on the row; a key already held when the row took the focus does not. */
    private fun horizontal(box:View,step:(Int)->Unit) {
        var armed=false
        box.setOnKeyListener {_,code,event->
            if(code!=KeyEvent.KEYCODE_DPAD_LEFT && code!=KeyEvent.KEYCODE_DPAD_RIGHT) return@setOnKeyListener false
            if(event.action==KeyEvent.ACTION_DOWN) {
                if(event.repeatCount==0) armed=true
                if(armed) step(if(code==KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1)
            } else armed=false
            true
        }
    }

    private fun choice(tag:String,name:String,options:List<Pair<String,String>>,current:String?,description:String?=null,apply:(String)->Unit) {
        var index=options.indexOfFirst {it.first==current}.coerceAtLeast(0)
        val segments=ArrayList<TextView>()
        var box:View?=null
        fun paint() {
            segments.forEachIndexed {i,v->
                v.background=if(i==index) u.shape(NovaDesign.pearl,10) else null
                v.setTextColor(if(i==index) NovaDesign.obsidian else NovaDesign.pearl)
                v.isSelected=i==index
            }
            box?.contentDescription=name+", "+options[index].second
        }
        fun pick(next:Int) {
            if(next==index) return
            index=next;paint();apply(options[index].first)
        }
        val made=row(tag,name,description,420,t("◀ ▶ : modifier","◀ ▶: change"),{pick((index+1)%options.size)}) {line->
            val strip=u.frame().apply {background=u.shape(0x73080B11,12)}
            u.place(line,strip,462,11,714,50)
            val width=(714-8)/options.size
            options.forEachIndexed {i,option->
                val label=u.label(option.second,if(options.size>4) 20 else 21).apply {gravity=Gravity.CENTER;setPadding(u.px(6),0,u.px(6),0)}
                u.place(strip,label,4+width*i,4,width,42);segments+=label
            }
        }
        box=made;paint()
        horizontal(made) {step->pick((index+step).coerceIn(0,options.lastIndex))}
    }

    /**
     * Ordered values on a track. With [confirm], left and right only move the thumb and OK applies it: for the
     * values whose reduction erases saved entries.
     */
    private fun slider(tag:String,name:String,options:List<Pair<String,String>>,current:String?,description:String?=null,
                       confirm:Boolean=false,apply:(String)->Unit):View {
        var applied=options.indexOfFirst {it.first==current}.coerceAtLeast(0)
        var shown=applied
        val track=440
        lateinit var thumb:View
        lateinit var fill:View
        lateinit var value:TextView
        var box:View?=null
        fun paint() {
            val x=if(options.size<2) 0 else track*shown/options.lastIndex
            thumb.translationX=u.px(x).toFloat()
            fill.scaleX=x.toFloat()/track
            value.text=if(shown==applied) options[shown].second else "OK : "+options[shown].second
            value.setTextColor(if(shown==applied) NovaDesign.pearl else NovaDesign.accent)
            box?.contentDescription=name+", "+options[shown].second
        }
        fun commit() {applied=shown;paint();apply(options[applied].first)}
        fun move(next:Int) {
            if(next==shown) return
            shown=next
            if(confirm) paint() else commit()
        }
        val help=if(confirm) t("◀ ▶ : choisir  ·  OK : appliquer","◀ ▶: choose  ·  OK: apply") else t("◀ ▶ : modifier","◀ ▶: change")
        val made=row(tag,name,description,420,help,{
            if(!confirm) move((shown+1)%options.size) else if(shown!=applied) commit()
        }) {line->
            u.place(line,View(a).apply {background=u.shape(0x59FFFFFF,3)},482,33,track,6)
            fill=View(a).apply {background=u.shape(NovaDesign.accent,3);pivotX=0f}
            u.place(line,fill,482,33,track,6)
            for(i in options.indices) u.place(line,View(a).apply {background=u.shape(0xB3FFFFFF.toInt(),5)},
                482+(if(options.size<2) 0 else track*i/options.lastIndex)-5,31,10,10)
            thumb=View(a).apply {background=u.shape(NovaDesign.pearl,15,NovaDesign.obsidian,3)}
            u.place(line,thumb,467,21,30,30)
            value=u.label("",23).apply {gravity=Gravity.END or Gravity.CENTER_VERTICAL}
            u.place(line,value,944,0,230,rowHeight)
        }
        box=made;paint()
        horizontal(made) {step->move((shown+step).coerceIn(0,options.lastIndex))}
        if(confirm) {
            val ring=made.onFocusChangeListener
            made.setOnFocusChangeListener {v,has->ring?.onFocusChange(v,has);if(!has && shown!=applied) {shown=applied;paint()}}
        }
        return made
    }

    private fun text(value:String) {
        content.addView(u.label(value,22,NovaDesign.muted,lines=6).apply {setPadding(u.px(6),0,u.px(6),0)},
            LinearLayout.LayoutParams(u.px(panelWidth),-2).apply {bottomMargin=u.px(16);topMargin=u.px(4)})
    }
    private fun section(value:String):View {
        val heading=u.label(value,23,NovaDesign.accent,"sans-serif-medium").apply {setPadding(u.px(6),0,0,0)}
        content.addView(heading,
            LinearLayout.LayoutParams(u.px(panelWidth),-2).apply {topMargin=u.px(if(content.childCount==0) 2 else 14);bottomMargin=u.px(14)})
        return heading
    }

    private fun store(key:String,value:String) {prefs.edit().putString(key,value).apply()}

    // Panels.

    private fun resumes() {
        section(t("Continuer à regarder","Continue watching"))
        slider("visible_cards",t("Cartes visibles","Visible cards"),listOf("auto" to "Auto","3" to "3","4" to "4","5" to "5","6" to "6"),
            prefs.getString("visible_cards","auto")) {store("visible_cards",it)}
        slider("history_limit",t("Éléments proposés","Offered entries"),listOf("6" to "6","12" to "12","24" to "24"),
            prefs.getString("history_limit","12")) {store("history_limit",it);a.read()}
        toggle("topshelf",t("Contenu contextuel des applications favorites","Contextual content of favorite applications"),false,
            t("Quand le focus reste sur une application favorite, l’accueil montre ce que cette application a publié pour vous : une reprise, l’épisode suivant ou un nouvel épisode. Rien n’est proposé qui ne vienne pas d’elle ou de ce téléviseur.",
                "When the focus rests on a favorite application, Home shows what that application published for you: a resume, the next episode or a new episode. Nothing is offered that does not come from it or from this TV."))
        opens("history",historyTitle(),"settings:history",onOff(a.history.enabled),
            t("Garde sur ce téléviseur les reprises que les applications ont publiées.","Keeps on this TV the entries apps have published."))
        opens("discover","NOVA Discover","settings:discover",onOff(a.prefs.getBoolean("discover",false)),
            t("Sépare, pour deux personnes du foyer, les reprises de Netflix et de Prime Video. Facultatif, local, rien n’est envoyé.","Keeps apart, for two household members, the Netflix and Prime Video resumes. Optional, local, nothing is sent."))
        action("restore",s(R.string.n_restore)) {
            val k=if(a.demo) "demo_hidden" else "hidden";prefs.edit().remove(k).remove(hiddenOrderKey(k)).apply();a.read();a.message(R.string.n_restored)
        }
        action("refresh",s(R.string.n_refresh)) {a.read();a.go("home")}
        if(!a.demo && a.checkSelfPermission("android.permission.READ_TV_LISTINGS")!=PackageManager.PERMISSION_GRANTED)
            action("permission",s(R.string.n_permission)) {a.requestPermissions(arrayOf("android.permission.READ_TV_LISTINGS"),1)}
    }

    /**
     * The slow movement on a three-way slider and the slide on a switch, since the two add up. The preview above them plays
     * exactly that on the Home picture: it arrives, then moves. Reduced motion or the economy level keep the choice and keep it still.
     */
    private fun backgroundMotion(dimmed:(NovaCinema)->Unit) {
        val heading=section(t("Animation des arrière-plans","Background animation"))
        val allowed=u.motion && ValueAnimator.areAnimatorsEnabled() && a.fx.level!=FxLevel.ESSENTIAL
        val frame=u.frame()
        val preview=u.roundedFrame(14)
        val backdrop=NovaBackdrop(a).apply {tag="motion:preview"}
        preview.addView(backdrop,FrameLayout.LayoutParams(-1,-1))
        dimmed(NovaCinema(u,preview))
        u.place(frame,preview,0,0,480,270)
        u.place(frame,u.label(t("Aperçu de l’animation","Animation preview"),24),508,70,660,40)
        u.place(frame,u.label(if(allowed) t("L’image arrive puis bouge, comme sur l’accueil.","The picture arrives, then moves, as on Home.")
            else t("Les animations sont réduites ou les effets sont en mode Économique : votre choix est gardé, rien ne bouge.",
                "Animations are reduced or effects are set to Economy: your choice is kept and nothing moves."),21,NovaDesign.muted,lines=3),508,118,660,90)
        content.addView(frame,LinearLayout.LayoutParams(u.px(panelWidth),u.px(270)).apply {bottomMargin=u.px(16)})
        // Without a picture seen on Home yet, the neutral wall stands in: the movement still has something to show.
        var picture=a.previewArt?.get() ?: Bitmap.createBitmap(960,540,Bitmap.Config.ARGB_8888).also {
            a.getDrawable(neutralWall(a))?.apply {setBounds(0,0,960,540);draw(Canvas(it))}
        }
        fun play() {
            val chosen=BackgroundMotionChoice.read(prefs)
            backdrop.motion(if(allowed) chosen.effect else BackgroundMotionMode.NONE,{a.active && a.ui===u && a.dialog==null},allowed && chosen.directional)
            backdrop.show(null,false)
            // It comes as it would after a move to the right.
            backdrop.show(picture,allowed,1)
        }
        // Opened before any card had the focus: the first title's picture is asked for, as Home would.
        if(a.previewArt?.get()==null) a.homeItems().firstOrNull {it.source!=NovaProgram.Source.SHORTCUT}?.let {first->
            a.art.program(first,true,a.online,u.px(1920)) {if(it!=null && a.ui===u) {picture=it;play()}}
        }
        backdrop.addOnLayoutChangeListener {v,left,_,right,_,oldLeft,_,oldRight,_->if(right>left && oldRight==oldLeft) v.post {play()}}
        val chosen=BackgroundMotionChoice.read(prefs)
        val effect=slider(BackgroundMotionMode.PREF,t("Mouvement de l’image","Picture movement"),listOf(
            BackgroundMotionMode.NONE.name to t("Pas d’animation","No animation"),BackgroundMotionMode.CINEMATIC_DRIFT.name to "Drift",
            BackgroundMotionMode.CINEMATIC_ZOOM.name to "Zoom"),chosen.effect.name) {store(BackgroundMotionMode.PREF,it);play()}
        val slide=switch(BackgroundMotionChoice.SLIDE_PREF,t("Transition directionnelle","Directional transition"),chosen.directional,
            t("L’image arrive du côté vers lequel le carrousel avance. Se combine avec Drift et Zoom.",
                "The picture comes from the side the carousel moves to. Adds up with Drift and Zoom.")) {
            prefs.edit().putBoolean(BackgroundMotionChoice.SLIDE_PREF,it).apply();a.draw()
        }
        for(row in listOf(effect,slide)) {
            anchors[row]=heading
            val ring=row.onFocusChangeListener
            row.setOnFocusChangeListener {v,has->ring?.onFocusChange(v,has);if(has) play()}
        }
    }

    private fun appearance() {
        val frame=u.frame()
        val preview=u.roundedFrame(14)
        val backdrop=NovaBackdrop(a);preview.addView(backdrop,FrameLayout.LayoutParams(-1,-1))
        backdrop.show(a.previewArt?.get(),false)
        // Both previews of this panel are dimmed like Home.
        val cinemas=mutableListOf(NovaCinema(u,preview))
        fun paint()=cinemas.forEach {it.apply(prefs.getString("cinema_dim","balanced") ?: "balanced",prefs.getInt("cinema_effect",-1))}
        u.place(frame,preview,0,0,480,270)
        u.place(frame,u.label(t("Aperçu du fond de l’accueil","Home background preview"),24),508,70,660,40)
        u.place(frame,u.label(t("Même image, même assombrissement et même effet que sur l’accueil.",
            "The same picture, dimming and effect as on Home."),21,NovaDesign.muted,lines=3),508,118,660,90)
        content.addView(frame,LinearLayout.LayoutParams(u.px(panelWidth),u.px(270)).apply {bottomMargin=u.px(16)})
        paint()
        slider("cinema_effect",t("Effet cinéma","Cinema effect"),listOf("-1" to t("Classique","Classic"),"0" to t("Naturel","Natural"),
            "25" to t("Léger","Light"),"55" to t("Cinéma","Cinema"),"100" to t("Intense","Intense")),prefs.getInt("cinema_effect",-1).toString()) {
            prefs.edit().putInt("cinema_effect",it.toInt()).apply();paint()
        }
        slider("cinema_dim",t("Assombrissement","Dimming"),listOf("light" to t("Léger","Light"),"balanced" to t("Équilibré","Balanced"),
            "strong" to t("Prononcé","Strong")),prefs.getString("cinema_dim","balanced")) {store("cinema_dim",it);paint()}
        choice("cinema_behavior",t("Fond de l’accueil","Home background"),listOf("focus" to t("Image du contenu","Content picture"),
            "wall" to t("Mon fond d’écran","My wallpaper")),prefs.getString("cinema_behavior","focus")) {store("cinema_behavior",it)}
        opens("walls",t("Fonds d’écran","Wallpapers"),"settings:walls")
        toggle("wall_motion",t("Fond d’écran animé","Moving wallpaper"),true,
            t("Les rubans des fonds Classique et Aurore ondulent lentement sur l’accueil. Sans effet quand les animations sont réduites.",
                "The ribbons of the Classic and Aurora wallpapers drift slowly on Home. No effect when animations are reduced."))
        opens("cinema",t("Fond cinématographique, en grand","Cinematic background, full screen"),"settings:cinema")
        backgroundMotion {cinemas+=it;paint()}
        section(t("Interface","Interface"))
        choice("theme",s(R.string.n_theme),listOf("false" to s(R.string.n_obsidian),"true" to s(R.string.n_glass)),
            prefs.getBoolean("glass",false).toString()) {prefs.edit().putBoolean("glass",it=="true").apply();a.draw()}
        choice("layout",t("Densité de présentation","Layout density"),listOf("cinema" to t("Cinéma","Cinema"),
            "balanced" to t("Équilibrée","Balanced"),"compact" to "Compact"),prefs.getString("layout","cinema")) {store("layout",it);a.art.clear();a.draw()}
        choice("quality",t("Qualité graphique","Graphics quality"),listOf("auto" to "Auto","performance" to "Performance",
            "quality" to t("Qualité","Quality")),prefs.getString("quality","auto")) {store("quality",it);a.art.clear();a.draw()}
        choice("tile_labels",t("Noms des applications","Application labels"),listOf("focus" to t("Au focus","On focus"),
            "always" to t("Toujours","Always")),prefs.getString("tile_labels","focus")) {store("tile_labels",it);a.art.clear();a.draw()}
        choice("fx_quality",t("Qualité des effets visuels","Visual effects quality"),listOf("auto" to "Automatique","economy" to t("Économique","Economy"),
            "balanced" to t("Équilibrée","Balanced"),"immersive" to "Immersive"),prefs.getString("fx_quality","auto"),
            t("Automatique suit la fluidité mesurée pendant que vous utilisez la télécommande et revient en arrière sans à-coup. Les autres niveaux sont fixes.",
                "Automatic follows the smoothness measured while you use the remote and steps back gently. The other levels are fixed.")) {store("fx_quality",it);a.fx.finish()}
        toggle("reduced",s(R.string.n_motion),description=t("Coupe les glissements et les agrandissements.","Turns off slides and enlargements."))
        choice("language",s(R.string.n_language),listOf("fr" to "Français","en" to "English"),prefs.getString("language","fr")) {
            store("language",it);a.recreate()
        }
    }

    private fun clock() {
        toggle("clock",s(R.string.n_clock),true)
        slider("clock_size",t("Taille de l’horloge","Clock size"),listOf("normal" to "Normal","large" to t("Grande","Large"),"xl" to "XL"),
            prefs.getString("clock_size","large")) {store("clock_size",it);a.draw()}
        toggle("clock_date",t("Afficher la date","Show date"),true)
    }

    private fun television() {
        opens("television",t("Réglages de la télévision","Television settings"),"tv:settings","NOVA Live")
        opens("tvstatus",t("État des chaînes","Channel status"),"tv:status")
        text(t("Les numéros de chaînes NOVA restent indépendants des applications des diffuseurs.",
            "NOVA channel numbers stay independent of publisher applications."))
    }

    private fun zapping() {
        fun pick(key:String,name:String,options:List<Pair<String,String>>,description:String?=null) =
            choice(key,name,options,prefs.getString(key,null),description) {store(key,it)}
        pick("zap_key",t("Touche 123","123 key"),listOf("zap" to t("Zapping cinéma","Cinematic zapping"),"pad" to t("Pavé numérique","Number pad")))
        pick("zap_start",t("Chaîne à l’ouverture","Channel on opening"),listOf("recent" to t("Dernière connue","Last known"),"first" to t("Première","First")),
            t("« Dernière connue » : la chaîne en cours ou la dernière ouverte par NOVA.","“Last known”: the current channel, or the last one NOVA opened."))
        pick("zap_info",t("Informations des programmes","Programme information"),listOf("full" to t("En cours et à suivre","Now and next"),"compact" to t("Compact","Compact")))
        toggle("zap_accel",t("Défilement accéléré","Accelerated scrolling"),true,t("Une touche maintenue parcourt les chaînes de plus en plus vite.","A held key moves faster and faster."))
        toggle("zap_jump",t("Navigation rapide","Quick navigation"),true,t("Haut et Bas sautent cinq chaînes.","Up and Down jump five channels."))
        toggle("zap_wrap",t("Rangée circulaire","Circular row"),false,t("Après la dernière chaîne vient la première.","The first channel follows the last."))
        action("zap:open",t("Ouvrir NOVA Zapping","Open NOVA Zapping")) {a.zapping.show()}
        text(t("Gauche/Droite : parcourir · maintenir : accélérer · OK : regarder · 123 ou OK maintenu : pavé numérique · Retour : fermer",
            "Left/Right: browse · hold: faster · OK: watch · 123 or hold OK: number pad · Back: close"))
    }

    private fun remote() {
        val r=a.remote
        opens("remote",t("Touches et pavé numérique","Keys and number pad"),"tv:remote",
            description=t("Essai des touches, saisie des numéros et raccourcis de la télécommande.","Key test, number entry and remote shortcuts."))
        opens("open:homebutton",t("Bouton Home","Home button"),"settings:homebutton",
            if(r.isHome) "NOVA TV" else r.defaultHome ?: "—")
        opens("open:youtube",t("Bouton YouTube","YouTube button"),"settings:youtube",r.mapping ?: t("Commande native","Native shortcut"))
        opens("open:shortcuts",t("Raccourcis","Shortcuts"),"settings:shortcuts",r.assigned.size.toString())
    }

    private fun today() {
        val weather=a.weather
        section(t("Météo","Weather"))
        switch("weather",t("Météo · Open-Meteo","Weather · Open-Meteo"),weather.consent && !a.demo,weather.consentText()) {on->
            if(on) weather.enable() else {weather.disable();a.draw()}
        }
        if(weather.consent && !a.demo) {
            action("weather:city",t("Ville","City"),weather.place.name) {weather.cityDialog()}
            action("weather:refresh",t("Actualiser la prévision","Refresh the forecast")) {weather.refresh()}
        }
        action("weather:source",t("Ouvrir open-meteo.com","Open open-meteo.com"),description=t(
            "Données : Open-Meteo.com, licence CC BY 4.0, mises en forme par NOVA. Villes : base GeoNames (geonames.org).",
            "Data: Open-Meteo.com, CC BY 4.0 licence, formatted by NOVA. Cities: GeoNames database (geonames.org).")) {weather.openSource()}
        section("NBA")
        switch("nba-extra",t("Carte NBA Extra sur l’accueil","NBA Extra card on Home"),a.extra.enabled,
            t("La place en première position. Le guide français autorisé confirme le direct.","Shown first. The authorized French guide confirms broadcasts.")) {a.extra.showCard(it)}
        switch("nba-extra:catalog",t("Catalogue CANAL+","CANAL+ catalogue"),a.extra.catalog,
            t("Consulte la page publique CANAL+ au premier plan pour les replays. CANAL+ reçoit votre adresse IP.",
                "Reads the public CANAL+ page in the foreground for replays. CANAL+ receives your IP address.")) {a.extra.allowCatalog(it)}
        toggle("nba_live",t("Scores en direct","Live scores"),true)
        toggle("nba_final",t("Résultats finaux","Final scores"))
        toggle("nba_protect",t("Anti-spoiler intégral","Full spoiler protection"))
        toggle("nba_night",t("Nuit NBA jusqu’à 08 h","NBA night until 08:00"))
        action("nba:open",t("Accords et options NBA","NBA consents and options"),t("Page NBA","NBA page"),opens=true) {a.go("nba",restore="nba:options")}
    }

    private fun privacy() {
        toggle("private",s(R.string.n_privacy),description=t("Retire les titres de l’écran et efface l’historique local de NOVA.",
            "Removes titles from the screen and erases NOVA’s local history."),after={a.privacyChanged()})
        section(t("Images","Pictures"))
        val artwork=t("Illustrations des films et séries","Movie and series artwork")
        switch("publisher_art",artwork,prefs.getBoolean("publisher_art",false),s(R.string.n_art_notice)) {on->
            if(on) {prefs.edit().putBoolean("publisher_art",true).apply();a.art.clear();a.draw()}
            else a.menu(artwork,t("Désactiver et effacer les copies d’images ?","Turn off and erase picture copies?"),listOf(
                s(R.string.n_close) to {},t("Désactiver","Disable") to {prefs.edit().putBoolean("publisher_art",false).apply();a.privacyChanged()}))
        }
        tmdb()
    }

    private fun tmdb() {
        val tmdb=a.tmdb
        section(t("Fonds sans texte (TMDB)","Textless backdrops (TMDB)"))
        switch("tmdb",t("Fonds sans texte pour les films et séries","Textless backdrops for movies and series"),tmdb.consent,
            t("NOVA envoie à The Movie Database (TMDB) le titre des films et séries proposés sur l’accueil, pour trouver une grande image sans titre dessiné. TMDB reçoit votre adresse IP et ces titres : ni épisode, ni progression, ni compte de vos applications. Votre clé TMDB relie ces demandes à votre compte TMDB.",
                "NOVA sends The Movie Database (TMDB) the names of the movies and series offered on Home, to find a large picture without a title painted on it. TMDB receives your IP address and these names: no episode, progress or app account. Your TMDB key ties the requests to your TMDB account.")+t(" L’onglet Découvrir se sert du genre trouvé."," The Discover tab uses the genre found.")) {on->
            tmdb.enable(on);a.tmdbChanged();a.draw()
            if(on) a.read()
        }
        switch("tmdb:discover",t("Listes de l’onglet Découvrir","Lists of the Discover tab"),a.discover.seriesAllowed,
            t("NOVA demande à TMDB les séries de Netflix et Prime Video dans votre pays. Ces demandes ne contiennent aucun titre regardé.",
                "NOVA asks TMDB which series Netflix and Prime Video offer in your country. These requests hold no title you watched.")) {on->
            a.discover.allowSeries(on);a.draw()
        }
        if(a.discover.hiddenCount>0) action("tmdb:hidden",t("Reproposer les séries écartées","Offer set aside series again"),a.discover.hiddenCount.toString()) {a.discover.showHidden();a.draw()}
        val seen=t("Oublier les séries marquées « Déjà vue »","Forget series marked “Already seen”")
        if(a.discover.seenCount>0) action("tmdb:seen",seen,a.discover.seenCount.toString()) {
            a.menu(seen,t("Elles pourront être proposées de nouveau et ne compteront plus dans vos genres.","They can be offered again and no longer count in your genres."),
                listOf(s(R.string.n_close) to {},t("Oublier","Forget") to {a.discover.forgetSeen();a.draw()}))
        }
        val state=if(!tmdb.hasKey) t("Aucune","None") else when(tmdb.status) {
            "ok"->t("Acceptée","Accepted");"refused"->t("Refusée","Refused");"unreachable"->t("TMDB injoignable","TMDB unreachable")
            else->t("Enregistrée","Saved")
        }
        action("tmdb:key",t("Clé TMDB","TMDB key"),state,t("Votre clé d’API ou votre jeton de lecture (themoviedb.org, Paramètres, API). NOVA le garde sur ce téléviseur, hors de la sauvegarde, et ne le réaffiche pas.",
            "Your API key or read access token (themoviedb.org, Settings, API). NOVA keeps it on this TV, outside the backup, and never shows it again.")) {tmdbKey()}
        if(tmdb.hasKey && tmdb.consent && !a.demo) action("tmdb:test",t("Tester la clé","Test the key")) {tmdb.test()}
        if(tmdb.hasKey) action("tmdb:erase",t("Effacer la clé","Erase the key")) {
            a.menu(t("Clé TMDB","TMDB key"),t("Effacer la clé gardée sur ce téléviseur ?","Erase the key kept on this TV?"),listOf(
                s(R.string.n_close) to {},t("Effacer","Erase") to {tmdb.eraseKey();a.tmdbChanged();a.draw()}))
        }
        text((if(a.demo) t("Sans effet en démonstration. ","No effect in the demonstration. ") else
            t("Titres avec un fond trouvé : ","Titles with a backdrop found: ")+tmdb.found+". ")+
            t("Un appui long sur une carte permet de revenir à l’image de l’éditeur.","Hold a card to go back to the publisher's picture."))
        val notice="This product uses the TMDB API but is not endorsed or certified by TMDB."
        text(t("Ce produit utilise l’API TMDB sans être approuvé ni certifié par TMDB.\n$notice\nDisponibilité sur Netflix et Prime Video : JustWatch.",
            "$notice\nAvailability on Netflix and Prime Video: JustWatch."))
    }

    /** The viewer types or pastes the credential, for instance with the keyboard of a phone remote. */
    private fun tmdbKey() {
        val input=EditText(a).apply {
            setSingleLine();inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            hint=t("Clé d’API ou jeton de lecture","API key or read access token")
        }
        AlertDialog.Builder(a).setTitle(t("Clé TMDB","TMDB key")).setView(input).setPositiveButton("OK") {_,_->
            if(!a.tmdb.key(input.text.toString())) Toast.makeText(a,t("Ce texte n’a pas la forme d’une clé TMDB","This text is not shaped like a TMDB key"),Toast.LENGTH_LONG).show()
            else {a.tmdb.test();a.draw();a.read()}
        }.setNegativeButton(android.R.string.cancel,null).show()
        input.requestFocus()
    }

    private fun device() {
        opens("hardware",t("Téléviseur et compatibilité","TV and compatibility"),"diag:hardware")
        opens("lab","NOVA Quality Lab","diag:lab-screen",description=t("Écran, rendu, vidéo, performances, réseau et images, avec la provenance de chaque mesure. Motifs 3840 × 2160 et lecteur de diagnostic.",
            "Display, rendering, video, performance, network and images, with the source of every measure. 3840 × 2160 patterns and a diagnostic player."))
        opens("diagnostics","Diagnostics","diag:watch")
        if(DiscoverPreview.available) {
            toggle("discover_preview",t("Aperçu de NOVA Discover (développement)","NOVA Discover preview (development)"),false,
                t("Données synthétiques uniquement, dans les diagnostics. Aucun historique de ce téléviseur n’est lu.","Synthetic data only, in the diagnostics. No history of this television is read."))
        }
        if(NovaDemo.available) action("demo",s(R.string.n_demo_mode),onOff(a.demo)) {
            val names=listOf(R.string.n_cinema,R.string.n_empty_case,R.string.n_missing,R.string.n_denied_case,R.string.n_offline,R.string.n_slow,R.string.n_long,R.string.n_invalid)
            val actions=NovaDemo.scenarios.mapIndexed {i,mode->(names.getOrNull(i)?.let(::s) ?: NovaDemo.scenarioLabel(mode,a.resources.configuration.locales[0].language=="fr")) to {a.toggleDemo(mode)}}
            a.menu(s(R.string.n_demo_mode),"",listOf(s(R.string.n_real) to {a.toggleDemo("real")})+actions)
        }
        section("Android")
        action("stock",s(R.string.n_stock)) {
            val i=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val homes=a.packageManager.queryIntentActivities(i,0).filter {it.activityInfo.packageName!=a.packageName && it.activityInfo.exported}
            if(homes.isEmpty()) a.message(R.string.n_unavailable) else a.menu(s(R.string.n_stock),"",homes.map {info->
                info.loadLabel(a.packageManager).toString() to {
                    if(!a.launch(Intent(i).setComponent(ComponentName(info.activityInfo.packageName,info.activityInfo.name)))) a.message(R.string.n_unavailable)
                }
            })
        }
        action("defaults",s(R.string.n_default_home)) {if(!a.launch(Intent(Settings.ACTION_HOME_SETTINGS))) a.message(R.string.n_unavailable)}
        action("system",s(R.string.n_system)) {if(!a.launch(Intent(Settings.ACTION_SETTINGS))) a.message(R.string.n_unavailable)}
    }

    // Sub-panels.

    private fun historyTitle()=t("Historique local des reprises","Local viewing history")

    private fun history() {
        title.text=historyTitle()
        intro.text=t("Les titres observés sur plusieurs profils peuvent être visibles par toute personne utilisant NOVA sur ce téléviseur.",
            "Anyone using NOVA on this TV can see saved titles, including titles from different streaming profiles.")
        val history=a.history
        switch("history:enable",t("Activer l’historique local","Enable local history"),history.enabled) {on->
            if(!on) a.menu(historyTitle(),t("Désactiver et effacer les titres conservés ?","Disable and erase saved titles?"),listOf(
                s(R.string.n_close) to {},t("Désactiver et effacer","Disable and erase") to {history.enable(false);a.removeObserved()}))
            else {
                history.enable(true)
                if(a.demo) {a.toggleDemo("real");a.go("settings:history")} else {a.draw();a.read()}
            }
        }
        slider("history:days",t("Durée de conservation","Retention period"),ObservedHistory.DAYS.map {it.toString() to it.toString()+t(" jours"," days")},
            history.days.toString(),t("Réduire la durée efface les titres plus anciens.","A shorter period erases older titles."),confirm=true) {
            history.keep(it.toInt());a.draw();a.read()
        }
        slider("history:capacity",t("Titres conservés au plus","Most saved titles"),ObservedHistory.CAPACITIES.map {it.toString() to it.toString()},
            history.capacity.toString(),t("Réduire ce nombre efface les titres les plus anciens.","A lower number erases the oldest titles."),confirm=true) {
            history.resize(it.toInt());a.draw();a.read()
        }
        val published=if(a.demo || a.feed.access!=ListingStatus.READY) "—" else (a.feed.counts["eligible"] ?: 0).toString()
        text(t("Reprises actuellement publiées","Currently published titles")+"   "+published+"       "+
            t("Reprises conservées localement","Locally saved titles")+"   "+history.counts().values.sum())
        if(a.demo) text(t("L’activation quitte la démo pour lire les publications du téléviseur.","Enabling history leaves the demo to read listings on this TV."))
        if(!a.demo && a.feed.access==ListingStatus.RESTRICTED && a.checkSelfPermission("android.permission.READ_TV_LISTINGS")!=PackageManager.PERMISSION_GRANTED)
            action("history:grant",s(R.string.n_permission)) {a.requestPermissions(arrayOf("android.permission.READ_TV_LISTINGS"),1)}
        if(prefs.getBoolean("private",false)) text(t("Le mode privé suspend la conservation.","Private mode suspends retention."))
        action("history:clear",t("Effacer l’historique local","Clear local history")) {
            a.menu(historyTitle(),t("Effacer les titres enregistrés par NOVA sur ce téléviseur ?","Erase titles saved by NOVA on this TV?"),listOf(
                s(R.string.n_close) to {},t("Effacer","Erase") to {a.removeObserved()}))
        }
        opens("history:diag","Diagnostics","diag:watch")
    }

    private fun homeButton() {
        heading("Bouton Home","Home button","Android choisit l’accueil ouvert par la touche Home. Sélectionnez NOVA dans le dialogue système si le téléviseur le permet.",
            "Android routes Home. Select NOVA in the system chooser if your TV supports it.")
        val r=a.remote
        fun flag(value:Boolean)=if(value) t("Oui","Yes") else t("Non","No")
        val assist=prefs.getBoolean(NovaHomeRedirect.ACTIVE,false)
        text(when {
            r.isHome->t("Accueil Android natif","Native Android Home")
            assist && NovaHomeRedirect.connected->t("Redirection facultative active","Optional Home redirection active")
            r.holdsHomeRole->t("Rôle attribué, ouverture dirigée ailleurs","Role held, Home opens elsewhere")
            else->t("Configuration incomplète","Configuration incomplete")
        }+"\n"+t("Candidat HOME","HOME eligible")+"   "+flag(a.packageName in r.candidates)+"     ·     "+t("Titulaire du rôle HOME","Holds HOME role")+"   "+flag(r.holdsHomeRole)+
            "\n"+t("Récupération Google TV","Google TV recovery")+"   "+flag(r.stockAvailable)+"     ·     "+t("Service autorisé","Service connected")+"   "+flag(NovaHomeRedirect.connected)+
            "\n"+t("Accueil par défaut","Default Home")+"   "+(if(r.isHome) "NOVA TV" else r.defaultHome ?: "—"))
        action("home:configure",t("Choisir NOVA comme accueil","Choose NOVA as Home"),
            if(r.roleAvailable) t("Rôle Android","Android role") else t("Réglages Android","Android settings")) {r.configureHome()}
        switch("home:assist",s(R.string.n_home_assist),assist,s(R.string.n_home_assist_description)) {on->
            if(!on) {prefs.edit().remove(NovaHomeRedirect.ACTIVE).apply();a.draw()}
            else a.menu(s(R.string.n_home_assist),s(R.string.n_home_assist_description),listOf(
                s(R.string.n_close) to {},
                t("Activer et ouvrir Accessibilité","Enable and open Accessibility") to {
                    prefs.edit().putBoolean(NovaHomeRedirect.ACTIVE,true).apply()
                    if(!a.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) a.draw()
                }))
        }
        if(assist && !NovaHomeRedirect.connected) action("home:access",t("Ouvrir Accessibilité","Open Accessibility settings")) {
            a.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        action("home:test",t("Tester la destination Home","Test Home destination")) {r.testHome()}
        action("home:restore",t("Rétablir l’accueil d’origine","Restore original Home")) {prefs.edit().remove(NovaHomeRedirect.ACTIVE).apply();r.systemHome()}
        action("home:system",s(R.string.n_system)) {if(!a.launch(Intent(Settings.ACTION_SETTINGS))) a.message(R.string.n_unavailable)}
        text(t("Touche physique, démarrage et veille : à vérifier sur le téléviseur. Pour revenir au lanceur d’origine, sélectionnez-le dans les applications par défaut. Aucune autorisation d’accessibilité requise.",
            "Physical Home, boot and wake: verify on the TV. To restore the stock launcher, select it in default apps. No accessibility permission is required."))
    }

    private fun youtubeButton() {
        heading("Bouton YouTube","YouTube button","Essayez d’abord le bouton du fabricant. L’apprentissage associe une touche programmable reçue dans NOVA à l’application YouTube officielle.",
            "Try the manufacturer's shortcut first. Learning maps a programmable key received inside NOVA to the official YouTube app.")
        val r=a.remote
        val installed=a.packageManager.getLeanbackLaunchIntentForPackage(NovaRemoteSetup.YOUTUBE)!=null || a.packageManager.getLaunchIntentForPackage(NovaRemoteSetup.YOUTUBE)!=null
        action("youtube:test",t("Tester YouTube","Test YouTube"),if(installed) t("Disponible","Available") else t("Indisponible","Unavailable")) {a.launchApp(NovaRemoteSetup.YOUTUBE)}
        action("youtube:learn",t("Apprendre une touche","Learn a key"),r.mapping ?: t("Commande native","Native shortcut")) {r.learn()}
        if(r.learning) text(t("Appuyez sur une touche couleur, F1–F12 ou vidéo programmable. Sans événement reçu, essayez une autre touche ou appuyez sur Retour.",
            "Press a color, F1–F12 or programmable video key. If no event arrives, try another key or press Back."))
        action("youtube:restore",t("Supprimer l’association","Remove mapping")) {r.native()}
    }

    private fun shortcuts() {
        heading("Raccourcis","Shortcuts","123 ouvre NOVA Zapping ou le pavé, et Guide ouvre les programmes, lorsque NOVA reçoit la touche.",
            "123 opens NOVA Zapping or the keypad, and Guide opens the schedule, when NOVA receives the key.")
        action("shortcut:learn",t("Apprendre une touche","Learn a key")) {a.remote.learn()}
        if(a.remote.learning) text(t("Appuyez sur la touche à associer.","Press the key to assign."))
        for(pref in a.remote.assigned) action(pref,pref.substringAfter(":"),a.remote.label(prefs.getString(pref,"native") ?: "native")) {a.remote.manage(pref)}
    }
}
