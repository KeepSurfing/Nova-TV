package dev.plume.discover

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 0.13.0: the household as typed, and the file that keeps it. The JSON reader needs the Android framework. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class DiscoverPersistTest {
    private val prime=ProviderId.PRIME
    private val netflix=ProviderId.NETFLIX
    private fun household(profiles:List<Map<ProviderId,String>> = listOf(mapOf(prime to "Alice P",netflix to "Alice N"),mapOf(prime to "Bruno P",netflix to "Bruno N")))=
        HouseholdSetup.build(listOf("Alice","Bruno"),profiles,null,1000L)
    private fun content(n:Int)=ContentId("nova",ContentKind.MOVIE,"k$n")
    private fun unknown(id:String,n:Int,p:ProviderId=netflix)=Attributor.observe(id,content(n),5_000_000L*n,.4f,ObservationContext(p))

    @Test fun theSetupKeepsEachMemberToTheirOwnDeclaredProfiles() {
        val h=household()
        assertEquals(listOf("Alice","Bruno"),h.members.map {it.displayName})
        assertEquals(4,h.bindings.size)
        val alice=h.members[0].id
        val byProvider=h.bindings.filter {alice in it.members}.associate {b->h.accounts.first {it.ref==b.account}.provider to b.profileLabel}
        assertEquals(mapOf(prime to "Alice P",netflix to "Alice N"),byProvider)
        assertTrue("a declared profile is a label",h.bindings.all {it.verification==Verification.USER_ASSERTED && !it.identifiesOneMember && it.providerProfileId==null})
    }
    @Test fun anEmptyProfileTakesTheMemberName() {
        val h=household(listOf(mapOf(),mapOf(prime to "  ")))
        assertEquals(setOf("Alice","Bruno"),h.bindings.map {it.profileLabel}.toSet())
    }
    @Test fun namesNeedToBeTwoDifferentAndShort() {
        assertNull(HouseholdSetup.problem(listOf("Alice","Bruno")))
        assertEquals("blank",HouseholdSetup.problem(listOf("Alice"," ")))
        assertEquals("same",HouseholdSetup.problem(listOf("Élodie","elodie")))
        assertEquals("long",HouseholdSetup.problem(listOf("a".repeat(40),"b")))
        assertEquals("two",HouseholdSetup.problem(listOf("Alice")))
    }
    @Test fun editingNamesKeepsTheMemberIdentifiers() {
        val before=household()
        val after=HouseholdSetup.build(listOf("Alicia","Bruno"),listOf(mapOf(),mapOf()),before,2000L)
        assertEquals(before.members.map {it.id},after.members.map {it.id})
        assertEquals(before.members[0].createdAt,after.members[0].createdAt)
    }
    @Test fun theFileRoundTripsHouseholdTitlesAndEachMembersData() {
        val data=DiscoverData(household=household(),selected="ensemble")
        val (alice,bruno)=data.household!!.members.map {it.id}
        data.catalog.put(Title(content(1),"Film un",releaseYear=2020));data.catalog.put(Title(content(2),"Film deux"))
        data.store.recordUnattributed(unknown("e1",1));data.store.recordUnattributed(unknown("e2",2,prime));data.store.recordUnattributed(unknown("e3",3))
        assertTrue(data.store.reassign("e1",alice,false))
        assertTrue(data.store.reassign("e3",null,true))
        data.store.open(alice).rate(content(1),4);data.store.open(alice).watchlist(content(1),true);data.store.open(bruno).exclude(content(2),true)
        data.ignored+="e9"
        val back=DiscoverFile.read(DiscoverFile.write(data))
        assertEquals(data.household,back.household)
        assertEquals("ensemble",back.selected)
        assertEquals(setOf("e9"),back.ignored.toSet())
        assertEquals("Film un",back.catalog.title(content(1))?.display);assertEquals(2020,back.catalog.title(content(1))?.releaseYear)
        assertEquals(listOf("e1"),back.store.open(alice).events().map {it.id})
        assertEquals(4,back.store.open(alice).ratings()[content(1)]);assertTrue(content(1) in back.store.open(alice).watchlist())
        assertTrue(content(2) in back.store.open(bruno).excluded())
        assertEquals(listOf("e1"),back.store.open(alice).events().map {it.id});assertTrue(back.store.open(bruno).events().isEmpty())
        assertEquals(listOf("e2","e3"),back.store.unattributed().map {it.id}.sorted())
        assertEquals(Attribution.EXPLICIT_USER_ASSIGNMENT,back.store.open(alice).events().single().attribution)
        assertEquals(Attribution.SHARED_HOUSEHOLD,back.store.unattributed().first {it.id=="e3"}.attribution)
    }
    @Test fun aMissingCorruptOrNewerFileGivesAnEmptyStateAndAWriteReplacesItWhole() {
        val dir=kotlin.io.path.createTempDirectory("discover").toFile()
        try {
            val file=File(dir,"discover.json")
            assertNull(DiscoverFile.load(file).household)
            file.writeText("{ not json");assertNull(DiscoverFile.load(file).household)
            file.writeText("""{"v":99}""");assertNull(DiscoverFile.load(file).household)
            val data=DiscoverData(household=household());DiscoverFile.save(file,data)
            assertNotNull(DiscoverFile.load(file).household);assertFalse(File(file.path+".tmp").exists())
            DiscoverFile.erase(file);assertFalse(file.exists())
        } finally {dir.deleteRecursively()}
    }
    @Test fun anIgnoredOrKnownEventIsNotCollectedAgain() {
        val store=MemoryDiscoverStore()
        store.recordUnattributed(unknown("e1",1))
        assertTrue(store.knows("e1"));assertFalse(store.knows("e2"))
        assertTrue(store.discard("e1"));assertFalse(store.knows("e1"))
    }
}
