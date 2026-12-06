package dev.plume.discover

/**
 * Storage boundaries. A member's data is reached through [DiscoverStore.open] and only through it, with the member's
 * identifier. No call returns the data of two members at once. Events that nobody owns are kept apart.
 * This release holds the data in memory. A file store, outside backups and outside the settings transfer, is the
 * next step.
 */
internal interface MemberData {
    val member:MemberId
    fun events():List<ViewingEvent>
    /** Accepts only an event that counts for this member. Returns false for a duplicate. */
    fun record(event:ViewingEvent):Boolean
    fun ratings():Map<ContentId,Int>
    /** 1 to 5. */
    fun rate(content:ContentId,stars:Int)
    fun watchlist():Set<ContentId>
    fun watchlist(content:ContentId,on:Boolean)
    fun excluded():Set<ContentId>
    fun exclude(content:ContentId,on:Boolean)
    /** Removes the events an import created. Returns how many. */
    fun deleteImport(importId:String):Int
    /** Removes everything of this member, and only this member's. */
    fun deleteAll()
}

internal interface DiscoverStore {
    fun open(member:MemberId):MemberData
    /** Events nobody can be shown to own: unknown, shared, intended. Never read by a recommendation. */
    fun unattributed():List<ViewingEvent>
    fun recordUnattributed(event:ViewingEvent)
    /** The household corrects an event. It leaves the unattributed list and enters one member's data, or stays apart. */
    fun reassign(eventId:String,to:MemberId?,shared:Boolean=false):Boolean
    /** Corrects an event wrongly given to a member: to the other member, to the household, or back to nobody. */
    fun correct(eventId:String,from:MemberId,to:MemberId?,shared:Boolean=false):Boolean
    fun deleteMember(member:MemberId)
    /** The household chooses to ignore an event nobody owns: it leaves the list. */
    fun discard(eventId:String):Boolean
    /** True when the event is held anywhere: apart or in a member's data. */
    fun knows(eventId:String):Boolean
    fun dump():StoreDump
    fun restore(dump:StoreDump)
}

internal class MemberDump(val events:List<ViewingEvent>,val ratings:Map<ContentId,Int>,val watchlist:Set<ContentId>,val excluded:Set<ContentId>)
/** The whole content of a store, for writing it down and reading it back. */
internal class StoreDump(val members:Map<MemberId,MemberDump>,val apart:List<ViewingEvent>)

/** Events are the same viewing when they name the same content, provider and day. */
internal fun dedupeKey(e:ViewingEvent)=listOf(e.content.toString(),e.provider?.value ?: "-",(e.at/86_400_000L).toString()).joinToString("|")

internal class MemoryDiscoverStore:DiscoverStore {
    private class Partition(override val member:MemberId):MemberData {
        val log=mutableListOf<ViewingEvent>()
        val stars=linkedMapOf<ContentId,Int>()
        val wanted=linkedSetOf<ContentId>()
        val barred=linkedSetOf<ContentId>()
        override fun events()=log.toList()
        override fun record(event:ViewingEvent):Boolean {
            require(event.member==member && event.attribution.countsForRecommendations) { "This event is not this member's" }
            if(log.any {it.id==event.id || dedupeKey(it)==dedupeKey(event)}) return false
            log+=event;return true
        }
        override fun ratings()=stars.toMap()
        override fun rate(content:ContentId,stars:Int) {require(stars in 1..5);this.stars[content]=stars}
        override fun watchlist()=wanted.toSet()
        override fun watchlist(content:ContentId,on:Boolean) {if(on) wanted+=content else wanted-=content}
        override fun excluded()=barred.toSet()
        override fun exclude(content:ContentId,on:Boolean) {if(on) barred+=content else barred-=content}
        fun take(eventId:String):ViewingEvent? {val e=log.firstOrNull {it.id==eventId} ?: return null;log.remove(e);return e}
        override fun deleteImport(importId:String):Int {val n=log.count {it.importId==importId};log.removeAll {it.importId==importId};return n}
        override fun deleteAll() {log.clear();stars.clear();wanted.clear();barred.clear()}
    }
    private val partitions=linkedMapOf<MemberId,Partition>()
    private val apart=mutableListOf<ViewingEvent>()
    override fun open(member:MemberId):MemberData=partitions.getOrPut(member) {Partition(member)}
    override fun unattributed()=apart.toList()
    override fun recordUnattributed(event:ViewingEvent) {
        require(!event.attribution.countsForRecommendations) { "A counting event belongs to a member" }
        if(apart.none {it.id==event.id}) apart+=event
    }
    override fun reassign(eventId:String,to:MemberId?,shared:Boolean):Boolean {
        val event=apart.firstOrNull {it.id==eventId} ?: return false
        val moved=Attributor.reassign(event,to,shared)
        apart.remove(event)
        if(moved.member!=null) (open(moved.member) as Partition).record(moved) else apart+=moved
        return true
    }
    override fun correct(eventId:String,from:MemberId,to:MemberId?,shared:Boolean):Boolean {
        val event=(open(from) as Partition).take(eventId) ?: return false
        val moved=Attributor.reassign(event,to,shared)
        if(moved.member!=null) (open(moved.member) as Partition).record(moved) else apart+=moved
        return true
    }
    override fun deleteMember(member:MemberId) {partitions.remove(member)?.deleteAll()}
    override fun discard(eventId:String)=apart.removeAll {it.id==eventId}
    override fun knows(eventId:String)=apart.any {it.id==eventId} || partitions.values.any {p->p.log.any {it.id==eventId}}
    override fun dump()=StoreDump(partitions.mapValues {(_,p)->MemberDump(p.log.toList(),p.stars.toMap(),p.wanted.toSet(),p.barred.toSet())},apart.toList())
    override fun restore(dump:StoreDump) {
        partitions.clear();apart.clear()
        for((member,x) in dump.members) partitions[member]=Partition(member).also {p->p.log+=x.events;p.stars+=x.ratings;p.wanted+=x.watchlist;p.barred+=x.excluded}
        apart+=dump.apart
    }
}
