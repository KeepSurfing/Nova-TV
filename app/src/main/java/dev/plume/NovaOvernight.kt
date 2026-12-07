package dev.plume

import android.graphics.Bitmap
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.Future

internal data class NightBoard(val session:LocalDate,val games:List<NbaGame> =emptyList(),val saved:Long=0,
    val loading:Boolean=false,val failed:Boolean=false)
internal data class BoxState(val id:String?=null,val box:BoxScore?=null,val saved:Long=0,val loading:Boolean=false,val failed:Boolean=false)
private class KeptBox(val box:BoxScore,val saved:Long)

/**
 * Results of the NBA night and the box score of the game being looked at, for the Today page only.
 * It shares the scoreboard cache of the NBA tab. Box scores have their own consent and their own bounded cache,
 * and are asked for one game at a time.
 */
internal class NovaOvernight(private val a:NovaHomeActivity,
    var source:SportsSource=SportsCache(File(a.cacheDir,"nba-v2")),
    var boxSource:SportsSource=SportsCache(File(a.cacheDir,"nba-box"))) {
    var connected:()->Boolean={!a.offline}
    val consent get()=a.nba.consent
    val boxConsent get()=a.prefs.getBoolean("nba_box",false)
    val options get()=a.nba.options
    fun now()=a.wallClock()
    /** One when the viewer asked for the night before an empty one. */
    var earlier=0
        private set
    var board=NightBoard(nbaSession(Instant.ofEpochMilli(now())))
        private set
    var box=BoxState()
        private set
    private val main=Handler(Looper.getMainLooper())
    private val worker=Executors.newFixedThreadPool(2)
    private val logos=NovaTeamLogos(source) {consent && connected() && now()>=retryUntil}
    var active=false
        private set
    private var ticket=0
    private var boxTicket=0
    private var request:Future<*>?=null
    private var cancel:CancellationSignal?=null
    private var boxCancel:CancellationSignal?=null
    private var watched:NbaGame?=null
    private var failures=0
    private var retryUntil=0L
    private val kept=object:LinkedHashMap<String,KeptBox>(16,.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,KeptBox>?)=size>20
    }
    private val refresh=Runnable {load()}
    private val boxRefresh=Runnable {watched?.let {select(board.games.firstOrNull {g->g.id==it.id} ?: it)}}
    private fun t(fr:String,en:String)=a.words(fr,en)
    private fun session()=nbaSession(Instant.ofEpochMilli(now())).minusDays(earlier.toLong())

    fun enter() { if(!active) {active=true;load()} }
    fun stop() {
        active=false;ticket++;main.removeCallbacks(refresh);cancel?.cancel();cancel=null;request?.cancel(true);request=null
        release();logos.stop();earlier=0
    }
    fun close() {stop();worker.shutdownNow();logos.close()}
    fun trimImages()=logos.trim()
    val imageBytes get()=logos.bytes
    fun changed() { if(active) {ticket++;cancel?.cancel();request=null;load()} }
    fun showEarlier(value:Boolean) { earlier=if(value) 1 else 0;board=NightBoard(session());changed();emit() }
    fun logo(url:String?,size:Int,apply:(Bitmap)->Unit) { if(url!=null && active && !a.demo) logos.load(url,size,apply) }
    private fun emit() {a.todayView?.nightChanged()}
    private fun emitBox() {a.todayView?.boxChanged()}

    private fun load() {
        if(!active) return
        main.removeCallbacks(refresh)
        val chosen=session()
        if(board.session!=chosen) board=NightBoard(chosen)
        if(a.demo) {board=NightBoard(chosen,NovaDemo.night(chosen),now());emit();return}
        if(!consent) {board=NightBoard(chosen);emit();return}
        if(request!=null) return
        val token=++ticket
        val signal=CancellationSignal().also {cancel=it}
        val transport=source
        val online=connected() && now()>=retryUntil
        if(board.saved==0L) {board=board.copy(loading=true);emit()}
        request=worker.submit {
            val key=scoreboardKey(chosen)
            fun read(file:SportsFile)=NightBoard(chosen,sessionGames(parseNba(file.bytes.toString(Charsets.UTF_8)).map {it.copy(listingSaved=file.saved)},chosen),file.saved)
            try {
                val old=transport.read(key)
                val cached=old?.let {runCatching {read(it)}.getOrNull()}
                if(cached!=null) main.post {if(token==ticket && active) {board=cached.copy(loading=online);emit()}}
                var failed=false;var defer=0L;var result=cached
                val stale=cached==null || now()-cached.saved !in 0 until nightInterval(cached.games,Instant.ofEpochMilli(now()))
                if(online && stale) try {
                    result=read(transport.fetch(key,old,signal) {parseNba(it.toString(Charsets.UTF_8))})
                } catch(e:Exception) {
                    signal.throwIfCanceled();failed=true
                    if(e is SportsHttp && (e.code==429 || e.code==503)) defer=e.retryMs
                }
                main.post {
                    if(token!=ticket || !active) return@post
                    request=null;cancel=null
                    if(failed) {failures=minOf(7,failures+1);retryUntil=now()+maxOf(defer,15_000L*(1L shl failures))}
                    else if(online) {failures=0;retryUntil=0}
                    board=(result ?: NightBoard(chosen)).copy(failed=failed || result==null)
                    emit()
                    val interval=nightInterval(board.games,Instant.ofEpochMilli(now()))
                    // At most a few minutes, so that the change of night is noticed while the page stays open.
                    val wait=if(failed) maxOf(retryUntil-now(),15_000L) else (board.saved+interval-now()).coerceIn(15_000L,interval)
                    main.postDelayed(refresh,minOf(wait,5*60_000L))
                }
            } catch(_:android.os.OperationCanceledException) {}
            catch(_:Exception) {main.post {if(token==ticket && active) {request=null;cancel=null;board=board.copy(loading=false,failed=true);emit()}}}
        }
    }

    /** The game the viewer settled on. An answer for another game, or an earlier selection, never reaches the page. */
    fun select(game:NbaGame) {
        if(!active) return
        release();watched=game
        val token=boxTicket
        if(a.demo) {box=BoxState(game.id,if(hasStatistics(game)) NovaDemo.box(game) else null,now());emitBox();return}
        if(!boxConsent || !hasStatistics(game)) {box=BoxState(game.id);emitBox();return}
        val memory=kept[game.id]
        val transport=boxSource
        val online=connected() && now()>=retryUntil
        fun due(saved:Long)=now()-saved !in 0 until boxInterval(game,Instant.ofEpochMilli(now())) ||
            // A box read while the game was running is asked again once it is over.
            game.state==GameState.FINAL && kept[game.id]?.box?.state.let {it!=null && it!=GameState.FINAL}
        box=BoxState(game.id,memory?.box,memory?.saved ?: 0,loading=memory==null);emitBox()
        if(memory!=null && (!due(memory.saved) || !online)) {again(game);return}
        val signal=CancellationSignal().also {boxCancel=it}
        worker.execute {
            try {
                val key=summaryKey(game.id)
                val old=transport.read(key)
                val disk=old?.let {file->runCatching {KeptBox(parseBox(file.bytes.toString(Charsets.UTF_8),game.id),file.saved)}.getOrNull()}
                if(disk!=null && memory==null) main.post {
                    if(token==boxTicket && active) {kept[game.id]=disk;box=BoxState(game.id,disk.box,disk.saved,loading=online);emitBox()}
                }
                var result=disk;var failed=false;var defer=0L
                val stale=disk==null || now()-disk.saved !in 0 until boxInterval(game,Instant.ofEpochMilli(now())) ||
                    game.state==GameState.FINAL && disk.box.state!=GameState.FINAL
                if(online && stale) try {
                    val file=transport.fetch(key,old,signal) {parseBox(it.toString(Charsets.UTF_8),game.id)}
                    result=KeptBox(parseBox(file.bytes.toString(Charsets.UTF_8),game.id),file.saved)
                } catch(e:Exception) {
                    signal.throwIfCanceled();failed=true
                    if(e is SportsHttp && (e.code==429 || e.code==503)) defer=e.retryMs
                }
                main.post {
                    if(token!=boxTicket || !active) return@post
                    boxCancel=null
                    if(failed) {failures=minOf(7,failures+1);retryUntil=now()+maxOf(defer,15_000L*(1L shl failures))}
                    result?.let {kept[game.id]=it}
                    box=BoxState(game.id,result?.box,result?.saved ?: 0,failed=failed || result==null)
                    emitBox();again(game)
                }
            } catch(_:android.os.OperationCanceledException) {}
            catch(_:Exception) {main.post {if(token==boxTicket && active) {box=BoxState(game.id,failed=true);emitBox()}}}
        }
    }
    private fun again(game:NbaGame) { if(game.state==GameState.LIVE) main.postDelayed(boxRefresh,30_000L) }
    /** The panel closed or moved on: the previous request is dropped. */
    fun release() {boxTicket++;main.removeCallbacks(boxRefresh);boxCancel?.cancel();boxCancel=null;watched=null;box=BoxState()}

    fun consentOrRefresh() { if(!a.demo && !consent) consentMenu() else changed() }
    /** Withdrawing the consent erases the box scores that were retrieved. */
    fun disableBoxes() {
        a.prefs.edit().putBoolean("nba_box",false).apply();release();kept.clear()
        val folder=File(a.cacheDir,"nba-box")
        worker.execute {folder.listFiles()?.forEach {it.delete()}}
    }
    fun consentMenu() {
        a.menu(t("Résultats NBA · ESPN","NBA results · ESPN"),t(
            "NOVA demande à ESPN le calendrier et les scores quand NOVA est à l’écran, et les logos sur les pages NBA et Aujourd’hui. ESPN reçoit votre adresse IP.",
            "NOVA asks ESPN for the schedule and scores while NOVA is on screen, and for logos on the NBA and Today pages. ESPN receives your IP address."),
            listOf(t("Activer ESPN","Enable ESPN") to {
                a.prefs.edit().putBoolean("nba_network",true).apply()
                if(a.demo) {a.toggleDemo("real");a.go("today")} else {changed();emit()}
            },a.getString(R.string.n_close) to {}),bodyLines=6)
    }
    fun boxConsentMenu() {
        a.menu(t("Statistiques des matchs · ESPN","Match statistics · ESPN"),t(
            "NOVA demande à ESPN la feuille de la rencontre sélectionnée. ESPN reçoit votre adresse IP et le numéro du match. Cette source n’est ni documentée ni garantie, et les conditions de Disney limitent l’accès automatisé : à vous de décider.",
            "NOVA asks ESPN for the box score of the selected game. ESPN receives your IP address and the game number. This source is neither documented nor guaranteed, and Disney's terms restrict automated access: the choice is yours."),
            listOf(t("Activer les statistiques","Enable statistics") to {
                a.prefs.edit().putBoolean("nba_box",true).apply();a.todayView?.boxAllowed()
            },a.getString(R.string.n_close) to {}),bodyLines=8)
    }
}

/** 0.9.0: the owner asked for visible scores. Applied once, to the three score settings only. */
internal fun applyScoreChoice(prefs:android.content.SharedPreferences) {
    if(prefs.getBoolean("nba_scores_090",false)) return
    prefs.edit().putBoolean("nba_live",true).putBoolean("nba_final",true).putBoolean("nba_protect",false).putBoolean("nba_scores_090",true).apply()
}
internal fun scoreVisible(game:NbaGame,o:ScoreOptions)=!o.protect && (game.state==GameState.LIVE && o.live || game.state==GameState.FINAL && o.final)
