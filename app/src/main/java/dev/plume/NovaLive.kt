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

internal data class TvAttempt(val id:String,val route:String,val strategy:String,val resolved:Boolean,val opened:Boolean,val whenMs:Long,val reason:String="")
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
    fun firstCataloguePage() {
        group=0
        selected=channels.firstOrNull { it.enabled && (!filter || it.favorite) }?.id.orEmpty()
    }
    var guideTime:Long=0
    var guideGroup=0
    private var demoRequested:String?=null
    var attempt:TvAttempt?=null
    var tuner=TunerSnapshot()
    var guideClock:java.time.Clock=java.time.Clock.systemUTC()
    var guideStamp=0L
    var guideState="idle"
    private var xmlShows=emptyMap<String,List<TvShow>>()
    private var tunerShows=emptyMap<String,List<TvShow>>()
    private var loadedGuide=false
    val french get()=prefs.getBoolean("tv_epg_fr",false)
    private val cache get()=AtomicFile(File(a.cacheDir,if(french) "nova-epg-fr-v1" else "nova-xmltv-v1"))
    var guideInfo:StationGuideData?=null
    /** Changes whenever the listings shown by the channel list may have changed. */
    val dataStamp:List<Any?> get()=listOf(tuner,guideStamp,guideState,System.identityHashCode(xmlShows))
    var guideHttp=0
    var guideSize=0
    var guideGzip=false
    var guideFailure=""
    private fun maybeGuide(){
        val now=guideClock.millis()
        if(guideStamp>0 && now-guideStamp>=86400000L && guideState=="ok") guideState="stale"
        val last=prefs.getLong("tv_epg_attempt",0)
        if(french && prefs.getBoolean("tv_epg_network",false) && now-guideStamp !in 0 until 86400000L &&
            (last==0L || now-last !in 0 until 3600000L)) loadGuide(null,true)
    }
    fun switchGuide(useFrench:Boolean){
        stopDownload();loadedGuide=false;guideInfo=null;xmlShows=emptyMap();guideStamp=0;guideFailure="";guideHttp=0;guideSize=0;guideGzip=false;guideState="idle"
        prefs.edit().putBoolean("tv_epg_fr",useFrench).remove("tv_epg_attempt").apply()
    }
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
    /** Set by the channel list while it is shown: refreshes its time-dependent labels without a rebuild. */
    var minuteTick:(()->Unit)?=null
    private val minute=object:Runnable {
        override fun run(){
            if(a.page in setOf("tv","tv:guide") && pending.isEmpty() && a.dialog==null) {
                if(!a.demo && guideJob?.isDone!=false) maybeGuide()
                // Audit P12: the channel list only shows the current programme and its progress. Those labels
                // are refreshed in place. The guide grid, whose time window moves, is still redrawn.
                val tick=minuteTick
                if(a.page=="tv" && tick!=null) tick() else a.draw()
            }
            main.postDelayed(this,60000-System.currentTimeMillis()%60000)
        }
    }
    fun restoreBanner(){if(a.page!="tv:pad" && pending.isNotEmpty()) banner(pending,channels.find { it.enabled && it.number==pending.toIntOrNull() },false)}
    fun logoSources(c:LiveChannel):List<String> = buildList {
        prefs.getString("art:tv:"+c.id,null)?.let {add("picked:"+it)}
        bundledStationArt[c.id]?.let {add("resource:"+it)}
        if(a.online) {
            guideInfo?.icons?.get(c.id)?.let(::add)
            tuner.matches[c.id]?.let {add(TvContract.buildChannelLogoUri(it.row).toString())}
        }
    }
    fun logo(c:LiveChannel)=logoSources(c).firstOrNull()
    fun stateLabel(code:String)=when(code) {
        "verified"->t("Lien direct confirmé sur cette version","Live link confirmed on this version")
        "verified_page"->t("Fiche confirmée sur cette version","Channel page confirmed on this version")
        "candidate"->t("Lien direct à vérifier","Live link awaiting verification")
        "unresolved"->t("Aucune activité compatible","No matching activity")
        "refused"->t("Lancement refusé","Launch refused")
        "no_page"->t("Aucune page configurée","No configured page")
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
    fun clearHistory(){prefs.edit().remove("tv_requested").remove("tv_opened").remove("tv_confirmed").remove("zap_selected").apply();attempt=null}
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
    var testOutlet=TvOutlet.MOLOTOV
    var draftLink:String?=null
    fun providerVersion(out:TvOutlet):String?=runCatching {
        val pkg=a.packageManager.getPackageInfo(out.pkg!!,0)
        (pkg.versionName ?: "—")+" ("+(if(android.os.Build.VERSION.SDK_INT>=28) pkg.longVersionCode else pkg.versionCode.toLong())+")"
    }.getOrNull()
    fun evidenceKey(c:LiveChannel,out:TvOutlet)="tv_link."+c.id+"."+out.name+"."
    fun evidence(c:LiveChannel,out:TvOutlet):String {
        val key=evidenceKey(c,out)
        val ver=providerVersion(out) ?: return ""
        return if(prefs.getString(key+"version",null)==ver) prefs.getString(key+"result","").orEmpty() else ""
    }
    fun rejectedLink(c:LiveChannel,out:TvOutlet,raw:String?)=raw!=null &&
        raw==prefs.getString(evidenceKey(c,out)+"tested",null) && evidence(c,out) in setOf("home","wrong","none","error")
    fun savedOutcome(c:LiveChannel,out:TvOutlet,raw:String?):String? {
        val key=evidenceKey(c,out)
        return prefs.getString(key+"savedResult",null)?.takeIf {
            raw!=null && raw==prefs.getString(key+"saved",null) && providerVersion(out)==prefs.getString(key+"savedVersion",null)
        }
    }
    fun testedLink(c:LiveChannel,out:TvOutlet):String? {
        val key=evidenceKey(c,out)
        val saved=prefs.getString(key+"saved",null)
        val raw=if(saved!=null && prefs.getString(key+"savedVersion",null)==providerVersion(out)) saved else if(out==TvOutlet.MOLOTOV) StationLinks.historical(c) else null
        if(rejectedLink(c,out,raw)) return null
        return raw
    }
    fun resolves(i:Intent?)=i!=null && handler(i,i.getPackage().orEmpty())
    fun resetLink(c:LiveChannel,out:TvOutlet) {
        val key=evidenceKey(c,out);val edit=prefs.edit()
        listOf("saved","savedVersion","savedResult","tested","result","version","stamp","opened").forEach {edit.remove(key+it)};edit.apply()
        draftLink=null
    }
    fun test(c:LiveChannel,out:TvOutlet,raw:String) {
        val intent=StationLinks.intent(raw,out) ?: return
        if(a.demo){toast(t("Passez aux données du téléviseur pour tester.","Switch to real TV data to test."));return}
        val resolved=resolves(intent)
        val opened=resolved && a.launch(intent)
        val key=evidenceKey(c,out)
        prefs.edit().putString(key+"tested",raw).putString(key+"version",providerVersion(out)).putString(key+"result",if(opened)"pending" else "error")
            .putBoolean(key+"opened",opened).putLong(key+"stamp",System.currentTimeMillis()).apply()
        attempt=TvAttempt(c.id,out.name,if(raw.startsWith("molotov:")) "candidate" else "page",resolved,opened,System.currentTimeMillis(),if(!resolved)"unresolved" else if(!opened)"refused" else "")
        if(!opened){toast(stateLabel(if(resolved)"refused" else "unresolved"));a.draw()}
    }
    /** Whether Android accepted a destination. [back] adds a way back to the row the channel was chosen from. */
    fun open(c:LiveChannel,route:String=c.preferred,back:(()->Unit)?=null):Boolean {
        if(!c.enabled || route !in c.routes) return false
        val row=back?.let {listOf(t("Revenir au Zapping","Back to Zapping") to it)}.orEmpty()
        selected=c.id
        val out=TvOutlet.entries.find { it.name==route }
        val pkg=out?.pkg ?: route.removePrefix("app:")
        if(a.demo) {
            demoRequested=c.id
            attempt=TvAttempt(c.id,route,"demo",false,false,System.currentTimeMillis())
            a.menu(c.name,t("Démonstration · destination simulée","Demo · simulated destination")+" · "+routeName(route),
                row+(t("Fermer","Close") to {}));return false
        }
        prefs.edit().putString("tv_requested",c.id).apply()
        val exact=out?.let { StationLinks.intent(testedLink(c,it),it) }
        val link=candidate(c,route)?.takeUnless { out!=null && rejectedLink(c,out,it.dataString) }
        val exactResolved=resolves(exact)
        var success=exact!=null && exactResolved && a.launch(exact)
        var resolved=exactResolved
        var strategy=when(out?.let {savedOutcome(c,it,exact?.dataString)}) {
            "live"->"verified"
            "page"->"verified_page"
            else->if(exact?.data?.scheme=="molotov") "candidate" else "page"
        }
        var reason=""
        if(!success) {
            if(exact!=null) reason=if(exactResolved)"refused" else "unresolved"
            strategy=if(route=="TUNER") "tuner" else "page"
            val pageResolved=resolves(link);resolved=pageResolved
            success=link!=null && pageResolved && a.launch(link)
            if(!success && reason.isEmpty()) reason=if(link==null)"no_page" else if(pageResolved)"refused" else "unresolved"
        }
        var actualRoute=route
        if(!success && route!="TUNER" && "TUNER" in c.routes) {
            val native=candidate(c,"TUNER")
            if(native!=null && handler(native,native.getPackage().orEmpty()) && a.launch(native)) {
                success=true;resolved=true;strategy="tuner";actualRoute="TUNER"
                toast(t("Ouverture de la chaîne TNT","Opening the tuner channel"))
            }
        }
        if(!success && out==TvOutlet.MOLOTOV) {
            val section=Intent(Intent.ACTION_VIEW,Uri.parse("https://www.molotov.tv/regarder-tv-direct")).setPackage(pkg)
            if(handler(section,pkg)) {
                resolved=true;strategy="section"
                toast(t("Ouverture du guide Molotov","Opening the Molotov guide"))
                success=a.launch(section)
            }
        }
        if(!success && route!="TUNER") {
            genericIntent(pkg)?.let {
                resolved=true;strategy="app"
                toast(t("Ouverture de l’application","Opening the app")+" · "+routeName(route))
                success=a.launch(it)
            }
        }
        if(success) {
            prefs.edit().putString("tv_opened",c.id).apply()
            if(a.page=="tv") a.returnToFirstChannel=true
        } else strategy="missing"
        attempt=TvAttempt(c.id,actualRoute,strategy,resolved,success,System.currentTimeMillis(),reason)
        if(!success) {
            val actions=mutableListOf<Pair<String,()->Unit>>()
            for(alt in c.routes.filter { it!=route && available(c,it) }) actions+=routeName(alt) to { open(c,alt,back);Unit }
            if(out?.pkg!=null) {
                val play=Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+out.pkg)).setPackage("com.android.vending")
                if(handler(play,"com.android.vending")) actions+=t("Voir sur Google Play","View on Google Play") to { a.launch(play) }
            }
            actions+=row
            actions+=t("Modifier la destination","Change destination") to { NovaLivePage(a).edit(c) }
            actions+=t("Fermer","Close") to {}
            a.menu(c.name,routeName(route)+" · "+t("Destination indisponible sur ce téléviseur","Destination unavailable on this TV"),actions)
        }
        return success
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
    fun virtualDigit(digit:Int) {
        main.removeCallbacks(expire)
        digits.appendVirtual(digit)
        a.refreshPad?.invoke()
    }
    fun virtualErase() { main.removeCallbacks(expire); digits.delete(); a.refreshPad?.invoke() }
    fun confirm(){
        val result=digits.finish(channels)
        if(a.page=="tv:pad") a.refreshPad?.invoke()
        applyNumber(result)
    }
    fun erase(){digits.delete();main.removeCallbacks(expire);if(pending.isEmpty()) removeOverlay() else {banner(pending,null,false);main.postAtTime(expire,digits.deadline)}}
    private fun applyNumber(result:ChannelDigits.Result) {
        main.removeCallbacks(expire)
        when(result) {
            ChannelDigits.Result.Pending->{banner(pending,channels.find { it.enabled && it.number==pending.toIntOrNull() },false);main.postAtTime(expire,digits.deadline)}
            ChannelDigits.Result.Invalid->{banner("—",null,true)}
            is ChannelDigits.Result.Selected->{
                banner(result.channel.number.toString(),result.channel,true)
                if(open(result.channel) && a.zapping.fromKeypad) a.zapping.openedFromKeypad(result.channel.id)
            }
        }
    }
    fun cancelNumber(){main.removeCallbacks(expire);digits.cancel();device=null;removeOverlay()}
    /** Forget pressed keys whose release will go to another window (dialog, other app). Audit B3. */
    fun releaseKeys(){held.clear()}
    private fun removeOverlay(){main.removeCallbacks(clearOverlay);overlay?.let { (it.parent as? ViewGroup)?.removeView(it) };overlay=null}
    fun banner(number:String,c:LiveChannel?,done:Boolean) {
        removeOverlay()
        val u=a.ui;val box=u.frame().apply {background=NovaGlass.drawable(u,GlassVariant.DEEP,18,a.fx.level,0xff967955.toInt());isFocusable=false}
        u.place(box,u.label(number,65,NovaDesign.accent,"sans-serif-medium").apply {fontFeatureSettings="tnum"},26,12,125,90)
        u.place(box,u.label(c?.name ?: if(done) t("Numéro inconnu","Unknown number") else t("Numéro de chaîne","Channel number"),30),159,13,251,54)
        u.place(box,u.label(c?.let { routeName(it.preferred) } ?: if(done) "" else t("Saisie en cours","Entering number"),23,NovaDesign.muted),160,67,380,35)
        val now=guideClock.millis()
        val show=c?.let { programmes(it).firstOrNull { s->now in s.start until s.end } }
        val caption=if(done && c!=null) t("Sélectionnée","Selected") else if(!done) t("En cours de saisie","Entering number") else ""
        u.place(box,u.label(listOfNotNull(caption.takeIf { it.isNotBlank() },show?.title).joinToString("  ·  "),18,NovaDesign.muted),26,108,508,32)
        if(c!=null) {val icon=ImageView(a);u.place(box,icon,418,15,115,77);paintLogo(c,icon,115)}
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
            val control=pending.isNotEmpty() && a.page!="tv:pad" && k in listOf(KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_NUMPAD_ENTER)
            val eligible=e.action==KeyEvent.ACTION_DOWN && (d!=null || zap || control) &&
                (tracking || prefs.getBoolean("tv_keys",true) && a.page in setOf("home","nba","today","discover","apps","tv","tv:guide","tv:pad"))
            if(eligible && held.add(pair) && e.repeatCount==0 && !e.isCanceled) {
                if(device!=null && device!=e.deviceId) cancelNumber()
                device=e.deviceId
                if(!tracking) when { d!=null->digit(d);zap->zap(k==KeyEvent.KEYCODE_CHANNEL_UP);k==KeyEvent.KEYCODE_BACK->cancelNumber();else->confirm() }
            }
            eligible
        }
        val navigation=k in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER || k in listOf(KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_HOME)
        if(tracking && (d!=null || zap || navigation || a.remote.safeKey(k) || k==KeyEvent.KEYCODE_UNKNOWN || isNumberKey(e)) && (e.action==KeyEvent.ACTION_DOWN || isUp)) {
            if(events.size>=10) events.removeFirst()
            val name=when(k) {
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9->"KEYCODE_"+d
                in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9->"KEYCODE_NUMPAD_"+d
                KeyEvent.KEYCODE_CHANNEL_UP->"KEYCODE_CHANNEL_UP"
                else->KeyEvent.keyCodeToString(k)
            }
            capabilities+=k;events.addLast("NOVA · "+name+" ("+k+")  ·  "+(if(isUp) "UP" else "DOWN")+"  ·  scan "+e.scanCode+"  ·  0x"+e.source.toString(16)+"  ·  ×"+e.repeatCount+"  ·  "+e.eventTime+" ms  ·  "+(if(consumed) "✓" else "—"))
            if(d!=null || zap) a.draw() else a.ui.post {if(recording && a.page=="tv:remote") a.draw()}
        }
        return consumed
    }
    fun prepareExtraGuide(){
        if(french && guideJob?.isDone!=false && (guideInfo==null || guideInfo?.shows?.none {it.channel==extraGuideChannel.id}==true)) loadGuide(null,false)
    }
    fun extraListings():List<TvShow> = if(guideClock.millis()-guideStamp in 0..48*3600000L)
        xmlShows[extraGuideChannel.id].orEmpty() else emptyList()
    fun programmes(c:LiveChannel):List<TvShow> {
        val now=guideClock.millis()
        if(a.demo) return NovaLiveDemo.shows(c,now,prefs.getString("scenario","cinema"))
        val xml=if(now-guideStamp in 0..48*3600000L) xmlShows[c.id].orEmpty() else emptyList()
        return (xml+tunerShows[c.id].orEmpty()).distinctBy { it.start }.sortedBy { it.start }
    }
    fun refreshTuner(){
        tunerJob?.cancel(true);signal?.cancel();val s=CancellationSignal();signal=s
        val list=channels;val now=guideClock.millis();val ver=++token
        tunerJob=worker.submit {
            val snap=runCatching { tunerRead(a,list,s,now) }.getOrNull() ?: return@submit
            main.post { if(ver==token && !a.isDestroyed && !s.isCanceled) {
                tunerKnown=true
                if(snap!=tuner) {
                    tuner=snap;tunerShows=snap.shows.groupBy { it.channel }
                    if(a.page=="tv:pad") a.refreshPad?.invoke() else if(a.page.startsWith("tv") && pending.isEmpty()) a.draw()
                    a.zapping.dataChanged()
                }
            } }
        }
    }
    private var lastTunerRequest=0L
    fun start(){main.removeCallbacks(minute);main.postDelayed(minute,60000-System.currentTimeMillis()%60000);if(!a.demo) {
        val stamp=android.os.SystemClock.elapsedRealtime()
        if(a.page!="tv:pad" || lastTunerRequest==0L || stamp-lastTunerRequest>=60000L){
            lastTunerRequest=stamp;refreshTuner()
        }
        if(guideJob?.isDone!=false) {if(!loadedGuide) loadGuide(null,false) else maybeGuide()}}}
    fun pause(){main.removeCallbacks(minute);token++;generation++;signal?.cancel();guideJob?.cancel(true);tunerJob?.cancel(true);held.clear();cancelNumber();recording=false;events.clear()}
    fun close(){pause();worker.shutdownNow();main.removeCallbacksAndMessages(null)}
    fun stopDownload(){generation++;guideJob?.cancel(true)}
    fun clearGuide(){
        val file=cache;stopDownload();loadedGuide=true;xmlShows=emptyMap();guideInfo=null;guideStamp=0;guideState="empty"
        worker.execute {file.delete()};a.draw()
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
    private var tunerKnown=false
    /**
     * What NOVA Zapping shows comes from what is already on the television: the saved guide and the tuner
     * listings are read once if no page has done it yet. This never starts a download.
     */
    fun prepareGuide() {
        if(a.demo) return
        if(!tunerKnown) refreshTuner()
        if(!loadedGuide && guideJob?.isDone!=false) loadGuide(null,false,follow=false)
    }
    /** [follow]: a cache read may be followed by the daily download that the guide settings allow. */
    fun loadGuide(uri:Uri?,network:Boolean,follow:Boolean=true) {
        if(network && !prefs.getBoolean("tv_epg_network",false)) return
        guideJob?.cancel(true);val ver=++generation;val list=channels;val now=guideClock.millis()
        val automatic=french && uri==null
        val url=if(automatic) FRENCH_TV_GUIDE else prefs.getString("tv_epg_url","").orEmpty()
        val file=if(uri!=null) AtomicFile(File(a.cacheDir,"nova-xmltv-v1")) else cache
        val includeExtra=a.extra.enabled
        val fromCache=uri==null && !network
        if(network) prefs.edit().putLong("tv_epg_attempt",now).apply()
        val modified=if(automatic && file.baseFile.isFile) prefs.getLong("tv_epg_modified",0) else 0
        guideJob=worker.submit {
            var response=0
            try {
                val download=if(network) downloadGuide(URL(url),modified) else null
                response=download?.status ?: 0
                val bytes=when {
                    uri!=null->a.contentResolver.openInputStream(uri)!!.use { boundedTvBytes(it,6*1024*1024) }
                    download?.bytes!=null->download.bytes
                    else->file.openRead().use { boundedTvBytes(it,6*1024*1024) }
                }
                val stamp=if(fromCache) file.baseFile.lastModified() else now
                val fresh=now-stamp in 0..48*3600000L
                val parsed=if(fresh) parseGuide(bytes,if(automatic && includeExtra) list+extraGuideChannel else list,now,automatic) else null
                if(automatic && network) require(parsed!=null && parsed.shows.any {it.end>now})
                if(Thread.currentThread().isInterrupted) return@submit
                if(!fresh && fromCache) file.delete()
                if(!fromCache) {
                    if(response==304) file.baseFile.setLastModified(now)
                    else {val stream=file.startWrite();try {stream.write(bytes);file.finishWrite(stream)} catch(e:Exception){file.failWrite(stream);throw e}}
                }
                main.post {if(ver==generation && !a.isDestroyed){
                    if(uri!=null && french) prefs.edit().putBoolean("tv_epg_fr",false).remove("tv_epg_network").apply()
                    if(automatic && response==200) prefs.edit().putLong("tv_epg_modified",download!!.lastModified).apply()
                    xmlShows=parsed?.shows.orEmpty().groupBy { it.channel };guideInfo=parsed;guideSize=bytes.size;guideGzip=bytes.take(2)==listOf(31.toByte(),139.toByte())
                    guideStamp=stamp;loadedGuide=true;guideState=if(fresh && (!automatic || now-stamp<86400000L)) "ok" else "stale";guideFailure=""
                    if(network) guideHttp=response
                    a.extra.guideChanged()
                    if(a.page.startsWith("tv")) a.draw()
                    a.zapping.dataChanged()
                    if(fromCache && automatic && follow) maybeGuide()
                }}
            } catch(e:Exception){main.post {if(ver==generation){
                loadedGuide=true;guideState=if(fromCache && !file.baseFile.exists()) "empty" else "error"
                guideFailure=when(e){is GuideHttp->"HTTP";is java.net.SocketTimeoutException->"timeout";is java.io.IOException->"I/O";else->"XML"}
                if(automatic && (fromCache || response==304)) prefs.edit().remove("tv_epg_modified").apply()
                if(network) guideHttp=(e as? GuideHttp)?.status ?: response
                if(a.page.startsWith("tv")) a.draw()
                a.zapping.dataChanged()
                if(fromCache && automatic && follow) maybeGuide()
            }}}
        }
    }
}
