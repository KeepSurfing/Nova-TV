package dev.plume

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.tv.TvContract
import android.net.Uri
import android.os.*
import android.view.*
import android.widget.*
import java.io.File
import android.util.AtomicFile
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.Future

internal data class TvAttempt(val id:String,val route:String,val strategy:String,val resolved:Boolean,val opened:Boolean,val whenMs:Long)
internal class NovaLive(val a:NovaHomeActivity) {
    val prefs get()=a.prefs
    fun t(fr:String,en:String)=a.words(fr,en)
    val main=Handler(Looper.getMainLooper())
    private val worker=Executors.newSingleThreadExecutor()
    private var guideJob:Future<*>?=null
    private var tunerJob:Future<*>?=null
    private var signal:CancellationSignal?=null
    private var generation=0
    private var token=0
    private var bookKey:String?=null
    private var book:List<LiveChannel> = defaultChannels
    val channels:List<LiveChannel> get() {
        val stored=prefs.getString("tv_book",null)
        if(stored!=bookKey) {book=stored?.let { runCatching { ChannelBook.decode(it) }.getOrDefault(defaultChannels) } ?: defaultChannels;bookKey=stored}
        return book
    }
    var selected="tf1"
    var filter=false
    var group=0
    fun revealSelected() {
        val index=channels.filter { it.enabled && (!filter || it.favorite) }.indexOfFirst { it.id==selected }
        if(index>=0) group=index/12
    }
    var guideTime:Long=0
    var guideGroup=0
    private var demoRequested:String?=null
    var attempt:TvAttempt?=null
    var tuner=TunerSnapshot()
    var guideStamp=0L
    var guideState="idle"
    private var xmlShows=emptyMap<String,List<TvShow>>()
    private var tunerShows=emptyMap<String,List<TvShow>>()
    private var loadedGuide=false
    private val cache=AtomicFile(File(a.cacheDir,"nova-xmltv-v1"))
    private val digits=ChannelDigits(SystemClock::uptimeMillis)
    private val held=mutableSetOf<Pair<Int,Int>>()
    private var device:Int?=null
    var recording=false
    val events=ArrayDeque<String>()
    val capabilities=mutableSetOf<Int>()
    var overlay:View?=null
    val pending get()=digits.buffer
    val shown get()=channels.find { it.id==selected } ?: channels.first()
    private val expire=Runnable { applyNumber(digits.finish(channels)) }
    private val clearOverlay=Runnable { removeOverlay() }
    fun time(ms:Long)=DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(ms))
    fun routeName(key:String)=TvOutlet.entries.find { it.name==key }?.label ?: a.apps.find { it.pkg==key.removePrefix("app:") }?.label ?: key.removePrefix("app:")
    private val minute=object:Runnable {
        override fun run(){
            if(a.page in setOf("tv","tv:guide") && pending.isEmpty() && a.dialog==null) a.draw()
            main.postDelayed(this,60000-System.currentTimeMillis()%60000)
        }
    }
    fun restoreBanner(){if(pending.isNotEmpty()) banner(pending,channels.find { it.enabled && it.number==pending.toIntOrNull() },false)}
    fun logo(c:LiveChannel):String? {
        prefs.getString("art:tv:"+c.id,null)?.let { return "picked:"+it }
        if(a.demo || !prefs.getBoolean("publisher_art",false)) return null
        return tuner.matches[c.id]?.let { TvContract.buildChannelLogoUri(it.row).toString() }
    }
    fun stateLabel(code:String)=when(code) {
        "demo"->t("Démonstration","Demo")
        "page"->t("Page de la chaîne","Channel page")
        "app"->t("Application seule","Application home")
        "tuner"->"TNT"
        "section"->t("Rubrique direct","Live section")
        "missing","unavailable"->t("Indisponible","Unavailable")
        "absent"->t("Aucun tuner visible","No visible tuner")
        "denied"->t("Accès refusé","Access denied")
        "empty"->t("Aucun guide","Empty guide")
        "stale"->t("Guide expiré","Expired guide")
        "ok"->t("Disponible","Available")
        "no_guide"->t("Chaînes sans guide","Channels without listings")
        "error"->t("Échec de lecture","Read failed")
        else->t("Non consulté","Unchecked")
    }
    fun replace(list:List<LiveChannel>) {
        val encoded=ChannelBook.encode(list)
        prefs.edit().putString("tv_book",encoded).apply();cancelNumber();refreshMappings()
    }
    fun refreshMappings(){
        if(!a.demo && a.page.startsWith("tv")) {refreshTuner();if(loadedGuide) loadGuide(null,false)}
    }
    fun update(c:LiveChannel) {
        val list=channels.filterNot { it.id==c.id }+c
        try {replace(list);selected=c.id;a.draw()} catch(_:IllegalArgumentException) { toast(t("Numéro ou identifiant guide déjà utilisé, ou valeur incorrecte.","Number or guide ID already used, or invalid value.")) }
    }
    fun clearHistory(){prefs.edit().remove("tv_requested").remove("tv_opened").remove("tv_confirmed").apply();attempt=null}
    fun toast(s:String)=Toast.makeText(a,s,Toast.LENGTH_SHORT).show()
    fun installed(key:String):Boolean {
        if(key=="TUNER") return tuner.channels.isNotEmpty()
        val pkg=TvOutlet.entries.find { it.name==key }?.pkg ?: key.removePrefix("app:")
        return genericIntent(pkg)!=null
    }
    private fun genericIntent(pkg:String):Intent? {
        if(pkg==a.packageName) return null
        val pm=a.packageManager
        val intent=pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: return null
        if(intent.action!=Intent.ACTION_MAIN || intent.component?.packageName!=pkg) return null
        return intent.setPackage(pkg).takeIf { allowedHandler(it,pkg,0) }
    }
    private fun allowedHandler(intent:Intent,pkg:String,flags:Int):Boolean {
        val info=a.packageManager.resolveActivity(intent,flags)?.activityInfo ?: return false
        return info.packageName==pkg && info.exported && info.enabled && info.applicationInfo.enabled &&
            (info.permission==null || a.checkSelfPermission(info.permission)==PackageManager.PERMISSION_GRANTED)
    }
    private fun handler(intent:Intent,pkg:String):Boolean {
        if(intent.action!=Intent.ACTION_VIEW || intent.getPackage()!=pkg) return false
        return allowedHandler(intent,pkg,PackageManager.MATCH_DEFAULT_ONLY)
    }
    fun candidate(c:LiveChannel,key:String):Intent? {
        val outlet=TvOutlet.entries.find { it.name==key } ?: return null
        if(outlet==TvOutlet.TUNER) {
            val row=tuner.matches[c.id] ?: return null
            val intent=Intent(Intent.ACTION_VIEW,TvContract.buildChannelUri(row.row))
            val info=a.packageManager.queryIntentActivities(intent,PackageManager.MATCH_DEFAULT_ONLY).firstOrNull { it.activityInfo.exported && (it.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM)!=0 } ?: return null
            return intent.setPackage(info.activityInfo.packageName)
        }
        val url=channelPage(c,outlet) ?: return null
        if(!safeChannelUrl(url,outlet)) return null
        return Intent(Intent.ACTION_VIEW,Uri.parse(url)).setPackage(outlet.pkg)
    }
    fun canResolve(c:LiveChannel,key:String)=candidate(c,key)?.let { handler(it,it.getPackage().orEmpty()) }==true
    fun open(c:LiveChannel,route:String=c.preferred) {
        if(!c.enabled || route !in c.routes) return
        selected=c.id
        val out=TvOutlet.entries.find { it.name==route }
        val pkg=out?.pkg ?: route.removePrefix("app:")
        if(a.demo) {
            demoRequested=c.id
            attempt=TvAttempt(c.id,route,"demo",false,false,System.currentTimeMillis())
            a.menu(c.name,t("Démonstration · destination simulée","Demo · simulated destination")+" · "+routeName(route),
                listOf(t("Fermer","Close") to {}));return
        }
        prefs.edit().putString("tv_requested",c.id).apply()
        val link=candidate(c,route)
        val resolved=link?.let { handler(it,it.getPackage().orEmpty()) }==true
        var strategy=if(route=="TUNER") "tuner" else "page"
        var success=link!=null && resolved && a.launch(link)
        var actualRoute=route
        if(!success && route!="TUNER" && "TUNER" in c.routes) {
            val native=candidate(c,"TUNER")
            if(native!=null && handler(native,native.getPackage().orEmpty()) && a.launch(native)) {
                success=true;strategy="tuner";actualRoute="TUNER"
                toast(t("Ouverture de la chaîne TNT","Opening the tuner channel"))
            }
        }
        if(!success && out==TvOutlet.MOLOTOV) {
            val section=Intent(Intent.ACTION_VIEW,Uri.parse("https://www.molotov.tv/regarder-tv-direct")).setPackage(pkg)
            if(handler(section,pkg)) {
                strategy="section"
                toast(t("Ouverture du guide Molotov","Opening the Molotov guide"))
                success=a.launch(section)
            }
        }
        if(!success && route!="TUNER") {
            genericIntent(pkg)?.let {
                strategy="app"
                toast(t("Ouverture de l’application","Opening the app")+" · "+routeName(route))
                success=a.launch(it)
            }
        }
        if(success) prefs.edit().putString("tv_opened",c.id).apply() else strategy="missing"
        attempt=TvAttempt(c.id,actualRoute,strategy,resolved,success,System.currentTimeMillis())
        if(!success) {
            val actions=mutableListOf<Pair<String,()->Unit>>()
            for(alt in c.routes.filter { it!=route && available(c,it) }) actions+=routeName(alt) to { open(c,alt) }
            if(out?.pkg!=null) {
                val play=Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+out.pkg)).setPackage("com.android.vending")
                if(handler(play,"com.android.vending")) actions+=t("Voir sur Google Play","View on Google Play") to { a.launch(play) }
            }
            actions+=t("Modifier la destination","Change destination") to { NovaLivePage(a).edit(c) }
            actions+=t("Fermer","Close") to {}
            a.menu(c.name,routeName(route)+" · "+t("Destination indisponible sur ce téléviseur","Destination unavailable on this TV"),actions)
        }
    }
    fun available(c:LiveChannel,route:String)=if(route=="TUNER") tuner.matches[c.id]!=null && canResolve(c,route) else installed(route) || canResolve(c,route)
    fun zap(up:Boolean) {
        cancelNumber()
        val last=if(a.demo) demoRequested else prefs.getString("tv_requested",null)
        val from=channels.find { it.id==last }?.number
        val ordered=channels.filter { it.enabled && (!prefs.getBoolean("tv_zap_favs",false) || it.favorite) }
        val wrap=prefs.getBoolean("tv_wrap",true)
        val skip=prefs.getBoolean("tv_skip_missing",false)
        var number=from
        val visited=mutableSetOf<String>()
        while(true) {
            val c=adjacentChannel(ordered,number,up,wrap) ?: break
            if(!visited.add(c.id)) break
            val route=if(skip && !a.demo) c.routes.firstOrNull {available(c,it)} else c.preferred
            if(route!=null) {open(c,route);return}
            number=c.number
        }
        toast(t("Aucune chaîne suivante","No further channel"))
    }
    fun digit(d:Int) {
        main.removeCallbacks(expire)
        val result=digits.enter(d,channels,prefs.getInt("tv_timeout",900))
        applyNumber(result)
    }
    fun confirm()=applyNumber(digits.finish(channels))
    fun erase(){digits.delete();main.removeCallbacks(expire);if(pending.isEmpty()) removeOverlay() else {banner(pending,null,false);main.postAtTime(expire,digits.deadline)}}
    private fun applyNumber(result:ChannelDigits.Result) {
        main.removeCallbacks(expire)
        when(result) {
            ChannelDigits.Result.Pending->{banner(pending,channels.find { it.enabled && it.number==pending.toIntOrNull() },false);main.postAtTime(expire,digits.deadline)}
            ChannelDigits.Result.Invalid->{banner("—",null,true)}
            is ChannelDigits.Result.Selected->{banner(result.channel.number.toString(),result.channel,true);open(result.channel)}
        }
    }
    fun cancelNumber(){main.removeCallbacks(expire);digits.cancel();device=null;removeOverlay()}
    private fun removeOverlay(){main.removeCallbacks(clearOverlay);overlay?.let { (it.parent as? ViewGroup)?.removeView(it) };overlay=null}
    fun banner(number:String,c:LiveChannel?,done:Boolean) {
        removeOverlay()
        val u=a.ui;val box=u.frame().apply {background=u.shape(0xf1253341.toInt(),18,0xff967955.toInt());isFocusable=false}
        u.place(box,u.label(number,65,NovaDesign.accent,"sans-serif-medium").apply {fontFeatureSettings="tnum"},26,12,125,90)
        u.place(box,u.label(c?.name ?: if(done) t("Numéro inconnu","Unknown number") else t("Numéro de chaîne","Channel number"),30),159,13,385,54)
        u.place(box,u.label(c?.let { routeName(it.preferred) } ?: if(done) "" else t("Saisie en cours","Entering number"),23,NovaDesign.muted),160,67,380,35)
        val now=System.currentTimeMillis()
        val show=c?.let { programmes(it).firstOrNull { s->now in s.start until s.end } }
        val caption=if(done && c!=null) t("Sélectionnée","Selected") else if(!done) t("En cours de saisie","Entering number") else ""
        u.place(box,u.label(listOfNotNull(caption.takeIf { it.isNotBlank() },show?.title).joinToString("  ·  "),18,NovaDesign.muted),26,108,508,32)
        c?.let { ch->logo(ch)?.let { key->
            val icon=ImageView(a).apply {scaleType=ImageView.ScaleType.FIT_CENTER}
            u.place(box,icon,450,22,78,60);a.art.load(key,"tv:"+ch.id,false,u.px(100)){image->icon.setImageBitmap(image)}
        } }
        u.place(u,box,1280,155,560,152);box.translationZ=u.px(16).toFloat();overlay=box
        if(done) main.postDelayed(clearOverlay,1500)
    }
    fun key(e:KeyEvent):Boolean {
        val k=e.keyCode
        val d=when(k){in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9->k-KeyEvent.KEYCODE_0
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9->k-KeyEvent.KEYCODE_NUMPAD_0;else->null}
        val zap=k==KeyEvent.KEYCODE_CHANNEL_UP || k==KeyEvent.KEYCODE_CHANNEL_DOWN
        val pair=e.deviceId to k
        val editing=a.currentFocus is EditText
        if(editing) return false
        val tracking=recording && a.page=="tv:remote"
        val isUp=e.action==KeyEvent.ACTION_UP
        val consumed=if(isUp) held.remove(pair) else {
            val control=pending.isNotEmpty() && (a.page!="tv:pad" || k==KeyEvent.KEYCODE_BACK) && k in listOf(KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_NUMPAD_ENTER)
            val eligible=e.action==KeyEvent.ACTION_DOWN && (d!=null || zap || control) &&
                (tracking || prefs.getBoolean("tv_keys",true) && a.page in setOf("home","nba","apps","tv","tv:guide","tv:pad"))
            if(eligible && held.add(pair) && e.repeatCount==0 && !e.isCanceled) {
                if(device!=null && device!=e.deviceId) cancelNumber()
                device=e.deviceId
                if(!tracking) when { d!=null->digit(d);zap->zap(k==KeyEvent.KEYCODE_CHANNEL_UP);k==KeyEvent.KEYCODE_BACK->cancelNumber();else->confirm() }
            }
            eligible
        }
        if(tracking && (d!=null || zap) && (e.action==KeyEvent.ACTION_DOWN || isUp)) {
            if(events.size>=10) events.removeFirst()
            val name=when(k) {
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9->"KEYCODE_"+d
                in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9->"KEYCODE_NUMPAD_"+d
                KeyEvent.KEYCODE_CHANNEL_UP->"KEYCODE_CHANNEL_UP"
                else->"KEYCODE_CHANNEL_DOWN"
            }
            capabilities+=k;events.addLast(name+" ("+k+")  ·  "+(if(isUp) "UP" else "DOWN")+"  ·  0x"+e.source.toString(16)+"  ·  ×"+e.repeatCount+"  ·  "+e.eventTime+" ms  ·  "+(if(consumed) "✓" else "—"))
            a.draw()
        }
        return consumed
    }
    fun programmes(c:LiveChannel):List<TvShow> {
        val now=System.currentTimeMillis()
        if(a.demo) return NovaLiveDemo.shows(c,now,prefs.getString("scenario","cinema"))
        val xml=if(now-guideStamp in 0..48*3600000L) xmlShows[c.id].orEmpty() else emptyList()
        return (xml+tunerShows[c.id].orEmpty()).distinctBy { it.start }.sortedBy { it.start }
    }
    fun refreshTuner(){
        tunerJob?.cancel(true);signal?.cancel();val s=CancellationSignal();signal=s
        val list=channels;val now=System.currentTimeMillis();val ver=++token
        tunerJob=worker.submit {
            val snap=runCatching { tunerRead(a,list,s,now) }.getOrNull() ?: return@submit
            main.post { if(ver==token && !a.isDestroyed && !s.isCanceled) {tuner=snap;tunerShows=snap.shows.groupBy { it.channel };if(a.page.startsWith("tv") && pending.isEmpty()) a.draw()} }
        }
    }
    fun start(){main.removeCallbacks(minute);main.postDelayed(minute,60000-System.currentTimeMillis()%60000);if(!a.demo) {refreshTuner();if(!loadedGuide && guideJob?.isDone!=false) loadGuide(null,false)}}
    fun pause(){main.removeCallbacks(minute);token++;generation++;signal?.cancel();guideJob?.cancel(true);tunerJob?.cancel(true);held.clear();cancelNumber();recording=false;events.clear()}
    fun close(){pause();worker.shutdownNow();main.removeCallbacksAndMessages(null)}
    fun stopDownload(){generation++;guideJob?.cancel(true)}
    fun clearGuide(){
        stopDownload();loadedGuide=true;xmlShows=emptyMap();guideStamp=0;guideState="empty"
        worker.execute {cache.delete()};a.draw()
    }
    fun document(code:Int,uri:Uri) {
        if(code==94){loadGuide(uri,false);return}
        if(code==95) {
            val data=ChannelBook.backup(channels,prefs.all)
            worker.execute {
                val ok=runCatching {a.contentResolver.openOutputStream(uri,"wt")!!.bufferedWriter().use {it.write(data)}}.isSuccess
                main.post {if(!a.isDestroyed) toast(if(ok)t("Catalogue exporté","Catalogue exported") else t("Échec de l’export","Export failed"))}
            }
        } else if(code==96) worker.execute {
            val parsed=runCatching { a.contentResolver.openInputStream(uri)!!.use { ChannelBook.restore(boundedTvBytes(it,SettingsTransfer.TV_LIMIT).toString(Charsets.UTF_8)) } }.getOrNull()
            main.post {if(!a.isDestroyed) {
                if(parsed==null) toast(t("Catalogue invalide","Invalid catalogue"))
                else a.menu(t("Importer le catalogue ?","Import catalogue?"),t("Remplacer les chaînes, numéros et favoris.","Replace channels, numbers and favorites."),listOf(t("Annuler","Cancel") to {},t("Importer","Import") to {val editor=prefs.edit().putString("tv_book",ChannelBook.encode(parsed.first)); for((k,v) in parsed.second) if(v is Boolean) editor.putBoolean(k,v) else editor.putInt(k,v as Int);editor.apply();cancelNumber();refreshMappings();group=0;a.draw(false)}))
            }}
        }
    }
    fun loadGuide(uri:Uri?,network:Boolean) {
        if(network && !prefs.getBoolean("tv_epg_network",false)) return
        guideJob?.cancel(true);val ver=++generation;val list=channels;val now=System.currentTimeMillis()
        val url=prefs.getString("tv_epg_url","").orEmpty()
        val fromCache=uri==null && !network
        guideJob=worker.submit {
            try {
                val bytes=when { uri!=null->a.contentResolver.openInputStream(uri)!!.use { boundedTvBytes(it,6*1024*1024) }
                    network->downloadGuide(URL(url));else->cache.openRead().use { boundedTvBytes(it,6*1024*1024) } }
                val stamp=if(fromCache) cache.baseFile.lastModified() else now
                if(fromCache && now-stamp !in 0..48*3600000L) cache.delete()
                val shows=if(now-stamp in 0..48*3600000L) readXmlGuide(bytes,list,now) else emptyList()
                if(!fromCache && !Thread.currentThread().isInterrupted) {
                    val stream=cache.startWrite();try {stream.write(bytes);cache.finishWrite(stream)} catch(e:Exception){cache.failWrite(stream);throw e}
                }
                main.post {if(ver==generation && !a.isDestroyed){xmlShows=shows.groupBy { it.channel };guideStamp=stamp;loadedGuide=true;guideState=if(now-stamp>48*3600000L) "stale" else "ok";if(a.page.startsWith("tv")) a.draw()}}
            } catch(_:Exception){main.post {if(ver==generation){loadedGuide=true;guideState=if(fromCache && !cache.baseFile.exists()) "empty" else "error";if(a.page.startsWith("tv")) a.draw()}}}
        }
    }
}
