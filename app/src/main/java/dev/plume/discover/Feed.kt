package dev.plume.discover

import org.json.JSONArray
import org.json.JSONObject

/**
 * The series offered for discovery: the public catalogue of Netflix and Prime Video as TMDB lists it for one
 * country, with availability data from JustWatch. A request names a provider, a country and a language, never a
 * title anyone watched, never a member. Everything personal is computed here, on the television.
 */
internal class PoolTitle(val title:Title,val providers:Set<ProviderId>,/** A TMDB poster path. */val poster:String,/** 0 to 1, from the place in TMDB's popularity list. */val popularity:Float)

internal class DiscoverPool(val items:List<PoolTitle>,val at:Long,val region:String,val language:String)

internal class FeedRequest(val provider:ProviderId,val popular:Boolean,val path:String,val query:List<Pair<String,String>>)

internal object DiscoverFeed {
    const val VERSION=1
    const val FRESH_MS=24L*3600_000
    /** TMDB does not allow an answer to be kept longer than six months. */
    const val LIMIT_MS=180L*24*3600_000
    /** TMDB's identifiers of the two providers in its watch provider lists. */
    private val providerCodes=mapOf(ProviderId.NETFLIX to "8",ProviderId.PRIME to "119")
    /** News, talk shows and programmes for small children are not what one looks for here. */
    private const val skippedGenres="10762,10763,10767"
    private val posterPath=Regex("/[A-Za-z0-9]{1,64}[.](jpg|png)")

    /** TMDB's television genres that a member can say they like or avoid: identifier, French, English. */
    val genres=listOf(
        Triple("10759","Action et aventure","Action & Adventure"),Triple("16","Animation","Animation"),
        Triple("35","Comédie","Comedy"),Triple("80","Policier","Crime"),Triple("99","Documentaire","Documentary"),
        Triple("18","Drame","Drama"),Triple("10751","Famille","Family"),Triple("9648","Mystère","Mystery"),
        Triple("10764","Téléréalité","Reality"),Triple("10765","Science-fiction et fantastique","Sci-Fi & Fantasy"),
        Triple("10766","Feuilleton","Soap"),Triple("10768","Guerre et politique","War & Politics"),Triple("37","Western","Western"))

    fun requests(region:String,language:String):List<FeedRequest> = providerCodes.flatMap {(provider,code)->
        val base=listOf("language" to language,"watch_region" to region,"with_watch_providers" to code,
            "with_watch_monetization_types" to "flatrate","include_adult" to "false","without_genres" to skippedGenres)
        (1..3).map {FeedRequest(provider,true,"/discover/tv",base+("sort_by" to "popularity.desc")+("page" to it.toString()))}+
            (1..2).map {FeedRequest(provider,false,"/discover/tv",base+("sort_by" to "vote_average.desc")+("vote_count.gte" to "200")+("page" to it.toString()))}
    }

    /** One answer of TMDB. A series without a name or a poster is left out. */
    fun parse(bytes:ByteArray):List<PoolTitle> {
        val list=JSONObject(String(bytes,Charsets.UTF_8)).getJSONArray("results")
        return (0 until minOf(list.length(),40)).mapNotNull {i->
            val r=list.optJSONObject(i) ?: return@mapNotNull null
            val id=r.optLong("id").takeIf {it>0} ?: return@mapNotNull null
            val name=text(r,"name",120) ?: return@mapNotNull null
            val poster=r.optString("poster_path").takeIf {posterPath.matches(it)} ?: return@mapNotNull null
            val ids=r.optJSONArray("genre_ids") ?: JSONArray()
            val votes=r.optInt("vote_count")
            val rating=r.optDouble("vote_average",0.0).toFloat()
            PoolTitle(Title(ContentId("tmdb",ContentKind.SERIES,id.toString()),text(r,"original_name",120) ?: name,name,
                r.optString("first_air_date").take(4).toIntOrNull(),synopsis=text(r,"overview",600),
                genres=(0 until minOf(ids.length(),8)).map {ids.optInt(it).toString()}.toSet(),
                ratings=if(votes>0 && rating in 0f..10f) listOf(RatingValue("TMDB",rating,votes)) else emptyList()),
                emptySet(),poster,0f)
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
            found[t.title.id]=PoolTitle(t.title,(old?.providers.orEmpty())+request.provider,t.poster,maxOf(old?.popularity ?: 0f,rank))
        }
        return DiscoverPool(found.values.toList(),at,region,language)
    }

    fun write(pool:DiscoverPool):JSONObject=JSONObject().put("v",VERSION).put("at",pool.at).put("region",pool.region).put("language",pool.language)
        .put("items",JSONArray(pool.items.map {p->val t=p.title
            JSONObject().put("id",t.id.key).put("name",t.display).put("original",t.originalTitle).put("poster",p.poster).put("pop",p.popularity.toDouble())
                .put("providers",JSONArray(p.providers.map {it.value})).put("genres",JSONArray(t.genres.toList())).apply {
                    t.releaseYear?.let {put("year",it)};t.synopsis?.let {put("text",it)}
                    t.ratings.firstOrNull()?.let {put("rating",it.value.toDouble());put("votes",it.votes ?: 0)}
                }
        }))

    fun read(root:JSONObject):DiscoverPool {
        require(root.getInt("v")==VERSION) { "Another version" }
        val list=root.getJSONArray("items")
        val items=(0 until minOf(list.length(),600)).map {i->
            val o=list.getJSONObject(i)
            val genres=o.getJSONArray("genres");val providers=o.getJSONArray("providers")
            val poster=o.getString("poster");require(posterPath.matches(poster))
            PoolTitle(Title(ContentId("tmdb",ContentKind.SERIES,o.getString("id")),o.getString("original"),o.getString("name"),
                if(o.has("year")) o.getInt("year") else null,synopsis=o.optString("text").takeIf {it.isNotEmpty()},
                genres=(0 until genres.length()).map {genres.getString(it)}.toSet(),
                ratings=if(o.has("rating")) listOf(RatingValue("TMDB",o.getDouble("rating").toFloat(),o.getInt("votes"))) else emptyList()),
                (0 until providers.length()).map {ProviderId(providers.getString(it))}.toSet(),poster,o.getDouble("pop").toFloat())
        }
        return DiscoverPool(items,root.getLong("at"),root.getString("region"),root.getString("language"))
    }
}

/** Why a series is on a list, for the screen to say in the viewer's language. */
internal enum class ShelfReason { WANTED, GENRE, SIMILAR, WELL_RATED, POPULAR }

internal class ShelfItem(val entry:PoolTitle,val reason:ShelfReason,/** A genre identifier or the name of a liked series. */val about:String?=null)

/** The two rows of a page, computed from the pool and one member's own choices, or the two members' for "together". */
internal object DiscoverShelves {
    const val LENGTH=15

    private val episodeSuffix=Regex(" · S\\d+E\\d+$")
    /** The series a member's own resumes name, found in the pool by name, here: nothing is asked about them. */
    fun seen(data:DiscoverData,member:MemberId,pool:DiscoverPool):List<ViewingEvent> {
        val byName=HashMap<String,ContentId>()
        for(p in pool.items) for(n in listOf(p.title.display,p.title.originalTitle)) normalizedTitle(n).takeIf {it.isNotEmpty()}?.let {byName.putIfAbsent(it,p.title.id)}
        return data.store.open(member).events().mapNotNull {e->
            val name=data.catalog.title(e.content)?.originalTitle?.replace(episodeSuffix,"") ?: return@mapNotNull null
            byName[normalizedTitle(name)]?.let {e.copy(content=it)}
        }
    }

    private fun popularity(pool:DiscoverPool):Scorer {
        val by=pool.items.associate {it.title.id to it.popularity}
        return object:Scorer {
            override val factor="popularity"
            override fun score(title:Title,taste:Taste,input:RecommendationInput)=Component(factor,by[title.id] ?: 0f)
        }
    }
    private fun engine(pool:DiscoverPool)=DeterministicEngine(DeterministicEngine.default()+Weighted(popularity(pool),.10f))

    private fun input(data:DiscoverData,member:HouseholdMember,pool:DiscoverPool,provider:ProviderId,now:Long):RecommendationInput {
        val household=data.household!!
        val own=data.store.open(member.id)
        val offered=pool.items.filter {provider in it.providers}
        // A series the member judged stays known to their taste even once it has left the lists.
        val judged=(own.ratings().keys+own.watchlist()).mapNotNull {data.catalog.title(it)}
        val catalog=(offered.map {it.title}+judged).distinctBy {it.id}
        val availability=offered.associate {it.title.id to listOf(Availability(it.title.id,provider,pool.region,OfferType.SUBSCRIPTION,source="TMDB / JustWatch",verifiedAt=pool.at))}
        return RecommendationInput(member,seen(data,member.id,pool),own.ratings(),own.watchlist(),own.excluded(),catalog,availability,
            household.accounts,setOf(provider),RecommendationContext(now))
    }

    private fun why(entry:PoolTitle,components:List<Component>):ShelfItem {
        val by=components.associateBy {it.factor}
        val similar=by["similar"];val genre=by["genre"]
        return when {
            similar!=null && similar.value>=.34f && similar.reason!=null -> ShelfItem(entry,ShelfReason.SIMILAR,similar.reason)
            genre!=null && genre.value>=.34f && genre.reason!=null -> ShelfItem(entry,ShelfReason.GENRE,genre.reason)
            (entry.title.ratings.firstOrNull()?.value ?: 0f)>=7.8f -> ShelfItem(entry,ShelfReason.WELL_RATED)
            else -> ShelfItem(entry,ShelfReason.POPULAR)
        }
    }

    /** What one member kept to watch comes first, then what the engine ranks for them. [taken] is already on another row. */
    fun member(data:DiscoverData,member:HouseholdMember,pool:DiscoverPool,provider:ProviderId,now:Long,taken:Set<ContentId> = emptySet()):List<ShelfItem> {
        val own=data.store.open(member.id)
        val by=pool.items.associateBy {it.title.id}
        val wanted=own.watchlist().filter {it !in own.excluded() && it !in own.ratings() && it !in taken}
            .mapNotNull {by[it]}.filter {provider in it.providers}.map {ShelfItem(it,ShelfReason.WANTED)}
        val held=wanted.map {it.entry.title.id}.toSet()+taken+own.watchlist()
        val ranked=engine(pool).recommend(input(data,member,pool,provider,now),LENGTH+held.size)
            .filter {it.title.id !in held}.mapNotNull {r->by[r.title.id]?.takeIf {provider in it.providers}?.let {why(it,r.components)}}
        return (wanted+ranked).take(LENGTH)
    }

    /** For both: neither member's history is named, and nothing one of them set aside is offered. */
    fun together(data:DiscoverData,pool:DiscoverPool,provider:ProviderId,now:Long,taken:Set<ContentId> = emptySet()):List<ShelfItem> {
        val members=data.household!!.members
        if(members.size!=2) return emptyList()
        val by=pool.items.associateBy {it.title.id}
        return EnsembleRecommender(engine(pool),veto=.05f)
            .recommend(input(data,members[0],pool,provider,now),input(data,members[1],pool,provider,now),LENGTH+taken.size)
            .filter {it.title.id !in taken}.mapNotNull {s->by[s.title.id]?.takeIf {provider in it.providers}}.take(LENGTH)
            .map {ShelfItem(it,if((it.title.ratings.firstOrNull()?.value ?: 0f)>=7.8f) ShelfReason.WELL_RATED else ShelfReason.POPULAR)}
    }
}
