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
    private val lab=a.page.startsWith("diag:lab-")
    private val french=a.words("fr","en")=="fr"
    private val labels=if(lab) LabSection.entries.map {it.key to (if(french) it.fr else it.en)} else listOf("watch" to t("Continuer à regarder","Continue watching"),"art" to t("Illustrations","Artwork"),
        "play" to t("Lecture","Playback"),"nba" to "NBA","display" to t("Affichage","Display"),"apps" to t("Applications","Apps"),"hardware" to t("Téléviseur","TV device"))
        // The development preview of NOVA Discover: only in a build that carries sample data, and only when switched on.
        .let {if(!lab && DiscoverPreview.available && a.prefs.getBoolean("discover_preview",false)) it+("discover" to "Discover") else it}
    private val section=a.page.substringAfter(':')
    private val counts=a.feed.counts
    private fun count(k:String)=counts[k] ?: 0
    private fun status(s:ListingStatus)=when(s) {
        ListingStatus.READY -> t("Lecture réussie","Read succeeded"); ListingStatus.EMPTY -> t("Aucune ligne","Empty")
        ListingStatus.RESTRICTED -> t("Accès refusé","Permission denied"); ListingStatus.UNAVAILABLE -> t("Fournisseur indisponible","Provider unavailable")
        ListingStatus.PRIVATE -> t("Historique masqué","History hidden"); ListingStatus.OFFLINE -> t("Hors ligne","Offline")
    }
    private fun reason(k:String)=when(k) {
        "unavailable"->t("Fournisseur indisponible","Provider unavailable");"opt_in"->t("Consentement requis","Consent needed");"io","network"->t("Erreur réseau ou lecture","Network or read error")
        "permission","owner"->t("Accès refusé","Access denied");"absent"->t("Champ absent","Missing field")
        "format","decode","mime"->t("Format illisible","Unreadable format")+" ($k)";"destination","scheme","redirect"->t("Adresse refusée","Address rejected")+" ($k)"
        "too_large","dimensions"->t("Image trop grande","Oversized image");"ok"->"OK";"unreadable"->t("Source illisible","Unreadable source")
        "live"->t("Direct","Live");"media_type"->t("Type promotionnel ou hors vidéo","Non-resumable media type")
        "no_resume","no_position"->t("Reprise non établie","No resume evidence");"completed","superseded"->t("Terminé ou remplacé","Completed or superseded")
        "watchlist"->t("Liste à voir","Watchlist");"hidden","dismissed"->t("Masqué","Hidden");"missing_identity"->t("Titre ou source absent","Missing title or source")
        else->k
    }
    private fun verdict(q:BackdropQuality)=when(q) {
        BackdropQuality.UHD->t("source UHD","UHD source");BackdropQuality.FULL->t("couvre la surface","covers the surface")
        BackdropQuality.HD->t("HD agrandie","enlarged HD");BackdropQuality.LOW->t("petite, très agrandie","small, much enlarged")
    }
    /** Proportions of a source written as "width×height". */
    private fun aspect(size:String):String {
        val parts=size.split('×').mapNotNull {it.toIntOrNull()}
        return if(parts.size==2 && parts[1]>0) " ("+String.format(java.util.Locale.ROOT,"%.2f",parts[0].toFloat()/parts[1])+":1)" else ""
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
                    listOf(count("normalized"),count("eligible"),f.items.count {it.observedAt==null},minOf(f.items.size,visibleCards(a.prefs.getString("visible_cards","auto"),a.prefs.getString("layout","cinema")))).joinToString("  /  "))
                add(t("Rejets / doublons / suivants différés","Rejected / duplicates / deferred next"),
                    listOf(counts.filterKeys { it.startsWith("reject:") }.values.sum(),count("duplicates"),count("pending_next")).joinToString("  /  "))
                if(f.stale) add(t("Historique","History"),t("Dernière lecture en mémoire","Last successful data in memory"))
                val packages=(counts.keys.filter { it.startsWith("watch:") || it.startsWith("preview:") }.map { it.substringAfter(':') }+
                    a.apps.filter { it.label.contains("Netflix",true) || it.label.contains("Prime Video",true) }.map { it.pkg }+preferredPackages.take(2)).distinct()
                packages.filter { it.matches(Regex("[a-zA-Z0-9_.]{1,180}")) }.forEach { pkg->
                    val preview=if(count("channel_access")==1 && count("preview_error:$pkg")==0) count("preview:$pkg").toString() else "?"
                    val watch=if(!a.demo && f.watchAccess==ListingStatus.READY) count("watch:$pkg").toString() else "?"
                    add(pkg,t("Brut WN / aperçu / admissible / retenu","Raw WN / preview / eligible / retained")+"   $watch / $preview / ${count("eligible:$pkg")} / ${f.items.count {it.pkg==pkg && it.observedAt==null}}")
                    counts.filterKeys { it.startsWith("why:$pkg:") }.forEach { (k,v)->add("    "+reason(k.substringAfterLast(':')),v) }
                    if(count("unidentified:$pkg")>0) add("    "+t("Sans identité stable, non conservables","No stable identity, cannot be saved"),count("unidentified:$pkg"))
                }
                fun delta(d:PublicationDelta)="${d.previous} → ${d.current}   ·   +${d.added} / −${d.removed} / Δ${d.updated}"
                val h=a.history
                add(t("Historique local / jours / capacité","Local history / days / capacity"),yes(h.enabled)+" / "+h.days+" / "+h.capacity)
                val saved=h.counts()
                add(t("En mémoire locale / rangée fusionnée / à l’écran","Saved / merged row / on screen"),saved.values.sum().toString()+" / "+f.items.size+" / "+minOf(f.items.size,visibleCards(a.prefs.getString("visible_cards","auto"),a.prefs.getString("layout","cinema"))))
                add(t("Expirés au relevé / retraits manuels","Expired this read / manual removals"),h.expiredCount.toString()+" / "+h.removedCount)
                add(t("Dernière écriture locale","Last local write"),whenAt(h.savedAt))
                saved.toSortedMap().forEach {(pkg,n)->add(pkg,t("Conservés","Saved")+" · "+n)}
                val snapshot=a.comparison
                if(snapshot.refreshedAt>0) add(t("Dernière lecture complète","Last complete read"),whenAt(snapshot.refreshedAt))
                if(snapshot.hasComparison){
                    val values=snapshot.latest.values
                    add(t("Total des publications","Total publications"),delta(PublicationDelta(values.sumOf {it.previous},values.sumOf {it.current},
                        values.sumOf {it.added},values.sumOf {it.removed},values.sumOf {it.updated})))
                    add(t("Publications successives","Consecutive publications"),t("Avant → après · ajouts / retraits / modifications","Before → after · added / removed / updated"))
                    snapshot.latest.toSortedMap().forEach { (pkg,d)->add(pkg,delta(d)) }
                    if(snapshot.changedAt>0) {
                        add(t("Dernier changement","Last change"),whenAt(snapshot.changedAt))
                        snapshot.lastChange.filterValues {it.added+it.removed+it.updated>0}.forEach { (pkg,d)->add(pkg,delta(d)) }
                    }
                }
                val netflix=preferredPackages.first()
                add(t("Version de Netflix","Netflix version"),runCatching { a.packageManager.getPackageInfo(netflix,0).versionName }.getOrNull() ?: "—")
                add(t("Chaînes Netflix / programmes de reprise","Netflix channels / resume programs"),
                    if(count("channel_access")==1) "${count("channels:"+netflix)} / "+(if(count("preview_error:"+netflix)==0) count("preview:"+netflix).toString() else "?") else "? / ?")
                val inspected=a.previewCounts
                val previews=t("Chaînes / aperçus par application (inspection)","Channels / previews by app (inspection)")
                if(inspected==null) add(previews,"—") else if(inspected.state!="ok") add(previews,reason(inspected.state)) else {
                    add(previews,inspected.apps.values.sumOf {it.first}.toString()+" / "+inspected.apps.values.sumOf {it.second})
                    (preferredPackages.take(2)+inspected.apps.keys).distinct().filter { it.matches(Regex("[a-zA-Z0-9_.]{1,180}")) }.forEach { pkg->
                        val (channels,rows)=inspected.apps[pkg] ?: (0 to 0)
                        add("    "+pkg,"$channels / $rows")
                    }
                }
                add(t("Colonnes facultatives refusées","Unsupported optional columns"),counts.keys.filter { it.startsWith("unsupported:") }.joinToString { it.substringAfter(':') }.ifEmpty { "—" })
                counts.filterKeys { it.startsWith("reject:") }.forEach { (k,v)->add(reason(k.substringAfter(':')),v) }
            }
            "play"->{
                val p=a.lastPlayback
                if(p==null) add(t("Dernière tentative","Last attempt"),"—") else {
                    add(t("Application / destination","Application / destination"),p.pkg)
                    add(t("Tentative","Attempt"),whenAt(p.at))
                    add(t("Lien fourni / analysé","Link supplied / parsed"),yes(p.supplied)+" / "+yes(p.parsed))
                    add(t("Action / protocole","Action / scheme"),p.action+" / "+p.scheme)
                    add(t("Options de lancement Android","Android launch flags"),p.flags?.let {"0x"+it.toString(16)} ?: "—")
                    add(t("Lien résolu / ouvert","Link resolved / opened"),yes(p.resolved)+" / "+yes(p.usedLink))
                    add(t("Ouverture de l’application","App fallback"),yes(p.fallback)+" · "+when(p.reason) {
                        "missing"->t("Lien absent","Missing link");"invalid"->t("Lien illisible","Invalid link");"policy"->t("Lien refusé","Link rejected")
                        "unresolved"->t("Destination introuvable","Unresolved");"observed_app"->t("Ancienne reprise · application","Previously observed · app");"manual_app"->t("Choix manuel","Manual choice");"launch_failed"->t("Échec du lien","Link launch failed");else->"OK" })
                    add(t("Ouverture acceptée par Android","Android accepted launch"),yes(p.launched))
                    add(t("Lecture dans l’application","Playback inside app"),t("Non observable","Unobservable"))
                }
            }
            "art"->{
                add(t("Illustrations HTTPS","HTTPS artwork"),yes(a.online))
                add(t("Cache mémoire / disque","Memory / disk cache"),a.art.memoryBytes.toString()+" / "+a.art.disk.occupancy+" B")
                add(t("Copies pour l’historique · fichiers / taille","History copies · files / size"),a.art.stills.count.toString()+" / "+a.art.stills.occupancy+" B")
                val traces=a.art.traces.snapshot()
                f.items.take(6).forEachIndexed { i,p->
                    add("#${i+1}  "+a.platform(p),t("Miniature / affiche / fond / logo","Thumbnail / poster / backdrop / logo")+"   "+
                        listOf(p.thumbnail,p.poster,p.backdrop,p.logo).joinToString(" / ") { if(it==null) "—" else "✓" })
                    for(role in listOf("card","hero")) {
                        val r=traces[p.stableKey+"|"+role]
                        add(if(role=="hero") t("Fond cinéma","Hero") else t("Carte","Card"),r?.let {
                            listOfNotNull(when(it.field) { "still"->t("copie de NOVA","NOVA copy");"backdrop"->t("fond","backdrop");"thumbnail"->t("miniature","thumbnail");"poster"->t("affiche","poster");"artwork"->t("illustration","artwork");else->"—" },it.scheme,it.via,(if(it.preload)t("préchargé","preload") else t("affichage","display"))+" "+it.elapsedMs+" ms",it.fetchMs.toString()+"/"+it.decodeMs+" ms",reason(it.result),t("source ","source ")+it.original+aspect(it.original)+" → "+t("décodée ","decoded ")+it.size,
                                it.quality?.let {q->verdict(q)+" · "+t("surface ","surface ")+it.surface+" · ×"+String.format(java.util.Locale.ROOT,"%.2f",it.enlargement)},
                                if(it.cache) "cache" else null,it.previous?.let(::reason)).joinToString(" · ")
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
                val games=n.board.games
                val offers=games.associateWith(n::broadcasts)
                val found=offers.values.count { it.isNotEmpty() }
                val primeChecked=games.filter { it.primeGlobal }.mapNotNull { it.listingSaved }.maxOrNull() ?: n.board.saved
                val primeState=when {
                    a.demo->t("Simulation","Fixture")
                    primeChecked==0L->t("Aucun calendrier reçu","No schedule received")
                    now-primeChecked !in 0 until GUIDE_TTL->t("Calendrier expiré","Expired schedule")
                    else->t("Calendrier à jour","Current schedule")
                }
                add(t("Lot Prime mondial · calendrier ESPN","Global Prime package · ESPN schedule"),primeState+" · "+whenAt(primeChecked))
                val season=n.primeSeason
                add(t("Grille Prime France importée","Imported Prime France schedule"),if(season==null) t("Aucune grille importée","No imported schedule")
                    else "${season.endYear-1}/${season.endYear} · ${season.entries.size} · "+if(now in season.checked.toEpochMilli() until season.validUntil.toEpochMilli()) t("Valide","Current") else t("Hors validité","Outside validity"))
                if(season!=null) add(t("Vérifiée / valable jusqu’au","Verified / valid until"),whenAt(season.checked.toEpochMilli())+" / "+whenAt(season.validUntil.toEpochMilli()))
                add(t("Matchs / confirmés / diffuseur non identifié","Games / matched / unresolved"),"${games.size} / $found / ${games.size-found}")
                fun countService(s:NbaService)=offers.values.count { list->list.any { it.service==s } }
                add(t("beIN SPORTS / League Pass via Prime","beIN SPORTS / League Pass via Prime"),"${countService(NbaService.BEIN)} / ${countService(NbaService.PASS)}")
                add(t("Prime inclus · lot mondial / grilles FR","Included with Prime · global package / FR listings"),
                    offers.values.count { list->list.any { it.evidence==Evidence.GLOBAL_PACKAGE } }.toString()+" / "+
                    offers.values.count { list->list.any { it.access==AccessKind.PRIME_INCLUDED && it.evidence==Evidence.LISTING } })
                add(t("Alternative League Pass · règle France","League Pass alternative · France rule"),
                    games.count { game->offers.getValue(game).all { it.service==NbaService.PASS } && passAlternative(game)!=null })
                if(g.fresh(now)) {
                    val unresolved=games.filter { g.offers(it,now).isEmpty() && it.state !in setOf(GameState.CANCELLED,GameState.POSTPONED) }
                    val timing=unresolved.count { game->g.data.entries.any { it.teamsMatch(game) } }
                    add(t("Guide · équipes absentes / horaire différent","Guide · teams missing / time mismatch"),"${unresolved.size-timing} / $timing")
                }
                add(t("Correspondance","Matching"),when { a.demo->t("Simulation","Fixture"); !n.guideEnabled->t("Guide désactivé","Guide disabled")
                    !g.fresh(now)->t("Grille absente ou expirée","Missing or expired feed"); g.data.entries.isEmpty()->t("Aucune affiche identifiable","No identifiable fixtures")
                    else->t("Deux équipes + horaire à 15 min près","Both teams + tipoff within 15 min") })
            }
            "hardware"->a.hardware.report(::add)
            "lab-screen","lab-render","lab-video","lab-perf","lab-network","lab-art","lab-tests","lab-export"->
                LabSection.of(section)?.let {s->NovaLab.rows(a,s).forEach {r->add(r.name,r.value+"   ["+(if(french) r.source.fr else r.source.en)+"]")}}
            "display"->{
                val d=a.windowManager.defaultDisplay; val m=d.mode; val metrics=a.resources.displayMetrics
                add(t("Mode actif","Active mode"),"${m.physicalWidth} × ${m.physicalHeight} · ${m.refreshRate} Hz")
                add(t("Écran logique","Logical display"),"${metrics.widthPixels} × ${metrics.heightPixels} · ${metrics.densityDpi} dpi")
                val config=a.resources.configuration
                val metricsBounds=if(android.os.Build.VERSION.SDK_INT>=30) a.windowManager.currentWindowMetrics.bounds else null
                add(t("Fenêtre Android / configuration","Window metrics / configuration"),(metricsBounds?.let {"${it.width()} × ${it.height()}"} ?: "—")+" · ${config.screenWidthDp} × ${config.screenHeightDp} dp")
                add(t("Dernier canevas dessiné","Last drawn canvas"),a.lastCanvas ?: "—")
                add(t("Fenêtre / racine","Window / root"),"${a.window.decorView.width} × ${a.window.decorView.height} / ${u.px(1920)} × ${u.px(1080)}")
                a.backdropInfo?.let { info->
                    add(t("Dernier accueil · focus / fond","Last home · focus / backdrop"),when(info.focus) { "card"->t("Carte","Card");"action"->t("Action média","Media action");"dock"->t("Favoris","Dock");"navigation"->"Navigation";else->"—" }+" / "+when(info.state) { "media"->t("Illustration","Media artwork");"fallback"->t("Image indisponible","Artwork unavailable");"loading"->t("Chargement","Loading");else->t("Paysage neutre","Neutral wallpaper") })
                    val geometry=if(info.rects=="—") a.lastMediaGeometry ?: info else info
                    add(t("Image d’origine","Original artwork"),a.lastMediaOriginal ?: "—")
                    add(t("Dernière image décodée / proportions","Last decoded image / aspect"),geometry.source)
                    add(t("Vue de fond / intensité","Backdrop view / dimming"),info.size+" / "+info.preset)
                    add(t("Mode / échelle / translation X,Y","Mode / scale / translation X,Y"),geometry.transform)
                    add(t("Rectangle source → destination","Source → destination rectangle"),geometry.rects)
                    add(t("Image couvre la fenêtre / parallaxe","Image fills viewport / parallax"),yes(geometry.covers)+" / "+yes(false))
                }
                add(t("Qualité / densité","Quality / layout"),a.prefs.getString("quality","auto")+" / "+a.prefs.getString("layout","cinema"))
            }
            "discover"->for((k,v) in DiscoverPreview.rows(french)) add(k,v)
            else->{
                add(t("Applications / favoris","Apps / favorites"),"${a.apps.size} / ${a.favoriteApps().size}")
                if(NovaDemo.available) for(app in a.apps.take(100)) add(app.label,app.pkg+" · "+app.kind.name)
            }
        }
    }
    fun show() {
        collect()
        u.setBackgroundColor(NovaDesign.obsidian);val rows=mutableListOf<List<View>>();rows+=novaHeader(a)
        u.place(u,u.label(if(lab) "NOVA Quality Lab" else if(section=="hardware") t("Téléviseur et compatibilité","TV and compatibility") else "Diagnostics",62,NovaDesign.pearl,"sans-serif-light"),76,139,1680,78)
        val device="NOVA $novaVersion  ·  Android ${Build.VERSION.RELEASE}"+(if(NovaDemo.available) "  ·  "+Build.MODEL else "")+if(a.demo) "  ·  "+t("Démo","Demo") else ""
        u.place(u,u.label(device,23,NovaDesign.muted),77,222,1750,40)
        val tabs=labels.mapIndexed { i,(key,label)->u.button(label,"diag:"+key,primary=key==section,lift=false) { a.go("diag:"+key) }.also {
            val step=if(labels.size>7) 226 else 254
            if(lab) u.place(u,it,76+i*221,285,211,60) else u.place(u,it,76+i*step,285,step-10,60)
        } }; rows+=tabs
        val actions=mutableListOf<Pair<String,()->Unit>>()
        actions+=t("Actualiser","Refresh") to { if(section=="nba") a.go("nba") else a.read() }
        if(section=="watch" && !a.demo && a.checkSelfPermission("android.permission.READ_TV_LISTINGS")!=PackageManager.PERMISSION_GRANTED)
            actions+=t("Autoriser l’accès TV","Grant TV permission") to { a.requestPermissions(arrayOf("android.permission.READ_TV_LISTINGS"),1) }
        if(section=="watch" && !a.demo && !a.prefs.getBoolean("private",false))
            actions+=t("Inspecter les aperçus","Inspect previews") to { a.inspectPreviews() }
        if(section=="display" && NovaDemo.available) actions+=
            (if(a.rawBackdrop) t("Rétablir les dégradés","Restore overlays") else t("Inspecter le fond brut","Inspect raw backdrop")) to {
                a.rawBackdrop=!a.rawBackdrop;a.go("home");a.ui.findViewWithTag<View>("card:"+a.selected?.stableKey)?.requestFocus()
            }
        if(section=="hardware") {
            actions+=t("Mesurer 5 secondes","Measure 5 seconds") to {a.hardware.sample()}
            actions+=t("Bouton Home","Home button") to {a.go("settings:homebutton")}
            actions+=t("Touches","Remote keys") to {a.go("tv:remote")}
        }
        if(section=="lab-perf") actions+=t("Mesurer 10 secondes","Measure 10 seconds") to {a.lab.measure()}
        if(section=="lab-tests") {
            for((i,name) in LabPatterns.names.withIndex()) actions+=(if(french) name.second.first else name.second.second) to {a.labSurface.pattern(i)}
            actions+=t("Lire une vidéo","Play a video") to {
                try {a.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*"),97)}
                catch(_:ActivityNotFoundException) {a.message(R.string.n_unavailable)}
            }
        }
        if(section=="lab-export") actions+=t("Enregistrer le rapport","Save the report") to {
            val text=LabExport.report(novaVersion,NovaLab.all(a),french)
            a.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("NOVA Quality Lab",text))
            val file=runCatching {a.getExternalFilesDir(null)?.resolve("nova-quality-lab.txt")?.also {it.writeText(text)}}.getOrNull()
            NovaLab.note=listOf(LabRow(t("Rapport copié","Report copied"),text.lines().size.toString()+t(" lignes"," lines"),Provenance.NOVA),
                LabRow(t("Fichier","File"),file?.absolutePath ?: t("non enregistré","not saved"),Provenance.NOVA),
                LabRow(t("Contenu","Content"),t("sans titre, adresse, identifiant ni clé","no title, address, identifier or key"),Provenance.NOVA))
            a.draw()
        }
        if(section=="art") {
            if(!a.online && !a.demo) actions+=t("Autoriser les images","Allow images") to { a.artConsent() }
            actions+=t("Réessayer les images","Retry artwork") to { a.retryArt() }
        }
        if(section=="watch") {
            actions+=t("Télévision","Television") to {a.go("tv:status")}
            actions+=t("Télécommande","Remote control") to {a.go("tv:remote")}
        }
        actions+=t("Copier ce rapport","Copy this report") to {
            val report=device+"\n"+lines.joinToString("\n") { it.first+"   "+it.second }
            a.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("NOVA",report))
        }
        rows+=actions.mapIndexed { i,(label,fn)->u.button(label,"diag-action:$i",lift=false,click=fn).also { u.place(u,it,76+i*(1768/actions.size).coerceAtMost(350),366,(1768/actions.size).coerceAtMost(350)-16,53) } }
        val panel=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL }
        val scroll=ScrollView(a).apply { isFocusable=false; addView(panel) }
        // A plain frame clips its child, here to the bounds of the list: NOVA frames do not.
        u.place(u,FrameLayout(a).apply { addView(scroll,-1,-1) },76,450,1768,578)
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
