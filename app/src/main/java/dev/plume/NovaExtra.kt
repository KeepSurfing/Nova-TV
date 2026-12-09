package dev.plume

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future
import javax.net.ssl.HttpsURLConnection
import org.json.JSONArray
import org.json.JSONObject

internal const val EXTRA_PAGE="https://www.canalplus.com/sport/nba-extra/h/5763519_50009"
/**
 * The page of CANAL+ that lists the beIN SPORTS channels on air. It is the nearest page to the live programme:
 * the programme page only lists past editions. Seen on CANAL+ 5.74.0, where it opens a grid and not the player.
 */
internal const val EXTRA_LIVE="https://www.canalplus.com/live/bein-sports-1/"
/** While the programme is on air, the grid of live channels; otherwise the latest edition, then the programme page. */
internal fun extraTarget(live:Boolean,replayPage:String?)=if(live) EXTRA_LIVE else replayPage ?: EXTRA_PAGE
internal val extraGuideChannel=LiveChannel("nba-extra-guide",0,"beIN SPORTS 1",listOf("canal"),guideId="beIN.SPORTS.1.fr")
internal val extraZone:ZoneId=ZoneId.of("Europe/Paris")
internal data class ExtraReplay(val date:LocalDate,val page:String?)

internal fun extraOnAir(shows:List<TvShow>,now:Long)=shows.firstOrNull {
    it.channel==extraGuideChannel.id && now in it.start until it.end &&
        Regex("""(?i)^NBA\s+Extra(?:\s*[:(–-].*)?$""").matches(it.title.trim())
}

internal fun extraNextChange(shows:List<TvShow>,now:Long):Long {
    val day=Instant.ofEpochMilli(now).atZone(extraZone).toLocalDate()
    val expected=listOf(day,day.plusDays(1)).flatMap { date->
        listOf(LocalTime.of(12,45),LocalTime.of(13,30)).map {date.atTime(it).atZone(extraZone).toInstant().toEpochMilli()}
    }
    return (expected+shows.flatMap {listOf(it.start,it.end)}).filter {it>now}.min()
}

private val episodePath=Regex("""https://www\.canalplus\.com/sport/nba-extra(?:-[a-z0-9-]+)?/h/\d+_\d+/?""")
internal fun extraReplays(html:String,today:LocalDate):ExtraReplay? {
    val found=mutableListOf<ExtraReplay>()
    fun collect(value:Any?,depth:Int) {
        if(depth>12)return
        when(value){
            is JSONObject->{
                if(value.optString("@type")=="TVEpisode") {
                    val date=runCatching {LocalDate.parse(value.optString("datePublished").take(10))}.getOrNull()
                    val page=value.optString("url").takeIf {episodePath.matches(it) && it.trimEnd('/')!=EXTRA_PAGE}
                    if(date!=null && date<=today) found+=ExtraReplay(date,page)
                }
                for(key in listOf("@graph","episode","containsSeason","itemListElement","item")) collect(value.opt(key),depth+1)
            }
            is JSONArray->for(i in 0 until minOf(value.length(),100))collect(value.opt(i),depth+1)
        }
    }
    for(script in Regex("""(?is)<script\b[^>]*type=["']application/ld\+json["'][^>]*>(.*?)</script>""").findAll(html)) {
        runCatching { collect(org.json.JSONTokener(script.groupValues[1]).nextValue(),0) }
    }
    val format=DateTimeFormatter.ofPattern("d MMM uuuu",Locale.FRENCH)
    for(m in Regex("""(?i)[ÉE]mission du (\d{1,2} [\p{L}.]+ \d{4})""").findAll(html)) {
        val date=runCatching {LocalDate.parse(m.groupValues[1].lowercase(Locale.FRENCH),format)}.getOrNull()
        if(date!=null && date<=today)found+=ExtraReplay(date,null)
    }
    return found.maxWithOrNull(compareBy<ExtraReplay> {it.date}.thenBy {it.page!=null})
}

internal class NovaExtra(private val a:NovaHomeActivity) {
    val enabled get()=a.prefs.getBoolean("nba_extra",false)
    val catalog get()=a.prefs.getBoolean("nba_extra_catalog",false)
    private val handler=Handler(Looper.getMainLooper())
    private val worker=Executors.newSingleThreadExecutor()
    private var running=false
    private var generation=0
    private var job:Future<*>?=null
    private var attempted=0L
    private val tick=Runnable {guideChanged();refresh()}
    private fun now()=a.live.guideClock.millis()
    private fun t(fr:String,en:String)=a.words(fr,en)
    private fun replay():ExtraReplay? {
        if(!catalog || now()-a.prefs.getLong("extra_updated",0) !in 0..86400000L)return null
        val date=runCatching {LocalDate.parse(a.prefs.getString("extra_date",""))}.getOrNull() ?: return null
        return ExtraReplay(date,a.prefs.getString("extra_episode",null)?.takeIf(episodePath::matches))
    }
    fun card():NovaProgram {
        val current=extraOnAir(a.live.extraListings(),now())
        val dated=current?.start?.let {Instant.ofEpochMilli(it).atZone(extraZone).toLocalDate()} ?: replay()?.date
        val caption=if(current!=null) t("En direct","On air") else t("Replays","Replays")
        val text=listOfNotNull(caption,dated?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))).joinToString(" · ")
        return NovaProgram("com.canal.android.canal","nba-extra","NBA Extra",NovaProgram.Source.SHORTCUT,
            live=current!=null,episodeTitle=text,genre="Basketball",thumbnail=EXTRA_COVER,backdrop=EXTRA_STUDIO)
    }
    fun actionLabel(live:Boolean)=if(live) t("Grille des directs","Live channels") else if(replay()?.page!=null)
        t("Ouvrir l’édition","Open episode") else t("Consulter les replays","Browse replays")
    fun open(){
        val item=card()
        val uri=extraTarget(item.live,replay()?.page)
        val request=Intent(Intent.ACTION_VIEW,Uri.parse(uri)).setPackage(item.pkg)
        if(request.resolveActivity(a.packageManager)?.packageName==item.pkg && a.launch(request)) return
        a.message(R.string.n_fallback);a.launchApp(item.pkg)
    }
    fun showCard(value:Boolean) {
        a.prefs.edit().putBoolean("nba_extra",value).apply()
        if(value)start() else pause()
        a.draw()
    }
    /** Either way, what the catalogue had answered is forgotten. */
    fun allowCatalog(value:Boolean) {
        a.prefs.edit().putBoolean("nba_extra_catalog",value).remove("extra_episode").remove("extra_date").remove("extra_updated").apply()
        ++generation;job?.cancel(true);attempted=0
        if(value && enabled)refresh()
        a.draw()
    }
    fun settings(){
        val actions=listOf(
            (if(enabled)t("Retirer la carte","Hide card") else t("Afficher en première position","Show as the first card")) to {showCard(!enabled)},
            (if(catalog)t("Déconnecter le catalogue CANAL+","Disconnect CANAL+ catalogue") else t("Autoriser le catalogue CANAL+","Allow CANAL+ catalogue")) to {allowCatalog(!catalog)})
        a.menu("NBA Extra",t("Le guide français autorisé confirme le direct. Le catalogue facultatif consulte la page publique CANAL+ au premier plan. CANAL+ reçoit votre adresse IP.",
            "The authorized French guide confirms broadcasts. The optional catalogue reads the public CANAL+ page in the foreground. CANAL+ receives your IP address."),actions)
    }
    fun start(){running=true;if(!enabled)return
        if(!a.demo && a.live.french && a.prefs.getBoolean("tv_epg_network",false)) a.live.prepareExtraGuide()
        schedule();refresh()
    }
    fun pause(){running=false;handler.removeCallbacks(tick);generation++;job?.cancel(true);job=null}
    fun close(){pause();worker.shutdownNow()}
    private fun schedule(){
        handler.removeCallbacks(tick)
        if(running && enabled)handler.postDelayed(tick,(extraNextChange(a.live.extraListings(),now())-now()).coerceAtLeast(1))
    }
    fun guideChanged(){if(!running || !enabled)return;schedule();a.refreshShortcut()}
    private fun refresh(){
        if(!running || !enabled || !catalog || a.demo || job?.isDone==false)return
        val stamp=now()
        if(stamp-maxOf(attempted,a.prefs.getLong("extra_updated",0)) in 0 until 3600000L)return
        attempted=stamp
        val version=++generation
        job=worker.submit {
            val result=runCatching {
                val connection=URL(EXTRA_PAGE).openConnection() as HttpsURLConnection
                try {
                    connection.instanceFollowRedirects=false;connection.connectTimeout=5000;connection.readTimeout=5000
                    connection.setRequestProperty("User-Agent",novaAgent)
                    require(connection.responseCode==200)
                    val html=connection.inputStream.use {boundedTvBytes(it,1024*1024)}.toString(Charsets.UTF_8)
                    extraReplays(html,Instant.ofEpochMilli(stamp).atZone(extraZone).toLocalDate())
                } finally {connection.disconnect()}
            }
            handler.post {
                if(version==generation && running && enabled && catalog && result.isSuccess){
                    val entry=result.getOrNull()
                    a.prefs.edit().putLong("extra_updated",stamp).putString("extra_date",entry?.date?.toString()).putString("extra_episode",entry?.page).apply()
                    guideChanged()
                }
            }
        }
    }
}
