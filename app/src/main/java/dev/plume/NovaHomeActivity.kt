package dev.plume

import android.app.Activity
import android.app.Dialog
import android.content.*
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Color
import android.media.tv.TvContract
import android.net.Uri
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future
import dev.plume.accel.AccelStore
import dev.plume.accel.NovaAccel
import dev.plume.accel.SystemAccelLink

class NovaHomeActivity : Activity() {
    internal val prefs by lazy { getSharedPreferences("nova.v1", MODE_PRIVATE) }
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    internal val discover by lazy { NovaDiscover(this) }
    internal val history by lazy { ObservedHistory(getSharedPreferences("nova.observed.v1",MODE_PRIVATE),art.stills) }
    internal val hardware by lazy {NovaHardware(this)}
    private val fxController=lazy {NovaFx(this)}
    internal val lab by lazy {NovaLabMeter(this)}
    private val labSurfaceController=lazy {NovaLabSurface(this)}
    /** The patterns and the diagnostic player of the Quality Lab. */
    internal val labSurface by labSurfaceController
    private val accelController=lazy {
        NovaAccel(AccelStore(java.io.File(noBackupFilesDir,"nova-accel.json")),SystemAccelLink(applicationContext),{window}) {
            if(page=="diag:lab-accel" && active && !isDestroyed) draw()
        }
    }
    /** The acceleration lab. Nothing of it exists until its screen is opened. */
    internal val accel by accelController
    internal fun releaseAccel() {if(accelController.isInitialized()) accel.release()}
    internal val livingBytes get()=pages.values.sumOf {(it.page as? NovaHomePage)?.livingBytes ?: 0L}
    internal val logoBytes get()=(if(nbaController.isInitialized()) nba.imageBytes else 0L)+(if(overnightController.isInitialized()) night.imageBytes else 0L)
    internal fun restBackdrop() {if(::ui.isInitialized) (ui.page as? NovaHomePage)?.rest()}
    internal fun trimLogos() {
        if(nbaController.isInitialized()) nba.trimImages()
        if(overnightController.isInitialized()) night.trimImages()
    }
    /** The motion coordinator and the visual quality level, shared by every page. */
    internal val fx by fxController
    internal val remote by lazy { NovaRemoteSetup(this) }
    internal val zapping by lazy { NovaZapping(this) }
    internal val startedAt=SystemClock.elapsedRealtime()
    internal var focusToDrawMs:Long?=null
    internal var firstLayoutMs:Long?=null
    internal val comparison=PublicationComparison()
    internal val art by lazy { NovaArtwork(applicationContext) }
    private val keeper by lazy { NovaKeeper(art) {active && online && !offline && history.enabled} }
    private val warmController=lazy { NovaWarm(this) }
    internal val warm by warmController
    /** Only while NOVA is the focused window, and not for the page being shown, which asks for itself. */
    private val prepareData=Runnable {
        if(!active || demo || !hasWindowFocus() || page=="nba" || page=="today") return@Runnable
        if(prefs.getBoolean("nba_network",false)) warm.run()
        if(prefs.getBoolean("weather_network",false)) weather.prefetch()
    }
    private lateinit var host: FrameLayout
    internal lateinit var ui: NovaStage
    private var header:NovaHeader?=null
    internal var previousSection:String?=null
    private var retirePage:(()->Unit)?=null
    internal var page = "home"
    internal var returnToFirstChannel=false
    private var hasCatalogueReturn=false
    private var catalogueGroup=0
    private var catalogueChannel="tf1"
    internal val live by lazy { NovaLive(this) }
    private val nbaController=lazy { NovaNbaController(this) }
    internal val nba by nbaController
    internal val lastCanvas get()=if(::ui.isInitialized && ui.canvasWidth>0) "${ui.canvasWidth} × ${ui.canvasHeight}" else previousCanvas
    private var previousCanvas:String?=null
    internal var lastMediaOriginal:String?=null
    internal var backdropInfo:BackdropInfo?=null
    internal var lastMediaGeometry:BackdropInfo?=null
    internal var lastBackdropKey:String?=null
    internal var wallClock:()->Long={System.currentTimeMillis()}
    internal var previewArt:java.lang.ref.WeakReference<android.graphics.Bitmap>?=null
    internal var rawBackdrop=false
    private var homePage:NovaHomePage?=null
    internal var nbaView: NovaNbaHub? = null
    internal var todayView: NovaTodayPage? = null
    private val weatherController=lazy { NovaWeather(this) }
    internal val weather by weatherController
    private val overnightController=lazy { NovaOvernight(this) }
    internal val night by overnightController
    internal var libraryFilter = "all"
    internal var libraryQuery = ""
    private var artPackage: String? = null
    internal fun words(fr: String,en: String) = if (resources.configuration.locales[0].language == "fr") fr else en
    private val destinations=android.util.LruCache<Pair<String,String>,Boolean>(40)
    internal fun canResume(p:NovaProgram):Boolean {
        val uri=p.resume ?: return false
        val key=p.pkg to uri
        return destinations.get(key) ?: (safeResume(p.pkg,uri)?.resolveActivity(packageManager)!=null).also {destinations.put(key,it)}
    }
    private var keypadReturn="tv"
    private var keypadFocus:String?=null
    internal var refreshPad:(()->Unit)?=null
    private var underPad:NovaStage?=null
    private val pageFocus=mutableMapOf<String,String>()
    /** Audit step D: the section pages, attached to the window and hidden between two visits. */
    private val pages=mutableMapOf<String,NovaStage>()
    private val releaseApps=Runnable { pages["apps"]?.takeIf {it!==ui && it!==underPad}?.let(::drop) }
    internal fun motionAllowed()=android.animation.ValueAnimator.areAnimatorsEnabled() && !prefs.getBoolean("reduced",false) && prefs.getString("quality","auto") != "performance"
    internal fun pageUnit()=minOf(host.width/1920f,host.height/1080f)
    /** Where an overlay goes, above the pages, once the window has been measured. */
    internal fun overlayHost():FrameLayout? = if(::host.isInitialized && ::ui.isInitialized && host.width>0 && !isDestroyed) host else null
    private fun stampOf(section:String)=pageStamp(section,pageUnit(),motionAllowed(),host.width,host.height)
    private fun block(stage:NovaStage) {
        stage.retiring=true;stage.descendantFocusability=ViewGroup.FOCUS_BLOCK_DESCENDANTS
        stage.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }
    /** Takes a page off screen: a kept section page stays attached and hidden, any other page is dropped. */
    private fun retire(stage:NovaStage) {
        if(!pages.containsValue(stage)) { drop(stage);return }
        stage.body.animate().cancel();stage.body.translationX=0f
        block(stage);stage.visibility=View.GONE
        stage.page?.leave()
        if(pages["apps"]===stage) { main.removeCallbacks(releaseApps);main.postDelayed(releaseApps,appsKeepMs) }
    }
    private fun drop(stage:NovaStage) {
        pages.values.remove(stage)
        if(!stage.released) { stage.released=true;stage.body.animate().cancel();stage.page?.release() }
        host.removeView(stage)
    }
    /** Drops the kept pages that are not on screen. */
    private fun releaseHidden(spared:String?=null) {
        pages.filter {it.key!=spared && it.value!==ui && it.value!==underPad}.values.toList().forEach(::drop)
    }
    /** Nothing kept may be shown again. The page on screen stays until the next one replaces it. */
    private fun forgetPages() { if(::ui.isInitialized) releaseHidden();pages.clear() }
    private fun releasePadBackground(){
        val under=underPad ?: return
        underPad=null
        if(under!==ui) retire(under)
    }
    /** Puts a kept section page back on screen, with the header and the focus asked for. */
    private fun showKept(stage:NovaStage) {
        ui=stage
        stage.visibility=View.VISIBLE;stage.retiring=false;stage.body.alpha=1f;stage.body.translationX=0f
        stage.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        if(pages["apps"]===stage) main.removeCallbacks(releaseApps)
        // Moving the header must not hand the focus to whatever the kept page holds first.
        stage.descendantFocusability=ViewGroup.FOCUS_BLOCK_DESCENDANTS
        val tabs=attachHeader(stage)
        stage.descendantFocusability=ViewGroup.FOCUS_AFTER_DESCENDANTS
        homePage=stage.page as? NovaHomePage;nbaView=stage.page as? NovaNbaHub;todayView=stage.page as? NovaTodayPage
        stage.page?.enter(tabs)
    }
    internal fun closeKeypad(){
        val row=zapping.takeKeypadChannel()
        leaveKeypad()
        // A keypad opened from NOVA Zapping returns to the row, on the channel it was left on.
        if(row!=null) zapping.show(row.ifEmpty {null})
    }
    private fun leaveKeypad(){
        refreshPad=null
        val under=underPad
        if(under==null || under===ui || pages[keypadReturn]!==under || under.stamp!=stampOf(keypadReturn)) { go(keypadReturn,restore=keypadFocus);return }
        // The page under the pad was never left: it only takes the focus back.
        remote.reset()
        if(keypadReturn=="tv") live.cancelNumber() else live.pause()
        underPad=null;drop(ui)
        page=keypadReturn;focusKey=keypadFocus
        showKept(under)
        if(page=="tv" && active) live.start()
        if(page=="nba" && active) nba.enter()
        if(page=="today" && active) enterToday()
    }
    /** Down from the menu returns to the item the remote last acted from, on a kept page as on a rebuilt one. */
    private fun rememberContentFocus() {
        val tag=focusedKey() ?: return
        if(!tag.startsWith("nav:") && page in novaSections) pageFocus[page]=tag
    }
    private var lastTabMove=Long.MIN_VALUE/2
    private fun headerKey(event:KeyEvent):Boolean {
        val tag=focusedKey() ?: return false
        if(tag.startsWith("card:") && page=="home" && event.keyCode==KeyEvent.KEYCODE_DPAD_UP){
            if(event.action==KeyEvent.ACTION_DOWN && event.repeatCount==0) homePage?.restoreMenu()
            return true
        }
        if(!tag.startsWith("nav:"))return false
        val current=tag.removePrefix("nav:")
        val index=novaSections.indexOf(current)
        if(index<0)return false
        when(event.keyCode){
            KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT->{
                // A held key repeats about every 50 ms while building a page takes longer (audit P4/B6).
                // Repeats move at most one tab per finished transition, never faster than tabRepeatMs.
                val now=event.eventTime
                if(event.action==KeyEvent.ACTION_DOWN && tabRepeatAllowed(event.repeatCount,retirePage!=null,now-lastTabMove)){
                    val offset=if(event.keyCode==KeyEvent.KEYCODE_DPAD_LEFT)-1 else 1
                    novaSections.getOrNull(index+offset)?.let {lastTabMove=now;go(it,true,restore="nav:"+it)}
                }
            }
            KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_DPAD_CENTER->{
                if(current!=page)return false
            }
            KeyEvent.KEYCODE_DPAD_DOWN->{
                if(event.action==KeyEvent.ACTION_DOWN && event.repeatCount==0){
                    // Home always enters Continue Watching at its first card, and NBA the games at the first one:
                    // the pages' own links say so.
                    if(page=="nba") nbaView?.scrollToFirstGame()
                    val saved=when(page) {"tv"->"station:"+live.selected;"home","nba"->null;else->pageFocus[page]}
                    val target=saved?.let {ui.findViewWithTag<View>(it)}?.takeIf {it.isShown && it.isFocusable}
                    if(target==null || !target.requestFocus()){
                        val next=ui.findFocus()?.nextFocusDownId ?: View.NO_ID
                        ui.findViewById<View>(next)?.requestFocus()
                    }
                }
            }
            else->return false
        }
        return true
    }
    internal fun attachHeader(u:NovaStage):List<View> {
        val signature=NovaHeader.signature(this,u.unit,u.motion)
        return (header?.takeIf {it.signature==signature} ?: NovaHeader(this,signature,u.unit,u.motion).also {header=it}).attach(u)
    }
    internal var carouselFirst=0
    internal val extra by lazy {NovaExtra(this)}
    private val tmdbController=lazy {NovaTmdb(this)}
    internal val tmdb get()=tmdbController.value
    /** TMDB answered, or the viewer changed their mind about it: the titles on screen take or lose their pictures. */
    internal fun tmdbChanged() {
        if(isDestroyed || !active) return
        feed=feed.copy(items=feed.items.map(tmdb::enrich))
        selected=selected?.let {old->feed.items.firstOrNull {it.stableKey==old.stableKey} ?: old}
        if(page=="home") {if(!updateHome(homeItems())) draw()} else if(page=="settings" && settingsCategory=="privacy") draw()
    }
    internal fun homeItems(items:List<NovaProgram> = feed.items):List<NovaProgram> =
        if(extra.enabled) listOf(extra.card())+items.filterNot {it.pkg=="com.canal.android.canal" && it.title.equals("NBA Extra",true)} else items
    internal var selected: NovaProgram? = null
    internal var apps = emptyList<NovaApp>()
    internal var feed = NovaFeed(emptyList(), ListingStatus.EMPTY)
    internal var loaded = false
    internal val demo get() = NovaDemo.available && prefs.getBoolean("demo",true)
    internal val online get() = prefs.getBoolean("publisher_art",false) && !demo
    internal var offline = false
        private set
    private val connectivity by lazy { applicationContext.getSystemService(ConnectivityManager::class.java) }
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) = connectivityChanged()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = connectivityChanged()
    }
    private fun connectivityChanged() {
        main.post {
            if (active) {
                val lost = connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true
                if (lost != offline) { offline = lost; if (!demo) { if (page=="nba") nba.changed() else if (page=="today") { weather.changed(); night.changed() } else draw() } }
            }
        }
    }
    /** The settings category shown, the last control of each panel, and what Back returns to. */
    internal var settingsCategory="home"
    internal val settingsFocus=HashMap<String,String>()
    internal var settingsReturn:String?=null
    internal var settingsOpened:String?=null
    internal var focusKey: String? = null
    private var homeKey: String? = null
    private var selectedKey: String? = null
    private var selectedSeries: String? = null
    private var installedCache: List<NovaApp>? = null
    @Volatile private var packagesDirty = true
    // Audit P6: every return to NOVA used to reload all launchable apps, their banners and halo colours.
    // The package manager's change counter tells whether anything was installed, updated or removed meanwhile.
    private var packageSequence=-1
    private fun packagesChangedSinceLastCheck():Boolean {
        val changed=runCatching {packageManager.getChangedPackages(maxOf(packageSequence,0))}.getOrNull()
        val first=packageSequence<0
        if(changed!=null) packageSequence=changed.sequenceNumber
        return first || changed!=null || packageSequence<0
    }
    private var task: Future<*>? = null
    private var signal: CancellationSignal? = null
    internal var active = false
        private set
    private var interruptedArtwork = false
    private var ticket = 0
    internal var dialog: Dialog? = null
        private set
    private var dialogReturn: String? = null
    private fun focusedKey() = if (::ui.isInitialized) ui.findFocus()?.tag as? String else null
    internal fun focusedTag() = focusedKey()
    private val refresh = Runnable { read() }
    /** Waits for the system to connect the assistance before NOVA says it is off. */
    private val assistCheck = Runnable { if(active && dialog==null && !zapping.open && page in novaSections) warnAssistanceOff() }
    private val observer = object : ContentObserver(main) { override fun onChange(selfChange: Boolean) = schedule() }
    private val packages = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { packagesDirty=true;destinations.evictAll();zapping.discard()
        if(i.action==Intent.ACTION_PACKAGE_REMOVED && !i.getBooleanExtra(Intent.EXTRA_REPLACING,false)) {
            i.data?.schemeSpecificPart?.let(history::uninstall)
            comparison.clear()
            read()
        } else schedule()
    } }

    override fun attachBaseContext(base: Context) {
        val lang = base.getSharedPreferences("nova.v1", MODE_PRIVATE).getString("language","fr") ?: "fr"
        super.attachBaseContext(base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }))
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        applyScoreChoice(prefs)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        page = state?.getString("page") ?: if (intent.action == Intent.ACTION_ALL_APPS) "apps" else "home"
        keypadReturn=state?.getString("pad_return") ?: "tv"
        keypadFocus=state?.getString("pad_focus")
        carouselFirst=state?.getInt("carousel_first") ?: 0
        selectedSeries=state?.getString("series"); selectedKey = state?.getString("selected"); focusKey = state?.getString("focus");settingsCategory=state?.getString("settingsCategory") ?: settingsCategory; homeKey = state?.getString("home")
        artPackage = state?.getString("artPackage")
        state?.getString("nbaDay")?.let { nba.day = java.time.LocalDate.parse(it) }
        nba.filter = state?.getString("nbaFilter") ?: "all"
        libraryFilter = state?.getString("libraryFilter") ?: "all"
        libraryQuery = state?.getString("libraryQuery").orEmpty()
        live.selected=state?.getString("tv_selected") ?: "tf1";live.group=state?.getInt("tv_group") ?: 0;live.filter=state?.getBoolean("tv_filter") ?: false
        hasCatalogueReturn=state?.getBoolean("catalogue_return") ?: false
        catalogueGroup=state?.getInt("catalogue_group") ?: 0
        catalogueChannel=state?.getString("catalogue_channel") ?: live.selected
        returnToFirstChannel=state?.getBoolean("tv_external") ?: false
        scenarioFrom(intent)
        host = FrameLayout(this).apply { setBackgroundColor(NovaDesign.obsidian) }
        setContentView(host)
        // host already paints the full window: the theme's window background was a hidden extra layer (audit P9).
        window.setBackgroundDrawable(null)
        host.addOnLayoutChangeListener { _,l,t,r,b,ol,ot,orr,ob ->
            if(firstLayoutMs==null && r>l && b>t) firstLayoutMs=SystemClock.elapsedRealtime()-startedAt
            if (r-l != orr-ol || b-t != ob-ot) host.post { if (!isDestroyed) { zapping.dismiss(); draw() } }
        }
    }
    private fun scenarioFrom(source: Intent): Boolean {
        if (!NovaDemo.available) return false
        val mode = source.getStringExtra("nova_scenario") ?: return false
        source.removeExtra("nova_scenario")
        if (mode !in NovaDemo.scenarios && mode != "real") return false
        prefs.edit().putBoolean("demo",mode != "real").putString("scenario",mode).apply()
        return true
    }
    override fun onNewIntent(value: Intent) {
        super.onNewIntent(value); setIntent(value)
        if (scenarioFrom(value)) resetSource()
        dialog?.dismiss()
        go(if (value.action == Intent.ACTION_ALL_APPS) "apps" else "home",restore=if(value.hasCategory(Intent.CATEGORY_HOME)) "nav:home" else null)
        if (active) read()
    }
    override fun onResume() {
        super.onResume(); NovaNumberKey.front(this); if(packagesChangedSinceLastCheck()) packagesDirty=true; active = true;zapping.resume();extra.start(); if (page=="nba") nba.enter(); if (page=="today") enterToday()
        // Back on the lists after a search was cut short, or a day later: they are looked for again.
        if(page=="discover") {val before=discover.revision;discover.refresh();if(discover.revision!=before) discoverChanged()}
        main.removeCallbacks(assistCheck); main.postDelayed(assistCheck,assistNoticeDelayMs)
        main.removeCallbacks(prepareData); main.postDelayed(prepareData,warmDelayMs)
        homePage?.refreshWelcome()
        if(returnToFirstChannel) {
            returnToFirstChannel=false
            if(page=="tv") {live.firstCataloguePage();focusKey=null;draw(false)}
        }
        if(page=="settings:homebutton" || page=="settings:youtube" || page=="tv:remote") draw()
        if(page.startsWith("tv")) live.start()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED); addAction(Intent.ACTION_PACKAGE_CHANGED); addDataScheme("package")
        }
        registerReceiver(packages,filter)
        connectivity.registerDefaultNetworkCallback(networkCallback)
        connectivityChanged()
        val granted=checkSelfPermission("android.permission.READ_TV_LISTINGS")==PackageManager.PERMISSION_GRANTED
        if(!granted && prefs.getBoolean("had_listings_grant",false)) {
            previewArt=null;history.enable(false);comparison.clear();feed=NovaFeed(emptyList());selected=null;loaded=false;draw(false)
        }
        prefs.edit().putBoolean("had_listings_grant",granted).apply()
        observe()
        main.removeCallbacks(lateRefresh); if(!demo) main.postDelayed(lateRefresh,2800)
        // A refresh deferred during a slide is lost when onPause cancels the slide: withEndAction never runs (audit B5).
        // Pausing cancelled the pending images of the hidden pages too: they are built again on their next visit.
        if (interruptedArtwork) releaseHidden()
        if (interruptedArtwork || refreshAfterSwipe || trimmedUi) { interruptedArtwork=false; draw() }
        read()
    }
    private fun observe() {
        contentResolver.unregisterContentObserver(observer)
        if (!demo && !prefs.getBoolean("private",false)) for (uri in listOf(TvContract.WatchNextPrograms.CONTENT_URI,TvContract.Channels.CONTENT_URI,TvContract.PreviewPrograms.CONTENT_URI))
            try { contentResolver.registerContentObserver(uri,true,observer) } catch (_: RuntimeException) {}
    }
    private fun schedule() { if (active) { main.removeCallbacks(refresh); main.postDelayed(refresh,180) } }
    internal val tvProvider by lazy { NovaProvider(this) }
    private val lateRefresh=Runnable { if(active && !demo) read() }
    internal var netflixPreviewResult="—"
    private var probeSignal:CancellationSignal?=null
    internal fun inspectNetflix() {
        probeSignal?.cancel();val c=CancellationSignal();probeSignal=c
        io.execute {
            try { val value=tvProvider.netflixPreviews(c)
                main.post { if(active && page=="diag:watch" && probeSignal===c && !c.isCanceled) {netflixPreviewResult=value;draw()} }
            } catch(_:OperationCanceledException) {}
        }
    }
    internal var lastProviderSuccess=0L
    internal fun read() {
        if (!active) return
        val token = ++ticket
        signal?.cancel(); task?.cancel(true)
        val cancel = CancellationSignal().also { signal = it }
        val simulated = demo; val private = prefs.getBoolean("private",false)
        val hidden = prefs.getStringSet(if (simulated) "demo_hidden" else "hidden",emptySet()).orEmpty().toSet()
        val retained=prefs.getString("history_limit","12")?.toIntOrNull() ?: 12
        val mode = prefs.getString("scenario","cinema") ?: "cinema"
        task = io.submit {
            try {
                val installed = if(!packagesDirty) installedCache.orEmpty() else {
                    packagesDirty=false
                    try { installedTvApps(this).also { installedCache=it } } catch (_: RuntimeException) { installedCache.orEmpty() }
                }
                val available = if (simulated) (NovaDemo.apps().map { mock -> installed.firstOrNull { it.pkg == mock.pkg } ?: mock } + installed).distinctBy { it.pkg } else installed
                val queried = when {
                    private -> NovaFeed(emptyList(),ListingStatus.PRIVATE)
                    simulated -> {
                        if (mode == "slow") Thread.sleep(1200)
                        NovaDemo.feed(this,mode,hidden)
                    }
                    else -> tvProvider.read(hidden,cancel,retained)
                }
                val absent=if(!history.enabled) emptySet() else
                    (history.packages()+(queried.publication?.eligible ?: queried.items).map {it.pkg}).filterTo(mutableSetOf()) {pkg->
                        try {packageManager.getApplicationInfo(pkg,0);false}
                        catch(_:PackageManager.NameNotFoundException){true}
                    }
                main.post {
                    if (token == ticket && active) {
                        if(private) history.clear() else if(simulated && history.enabled) history.prune(absent,System.currentTimeMillis())
                        val result=if(!simulated && !private) {
                            // A partial read would count every row of the failed channel as withdrawn.
                            queried.publication?.takeUnless {it.partial}?.let {comparison.accept(it,queried.checked)}
                            if(queried.access==ListingStatus.RESTRICTED) {comparison.clear();previewArt=null}
                            val recovered=queried.recover(feed,hidden,retained)
                            val items=history.merge(recovered,hidden,absent,retained,System.currentTimeMillis())
                            recovered.copy(items=items.map(tmdb::enrich),publication=null)
                        } else queried
                        if(!simulated && queried.watchAccess==ListingStatus.READY) lastProviderSuccess=queried.checked
                        val old = selected?.stableKey ?: selectedKey
                        val previousSeries = selected?.let { p -> p.seriesId?.let { p.pkg+"/"+it } } ?: selectedSeries
                        val observedSelection=if(history.enabled) selected?.archiveKey else null
                        val options=homeItems(result.items)
                        val previousIndex=homeItems().indexOfFirst {it.stableKey==old}.coerceAtLeast(0)
                        selected = options.firstOrNull { it.stableKey == old } ?:
                            result.items.firstOrNull {observedSelection!=null && it.archiveKey==observedSelection} ?: result.items.firstOrNull {
                            it.seriesId != null && it.pkg+"/"+it.seriesId == previousSeries
                        } ?: options.getOrNull(previousIndex.coerceAtMost(options.lastIndex))
                        selectedKey = selected?.stableKey
                        selectedSeries=selected?.let { p -> p.seriesId?.let { p.pkg+"/"+it } }
                        val wasLoaded = loaded
                        val appsChanged = apps.map { Triple(it.pkg,it.label,it.updated) } != available.map { Triple(it.pkg,it.label,it.updated) }
                        val feedChanged = feed.copy(checked=result.checked) != result
                        val offlineBadgeChanged = (feed.status==ListingStatus.OFFLINE) != (result.status==ListingStatus.OFFLINE)
                        feed = result; apps = available; loaded = true
                        runCatching {if(discover.enabled) discover.observe(result.items)}
                        if (!wasLoaded || appsChanged || offlineBadgeChanged || page.startsWith("diag") || page=="settings:history") draw(remember=wasLoaded)
                        // The other section pages do not show the feed, and Home compares it on its next visit.
                        else if (feedChanged && (page=="home" && !updateHome(options) || page !in novaSections && !page.startsWith("tv"))) draw()
                        // After the page has asked for what it shows: copies of every title the history keeps.
                        // The page may not be laid out yet: the sizes come from the window, or else from the screen.
                        if(!simulated && !private) {
                            maxOf(window.decorView.width,resources.displayMetrics.widthPixels).let {keeper.want(result.items.map {p->p.plain()},it/3,it)}
                            tmdb.want(result.items)
                        }
                        zapping.prepareSoon()
                    }
                }
            } catch (_: OperationCanceledException) {} catch (_: InterruptedException) {}
        }
    }
    override fun onPause() {
        zapping.pause();NovaNumberKey.left(this);cancelSectionEntry(null)
        extra.pause();retirePage?.invoke();hardware.stop();if(fxController.isInitialized()) fx.pause();if(labSurfaceController.isInitialized()) labSurface.close();lab.stop(false);releaseAccel();remote.reset(); live.recording=false;live.events.clear()
        main.removeCallbacks(assistCheck);main.removeCallbacks(prepareData);if(warmController.isInitialized()) warm.stop()
        if(tmdbController.isInitialized()) tmdb.stop()
        discover.stop()
        active = false; nbaView?.cancelPress();live.pause(); probeSignal?.cancel(); main.removeCallbacks(lateRefresh); nba.stop(); stopToday(); ++ticket; signal?.cancel(); task?.cancel(true); main.removeCallbacks(refresh)
        destinations.evictAll();keeper.stop();interruptedArtwork=art.cancelPending()
        contentResolver.unregisterContentObserver(observer); unregisterReceiver(packages)
        connectivity.unregisterNetworkCallback(networkCallback)
        super.onPause()
    }
    // Audit P8: while an app plays video, NOVA keeps only what a quick return needs. Android 14 delivers
    // UI_HIDDEN when NOVA leaves the screen and BACKGROUND when the system starts to look for memory.
    private var trimmedUi=false
    override fun onTrimMemory(level:Int) {
        super.onTrimMemory(level)
        if(active) return
        if(level>=ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            // The released page takes its focus with it: record it for the rebuild. The empty stage of an
            // earlier release has no focus and keeps what was recorded.
            if(dialog==null) focusKey=focusedKey() ?: focusKey
            retirePage?.invoke();releasePadBackground();homePage=null
            nbaView?.cancelPress();nbaView=null;todayView=null
            if(::host.isInitialized && ::ui.isInitialized && host.childCount>0) {
                // An empty stage replaces the pages so their views and bitmaps can be collected. Pending image
                // callbacks find their stage released. onResume or the next Home rebuilds.
                main.removeCallbacks(releaseApps);pages.clear()
                for(i in host.childCount-1 downTo 0) (host.getChildAt(i) as? NovaStage)?.let(::drop)
                host.removeAllViews();ui=NovaStage(this,ui.unit,false);header=null;trimmedUi=true
            }
        } else if(level>=ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            // Only Home is worth keeping behind the page that will be shown again.
            if(::ui.isInitialized) { releaseHidden("home");pages["home"]?.takeIf {it!==ui}?.page?.trim() }
        }
        if(level>=ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) NovaMemory.hidden(this,level)
    }
    override fun onLowMemory() {
        super.onLowMemory()
        NovaMemory.low(this)
    }
    override fun onDestroy() { releasePadBackground();forgetPages();dialog?.dismiss(); releaseAccel(); main.removeCallbacksAndMessages(null); if(tmdbController.isInitialized()) tmdb.close(); discover.close(); extra.close();nba.close(); if(warmController.isInitialized()) warm.close(); if(weatherController.isInitialized()) weather.close(); if(overnightController.isInitialized()) night.close(); live.close(); art.close(); io.shutdownNow(); super.onDestroy() }
    override fun onSaveInstanceState(out: Bundle) {
        out.putString("pad_return",keypadReturn);out.putString("pad_focus",keypadFocus)
        out.putInt("carousel_first",carouselFirst)
        out.putString("series",selected?.let { p -> p.seriesId?.let { p.pkg+"/"+it } }); out.putString("artPackage",artPackage); out.putString("nbaDay",nba.day.toString()); out.putString("nbaFilter",nba.filter)
        out.putBoolean("catalogue_return",hasCatalogueReturn);out.putInt("catalogue_group",catalogueGroup);out.putString("catalogue_channel",catalogueChannel);out.putBoolean("tv_external",returnToFirstChannel)
        out.putString("tv_selected",live.selected);out.putInt("tv_group",live.group);out.putBoolean("tv_filter",live.filter)
        out.putString("libraryFilter",libraryFilter); out.putString("libraryQuery",libraryQuery)
        super.onSaveInstanceState(out); out.putString("page",page); out.putString("selected",selected?.stableKey ?: selectedKey)
        out.putString("settingsCategory",settingsCategory)
        out.putString("focus",focusedKey() ?: focusKey); out.putString("home",homeKey)
    }
    // Audit P5: the TV tuner/guide reads and the NBA load start once the slide is over, not while it is drawn,
    // and never for a tab merely crossed while holding Left/Right.
    private var entryPending=false
    private val sectionEntry=Runnable {
        entryPending=false
        if(!active) return@Runnable
        if(page.startsWith("tv")) live.start()
        if(page=="nba") nba.enter()
        if(page=="today") enterToday()
    }
    /** Weather and last night's results ask for data only between these two. */
    private fun enterToday() { weather.enter(); night.enter() }
    private fun stopToday() { if(weatherController.isInitialized()) weather.stop(); if(overnightController.isInitialized()) night.stop() }
    private fun cancelSectionEntry(runIfStaying:String?) {
        if(!entryPending) return
        main.removeCallbacks(sectionEntry);entryPending=false
        if(runIfStaying!=null && novaSection(runIfStaying)==novaSection(page)) sectionEntry.run()
    }
    internal fun go(next: String, fromTab:Boolean=false,restore:String?=null) {
        zapping.leavingPage(next)
        cancelSectionEntry(next)
        val deferEntry=fromTab && active && novaSection(next)!=novaSection(page)
        val origin=focusedKey()
        if(origin!=null && !origin.startsWith("nav:") && page in novaSections) pageFocus[page]=origin
        if(next=="tv:pad" && page!=next) {
            retirePage?.invoke()
            keypadReturn=page;keypadFocus=origin
            underPad=if(::ui.isInitialized) ui else null
        } else if(next!="tv:pad") releasePadBackground()
        if(page!=next) remote.reset()
        if(page=="diag:hardware" && page!=next) hardware.stop()
        // Leaving the acceleration lab ends its process, its drivers and their buffers.
        if(page=="diag:lab-accel" && page!=next) releaseAccel()
        if(!next.startsWith("tv")) hasCatalogueReturn=false
        if(page=="tv" && next.startsWith("tv:")) {
            hasCatalogueReturn=true
            catalogueGroup=live.group
            catalogueChannel=focusedKey()?.takeIf {it.startsWith("station:")}?.removePrefix("station:") ?: live.selected
        }
        if(next!=page) { live.cancelNumber();if(page=="tv:remote"){live.recording=false;live.events.clear()} }
        if(page.startsWith("tv") && !next.startsWith("tv")) live.pause()
        if(next.startsWith("tv") && !page.startsWith("tv") && active && !deferEntry) live.start()
        if(page=="diag:watch" && page!=next) probeSignal?.cancel()
        if (page == "home") homeKey = focusedKey() ?: homeKey
        if (page == "nba" && next != "nba") nba.stop()
        if (page == "today" && next != "today") stopToday()
        // The page asks for its own data from now on.
        if((next=="nba" || next=="today") && warmController.isInitialized()) warm.stop()
        if(next=="tv") {
            if(fromTab || !hasCatalogueReturn || !page.startsWith("tv:")) live.firstCataloguePage()
            else {live.group=catalogueGroup;live.selected=catalogueChannel}
        }
        previousSection=novaSection(page).takeIf {it!=novaSection(next)}
        page = next; if (next == "nba" && active && !deferEntry) nba.enter(); if (next == "today" && active && !deferEntry) enterToday(); focusKey = restore ?: if (next == "home") homeKey else null
        present(false,true)
        if(deferEntry && (next.startsWith("tv") || next=="nba" || next=="today")) { entryPending=true;main.postDelayed(sectionEntry,sectionEntryMs) }
    }
    internal fun updateHome(items:List<NovaProgram>) =
        page=="home" && retirePage==null && homePage?.update(items)==true

    internal fun refreshShortcut() {
        if(page=="home") homePage?.refreshShortcut()
    }

    private var refreshAfterSwipe=false
    /** The shown page changed: build it again. The other section pages compare their stamp on their next visit. */
    internal fun draw(remember: Boolean = true) = present(remember,false)
    /** A search for series ended: the page that waits for it is built again. */
    internal fun discoverChanged() { if(page=="discover" && active) draw() }
    private fun present(remember:Boolean,reuse:Boolean) {
        if(zapping.holdRedraw()) return
        if(remember && retirePage!=null){refreshAfterSwipe=true;return}
        refreshAfterSwipe=false
        refreshPad=null
        live.minuteTick=null
        trimmedUi=false
        if (host.width <= 0 || host.height <= 0 || isDestroyed) return
        if (remember && dialog == null) focusKey = focusedKey() ?: focusKey
        val unit = pageUnit()
        val interruptedOffset=if(retirePage!=null && ::ui.isInitialized) ui.body.translationX else 0f
        retirePage?.invoke()
        val previous=previousSection
        val old=if(::ui.isInitialized) ui else null
        val animate=previous!=null && page!="tv:pad" && old!=null && !old.retiring && old.motion && android.animation.ValueAnimator.areAnimatorsEnabled()
        val section=page.takeIf {it in novaSections}
        var kept=section?.let {pages[it]}
        if(section!=null && kept!=null && (!reuse || kept.stamp!=stampOf(section))) {
            pages.remove(section)
            if(kept!==old) drop(kept)
            kept=null
        }
        // A Home rebuilt in place hands its backdrop to its successor before it goes.
        val replacedHome=(old?.page as? NovaHomePage)?.takeIf {page=="home" && !animate && old!==kept && old!==underPad}
        homePage=null;nbaView?.cancelPress();nbaView=null;todayView=null
        previousCanvas=lastCanvas
        if(old!=null && old!==kept) {
            if(animate) block(old)
            else if(old!==underPad) { if(pages.containsValue(old)) retire(old) else host.removeView(old) }
        }
        for(i in host.childCount-1 downTo 0) (host.getChildAt(i) as? NovaStage)?.let {
            if(it!==old && it!==underPad && !pages.containsValue(it)) drop(it)
        }
        underPad?.let(::block)
        if(kept!=null) {
            if(kept!==old) host.bringChildToFront(kept)
            showKept(kept)
        } else {
            ui = NovaStage(this,unit,motionAllowed()).also {it.fxLevel={fx.level}}
            if(page=="home") {
                ui.insetX=(host.width-ui.px(1920))/2; ui.insetY=(host.height-ui.px(1080))/2
                host.addView(ui,FrameLayout.LayoutParams(-1,-1))
            } else host.addView(ui,FrameLayout.LayoutParams(ui.px(1920),ui.px(1080),Gravity.CENTER))
            when(page) {
                "settings:discover" -> NovaDiscoverPage(this).show()
                "discover" -> NovaDiscoverScreen(this).also { ui.page=it }.show()
                "settings:walls" -> wallpaperSettings(this)
                "settings:cinema" -> cinemaSettings(this)
                "settings","settings:history","settings:homebutton","settings:youtube","settings:shortcuts","settings:zapping" ->
                    NovaSettings(this).also { ui.page=it }.show()
                "home" -> NovaHomePage(this).also {
                    homePage=it;ui.page=it
                    if(replacedHome!=null) it.adopt(replacedHome)
                }.show()
                "nba" -> NovaNbaHub(this).also { nbaView=it;ui.page=it }.show()
                "today" -> NovaTodayPage(this).also { todayView=it;ui.page=it }.show()
                else -> if(page.startsWith("tv")) NovaLivePage(this).also { ui.page=it }.show()
                    else if(page.startsWith("diag:")) NovaDiagnostics(this).show()
                    else NovaPanels(this).also { ui.page=it }.show()
            }
            if(section!=null) { ui.stamp=stampOf(section);pages[section]=ui }
        }
        if(!animate && old!=null && old!==ui && old!==underPad && !pages.containsValue(old)) drop(old)
        previousSection=null
        if(animate && old!=null && old!==ui) {
            val current=ui
            val sign=novaSections.indexOf(novaSection(page)).compareTo(novaSections.indexOf(previous))
            val distance=host.width*sign
            val cleanup={
                retirePage=null
                old.body.animate().cancel();current.body.animate().cancel()
                current.body.alpha=1f;current.body.translationX=0f
                retire(old)
            }
            retirePage=cleanup
            val offset=if(interruptedOffset*sign<0f) interruptedOffset else 0f
            old.body.translationX=offset
            // Translation only: an alpha below 1 on these overlapping full-screen trees forces an offscreen
            // render of both pages on every frame of the slide (audit P3).
            current.body.translationX=distance+offset
            val slide=Runnable {
                if(retirePage!==cleanup) return@Runnable
                old.body.animate().translationX(-distance.toFloat()).setDuration(pageSlideMs).setInterpolator(NovaDesign.ease).start()
                current.body.animate().translationX(0f).setDuration(pageSlideMs).setInterpolator(NovaDesign.ease).withEndAction {
                    if(ui===current){
                        retirePage?.invoke()
                        if(refreshAfterSwipe && active) draw()
                    }
                }.start()
            }
            // Audit P2: the new page is measured, laid out and drawn once off screen, then the slide starts on the
            // next frame. Started at once, the first frame of the slide carried the whole page build and the
            // animation jumped ahead by that time.
            current.viewTreeObserver.addOnPreDrawListener(object:ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw():Boolean {
                    current.viewTreeObserver.removeOnPreDrawListener(this);current.postOnAnimation(slide);return true
                }
            })
        }
        live.restoreBanner()
        zapping.raise()
    }
    internal fun orderedApps(): List<NovaApp> {
        val order=prefs.getString("library_order","").orEmpty().split('|').withIndex().associate { it.value to it.index }
        return apps.sortedBy { order[it.pkg] ?: Int.MAX_VALUE }
    }
    internal fun moveInLibrary(pkg: String,delta: Int) {
        val ids=orderedApps().map { it.pkg }.toMutableList()
        val index=ids.indexOf(pkg)
        if(index<0 || index+delta !in ids.indices) return
        ids.removeAt(index); ids.add(index+delta,pkg)
        prefs.edit().putString("library_order",ids.joinToString("|")).apply(); draw()
    }
    internal fun favoriteApps(): List<NovaApp> {
        val order = prefs.getString("pins",null)?.split('|') ?: preferredPackages
        return order.filterNot { it in prefs.getStringSet("apps_hidden",emptySet()).orEmpty() }.mapNotNull { id -> apps.find { it.pkg == id } }.take(7)
    }
    internal fun setPins(ids: List<String>) { prefs.edit().putString("pins",ids.distinct().take(7).joinToString("|")).apply(); draw() }
    internal fun platform(p: NovaProgram) = if(p.source==NovaProgram.Source.SHORTCUT) "beIN SPORTS" else apps.find { it.pkg == p.pkg }?.label ?: p.pkg
    internal fun meta(p: NovaProgram): String = if(p.source==NovaProgram.Source.SHORTCUT) p.episodeTitle.orEmpty() else listOfNotNull(
        if(p.observedOffer) words("Dernier épisode proposé","Previously offered episode") else if(p.observedAt!=null) words("Dernière reprise connue","Previously observed") else null,
        if (p.season != null && p.episode != null) getString(R.string.n_episode,p.season,p.episode) else null,
        when(p.state) {
            NovaProgram.State.NEXT_EPISODE -> words("Épisode suivant","Next episode")
            NovaProgram.State.NEW_EPISODE -> words("Nouvel épisode","New episode")
            else -> null
        }, p.minutesLeft?.let { getString(R.string.n_minutes,it) }).joinToString("  ·  ")
    internal fun pickDocument(pkg: String?) {
        artPackage = pkg
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(if(pkg == null) "*/*" else "image/*")
        try { startActivityForResult(intent,if(pkg == null) 82 else 81) } catch (_: ActivityNotFoundException) { message(R.string.n_unavailable) }
    }
    @Deprecated("Framework activity result")
    override fun onActivityResult(request: Int,result: Int,data: Intent?) {
        super.onActivityResult(request,result,data)
        val uri=data?.data?.takeIf { result == RESULT_OK && it.scheme == "content" } ?: return
        if(request in 94..96) { live.document(request,uri);return }
        if(request == 82) { nba.importMapping(uri); return }
        if(request == 97) { labSurface.play(uri);return }
        val pkg = artPackage ?: return
        if(request == 81) try {
            contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
            replaceArt(pkg,uri.toString())
        } catch (_: SecurityException) { message(R.string.n_unavailable) }
    }
    internal fun replaceArt(pkg: String, value: String?) {
        val old = prefs.getString("art:$pkg",null)
        prefs.edit().putString("art:$pkg",value).apply()
        if(old != null && old != value && prefs.all.none { it.key.startsWith("art:") && it.value == old })
            runCatching { contentResolver.releasePersistableUriPermission(Uri.parse(old),Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        art.clear(); draw()
    }
    private var appLaunchFlags:Int?=null
    internal fun launchApp(pkg: String):Boolean {
        appLaunchFlags=null
        val i = packageManager.getLeanbackLaunchIntentForPackage(pkg) ?: packageManager.getLaunchIntentForPackage(pkg)
        if (i != null && launch(i)) {
            appLaunchFlags=i.flags
            prefs.edit().putString("recent_apps",(listOf(pkg)+prefs.getString("recent_apps","").orEmpty().split('|')).distinct().take(16).joinToString("|")).apply()
            return true
        } else message(if (demo && apps.find { it.pkg == pkg }?.component == null) R.string.n_demo_app else R.string.n_unavailable)
        return false
    }
    internal fun launch(i: Intent): Boolean = try { startActivity(i); true } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }
    internal var lastPlayback:PlaybackAttempt?=null
    internal fun resume(p:NovaProgram,appOnly:Boolean=false) {
        if(p.source==NovaProgram.Source.SHORTCUT) {extra.open();return}
        if(p.observedAt!=null) {
            val current=feed.items.firstOrNull {it.observedAt==null && it.archiveKey==p.archiveKey}
            if(current!=null && !appOnly) {resume(current);return}
        }
        if(p.source==NovaProgram.Source.DEMO) { details(p);return }
        val link=publisherLink(p.pkg,p.resume)
        val intent=link.intent
        val resolved=intent?.resolveActivity(packageManager)?.packageName==p.pkg
        val exact=!appOnly && resolved && launch(intent)
        val reason=when { p.observedAt!=null && !exact->"observed_app";appOnly->"manual_app";exact->"ok";intent==null->link.reason;!resolved->"unresolved";else->"launch_failed" }
        val launched=if(exact) true else {
            if(!appOnly && (p.observedAt==null || intent!=null)) message(R.string.n_fallback)
            launchApp(p.pkg)
        }
        lastPlayback=PlaybackAttempt(p.pkg,!p.resume.isNullOrBlank(),link.parsed,link.action,link.scheme,resolved,exact,!exact,reason,launched,System.currentTimeMillis(),if(exact)intent?.flags else if(launched) appLaunchFlags else null)
    }
    internal fun message(res: Int) { Toast.makeText(this,res,Toast.LENGTH_LONG).show() }
    internal fun details(p: NovaProgram) = menu(p.title,listOfNotNull(if (demo) getString(R.string.n_demo_detail) else null,
        platform(p),meta(p).ifEmpty { null },p.episodeTitle,p.description).joinToString("\n"),listOf(getString(R.string.n_close) to {}),carry=true)
    internal fun removeObserved(key:String?=null) {
        if(key==null) {history.clear();tmdb.forget()} else history.forget(key)
        val rows=feed.items.filter {it.observedAt==null || key!=null && it.hiddenKey!=key}
        feed=feed.copy(items=rows)
        if(selected !in rows) selected=rows.firstOrNull()
        // A removed title must not stay in the views of a hidden page.
        releaseHidden()
        draw()
    }
    /** Publisher images exist for this title and the viewer has not allowed them yet. */
    internal fun artworkMissing(p:NovaProgram)=!demo && !online && p.source!=NovaProgram.Source.SHORTCUT &&
        p.plain().let {it.images(true)+it.images(false)}.any { it.startsWith("https://",true) }
    internal fun itemMenu(p:NovaProgram) {
        if(p.source==NovaProgram.Source.SHORTCUT) {extra.settings();return}
        val artwork=listOfNotNull<Pair<String,()->Unit>>(
            if(artworkMissing(p)) words("Activer les illustrations","Enable artwork") to {artConsent()} else null,
            // A picture found by title may be of another work.
            if(p.textlessCard!=null) words("Image de l’éditeur","Publisher picture") to {tmdb.refuse(p);tmdbChanged()} else null)
        if(p.observedAt!=null) {
            menu(p.title,meta(p),listOf<Pair<String,()->Unit>>(getString(R.string.n_open_source) to {resume(p)},
                words("Retirer de l’historique NOVA","Remove from NOVA history") to {removeObserved(p.hiddenKey)})+artwork,carry=true)
            return
        }
        menu(p.title,platform(p),listOf<Pair<String,()->Unit>>(
        getString(R.string.n_details) to { details(p) }, getString(R.string.n_open_source) to { resume(p,true) },
        getString(R.string.n_hide) to {
            val k = if (demo) "demo_hidden" else "hidden"
            p.archiveKey?.let(history::forget)
            val (set,order)=appendHidden(prefs.getStringSet(k,emptySet()).orEmpty(),decodeHiddenOrder(prefs.getString(hiddenOrderKey(k),null)),p.hiddenKey)
            prefs.edit().putStringSet(k,set).putString(hiddenOrderKey(k),encodeHiddenOrder(order)).apply(); read()
        })+artwork,carry=true)
    }
    /** With [carry], the panel comes out of the view that had the focus and returns to it on Back: it opens in a window as large as the screen. */
    internal fun menu(title: String, body: String, actions: List<Pair<String,() -> Unit>>,station:LiveChannel?=null,bodyLines:Int=6,carry:Boolean=false) {
        zapping.dismiss()
        if(live.pending.isNotEmpty()) live.cancelNumber()
        // The release of the key that opened this dialog is delivered to the dialog, never to live.key()/remote.key().
        live.releaseKeys(); remote.releaseKeys()
        dialog?.dismiss(); dialogReturn = focusedKey()
        val source=if(carry) dialogReturn?.let {ui.findViewWithTag<View>(it)} else null
        var back:()->Unit={}
        val d = if(carry) object:Dialog(this) {override fun onBackPressed() {back()}} else Dialog(this)
        val col = LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; setPadding(ui.px(38),ui.px(30),ui.px(38),ui.px(30))
            background=NovaGlass.drawable(ui,GlassVariant.DEEP,20,fx.level); isFocusableInTouchMode=true
        }
        if(station!=null){val img=android.widget.ImageView(this);col.addView(img,android.widget.LinearLayout.LayoutParams(ui.px(200),ui.px(75)));live.paintLogo(station,img,200)}
        col.addView(ui.label(title,34,NovaDesign.pearl,"sans-serif-medium",2))
        if (body.isNotBlank()) col.addView(ui.label(body,23,NovaDesign.muted,lines=bodyLines).apply { setPadding(0,ui.px(12),0,ui.px(20)) })
        val buttons = actions.mapIndexed { i,(label,action) ->
            ui.button(label,"menu:$i",lift=false) { d.dismiss(); action() }.also {
                col.addView(it,LinearLayout.LayoutParams(-1,ui.px(61)).apply { topMargin=ui.px(8) })
            }
        }
        ui.linkRows(buttons.map { listOf(it) })
        val sheet=ScrollView(this).apply { isFocusable=false; addView(col) }
        if(carry) d.setContentView(FrameLayout(this).apply {addView(sheet,FrameLayout.LayoutParams(ui.px(680),FrameLayout.LayoutParams.WRAP_CONTENT,Gravity.CENTER))}) else d.setContentView(sheet)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.setOnDismissListener { if (dialog === d) { dialog=null; dialogReturn?.let { ui.findViewWithTag<View>(it)?.requestFocus() } } }
        if(carry) {sheet.alpha=0f;back={d.dismiss()}}
        dialog=d; d.show()
        if(carry) {d.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT);d.window?.setDimAmount(.45f)}
        else d.window?.setLayout(ui.px(680),WindowManager.LayoutParams.WRAP_CONTENT)
        buttons.firstOrNull()?.requestFocus()
        if(carry) sheet.post {
            // Out of the focused view, or a short rise when there is none to come from. Back goes the same way in reverse.
            if(source==null || !fx.motion.carryIn(sheet,"menu",source)) sheet.animate().alpha(1f).setDuration(MotionRole.GLASS.standard).start()
            var closing=false
            back={ if(!closing) {closing=true;if(!fx.motion.reverse(sheet,"menu",MotionRole.SHARED) {d.dismiss()}) {sheet.animate().alpha(0f).setDuration(MotionRole.GLASS.standard).withEndAction {d.dismiss()}.start()}}}
        }
    }
    internal fun toggleDemo(mode: String) {
        prefs.edit().putBoolean("demo",mode != "real").putString("scenario",mode).apply()
        resetSource(); go("home"); read()
    }
    private fun resetSource() {
        previewArt=null;comparison.clear();lastProviderSuccess=0
        art.clear(); lastBackdropKey=null;lastMediaGeometry=null;lastMediaOriginal=null;backdropInfo=null;lastPlayback=null
        if (active) observe()
        forgetPages()
        loaded=false; selected=null; selectedKey=null; selectedSeries=null; apps=emptyList(); feed=NovaFeed(emptyList())
    }
    internal fun retryArt() {
        art.clear()
        val items=feed.items.take(3)
        var left=items.size*2
        for(p in items) for(hero in listOf(false,true)) art.program(p,hero,online,ui.px(if(hero) 1920 else 560)) {
            if(--left==0 && page=="diag:art" && !isDestroyed) draw()
        }
        if(items.isEmpty()) read()
    }
    internal fun artConsent() {
        menu(words("Illustrations des films et séries","Movie and series artwork"),getString(R.string.n_art_notice),listOf(
            getString(R.string.n_enable) to { prefs.edit().putBoolean("publisher_art",true).apply(); art.clear(); draw() },
            getString(R.string.n_close) to {}))
    }
    internal fun privacyChanged() {
        previewArt=null;forgetPages()
        if(prefs.getBoolean("private",false)) { history.clear();tmdb.forget();comparison.clear();lastProviderSuccess=0 }
        destinations.evictAll();art.clear();if(!online) art.clearPersistent(); netflixPreviewResult="—";lastPlayback=null;backdropInfo=null;lastMediaGeometry=null;lastMediaOriginal=null;lastBackdropKey=null;observe(); loaded=false; selected=null; selectedKey=null; selectedSeries=null; feed=NovaFeed(emptyList()); draw(); read()
    }
    override fun onRequestPermissionsResult(code: Int,permissions: Array<out String>,results: IntArray) {
        super.onRequestPermissionsResult(code,permissions,results); read()
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Any other window taking focus (AlertDialog, system panel) receives the pending key releases. Audit B3.
        if(!hasFocus) { live.releaseKeys(); remote.releaseKeys(); zapping.releaseKeys() }
    }
    /** The 123 key, taken from the system by the optional key filter: only for the focused NOVA window.
     *  During the key test it goes on to the window, which records it once. */
    internal fun numberKey(event:KeyEvent):Boolean = hasWindowFocus() && !live.recording && dispatchKeyEvent(event)
    /** When the remote was last used, on the uptime clock. */
    internal var keyAt=0L
        private set
    override fun dispatchKeyEvent(event:KeyEvent):Boolean {
        keyAt=android.os.SystemClock.uptimeMillis()
        if(event.action==KeyEvent.ACTION_DOWN) fx.touch()
        if(active && ::ui.isInitialized && dialog==null) {
            if(labSurfaceController.isInitialized() && labSurface.open && labSurface.key(event)) return true
            if(zapping.key(event)) return true
            if(event.action==KeyEvent.ACTION_DOWN) rememberContentFocus()
            if(headerKey(event) || remote.key(event) || live.key(event)) return true
        }
        return super.dispatchKeyEvent(event)
    }
    @Deprecated("Remote Back")
    override fun onBackPressed() {
        if(labSurfaceController.isInitialized() && labSurface.open) { labSurface.close();return }
        if(zapping.open) { zapping.close();return }
        if(page=="today" && todayView?.back()==true) return
        if(page=="discover" && discover.tasteOf!=null) { discover.tasteOf=null;focusKey="series:taste";draw(false);return }
        if((ui.page as? NovaSettings)?.back()==true) return
        if(page=="home" && homePage?.immersive==true) homePage?.restoreMenu() else if(page=="tv:pad") closeKeypad() else if(page in setOf("settings:homebutton","settings:youtube","settings:shortcuts")) {
            // Opened from the settings panel, or from the television remote page: Back returns where it came from.
            if(settingsOpened==page) {settingsOpened=null;go("settings",restore="open:"+page.substringAfter(':'))} else go("tv:remote")
        } else if(page=="settings:discover" && discover.returnToTab) { discover.returnToTab=false;discover.draft=null;go("discover") } else if(page in setOf("settings:history","settings:walls","settings:cinema","settings:discover")) go("settings",restore=page.substringAfter(':')) else if(page=="settings:zapping") go("home") else if(page=="tv:test") go("tv:status") else if(page in setOf("tv:guide","tv:manage")) go("tv") else if(page in setOf("tv:status","tv:remote","tv:settings")) go("settings") else if(page.startsWith("diag:")) go("settings") else if (page != "home") go("home") else if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            ui.findViewWithTag<View>("nav:home")?.requestFocus()
        } else super.onBackPressed()
    }
}

internal const val tabRepeatMs=240L
internal const val pageSlideMs=180L
/** Longer than tabRepeatMs: a section only crossed while a key is held never starts loading. */
internal const val sectionEntryMs=260L
/** A first press always moves. A repeat moves only once the previous slide is finished and tabRepeatMs has elapsed. */
internal fun tabRepeatAllowed(repeatCount:Int,transitionRunning:Boolean,sinceLastMove:Long)=
    repeatCount==0 || !transitionRunning && sinceLastMove>=tabRepeatMs
