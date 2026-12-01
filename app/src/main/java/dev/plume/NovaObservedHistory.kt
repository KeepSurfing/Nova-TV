package dev.plume

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Exists only for the duration of a completed provider read. */
internal data class Publication(val rows:List<NovaProgram>, val dismissed:Set<String> = emptySet()) {
    val published=rows.mapTo(mutableSetOf()) {it.hiddenKey}
    val ineligible=rows.filter {it.state!=NovaProgram.State.IN_PROGRESS || it.live || it.mediaType in 4..12}
        .mapTo(mutableSetOf()) {it.hiddenKey}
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

internal class ObservedHistory(private val prefs:SharedPreferences) {
    val enabled get()=prefs.getBoolean("enabled",false)
    val days get()=prefs.getInt("days",14).takeIf {it in setOf(7,14,30)} ?: 14

    private data class Entry(val key:String,val pkg:String,val title:String,val series:String?,val season:String?,val episode:String?,val seen:Long) {
        fun card()=NovaProgram(pkg,key,title,NovaProgram.Source.WATCH_NEXT,season=season,episode=episode,observedAt=seen)
        fun json()=JSONObject().put("key",key).put("pkg",pkg).put("title",title).put("series",series)
            .put("season",season).put("episode",episode).put("seen",seen)
    }

    private fun entries():List<Entry> = runCatching {
        val data=JSONArray(prefs.getString("entries","[]"))
        require(data.length()<=LIMIT)
        (0 until data.length()).map {index->
            val row=data.getJSONObject(index)
            fun optional(field:String)=if(row.has(field) && !row.isNull(field)) row.getString(field) else null
            Entry(row.getString("key"),row.getString("pkg"),row.getString("title"),optional("series"),
                optional("season"),optional("episode"),row.getLong("seen"))
        }
    }.getOrDefault(emptyList())

    private fun save(entries:Collection<Entry>) {
        if(entries.isEmpty()){clear();return}
        val encoded=JSONArray().apply {entries.forEach {put(it.json())}}.toString()
        if(encoded!=prefs.getString("entries",null)) prefs.edit().putString("entries",encoded).apply()
    }
    fun enable(on:Boolean) {
        val edit=prefs.edit().putBoolean("enabled",on)
        if(!on) edit.remove("entries")
        edit.apply()
    }
    fun keep(days:Int) {
        require(days in setOf(7,14,30))
        prefs.edit().putInt("days",days).apply()
        prune(emptySet(),System.currentTimeMillis())
    }
    fun prune(absent:Set<String>,now:Long) {
        save(entries().filter {it.pkg !in absent && now-it.seen in 0 until days*86400000L})
    }
    fun clear(){prefs.edit().remove("entries").apply()}
    fun forget(key:String){save(entries().filterNot {it.key==key})}
    fun uninstall(pkg:String){if(enabled) save(entries().filterNot {it.pkg==pkg})}
    fun packages():Set<String> = if(enabled) entries().map {it.pkg}.toSet() else emptySet()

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
        if(feed.access==ListingStatus.RESTRICTED || feed.watchAccess==ListingStatus.RESTRICTED || feed.status==ListingStatus.PRIVATE) {clear();return live}
        if(!enabled) return live
        val publication=feed.publication
        val published=publication?.published.orEmpty()
        val invalid=publication?.ineligible.orEmpty()
        val next=publication?.episodeOffers.orEmpty()
        val dismissed=publication?.dismissed.orEmpty()
        val records=entries().filter {e->now-e.seen in 0 until days*86400000L && e.pkg !in absent &&
            e.key !in hidden && e.key !in invalid && e.key !in dismissed && next.none {supersedes(it,e)}
        }.associateByTo(linkedMapOf()) {it.key}
        if(publication!=null) for(p in live) {
            if(p.source==NovaProgram.Source.DEMO || p.state!=NovaProgram.State.IN_PROGRESS || p.contentId.isNullOrBlank() ||
                p.pkg in absent) continue
            val key=p.hiddenKey
            if(key in hidden || key in dismissed || key in invalid) continue
            val entry=Entry(key,p.pkg,p.title.take(240),seriesKey(p),p.season?.take(24),p.episode?.take(24),now)
            if(next.none {supersedes(it,entry)}) records[key]=entry
        }
        val bounded=records.values.sortedByDescending {it.seen}.take(LIMIT)
        save(bounded)
        if(publication==null) return live
        return live+bounded.asSequence().filter {it.key !in published}.take((limit-live.size).coerceAtLeast(0)).map {it.card()}.toList()
    }
    companion object { const val LIMIT=48 }
}
