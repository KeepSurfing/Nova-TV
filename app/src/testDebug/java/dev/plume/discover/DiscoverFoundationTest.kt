package dev.plume.discover

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Synthetic members, titles and files only: nothing here is a real person, provider account or catalogue. */
class DiscoverFoundationTest {
    private val day=86_400_000L
    private val a=MemberId("member-a")
    private val b=MemberId("member-b")
    private fun member(id:MemberId,name:String,preferences:MemberPreferences=MemberPreferences())=HouseholdMember(id,name,null,1L,preferences)
    private fun content(key:String,kind:ContentKind=ContentKind.MOVIE)=ContentId("syn",kind,key)
    private fun title(key:String,name:String,genres:Set<String>,minutes:Int=100,year:Int=2020,keywords:Set<String> = emptySet(),
                      kind:ContentKind=ContentKind.MOVIE,votes:Int=500,score:Float=7f)=
        Title(content(key,kind),name,null,year,minutes,null,genres,keywords,emptySet(),emptySet(),listOf(RatingValue("syn",score,votes)))
    private fun account(ref:String,provider:ProviderId,subscription:String?=null)=ProviderAccount(AccountRef(ref),provider,ref,"FR",subscription)
    private fun event(id:String,key:String,who:MemberId,at:Long=10*day,completed:Boolean?=true)=
        ViewingEvent(id,content(key),ProviderId.NETFLIX,at,EventKind.LOCAL_PLAYBACK,null,completed,Attribution.LOCAL_MEDIA_ACCOUNT,who)

    @Test fun aHouseholdHoldsTwoMembersWithSeparateOrSharedProfiles() {
        val accounts=listOf(account("acc-1",ProviderId.NETFLIX),account("acc-2",ProviderId.PRIME))
        fun binding(ref:String,label:String,id:String?,members:Set<MemberId>,v:Verification)=
            ProviderProfileBinding(AccountRef(ref),label,id,members,BindingStatus.ACTIVE,v,1L,1L)
        val house=Household(listOf(member(a,"Membre A"),member(b,"Membre B")),accounts,listOf(
            binding("acc-1","Profil 1","p1",setOf(a),Verification.PROVIDER_CONFIRMED),
            binding("acc-1","Profil 2","p2",setOf(b),Verification.PROVIDER_CONFIRMED),
            binding("acc-2","Commun",null,setOf(a,b),Verification.USER_ASSERTED)))
        assertEquals(setOf(ProviderId.NETFLIX,ProviderId.PRIME),house.providersOf(a))
        assertEquals(setOf(ProviderId.NETFLIX,ProviderId.PRIME),house.providersOf(b))
        assertTrue(house.bindings[0].identifiesOneMember)
        assertFalse("a shared profile names nobody",house.bindings[2].identifiesOneMember)
        assertEquals("a member without access",emptySet<ProviderId>(),Household(listOf(member(a,"Membre A"))).providersOf(a))
        try {Household(listOf(member(a,"A"),member(b,"B"),member(MemberId("c"),"C")));fail()} catch(_:IllegalArgumentException) {}
        try {Household(listOf(member(a,"A")),accounts,listOf(binding("acc-1","x","1",setOf(b),Verification.USER_ASSERTED)));fail()} catch(_:IllegalArgumentException) {}
    }

    @Test fun aProfileNameOrALaunchOrTheLastUserNeverAttributesViewing() {
        val account=AccountRef("acc-1")
        val byName=ProviderProfileBinding(account,"Membre A",null,setOf(a),BindingStatus.ACTIVE,Verification.NAME_ONLY,1L,1L)
        val verified=byName.copy(providerProfileId="p1",verification=Verification.PROVIDER_CONFIRMED)
        val shared=verified.copy(members=setOf(a,b))
        val watched=Attributor.observe("e1",content("1"),day,.4f,ObservationContext(ProviderId.PRIME,byName))
        assertEquals(Attribution.UNKNOWN,watched.attribution);assertNull(watched.member)
        assertEquals(Attribution.UNKNOWN,Attributor.observe("e2",content("1"),day,null,ObservationContext(ProviderId.PRIME,shared)).attribution)
        assertEquals(Attribution.UNKNOWN,Attributor.observe("e3",content("1"),day,null,ObservationContext(ProviderId.PRIME,null)).attribution)
        val own=Attributor.observe("e4",content("1"),day,null,ObservationContext(ProviderId.NETFLIX,verified))
        assertEquals(Attribution.VERIFIED_PROVIDER_IDENTITY,own.attribution);assertEquals(a,own.member)
        val launched=Attributor.launched("e5",content("1"),ProviderId.NETFLIX,day,a)
        assertEquals(Attribution.INTENDED_LAUNCH,launched.attribution);assertNull(launched.member);assertEquals(a,launched.intendedMember)
        val store=MemoryDiscoverStore()
        try {store.open(a).record(launched);fail()} catch(_:IllegalArgumentException) {}
        try {store.recordUnattributed(own);fail()} catch(_:IllegalArgumentException) {}
        store.recordUnattributed(launched);store.recordUnattributed(watched)
        assertEquals(2,store.unattributed().size);assertTrue(store.open(a).events().isEmpty())
        try {ViewingEvent("x",content("1"),null,day,EventKind.IMPORTED_VIEW,null,null,Attribution.PROFILE_IMPORT,null);fail()} catch(_:IllegalArgumentException) {}
    }

    @Test fun wrongActivityCanBeCorrectedAndStaysSeparate() {
        val store=MemoryDiscoverStore()
        val unknown=Attributor.observe("e1",content("1"),day,null,ObservationContext(ProviderId.PRIME,null))
        store.recordUnattributed(unknown)
        assertTrue(store.reassign("e1",a))
        assertEquals(Attribution.EXPLICIT_USER_ASSIGNMENT,store.open(a).events().single().attribution)
        assertTrue(store.unattributed().isEmpty())
        assertTrue(store.correct("e1",a,b));assertTrue(store.open(a).events().isEmpty());assertEquals(b,store.open(b).events().single().member)
        assertTrue(store.correct("e1",b,null,shared=true))
        assertEquals(Attribution.SHARED_HOUSEHOLD,store.unattributed().single().attribution);assertTrue(store.open(b).events().isEmpty())
        assertFalse(store.correct("missing",a,b))
    }

    @Test fun eachMembersDataIsReachedOnlyThroughThatMemberAndDeletedAlone() {
        val store=MemoryDiscoverStore()
        store.open(a).record(event("1","x",a));store.open(a).rate(content("x"),5);store.open(a).watchlist(content("y"),true);store.open(a).exclude(content("z"),true)
        store.open(b).record(event("2","x",b,completed=false));store.open(b).rate(content("x"),1)
        try {store.open(b).record(event("3","x",a));fail()} catch(_:IllegalArgumentException) {}
        assertFalse("a duplicate day",store.open(a).record(event("4","x",a)))
        assertEquals(5,store.open(a).ratings().getValue(content("x")));assertEquals(1,store.open(b).ratings().getValue(content("x")))
        assertTrue(store.open(b).watchlist().isEmpty());assertTrue(store.open(b).excluded().isEmpty())
        store.open(a).deleteAll()
        assertTrue(store.open(a).events().isEmpty() && store.open(a).ratings().isEmpty())
        assertEquals(1,store.open(b).events().size);assertEquals(1,store.open(b).ratings().size)
        store.deleteMember(b);assertTrue(store.open(b).events().isEmpty())
    }

    @Test fun providersDeclareTheirOwnCapabilitiesAndNothingIsVerifiedWithoutATest() {
        val registry=ProviderRegistry.declared()
        assertEquals(Support.UNSUPPORTED,registry.support(ProviderId.NETFLIX,Capability.PROFILE_TARGETED_LAUNCH))
        assertEquals(Support.UNSUPPORTED,registry.support(ProviderId("unknown"),Capability.PUBLIC_CATALOG))
        assertEquals(Support.UNVERIFIED,registry.support(ProviderId.DISNEY,Capability.EXACT_CONTENT_LAUNCH))
        assertTrue("every declared line awaits a real test",registry.all.none {p->Capability.values().any {p.support(it)==Support.VERIFIED}})
        assertNotEquals(registry.support(ProviderId.NETFLIX,Capability.PROFILE_HISTORY_IMPORT),registry.support(ProviderId.PRIME,Capability.PROFILE_HISTORY_IMPORT))
        val extra=ProviderId("local-server")
        registry.register(DeclaredProvider(extra,"Serveur local",mapOf(Capability.PROFILE_LISTING to Support.VERIFIED)))
        assertEquals(Support.VERIFIED,registry.support(extra,Capability.PROFILE_LISTING));assertEquals(6,registry.all.size)
    }

    @Test fun aLaunchIsAnIntentUntilTheProviderConfirmsProfileAndPlayback() {
        val declared=ProviderRegistry.declared()
        val result=LaunchResult.Recorder(ProviderId.NETFLIX,a,declared).opened().dispatched().selectorShown().profileConfirmed().result()
        assertEquals(LaunchStage.DEEP_LINK_DISPATCHED,result.furthest)
        assertEquals(Attribution.INTENDED_LAUNCH,result.attribution())
        val capable=ProviderRegistry().register(DeclaredProvider(ProviderId("local-server"),"Serveur local",mapOf(
            Capability.PROFILE_LISTING to Support.VERIFIED,Capability.PROFILE_TARGETED_LAUNCH to Support.VERIFIED)))
        val confirmed=LaunchResult.Recorder(ProviderId("local-server"),a,capable).opened().dispatched().selectorShown().profileConfirmed()
        assertEquals(Attribution.INTENDED_LAUNCH,confirmed.result().attribution())
        val played=confirmed.playbackConfirmed().progressConfirmed().result()
        assertEquals(LaunchStage.PROGRESS_CONFIRMED,played.furthest);assertEquals(Attribution.VERIFIED_PROVIDER_IDENTITY,played.attribution())
    }

    @Test fun csvAndArchivesAreBoundedAndUntrusted() {
        assertEquals(listOf(listOf("a","b,c","d\"e"),listOf("1","","3")),Csv.parse("\uFEFFa,\"b,c\",\"d\"\"e\"\r\n1,,3\r\n"))
        try {Csv.parse("a,\"b");fail()} catch(_:ImportRejected) {}
        try {Csv.parse("x".repeat(50),maxField=10);fail()} catch(_:ImportRejected) {}
        try {Csv.parse("a\nb\nc\n",maxRows=2);fail()} catch(_:ImportRejected) {}
        fun zip(vararg entries:Pair<String,ByteArray>):ByteArray {
            val out=ByteArrayOutputStream();ZipOutputStream(out).use {z->for((n,d) in entries) {z.putNextEntry(ZipEntry(n));z.write(d);z.closeEntry()}};return out.toByteArray()
        }
        val good=zip("Profiles/ViewingActivity.csv" to "a,b".toByteArray(),"Other/secrets.txt" to "no".toByteArray())
        val read=SafeArchive.read(ByteArrayInputStream(good),{it.endsWith("ViewingActivity.csv")})
        assertEquals(setOf("Profiles/ViewingActivity.csv"),read.keys)
        for(bad in listOf("../evil.csv","/abs.csv","a\\b.csv","C:/x.csv","ok/../../x.csv")) {
            try {SafeArchive.read(ByteArrayInputStream(zip(bad to "x".toByteArray())),{true});fail(bad)} catch(_:ImportRejected) {}
        }
        try {SafeArchive.read(ByteArrayInputStream(zip("a.csv" to ByteArray(10_000))),{true},maxEntryBytes=1_000);fail()} catch(_:ImportRejected) {}
        try {SafeArchive.read(ByteArrayInputStream(zip("big.bin" to ByteArray(10_000),"b.bin" to ByteArray(10_000))),{false},maxTotalBytes=15_000);fail()} catch(_:ImportRejected) {}
        try {SafeArchive.read(ByteArrayInputStream(zip("1" to ByteArray(1),"2" to ByteArray(1),"3" to ByteArray(1))),{true},maxEntries=2);fail()} catch(_:ImportRejected) {}
    }

    private val netflix="""Profile Name,Start Time,Duration,Attributes,Title,Supplemental Video Type,Device Type,Bookmark,Latest Bookmark,Country
Profil 1,2024-05-01 21:03:44,01:20:00,,Titre Un,,TV,01:20:00,Not latest view,FR
Profil 1,2024-05-01 22:30:00,00:40:00,,Titre Un,,TV,00:40:00,Not latest view,FR
Profil 1,2024-05-02 20:00:00,00:40:00,,Série Alpha: Saison 2: Épisode trois,,TV,00:40:00,Not latest view,FR
Profil 1,2024-05-03 20:00:00,00:40:00,,Homonyme,,TV,00:40:00,Not latest view,FR
Profil 1,2024-05-04 20:00:00,00:40:00,,Inconnu total,,TV,00:40:00,Not latest view,FR
Profil 2,2024-05-05 20:00:00,00:40:00,,Titre Deux,,TV,00:40:00,Not latest view,FR
"""
    private fun catalogForImport():MemoryCatalog {
        val c=MemoryCatalog()
        c.put(title("1","Titre Un",setOf("Drame")));c.put(title("2","Titre Deux",setOf("Drame")))
        c.put(title("3","Série Alpha",setOf("Drame"),kind=ContentKind.SERIES))
        c.put(title("4","Homonyme",setOf("Drame"),year=1999));c.put(title("5","homonyme",setOf("Comédie"),year=2015))
        return c
    }

    @Test fun anImportPreviewsMatchesAmbiguitiesAndDuplicatesThenWritesOnlyForItsTargetMember() {
        val rows=Csv.parse(netflix)
        assertEquals(listOf("Profil 1","Profil 2"),NetflixViewingActivity.profiles(rows))
        val records=NetflixViewingActivity.records(rows,"Profil 1")
        assertEquals(5,records.size)
        val preview=HistoryImporter.preview("import-1",a,NetflixViewingActivity,records,catalogForImport())
        assertEquals(setOf(content("1"),content("3",ContentKind.SERIES)),preview.matched.map {it.content}.toSet())
        assertEquals(1,preview.duplicatesInFile);assertEquals(1,preview.ambiguous.size);assertEquals(1,preview.unmatched.size)
        assertEquals("the series, not the episode title, is looked up","Série Alpha",preview.matched.first {it.content.kind==ContentKind.SERIES}.record.series)
        val store=MemoryDiscoverStore()
        val first=HistoryImporter.commit(preview,mapOf(0 to content("4")),store)
        assertEquals(3,first.added);assertFalse(first.cancelled)
        val events=store.open(a).events()
        assertTrue(events.all {it.attribution==Attribution.PROFILE_IMPORT && it.member==a && it.importId=="import-1" && it.completed==null})
        assertTrue("another member receives nothing",store.open(b).events().isEmpty() && store.unattributed().isEmpty())
        val again=HistoryImporter.commit(preview,mapOf(0 to content("4")),store)
        assertEquals("a second import of the same file adds nothing",0,again.added);assertEquals(3,again.skipped)
        try {HistoryImporter.commit(preview,mapOf(0 to content("2")),MemoryDiscoverStore());fail()} catch(_:IllegalArgumentException) {}
        assertEquals(3,store.open(a).deleteImport("import-1"));assertTrue(store.open(a).events().isEmpty())
    }

    @Test fun aCancelledImportWritesNothing() {
        val preview=HistoryImporter.preview("import-2",a,NetflixViewingActivity,NetflixViewingActivity.records(Csv.parse(netflix),"Profil 2"),catalogForImport())
        val store=MemoryDiscoverStore()
        val out=HistoryImporter.commit(preview,emptyMap(),store,cancelled={true})
        assertTrue(out.cancelled);assertTrue(store.open(a).events().isEmpty())
        try {Csv.parse("Foo,Bar\n1,2\n").let {NetflixViewingActivity.records(it,null)};fail()} catch(_:ImportRejected) {}
    }

    private fun sampleCatalog():List<Title> = listOf(
        title("sf1","Titre synthétique SF 1",setOf("Science-fiction"),120,2021,setOf("espace")),
        title("sf2","Titre synthétique SF 2",setOf("Science-fiction"),95,2022,setOf("espace","robot")),
        title("sf3","Titre synthétique SF 3",setOf("Science-fiction"),100,2019,setOf("robot")),
        title("dr1","Titre synthétique Drame 1",setOf("Drame"),110,2020),
        title("ho1","Titre synthétique Horreur 1",setOf("Horreur"),90,2018),
        title("co1","Titre synthétique Comédie 1",setOf("Comédie"),85,2022),
    )
    private fun input(who:HouseholdMember,history:List<ViewingEvent> = emptyList(),ratings:Map<ContentId,Int> = emptyMap(),
                      excluded:Set<ContentId> = emptySet(),offers:Map<ContentId,List<Availability>> = emptyMap(),
                      providers:Set<ProviderId> = setOf(ProviderId.NETFLIX),minutes:Int?=null,accounts:List<ProviderAccount> = emptyList())=
        RecommendationInput(who,history,ratings,emptySet(),excluded,sampleCatalog(),offers,accounts,providers,RecommendationContext(2024L*365*day,minutes))
    private fun offer(key:String,provider:ProviderId=ProviderId.NETFLIX,type:OfferType=OfferType.SUBSCRIPTION)=
        Availability(content(key),provider,"FR",type,null,"synthetic")

    @Test fun aMemberGetsTitlesFromOwnTasteWithAnExplanationAndNothingAlreadySeen() {
        val who=member(a,"Membre A")
        val all=sampleCatalog().associate {it.id to listOf(offer(it.id.key))}
        val result=DeterministicEngine().recommend(input(who,listOf(event("1","sf1",a)),mapOf(content("sf1") to 5),offers=all,minutes=110),5)
        assertTrue(result.none {it.title.id==content("sf1")})
        assertEquals("a science-fiction title first",setOf("Science-fiction"),result.first().title.genres)
        assertTrue(result.first().explanation,result.first().explanation.startsWith("Parce que vous appréciez le genre « Science-fiction »"))
    }

    @Test fun excludedAvoidedAndTooLongTitlesAreNotOffered() {
        val who=member(a,"Membre A",MemberPreferences(avoidedGenres=setOf("Horreur")))
        val ids=DeterministicEngine().recommend(input(who,excluded=setOf(content("co1")),minutes=100),10).map {it.title.id.key}
        assertFalse("co1" in ids);assertFalse("ho1" in ids);assertFalse("sf1" in ids)
        assertTrue("110 minutes is over the limit","dr1" !in ids)
        val rewatch=member(a,"Membre A",MemberPreferences(allowRewatch=true))
        assertTrue(DeterministicEngine().recommend(input(rewatch,listOf(event("1","dr1",a))),10).any {it.title.id==content("dr1")})
    }

    @Test fun aListIsNotTenAlikeTitles() {
        val who=member(a,"Membre A")
        val result=DeterministicEngine().recommend(input(who,ratings=mapOf(content("dr1") to 5)),3)
        assertTrue("at least two genres in the first three",result.flatMap {it.title.genres}.toSet().size>=2)
    }

    @Test fun inputThatBelongsToAnotherMemberIsRefusedAndOneMemberDoesNotChangeTheOthersList() {
        val ma=member(a,"Membre A");val mb=member(b,"Membre B")
        try {input(ma,listOf(event("1","sf1",b)));fail()} catch(_:IllegalArgumentException) {}
        val unknown=Attributor.observe("e",content("sf1"),day,null,ObservationContext(ProviderId.PRIME,null))
        try {RecommendationInput(ma,listOf(unknown),emptyMap(),emptySet(),emptySet(),sampleCatalog(),emptyMap(),emptyList(),emptySet(),RecommendationContext(0));fail()} catch(_:IllegalArgumentException) {}
        val alone=DeterministicEngine().recommend(input(ma,ratings=mapOf(content("sf1") to 5)),5).map {it.title.id}
        // The other member rates and watches a lot; the list of the first does not move.
        val store=MemoryDiscoverStore();store.open(b).record(event("2","ho1",b));store.open(b).rate(content("ho1"),5)
        DeterministicEngine().recommend(input(mb,store.open(b).events(),store.open(b).ratings()),5)
        assertEquals(alone,DeterministicEngine().recommend(input(ma,ratings=mapOf(content("sf1") to 5)),5).map {it.title.id})
    }

    @Test fun listingOnAPlatformIsNotEntitlementAndFormatsNeedEvidence() {
        val listing=Availability(content("sf1"),ProviderId.NETFLIX,"FR",OfferType.SUBSCRIPTION,"standard","synthetic")
        assertEquals(Entitlement.ON_PLATFORM_ENTITLEMENT_UNVERIFIED,Availabilities.entitlement(listing,emptyList()))
        assertEquals(Entitlement.ON_PLATFORM_ENTITLEMENT_UNVERIFIED,Availabilities.entitlement(listing,listOf(account("n",ProviderId.NETFLIX))))
        assertEquals(Entitlement.INCLUDED_IN_KNOWN_SUBSCRIPTION,Availabilities.entitlement(listing,listOf(account("n",ProviderId.NETFLIX,"standard"))))
        assertEquals(Entitlement.ON_PLATFORM_ENTITLEMENT_UNVERIFIED,Availabilities.entitlement(listing,listOf(account("n",ProviderId.NETFLIX,"premium"))))
        assertEquals(Entitlement.ADDITIONAL_CHANNEL_REQUIRED,Availabilities.entitlement(listing.copy(offer=OfferType.CHANNEL_ADDON),emptyList()))
        assertEquals(Entitlement.RENTAL,Availabilities.entitlement(listing.copy(offer=OfferType.RENT),emptyList()))
        assertEquals(Entitlement.UNKNOWN,Availabilities.entitlement(listing.copy(offer=OfferType.UNKNOWN),emptyList()))
        val evidence=listOf(FormatEvidence(content("sf1"),ProviderId.NETFLIX,"UHD","synthetic"))
        assertEquals(setOf("UHD"),Availabilities.claimedFormats(content("sf1"),ProviderId.NETFLIX,evidence))
        assertTrue(Availabilities.claimedFormats(content("sf2"),ProviderId.NETFLIX,evidence).isEmpty())
        assertTrue("another provider does not borrow it",Availabilities.claimedFormats(content("sf1"),ProviderId.PRIME,evidence).isEmpty())
        val store=MemoryCatalog();store.putAvailability(listing);store.putAvailability(listing.copy(tier="premium"));assertEquals(1,store.availability(content("sf1")).size)
    }

    @Test fun theEnsembleLeansOnTheLessEnthusiasticMemberAndNamesNothingPrivate() {
        val likes=MemberPreferences(likedGenres=setOf("Drame"))
        val ma=member(a,"Membre A",likes);val mb=member(b,"Membre B",likes)
        val offers=sampleCatalog().associate {it.id to listOf(offer(it.id.key))}
        val inputA=input(ma,ratings=mapOf(content("sf1") to 5,content("ho1") to 1),offers=offers)
        val inputB=input(mb,ratings=mapOf(content("ho1") to 5,content("sf1") to 1),offers=offers)
        val engine=DeterministicEngine()
        val scoreA=engine.evaluate(inputA).associateBy {it.title.id.key};val scoreB=engine.evaluate(inputB).associateBy {it.title.id.key}
        assertTrue("an average alone would offer the science-fiction title first",
            (scoreA.getValue("sf2").score+scoreB.getValue("sf2").score)>(scoreA.getValue("dr1").score+scoreB.getValue("dr1").score))
        val ensemble=EnsembleRecommender(engine)
        val shared=ensemble.recommend(inputA,inputB,10)
        assertEquals("drama pleases both",content("dr1"),shared.first().title.id)
        assertTrue("what one member rejects is not offered",shared.none {it.title.id==content("sf2")})
        assertTrue("seen by both: not offered",shared.none {it.title.id==content("sf1") || it.title.id==content("ho1")})
        assertTrue(shared.all {it.explanation=="Plaît à vous deux" && !it.explanation.contains("synthétique")})
        assertTrue("no provider in common",ensemble.recommend(inputA,input(mb,providers=setOf(ProviderId.PRIME),offers=offers),10).isEmpty())
        val seenA=input(ma,listOf(event("1","dr1",a)),inputA.ratings,offers=offers)
        val seenB=input(mb,listOf(event("2","dr1",b)),inputB.ratings,offers=offers)
        assertTrue(ensemble.recommend(seenA,seenB,10).none {it.title.id==content("dr1")})
        assertTrue("seen by one: still offered, and flagged without saying who",ensemble.recommend(seenA,inputB,10).first {it.title.id==content("dr1")}.seenByOne)
        try {ensemble.recommend(inputA,inputA,3);fail()} catch(_:IllegalArgumentException) {}
    }

    @Test fun recommendationsNeedNoServerAndNoNetwork() {
        // Everything above runs on the JVM with in-memory stores: a missing server changes nothing.
        val result=DeterministicEngine().recommend(input(member(a,"Membre A"),ratings=mapOf(content("sf1") to 5)),3)
        assertEquals(3,result.size)
    }
}
