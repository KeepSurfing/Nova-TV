package dev.plume

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.Toast
import java.io.File
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.min

internal data class NbaBoard(val games: List<NbaGame> = emptyList(),val saved: Long=0,val stale: Boolean=false,
    val failed: Boolean=false,val loading: Boolean=false)
internal fun nbaInterval(games: List<NbaGame>,now: Instant,day: LocalDate,zone: ZoneId): Long = when {
    games.any { it.state==GameState.LIVE && Duration.between(it.start,now).toHours() in -1..8 } -> 25_000L
    games.any { it.state==GameState.UPCOMING && Duration.between(now,it.start).toMinutes() in -180..30 } -> 60_000L
    day==now.atZone(zone).toLocalDate() -> 600_000L
    else -> 6*3_600_000L
}

internal class NovaNbaController(private val a: NovaHomeActivity,
    private val source: SportsSource=SportsCache(File(a.cacheDir,"nba-v2")),
    private val connected: ()->Boolean = { !a.offline }) {
    val zone: ZoneId get()=ZoneId.systemDefault()
    val night get()=a.prefs.getBoolean("nba_night",false)
    val nowDay get()=nbaDay(Instant.now(),zone,night)
    var day=nowDay
    var filter="all"
    var board=NbaBoard()
        private set
    val services get()=a.prefs.getStringSet("nba_services", setOf("CANAL","BEIN","PRIME")).orEmpty()
    val favorites get()=a.prefs.getStringSet("nba_teams",emptySet()).orEmpty()
    val consent get()=a.prefs.getBoolean("nba_network",false)
    val options get()=ScoreOptions(a.prefs.getBoolean("nba_live",true),a.prefs.getBoolean("nba_final",false),a.prefs.getBoolean("nba_protect",false))
    private val main=Handler(Looper.getMainLooper())
    private val worker=Executors.newSingleThreadExecutor()
    private val images=ThreadPoolExecutor(2,2,0,TimeUnit.SECONDS,ArrayBlockingQueue(100))
    private val bitmaps=object : LruCache<String,Bitmap>(4 shl 20) { override fun sizeOf(key: String,value: Bitmap)=value.byteCount }
    /** Team logos are decoded again from the disk cache when the NBA tab is shown next (audit P8). */
    fun trimImages(){bitmaps.evictAll()}
    private val imageWaiters=mutableMapOf<String,MutableList<(Bitmap)->Unit>>()
    private val imageSignals=mutableListOf<CancellationSignal>()
    private var request: Future<*>?=null
    private var cancel: CancellationSignal?=null
    private var active=false
    private var generation=0
    private var failures=0
    private var retryUntil=0L
    private val refresh=Runnable { load() }
    val guideEnabled get()=a.prefs.getBoolean("nba_guide",false)
    val guide=FrenchGuide(source) { a.nbaView?.update() }
    private fun syncGuide(manual:Boolean=false) { if(!a.demo && guideEnabled) guide.start(connected(),manual) else guide.stop() }
    private var slotsJson=""
    private var localSlots=emptyList<BroadcastSlot>()
    private var primeJson=""
    private var importedSeason:PrimeSeason?=null
    val primeSeason:PrimeSeason? get() {
        val json=a.prefs.getString("nba_prime_fr","").orEmpty()
        if(primeJson!=json) { primeJson=json;importedSeason=runCatching { parsePrimeSeason(json) }.getOrNull() }
        return importedSeason
    }
    fun broadcasts(game: NbaGame): List<Broadcast> {
        if(a.demo) return NovaDemo.broadcasts(game)
        val json=a.prefs.getString("nba_mappings","").orEmpty()
        if(json!=slotsJson) { slotsJson=json; localSlots=runCatching { broadcastSlots(json) }.getOrDefault(emptyList()) }
        val now=System.currentTimeMillis()
        val automatic=if(guideEnabled) guide.state.offers(game,now) else emptyList()
        val checked=game.listingSaved ?: board.saved
        val prime=if(checked>0 && now-checked in 0 until GUIDE_TTL) listOfNotNull(primeOffer(game)) else emptyList()
        return (primeSeason?.offers(game,Instant.ofEpochMilli(now)).orEmpty()+localSlots.filter { it.matches(game) }.map { it.broadcast }+prime+automatic).sortedByDescending { it.access==AccessKind.PRIME_INCLUDED }
            .distinctBy { it.service to (if(it.service==NbaService.PRIME) null else it.channel) }
            .sortedByDescending { it.service.name in services }
    }
    fun enter() { if(!active) { active=true; syncGuide(); load() } }
    fun stop() {
        active=false; guide.stop(); generation++; main.removeCallbacks(refresh)
        cancel?.cancel(); cancel=null; request?.cancel(true); request=null
        imageSignals.forEach { it.cancel() }; imageSignals.clear(); imageWaiters.clear(); images.queue.clear()
    }
    fun close() { stop(); guide.close(); worker.shutdownNow(); images.shutdownNow(); bitmaps.evictAll() }
    fun select(value: LocalDate) {
        stop(); day=value; board=NbaBoard(); enter(); a.draw()
    }
    fun manual() { if(active) { syncGuide(true); if(request==null) load(true) } }
    fun changed() { select(day) }
    internal fun emit(value: NbaBoard) { board=value; a.nbaView?.update() }
    private fun load(force: Boolean=false) {
        if(!active || request!=null) return
        main.removeCallbacks(refresh)
        if(a.demo) {
            emit(NovaDemo.board(day,zone,night,a.prefs.getString("scenario","cinema").orEmpty())); return
        }
        val chosen=day; val tz=zone; val byNight=night; val network=consent && connected()
        val token=++generation
        val signal=CancellationSignal().also { cancel=it }
        val mayFetch=network && System.currentTimeMillis()>=retryUntil
        val rateLimited=network && !mayFetch
        if(board.saved==0L) emit(board.copy(loading=true))
        request=worker.submit {
            val batch=linkedMapOf<String,SportsFile>()
            val keys=espnDates(chosen,tz,byNight).map { ESPN_SPORTS_BASE+"/basketball/nba/scoreboard"+sportsQuery("",it.format(DateTimeFormatter.BASIC_ISO_DATE)) }
            var failed=rateLimited; var defer=0L
            fun snapshot(): NbaBoard {
                val all=batch.values.sortedByDescending { it.saved }.flatMap { file->
                    runCatching { parseNba(file.bytes.toString(Charsets.UTF_8)).map { it.copy(listingSaved=file.saved) } }.getOrDefault(emptyList())
                }
                val games=all.distinctBy { it.id }.filter { nbaDay(it.start,tz,byNight)==chosen }.sortedBy { it.start }
                val saved=batch.values.minOfOrNull { it.saved } ?: 0L
                val expired=System.currentTimeMillis()-saved>=nbaInterval(games,Instant.now(),chosen,tz)
                return NbaBoard(games,saved,failed || !network || batch.size!=keys.size || expired,failed)
            }
            try {
                keys.forEach { k -> source.read(k)?.let { batch[k]=it } }
                if(batch.isNotEmpty()) {
                    val cached=snapshot()
                    main.post { if(token==generation && active) emit(cached) }
                }
                if(mayFetch) for(key in keys) {
                    signal.throwIfCanceled()
                    val old=batch[key]
                    val games=old?.let { runCatching { parseNba(it.bytes.toString(Charsets.UTF_8)) }.getOrNull() }.orEmpty()
                    val ttl=nbaInterval(games,Instant.now(),chosen,tz)
                    if(!force && old!=null && System.currentTimeMillis()-old.saved in 0 until ttl) continue
                    try {
                        batch[key]=source.fetch(key,old,signal) { parseNba(it.toString(Charsets.UTF_8)) }
                    } catch(e: Exception) {
                        signal.throwIfCanceled(); failed=true
                        if(e is SportsHttp && (e.code==429 || e.code==503)) { defer=e.retryMs; break }
                    }
                }
                val result=snapshot()
                main.post {
                    if(token==generation && active) {
                        request=null; cancel=null
                        if(failed && mayFetch) {
                            failures=min(7,failures+1); retryUntil=System.currentTimeMillis()+maxOf(defer,15_000L*(1L shl failures))
                        } else if(mayFetch) failures=0
                        emit(result)
                        if(network) {
                            val interval=nbaInterval(result.games,Instant.now(),chosen,tz)
                            val untilFresh=(result.saved+interval-System.currentTimeMillis()).coerceIn(1000L,interval)
                            val wait=if(retryUntil>System.currentTimeMillis()) retryUntil-System.currentTimeMillis() else untilFresh
                            main.postDelayed(refresh,wait)
                        }
                    }
                }
            } catch(_: android.os.OperationCanceledException) { }
            catch(_: Exception) {
                main.post { if(token==generation && active) {
                    request=null; cancel=null; emit(board.copy(stale=true,failed=true,loading=false))
                    if(network) main.postDelayed(refresh,60_000)
                } }
            }
        }
    }
    fun logo(url: String?,size: Int,apply: (Bitmap)->Unit) {
        if(url==null || !allowedLogo(url) || !active || a.demo) return
        val target=if(size<=128) 128 else 256
        val key="$url/$target"
        bitmaps.get(key)?.let { apply(it); return }
        imageWaiters[key]?.let { it+=apply; return }
        imageWaiters[key]=mutableListOf(apply)
        val signal=CancellationSignal(); imageSignals+=signal
        val network=consent && connected() && System.currentTimeMillis()>=retryUntil
        fun decode(bytes: ByteArray): Bitmap? {
            val opt=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,opt)
            if(opt.outWidth !in 1..4096 || opt.outHeight !in 1..4096) return null
            opt.inJustDecodeBounds=false
            while(maxOf(opt.outWidth,opt.outHeight)/opt.inSampleSize.coerceAtLeast(1)>target*2)
                opt.inSampleSize=opt.inSampleSize.coerceAtLeast(1)*2
            return BitmapFactory.decodeByteArray(bytes,0,bytes.size,opt)
        }
        try { images.execute {
            val old=source.read(url)
            val data=if(network && (old==null || System.currentTimeMillis()-old.saved>30L*86400000))
                runCatching { source.fetch(url,old,signal) { require(decode(it)!=null) } }.getOrNull() ?: old else old
            val bitmap=if(!signal.isCanceled) data?.let { decode(it.bytes) } else null
            main.post {
                imageSignals.remove(signal)
                if(!signal.isCanceled) {
                    val listeners=imageWaiters.remove(key)
                    if(bitmap!=null) { bitmaps.put(key,bitmap); listeners?.forEach { it(bitmap) } }
                }
            }
        } } catch(_: java.util.concurrent.RejectedExecutionException) { imageSignals.remove(signal); imageWaiters.remove(key) }
    }
    fun importMapping(uri: Uri) {
        worker.execute {
            val json=runCatching {
                a.contentResolver.openInputStream(uri)!!.bufferedReader().use {
                    val buf=CharArray(131073); var used=0
                    while(used<buf.size) { val n=it.read(buf,used,buf.size-used); if(n<0) break; used+=n }
                    require(used<buf.size); String(buf,0,used)
                }.also { if(it.trimStart().startsWith("{")) parsePrimeSeason(it) else broadcastSlots(it) }
            }.getOrNull()
            main.post {
                if(!a.isDestroyed) {
                    if(json==null) a.message(R.string.n_unavailable)
                    else { a.prefs.edit().putString(if(json.trimStart().startsWith("{")) "nba_prime_fr" else "nba_mappings",json).apply(); a.draw()
                        Toast.makeText(a,a.words("Grille française importée","French listings imported"),Toast.LENGTH_SHORT).show() }
                }
            }
        }
    }
}
