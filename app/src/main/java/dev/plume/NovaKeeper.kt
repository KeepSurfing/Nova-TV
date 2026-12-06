package dev.plume

import android.os.Handler
import android.os.Looper
import android.os.SystemClock

internal const val keeperDelayMs=1500L
internal const val keeperRetryMs=15*60_000L
private const val keeperPauseMs=250L

/**
 * Takes NOVA's own copy of each title the local history keeps, whether or not its card was ever on screen: a title
 * far along the row could otherwise leave the publications without a picture. One picture at a time, only when no
 * other picture is awaited, and only while NOVA is on screen: the activity stops it when it pauses. Nothing it
 * decodes stays in memory.
 */
internal class NovaKeeper(private val art:NovaArtwork,private val allowed:()->Boolean) {
    private class Wanted(val program:NovaProgram,val hero:Boolean) {
        val mark=program.archiveKey+"|"+hero+"|"+program.images(hero).hashCode()
    }
    private val main=Handler(Looper.getMainLooper())
    private val queue=ArrayDeque<Wanted>()
    /** When each picture was asked for: one that could not be had waits, rather than being asked for at every refresh. */
    private val asked=HashMap<String,Long>()
    private var current:Pair<Wanted,ArtRequest>?=null
    private var erasures=0
    private var cardWidth=0
    private var heroWidth=0
    private val step=Runnable {next()}
    val waiting get()=queue.size

    fun want(titles:List<NovaProgram>,card:Int,hero:Int) {
        cardWidth=card;heroWidth=hero;queue.clear()
        if(!allowed()) return
        if(erasures!=art.stills.erasures) {erasures=art.stills.erasures;asked.clear()}
        for(p in titles) {
            val key=p.archiveKey ?: continue
            if(p.observedAt!=null || p.source==NovaProgram.Source.DEMO || p.source==NovaProgram.Source.SHORTCUT || !art.stills.holds(key)) continue
            for(role in listOf(false,true)) {
                val wanted=Wanted(p,role)
                if(p.images(role).isNotEmpty() && due(wanted.mark) && art.stills.find(key,role)==null) queue.add(wanted)
            }
        }
        main.removeCallbacks(step)
        if(queue.isNotEmpty()) main.postDelayed(step,keeperDelayMs)
    }

    private fun due(mark:String)=asked[mark].let {it==null || SystemClock.elapsedRealtime()-it>=keeperRetryMs}

    /** Its own request is withdrawn, so that leaving does not count it as a picture a page is still waiting for. */
    fun stop() {
        main.removeCallbacks(step);queue.clear()
        current?.let {(wanted,request)->if(art.loading) {request.cancel();asked.remove(wanted.mark)}}
        current=null
    }

    private fun next() {
        // What is on screen comes first.
        if(art.loading) {main.postDelayed(step,keeperPauseMs);return}
        current=null
        // The consent or the history may have been withdrawn since the list was made.
        if(!allowed()) {queue.clear();return}
        val wanted=queue.removeFirstOrNull() ?: return
        asked[wanted.mark]=SystemClock.elapsedRealtime()
        val request=art.program(wanted.program,wanted.hero,true,if(wanted.hero) heroWidth else cardWidth,preload=true,memory=false) {}
        current=wanted to request
        main.postDelayed(step,keeperPauseMs)
    }
}
