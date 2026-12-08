package dev.plume

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Exists only for the duration of a completed Watch Next read. [partial] marks a read where a resume channel
 * could not be read: its rows are missing, which says nothing about them.
 */
internal data class Publication(val rows:List<NovaProgram>, val dismissed:Set<String> = emptySet(), val eligible:List<NovaProgram> = rows, val candidates:List<NovaProgram> = eligible, val partial:Boolean=false) {
    // A title put on a watch list, by this profile or another, has not been watched to the end: it is kept.
    val ineligible=rows.filter {it.state==NovaProgram.State.COMPLETED || it.live || it.mediaType in 4..12}
        .mapNotNullTo(mutableSetOf()) {it.archiveKey}
    val episodeOffers=rows.filter {it.isEpisodeOffer && !it.live && it.mediaType !in 4..12}
    val signatures=rows.groupBy {it.pkg}.mapValues { (_,rows)->rows.associate { row->
            val id=mediaDigest(row.source.name+"/"+row.rowId.ifEmpty {row.stableKey})
            val fields=listOf(row.contentId,row.seriesId,row.title,row.season,row.episode,row.episodeTitle,row.position,row.duration,
                row.continueType,row.engaged,row.mediaType,row.live)
            id to mediaDigest(fields.joinToString {value->value?.let {it.toString().length.toString()+"#"+it} ?: "-"})
        } }
}

internal data class PublicationDelta(val previous:Int,val current:Int,val added:Int,val removed:Int,val updated:Int)

internal class PublicationComparison {
    private var previous:Map<String,Map<String,String>>?=null
    var refreshedAt=0L
        private set
    var hasComparison=false
        private set
    var latest=emptyMap<String,PublicationDelta>()
        private set
    var lastChange=emptyMap<String,PublicationDelta>()
        private set
    var changedAt=0L
        private set

    fun accept(publication:Publication,at:Long) {
        val current=publication.signatures
        val old=previous
        previous=current
        refreshedAt=at
        if(old==null) return
        hasComparison=true
        latest=(old.keys+current.keys).associateWith { pkg->
            val a=old[pkg].orEmpty();val b=current[pkg].orEmpty()
            PublicationDelta(a.size,b.size,(b.keys-a.keys).size,(a.keys-b.keys).size,b.count {(id,v)->id in a && v!=a[id]})
        }
        if(latest.values.any {it.added+it.removed+it.updated>0}) { lastChange=latest;changedAt=at }
    }

    fun clear(){previous=null;latest=emptyMap();lastChange=emptyMap();changedAt=0;refreshedAt=0;hasComparison=false}
}

internal class ObservedHistory(private val prefs:SharedPreferences,private val stills:NovaStills?=null) {
    val enabled get()=prefs.getBoolean("enabled",false)
    val days get()=prefs.getInt("days",if(enabled) 14 else 30).takeIf {it in DAYS} ?: 30
    val capacity get()=prefs.getInt("capacity",LIMIT).takeIf {it in CAPACITIES} ?: LIMIT
    @Volatile private var confirmedAt=prefs.getLong("saved",0)
    val savedAt get()=if(prefs.contains("entries")) confirmedAt else 0
    val removedCount get()=prefs.getInt("removals",0)
    var expiredCount=0
        private set

    private data class Entry(val key:String,val pkg:String,val title:String,val series:String?,val season:String?,val episode:String?,
                             val seen:Long,val activity:Long,val position:Long?,val duration:Long?,val resource:String?,val catalogue:String?,val offer:Boolean,
                             val first:Long,val episodeTitle:String?,val kind:Int?,val thumbnail:String?,val poster:String?,val posterAspect:Int?,val backdrop:String?) {
        fun card()=NovaProgram(pkg,key,title,NovaProgram.Source.WATCH_NEXT,season=season,episode=episode,observedAt=seen,observedOffer=offer,
            artwork=resource,engaged=activity,resume=publicPage(pkg,catalogue),episodeTitle=episodeTitle,
            thumbnail=thumbnail,poster=poster,posterAspect=posterAspect,backdrop=backdrop)
        fun json()=JSONObject().put("key",key).put("pkg",pkg).put("title",title).put("series",series)
            .put("season",season).put("episode",episode).put("seen",seen).put("activity",activity)
            .put("position",position).put("duration",duration).put("resource",resource).put("catalogue",catalogue).put("offer",offer)
            .put("first",first).put("episodeTitle",episodeTitle).put("kind",kind).put("thumbnail",thumbnail).put("poster",poster)
            .put("posterAspect",posterAspect).put("backdrop",backdrop)
    }

    private fun entries():List<Entry> = runCatching {
        val data=JSONArray(prefs.getString("entries","[]"))
        require(data.length()<=96)
        (0 until data.length()).map {index->
            val row=data.getJSONObject(index)
            fun optional(field:String)=if(row.has(field) && !row.isNull(field)) row.getString(field) else null
            val seen=row.getLong("seen")
            Entry(row.getString("key"),row.getString("pkg"),row.getString("title"),optional("series"),optional("season"),
                optional("episode"),seen,row.optLong("activity",seen),optional("position")?.toLongOrNull(),
                optional("duration")?.toLongOrNull(),optional("resource"),optional("catalogue"),row.optBoolean("offer",false),
                row.optLong("first",seen),optional("episodeTitle"),optional("kind")?.toIntOrNull(),optional("thumbnail"),
                optional("poster"),optional("posterAspect")?.toIntOrNull(),optional("backdrop"))
        }
    }.getOrDefault(emptyList())

    private fun save(entries:Collection<Entry>,now:Long=System.currentTimeMillis(),removed:Boolean=false) {
        // The picture copies follow the entries: a title that leaves the history leaves no picture behind.
        stills?.retain(entries.mapTo(HashSet()) {it.key})
        val encoded=if(entries.isEmpty()) null else JSONArray().apply {entries.forEach {put(it.json())}}.toString()
        if(encoded==prefs.getString("entries",null) && !removed) return
        val edit=prefs.edit().putString("entries",encoded).putLong("saved",now)
        if(removed) edit.putInt("removals",removedCount+1)
        edit.apply()
        // Queue a synchronous checkpoint off the UI thread. Report only completed writes.
        writer.execute {
            if(prefs.getLong("saved",0)==now && prefs.edit().commit()) confirmedAt=now
        }
    }
    fun enable(on:Boolean) {
        val edit=prefs.edit().putBoolean("enabled",on)
        if(!on) {confirmedAt=0;edit.remove("entries").remove("saved").remove("removals").remove("removed");stills?.clear()}
        else if(!enabled && !prefs.contains("days")) edit.putInt("days",30)
        edit.apply()
    }
    fun keep(days:Int) {
        require(days in DAYS)
        prefs.edit().putInt("days",days).apply()
        prune(emptySet(),System.currentTimeMillis())
    }
    fun resize(value:Int) {
        require(value in CAPACITIES)
        prefs.edit().putInt("capacity",value).apply()
        save(entries().take(value));saveRemovals(removals())
    }
    // A television clock may lag after a power cut until it synchronises: a record dated "later" is recent, not expired.
    private fun expired(stamp:Long,now:Long)=now-stamp>=days*86400000L
    fun prune(absent:Set<String>,now:Long) {
        saveRemovals(removals().filter {it.pkg !in absent && !expired(it.at,now)})
        save(entries().filter {it.pkg !in absent && !expired(it.seen,now)},now)
    }
    fun clear(){prefs.edit().remove("entries").remove("saved").remove("removals").remove("removed").apply();expiredCount=0;confirmedAt=0;stills?.clear()}
    // A publisher may replay the same snapshot. Keep a bounded, expiring deletion marker
    // until it supplies new engagement or a different playback position.
    private data class Removal(val key:String,val pkg:String,val at:Long,val activity:Long,val position:Long?)
    private fun removals():List<Removal> = runCatching {
        val data=JSONArray(prefs.getString("removed","[]"));require(data.length()<=96)
        (0 until data.length()).map {i->val o=data.getJSONObject(i)
            Removal(o.getString("key"),o.getString("pkg"),o.getLong("at"),o.getLong("activity"),
                if(o.has("position")) o.getLong("position") else null)
        }
    }.getOrDefault(emptyList())
    private fun saveRemovals(items:Collection<Removal>){
        val value=if(items.isEmpty()) null else JSONArray().apply {
            for(r in items.sortedByDescending {it.at}.take(capacity)) put(JSONObject().put("key",r.key).put("pkg",r.pkg)
                .put("at",r.at).put("activity",r.activity).put("position",r.position))
        }.toString()
        if(value!=prefs.getString("removed",null)) prefs.edit().putString("removed",value).apply()
    }
    fun forget(key:String){
        val old=entries()
        val entry=old.firstOrNull {it.key==key} ?: return
        saveRemovals(removals().filterNot {it.key==key}+Removal(key,entry.pkg,System.currentTimeMillis(),entry.activity,entry.position))
        save(old.filterNot {it.key==key},removed=true)
    }
    fun uninstall(pkg:String){if(enabled) {
        save(entries().filterNot {it.pkg==pkg});saveRemovals(removals().filterNot {it.pkg==pkg})
    }}
    fun counts()=entries().groupingBy {it.pkg}.eachCount()
    /** Every title kept, for the genres of what was watched. Nothing leaves the TV from here. */
    fun all():List<NovaProgram> = if(enabled) entries().map {it.card()} else emptyList()
    fun packages():Set<String> = if(enabled) counts().keys+removals().map {it.pkg} else emptySet()

    private fun seriesKey(p:NovaProgram)=p.seriesId?.takeIf(String::isNotBlank)?.let {mediaDigest(p.pkg+"/"+it)}
    private fun supersedes(next:NovaProgram,old:Entry):Boolean {
        if(!next.isEpisodeOffer || old.series==null || old.series!=seriesKey(next)) return false
        val oldEpisode=old.episode?.toIntOrNull() ?: return false
        val newEpisode=next.episode?.toIntOrNull() ?: return false
        if(old.season==next.season) return newEpisode>oldEpisode
        val oldSeason=old.season?.toIntOrNull() ?: return false
        val newSeason=next.season?.toIntOrNull() ?: return false
        return newSeason>oldSeason
    }

    fun merge(feed:NovaFeed,hidden:Set<String>,absent:Set<String>,limit:Int,now:Long):List<NovaProgram> {
        val live=feed.items
        // Only the loss of the Watch Next authority erases: one refused preview channel is not a withdrawn permission.
        if(feed.watchAccess==ListingStatus.RESTRICTED || feed.status==ListingStatus.PRIVATE) {clear();return live}
        if(!enabled) return live
        val publication=feed.publication
        val published=publication?.candidates?.mapNotNullTo(mutableSetOf()) {it.archiveKey}.orEmpty()
        val invalid=publication?.ineligible.orEmpty()
        val dismissed=publication?.dismissed.orEmpty()
        // While an episode of a series is published as in progress, an offer of a later one is only pending, as on
        // screen: it neither replaces the resume point nor enters the history.
        val playing=publication?.candidates.orEmpty().filter {it.state==NovaProgram.State.IN_PROGRESS}.mapNotNullTo(mutableSetOf(),::seriesKey)
        fun pending(p:NovaProgram)=p.isEpisodeOffer && seriesKey(p)?.let {it in playing}==true
        val next=publication?.episodeOffers.orEmpty().filterNot(::pending).groupBy(::seriesKey)
        fun replaced(e:Entry)=next[e.series].orEmpty().any {supersedes(it,e)}
        val markers=removals().filter {it.pkg !in absent && !expired(it.at,now)}
            .associateByTo(linkedMapOf()) {it.key}
        val old=entries()
        expiredCount=old.count {expired(it.seen,now)}
        val records=old.filter {e->!expired(e.seen,now) && e.pkg !in absent &&
            e.key !in markers && e.key !in hidden && e.key !in invalid && e.key !in dismissed && !replaced(e)
        }.associateByTo(linkedMapOf()) {it.key}
        for(p in publication?.candidates.orEmpty()) {
            if(p.source==NovaProgram.Source.DEMO || (p.state!=NovaProgram.State.IN_PROGRESS && !p.isEpisodeOffer) ||
                p.pkg in absent || p.source==NovaProgram.Source.CHANNEL && (p.position ?: 0)<=0 || pending(p)) continue
            val key=p.archiveKey ?: continue
            if(p.hiddenKey in hidden || key in hidden || key in dismissed || key in invalid) continue
            val previous=records[key]
            val stamp=p.engaged?.let {if(it in 1..99_999_999_999L) it*1000 else it}?.takeIf {it in 1..now}
            val marker=markers[key]
            if(marker!=null){
                val advanced=stamp!=null && stamp>marker.activity || p.position!=null && p.position!=marker.position
                if(!advanced) continue
                markers.remove(key)
            }
            val activity=stamp ?: if(previous!=null && previous.position==p.position && previous.duration==p.duration) previous.activity else now
            val resource=p.images(true).firstOrNull {it.startsWith("android.resource://"+p.pkg+"/") &&
                it.substringAfter(p.pkg+"/").matches(Regex("(drawable/[A-Za-z0-9_]{1,90}|[0-9]{1,10})"))}
            // The freshest publication wins; what it leaves out keeps its last observed value.
            val poster=keptImage(p.poster)
            val entry=Entry(key,p.pkg,p.title.take(240),seriesKey(p),p.season?.take(24),p.episode?.take(24),now,activity,
                p.position?.takeIf {it>=0},p.duration?.takeIf {it>0},resource ?: previous?.resource,catalogueId(p) ?: previous?.catalogue?.takeIf {p.resume.isNullOrBlank()},p.isEpisodeOffer,
                previous?.first ?: now,p.episodeTitle?.take(240) ?: previous?.episodeTitle,p.continueType,
                keptImage(p.thumbnail) ?: previous?.thumbnail,poster ?: previous?.poster,if(poster!=null) p.posterAspect else previous?.posterAspect,
                keptImage(p.backdrop) ?: previous?.backdrop)
            if(!replaced(entry)) records[key]=entry
        }
        val bounded=records.values.sortedByDescending {it.activity}.take(capacity)
        saveRemovals(markers.values)
        save(bounded,now)
        val read=publication?.eligible.orEmpty().filter {it.hiddenKey !in hidden && it.pkg !in absent}.take(maxOf(limit,capacity))
        // A partial read keeps beside it what the screen still holds from the channel that failed.
        val current=when {
            publication==null -> live
            publication.partial -> (read+live.filter {it.observedAt==null}).distinctBy {it.stableKey}
            else -> read
        }
        val visible=current.mapNotNullTo(mutableSetOf()) {it.archiveKey}
        return current+bounded.filter {it.key !in published && it.key !in visible}.map {it.card()}
    }
    companion object {
        private val writer=java.util.concurrent.Executors.newSingleThreadExecutor()
        const val LIMIT=48
        val DAYS=listOf(7,14,30,90)
        val CAPACITIES=listOf(24,48,96)
        /**
         * A publisher image address worth keeping for the card of a withdrawn title: plain HTTPS, with nothing
         * that looks like a signature or a session. A playback link is never kept.
         */
        internal fun keptImage(url:String?):String? {
            if(url==null || url.length>500) return null
            val uri=runCatching {java.net.URI(url)}.getOrNull() ?: return null
            if(uri.scheme!="https" || uri.host.isNullOrBlank() || uri.rawUserInfo!=null || uri.rawQuery!=null || uri.rawFragment!=null) return null
            val path=uri.rawPath.orEmpty()
            return url.takeIf {!path.contains('=') && !path.contains("%3d",true) && !path.contains("token",true) && !path.contains("signature",true)}
        }
        // Store only public catalogue numbers from unambiguous publisher pages, never the received URL.
        private fun publicPage(pkg:String,id:String?):String?=when {
            id==null -> null
            pkg==preferredPackages[0] && id.matches(Regex("[0-9]{1,12}")) -> "https://www.netflix.com/title/"+id
            pkg==preferredPackages[1] && id.matches(Regex("[A-Z0-9]{10}")) -> "https://www.primevideo.com/detail/"+id
            else -> null
        }
        private fun catalogueId(p:NovaProgram):String? {
            val url=p.resume ?: return null
            val id=url.substringAfterLast('/')
            return id.takeIf {url==publicPage(p.pkg,id)}
        }
    }
}
