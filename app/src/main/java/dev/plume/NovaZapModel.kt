package dev.plume

/** Pure rules of NOVA Zapping: the channel row, the first selection, the held keys and the listings. */

/** Sizes of the row in reference units (1920 × 1080). */
internal object ZapRow {
    const val cardWidth=270
    const val cardHeight=152
    const val pitch=292
    const val left=96
    const val width=1728
    /** The selected card rests in this place of the row, with the previous channels before it. */
    const val anchor=2
    /** Under this count, a circular row would show one channel twice: it turns back to the other end instead. */
    const val loopMinimum=9
    const val jump=5
}

internal const val zapHoldDelayMs=300L
internal const val zapHoldOkMs=600L
internal const val zapLongestShowMs=24*3600000L

internal fun zapChannels(all:List<LiveChannel>)=all.filter {it.enabled}.sortedBy {it.number}

/**
 * The strongest evidence wins. NOVA cannot see what another application plays, so [playing] is only given where
 * that is known; a launch request alone never counts as the channel on screen.
 */
internal fun zapStart(list:List<LiveChannel>,playing:String?,opened:String?,chosen:String?,first:Boolean):Int {
    if(!first) for(id in listOf(playing,opened,chosen)) {
        val index=list.indexOfFirst {it.id==id}
        if(index>=0) return index
    }
    return 0
}

/** [position] is a place in the row. In a circular row it grows or shrinks without end. */
internal data class ZapStep(val position:Int,val blocked:Boolean)

internal fun zapLoops(count:Int,wrap:Boolean)=wrap && count>=ZapRow.loopMinimum

/** A move counts places in the ordered list, never channel numbers. */
internal fun zapStep(position:Int,delta:Int,count:Int,wrap:Boolean):ZapStep {
    if(count<2) return ZapStep(position,true)
    if(zapLoops(count,wrap)) return ZapStep(position+delta,false)
    val target=if(wrap) Math.floorMod(position+delta,count) else (position+delta).coerceIn(0,count-1)
    return ZapStep(target,target==position)
}

internal fun zapIndex(position:Int,count:Int)=Math.floorMod(position,count)

/** How far the row is scrolled, in reference units, with the card at [position] selected. */
internal fun zapScroll(position:Int,count:Int,loop:Boolean):Int {
    val wanted=(position-ZapRow.anchor)*ZapRow.pitch
    if(loop) return wanted
    val end=count*ZapRow.pitch-(ZapRow.pitch-ZapRow.cardWidth)-ZapRow.width
    return wanted.coerceIn(0,maxOf(0,end))
}

/** The shortest time between two moves of a key held for [held] ms; null while it is still a single press. */
internal fun zapInterval(held:Long,accelerate:Boolean):Long? = when {
    held<zapHoldDelayMs->null
    !accelerate->200L
    held<700->200L
    held<1500->200L-(held-700)/8
    else->100L
}

/**
 * One controller for a held Left or Right. It has no timer of its own: only the key repeats that Android sends
 * move the row, at a pace that grows with the time the key has been held. Nothing is pending after a release,
 * and a release that never arrives cannot keep the row moving.
 */
internal class ZapRepeat {
    private var key=0
    private var since=0L
    private var moved=0L
    fun press(code:Int,repeat:Int,downTime:Long,eventTime:Long,accelerate:Boolean):Boolean {
        if(repeat==0) {
            // The same press delivered twice moves once.
            if(code==key && downTime==since && eventTime==moved) return false
            key=code;since=downTime;moved=eventTime
            return true
        }
        if(code!=key || downTime!=since) return false
        val interval=zapInterval(eventTime-downTime,accelerate) ?: return false
        // Repeats arrive about every 50 ms: a few milliseconds early still counts.
        if(eventTime-moved<interval-10) return false
        moved=eventTime
        return true
    }
    fun release(code:Int) { if(code==key) clear() }
    fun clear() { key=0;since=0;moved=0 }
}

internal data class ZapListing(val current:TvShow?,val next:TvShow?,val progress:Float?,val remaining:Int?,val until:Int?)

/** Whole minutes, rounded up: a programme with a few seconds left still has one minute. */
internal fun zapMinutes(ms:Long)=((ms+59_999)/60_000).toInt()

/** What is on and what follows. A programme with impossible times is left out; an ended one is never "now". */
internal fun zapListing(shows:List<TvShow>,now:Long):ZapListing {
    val valid=shows.filter {it.end>it.start && it.end-it.start<=zapLongestShowMs}
    val current=valid.filter {now>=it.start && now<it.end}.maxByOrNull {it.start}
    val next=valid.filter {it.start>now}.minByOrNull {it.start}
    return ZapListing(current,next,
        current?.let {((now-it.start).toFloat()/(it.end-it.start)).coerceIn(0f,1f)},
        current?.let {zapMinutes(it.end-now)},
        next?.let {zapMinutes(it.start-now)})
}

internal fun zapDuration(minutes:Int)=if(minutes<60) "$minutes min" else (minutes/60).toString()+" h "+(minutes%60).toString().padStart(2,'0')
