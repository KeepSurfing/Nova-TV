package dev.plume.discover

import kotlin.math.max
import kotlin.math.min

/**
 * Recommendations for one member, computed from that member's own counted activity and the shared catalogue.
 * Deterministic and explainable: no model, no server. It does not optimise for time spent and it plays nothing.
 */
internal data class RecommendationContext(val now:Long,val maxMinutes:Int?=null)

internal class RecommendationInput(
    val member:HouseholdMember,
    /** Only this member's counted events. Anything else is refused, so that nothing leaks between members. */
    val history:List<ViewingEvent>,
    val ratings:Map<ContentId,Int>,
    val watchlist:Set<ContentId>,
    val excluded:Set<ContentId>,
    val catalog:List<Title>,
    val availability:Map<ContentId,List<Availability>>,
    val accounts:List<ProviderAccount>,
    /** Providers this member can use. */
    val providers:Set<ProviderId>,
    val context:RecommendationContext,
) {
    init {
        require(history.all {it.member==member.id && it.attribution.countsForRecommendations}) { "History of another member or without attribution" }
    }
}

/** One reason, from 0 to 1, and the words that name it for the member. */
internal data class Component(val factor:String,val value:Float,val reason:String?=null)

internal data class Evaluated(val title:Title,val score:Float,val components:List<Component>,val watched:Boolean,val barred:Boolean)

internal data class Recommendation(val title:Title,val score:Float,val components:List<Component>,val explanation:String)

/** What a member's own activity says. Built once per computation. */
internal class Taste(input:RecommendationInput) {
    val genres=HashMap<String,Float>()
    val keywords=HashMap<String,Float>()
    val people=HashMap<String,Float>()
    val liked=ArrayList<Title>()
    val watched=HashSet<ContentId>()
    init {
        val byId=input.catalog.associateBy {it.id}
        fun add(t:Title,w:Float) {
            for(g in t.genres) genres.merge(g,w,Float::plus)
            for(k in t.keywords) keywords.merge(k,w,Float::plus)
            for(p in t.people) people.merge(p,w,Float::plus)
        }
        for(e in input.history) {
            watched+=e.content
            val t=byId[e.content] ?: continue
            // A title and a date alone are weaker than a viewing known to be finished.
            val w=if(e.completed==true) 1f else if(e.completed==null) .5f else .2f
            add(t,w)
        }
        for((id,stars) in input.ratings) {
            watched+=id
            val t=byId[id] ?: continue
            when {stars>=4 -> {add(t,1f);liked+=t};stars<=2 -> add(t,-1f)}
        }
        for(g in input.member.preferences.likedGenres) genres.merge(g,.5f,Float::plus)
        for(g in input.member.preferences.avoidedGenres) genres.merge(g,-2f,Float::plus)
    }
    fun affinity(values:Map<String,Float>,keys:Set<String>):Float {
        if(keys.isEmpty() || values.isEmpty()) return 0f
        val top=values.values.maxOrNull()?.takeIf {it>0f} ?: return 0f
        return (keys.sumOf {(values[it] ?: 0f).toDouble()}.toFloat()/(keys.size*top)).coerceIn(0f,1f)
    }
}

internal interface Scorer {
    val factor:String
    fun score(title:Title,taste:Taste,input:RecommendationInput):Component
}

/** Compares two titles for an engine that has more than genres and keywords. Absent here; the seam exists. */
internal fun interface SemanticSimilarity { fun similarity(a:Title,b:Title):Float? }

internal object Scorers {
    val genre=object:Scorer {
        override val factor="genre"
        override fun score(title:Title,taste:Taste,input:RecommendationInput):Component {
            val v=taste.affinity(taste.genres,title.genres)
            val best=title.genres.filter {(taste.genres[it] ?: 0f)>0f}.maxByOrNull {taste.genres[it] ?: 0f}
            return Component(factor,v,best)
        }
    }
    fun similar(semantic:SemanticSimilarity?=null)=object:Scorer {
        override val factor="similar"
        override fun score(title:Title,taste:Taste,input:RecommendationInput):Component {
            var best=0f;var like:Title?=null
            for(l in taste.liked) {
                if(l.id==title.id) continue
                val a=l.genres+l.keywords;val b=title.genres+title.keywords
                val union=(a+b).size
                var s=if(union==0) 0f else (a intersect b).size.toFloat()/union
                semantic?.similarity(l,title)?.let {s=max(s,it.coerceIn(0f,1f))}
                if(s>best) {best=s;like=l}
            }
            return Component(factor,best,like?.display)
        }
    }
    val people=object:Scorer {
        override val factor="people"
        override fun score(title:Title,taste:Taste,input:RecommendationInput)=Component(factor,taste.affinity(taste.people,title.people))
    }
    val keywords=object:Scorer {
        override val factor="keywords"
        override fun score(title:Title,taste:Taste,input:RecommendationInput)=Component(factor,taste.affinity(taste.keywords,title.keywords))
    }
    /** A title that can be opened where the member has access counts most. A listing alone does not make it included. */
    val availability=object:Scorer {
        override val factor="availability"
        override fun score(title:Title,taste:Taste,input:RecommendationInput):Component {
            val offers=input.availability[title.id].orEmpty().filter {it.provider in input.providers}
            var best=0f;var where:ProviderId?=null
            for(o in offers) {
                val v=when(Availabilities.entitlement(o,input.accounts)) {
                    Entitlement.INCLUDED_IN_KNOWN_SUBSCRIPTION -> 1f
                    Entitlement.ON_PLATFORM_ENTITLEMENT_UNVERIFIED -> .6f
                    Entitlement.RENTAL,Entitlement.PURCHASE,Entitlement.ADDITIONAL_CHANNEL_REQUIRED -> .3f
                    Entitlement.UNKNOWN -> 0f
                }
                if(v>best) {best=v;where=o.provider}
            }
            return Component(factor,best,where?.value)
        }
    }
    val duration=object:Scorer {
        override val factor="duration"
        override fun score(title:Title,taste:Taste,input:RecommendationInput):Component {
            val limit=input.context.maxMinutes ?: input.member.preferences.maxRuntimeMinutes ?: return Component(factor,.5f)
            val run=title.runtimeMinutes ?: return Component(factor,.5f)
            return Component(factor,if(run<=limit) 1f else 0f,if(run<=limit) limit.toString() else null)
        }
    }
    val novelty=object:Scorer {
        override val factor="novelty"
        override fun score(title:Title,taste:Taste,input:RecommendationInput):Component {
            val year=title.releaseYear ?: return Component(factor,.3f)
            val nowYear=java.time.Instant.ofEpochMilli(input.context.now).atZone(java.time.ZoneOffset.UTC).year
            return Component(factor,(1f-(nowYear-year).coerceAtLeast(0)/15f).coerceIn(0f,1f))
        }
    }
    /** A rating counts only with the votes behind it, and says where it comes from. */
    val quality=object:Scorer {
        override val factor="quality"
        override fun score(title:Title,taste:Taste,input:RecommendationInput):Component {
            val r=title.ratings.filter {(it.votes ?: 0)>=50}.maxByOrNull {it.votes ?: 0} ?: return Component(factor,.3f)
            return Component(factor,(r.value/10f).coerceIn(0f,1f),r.source)
        }
    }
}

internal class Weighted(val scorer:Scorer,val weight:Float)

internal interface RecommendationEngine {
    /** Every candidate with its score, including those that will not be offered, so that callers can combine members. */
    fun evaluate(input:RecommendationInput):List<Evaluated>
    fun recommend(input:RecommendationInput,limit:Int):List<Recommendation>
}

internal class DeterministicEngine(
    private val scorers:List<Weighted> = default(),
    /** How strongly a candidate is held back for sharing a genre with one already chosen. */
    private val repetition:Float=.18f,
):RecommendationEngine {
    override fun evaluate(input:RecommendationInput):List<Evaluated> {
        val taste=Taste(input)
        val totalWeight=scorers.sumOf {it.weight.toDouble()}.toFloat()
        return input.catalog.filter {it.id.kind==ContentKind.MOVIE || it.id.kind==ContentKind.SERIES}.map {t->
            val parts=scorers.map {it.scorer.score(t,taste,input)}
            val sum=scorers.indices.sumOf {(scorers[it].weight*parts[it].value).toDouble()}.toFloat()
            val over=input.context.maxMinutes?.let {limit->t.runtimeMinutes?.let {it>limit}} ?: false
            val barred=t.id in input.excluded || over ||
                t.genres.any {g->g in input.member.preferences.avoidedGenres}
            Evaluated(t,sum/totalWeight,parts,t.id in taste.watched,barred)
        }
    }

    override fun recommend(input:RecommendationInput,limit:Int):List<Recommendation> {
        val rewatch=input.member.preferences.allowRewatch
        val pool=evaluate(input).filter {!it.barred && (rewatch || !it.watched)}.toMutableList()
        val chosen=mutableListOf<Evaluated>();val shown=mutableListOf<Float>()
        while(chosen.size<limit && pool.isNotEmpty()) {
            // Greedy choice with a penalty per genre already shown: a list of ten alike titles is not a list.
            val next=pool.maxByOrNull {c->c.score*(1f-min(.6f,repetition*chosen.count {o->o.title.genres.any {it in c.title.genres}}))} ?: break
            val held=next.score*(1f-min(.6f,repetition*chosen.count {o->o.title.genres.any {it in next.title.genres}}))
            chosen+=next;shown+=held;pool-=next
        }
        return chosen.mapIndexed {i,c->Recommendation(c.title,shown[i],c.components,explain(c))}
    }

    companion object {
        fun default()=listOf(
            Weighted(Scorers.genre,.30f),Weighted(Scorers.similar(),.20f),Weighted(Scorers.people,.08f),Weighted(Scorers.keywords,.10f),
            Weighted(Scorers.availability,.12f),Weighted(Scorers.duration,.06f),Weighted(Scorers.novelty,.04f),Weighted(Scorers.quality,.10f),
        )

        /** Words for the member, from the strongest reasons that really apply. Nothing is said that no component supports. */
        fun explain(c:Evaluated):String {
            val by=c.components.associateBy {it.factor}
            val reasons=mutableListOf<String>()
            by["genre"]?.takeIf {it.value>=.5f && it.reason!=null}?.let {reasons+="vous appréciez le genre « ${it.reason} »"}
            by["similar"]?.takeIf {it.value>=.3f && it.reason!=null}?.let {reasons+="il ressemble à « ${it.reason} »"}
            by["duration"]?.takeIf {it.value>=1f && it.reason!=null}?.let {reasons+="il tient dans les ${it.reason} minutes dont vous disposez"}
            by["availability"]?.takeIf {it.value>=.6f && it.reason!=null}?.let {reasons+="il est proposé sur ${it.reason}"}
            return if(reasons.isEmpty()) "Un titre du catalogue qui correspond à votre profil" else "Parce que "+reasons.take(2).joinToString(" et que ")
        }
    }
}

/**
 * Titles for the two members together. Not a third member: it is a calculation over the two, and it keeps nothing.
 * It leans on the less enthusiastic of the two, so that a title one person dislikes is not offered because the other loves it.
 */
internal class EnsembleRecommender(private val engine:RecommendationEngine=DeterministicEngine(),
                                   private val weightOfMinimum:Float=.6f,private val veto:Float=.3f) {
    class Shared(val title:Title,val score:Float,val seenByOne:Boolean,val explanation:String)

    fun recommend(a:RecommendationInput,b:RecommendationInput,limit:Int):List<Shared> {
        require(a.member.id!=b.member.id) { "Two different members" }
        val common=a.providers intersect b.providers
        val first=engine.evaluate(a).associateBy {it.title.id}
        val second=engine.evaluate(b).associateBy {it.title.id}
        val rewatch=a.member.preferences.allowRewatch && b.member.preferences.allowRewatch
        return first.keys.intersect(second.keys).mapNotNull {id->
            val x=first.getValue(id);val y=second.getValue(id)
            if(x.barred || y.barred) return@mapNotNull null
            if(x.watched && y.watched && !rewatch) return@mapNotNull null
            val low=min(x.score,y.score)
            if(low<veto) return@mapNotNull null
            // Playable where both have access.
            val offers=(a.availability[id].orEmpty()+b.availability[id].orEmpty()).filter {it.provider in common}
            if(common.isEmpty() || offers.isEmpty()) return@mapNotNull null
            val score=weightOfMinimum*low+(1f-weightOfMinimum)*(x.score+y.score)/2f
            // Neither member's titles, ratings or history are named.
            Shared(x.title,score,x.watched || y.watched,"Plaît à vous deux")
        }.sortedByDescending {it.score}.take(limit)
    }
}
