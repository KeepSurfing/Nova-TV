package dev.plume

import dev.plume.discover.*

/**
 * A development preview of the NOVA Discover foundation, on synthetic members and titles only. It belongs to the debug
 * build: it names no real person, provider account or catalogue, reads no viewing history of this television and plays nothing.
 */
internal object DiscoverPreview {
    const val available=true
    private const val day=86_400_000L
    private val a=MemberId("preview-a")
    private val b=MemberId("preview-b")
    private fun id(key:String)=ContentId("syn",ContentKind.MOVIE,key)
    private fun title(key:String,name:String,genre:String,minutes:Int,year:Int)=
        Title(id(key),name,null,year,minutes,null,setOf(genre),emptySet(),emptySet(),emptySet(),listOf(RatingValue("syn",7f,500)))
    private val catalog=listOf(
        title("sf1","Titre synthétique SF 1","Science-fiction",120,2021),title("sf2","Titre synthétique SF 2","Science-fiction",95,2022),
        title("dr1","Titre synthétique Drame 1","Drame",110,2020),title("dr2","Titre synthétique Drame 2","Drame",100,2023),
        title("co1","Titre synthétique Comédie 1","Comédie",85,2022),title("ho1","Titre synthétique Horreur 1","Horreur",90,2018))
    private fun event(key:String,who:MemberId)=ViewingEvent("e-"+who.value+"-"+key,id(key),ProviderId.NETFLIX,10*day,EventKind.LOCAL_PLAYBACK,null,true,Attribution.LOCAL_MEDIA_ACCOUNT,who)
    private fun input(who:HouseholdMember,seen:String,liked:String)=RecommendationInput(who,listOf(event(seen,who.id)),mapOf(id(liked) to 5),emptySet(),emptySet(),catalog,
        catalog.associate {it.id to listOf(Availability(it.id,ProviderId.NETFLIX,"FR",OfferType.SUBSCRIPTION,null,"synthetic"))},emptyList(),setOf(ProviderId.NETFLIX),RecommendationContext(2024L*365*day))

    /** Label and value, for the diagnostic page. Every figure comes from the synthetic fixtures above. */
    fun rows(fr:Boolean):List<Pair<String,String>> {
        val first=HouseholdMember(a,"Membre A",null,1L);val second=HouseholdMember(b,"Membre B",null,1L)
        val one=input(first,"sf1","sf1");val two=input(second,"dr1","dr1")
        val out=mutableListOf<Pair<String,String>>()
        out+=(if(fr) "Nature des données" else "Nature of the data") to (if(fr) "Synthétiques, build de développement : aucun historique réel" else "Synthetic, development build: no real history")
        for((member,input) in listOf(first to one,second to two)) {
            val list=DeterministicEngine().recommend(input,2)
            out+=member.displayName to if(list.isEmpty()) "—" else list.joinToString("   ·   ") {it.title.localizedTitle ?: it.title.originalTitle}
            for(r in list) out+=("  "+(r.title.localizedTitle ?: r.title.originalTitle)) to r.explanation
        }
        val shared=EnsembleRecommender().recommend(one,two,2)
        out+="Ensemble" to if(shared.isEmpty()) "—" else shared.joinToString("   ·   ") {it.title.localizedTitle ?: it.title.originalTitle}
        out+=(if(fr) "Confidentialité" else "Privacy") to (if(fr) "Chaque membre n'est calculé qu'avec ses propres événements" else "Each member is computed from their own events only")
        return out
    }
}
