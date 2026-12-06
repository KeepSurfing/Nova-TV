package dev.plume

import dev.plume.discover.*
import java.io.File

/** What the household typed in the setup form, before it is saved. */
internal class DiscoverDraft(val names:Array<String>,val profiles:Array<MutableMap<ProviderId,String>>)

/**
 * NOVA Discover on the TV. Optional and off by default. Everything it keeps is in one file that no backup and no
 * settings transfer carries. It reads what providers published in the foreground (the same rows Home shows), keeps
 * them apart as unattributed, and moves one to a member only when the household says so.
 */
internal class NovaDiscover(private val a:NovaHomeActivity) {
    private val file by lazy {File(a.noBackupFilesDir,"discover.json")}
    private var held:DiscoverData?=null
    var draft:DiscoverDraft?=null
    val enabled get()=a.prefs.getBoolean("discover",false)
    val data:DiscoverData get()=held ?: DiscoverFile.load(file).also {held=it}
    val household get()=data.household
    fun save() {runCatching {DiscoverFile.save(file,data)}}

    fun enable(on:Boolean) {a.prefs.edit().putBoolean("discover",on).apply()}
    /** Removes the file and everything in memory. */
    fun eraseAll() {DiscoverFile.erase(file);held=DiscoverData();draft=null}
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

    companion object {const val MAX_APART=200}
}
