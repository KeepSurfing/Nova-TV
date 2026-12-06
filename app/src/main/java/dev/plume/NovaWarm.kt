package dev.plume

import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.Future

internal const val warmDelayMs=4000L

/**
 * Brings the schedules and results of the NBA and Today pages up to date once each time NOVA comes to the front,
 * before those pages are asked for: only after their consent, only what is older than its page would accept, one
 * request after another into the cache the pages read. There is no timer and no service.
 */
internal class NovaWarm(private val a:NovaHomeActivity,var source:SportsSource=SportsCache(File(a.cacheDir,"nba-v2"))) {
    private class Due(val key:String,val interval:(ByteArray)->Long,val check:(ByteArray)->Unit)
    private val main=Handler(Looper.getMainLooper())
    private val worker=Executors.newSingleThreadExecutor()
    private var signal:CancellationSignal?=null
    private var task:Future<*>?=null
    private var failures=0
    private var retryUntil=0L
    var connected:()->Boolean={!a.offline}
    val busy get()=signal!=null

    private fun wanted():List<Due> {
        val zone=ZoneId.systemDefault()
        val instant=Instant.ofEpochMilli(a.wallClock())
        val list=LinkedHashMap<String,Due>()
        fun games(bytes:ByteArray)=parseNba(bytes.toString(Charsets.UTF_8))
        fun board(key:String,interval:(ByteArray)->Long) {
            // One file serves both pages: the more demanding of them decides its age.
            val other=list[key]?.interval
            list[key]=Due(key,if(other==null) interval else { bytes->minOf(other(bytes),interval(bytes)) }) {games(it)}
        }
        val night=a.prefs.getBoolean("nba_night",false)
        val day=nbaDay(instant,zone,night)
        for(date in espnDates(day,zone,night))
            board(ESPN_SPORTS_BASE+"/basketball/nba/scoreboard"+sportsQuery("",date.format(DateTimeFormatter.BASIC_ISO_DATE))) {nbaInterval(games(it),instant,day,zone)}
        val session=nbaSession(instant)
        board(scoreboardKey(session)) {nightInterval(sessionGames(games(it),session),instant)}
        if(a.prefs.getBoolean("nba_guide",false))
            list[FRENCH_CALENDAR]=Due(FRENCH_CALENDAR,{GUIDE_TTL}) {parseGuide(it.toString(Charsets.UTF_8))}
        return list.values.toList()
    }

    /** One pass over what the ESPN consent covers. */
    fun run() {
        if(signal!=null || a.demo || !connected() || !a.prefs.getBoolean("nba_network",false) || a.wallClock()<retryUntil) return
        val items=wanted()
        val cancel=CancellationSignal().also {signal=it}
        val transport=source
        val clock=a.wallClock
        task=worker.submit {
            var failed=false;var defer=0L
            for(due in items) {
                if(cancel.isCanceled) break
                try {
                    val old=transport.read(due.key)
                    val fresh=old!=null && runCatching {clock()-old.saved in 0 until due.interval(old.bytes)}.getOrDefault(false)
                    if(!fresh) transport.fetch(due.key,old,cancel,due.check)
                } catch(e:Exception) {
                    if(cancel.isCanceled) break
                    failed=true
                    // A delay the provider asks for ends the pass.
                    if(e is SportsHttp && (e.code==429 || e.code==503)) {defer=e.retryMs;break}
                }
            }
            main.post {
                if(signal===cancel) {
                    signal=null;task=null
                    if(failed) {failures=minOf(7,failures+1);retryUntil=a.wallClock()+maxOf(defer,60_000L*(1L shl failures))}
                    else failures=0
                }
            }
        }
    }
    fun stop() {signal?.cancel();signal=null;task?.cancel(true);task=null}
    fun close() {stop();worker.shutdownNow()}
}
