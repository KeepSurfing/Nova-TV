package dev.plume

import org.junit.Assert.*
import org.junit.Test

/**
 * Audit 0.8.0, pure logic introduced by patches 02, 03 and 05.
 * Copy into app/src/test/java/dev/plume/ once those patches are applied (it does not compile without them).
 */
class AuditLogicTest {
    // ---- B4 · patch 05 -------------------------------------------------------------------------------------------
    /** The 0.8.0 expression, kept to document the defect: a HashSet's order is not the hiding order. */
    private fun legacyHide(stored:Set<String>,key:String)=(HashSet(stored).toList().takeLast(255)+key).toSet()

    @Test fun legacyTrimDropsArbitraryKeysInsteadOfTheOldest(){
        var set=emptySet<String>()
        for(i in 0 until 260) set=legacyHide(set,"hidden-$i")
        val dropped=(0 until 260).map {"hidden-$it"}.filterNot(set::contains)
        assertEquals(4,dropped.size)
        // With insertion order these would be hidden-0..hidden-3. The HashSet drops others.
        assertNotEquals((0 until 4).map {"hidden-$it"},dropped)
    }

    @Test fun orderedHideDropsTheOldestFirst(){
        var set=emptySet<String>();var order=emptyList<String>()
        for(i in 0 until 260) appendHidden(set,order,"hidden-$i").let {set=it.first;order=it.second}
        assertEquals(HIDDEN_LIMIT,set.size)
        assertEquals((0 until 4).map {"hidden-$it"},(0 until 260).map {"hidden-$it"}.filterNot(set::contains))
        assertEquals("hidden-259",order.last())
        assertEquals(set,order.toSet())
    }

    @Test fun hidingAgainMovesTheKeyToTheNewestPosition(){
        val (set,order)=appendHidden(setOf("a","b","c"),listOf("a","b","c"),"a",limit=3)
        assertEquals(listOf("b","c","a"),order);assertEquals(setOf("a","b","c"),set)
        assertEquals(listOf("c","a","d"),appendHidden(set,order,"d",limit=3).second)
    }

    @Test fun keysHiddenBeforeTheOrderExistedAreTreatedAsOldest(){
        // 0.8.0 data: the StringSet exists, the order does not. A stale order entry no longer in the set is ignored.
        val (set,order)=appendHidden(setOf("old1","old2","new"),listOf("gone","new"),"latest",limit=3)
        assertEquals(listOf("old2","new","latest"),order)
        assertEquals(setOf("old2","new","latest"),set)
    }

    // ---- P4/B6 · patch 02 ----------------------------------------------------------------------------------------
    @Test fun heldLeftRightMovesOneTabPerFinishedSlide(){
        assertTrue(tabRepeatAllowed(0,true,0))                // a fresh press always moves
        assertFalse(tabRepeatAllowed(1,true,10_000))           // repeat while the slide runs: ignored
        assertFalse(tabRepeatAllowed(3,false,tabRepeatMs-1))   // slide over but too soon
        assertTrue(tabRepeatAllowed(3,false,tabRepeatMs))
    }

}
