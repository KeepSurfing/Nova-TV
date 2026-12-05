package dev.plume

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Rect
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal class NovaPanels(private val a: NovaHomeActivity):NovaSectionPage {
    private val u=a.ui
    private val prefs=a.prefs
    private fun t(id: Int)=a.getString(id)
    private val tabs=ArrayList<View>()
    private val rows=ArrayList<List<View>>()
    private lateinit var content: LinearLayout
    private lateinit var scroller: ScrollView
    fun show() {
        u.setBackgroundColor(NovaDesign.obsidian)
        u.place(u,u.art().apply { setImageResource(R.drawable.nova_wall); alpha=.32f },0,0,1920,1080)
        tabs+=novaHeader(a)
        val title=when(a.page) { "nba"->R.string.n_nba; "apps"->R.string.n_apps; else->R.string.n_settings }
        val heading=when(a.page){
            "settings:history"->historyTitle()
            "settings:homebutton"->a.words("Bouton Home","Home button")
            "settings:shortcuts"->a.words("Raccourcis","Shortcuts")
            "settings:youtube"->a.words("Bouton YouTube","YouTube button")
            "settings:zapping"->"NOVA Zapping"
            else->t(title)
        }
        u.place(u,u.label(heading,66,NovaDesign.pearl,"sans-serif-light"),76,158,1730,86)
        // The list is cut below the title, and below the filters on the applications page. It runs to the bottom edge.
        val library=a.page=="apps"
        val top=if(library) 353 else 276
        val headroom=u.px(if(library) 20 else 10)
        val footroom=u.px(69)
        scroller=object:ScrollView(a) {
            // The framework brings a focused view flush with an edge, where the cut would take its enlargement
            // or the name under an application tile.
            override fun computeScrollDeltaToGetChildRectOnScreen(rect: Rect)=
                super.computeScrollDeltaToGetChildRectOnScreen(Rect(rect.left,rect.top-headroom,rect.right,rect.bottom+footroom))
        }.apply { isVerticalScrollBarEnabled=false; clipChildren=false; clipToPadding=false; isFocusable=false; setPadding(u.px(28),headroom,u.px(28),u.px(20)) }
        content=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL; clipChildren=false; clipToPadding=false; setPadding(0,0,0,footroom) }
        scroller.addView(content)
        // A plain frame clips its child, here to the bounds of the scroller: NOVA frames do not.
        u.place(u,FrameLayout(a).apply { addView(scroller,-1,-1) },48,top,1824,1080-top)
        when(a.page) {
            "settings:history" -> historySettings()
            "settings:homebutton" -> homeButton()
            "settings:shortcuts" -> {
                row("shortcut:learn",a.words("Apprendre une touche","Learn a key")) {a.remote.learn()}
                if(a.remote.learning) line(a.words("Appuyez sur la touche à associer.","Press the key to assign."))
                line(a.words("123 ouvre NOVA Zapping ou le pavé, et Guide ouvre les programmes, lorsque NOVA reçoit la touche.","123 opens NOVA Zapping or the keypad, and Guide opens the schedule, when NOVA receives the key."))
                for(pref in a.remote.assigned) row(pref,pref.substringAfter(":"),a.remote.label(prefs.getString(pref,"native") ?: "native")) {a.remote.manage(pref)}
            }
            "settings:youtube" -> youtubeButton()
            "settings:zapping" -> zappingSettings()
            "apps" -> library()
            else -> settings()
        }
        link()
    }
    override fun enter(tabs: List<View>) {
        this.tabs.clear();this.tabs+=tabs
        // A page entered from the menu starts at its top, as a newly built one does.
        if(a.focusKey?.startsWith("nav:")!=false) scroller.scrollTo(0,0)
        link()
    }
    private fun link() {
        u.linkRows(listOf(tabs)+rows)
        u.focus(a.focusKey,rows.firstOrNull()?.firstOrNull() ?: tabs.first { it.tag=="nav:"+a.page })
    }
    private fun line(text: String) {
        val label=u.label(text,26,NovaDesign.muted,lines=3)
        content.addView(label,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=u.px(24) })
    }
    private fun row(key: String, name: String, value: String="", action: () -> Unit) {
        val box=u.frame().apply { background=u.shape(if(prefs.getBoolean("glass",false)) 0x8A415366.toInt() else NovaDesign.slate,14) }
        u.place(box,u.label(name,27),25,0,790,72)
        u.place(box,u.label(value,24,NovaDesign.muted).apply { gravity=Gravity.END or Gravity.CENTER_VERTICAL },820,0,375,72)
        u.interactive(box,key,14,lift=false,click=action)
        box.contentDescription=listOf(name,value).filter(String::isNotBlank).joinToString(", ")
        content.addView(box,LinearLayout.LayoutParams(u.px(1220),u.px(72)).apply { bottomMargin=u.px(13) }); rows+=listOf(box)
    }
    private fun library() {
        val filters=listOf("all" to a.words("Installées","Installed"),"favorites" to t(R.string.n_favorites),
            "recent" to a.words("Récentes","Recent"),"video" to a.words("Vidéo","Video"),"games" to a.words("Jeux","Games"),
            "hidden" to a.words("Masquées","Hidden"),"search" to a.words("Rechercher","Search"))
        val filterRow=LinearLayout(a)
        val chips=filters.map { (key,label) ->
            u.button(label,"library:"+key,primary=a.libraryFilter==key,lift=false) {
                if(key=="search") {
                    val input=EditText(a).apply { setSingleLine(); setText(a.libraryQuery); selectAll() }
                    android.app.AlertDialog.Builder(a).setTitle(label).setView(input).setPositiveButton("OK") { _,_ ->
                        a.libraryQuery=input.text.toString().trim(); a.libraryFilter=key; a.draw()
                    }.setNegativeButton(android.R.string.cancel,null).show()
                } else { a.libraryFilter=key; a.draw() }
            }.also { filterRow.addView(it,LinearLayout.LayoutParams(u.px(if(key=="favorites") 282 else 192),u.px(55)).apply { rightMargin=u.px(16) }) }
        }
        // The filters stay in place above the scrolled grid.
        u.place(u,filterRow,76,286,1768,55); rows+=chips
        val hidden=prefs.getStringSet("apps_hidden",emptySet()).orEmpty()
        val visible=a.orderedApps().filter { it.pkg !in hidden }
        val list=when(a.libraryFilter) {
            "hidden"->a.apps.filter { it.pkg in hidden }
            "favorites"->a.favoriteApps()
            "recent"->prefs.getString("recent_apps","").orEmpty().split('|').mapNotNull { id -> visible.find { it.pkg==id } }
            "search"->visible.filter { it.label.contains(a.libraryQuery,true) }
            "video"->visible.filter { it.category==android.content.pm.ApplicationInfo.CATEGORY_VIDEO || it.pkg in preferredPackages || it.pkg=="com.google.android.youtube.tv" }
            "games"->visible.filter { it.category==android.content.pm.ApplicationInfo.CATEGORY_GAME }
            else->visible
        }
        if(list.isEmpty()) line(t(R.string.n_no_apps))
        val cols=when(prefs.getString("layout","cinema")) { "compact"->6; "balanced"->5; else->4 }
        val width=(1768-(cols-1)*28)/cols
        val height=width*9/16
        val labels=prefs.getString("tile_labels","focus")
        for(group in list.chunked(cols)) {
            val strip=LinearLayout(a).apply { clipToPadding=false; clipChildren=false }
            val tiles=group.map { app ->
                val wrap=u.frame()
                val card=appTile(a,app,width,height,false); u.place(wrap,card,0,0,width,height)
                val label=u.label(app.label,22,NovaDesign.muted).apply { gravity=Gravity.CENTER; visibility=if(labels=="always") View.VISIBLE else View.INVISIBLE }
                u.place(wrap,label,0,height+7,width,34)
                val original=card.onFocusChangeListener
                card.setOnFocusChangeListener { view,f -> original?.onFocusChange(view,f); label.visibility=if(f || labels=="always") View.VISIBLE else View.INVISIBLE }
                strip.addView(wrap,LinearLayout.LayoutParams(u.px(width),u.px(height+44)).apply { rightMargin=u.px(28) }); card
            }
            content.addView(strip,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=u.px(15) }); rows+=tiles
        }
    }
    private fun historyTitle()=a.words("Historique local des reprises","Local viewing history")
    private fun historySettings() {
        val history=a.history
        val enabled=history.enabled
        line(a.words("Les titres observés sur plusieurs profils peuvent être visibles par toute personne utilisant NOVA sur ce téléviseur.",
            "Anyone using NOVA on this TV can see saved titles, including titles from different streaming profiles."))
        row("history:enable",a.words("Activer l’historique local","Enable local history"),t(if(enabled) R.string.nova_enabled else R.string.nova_disabled)) {
            if(enabled) a.menu(historyTitle(),a.words("Désactiver et effacer les titres conservés ?","Disable and erase saved titles?"),listOf(
                t(R.string.n_close) to {},a.words("Désactiver et effacer","Disable and erase") to {history.enable(false);a.removeObserved()}))
            else {
                history.enable(true)
                if(a.demo){a.toggleDemo("real");a.go("settings:history")} else {a.draw();a.read()}
            }
        }
        val duration=a.words("Durée de conservation","Retention period")
        row("history:days",duration,history.days.toString()+a.words(" jours"," days")){
            a.menu(duration,"",ObservedHistory.DAYS.map {n->n.toString()+a.words(" jours"," days") to {history.keep(n);a.draw();a.read()}})
        }
        val maximum=a.words("Nombre maximal de contenus conservés","Maximum saved titles")
        row("history:capacity",maximum,history.capacity.toString()){
            a.menu(maximum,"",ObservedHistory.CAPACITIES.map {n->n.toString() to {history.resize(n);a.draw();a.read()}})
        }
        val published=if(a.demo || a.feed.access!=ListingStatus.READY) "—" else (a.feed.counts["eligible"] ?: 0).toString()
        line(a.words("Reprises actuellement publiées","Currently published titles")+"   "+published+"       "+
            a.words("Reprises conservées localement","Locally saved titles")+"   "+history.counts().values.sum())
        if(a.demo) line(a.words("L’activation quitte la démo pour lire les publications du téléviseur.","Enabling history leaves the demo to read listings on this TV."))
        if(!a.demo && a.feed.access==ListingStatus.RESTRICTED && a.checkSelfPermission("android.permission.READ_TV_LISTINGS")!=PackageManager.PERMISSION_GRANTED)
            row("history:grant",t(R.string.n_permission)){a.requestPermissions(arrayOf("android.permission.READ_TV_LISTINGS"),1)}
        if(prefs.getBoolean("private",false)) line(a.words("Le mode privé suspend la conservation.","Private mode suspends retention."))
        row("history:clear",a.words("Effacer l’historique local","Clear local history")) {
            a.menu(historyTitle(),a.words("Effacer les titres enregistrés par NOVA sur ce téléviseur ?","Erase titles saved by NOVA on this TV?"),listOf(
                t(R.string.n_close) to {},a.words("Effacer","Erase") to {a.removeObserved()}))
        }
        row("history:diag","Diagnostics"){a.go("diag:watch")}
    }
    private fun homeButton(){
        val r=a.remote
        line(a.words("Android choisit l’accueil ouvert par la touche Home. Sélectionnez NOVA dans le dialogue système si le téléviseur le permet.",
            "Android routes Home. Select NOVA in the system chooser if your TV supports it."))
        fun flag(value:Boolean)=if(value)a.words("Oui","Yes") else a.words("Non","No")
        val assist=prefs.getBoolean(NovaHomeRedirect.ACTIVE,false)
        val status=when {
            r.isHome->a.words("Accueil Android natif","Native Android Home")
            assist && NovaHomeRedirect.connected->a.words("Redirection facultative active","Optional Home redirection active")
            r.holdsHomeRole->a.words("Rôle attribué, ouverture dirigée ailleurs","Role held, Home opens elsewhere")
            else->a.words("Configuration incomplète","Configuration incomplete")
        }
        line(status)
        line(a.words("Candidat HOME","HOME eligible")+"   "+flag(a.packageName in r.candidates)+"     ·     "+a.words("Titulaire du rôle HOME","Holds HOME role")+"   "+flag(r.holdsHomeRole))
        line(a.words("Récupération Google TV","Google TV recovery")+"   "+flag(r.stockAvailable)+"     ·     "+a.words("Service autorisé","Service connected")+"   "+flag(NovaHomeRedirect.connected))
        line(a.words("Touche physique, démarrage et veille : à vérifier sur le téléviseur","Physical Home, boot and wake: verify on the TV"))
        line(a.words("Accueil par défaut","Default Home")+"   "+(if(r.isHome) "NOVA TV" else r.defaultHome ?: "—"))
        row("home:configure",a.words("Choisir NOVA comme accueil","Choose NOVA as Home"),
            if(r.roleAvailable) a.words("Rôle Android","Android role") else a.words("Réglages Android","Android settings")){r.configureHome()}
        row("home:assist",t(R.string.n_home_assist),flag(assist)) {
            if(assist){prefs.edit().remove(NovaHomeRedirect.ACTIVE).apply();a.draw()}
            else a.menu(t(R.string.n_home_assist),t(R.string.n_home_assist_description),listOf(
                t(R.string.n_close) to {},
                a.words("Activer et ouvrir Accessibilité","Enable and open Accessibility") to {
                    prefs.edit().putBoolean(NovaHomeRedirect.ACTIVE,true).apply()
                    if(!a.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) a.draw()
                }))
        }
        if(assist && !NovaHomeRedirect.connected)row("home:access",a.words("Ouvrir Accessibilité","Open Accessibility settings")){
            a.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        row("home:test",a.words("Tester la destination Home","Test Home destination")){r.testHome()}
        row("home:restore",a.words("Rétablir l’accueil d’origine","Restore original Home")){prefs.edit().remove(NovaHomeRedirect.ACTIVE).apply();r.systemHome()}
        row("home:system",t(R.string.n_system)){if(!a.launch(Intent(Settings.ACTION_SETTINGS))) a.message(R.string.n_unavailable)}
        line(a.words("Pour revenir au lanceur d’origine, sélectionnez-le dans les applications par défaut. Aucune autorisation d’accessibilité requise.",
            "To restore the stock launcher, select it in default apps. No accessibility permission is required."))
    }
    private fun zappingSettings(){
        fun choice(key:String,name:String,options:List<Pair<String,String>>) {
            val value=prefs.getString(key,null)?.takeIf {stored->options.any {it.first==stored}} ?: options.first().first
            row(key,name,options.first {it.first==value}.second) {
                a.menu(name,"",options.map {(id,label)->(label+if(id==value) "  ✓" else "") to {prefs.edit().putString(key,id).apply();a.draw()}})
            }
        }
        fun toggle(key:String,name:String,default:Boolean,on:String=t(R.string.nova_enabled)) {
            val value=prefs.getBoolean(key,default)
            row(key,name,if(value) on else t(R.string.nova_disabled)) {prefs.edit().putBoolean(key,!value).apply();a.draw()}
        }
        choice("zap_key",a.words("Comportement de la touche 123","123 key action"),listOf(
            "zap" to a.words("Zapping cinématographique","Cinematic zapping"),"pad" to a.words("Pavé numérique","Number pad")))
        choice("zap_start",a.words("Chaîne sélectionnée à l’ouverture","Channel selected on opening"),listOf(
            "recent" to a.words("Actuelle ou dernière connue","Current or last known"),"first" to a.words("Première chaîne","First channel")))
        toggle("zap_accel",a.words("Défilement accéléré","Accelerated scrolling"),true)
        toggle("zap_jump",a.words("Navigation rapide","Quick navigation"),true,a.words("Haut/Bas : saut de 5","Up/Down: jump 5"))
        toggle("zap_wrap",a.words("Carrousel circulaire","Circular row"),false)
        choice("zap_info",a.words("Informations des programmes","Programme information"),listOf(
            "full" to a.words("En cours et à suivre","Now and next"),"compact" to a.words("Affichage compact","Compact display")))
        row("zap:open",a.words("Ouvrir NOVA Zapping","Open NOVA Zapping")) {a.zapping.show()}
        line(a.words("Gauche/Droite : parcourir · maintenir : accélérer · OK : regarder · 123 ou OK maintenu : pavé numérique · Retour : fermer",
            "Left/Right: browse · hold: faster · OK: watch · 123 or hold OK: number pad · Back: close"))
    }
    private fun youtubeButton(){
        val r=a.remote
        line(a.words("Essayez d’abord le bouton du fabricant. L’apprentissage associe une touche programmable reçue dans NOVA à l’application YouTube officielle.",
            "Try the manufacturer's shortcut first. Learning maps a programmable key received inside NOVA to the official YouTube app."))
        val installed=a.packageManager.getLeanbackLaunchIntentForPackage(NovaRemoteSetup.YOUTUBE)!=null || a.packageManager.getLaunchIntentForPackage(NovaRemoteSetup.YOUTUBE)!=null
        row("youtube:test",a.words("Tester YouTube","Test YouTube"),if(installed) a.words("Disponible","Available") else a.words("Indisponible","Unavailable")){a.launchApp(NovaRemoteSetup.YOUTUBE)}
        row("youtube:learn",a.words("Apprendre une touche","Learn a key"),r.mapping ?: a.words("Commande native","Native shortcut")){r.learn()}
        if(r.learning) line(a.words("Appuyez sur une touche couleur, F1–F12 ou vidéo programmable. Sans événement reçu, essayez une autre touche ou appuyez sur Retour.",
            "Press a color, F1–F12 or programmable video key. If no event arrives, try another key or press Back."))
        row("youtube:restore",a.words("Supprimer l’association","Remove mapping")){r.native()}
    }
    private fun settings() {
        fun toggle(key: String, label: Int, default: Boolean=false, after: () -> Unit={a.draw()}) {
            val v=prefs.getBoolean(key,default)
            row(key,t(label),t(if(v) R.string.nova_enabled else R.string.nova_disabled)) { prefs.edit().putBoolean(key,!v).apply(); after() }
        }
        row("history",historyTitle(),t(if(a.history.enabled) R.string.nova_enabled else R.string.nova_disabled)){a.go("settings:history")}
        row("diagnostics","Diagnostics") { a.go("diag:watch") }
        row("weather",a.words("Météo · Aujourd’hui","Weather · Today"),t(if(a.weather.consent) R.string.nova_enabled else R.string.nova_disabled)){a.weather.menu()}
        row("nba-extra","NBA Extra",t(if(a.extra.enabled) R.string.nova_enabled else R.string.nova_disabled)){a.extra.settings()}
        row("hardware",a.words("Téléviseur et compatibilité","TV and compatibility")){a.go("diag:hardware")}
        row("television",a.words("Télévision","Television"),"NOVA Live") { a.go("tv:settings") }
        row("remote",a.words("Télécommande","Remote control")) { a.go("tv:remote") }
        row("zapping","NOVA Zapping",a.words("Touche 123","123 key")) { a.go("settings:zapping") }
        row("language",t(R.string.n_language),if(prefs.getString("language","fr")=="en") "English" else "Français") {
            a.menu(t(R.string.n_language),"",listOf("Français" to { prefs.edit().putString("language","fr").apply(); a.recreate() },
                "English" to { prefs.edit().putString("language","en").apply(); a.recreate() }))
        }
        row("theme",t(R.string.n_theme),t(if (prefs.getBoolean("glass",false)) R.string.n_glass else R.string.n_obsidian)) {
            prefs.edit().putBoolean("glass",!prefs.getBoolean("glass",false)).apply(); a.draw()
        }
        toggle("reduced",R.string.n_motion); toggle("clock",R.string.n_clock,true)
        toggle("private",R.string.n_privacy,after={a.privacyChanged()})
        val privacy=a.words("Confidentialité","Privacy")
        val artwork=a.words("Illustrations des films et séries","Movie and series artwork")
        row("publisher_art",privacy,artwork) {
            a.menu(privacy,"",listOf(artwork to {
                if(prefs.getBoolean("publisher_art",false)) a.menu(artwork,t(R.string.n_art_notice),listOf(
                    a.words("Désactiver","Disable") to { prefs.edit().putBoolean("publisher_art",false).apply(); a.privacyChanged() },
                    t(R.string.n_close) to {}))
                else a.artConsent()
            }))
        }
        fun choices(key: String,name: String,options: List<Pair<String,String>>) {
            val value=prefs.getString(key,options.first().first)
            row(key,name,options.firstOrNull { it.first==value }?.second.orEmpty()) {
                a.menu(name,"",options.map { (id,label) -> label to { prefs.edit().putString(key,id).apply(); a.art.clear(); a.draw(); if(key=="history_limit") a.read() } })
            }
        }
        val appearance=a.words("Apparence","Appearance")
        val behavior=a.words("Comportement du fond dynamique","Dynamic background behavior")
        val intensity=a.words("Assombrissement","Dimming")
        fun appearanceChoice(key:String,label:String,values:List<Pair<String,String>>) {
            // A stored choice that no longer exists counts as the first one.
            val current=prefs.getString(key,null)?.takeIf { stored->values.any { it.first==stored } } ?: values.first().first
            a.menu(label,"",values.map { (id,text)->(text+if(id==current) "  ✓" else "") to {
                prefs.edit().putString(key,id).apply();a.go("home")
                a.ui.findViewWithTag<View>("card:"+a.selected?.stableKey)?.requestFocus()
            } })
        }
        row("appearance",appearance) { a.menu(appearance,"",listOf(
            a.words("Fond cinématographique","Cinematic background") to {a.go("settings:cinema")},
            a.words("Fonds d’écran","Wallpapers") to {a.go("settings:walls")},
            behavior to { appearanceChoice("cinema_behavior",behavior,listOf(
                "focus" to a.words("Pendant la sélection d’un contenu","While selecting content"),
                "wall" to a.words("Toujours utiliser mon fond d’écran","Always use wallpaper"))) },
            intensity to { appearanceChoice("cinema_dim",intensity,listOf("balanced" to a.words("Équilibré","Balanced"),
                "light" to a.words("Léger","Light"),"strong" to a.words("Prononcé","Strong"))) })) }
        choices("clock_size",a.words("Taille de l’horloge","Clock size"),listOf("large" to a.words("Grande","Large"),"normal" to "Normal","xl" to "XL"))
        row("clock_date",a.words("Afficher la date","Show date"),if(prefs.getBoolean("clock_date",true)) "✓" else "○") {
            prefs.edit().putBoolean("clock_date",!prefs.getBoolean("clock_date",true)).apply(); a.draw()
        }
        val watching=a.words("Continuer à regarder","Continue watching")
        val home=a.words("Accueil","Home")
        val visible=a.words("Nombre de cartes visibles","Visible card count")
        val retained=a.words("Nombre d’éléments conservés","Retained entry count")
        fun selectCount(key:String,title:String,values:List<String>,default:String) {
            val current=prefs.getString(key,default)
            a.menu(title,"",values.map { id ->
                val label=if(id=="auto") a.words("Automatique","Automatic") else id
                (label+if(id==current) "   ✓" else "") to {
                    prefs.edit().putString(key,id).apply()
                    if(key=="history_limit") a.read() else a.draw()
                }
            })
        }
        row("home",home,watching) {
            a.menu(home,"",listOf(watching to {
                a.menu(watching,"",listOf(
                    visible to { selectCount("visible_cards",visible,listOf("auto","3","4","5","6"),"auto") },
                    retained to { selectCount("history_limit",retained,listOf("6","12","24"),"12") },
                    historyTitle() to {a.go("settings:history")}))
            }))
        }
        choices("layout",a.words("Densité de présentation","Layout density"),listOf("cinema" to a.words("Cinéma","Cinema"),"balanced" to a.words("Équilibrée","Balanced"),"compact" to "Compact"))
        choices("quality",a.words("Qualité graphique","Graphics quality"),listOf("auto" to "Auto","performance" to "Performance","quality" to a.words("Qualité","Quality")))
        choices("tile_labels",a.words("Noms des applications","Application labels"),listOf("focus" to a.words("Au focus","On focus"),"always" to a.words("Sous les vignettes","Below tiles")))
        row("restore",t(R.string.n_restore)) { val k=if(a.demo) "demo_hidden" else "hidden"; prefs.edit().remove(k).remove(hiddenOrderKey(k)).apply(); a.read(); a.message(R.string.n_restored) }
        row("refresh",t(R.string.n_refresh)) { a.read(); a.go("home") }
        if (!a.demo && a.checkSelfPermission("android.permission.READ_TV_LISTINGS")!=PackageManager.PERMISSION_GRANTED)
            row("permission",t(R.string.n_permission)) { a.requestPermissions(arrayOf("android.permission.READ_TV_LISTINGS"),1) }
        if (NovaDemo.available) row("demo",t(R.string.n_demo_mode),t(if(a.demo) R.string.nova_enabled else R.string.nova_disabled)) {
            val names=listOf(R.string.n_cinema,R.string.n_empty_case,R.string.n_missing,R.string.n_denied_case,R.string.n_offline,R.string.n_slow,R.string.n_long,R.string.n_invalid)
            val actions=NovaDemo.scenarios.mapIndexed { i,mode -> (names.getOrNull(i)?.let(::t) ?: NovaDemo.scenarioLabel(mode,a.resources.configuration.locales[0].language=="fr")) to { a.toggleDemo(mode) } }
            a.menu(t(R.string.n_demo_mode),"",listOf(t(R.string.n_real) to { a.toggleDemo("real") })+actions)
        }
        row("stock",t(R.string.n_stock)) {
            val i=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val homes=a.packageManager.queryIntentActivities(i,0).filter { it.activityInfo.packageName!=a.packageName && it.activityInfo.exported }
            if(homes.isEmpty()) a.message(R.string.n_unavailable) else a.menu(t(R.string.n_stock),"",homes.map { info ->
                info.loadLabel(a.packageManager).toString() to { if(!a.launch(Intent(i).setComponent(ComponentName(info.activityInfo.packageName,info.activityInfo.name)))) a.message(R.string.n_unavailable) }
            })
        }
        row("defaults",t(R.string.n_default_home)) { if (!a.launch(Intent(Settings.ACTION_HOME_SETTINGS))) a.message(R.string.n_unavailable) }
        row("system",t(R.string.n_system)) { if (!a.launch(Intent(Settings.ACTION_SETTINGS))) a.message(R.string.n_unavailable) }
    }
}
