package dev.plume

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.AtomicFile
import dev.plume.discover.*
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.Future
import org.json.JSONObject

/** What the household typed in the setup form, before it is saved. */
internal class DiscoverDraft(val names:Array<String>,val profiles:Array<MutableMap<ProviderId,String>>)

/**
 * NOVA Discover on the TV. Optional and off by default. What it keeps of the household is in one file that no backup
 * and no settings transfer carries. It reads what providers published in the foreground (the same rows Home shows),
 * keeps them apart as unattributed, and moves one to a member only when the household says so. The Discover tab does
 * not depend on those members: its series come from TMDB only with its own agreement and the household's own key (see
 * [DiscoverFeed]), and are sorted on the TV by the genres of what was watched.
 */
internal class NovaDiscover(private val a:NovaHomeActivity) {
    private val file by lazy {File(a.noBackupFilesDir,"discover.json")}
    private var held:DiscoverData?=null
    var draft:DiscoverDraft?=null
    val enabled get()=a.prefs.getBoolean("discover",false)
    val data:DiscoverData get()=held ?: DiscoverFile.load(file).also {held=it}
    val household get()=data.household
    /** Moves with every change the page must show. */
    var revision=0
        private set
    fun save() {revision++;runCatching {DiscoverFile.save(file,data)}}

    fun enable(on:Boolean) {a.prefs.edit().putBoolean("discover",on).apply()}
    /** Removes the files and everything in memory. */
    fun eraseAll() {DiscoverFile.erase(file);held=DiscoverData();draft=null;allowSeries(false);revision++}

    // The series offered.
    var source:TmdbSource=HttpsTmdb
    var connected:()->Boolean={!a.offline}
    /** TMDB pictures: allowed by the same agreement as the lists, kept in the TMDB picture cache. */
    var pictures:(String,Int,(Bitmap?)->Unit)->Unit={url,target,apply->a.art.load(url,"nova.discover",true,target,apply)}
    var clock:()->Long={System.currentTimeMillis()}
    private val poolFile get()=AtomicFile(File(a.noBackupFilesDir,"discover-catalog.json"))
    private val main=Handler(Looper.getMainLooper())
    private val worker by lazy {Executors.newSingleThreadExecutor {Thread(it,"nova-discover").apply {isDaemon=true}}}
    private var job:Future<*>?=null
    private var generation=0
    private var poolRead=false
    private var kept:DiscoverPool?=null
    /** Set by the header tab, so that Back from the household form returns to it. */
    var returnToTab=false
    /** The row and card of the tab the focus was last on, for a rebuild that lost the card. */
    var place:Pair<String,Int>?=null
    /** "refused" or "unreachable" after a search that failed. Not kept. */
    var problem:String?=null
        private set
    val searching get()=job!=null
    val seriesAllowed get()=a.prefs.getBoolean("discover_tmdb",false)
    private val private get()=a.prefs.getBoolean("private",false)
    /** The demonstration never reaches the network: only a source given by a test answers there. */
    private val offlineOnly get()=a.demo && source===HttpsTmdb

    fun allowSeries(on:Boolean) {
        a.prefs.edit().putBoolean("discover_tmdb",on).apply();problem=null
        if(!on) {stop();kept=null;poolRead=true;poolFile.delete()}
        revision++
    }
    /** The series kept from the last search, while TMDB's terms allow them to be kept. */
    fun pool():DiscoverPool? {
        if(!seriesAllowed || private) return null
        if(!poolRead) {
            poolRead=true
            kept=runCatching {DiscoverFeed.read(JSONObject(String(poolFile.readFully(),Charsets.UTF_8)))}.getOrNull()
        }
        return kept?.takeIf {clock()-it.at in 0 until DiscoverFeed.LIMIT_MS}
    }
    /** Reads the kept lists off the screen's thread while Home is idle, so that opening the tab does not wait for it. */
    fun prepare() {
        if(poolRead || !seriesAllowed || private) return
        val file=poolFile
        worker.execute {
            val found=runCatching {DiscoverFeed.read(JSONObject(String(file.readFully(),Charsets.UTF_8))).also {p->p.items.forEach {it.names}}}.getOrNull()
            main.post {if(!poolRead) {kept=found;poolRead=true}}
        }
    }
    private val region get()=a.resources.configuration.locales[0].country.takeIf {it.matches(Regex("[A-Z]{2}"))} ?: "FR"
    private val language get()=if(a.resources.configuration.locales[0].language=="en") "en-US" else "fr-FR"

    /** Called while the page is on screen: searches again when the lists are a day old, once per visit after a failure. */
    fun refresh(force:Boolean=false) {
        if(!seriesAllowed || private || offlineOnly || searching || !connected()) return
        val key=a.tmdb.secret() ?: return
        if(!force) {
            if(problem!=null) return
            val old=pool()
            if(old!=null && old.language==language && old.region==region && clock()-old.at<DiscoverFeed.FRESH_MS) return
        }
        problem=null
        val token=++generation;val transport=source;val region=region;val language=language
        job=worker.submit {
            val answers=mutableListOf<Pair<FeedRequest,List<PoolTitle>>>()
            var failure:Exception?=null
            for(request in DiscoverFeed.requests(region,language)) {
                if(Thread.currentThread().isInterrupted) return@submit
                try {answers+=request to DiscoverFeed.parse(transport.fetch(request.path,request.query,key))}
                catch(e:Exception) {failure=e;break}
            }
            val error=failure
            main.post {if(token==generation) finish(error,answers,region,language)}
        }
        revision++
    }
    private fun finish(error:Exception?,answers:List<Pair<FeedRequest,List<PoolTitle>>>,region:String,language:String) {
        job=null
        if(error==null) {
            val found=DiscoverFeed.merge(answers,clock(),region,language)
            kept=found;poolRead=true
            runCatching {
                val file=poolFile;val out=file.startWrite()
                try {out.write(DiscoverFeed.write(found).toString().toByteArray(Charsets.UTF_8));file.finishWrite(out)} catch(e:Exception) {file.failWrite(out);throw e}
            }
        } else problem=if(error is TmdbHttp && error.code in listOf(401,403)) "refused" else "unreachable"
        revision++
        a.discoverChanged()
    }
    fun forgetProblem() {problem=null;revision++}
    fun stop() {
        generation++;job?.cancel(true)
        if(job!=null) {job=null;revision++}
    }
    fun close() {stop();worker.shutdownNow()}

    // What the tab builds its rows from. It is read here and sent nowhere.
    /** What the local history kept and what Home holds now. */
    var programs:()->List<NovaProgram> = {a.history.all()+a.feed.items}
    private val hiddenMark="series:"
    /** The genres of each series of the lists, by name; made once for each set of lists. */
    private var named:Pair<DiscoverPool,Map<String,Set<String>>>?=null
    private fun genresByName():Map<String,Set<String>> {
        val found=pool() ?: return emptyMap()
        named?.takeIf {it.first===found}?.let {return it.second}
        val map=HashMap<String,Set<String>>()
        for(p in found.items) for(n in p.names) map.putIfAbsent(n,p.title.genres)
        named=found to map
        return map
    }
    /** Series the household watched or marked as seen, most recent first. The genres of a publication come from the
     *  catalogue, or from the answer TMDB already gave for the textless backdrop of that title. */
    fun watched():List<WatchedSeries> {
        if(private) return emptyList()
        val byName=genresByName()
        val published=programs().filter {it.source!=NovaProgram.Source.DEMO && it.source!=NovaProgram.Source.SHORTCUT && !it.live && it.mediaType!=0}
            .map {p->
                // A title with no sign of being a series is only taken when TMDB says it is one.
                val series=p.episode!=null || p.season!=null || p.seriesId!=null || p.mediaType in 1..3
                val genres=a.tmdb.genres(p).ifEmpty {if(series) byName[normalizedTitle(p.title)].orEmpty() else emptySet()}
                (p.observedAt ?: p.engaged ?: 0L) to WatchedSeries(p.title,genres)
            }
        return (published+data.seen.map {it.at to WatchedSeries(it.name,it.genres)})
            .sortedByDescending {it.first}.map {it.second}
            .groupBy {normalizedTitle(it.name)}.values
            .map {same->same.firstOrNull {it.genres.isNotEmpty()} ?: same.first()}
    }
    fun rows():List<DiscoverRow> {
        val found=pool() ?: return emptyList()
        val watched=watched()
        val hidden=data.ignored.filter {it.startsWith(hiddenMark)}.map {it.removePrefix(hiddenMark)}.toSet()+data.seen.map {it.id}
        return DiscoverRows.build(found,watched,watched.map {normalizedTitle(it.name)}.toSet(),hidden)
    }
    fun hide(t:PoolTitle) {data.ignored+=hiddenMark+t.title.id.key;save()}
    val hiddenCount get()=data.ignored.count {it.startsWith(hiddenMark)}
    fun showHidden() {data.ignored.removeAll {it.startsWith(hiddenMark)};save()}
    fun markSeen(t:PoolTitle) {
        val id=t.title.id.key
        data.seen.removeAll {it.id==id}
        data.seen+=SeenSeries(id,t.title.display,t.title.genres,clock())
        while(data.seen.size>MAX_SEEN) data.seen.removeAt(0)
        save()
    }
    val seenCount get()=data.seen.size
    fun forgetSeen() {data.seen.clear();save()}

    fun eraseMember(member:MemberId) {data.store.deleteMember(member);save()}

    fun providerOf(pkg:String):ProviderId? = when(pkg) {
        "com.netflix.ninja"->ProviderId.NETFLIX
        "com.amazon.amazonvideo.livingroom"->ProviderId.PRIME
        else->null
    }

    /** The current selection, kept only while it still names someone. */
    fun selected():String {
        val h=household ?: return "ensemble"
        val s=data.selected
        return if(s=="ensemble" || s=="inbox" || h.members.any {it.id.value==s}) s!! else h.members.first().id.value
    }
    fun select(value:String) {data.selected=value;save()}

    fun title(id:ContentId)=data.catalog.title(id)?.display ?: id.key

    /** Provider rows that Home read are kept apart. Nothing is assigned: a Watch Next row names no profile. */
    fun observe(items:List<NovaProgram>,now:Long=System.currentTimeMillis()):Int {
        if(!enabled || household==null) return 0
        var added=0
        for(p in items) {
            if(data.store.unattributed().size>=MAX_APART) break
            val provider=providerOf(p.pkg) ?: continue
            val digest=mediaDigest(p.stableKey).take(32)
            val id="obs-"+provider.value+"-"+digest.take(24)
            if(id in data.ignored || data.store.knows(id)) continue
            val kind=when {p.episode!=null->ContentKind.EPISODE;p.seriesId!=null->ContentKind.SERIES;else->ContentKind.MOVIE}
            val content=ContentId("nova",kind,digest)
            val name=if(p.episode!=null && p.season!=null) p.title+" · S"+p.season+"E"+p.episode else p.title
            if(p.title.isBlank()) continue
            val progress=if(p.duration!=null && p.duration>0 && p.position!=null) (p.position.toFloat()/p.duration).coerceIn(0f,1f) else null
            data.catalog.put(Title(content,name.take(120),releaseYear=p.year?.toIntOrNull()))
            data.store.recordUnattributed(Attributor.observe(id,content,p.observedAt ?: p.engaged ?: now,progress,ObservationContext(provider)))
            added++
        }
        if(added>0) save()
        return added
    }

    fun assign(eventId:String,to:MemberId?,shared:Boolean) {data.store.reassign(eventId,to,shared);save()}
    fun ignore(eventId:String) {data.store.discard(eventId);data.ignored+=eventId;save()}
    /** Corrects a title given to the wrong member. */
    fun move(eventId:String,from:MemberId,to:MemberId?,shared:Boolean=false) {data.store.correct(eventId,from,to,shared);save()}

    fun saveHousehold(names:List<String>,profiles:List<Map<ProviderId,String>>) {
        data.household=HouseholdSetup.build(names,profiles,data.household,System.currentTimeMillis())
        data.selected=data.household!!.members.first().id.value
        draft=null;save()
    }

    companion object {const val MAX_APART=200;const val MAX_SEEN=500}
}
