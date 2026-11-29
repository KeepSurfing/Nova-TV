package dev.plume

import android.content.*
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.view.*
import android.widget.*
import java.text.DateFormat
import java.util.Date

/** Local, explicitly opened report. Only package names, counts, protocol names and reason codes leave this View. */
internal class NovaDiagnostics(private val a:NovaHomeActivity) {
    private val u=a.ui
    private fun t(f:String,e:String)=a.words(f,e)
    private fun whenAt(ms:Long)=if(ms<=0) "—" else DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.MEDIUM,a.resources.configuration.locales[0]).format(Date(ms))
    private fun yes(v:Boolean)=if(v) t("Oui","Yes") else t("Non","No")
    private val labels=listOf("watch" to t("Continuer à regarder","Continue watching"),"art" to t("Illustrations","Artwork"),
        "nba" to "NBA","display" to t("Affichage","Display"),"apps" to t("Applications","Apps"))
    private val section=a.page.substringAfter(':')
    private val counts=a.feed.counts
    private fun count(k:String)=counts[k] ?: 0
    private fun status(s:ListingStatus)=when(s) {
        ListingStatus.READY -> t("Lecture réussie","Read succeeded"); ListingStatus.EMPTY -> t("Aucune ligne","Empty")
        ListingStatus.RESTRICTED -> t("Accès refusé","Permission denied"); ListingStatus.UNAVAILABLE -> t("Fournisseur indisponible","Provider unavailable")
        ListingStatus.PRIVATE -> t("Historique masqué","History hidden"); ListingStatus.OFFLINE -> t("Hors ligne","Offline")
    }
    private fun reason(k:String)=when(k) {
        "opt_in"->t("Consentement requis","Consent needed");"io","network"->t("Erreur réseau ou lecture","Network or read error")
        "permission","owner"->t("Accès refusé","Access denied");"absent"->t("Champ absent","Missing field")
        "format","decode","mime"->t("Format illisible","Unreadable format")+" ($k)";"destination","scheme","redirect"->t("Adresse refusée","Address rejected")+" ($k)"
        "too_large","dimensions"->t("Image trop grande","Oversized image");"ok"->"OK";"unreadable"->t("Source illisible","Unreadable source")
        "live"->t("Direct","Live");"media_type"->t("Type promotionnel ou hors vidéo","Non-resumable media type")
        "no_resume","no_position"->t("Reprise non établie","No resume evidence");"completed","superseded"->t("Terminé ou remplacé","Completed or superseded")
        "watchlist"->t("Liste à voir","Watchlist");"hidden","dismissed"->t("Masqué","Hidden");"missing_identity"->t("Titre ou source absent","Missing title or source");else->k
    }
    private val lines=mutableListOf<Pair<String,String>>()
    private fun add(label:String,value:Any?) {lines+=label to (value?.toString() ?: "—")}
    private fun collect() {
        val f=a.feed
        when(section) {
            "watch"->{
                val granted=a.checkSelfPermission("android.permission.READ_TV_LISTINGS")==PackageManager.PERMISSION_GRANTED
                add(t("Permission TV","TV permission"),yes(granted)+"   ·   "+status(f.watchAccess))
                add(t("Dernière requête / réussie","Last query / successful"),whenAt(f.checked)+"   /   "+whenAt(a.lastProviderSuccess))
                add(t("Watch Next brut / chaînes / programmes de reprise","Raw Watch Next / channels / resume programs"),"${count("watch")}   /   ${count("channels")}   /   ${count("preview")}")
                add("CONTINUE   /   NEXT   /   NEW   /   WATCHLIST",(0..3).joinToString("   /   "){ count("type:"+it).toString() })
                add(t("Normalisés / admissibles / retenus / visibles","Normalized / eligible / retained / visible"),
                    listOf(count("normalized"),count("eligible"),f.items.size,minOf(f.items.size,visibleCards(a.prefs.getString("visible_cards","auto"),a.prefs.getString("layout","cinema")))).joinToString("  /  "))
                add(t("Rejets / doublons / suivants différés","Rejected / duplicates / deferred next"),
                    listOf(counts.filterKeys { it.startsWith("reject:") }.values.sum(),count("duplicates"),count("pending_next")).joinToString("  /  "))
                if(f.stale) add(t("Historique","History"),t("Dernière lecture en mémoire","Last successful data in memory"))
                val packages=(counts.keys.filter { it.startsWith("watch:") || it.startsWith("preview:") }.map { it.substringAfter(':') }+
                    a.apps.filter { it.label.contains("Netflix",true) || it.label.contains("Prime Video",true) }.map { it.pkg }+preferredPackages.take(2)).distinct()
                packages.filter { it.matches(Regex("[a-zA-Z0-9_.]{1,180}")) }.forEach { pkg->
                    val watch=if(!a.demo && f.watchAccess==ListingStatus.READY) count("watch:$pkg").toString() else "?"
                    add(pkg,t("Brut WN / aperçu / admissible / retenu","Raw WN / preview / eligible / retained")+"   $watch / ${count("preview:$pkg")} / ${count("eligible:$pkg")} / ${count("retained:$pkg")}")
                    counts.filterKeys { it.startsWith("why:$pkg:") }.forEach { (k,v)->add("    "+reason(k.substringAfterLast(':')),v) }
                }
                counts.filterKeys { it.startsWith("reject:") }.forEach { (k,v)->add(reason(k.substringAfter(':')),v) }
            }
            "art"->{
                add(t("Illustrations HTTPS","HTTPS artwork"),yes(a.online))
                val traces=a.art.traces.snapshot()
                f.items.take(6).forEachIndexed { i,p->
                    add("#${i+1}  "+a.platform(p),t("Miniature / affiche / fond / logo","Thumbnail / poster / backdrop / logo")+"   "+
                        listOf(p.thumbnail,p.poster,p.backdrop,p.logo).joinToString(" / ") { if(it==null) "—" else "✓" })
                    for(role in listOf("card","hero")) {
                        val r=traces[p.stableKey+"|"+role]
                        add(if(role=="hero") t("Fond cinéma","Hero") else t("Carte","Card"),r?.let {
                            listOfNotNull(it.scheme,reason(it.result),it.size,if(it.cache) "cache" else null,it.previous?.let(::reason)).joinToString(" · ")
                        } ?: t("Pas encore demandé","Not requested yet"))
                    }
                }
                if(f.items.isEmpty()) add(t("Éléments retenus","Retained entries"),0)
            }
            "nba"->{
                val n=a.nba; val g=n.guide.state; val now=System.currentTimeMillis()
                add("ESPN",yes(n.consent)+" · "+whenAt(n.board.saved)+" · "+if(n.board.failed) t("Erreur","Error") else if(n.board.stale) "cache" else "—")
                add("TV Sports · France",yes(n.guideEnabled)+" · "+reason(g.status)); add(t("Dernière grille / fraîche","Last guide / fresh"),whenAt(g.saved)+" · "+yes(g.fresh(now)))
                add(t("Émissions / entrées identifiées","Listings / identified entries"),"${g.data.total} / ${g.data.entries.size}")
                val found=n.board.games.count { n.broadcasts(it).isNotEmpty() }
                add(t("Matchs / confirmés / sans diffusion","Games / matched / unresolved"),"${n.board.games.size} / $found / ${n.board.games.size-found}")
                add(t("Correspondance","Matching"),when { a.demo->t("Simulation","Fixture"); !n.guideEnabled->t("Guide désactivé","Guide disabled")
                    !g.fresh(now)->t("Grille absente ou expirée","Missing or expired feed"); g.data.entries.isEmpty()->t("Aucune affiche identifiable","No identifiable fixtures")
                    else->t("Deux équipes + horaire à 15 min près","Both teams + tipoff within 15 min") })
            }
            "display"->{
                val d=a.windowManager.defaultDisplay; val m=d.mode; val metrics=a.resources.displayMetrics
                add(t("Mode actif","Active mode"),"${m.physicalWidth} × ${m.physicalHeight} · ${m.refreshRate} Hz")
                add(t("Écran logique","Logical display"),"${metrics.widthPixels} × ${metrics.heightPixels} · ${metrics.densityDpi} dpi")
                add(t("Fenêtre / racine","Window / root"),"${a.window.decorView.width} × ${a.window.decorView.height} / ${u.px(1920)} × ${u.px(1080)}")
                add(t("Qualité / densité","Quality / layout"),a.prefs.getString("quality","auto")+" / "+a.prefs.getString("layout","cinema"))
            }
            else->{
                add(t("Applications / favoris","Apps / favorites"),"${a.apps.size} / ${a.favoriteApps().size}")
                if(NovaDemo.available) for(app in a.apps.take(100)) add(app.label,app.pkg+" · "+app.kind.name)
            }
        }
    }
    fun show() {
        collect()
        u.setBackgroundColor(NovaDesign.obsidian);val rows=mutableListOf<List<View>>();rows+=novaHeader(a)
        u.place(u,u.label("Diagnostics",62,NovaDesign.pearl,"sans-serif-light"),76,139,760,78)
        val device="NOVA 0.3.0  ·  Android ${Build.VERSION.RELEASE}"+(if(NovaDemo.available) "  ·  "+Build.MODEL else "")+if(a.demo) "  ·  "+t("Démo","Demo") else ""
        u.place(u,u.label(device,23,NovaDesign.muted),77,222,1750,40)
        val tabs=labels.mapIndexed { i,(key,label)->u.button(label,"diag:"+key,primary=key==section,lift=false) { a.go("diag:"+key) }.also {
            u.place(u,it,76+i*354,285,336,60)
        } }; rows+=tabs
        val actions=mutableListOf<Pair<String,()->Unit>>()
        actions+=t("Actualiser","Refresh") to { if(section=="nba") a.go("nba") else a.read() }
        if(section=="watch" && !a.demo && a.checkSelfPermission("android.permission.READ_TV_LISTINGS")!=PackageManager.PERMISSION_GRANTED)
            actions+=t("Autoriser l’accès TV","Grant TV permission") to { a.requestPermissions(arrayOf("android.permission.READ_TV_LISTINGS"),1) }
        if(section=="art") {
            if(!a.online && !a.demo) actions+=t("Autoriser les images","Allow images") to { a.artConsent() }
            actions+=t("Réessayer les images","Retry artwork") to { a.retryArt() }
        }
        actions+=t("Copier ce rapport","Copy this report") to {
            val report=device+"\n"+lines.joinToString("\n") { it.first+"   "+it.second }
            a.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("NOVA",report))
        }
        rows+=actions.mapIndexed { i,(label,fn)->u.button(label,"diag-action:$i",lift=false,click=fn).also { u.place(u,it,76+i*350,366,330,53) } }
        val panel=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL }
        val scroll=ScrollView(a).apply { isFocusable=false; addView(panel) }
        u.place(u,scroll,76,450,1768,578)
        lines.forEachIndexed { i,(name,value)->
            val box=u.frame().apply { background=u.shape(if(i%2==0) NovaDesign.slate else 0xff18212c.toInt(),9) }
            u.place(box,u.label(name,23,NovaDesign.muted,lines=2),18,0,750,63)
            u.place(box,u.label(value,24,NovaDesign.pearl,lines=2),786,0,958,63)
            u.interactive(box,"diag-line:$i",9,lift=false) { a.menu(name,value,listOf(a.getString(R.string.n_close) to {})) }
            panel.addView(box,LinearLayout.LayoutParams(-1,u.px(64)).apply { bottomMargin=u.px(4) }); rows+=listOf(box)
        }
        u.linkRows(rows);u.focus(a.focusKey,tabs[labels.indexOfFirst { it.first==section }.coerceAtLeast(0)])
    }
}
