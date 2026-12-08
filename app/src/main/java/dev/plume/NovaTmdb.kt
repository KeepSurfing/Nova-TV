package dev.plume

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future
import javax.net.ssl.HttpsURLConnection

internal const val TMDB_API="https://api.themoviedb.org/3"
internal const val TMDB_IMAGES="https://image.tmdb.org/t/p/"
internal const val TMDB_SITE="https://www.themoviedb.org/settings/api"
internal const val tmdbDelayMs=2500L
internal const val tmdbRetryMs=15*60_000L
private const val day=24L*3600_000
/** A picture found is looked for again after a month; a title without one, after a week. */
internal const val tmdbKeepMs=30*day
internal const val tmdbMissMs=7*day
/** TMDB does not allow an answer to be kept longer than six months. */
private const val tmdbLimitMs=180*day
private const val tmdbEntries=200
private const val tmdbPerPass=24
private const val tmdbBytes=512*1024
private const val credentialKey="credential"
/** Videos of these applications are not films or series: an equal title would be a coincidence. */
private val tmdbSkipped=setOf("com.google.android.youtube.tv","com.google.android.youtube.tvmusic","tv.twitch.android.app")

internal class TmdbHttp(val code:Int):IOException("HTTP $code")
internal fun interface TmdbSource { fun fetch(path:String,query:List<Pair<String,String>>,credential:String):ByteArray }

internal class TmdbCall(val url:String,val authorization:String?)

/** The two credentials TMDB gives its users: a 32 character key, or a read access token. */
internal fun tmdbCredential(text:String):String? = text.trim().takeIf {
    Regex("[0-9a-fA-F]{32}").matches(it) || it.length<=800 && Regex("eyJ[A-Za-z0-9_-]+[.][A-Za-z0-9_-]+[.][A-Za-z0-9_-]+").matches(it)
}

/** A token travels in a header. A key can only travel in the address, which is never logged nor kept. */
internal fun tmdbCall(path:String,query:List<Pair<String,String>>,credential:String):TmdbCall {
    val token=credential.startsWith("eyJ")
    val all=if(token) query else query+("api_key" to credential)
    val tail=if(all.isEmpty()) "" else all.joinToString("&","?") {(k,v)->k+"="+URLEncoder.encode(v,"UTF-8")}
    return TmdbCall(TMDB_API+path+tail,if(token) "Bearer $credential" else null)
}

internal object HttpsTmdb:TmdbSource {
    override fun fetch(path:String,query:List<Pair<String,String>>,credential:String):ByteArray {
        val call=tmdbCall(path,query,credential)
        val conn=URL(call.url).openConnection() as HttpsURLConnection
        try {
            conn.instanceFollowRedirects=false;conn.useCaches=false;conn.connectTimeout=5000;conn.readTimeout=5000
            conn.setRequestProperty("User-Agent",novaAgent);conn.setRequestProperty("Accept","application/json")
            call.authorization?.let {conn.setRequestProperty("Authorization",it)}
            val code=conn.responseCode
            if(code!=200) throw TmdbHttp(code)
            require(conn.contentLengthLong<=tmdbBytes)
            return conn.inputStream.use {boundedTvBytes(it,tmdbBytes)}
        } finally {conn.disconnect()}
    }
}

/** What is asked about one title: its kind as far as the publisher tells it, its name and, for a film, its year. */
internal class TmdbQuery(val kind:String,val title:String,val year:Int?) {
    /** The only trace of the title NOVA keeps. */
    val mark=mediaDigest(kind+"|"+tmdbName(title)+"|"+(year ?: ""))
}

internal fun tmdbName(title:String)=Normalizer.normalize(title,Normalizer.Form.NFKD).replace(Regex("\\p{Mn}+"),"")
    .lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+")," ").trim()

internal fun tmdbQuery(p:NovaProgram):TmdbQuery? {
    if(p.source==NovaProgram.Source.DEMO || p.source==NovaProgram.Source.SHORTCUT || p.live || p.pkg in tmdbSkipped) return null
    if(p.mediaType!=null && p.mediaType !in 0..3 || tmdbName(p.title).isEmpty() || p.title.length>200) return null
    val kind=when {
        p.mediaType==0 -> "movie"
        p.mediaType!=null || p.episode!=null || p.season!=null || p.seriesId!=null -> "tv"
        else -> "multi"
    }
    // The year of a series entry is often the year of the episode: only a film is told apart by it.
    val year=if(kind=="tv") null else p.year?.take(4)?.toIntOrNull()?.takeIf {it in 1900..2100}
    return TmdbQuery(kind,p.title.trim(),year)
}

internal data class TmdbHit(val kind:String,val id:Long,val genres:Set<String> = emptySet())
private class Candidate(val hit:TmdbHit,val year:Int?,val votes:Int)

/**
 * Only an equal title counts. Among several, a film must also agree on the year, and one of them must be far better
 * known than the others: otherwise NOVA keeps the publisher's picture rather than guess.
 */
internal fun tmdbMatch(bytes:ByteArray,query:TmdbQuery):TmdbHit? {
    val results=JSONObject(String(bytes,Charsets.UTF_8)).getJSONArray("results")
    val wanted=tmdbName(query.title)
    var found=(0 until minOf(results.length(),40)).mapNotNull {i->
        val r=results.optJSONObject(i) ?: return@mapNotNull null
        val kind=if(query.kind=="multi") r.optString("media_type") else query.kind
        if(kind!="tv" && kind!="movie") return@mapNotNull null
        if(listOf("title","original_title","name","original_name").none {r.has(it) && tmdbName(r.optString(it))==wanted}) return@mapNotNull null
        val date=r.optString(if(kind=="tv") "first_air_date" else "release_date")
        val ids=r.optJSONArray("genre_ids") ?: JSONArray()
        val genres=(0 until minOf(ids.length(),8)).map {ids.optInt(it)}.filter {it>0}.map {it.toString()}.toSet()
        r.optLong("id").takeIf {it>0}?.let {Candidate(TmdbHit(kind,it,genres),date.take(4).toIntOrNull(),r.optInt("vote_count"))}
    }
    query.year?.let {year->found=found.filter {it.year==null || kotlin.math.abs(it.year-year)<=1}}
    val ordered=found.sortedByDescending {it.votes}
    val first=ordered.firstOrNull() ?: return null
    val second=ordered.getOrNull(1) ?: return first.hit
    return first.hit.takeIf {first.votes>=50 && first.votes>=5L*second.votes}
}

/** The best wide picture TMDB marks as carrying no language, that is without a title painted on it. */
internal fun tmdbBackdrop(bytes:ByteArray):String? {
    val list=JSONObject(String(bytes,Charsets.UTF_8)).optJSONArray("backdrops") ?: JSONArray()
    return (0 until minOf(list.length(),200)).mapNotNull {list.optJSONObject(it)}.filter {
        val width=it.optInt("width");val height=it.optInt("height")
        it.isNull("iso_639_1") && width>=1280 && height>0 && width.toFloat()/height in 1.7f..1.85f &&
            tmdbPath(it.optString("file_path"))
    }.maxWithOrNull(compareBy<JSONObject> {it.optInt("width")>=1920}
        .thenBy {it.optDouble("vote_average",0.0)*minOf(it.optInt("vote_count"),10)}.thenBy {it.optInt("width")})
        ?.optString("file_path")
}
private fun tmdbPath(path:String)=Regex("/[A-Za-z0-9]{1,64}[.](jpg|png)").matches(path)

/**
 * Textless backdrops for the titles of Home, from The Movie Database. Nothing is asked without both the viewer's
 * agreement and the viewer's own credential. The credential stays in a preference file of its own, outside the
 * settings transfer; on disk a title is only a digest. Requests are made one at a time while NOVA is on screen.
 */
internal class NovaTmdb(private val a:NovaHomeActivity) {
    /** [genres] are those of a series, empty for anything else; null on an answer kept before they were. */
    private class Entry(val path:String,val saved:Long,val refused:Boolean=false,val genres:Set<String>?=null)
    var source:TmdbSource=HttpsTmdb
    var connected:()->Boolean={!a.offline}
    var clock:()->Long={System.currentTimeMillis()}
    private val secrets get()=a.getSharedPreferences("nova.tmdb",Context.MODE_PRIVATE)
    private val file=AtomicFile(File(a.noBackupFilesDir,"nova-tmdb.json"))
    private val main=Handler(Looper.getMainLooper())
    private val worker=Executors.newSingleThreadExecutor()
    private var job:Future<*>?=null
    @Volatile private var generation=0
    private var queued:List<TmdbQuery> = emptyList()
    private var retryAt=0L
    private var loaded:LinkedHashMap<String,Entry>?=null
    private val entries get()=loaded ?: load().also {loaded=it}

    val consent get()=a.prefs.getBoolean("tmdb_images",false)
    private val credential get()=secrets.getString(credentialKey,null)?.let(::tmdbCredential)
    val hasKey get()=credential!=null
    /** For another TMDB reader of NOVA with its own consent. Never shown, never written elsewhere. */
    fun secret():String?=credential
    /** TMDB pictures are shown, and may be asked for. */
    val ready get()=consent && hasKey && !a.demo && !a.prefs.getBoolean("private",false)
    /** What the last exchange said of the credential: "ok", "refused" or "unreachable". Not kept. */
    var status:String?=null
        private set
    val busy get()=job?.isDone==false
    val found get()=entries.values.count {it.path.isNotEmpty()}

    fun enable(value:Boolean) {
        a.prefs.edit().putBoolean("tmdb_images",value).apply()
        if(!value) {forget();a.art.clearTmdb()} else retryAt=0
    }
    /** False when the text is not a TMDB credential. */
    fun key(text:String):Boolean {
        val value=tmdbCredential(text) ?: return false
        stop();secrets.edit().putString(credentialKey,value).apply();status=null;retryAt=0
        return true
    }
    fun eraseKey() {stop();secrets.edit().remove(credentialKey).apply();status=null}

    /** Erases every answer kept. */
    fun forget() {stop();loaded=LinkedHashMap();file.delete()}

    /** The viewer prefers the publisher's picture for this title. */
    fun refuse(p:NovaProgram) {
        val query=tmdbQuery(p) ?: return
        entries[query.mark]=Entry("",clock(),true,entries[query.mark]?.genres);save()
    }

    /** The genres of a series already looked up: nothing is asked here. */
    fun genres(p:NovaProgram):Set<String> {
        if(!consent || a.prefs.getBoolean("private",false)) return emptySet()
        return tmdbQuery(p)?.let {entries[it.mark]}?.takeIf {clock()-it.saved<tmdbLimitMs}?.genres.orEmpty()
    }

    fun enrich(p:NovaProgram):NovaProgram {
        val path=if(!ready) null else tmdbQuery(p)?.let {entries[it.mark]}
            ?.takeIf {it.path.isNotEmpty() && clock()-it.saved<tmdbLimitMs}?.path
        val hero=path?.let {TMDB_IMAGES+"original"+it}
        val card=path?.let {TMDB_IMAGES+"w780"+it}
        return if(p.textlessHero==hero && p.textlessCard==card) p else p.copy(textlessHero=hero,textlessCard=card)
    }

    private fun due(query:TmdbQuery):Boolean {
        val old=entries[query.mark] ?: return true
        val age=clock()-old.saved
        return if(old.refused) age>=tmdbLimitMs else old.genres==null || age !in 0 until if(old.path.isEmpty()) tmdbMissMs else tmdbKeepMs
    }

    private val start=Runnable {run()}
    /** The titles Home holds. Those without a recent answer are asked for, a moment after the page has loaded. */
    fun want(titles:List<NovaProgram>) {
        if(!ready || status=="refused") return
        // Kept even during a pass or a test of the key: it is looked at when that ends.
        queued=titles.mapNotNull(::tmdbQuery).distinctBy {it.mark}.filter(::due).take(tmdbPerPass)
        main.removeCallbacks(start)
        if(queued.isNotEmpty()) main.postDelayed(start,tmdbDelayMs)
    }

    private fun run() {
        val key=credential ?: return
        if(!ready || busy || !connected() || SystemClock.elapsedRealtime()<retryAt) return
        val list=queued.filter(::due);queued=emptyList()
        if(list.isEmpty()) return
        val token=++generation;val transport=source
        val language=if(a.resources.configuration.locales[0].language=="en") "en-US" else "fr-FR"
        job=worker.submit {
            var failure:Exception?=null
            for(query in list) {
                if(token!=generation) return@submit
                try {
                    val hit=tmdbMatch(transport.fetch("/search/"+query.kind,listOf("query" to query.title,"language" to language,"include_adult" to "false"),key),query)
                    val path=hit?.let {tmdbBackdrop(transport.fetch("/"+it.kind+"/"+it.id+"/images",listOf("include_image_language" to "null"),key))}
                    val genres=hit?.takeIf {it.kind=="tv"}?.genres.orEmpty()
                    main.post {if(token==generation) {entries.remove(query.mark);entries[query.mark]=Entry(path.orEmpty(),clock(),genres=genres)}}
                } catch(e:Exception) {failure=e;break}
            }
            val problem=failure
            main.post {if(token==generation) finish(problem)}
        }
    }

    private fun finish(problem:Exception?) {
        job=null
        status=when {
            problem==null -> "ok"
            problem is TmdbHttp && problem.code in listOf(401,403) -> "refused"
            else -> "unreachable"
        }
        if(problem!=null) retryAt=SystemClock.elapsedRealtime()+tmdbRetryMs
        save();a.tmdbChanged()
        if(problem==null && queued.isNotEmpty()) {main.removeCallbacks(start);main.postDelayed(start,tmdbDelayMs)}
    }

    /** One request that tells whether TMDB accepts the credential. */
    fun test() {
        val key=credential ?: return
        if(!consent || busy) return
        val token=++generation;val transport=source
        job=worker.submit {
            val problem=try {transport.fetch("/configuration",emptyList(),key);null} catch(e:Exception) {e}
            main.post {if(token==generation) {retryAt=0;finish(problem)}}
        }
    }

    fun stop() {
        main.removeCallbacks(start);queued=emptyList()
        generation++;job?.cancel(true);job=null
    }
    fun close() {stop();worker.shutdownNow()}

    private fun load():LinkedHashMap<String,Entry> {
        val map=LinkedHashMap<String,Entry>()
        runCatching {
            val root=JSONObject(String(file.readFully(),Charsets.UTF_8))
            for(mark in root.keys()) {
                val o=root.getJSONObject(mark);val path=o.optString("p")
                if(mark.matches(Regex("[0-9a-f]{64}")) && (path.isEmpty() || tmdbPath(path))) {
                    val kept=o.optJSONArray("g")?.let {g->(0 until minOf(g.length(),8)).map {g.optString(it)}.filter {it.matches(Regex("[0-9]{1,6}"))}.toSet()}
                    map[mark]=Entry(path,o.getLong("t"),o.optBoolean("r"),kept)
                }
            }
        }
        return map
    }
    private fun save() {
        val map=entries
        while(map.size>tmdbEntries) map.remove(map.entries.minBy {it.value.saved}.key)
        val root=JSONObject()
        for((mark,e) in map) root.put(mark,JSONObject().put("p",e.path).put("t",e.saved).apply {if(e.refused) put("r",true);e.genres?.let {put("g",JSONArray(it.toList()))}})
        runCatching {
            val out=file.startWrite()
            try {out.write(root.toString().toByteArray(Charsets.UTF_8));file.finishWrite(out)} catch(e:Exception) {file.failWrite(out);throw e}
        }
    }
}
