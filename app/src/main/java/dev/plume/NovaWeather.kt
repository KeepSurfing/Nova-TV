package dev.plume

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.EditText
import android.widget.Toast
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

internal const val weatherRefreshMs=45*60_000L
/** Beyond this age a forecast is announced as old, even without a failure. */
internal const val weatherStaleMs=2*3600_000L
private const val weatherLimit=256*1024

internal class WeatherHttp(val code:Int,val retryMs:Long):IOException("HTTP $code")
internal fun interface WeatherSource { fun fetch(url:String):ByteArray }

internal object HttpsWeather:WeatherSource {
    override fun fetch(url:String):ByteArray {
        require(url.startsWith("$WEATHER_FORECAST?") || url.startsWith("$WEATHER_GEOCODING?"))
        val conn=URL(url).openConnection() as HttpsURLConnection
        try {
            conn.instanceFollowRedirects=false;conn.useCaches=false;conn.connectTimeout=5000;conn.readTimeout=5000
            conn.setRequestProperty("User-Agent",novaAgent)
            val code=conn.responseCode
            if(code!=200) throw WeatherHttp(code,retryDelay(conn.getHeaderField("Retry-After"),System.currentTimeMillis()))
            require(conn.contentLengthLong<=weatherLimit)
            return conn.inputStream.use {boundedTvBytes(it,weatherLimit)}
        } finally { conn.disconnect() }
    }
}

internal class WeatherEntry(val place:String,val saved:Long,val bytes:ByteArray)
/** One forecast, for one city: the file never grows. */
internal class WeatherCache(private val file:File) {
    private val aside=File(file.path+".tmp")
    fun read():WeatherEntry?=runCatching {
        DataInputStream(BufferedInputStream(file.inputStream())).use {
            val place=it.readUTF();val saved=it.readLong();val n=it.readInt();require(n in 1..weatherLimit)
            WeatherEntry(place,saved,ByteArray(n).also(it::readFully))
        }
    }.getOrNull()
    /** Written aside, then moved over the previous forecast in one step. */
    fun write(entry:WeatherEntry) {
        file.parentFile?.mkdirs()
        try {
            DataOutputStream(BufferedOutputStream(aside.outputStream())).use {
                it.writeUTF(entry.place);it.writeLong(entry.saved);it.writeInt(entry.bytes.size);it.write(entry.bytes)
            }
            Files.move(aside.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)
        } finally { aside.delete() }
    }
    fun clear() { aside.delete();file.delete() }
}

internal data class WeatherState(val forecast:Forecast?=null,val saved:Long=0,val loading:Boolean=false,val failed:Boolean=false)

/**
 * Weather of one chosen city, only after consent, and only while NOVA is on screen: for the Today page while it is
 * shown, or once before it is asked for.
 * There is no service and no wake lock: a minute tick moves the hourly window and asks again when the data is old.
 */
internal class NovaWeather(private val a:NovaHomeActivity,private val cache:WeatherCache=WeatherCache(File(a.cacheDir,"weather/forecast"))) {
    var source:WeatherSource=HttpsWeather
    var connected:()->Boolean={!a.offline}
    val consent get()=a.prefs.getBoolean("weather_network",false)
    val place get()=decodePlace(a.prefs.getString("weather_place",null)) ?: bordeaux
    var state=WeatherState()
        private set
    fun now()=a.wallClock()
    private val main=Handler(Looper.getMainLooper())
    private val worker=Executors.newSingleThreadExecutor()
    private var active=false
    /** Set while one forecast is prepared for a page that is not shown yet. */
    private var warming=false
    private var busy=false
    /** Changes when the consent or the city changes: an answer asked before that is dropped. */
    private var epoch=0
    private var readFor=""
    private var failures=0
    private var retryAt=0L
    private var serverUntil=0L
    private var searches=0
    private val tick=object:Runnable {
        override fun run() {
            if(!active) return
            emit();request();schedule()
        }
    }
    private fun t(fr:String,en:String)=a.words(fr,en)

    fun enter() { if(!active) { active=true;warming=false;load();schedule() } }
    fun stop() { active=false;warming=false;searches++;main.removeCallbacks(tick) }
    /** Reads the kept forecast and renews it when old, once: no tick follows. */
    fun prefetch() { if(!active && !a.demo && consent) { warming=true;load() } }
    fun close() { stop();main.removeCallbacksAndMessages(null);worker.shutdownNow() }
    /** The connectivity changed while the page is shown. */
    fun changed() { if(active) { emit();request() } }
    private fun schedule() { main.removeCallbacks(tick);main.postDelayed(tick,60_000-Math.floorMod(now(),60_000L)+50) }
    private fun emit() { if(active) a.todayView?.weatherChanged() }

    private fun load() {
        if(a.demo) { state=WeatherState(NovaDemo.weather(Instant.ofEpochMilli(now()),place),now());emit();return }
        if(!consent) { state=WeatherState();readFor="";emit();return }
        val chosen=place
        if(readFor==chosen.key) { emit();request();return }
        val token=epoch
        worker.execute {
            val entry=cache.read()?.takeIf {it.place==chosen.key}
            val saved=entry?.let {runCatching {parseForecast(it.bytes.toString(Charsets.UTF_8),chosen.zoneId)}.getOrNull()}
            main.post {
                if(token!=epoch) return@post
                readFor=chosen.key
                if(saved!=null && state.forecast==null) state=state.copy(forecast=saved,saved=entry.saved)
                if(active || warming) { emit();request() }
            }
        }
    }

    /** Asks the provider when the forecast is missing or old. Never twice at once, never against a requested delay. */
    private fun request(manual:Boolean=false) {
        if(!(active || warming) || busy || a.demo || !consent || !connected()) return
        val chosen=place
        if(readFor!=chosen.key) return
        val stamp=now()
        if(stamp<serverUntil || !manual && stamp<retryAt) return
        if(!manual && state.forecast!=null && stamp-state.saved in 0 until weatherRefreshMs) return
        val token=epoch;val transport=source
        busy=true;state=state.copy(loading=true);emit()
        worker.execute {
            val answer=runCatching {
                val bytes=transport.fetch(forecastUrl(chosen))
                bytes to parseForecast(bytes.toString(Charsets.UTF_8),chosen.zoneId)
            }
            main.post {
                busy=false;warming=false
                if(token!=epoch) { if(active) load();return@post }
                answer.onSuccess {(bytes,forecast)->
                    failures=0;retryAt=0;serverUntil=0
                    val saved=now()
                    state=WeatherState(forecast,saved)
                    worker.execute {runCatching {cache.write(WeatherEntry(chosen.key,saved,bytes))}}
                }.onFailure {error->
                    failures=minOf(failures+1,7)
                    retryAt=now()+minOf(60_000L shl (failures-1),3600_000L)
                    if(error is WeatherHttp && (error.code==429 || error.code==503)) serverUntil=now()+maxOf(error.retryMs,15*60_000L)
                    state=state.copy(loading=false,failed=true)
                }
                if(active) emit()
            }
        }
    }

    fun refresh() { if(a.demo) load() else request(manual=true) }

    fun enable() {
        a.prefs.edit().putBoolean("weather_network",true).apply()
        epoch++;readFor="";failures=0;retryAt=0;state=WeatherState()
        if(a.demo) { a.toggleDemo("real");a.go("today") } else if(active) load() else a.draw()
    }
    /** Withdrawing the consent erases what was retrieved. */
    fun disable() {
        a.prefs.edit().putBoolean("weather_network",false).apply()
        epoch++;searches++;readFor="";state=WeatherState()
        worker.execute {cache.clear()}
        if(active) emit() else a.draw()
    }
    fun choose(value:WeatherPlace) {
        a.prefs.edit().putString("weather_place",value.encode()).apply()
        epoch++;readFor="";failures=0;retryAt=0;state=WeatherState()
        worker.execute {cache.clear()}
        if(active) load() else a.draw()
    }

    fun search(query:String,done:(List<WeatherPlace>?)->Unit) {
        if(!consent || query.trim().length<2) { done(emptyList());return }
        val token=++searches;val transport=source
        val language=a.resources.configuration.locales[0].language
        worker.execute {
            val found=runCatching {parseCities(transport.fetch(citySearchUrl(query,language)).toString(Charsets.UTF_8))}.getOrNull()
            main.post {if(token==searches && consent && !a.isDestroyed) done(found)}
        }
    }

    /** What enabling the weather sends, shown next to the switch and in the consent dialog. */
    fun consentText()=t(
        "NOVA interroge Open-Meteo quand NOVA est à l’écran, pour la page Aujourd’hui. Le service reçoit votre adresse IP et les coordonnées de la ville choisie, et peut les garder 90 jours dans ses journaux. Sans compte, sans clé, sans localisation du téléviseur. Ville actuelle : "+place.name+".",
        "NOVA asks Open-Meteo while NOVA is on screen, for the Today page. The service receives your IP address and the coordinates of the chosen city, and may keep them in its logs for 90 days. No account, no key, no TV location. Current city: "+place.name+".")
    fun openSource() {
        if(!a.launch(Intent(Intent.ACTION_VIEW,Uri.parse(WEATHER_SOURCE)))) a.message(R.string.n_unavailable)
    }
    fun consentMenu() {
        a.menu(t("Météo · Open-Meteo","Weather · Open-Meteo"),consentText(),
            listOf(t("Activer la météo","Enable weather") to {enable()},a.getString(R.string.n_close) to {}),bodyLines=8)
    }
    fun menu() {
        if(!consent && !a.demo) { consentMenu();return }
        val actions=mutableListOf<Pair<String,()->Unit>>()
        if(consent && !a.demo) {
            actions+=t("Changer de ville","Change city") to {cityDialog()}
            actions+=t("Actualiser","Refresh") to {refresh()}
        }
        if(a.demo) actions+=t("Activer la météo réelle","Enable live weather") to {consentMenu()}
        actions+=t("Ouvrir open-meteo.com","Open open-meteo.com") to {openSource()}
        if(consent) actions+=t("Désactiver la météo","Disable weather") to {disable()}
        actions+=a.getString(R.string.n_close) to {}
        a.menu(t("Météo · ","Weather · ")+place.name,t(
            "Données : Open-Meteo.com, licence CC BY 4.0, mises en forme par NOVA. Villes : base GeoNames (geonames.org).",
            "Data: Open-Meteo.com, CC BY 4.0 licence, formatted by NOVA. Cities: GeoNames database (geonames.org)."),actions)
    }
    fun cityDialog() {
        val input=EditText(a).apply {setSingleLine();hint=t("Nom de la ville","City name")}
        AlertDialog.Builder(a).setTitle(t("Changer de ville","Change city")).setView(input).setPositiveButton("OK") {_,_->
            val query=input.text.toString().trim()
            if(query.length<2) Toast.makeText(a,t("Saisissez au moins deux lettres","Type at least two letters"),Toast.LENGTH_LONG).show()
            else search(query) {found->results(query,found)}
        }.setNegativeButton(android.R.string.cancel,null).show()
        input.requestFocus()
    }
    internal fun results(query:String,found:List<WeatherPlace>?) {
        if(found.isNullOrEmpty()) {
            Toast.makeText(a,if(found==null) t("Recherche indisponible","Search unavailable") else t("Aucune ville trouvée","No city found"),Toast.LENGTH_LONG).show()
            return
        }
        a.menu(t("Résultats pour « ","Results for “")+query+t(" »","”"),t("Villes : base GeoNames (geonames.org).","Cities: GeoNames database (geonames.org)."),
            found.map {p->listOf(p.name,p.area).filter {it.isNotEmpty()}.joinToString(" · ") to {choose(p)}}+(a.getString(R.string.n_close) to {}))
    }
}
