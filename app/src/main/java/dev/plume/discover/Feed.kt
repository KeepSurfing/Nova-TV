package dev.plume.discover

import org.json.JSONArray
import org.json.JSONObject

/**
 * The series offered for discovery: the public catalogue of Netflix and Prime Video as TMDB lists it for one
 * country, with availability data from JustWatch. A request names a provider, a country, a language and a fixed
 * genre, never a title anyone watched. Everything personal is computed here, on the television.
 */
internal class PoolTitle(val title:Title,val providers:Set<ProviderId>,/** A TMDB backdrop path. */val backdrop:String,/** 0 to 1, from the place in TMDB's popularity list. */val popularity:Float) {
    /** Its names as [normalizedTitle] writes them, computed once. */
    val names by lazy {listOf(normalizedTitle(title.display),normalizedTitle(title.originalTitle)).filter {it.isNotEmpty()}}
}

internal class DiscoverPool(val items:List<PoolTitle>,val at:Long,val region:String,val language:String)

internal class FeedRequest(val provider:ProviderId,val popular:Boolean,val path:String,val query:List<Pair<String,String>>)

internal object DiscoverFeed {
    const val VERSION=3
    const val FRESH_MS=24L*3600_000
    /** TMDB does not allow an answer to be kept longer than six months. */
    const val LIMIT_MS=180L*24*3600_000
    /** TMDB's identifiers of the two providers in its watch provider lists. */
    private val providerCodes=mapOf(ProviderId.NETFLIX to "8",ProviderId.PRIME to "119")
    /** News, talk shows and programmes for small children are not what one looks for here. */
    private const val skippedGenres="10762,10763,10767"
    private val picturePath=Regex("/[A-Za-z0-9]{1,64}[.](jpg|png)")
    /** The genres whose own most popular series are asked for, so that each has enough to fill a row. The same for everyone. */
    private val deepGenres=listOf("10759","16","35","80","99","18","10751","9648","10765")

    /** TMDB's genre of every animated series, wherever it comes from. It has a row of its own. */
    const val ANIMATION="16"

    /** TMDB's television genres that a member can say they like or avoid: identifier, French, English. */
    val genres=listOf(
        Triple("10759","Action et aventure","Action & Adventure"),Triple(ANIMATION,"Animation et mangas","Animation & anime"),
        Triple("35","Comédie","Comedy"),Triple("80","Policier","Crime"),Triple("99","Documentaire","Documentary"),
        Triple("18","Drame","Drama"),Triple("10751","Famille","Family"),Triple("9648","Mystère","Mystery"),
        Triple("10764","Téléréalité","Reality"),Triple("10765","Science-fiction et fantastique","Sci-Fi & Fantasy"),
        Triple("10766","Feuilleton","Soap"),Triple("10768","Guerre et politique","War & Politics"),Triple("37","Western","Western"))

    /** Fixed requests: nothing in them depends on what this household watched. */
    fun requests(region:String,language:String):List<FeedRequest> = providerCodes.flatMap {(provider,code)->
        val base=listOf("language" to language,"watch_region" to region,"with_watch_providers" to code,
            "with_watch_monetization_types" to "flatrate","include_adult" to "false","without_genres" to skippedGenres)
        (1..2).map {FeedRequest(provider,true,"/discover/tv",base+("sort_by" to "popularity.desc")+("page" to it.toString()))}+
            FeedRequest(provider,false,"/discover/tv",base+("sort_by" to "vote_average.desc")+("vote_count.gte" to "200")+("page" to "1"))+
            deepGenres.map {FeedRequest(provider,false,"/discover/tv",base+("with_genres" to it)+("sort_by" to "popularity.desc")+("page" to "1"))}+
            // Japanese animation would be crowded out of the one page of animation: it is asked for as well.
            FeedRequest(provider,false,"/discover/tv",base+("with_genres" to ANIMATION)+("with_original_language" to "ja")+("sort_by" to "popularity.desc")+("page" to "1"))
    }

    /** One answer of TMDB. A series without a name or a wide picture is left out. */
    fun parse(bytes:ByteArray):List<PoolTitle> {
        val list=JSONObject(String(bytes,Charsets.UTF_8)).getJSONArray("results")
        return (0 until minOf(list.length(),40)).mapNotNull {i->
            val r=list.optJSONObject(i) ?: return@mapNotNull null
            val id=r.optLong("id").takeIf {it>0} ?: return@mapNotNull null
            val name=text(r,"name",120) ?: return@mapNotNull null
            val picture=r.optString("backdrop_path").takeIf {picturePath.matches(it)} ?: return@mapNotNull null
            val ids=r.optJSONArray("genre_ids") ?: JSONArray()
            val votes=r.optInt("vote_count")
            val rating=r.optDouble("vote_average",0.0).toFloat()
            PoolTitle(Title(ContentId("tmdb",ContentKind.SERIES,id.toString()),text(r,"original_name",120) ?: name,name,
                r.optString("first_air_date").take(4).toIntOrNull(),synopsis=text(r,"overview",600),
                genres=(0 until minOf(ids.length(),8)).map {ids.optInt(it).toString()}.toSet(),
                ratings=if(votes>0 && rating in 0f..10f) listOf(RatingValue("TMDB",rating,votes)) else emptyList()),
                emptySet(),picture,0f)
        }
    }
    private fun text(o:JSONObject,key:String,max:Int)=if(o.isNull(key)) null else o.optString(key).trim().take(max).takeIf {it.isNotEmpty()}

    /** Joins the answers: a series listed by both providers is one series with two providers. */
    fun merge(answers:List<Pair<FeedRequest,List<PoolTitle>>>,at:Long,region:String,language:String):DiscoverPool {
        val found=linkedMapOf<ContentId,PoolTitle>()
        val place=HashMap<ProviderId,Int>()
        for((request,titles) in answers) for(t in titles) {
            val rank=if(request.popular) {val n=place[request.provider] ?: 0;place[request.provider]=n+1;(1f-n/60f).coerceAtLeast(0f)} else 0f
            val old=found[t.title.id]
            found[t.title.id]=PoolTitle(t.title,(old?.providers.orEmpty())+request.provider,t.backdrop,maxOf(old?.popularity ?: 0f,rank))
        }
        return DiscoverPool(found.values.toList(),at,region,language)
    }

    fun write(pool:DiscoverPool):JSONObject=JSONObject().put("v",VERSION).put("at",pool.at).put("region",pool.region).put("language",pool.language)
        .put("items",JSONArray(pool.items.map {p->val t=p.title
            JSONObject().put("id",t.id.key).put("name",t.display).put("original",t.originalTitle).put("backdrop",p.backdrop).put("pop",p.popularity.toDouble())
                .put("providers",JSONArray(p.providers.map {it.value})).put("genres",JSONArray(t.genres.toList())).apply {
                    t.releaseYear?.let {put("year",it)};t.synopsis?.let {put("text",it)}
                    t.ratings.firstOrNull()?.let {put("rating",it.value.toDouble());put("votes",it.votes ?: 0)}
                }
        }))

    fun read(root:JSONObject):DiscoverPool {
        require(root.getInt("v")==VERSION) { "Another version" }
        val list=root.getJSONArray("items")
        val items=(0 until minOf(list.length(),700)).map {i->
            val o=list.getJSONObject(i)
            val genres=o.getJSONArray("genres");val providers=o.getJSONArray("providers")
            val picture=o.getString("backdrop");require(picturePath.matches(picture))
            PoolTitle(Title(ContentId("tmdb",ContentKind.SERIES,o.getString("id")),o.getString("original"),o.getString("name"),
                if(o.has("year")) o.getInt("year") else null,synopsis=o.optString("text").takeIf {it.isNotEmpty()},
                genres=(0 until genres.length()).map {genres.getString(it)}.toSet(),
                ratings=if(o.has("rating")) listOf(RatingValue("TMDB",o.getDouble("rating").toFloat(),o.getInt("votes"))) else emptyList()),
                (0 until providers.length()).map {ProviderId(providers.getString(it))}.toSet(),picture,o.getDouble("pop").toFloat())
        }
        return DiscoverPool(items,root.getLong("at"),root.getString("region"),root.getString("language"))
    }
}

/** A series this household watched, as far as its genres are known. */
internal data class WatchedSeries(val name:String,val genres:Set<String>)

/** One row of the page: a genre the household watches, or a general list. [because] names what was watched. */
internal class DiscoverRow(/** A genre identifier, "popular" or "rated". */val key:String,val items:List<PoolTitle>,val because:List<String> = emptyList())

/** The rows of the page, computed here from the catalogue and what was watched. */
internal object DiscoverRows {
    const val LENGTH=15
    const val GENRE_ROWS=5
    /** A genre with fewer series to offer has no row. */
    const val LEAST=4

    private fun rating(t:PoolTitle)=t.title.ratings.firstOrNull()?.takeIf {(it.votes ?: 0)>=50}?.value ?: 6f

    /**
     * [watched] comes most recent first. [seen] holds normalized names, [hidden] catalogue identifiers. Animation has a row
     * of its own: it appears in no other, and watching it says nothing about the others. No series shows twice.
     */
    fun build(pool:DiscoverPool,watched:List<WatchedSeries>,seen:Set<String>,hidden:Set<String>):List<DiscoverRow> {
        val offered=pool.items.filter {p->p.title.id.key !in hidden && p.names.none {it in seen}}
        val (animated,others)=offered.partition {DiscoverFeed.ANIMATION in it.title.genres}
        val (animatedWatched,otherWatched)=watched.partition {DiscoverFeed.ANIMATION in it.genres}
        fun counted(list:List<WatchedSeries>)=DiscoverFeed.genres.map {it.first}.associateWith {g->list.count {g in it.genres}}.filterValues {it>0}
        val counts=counted(otherWatched)
        // The genre watched most comes first; between equals, the one watched last.
        val ordered=counts.keys.sortedWith(compareByDescending<String> {counts.getValue(it)}.thenBy {g->otherWatched.indexOfFirst {g in it.genres}})
        fun best(list:List<PoolTitle>,liked:Map<String,Int>):List<PoolTitle> {
            val total=liked.values.sum().coerceAtLeast(1).toFloat()
            fun taste(p:PoolTitle)=p.title.genres.sumOf {(liked[it] ?: 0).toDouble()}.toFloat()/total
            return list.sortedByDescending {taste(it)+rating(it)/10f+it.popularity*.5f}
        }
        val used=HashSet<ContentId>()
        /** The names already shown, so that a series listed under two identifiers still shows once. */
        val named=HashSet<String>()
        fun row(key:String,candidates:List<PoolTitle>,because:List<String>,taken:MutableSet<String>):DiscoverRow? {
            val items=mutableListOf<PoolTitle>()
            val names=HashSet<String>()
            for(p in candidates) {
                if(items.size==LENGTH) break
                if(p.title.id in used || p.names.any {it in taken || it in names}) continue
                items+=p;names+=p.names
            }
            if(items.size<LEAST) return null
            used+=items.map {it.title.id};taken+=names
            return DiscoverRow(key,items,because)
        }
        val rows=mutableListOf<DiscoverRow>()
        for(genre in ordered) {
            if(rows.size>=GENRE_ROWS) break
            row(genre,best(others.filter {genre in it.title.genres},counts),otherWatched.filter {genre in it.genres}.map {it.name}.take(2),named)?.let(rows::add)
        }
        // Too little is known of what was watched to fill the page: general lists complete it.
        if(rows.size<2) {
            row("popular",others.sortedByDescending {it.popularity},emptyList(),named)?.let(rows::add)
            row("rated",others.sortedByDescending {rating(it)},emptyList(),named)?.let(rows::add)
        }
        // Its place follows how much of it was watched; with none, it closes the page. A cartoon may share its name with
        // the live action series drawn from it: those are two series, so its names are counted apart.
        row(DiscoverFeed.ANIMATION,best(animated,counted(animatedWatched)),animatedWatched.map {it.name}.take(2),HashSet())?.let {own->
            val place=if(animatedWatched.isEmpty()) -1 else rows.indexOfFirst {(counts[it.key] ?: 0)<animatedWatched.size}
            if(place<0) rows.add(own) else rows.add(place,own)
        }
        return rows
    }
}
