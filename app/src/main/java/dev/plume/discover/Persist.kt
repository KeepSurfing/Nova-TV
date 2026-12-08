package dev.plume.discover

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Everything Discover keeps. It is written to one file that no backup and no settings transfer carries. */
/** A series the household says it has already seen: no longer offered, and its genres count as watched. */
internal class SeenSeries(val id:String,val name:String,val genres:Set<String>,val at:Long)

internal class DiscoverData(
    var household:Household? = null,
    val store:MemoryDiscoverStore = MemoryDiscoverStore(),
    val catalog:MemoryCatalog = MemoryCatalog(),
    /** The identity last chosen on the Discover screen: a member identifier or "ensemble". */
    var selected:String? = null,
    /** Contents the household chose to ignore: they are not offered again for attribution. */
    val ignored:LinkedHashSet<String> = linkedSetOf(),
    /** Oldest first. */
    val seen:MutableList<SeenSeries> = mutableListOf(),
)

internal object DiscoverFile {
    const val VERSION=1

    fun erase(file:File) {file.delete();File(file.path+".tmp").delete()}

    /** A missing, unreadable or newer file gives an empty state: Discover never stops the launcher. */
    fun load(file:File):DiscoverData {
        if(!file.isFile || file.length()>8L*1024*1024) return DiscoverData()
        return runCatching {read(JSONObject(file.readText()))}.getOrElse {DiscoverData()}
    }

    /** Written beside, then renamed: a power cut leaves the former file whole. */
    fun save(file:File,data:DiscoverData) {
        val tmp=File(file.path+".tmp")
        tmp.writeText(write(data).toString())
        if(!tmp.renameTo(file)) {file.delete();tmp.renameTo(file)}
    }

    private fun content(text:String):ContentId {
        val (source,kind,key)=text.split(':',limit=3)
        return ContentId(source,ContentKind.valueOf(kind.uppercase()),key)
    }
    private fun strings(a:JSONArray?)=(0 until (a?.length() ?: 0)).map {a!!.getString(it)}
    private fun event(o:JSONObject)=ViewingEvent(o.getString("id"),content(o.getString("c")),o.optString("p").takeIf {it.isNotEmpty()}?.let(::ProviderId),o.getLong("t"),
        EventKind.valueOf(o.getString("k")),if(o.has("pr")) o.getDouble("pr").toFloat() else null,if(o.has("cm")) o.getBoolean("cm") else null,
        Attribution.valueOf(o.getString("a")),o.optString("m").takeIf {it.isNotEmpty()}?.let(::MemberId),o.optString("i").takeIf {it.isNotEmpty()}?.let(::MemberId),
        o.optString("im").takeIf {it.isNotEmpty()})
    private fun encode(e:ViewingEvent)=JSONObject().put("id",e.id).put("c",e.content.toString()).put("t",e.at).put("k",e.kind.name).put("a",e.attribution.name).apply {
        e.provider?.let {put("p",it.value)};e.progress?.let {put("pr",it.toDouble())};e.completed?.let {put("cm",it)}
        e.member?.let {put("m",it.value)};e.intendedMember?.let {put("i",it.value)};e.importId?.let {put("im",it)}
    }

    fun write(d:DiscoverData):JSONObject {
        val root=JSONObject().put("v",VERSION)
        d.selected?.let {root.put("selected",it)}
        d.household?.let {h->
            root.put("members",JSONArray(h.members.map {JSONObject().put("id",it.id.value).put("name",it.displayName).put("at",it.createdAt).put("rewatch",it.preferences.allowRewatch)
                .put("liked",JSONArray(it.preferences.likedGenres.toList())).put("avoided",JSONArray(it.preferences.avoidedGenres.toList()))}))
            root.put("accounts",JSONArray(h.accounts.map {JSONObject().put("ref",it.ref.value).put("provider",it.provider.value).put("alias",it.alias)}))
            root.put("bindings",JSONArray(h.bindings.map {b->JSONObject().put("acc",b.account.value).put("label",b.profileLabel).put("members",JSONArray(b.members.map {it.value}))
                .put("status",b.status.name).put("ver",b.verification.name).put("c",b.createdAt).put("u",b.updatedAt).apply {b.providerProfileId?.let {put("pid",it)}}}))
        }
        root.put("titles",JSONArray(d.catalog.titles().map {t->JSONObject().put("id",t.id.toString()).put("name",t.originalTitle).apply {
            t.releaseYear?.let {put("y",it)};t.localizedTitle?.let {put("local",it)};if(t.genres.isNotEmpty()) put("g",JSONArray(t.genres.toList()))
        }}))
        val dump=d.store.dump()
        root.put("people",JSONArray(dump.members.map {(m,x)->JSONObject().put("id",m.value).put("events",JSONArray(x.events.map(::encode)))
            .put("ratings",JSONObject().apply {x.ratings.forEach {(c,s)->put(c.toString(),s)}})
            .put("watch",JSONArray(x.watchlist.map {it.toString()})).put("excluded",JSONArray(x.excluded.map {it.toString()}))}))
        root.put("apart",JSONArray(dump.apart.map(::encode)))
        root.put("ignored",JSONArray(d.ignored.toList()))
        root.put("seen",JSONArray(d.seen.map {JSONObject().put("id",it.id).put("name",it.name).put("g",JSONArray(it.genres.toList())).put("t",it.at)}))
        return root
    }

    fun read(root:JSONObject):DiscoverData {
        require(root.getInt("v")<=VERSION) { "A newer file" }
        val data=DiscoverData(selected=root.optString("selected").takeIf {it.isNotEmpty()})
        if(root.has("members")) {
            val members=root.getJSONArray("members").let {a->(0 until a.length()).map {a.getJSONObject(it)}}.map {
                HouseholdMember(MemberId(it.getString("id")),it.getString("name"),null,it.getLong("at"),MemberPreferences(likedGenres=strings(it.optJSONArray("liked")).toSet(),avoidedGenres=strings(it.optJSONArray("avoided")).toSet(),allowRewatch=it.optBoolean("rewatch")))}
            val accounts=root.getJSONArray("accounts").let {a->(0 until a.length()).map {a.getJSONObject(it)}}.map {ProviderAccount(AccountRef(it.getString("ref")),ProviderId(it.getString("provider")),it.getString("alias"))}
            val bindings=root.getJSONArray("bindings").let {a->(0 until a.length()).map {a.getJSONObject(it)}}.map {b->
                ProviderProfileBinding(AccountRef(b.getString("acc")),b.getString("label"),b.optString("pid").takeIf {it.isNotEmpty()},strings(b.getJSONArray("members")).map(::MemberId).toSet(),
                    BindingStatus.valueOf(b.getString("status")),Verification.valueOf(b.getString("ver")),b.getLong("c"),b.getLong("u"))}
            data.household=Household(members,accounts,bindings)
        }
        root.optJSONArray("titles")?.let {a->for(i in 0 until a.length()) {val t=a.getJSONObject(i);data.catalog.put(Title(content(t.getString("id")),t.getString("name"),t.optString("local").takeIf {it.isNotEmpty()},if(t.has("y")) t.getInt("y") else null,genres=strings(t.optJSONArray("g")).toSet()))}}
        val members=linkedMapOf<MemberId,MemberDump>()
        root.optJSONArray("people")?.let {a->for(i in 0 until a.length()) {
            val p=a.getJSONObject(i);val r=p.getJSONObject("ratings")
            members[MemberId(p.getString("id"))]=MemberDump(p.getJSONArray("events").let {e->(0 until e.length()).map {event(e.getJSONObject(it))}},
                r.keys().asSequence().associate {content(it) to r.getInt(it)},strings(p.getJSONArray("watch")).map(::content).toSet(),strings(p.getJSONArray("excluded")).map(::content).toSet())
        }}
        val apart=root.optJSONArray("apart")?.let {e->(0 until e.length()).map {event(e.getJSONObject(it))}}.orEmpty()
        data.store.restore(StoreDump(members,apart))
        data.ignored+=strings(root.optJSONArray("ignored"))
        root.optJSONArray("seen")?.let {a->for(i in 0 until a.length()) {val s=a.getJSONObject(i)
            data.seen+=SeenSeries(s.getString("id"),s.getString("name"),strings(s.optJSONArray("g")).toSet(),s.getLong("t"))}}
        return data
    }
}
