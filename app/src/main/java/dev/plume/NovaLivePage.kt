package dev.plume

import android.app.AlertDialog
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID

internal class NovaLivePage(private val a:NovaHomeActivity):NovaSectionPage {
    private val u=a.ui
    private val live=a.live
    private val prefs=a.prefs
    private val rows=mutableListOf<List<View>>()
    private var tick:(()->Unit)?=null
    private val accent=NovaDesign.accent
    private val muted=NovaDesign.muted
    private val locale=a.resources.configuration.locales[0]
    private val zone=ZoneId.systemDefault()
    private fun t(fr:String,en:String)=a.words(fr,en)
    private fun text(parent:FrameLayout,value:String,size:Int,x:Int,y:Int,w:Int,h:Int,color:Int=NovaDesign.pearl,face:String="sans-serif")=
        u.label(value,size,color,face).also {u.place(parent,it,x,y,w,h)}
    private fun action(title:String,key:String,x:Int,y:Int,w:Int,fn:()->Unit):View =
        u.button(title,key,lift=false,click=fn).also {u.place(u,it,x,y,w,58)}
    private fun head(title:String,sub:String) {
        text(u,title,62,76,141,1450,82,face="sans-serif-light")
        text(u,sub,24,79,229,1750,46,muted)
    }
    fun show() {
        if(a.page=="tv:pad") {
            u.setBackgroundColor(0xe5111921.toInt())
            keypad();u.linkRows(rows);u.focus(a.focusKey,rows.first().first())
            return
        }
        u.setBackgroundColor(NovaDesign.obsidian)
        u.addView(View(a).apply {background=u.fade(0xff253a49.toInt(),0xff172331.toInt(),NovaDesign.obsidian)},FrameLayout.LayoutParams(-1,-1))
        rows+=novaHeader(a)
        when(a.page) {
            "tv:guide"->guide()
            "tv:manage"->catalogue(true)
            "tv:settings"->settings()
            "tv:remote"->remote()
            "tv:status"->status()
            "tv:test"->destination()
            else->catalogue(false)
        }
        link()
    }
    override fun enter(tabs:List<View>) {
        rows[0]=tabs
        live.minuteTick=tick;tick?.invoke()
        link()
    }
    private fun link() {
        u.linkRows(rows)
        val fallback=if(a.page=="tv" || a.page=="tv:manage") u.findViewWithTag<View>("station:"+live.selected) else null
        u.focus(a.focusKey,fallback ?: rows.getOrNull(1)?.firstOrNull() ?: rows.first().first())
    }
    private fun palette(c:LiveChannel):IntArray {
        val colors=when(stations.find { it.id==c.id }?.route) {
            TvOutlet.TF1->listOf(0xff314e7c,0xff1d2b42)
            TvOutlet.M6->listOf(0xff624852,0xff302936)
            else->when(c.id) {
                "arte","france2","lcp"->listOf(0xff784e42,0xff382932)
                "france3","franceinfo","bfmtv"->listOf(0xff305d63,0xff1c303d)
                else->listOf(0xff455776,0xff222c40)
            }
        }
        return colors.map { it.toInt() }.toIntArray()
    }
    private fun catalogue(manage:Boolean) {
        val all=live.channels
        val listing=all.filter { manage || it.enabled && (!live.filter || it.favorite) }
        val size=12
        val pages=(listing.size+size-1)/size
        live.group=live.group.coerceIn(0,(pages-1).coerceAtLeast(0))
        val slice=listing.drop(live.group*size).take(size)
        val first=slice.find { it.id==live.selected } ?: slice.firstOrNull()
        val hero=u.frame().apply {background=NovaGlass.drawable(u,GlassVariant.LIGHT,20,a.fx.level,0x3656687b)}
        u.place(u,hero,76,150,1768,194)
        text(hero,if(manage) t("GESTION DES CHAÎNES","CHANNEL MANAGEMENT") else "NOVA  /  LIVE",22,32,17,1100,35,accent,"sans-serif-medium").letterSpacing=.14f
        val title=text(hero,"",60,30,52,1240,80,face="sans-serif-light")
        val sub=text(hero,"",23,33,140,1500,40,muted)
        val dial=text(hero,"",86,1497,40,226,115,0xff8096a7.toInt(),"sans-serif-light").apply {gravity=Gravity.END or Gravity.CENTER_VERTICAL;fontFeatureSettings="tnum"}
        val progress=View(a).apply {setBackgroundColor(accent)}
        u.place(hero,progress,32,185,1685,3)
        fun bind(c:LiveChannel?) {
            progress.visibility=View.GONE
            if(c==null){title.text=t("Aucune chaîne","No channels");sub.text=if(live.filter) t("Ajoutez des favoris depuis la fiche d’une chaîne.","Add favorites from a channel’s details.") else "";dial.text="";return}
            val now=live.guideClock.millis();val schedule=live.programmes(c);val show=schedule.firstOrNull {now in it.start until it.end}
            val next=schedule.firstOrNull {it.start>now}
            if(show!=null) {progress.visibility=View.VISIBLE;progress.pivotX=0f;progress.scaleX=((now-show.start).toFloat()/(show.end-show.start)).coerceIn(0f,1f)}
            title.text=c.name;dial.text=c.number.toString().padStart(2,'0')
            sub.text=listOfNotNull(live.routeName(c.preferred),if(c.id=="parispremiere") t("Chaîne payante","Paid channel") else null,
                if(!c.enabled) t("Masquée","Hidden") else null,show?.let {live.time(it.start)+"–"+live.time(it.end)+"   "+it.title} ?: if(!a.demo)t("Programme indisponible","Programme unavailable") else null,next?.let {live.time(it.start)+"   "+it.title}).joinToString("     ·     ")
        }
        bind(first)
        tick={ bind(slice.find { it.id==live.selected } ?: first) };live.minuteTick=tick
        val bar=mutableListOf<View>();var x=76
        fun item(name:String,key:String,w:Int,fn:()->Unit){bar+=action(name,key,x,368,w,fn);x+=w+14}
        if(manage) {
            item(t("Ajouter une chaîne","Add channel"),"tv:add",310){newChannel()}
            item(t("Sauvegarde","Backup"),"tv:backup",240){backup()}
            item(t("Restaurer le catalogue","Reset catalogue"),"tv:reset",320){confirm(t("Restaurer les chaînes et numéros d’origine ?","Restore default channels and numbers?")){live.replace(defaultChannels);live.group=0;a.draw(false)}}
        } else {
            item(if(live.filter) t("Toutes les chaînes","All channels") else t("Mes favoris","Favorites"),"tv:favorites",245){live.filter=!live.filter;live.group=0;a.draw(false)}
            item(t("Guide TV","TV guide"),"tv:guide",205){a.go("tv:guide")}
            item(t("Pavé numérique","Number pad"),"tv:pad",275){a.go("tv:pad")}
            item(t("Gérer les chaînes","Manage channels"),"tv:manage",274){live.group=0;a.go("tv:manage")}
            prefs.getString("tv_requested",null)?.let { id->all.find { it.id==id && it.enabled } }?.let { c->
                item(t("Dernière chaîne","Last channel"),"tv:last",253){live.open(c)}
            }
        }
        rows+=bar
        text(u,if(manage) t("Catalogue","Catalogue") else if(live.filter) t("Favoris","Favorites") else t("Toutes les chaînes","All channels"),32,76,446,1120,50,face="sans-serif-medium")
        if(pages>1) {
            val prev=action("‹","tv:prev",1530,443,70){live.group=(live.group-1+pages)%pages;a.draw(false)}
            val next=action("›","tv:next",1774,443,70){live.group=(live.group+1)%pages;a.draw(false)}
            text(u,(live.group+1).toString()+"  /  "+pages,24,1622,446,134,50,muted).gravity=Gravity.CENTER
            rows+=listOf(prev,next)
        }
        slice.chunked(4).forEachIndexed { r,group->rows+=group.mapIndexed { col,c->
            val tile=u.roundedFrame(16).apply {background=u.shape(0xff253345.toInt(),16);clipToOutline=true}
            val colors=palette(c);tile.addView(View(a).apply {background=u.fade(*colors,horizontal=true)},FrameLayout.LayoutParams(-1,-1))
            u.place(u,tile,76+col*449,526+r*177,422,151)
            text(tile,c.number.toString().padStart(2,'0'),25,21,12,80,35,accent,"sans-serif-medium")
            if(c.favorite) text(tile,"★",24,350,12,48,35,accent).gravity=Gravity.END
            val name=text(tile,c.name,if(c.name.length>15) 32 else 40,20,37,382,76,face="sans-serif-medium").apply {gravity=Gravity.CENTER}
            val art=ImageView(a);u.place(tile,art,100,20,222,90)
            live.paintLogo(c,art,270){name.visibility=if(it)View.GONE else View.VISIBLE}
            val label=if(!c.enabled)t("Masquée","Hidden") else live.routeName(c.preferred)
            text(tile,label,20,21,115,380,29,muted).gravity=Gravity.CENTER
            u.interactive(tile,"station:"+c.id,16,selected={live.selected=c.id;bind(c)}) {if(manage) edit(c) else live.open(c)}
            tile.setOnLongClickListener {details(c);true};tile.contentDescription=c.number.toString()+" · "+c.name+" · "+label;tile
        }}
    }
    private fun confirm(message:String,fn:()->Unit)=a.menu(message,"",listOf(t("Annuler","Cancel") to {},t("Confirmer","Confirm") to fn))
    private fun field(label:String,value:String,numeric:Boolean=false,save:(String)->Unit) {
        live.cancelNumber()
        val input=EditText(a).apply {setSingleLine();setText(value);selectAll();if(numeric) inputType=android.text.InputType.TYPE_CLASS_NUMBER}
        AlertDialog.Builder(a).setTitle(label).setView(input).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton("OK"){_,_->save(input.text.toString().trim())}.show()
    }
    private fun newChannel() {
        field(t("Nom de la chaîne","Channel name"),""){name->if(name.length in 1..64) {
            field(t("Numéro de 1 à 999","Number from 1 to 999"),"",true){v->
                val num=v.toIntOrNull();if(num !in 1..999 || live.channels.any { it.number==num && it.enabled }) live.toast(t("Numéro invalide ou déjà attribué","Number invalid or already assigned"))
                else {
                    val id="user-"+UUID.randomUUID().toString()
                    pickRoute { route->live.update(LiveChannel(id,num!!,name,listOf(route),guideId=""));a.go("tv:manage")}
                }
            }
        } else live.toast(t("Nom invalide","Invalid name"))}
    }
    private fun pickRoute(select:(String)->Unit) {
        val options=TvOutlet.entries.map { it.label to {select(it.name)} }.toMutableList()
        options+=t("Autre application installée","Other installed app") to {
            val apps=a.apps.filter { it.component!=null && it.pkg!=a.packageName }
            a.menu(t("Applications installées","Installed apps"),"",apps.map { it.label to {select("app:"+it.pkg)} }+listOf(t("Fermer","Close") to {}))
        }
        a.menu(t("Destination","Destination"),"",options)
    }
    fun edit(c:LiveChannel) {
        val actions=mutableListOf<Pair<String,()->Unit>>()
        actions+=t("Numéro","Number") to {field(t("Numéro de chaîne","Channel number"),c.number.toString(),true){v->live.update(c.copy(number=v.toIntOrNull() ?: 0))}}
        actions+=t("Nom","Name") to {field(t("Nom de la chaîne","Channel name"),c.name){live.update(c.copy(name=it))}}
        actions+=t("Destination préférée","Preferred destination") to {pickRoute {live.update(c.copy(routes=(listOf(it)+c.routes).distinct()))}}
        actions+=t("Destinations alternatives","Alternative destinations") to {pickRoute { key->if(key!=c.preferred) live.update(c.copy(routes=if(key in c.routes) c.routes-key else c.routes+key))}}
        actions+=t("Identifiant XMLTV","XMLTV channel ID") to {field(t("Identifiant XMLTV exact","Exact XMLTV channel ID"),c.guideId){live.update(c.copy(guideId=it))}}
        actions+=t("Fond du logo","Logo background") to {a.menu(c.name,"",listOf("auto" to t("Automatique","Automatic"),"light" to t("Clair","Light"),"dark" to t("Sombre","Dark")).map { (id,label)->label to {prefs.edit().putString("tv_plate:"+c.id,id).apply();a.draw()} })}
        actions+=t("Illustration locale","Local channel logo") to {a.pickDocument("tv:"+c.id)}
        if(prefs.contains("art:tv:"+c.id)) actions+=t("Retirer l’illustration","Remove logo") to {a.replaceArt("tv:"+c.id,null)}
        actions+=(if(c.favorite) t("Retirer des favoris","Remove favorite") else t("Ajouter aux favoris","Add favorite")) to {live.update(c.copy(favorite=!c.favorite))}
        actions+=(if(c.enabled)t("Masquer","Hide") else t("Rétablir","Show channel")) to {live.update(c.copy(enabled=!c.enabled))}
        if(c.id.startsWith("user-")) actions+=t("Supprimer la chaîne","Remove channel") to {confirm(c.name){live.replace(live.channels.filterNot { it.id==c.id });a.replaceArt("tv:"+c.id,null);a.draw()}}
        a.menu(c.name,c.number.toString()+"   ·   "+c.routes.joinToString(" / ",transform=live::routeName),actions)
    }
    fun details(c:LiveChannel) {
        val now=live.guideClock.millis();val shows=live.programmes(c);val current=shows.firstOrNull { now in it.start until it.end };val next=shows.firstOrNull {it.start>now}
        val body=listOfNotNull(c.number.toString()+"   ·   "+live.routeName(c.preferred),if(c.id=="parispremiere") t("Chaîne payante","Paid channel") else null,
            current?.let { t("En ce moment","Now")+"   "+live.time(it.start)+" – "+live.time(it.end)+"   "+it.title },next?.let {t("À suivre","Next")+"   "+live.time(it.start)+" – "+live.time(it.end)+"   "+it.title},
            if(current==null && next==null)t("Programme indisponible","Programme unavailable") else null,
            if(prefs.getString("tv_confirmed",null)==c.id)t("Dernière chaîne confirmée par vous","Last channel you confirmed") else t("Lecture directe à vérifier sur la TV","Direct playback awaiting TV verification")).joinToString("\n")
        val acts=c.routes.map { live.routeName(it) to {live.open(c,it);Unit} }.toMutableList()
        acts+=t("Modifier la chaîne","Edit channel") to {edit(c)}
        acts+=(if(c.favorite)t("Retirer des favoris","Remove favorite") else t("Ajouter aux favoris","Add favorite")) to {live.update(c.copy(favorite=!c.favorite))}
        if(!a.demo && prefs.getString("tv_opened",null)==c.id) acts+=t("J’ai vu cette chaîne","I saw this channel") to {prefs.edit().putString("tv_confirmed",c.id).apply();a.draw()}
        a.menu(c.name,body,acts,station=c,carry=true)
    }
    private fun keypad() {
        head(t("Pavé numérique","Number pad"),t("Composez le numéro de la chaîne avec les flèches et OK.","Enter a channel number with the arrows and OK."))
        val panel=u.frame().apply {background=NovaGlass.drawable(u,GlassVariant.STANDARD,32,a.fx.level,0x597c8e9f)}
        u.place(u,panel,58,277,1588,676)
        val labels=listOf("1","2","3","4","5","6","7","8","9","⌫","0","OK")
        labels.chunked(3).forEachIndexed { r,line->rows+=line.mapIndexed { col,key->
            val v=u.button(key,"digit:"+key,lift=false){when(key) {"⌫"->live.virtualErase();"OK"->if(live.pending.isNotEmpty()) live.confirm();else->live.virtualDigit(key.toInt())}}
            v.fontFeatureSettings="tnum";v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u.px(42).toFloat());u.place(u,v,77+col*230,320+r*135,208,106);v
        }}
        rows+=listOf(action(t("Annuler","Cancel"),"pad:cancel",77,875,668){live.cancelNumber();a.closeKeypad()})
        val preview=u.frame()
        u.place(u,preview,820,320,780,560)
        fun update(){
            preview.removeAllViews()
            val channel=live.channels.firstOrNull { it.enabled && it.number==live.pending.toIntOrNull() }
            text(preview,live.pending.ifEmpty { "—" },78,5,12,642,104,accent).fontFeatureSettings="tnum"
            if(channel!=null) {
                val icon=ImageView(a)
                u.place(preview,icon,12,151,195,113);live.paintLogo(channel,icon,195)
                text(preview,channel.name,45,10,293,720,75)
                text(preview,live.routeName(channel.preferred),29,12,377,720,52,muted)
                val now=live.guideClock.millis()
                live.programmes(channel).firstOrNull { now in it.start until it.end }?.let {
                    text(preview,it.title,27,12,438,740,83)
                }
            } else text(preview,if(live.pending.isEmpty()) t("Numéro de chaîne","Channel number") else t("Aucune chaîne correspondante","No matching channel"),30,10,154,740,90,muted)
        }
        a.refreshPad=::update
        update()
    }
    private fun backup() {
        a.menu(t("Sauvegarde des chaînes","Channel backup"),t("Catalogue, numéros, favoris et destinations.","Catalogue, numbers, favorites and destinations."),
            listOf(t("Exporter","Export") to {document(95,true)},t("Importer","Import") to {document(96)},t("Fermer","Close") to {}))
    }
    private fun document(code:Int,create:Boolean=false) {
        val intent=Intent(if(create) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(if(create)"application/json" else "*/*")
        if(create) intent.putExtra(Intent.EXTRA_TITLE,"nova-live.json")
        try { a.startActivityForResult(intent,code) } catch(_:android.content.ActivityNotFoundException){live.toast(t("Sélecteur de fichiers indisponible","File picker unavailable"))}
    }
    private fun settings() {
        head(t("Télévision","Television"),"NOVA Live")
        val items=mutableListOf<Pair<String,()->Unit>>()
        if(a.demo) items+=t("Utiliser les données du téléviseur","Use real TV data") to {a.toggleDemo("real");a.go("tv")}
        items+=t("Gestion des chaînes","Manage channels") to {live.group=0;a.go("tv:manage")}
        items+=t("Télécommande","Remote control") to {a.go("tv:remote")}
        items+=t("Guide TV français","French TV guide") to {guideSettings()}
        items+=t("Importer un guide XMLTV","Import XMLTV guide") to {document(94)}
        items+=t("Guide HTTPS autorisé","Authorized HTTPS guide") to {
            field(t("Adresse HTTPS publique du guide autorisé","Public HTTPS address for authorized guide"),prefs.getString("tv_epg_url","").orEmpty()){raw->
                val valid=runCatching { val url=java.net.URL(raw);raw.length<=2048 && artHost(url) && url.query==null && url.ref==null }.getOrDefault(false)
                if(valid) a.menu("XMLTV",t("Autoriser les téléchargements demandés depuis cette adresse ? L’hébergeur reçoit votre adresse IP.","Allow requested downloads from this address? The host receives your IP address."),listOf(
                    t("Autoriser","Allow") to {live.switchGuide(false);prefs.edit().putBoolean("tv_epg_network",true).putString("tv_epg_url",raw).apply();live.loadGuide(null,true)},t("Annuler","Cancel") to {}))
                else live.toast(t("Adresse HTTPS invalide","Invalid HTTPS address"))
            }
        }
        if(!live.french && prefs.getBoolean("tv_epg_network",false)) items+=t("Actualiser le guide HTTPS","Refresh HTTPS guide") to {live.loadGuide(null,true)}
        if(!live.french && prefs.contains("tv_epg_url")) items+=t("Déconnecter le guide HTTPS","Disconnect HTTPS guide") to {prefs.edit().remove("tv_epg_url").remove("tv_epg_network").apply();live.stopDownload();a.draw()}
        if(live.guideStamp>0) items+=t("Effacer le guide enregistré","Clear saved guide") to {confirm(t("Effacer le cache XMLTV ?","Clear the XMLTV cache?")){live.clearGuide()}}
        items+=t("Diagnostic télévision","Television diagnostics") to {a.go("tv:status")}
        items+=t("Sauvegarde des chaînes","Channel backup") to {backup()}
        items+=t("Effacer les dernières chaînes","Clear recent channels") to {confirm(t("Effacer les dernières sélections ?","Clear recent selections?")){live.clearHistory();a.draw()}}
        items+="NOVA Zapping" to {a.go("settings:zapping")}
        tileActions(items)
    }
    private fun guideSettings(){
        val items=mutableListOf<Pair<String,()->Unit>>()
        if(live.french) {
            items+=t("Actualiser maintenant","Refresh now") to {live.loadGuide(null,true)}
            items+=t("Désactiver le guide français","Disable French guide") to {
                prefs.edit().remove("tv_epg_network").apply();live.switchGuide(false);live.loadGuide(null,false);a.draw()
            }
        } else items+=t("Activer EPGShare France","Enable EPGShare France") to {
            a.menu("EPGShare France",t("Télécharger le guide français à l’ouverture de TV, au plus une fois par jour après une réussite. Le serveur reçoit votre adresse IP.","Download the French guide when TV opens, once daily following a successful refresh. The server receives your IP address."),
                listOf(t("Autoriser","Allow") to {
                    if(a.demo) {a.toggleDemo("real");a.go("tv:settings")}
                    live.switchGuide(true);prefs.edit().putBoolean("tv_epg_network",true).apply();live.loadGuide(null,true);a.draw()
                },t("Annuler","Cancel") to {}))
        }
        items+=t("Diagnostic du guide","Guide diagnostics") to {guideReport()}
        a.menu(t("Guide TV français","French TV guide"),if(live.french)"EPGShare France · 24 h" else t("Désactivé","Disabled"),items)
    }
    private fun guideReport(){
        val info=live.guideInfo
        val now=live.guideClock.millis()
        fun stamp(ms:Long?)=ms?.takeIf {it>0}?.let {java.time.Instant.ofEpochMilli(it).atZone(zone).format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))} ?: "—"
        val rows=listOf(
            (if(live.french)"EPGShare France" else "XMLTV")+"  ·  "+zone.id+"  ·  "+t("Réseau","Network")+" "+(if(prefs.getBoolean("tv_epg_network",false))"✓" else "—"),
            t("Tentative / dernier guide","Attempt / last guide")+"   "+stamp(prefs.getLong("tv_epg_attempt",0))+" / "+stamp(live.guideStamp),
            "HTTP "+live.guideHttp+"   ·   "+live.guideSize+" B   ·   "+(if(live.guideGzip)"gzip" else "XML")+"   ·   "+live.stateLabel(live.guideState)+" "+live.guideFailure,
            t("Chaînes source / reconnues","Source / mapped channels")+"   "+(info?.channelCount ?: 0)+" / "+(info?.matched ?: 0)+"   ·   "+(info?.programmeCount ?: 0)+" "+t("émissions","programmes"),
            stamp(info?.shows?.minOfOrNull {it.start})+" — "+stamp(info?.shows?.maxOfOrNull {it.end}),
            t("En cours / à suivre","Now / next")+"   "+live.channels.count {c->live.programmes(c).any {now in it.start until it.end}}+" / "+live.channels.count {c->live.programmes(c).any {it.start>now}})
        a.menu(t("Diagnostic du guide","Guide diagnostics"),rows.joinToString("\n"),listOf(t("Fermer","Close") to {}),bodyLines=12)
    }
    private fun tileActions(items:List<Pair<String,()->Unit>>) {
        val spacing=if(a.page=="tv:remote") 76 else 99
        items.chunked(2).forEachIndexed { r,line->rows+=line.mapIndexed { i,(s,fn)->action(s,"opt:"+(r*2+i),76+i*876,318+r*spacing,844,fn)} }
    }
    private fun remote() {
        head(t("Télécommande","Remote control"),t("Touches TV dans NOVA · diagnostic local","TV keys inside NOVA · local diagnostics"))
        val on=prefs.getBoolean("tv_keys",true);val items=mutableListOf<Pair<String,()->Unit>>()
        items+=(t("Touches TV","TV keys")+"   ·   "+if(on)t("NOVA uniquement","NOVA only") else t("Désactivées","Disabled")) to {prefs.edit().putBoolean("tv_keys",!on).apply();live.cancelNumber();a.draw()}
        items+=(t("Délai de saisie","Input timeout")+"   ·   "+prefs.getInt("tv_timeout",900)+" ms") to {a.menu(t("Délai de saisie","Input timeout"),"",listOf(600,900,1200,1500).map { n->"$n ms" to {prefs.edit().putInt("tv_timeout",n).apply();a.draw()} })}
        fun toggle(key:String,label:String,default:Boolean) {val value=prefs.getBoolean(key,default);items+=(label+"   "+if(value)"✓" else "○") to {prefs.edit().putBoolean(key,!value).apply();a.draw()}}
        toggle("tv_zap_favs",t("CH± parmi les favoris","CH± favorites only"),false);toggle("tv_wrap",t("Parcours circulaire","Wrap channels"),true)
        toggle("tv_skip_missing",t("Ignorer les chaînes indisponibles","Skip unavailable channels"),false)
        items+=(if(live.recording) t("Terminer le test des touches","End key test") else t("Tester les touches TV","Test TV keys")) to {live.recording=!live.recording;live.events.clear();a.draw()}
        items+=t("Raccourcis","Shortcuts") to {a.go("settings:shortcuts")}
        items+=t("Bouton Home","Home button") to {a.go("settings:homebutton")}
        items+=t("Bouton YouTube","YouTube button") to {a.go("settings:youtube")}
        items+=(t("Message TCL sur 123","TCL message on 123")+"   ·   "+a.numberKeyState()) to {a.numberKeyMenu()}
        items+=(t("Touches Netflix, Prime, YouTube","Netflix, Prime, YouTube keys")+"   ·   "+a.appKeysState()) to {a.appKeysMenu()}
        tileActions(items)
        text(u,t("Dans NOVA · aucune touche filtrée hors de NOVA","Inside NOVA · no key filtered outside NOVA"),26,80,776,1700,47,accent)
        val keys=live.capabilities
        text(u,t("Détecté pendant le test","Observed during test")+"   ·   0–9 "+(if(keys.any {it in 7..16 || it in 144..153}) "✓" else "—")+"   ·   CH+ "+(if(166 in keys)"✓" else "—")+"   ·   CH− "+(if(167 in keys)"✓" else "—"),23,80,822,1700,42,muted)
        val strategy=live.attempt?.strategy?.let(live::stateLabel) ?: "—"
        text(u,t("Saisie","Input")+"   "+live.pending.ifEmpty { "—" }+"      ·      "+t("Dernière destination","Last destination")+"   "+strategy,22,80,867,1700,40,muted)
        if(live.recording && live.events.isEmpty()) text(u,t("Aucun événement exploitable reçu","No usable event received"),22,82,919,1700,42,muted)
        live.events.takeLast(3).forEachIndexed { i,entry->text(u,entry,23,82,919+i*38,1700,42) }
    }
    private fun status(){
        head(t("Diagnostic télévision","Television diagnostics"),t("Dernière tentative et destinations disponibles sur cet appareil.","Last attempt and destinations available on this device."))
        val c=live.shown
        val bar=listOf(action(t("Choisir une chaîne","Select channel"),"status:channel",76,288,340){a.menu(t("Chaînes","Channels"),"",live.channels.filter { it.enabled }.map { ch->ch.name to {live.selected=ch.id;a.draw()} })},
            action(t("Actualiser la TNT","Refresh tuner"),"status:tuner",432,288,340){live.refreshTuner()})
        rows+=bar+listOf(action(t("Tester une destination","Test destination"),"status:test",793,288,402){live.testOutlet=TvOutlet.entries.find {it.name==c.preferred && it in setOf(TvOutlet.TF1,TvOutlet.M6,TvOutlet.MOLOTOV)} ?: TvOutlet.MOLOTOV;live.draftLink=null;a.go("tv:test")},action(t("Guide TV","TV guide"),"status:guide",1210,288,252){guideReport()})
        val attempt=live.attempt
        val lines=mutableListOf(c.number.toString()+"   "+c.name)
        for(r in c.routes){
            val o=TvOutlet.entries.find { it.name==r };val pkg=o?.pkg ?: r.removePrefix("app:")
            val version=runCatching {a.packageManager.getPackageInfo(pkg,0).versionName}.getOrNull()
            lines+=live.routeName(r)+"    ·    "+(version ?: "—")+"    ·    "+t("Page officielle","Official page")+" "+(if(o!=null && channelPage(c,o)!=null)"✓" else "—")+"    ·    "+t("Lien résolu","Resolved link")+" "+(if(live.canResolve(c,r))"✓" else "—")
        }
        val source=live.logo(c)?.substringBefore(':') ?: "—"
        lines+=t("Logo de chaîne","Channel logo")+"    "+when(source){"resource"->t("Embarqué","Bundled");"picked"->t("Fichier choisi","Selected file");"https"->"XMLTV";"content"->"TNT";else->t("Nom de chaîne","Channel name")}
        a.art.stationLoads.get("tv:"+c.id)?.let {lines[lines.lastIndex]+="   ·   "+it}
        lines+=t("Tuner / entrées / chaînes","Tuner / inputs / channels")+"    "+live.stateLabel(live.tuner.state)+"  /  "+live.tuner.inputs+"  /  "+live.tuner.channels.size
        val guideId=(if(live.french && c.guideId==c.id) frenchGuideIds[c.id] else c.guideId)?.takeIf {it.length<=80 && "://" !in it && '?' !in it} ?: "—"
        lines+="XMLTV   ·   "+guideId+"   ·   "+live.stateLabel(live.guideState)+"    "+(if(live.guideStamp>0) live.time(live.guideStamp) else "—")+"   ·   "+live.programmes(c).size+" "+t("programmes","programmes")
        if(attempt!=null) lines+=live.time(attempt.whenMs)+"    "+live.routeName(attempt.route)+"    "+live.stateLabel(attempt.strategy)+"    Android "+(if(attempt.opened)"✓" else "—")+"   "+attempt.reason.takeIf {it.isNotBlank()}?.let(live::stateLabel).orEmpty()
        lines+=t("Dernière demande / ouverture / confirmation manuelle","Last request / opened / manually confirmed")+"    "+listOf("tv_requested","tv_opened","tv_confirmed").joinToString(" / "){ key->live.channels.find { it.id==prefs.getString(key,null) }?.number?.toString() ?: "—"}
        lines.take(10).forEachIndexed { i,line->text(u,line,26,83,385+i*62,1740,56,if(i==0)accent else NovaDesign.pearl) }
    }
    private fun destination(){
        val c=live.shown;val out=live.testOutlet;val key=live.evidenceKey(c,out)
        val raw=live.draftLink ?: prefs.getString(key+"tested",null) ?: prefs.getString(key+"saved",null) ?: (if(out==TvOutlet.MOLOTOV)StationLinks.historical(c) else null) ?: channelPage(c,out).orEmpty()
        val version=live.providerVersion(out);val intent=StationLinks.intent(raw,out)
        val results=mapOf("live" to t("Direct de la bonne chaîne","Correct live channel"),"page" to t("Fiche de la chaîne","Correct channel page"),
            "home" to t("Accueil de l’application","App home"),"wrong" to t("Une autre chaîne","Another channel"),"none" to t("Aucune réponse","No response"),"error" to t("Erreur de lancement","Launch error"))
        head(t("Tester une destination","Test a destination"),c.number.toString()+"   "+c.name+"     ·     "+out.label+"   "+(version ?: t("Installation non détectée","Installation not detected")))
        val items=mutableListOf<Pair<String,()->Unit>>()
        items+=t("Choisir la chaîne","Choose channel") to {a.menu(t("Chaînes","Channels"),"",live.channels.filter {it.enabled}.map { ch->ch.name to {live.selected=ch.id;live.testOutlet=TvOutlet.entries.firstOrNull {it.name==ch.preferred && it in listOf(TvOutlet.MOLOTOV,TvOutlet.TF1,TvOutlet.M6)} ?: TvOutlet.MOLOTOV;live.draftLink=null;a.draw()} })}
        items+=t("Choisir le diffuseur","Choose provider") to {a.menu(t("Diffuseur","Provider"),"",listOf(TvOutlet.MOLOTOV,TvOutlet.TF1,TvOutlet.M6).map {o->o.label to {live.testOutlet=o;live.draftLink=null;a.draw()} })}
        items+=t("Page officielle","Official page") to {live.draftLink=channelPage(c,out).orEmpty();a.draw()}
        items+=t("Candidat historique Molotov","Historical Molotov candidate") to {live.testOutlet=TvOutlet.MOLOTOV;live.draftLink=StationLinks.historical(c).orEmpty();a.draw()}
        items+=t("Modifier le lien","Edit link") to {field(t("Destination publique de la chaîne","Public channel destination"),raw){v->if(StationLinks.intent(v,out)!=null){live.draftLink=v;a.draw()}else live.toast(t("Lien non autorisé","Link not allowed"))}}
        items+=t("Lancer le test","Test launch") to {if(intent!=null)live.test(c,out,raw) else live.toast(t("Aucune destination valide","No valid destination"))}
        val tested=prefs.getString(key+"tested",null)
        if(version!=null && version==prefs.getString(key+"version",null) && tested!=null && prefs.getBoolean(key+"opened",false)){
            items+=t("Consigner le résultat","Record result") to {a.menu(c.name,t("Qu’avez-vous vu dans le lecteur ?","What did you see in the player?"),results.map { (k,label)->label to {
                val ed=prefs.edit().putString(key+"result",k).putLong(key+"stamp",System.currentTimeMillis())
                if(k=="live") ed.putString("tv_confirmed",c.id)
                if(k in setOf("home","wrong","none","error") && prefs.getString(key+"saved",null)==tested) ed.remove(key+"saved").remove(key+"savedVersion").remove(key+"savedResult")
                ed.apply();a.draw()
            } })}
            if(tested==raw && live.evidence(c,out) in listOf("live","page")) items+=t("Utiliser cette destination","Use this destination") to {confirm(t("Mémoriser cette destination pour la chaîne ?","Save this destination for this channel?")){prefs.edit().putString(key+"saved",tested).putString(key+"savedVersion",version).putString(key+"savedResult",live.evidence(c,out)).apply();live.update(c.copy(routes=listOf(out.name)+(c.routes-out.name)))}}
        }
        items+=t("Rétablir la destination initiale","Reset destination") to {confirm(c.name){live.resetLink(c,out);a.draw()}}
        tileActions(items)
        val verdict=live.evidence(c,out)
        val destinationLabel=when {
            intent==null->t("Aucune destination valide","No valid destination")
            raw.startsWith("molotov:")->t("Lien historique 2023","Historical 2023 link")+" · "+intent.data?.getQueryParameter("video_id")
            else->intent.data?.path.orEmpty()
        }
        text(u,destinationLabel+"     ·     "+t("Résolution Android","Android handler")+" "+(if(live.resolves(intent))"✓" else "—"),26,79,838,1750,54,accent)
        val last=live.attempt?.takeIf {it.id==c.id && it.route==out.name}
        if(last!=null) text(u,live.stateLabel(last.strategy)+"   "+last.reason.takeIf {it.isNotBlank()}?.let(live::stateLabel).orEmpty(),22,79,966,1750,46,muted)
        val whenMs=prefs.getLong(key+"stamp",0)
        val whenText=if(whenMs>0) "   ·   "+Instant.ofEpochMilli(whenMs).atZone(zone).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) else ""
        text(u,t("Observation","Observation")+"   "+(results[verdict] ?: t("À vérifier sur le téléviseur","Awaiting TV verification"))+whenText,25,79,903,1750,55,muted)
    }
    private fun guide(){
        val now=live.guideClock.millis()
        val start=if(live.guideTime==0L) now-now%1800000L else live.guideTime
        val end=start+7200000L
        head(t("Guide TV","TV guide"),DateTimeFormatter.ofPattern("EEEE d MMMM",locale).withZone(zone).format(Instant.ofEpochMilli(start))+"   ·   "+live.time(start)+" – "+live.time(end))
        fun shift(ms:Long){live.guideTime=(start+ms).coerceIn(now-86400000L,now+7*86400000L);a.draw()}
        rows+=listOf(action("− 2 h","guide:prev",76,291,145){shift(-7200000)},action("+ 2 h","guide:next",235,291,145){shift(7200000)},
            action(t("Maintenant","Now"),"guide:now",394,291,240){live.guideTime=0;a.draw()},action(t("Demain","Tomorrow"),"guide:tomorrow",648,291,221){live.guideTime=Instant.ofEpochMilli(start).atZone(zone).plusDays(1).toInstant().toEpochMilli().coerceAtMost(now+7*86400000L);a.draw()},
            action(if(live.filter)t("Toutes","All") else t("Favoris","Favorites"),"guide:fav",883,291,205){live.filter=!live.filter;live.guideGroup=0;a.draw()},
            action(t("Source du guide","Guide source"),"guide:source",1104,291,345){guideSettings()},
            action("‹","guide:up",1528,291,125){live.guideGroup=(live.guideGroup-1).coerceAtLeast(0);a.draw()},
            action("›","guide:down",1671,291,125){live.guideGroup++;a.draw()})
        val active=live.channels.filter {it.enabled && (!live.filter || it.favorite)}
        live.guideGroup=live.guideGroup.coerceIn(0,(active.size-1).coerceAtLeast(0)/6)
        for(i in 0..3) text(u,live.time(start+i*1800000L),24,405+i*356,374,250,45,accent)
        if(active.isEmpty()) text(u,if(live.filter)t("Aucune chaîne favorite","No favorite channels") else t("Aucune chaîne active","No enabled channels"),30,78,451,1700,60,muted)
        active.drop(live.guideGroup*6).take(6).forEachIndexed { i,c->
            val y=438+i*91;val row=mutableListOf<View>()
            val label=action(c.number.toString()+"   "+c.name,"guide:"+c.id,76,y,304){live.selected=c.id;details(c)}
            label.setPadding(u.px(60),0,0,0);row+=label
            val logo=ImageView(a);u.place(u,logo,84,y+8,65,42);live.paintLogo(c,logo,70)
            val shows=live.programmes(c).filter {it.end>start && it.start<end}.sortedBy { it.start }
            var lastX=400
            for(s in shows.take(30)){
                val x=maxOf(lastX,400+((maxOf(start,s.start)-start)*1440/7200000L).toInt())
                val stop=400+((minOf(end,s.end)-start)*1440/7200000L).toInt()
                if(stop-x<14) continue
                val v=u.button(s.title,"show:"+c.id+":"+s.start,lift=false) {
                    if(live.guideClock.millis() in s.start until s.end) live.open(c)
                    else a.menu(s.title,live.time(s.start)+" – "+live.time(s.end)+"\n"+s.description,listOf(t("Fermer","Close") to {}))
                }
                v.background=u.shape(if(now in s.start until s.end)0xff335d66.toInt() else 0xff283746.toInt(),10)
                u.place(u,v,x,y,stop-x-5,66);row+=v;lastX=stop
            }
            if(shows.isEmpty()) text(u,t("Programme indisponible","Programme unavailable"),24,422,y,1250,58,muted)
            rows+=row
        }
        if(now in start until end) u.place(u,View(a).apply {setBackgroundColor(accent);alpha=.55f},400+((now-start)*1440/7200000L).toInt(),426,2,534)
    }
}
