package dev.plume

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

/** The rules of NOVA Zapping that need no view: the row, the first selection, held keys and listings. */
class NovaZapModelTest {
    private fun channel(id:String,number:Int,enabled:Boolean=true)=LiveChannel("user-$id",number,id,listOf("TUNER"),enabled,guideId="")
    private val sparse=listOf(101,2,9,1,100,21,6).map {channel("c$it",it)}

    @Test fun theRowHoldsEveryEnabledChannelInNumberOrder() {
        val many=(1..150).map {channel("n$it",it*6+3,it%10!=0)}.shuffled(java.util.Random(4))
        val row=zapChannels(many)
        assertEquals(135,row.size);assertTrue(row.all {it.enabled})
        assertEquals(row.map {it.number}.sorted(),row.map {it.number});assertTrue(row.last().number>100)
        assertEquals(row.size,row.map {it.id}.toSet().size)
        assertEquals(listOf(1,2,6,9,21,100,101),zapChannels(sparse).map {it.number})
        assertTrue(zapChannels(emptyList()).isEmpty())
    }

    @Test fun theFirstSelectionFollowsTheStrongestEvidence() {
        val row=zapChannels(sparse)
        fun id(playing:String?,opened:String?,chosen:String?,first:Boolean=false)=row[zapStart(row,playing,opened,chosen,first)].number
        assertEquals(21,id("user-c21","user-c9","user-c6"))
        assertEquals(9,id(null,"user-c9","user-c6"))
        assertEquals(6,id(null,"user-removed","user-c6"))
        assertEquals(1,id(null,null,"user-removed"))
        assertEquals(1,id(null,null,null))
        assertEquals(1,id("user-c21","user-c9","user-c6",first=true))
        assertEquals(0,zapStart(emptyList(),null,"user-c9",null,false))
    }

    @Test fun movesCountPlacesAndStopAtTheEnds() {
        assertEquals(ZapStep(5,false),zapStep(0,5,7,false))
        assertEquals("a jump over missing numbers counts places",100,zapChannels(sparse)[zapStep(0,5,7,false).position].number)
        assertEquals(ZapStep(6,false),zapStep(5,5,7,false))
        assertEquals(ZapStep(6,true),zapStep(6,1,7,false))
        assertEquals(ZapStep(6,true),zapStep(6,5,7,false))
        assertEquals(ZapStep(0,true),zapStep(0,-1,7,false))
        assertEquals(ZapStep(0,false),zapStep(3,-5,7,false))
        assertEquals(ZapStep(0,true),zapStep(0,1,1,true));assertEquals(ZapStep(0,true),zapStep(0,5,0,false))
    }

    @Test fun aCircularRowTurnsWithoutRepeatingAChannelOnScreen() {
        // Too short to repeat on screen: the selection goes back to the other end.
        assertFalse(zapLoops(7,true));assertEquals(0,zapStep(6,1,7,true).position);assertEquals(6,zapStep(0,-1,7,true).position)
        assertEquals(3,zapStep(5,5,7,true).position);assertEquals(5,zapStep(3,-5,7,true).position)
        // Long enough: the place grows without end and always names a real channel.
        assertTrue(zapLoops(26,true));assertEquals(26,zapStep(25,1,26,true).position);assertEquals(-5,zapStep(0,-5,26,true).position)
        assertEquals(0,zapIndex(26,26));assertEquals(21,zapIndex(-5,26))
        assertFalse(zapLoops(26,false))
    }

    @Test fun theFirstAndLastCardsStayInsideTheRow() {
        for(count in listOf(1,3,6,7,26,256)) {
            for(position in 0 until count) {
                val x=ZapRow.left+position*ZapRow.pitch-zapScroll(position,count,false)
                assertTrue("$position of $count",x>=ZapRow.left && x+ZapRow.cardWidth<=ZapRow.left+ZapRow.width)
            }
            assertEquals(0,zapScroll(0,count,false))
        }
        assertEquals(ZapRow.left+ZapRow.anchor*ZapRow.pitch,ZapRow.left+12*ZapRow.pitch-zapScroll(12,26,false))
        assertEquals(-2*ZapRow.pitch,zapScroll(0,26,true))
    }

    /** Sends the repeats Android produces for a held key and returns the times of the moves. */
    private fun hold(repeat:ZapRepeat,code:Int,from:Long,until:Long,accelerate:Boolean=true):List<Long> {
        val moves=mutableListOf<Long>()
        if(repeat.press(code,0,from,from,accelerate)) moves+=0L
        var count=0;var at=400L
        while(at<=until) {
            if(repeat.press(code,++count,from,from+at,accelerate)) moves+=at
            at+=50
        }
        return moves
    }

    @Test fun aHeldKeyMovesFasterWithoutExceedingTenChannelsASecond() {
        val moves=hold(ZapRepeat(),22,1_000,4_000)
        assertEquals(0L,moves.first());assertTrue("nothing before the hold starts",moves[1]>=zapHoldDelayMs)
        fun between(a:Long,b:Long)=moves.count {it in a until b}
        assertEquals(1,between(0,400))
        assertTrue("controlled at first",between(400,700)<=2)
        assertTrue("then fast",between(2_000,3_000) in 8..10)
        for(second in 0L..3_000L step 100) assertTrue(between(second,second+1_000)<=10)
        val gaps=moves.drop(1).zipWithNext {a,b->b-a}
        assertTrue(gaps.toString(),gaps.zipWithNext().all {(a,b)->b<=a})
        val steady=hold(ZapRepeat(),22,1_000,4_000,accelerate=false)
        assertTrue(steady.drop(1).zipWithNext {a,b->b-a}.all {it==200L})
    }

    @Test fun onlyTheKeyThatIsHeldMovesAndOnlyWhileItRepeats() {
        val repeat=ZapRepeat()
        assertTrue(repeat.press(22,0,100,100,true))
        assertFalse("the same press delivered twice",repeat.press(22,0,100,100,true))
        // Nothing pends: without further events, a lost release cannot move anything.
        assertFalse("a repeat of another key",repeat.press(21,3,100,900,true))
        assertFalse("a repeat of a press that did not start here",repeat.press(22,3,50,900,true))
        assertTrue(repeat.press(22,9,100,900,true))
        assertTrue("reversal moves at once",repeat.press(21,0,950,950,true))
        assertFalse(repeat.press(22,12,100,1_100,true))
        repeat.release(21)
        assertFalse("nothing after the release",repeat.press(21,8,950,1_700,true))
        assertTrue(repeat.press(21,0,1_800,1_800,true))
    }

    private val paris=ZoneId.of("Europe/Paris")
    private fun at(day:Int,hour:Int,minute:Int,month:Int=12)=ZonedDateTime.of(2026,month,day,hour,minute,0,0,paris).toInstant().toEpochMilli()
    private fun show(title:String,start:Long,end:Long)=TvShow("c",title,start,end)

    @Test fun theCurrentAndNextProgrammesComeFromTheirTimes() {
        val shows=listOf(show("Soir",at(4,21,0),at(4,23,0)),show("Journal",at(4,18,30),at(4,21,0)),show("Matin",at(4,8,0),at(4,9,0)))
        val listing=zapListing(shows,at(4,20,25))
        assertEquals("Journal",listing.current?.title);assertEquals("Soir",listing.next?.title)
        assertEquals(35,listing.remaining);assertEquals(35,listing.until);assertEquals(115f/150f,listing.progress!!,.0001f)
        assertEquals("a few seconds still count as a minute",1,zapListing(shows,at(4,21,0)-1).remaining)
        val after=zapListing(shows,at(4,21,0))
        assertEquals("Soir",after.current?.title);assertNull(after.next);assertEquals(0f,after.progress!!,0f)
        val gap=zapListing(shows,at(4,12,0))
        assertNull(gap.current);assertNull(gap.progress);assertEquals("Journal",gap.next?.title);assertEquals(390,gap.until)
        val ended=zapListing(shows,at(5,1,0))
        assertNull("an ended programme is never shown as on air",ended.current);assertNull(ended.next)
        assertNull(zapListing(emptyList(),at(4,12,0)).current)
    }

    @Test fun midnightAndTheClockChangeKeepRealDurations() {
        val night=show("Nuit",at(4,23,30),at(5,0,30))
        val listing=zapListing(listOf(night),at(5,0,0))
        assertEquals(30,listing.remaining);assertEquals(.5f,listing.progress!!,.0001f)
        // 25 October 2026: 02:00–03:00 happens twice in Paris.
        val long=show("Changement",at(25,1,30,10),at(25,3,30,10))
        val middle=zapListing(listOf(long),long.start+90*60_000)
        assertEquals(90,middle.remaining);assertEquals(.5f,middle.progress!!,.0001f)
    }

    @Test fun impossibleTimesAreLeftOut() {
        val now=at(4,12,0)
        val listing=zapListing(listOf(show("Inverse",now+10,now-10),show("Vide",now,now),show("Sans fin",now-1000,now+3*24*3600000L),
            show("Bon",now-60_000,now+60_000)),now)
        assertEquals("Bon",listing.current?.title);assertNull(listing.next)
        assertEquals("35 min",zapDuration(35));assertEquals("1 h 05",zapDuration(65));assertEquals("2 h 00",zapDuration(120))
    }
}
