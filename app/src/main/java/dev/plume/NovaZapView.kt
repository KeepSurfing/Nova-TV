package dev.plume

import android.animation.Animator
import android.annotation.SuppressLint
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

internal object ZapMotion {
    const val shadeMs=150L
    const val revealMs=200L
    const val focusMs=120L
    const val slideMs=160L
    const val fastSlideMs=100L
    const val fadeMs=120L
    const val closeMs=160L
    const val lift=1.12f
}

/** Opacity of the darkening at evenly spaced heights, from the top of the window to its bottom. */
internal val zapShade=floatArrayOf(.20f,.23f,.31f,.46f,.72f,.88f,.92f,.94f,.96f,.97f,.98f)

/** Fading it applies the alpha to each child: no offscreen copy of the whole window. */
@SuppressLint("ViewConstructor")
private class ZapLayer(stage:NovaStage):FrameLayout(stage.context) {
    init { clipChildren=false;clipToPadding=false }
    override fun hasOverlappingRendering()=false
}

/** A soft patch behind the identity line: a heading or a bright badge of the page behind often sits at that height. */
@SuppressLint("ViewConstructor")
private class ZapScrim(context:Context,private val centerX:Float,private val centerY:Float,private val reachX:Float,private val reachY:Float):View(context) {
    private val paint=Paint(Paint.DITHER_FLAG).apply {
        shader=RadialGradient(0f,0f,reachX,intArrayOf(0xf2060a12.toInt(),0xd9060a12.toInt(),0x00060a12),floatArrayOf(0f,.6f,1f),Shader.TileMode.CLAMP)
    }
    init { importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun hasOverlappingRendering()=false
    override fun onDraw(canvas:Canvas) {
        canvas.translate(centerX,centerY);canvas.scale(1f,reachY/reachX)
        canvas.drawCircle(0f,0f,reachX,paint)
    }
}

private const val rowTop=830

/**
 * The views of NOVA Zapping, drawn over the page that stays behind. The row builds only the cards in or near
 * the window; the selection is drawn here and never moves the Android focus of the page underneath.
 */
@SuppressLint("ViewConstructor")
internal class NovaZapView(private val a:NovaHomeActivity,val channels:List<LiveChannel>,unit:Float,private val motion:Boolean,
    private val loop:Boolean,private val compact:Boolean,jumps:Boolean):FrameLayout(a) {
    private class Card(val holder:FrameLayout,val tile:FrameLayout,val channel:LiveChannel) { var tint=NovaGlow.neutral }
    private val s=NovaStage(a,unit,motion)
    private val shade=View(a)
    private val content=ZapLayer(s)
    private val details=ZapLayer(s)
    private val cards=HashMap<Int,Card>()
    private val spare=LinkedHashMap<String,Card>()
    private val halo=FavoriteHalo(s,NovaGlow.neutral,ZapRow.cardWidth,ZapRow.cardHeight)
    private var slide:ValueAnimator?=null
    private var scroll=0f
    var position=0
        private set
    private fun t(fr:String,en:String)=a.words(fr,en)
    private fun text(parent:FrameLayout,key:String,size:Int,x:Int,y:Int,w:Int,h:Int,color:Int=NovaDesign.pearl,face:String="sans-serif",lines:Int=1)=
        s.label("",size,color,face,lines).also {
            it.tag=key
            if(lines>1) it.gravity=Gravity.TOP
            it.setShadowLayer(s.px(6).toFloat(),0f,s.px(1).toFloat(),0xb0000000.toInt())
            s.place(parent,it,x,y,w,h)
        }

    private val identity:TextView
    private val provider:TextView
    private val notice:TextView
    private val edge:TextView
    private val nowTag:TextView
    private val nowTitle:TextView
    private val nowTime:TextView
    private val nowText:TextView
    private val nextTag:TextView
    private val nextTitle:TextView
    private val nextTime:TextView
    private val nextUntil:TextView
    private val track:View
    private val fill:View

    init {
        tag="zap";clipChildren=false;clipToPadding=false;isClickable=true
        contentDescription="NOVA Zapping"
        shade.background=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            zapShade.map {Color.argb((it*255).toInt(),6,10,18)}.toIntArray()).apply {setDither(true)}
        addView(shade,LayoutParams(-1,-1))
        addView(s,LayoutParams(s.px(1920),s.px(1080),Gravity.CENTER))
        s.clipChildren=false;s.clipToPadding=false
        s.place(s,content,0,0,1920,1080)
        // The compact panel drops the descriptions and sits lower, which leaves more of the screen behind.
        val top=if(compact) 596 else 505
        s.place(content,ZapScrim(a,s.px(330).toFloat(),s.px(90).toFloat(),s.px(640).toFloat(),s.px(90).toFloat()),0,top-55,1000,180)
        s.place(content,details,0,0,1920,rowTop-12)
        val labels=top+91
        val titles=labels+34
        val titleHeight=if(compact) 48 else 90
        val times=titles+titleHeight+4
        s.place(content,ZapScrim(a,s.px(580).toFloat(),s.px(90).toFloat(),s.px(500).toFloat(),s.px(80).toFloat()),1120,top-67,800,180)
        identity=text(content,"zap:name",if(compact) 44 else 50,ZapRow.left,top,1060,70,face="sans-serif-medium")
        identity.accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        provider=text(content,"zap:provider",24,1180,top+4,644,36,NovaDesign.muted).apply {gravity=Gravity.END or Gravity.CENTER_VERTICAL}
        notice=text(content,"zap:notice",21,1180,top+42,644,32,NovaDesign.accent).apply {gravity=Gravity.END or Gravity.CENTER_VERTICAL}
        nowTag=text(details,"zap:now:tag",21,ZapRow.left,labels,600,30,NovaDesign.accent,"sans-serif-medium")
        nowTag.letterSpacing=.14f
        nowTitle=text(details,"zap:now",if(compact) 32 else 37,ZapRow.left,titles,1000,titleHeight,face="sans-serif-medium",lines=if(compact) 1 else 2)
        nowTime=text(details,"zap:now:time",25,ZapRow.left,times,1000,34,NovaDesign.muted)
        track=View(a).apply {background=s.shape(0x40ffffff,3)}
        s.place(details,track,ZapRow.left,times+42,640,6)
        fill=View(a).apply {background=s.shape(NovaDesign.accent,3);pivotX=0f;tag="zap:progress"}
        s.place(details,fill,ZapRow.left,times+42,640,6)
        nowText=text(details,"zap:now:text",20,ZapRow.left,times+55,1000,30,NovaDesign.muted)
        nextTag=text(details,"zap:next:tag",21,1180,labels,600,30,NovaDesign.muted,"sans-serif-medium")
        nextTag.letterSpacing=.14f
        nextTitle=text(details,"zap:next",if(compact) 27 else 31,1180,titles,644,titleHeight,lines=if(compact) 1 else 2)
        nextTime=text(details,"zap:next:time",25,1180,times,644,34,NovaDesign.muted)
        nextUntil=text(details,"zap:next:until",22,1180,times+36,644,32,NovaDesign.muted)
        s.place(content,halo,ZapRow.left-glowReachX,rowTop-glowReachY,ZapRow.cardWidth+2*glowReachX,ZapRow.cardHeight+2*glowReachY)
        halo.visibility=if(channels.isEmpty()) View.GONE else View.VISIBLE
        val hints=buildList {
            if(channels.isNotEmpty()) {
                add("‹ ›  "+t("Parcourir","Browse"))
                if(jumps) add("↑ ↓  ±"+ZapRow.jump+" "+t("chaînes","channels"))
                add("OK  "+t("Regarder","Watch"))
                add(t("123 ou OK maintenu  Pavé numérique","123 or hold OK  Number pad"))
            } else add(t("123  Pavé numérique","123  Number pad"))
            add(t("Retour  Fermer","Back  Close"))
        }
        text(content,"zap:hint",21,ZapRow.left,1012,1420,36,NovaDesign.muted).text=hints.joinToString("        ")
        edge=text(content,"zap:edge",21,1520,1012,304,36,NovaDesign.accent).apply {gravity=Gravity.END or Gravity.CENTER_VERTICAL}
    }

    private fun outline()=LayerDrawable(arrayOf(s.shape(Color.TRANSPARENT,16,0xff101722.toInt(),9),s.shape(Color.TRANSPARENT,14,NovaDesign.pearl,4))).apply {
        val inset=s.px(2);setLayerInset(1,inset,inset,inset,inset)
    }

    private fun build(c:LiveChannel):Card {
        val holder=s.frame().apply {tag="zap:"+c.id}
        val tile=s.roundedFrame(16).apply {background=NovaGlass.drawable(s,GlassVariant.STANDARD,16,a.fx.level,0x3da9bdd6)}
        s.place(holder,tile,0,0,ZapRow.cardWidth,ZapRow.cardHeight)
        val card=Card(holder,tile,c)
        val number=s.label(c.number.toString(),25,NovaDesign.accent,"sans-serif-medium").apply {fontFeatureSettings="tnum"}
        s.place(tile,number,16,7,120,34)
        val name=s.label(c.name,30,NovaDesign.pearl,"sans-serif-medium",2).apply {gravity=Gravity.CENTER}
        s.place(tile,name,16,44,238,96)
        val logo=ImageView(a).apply {importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO;visibility=View.INVISIBLE}
        s.place(tile,logo,45,43,180,96)
        a.live.paintLogo(c,logo,180,s) {shown->
            name.visibility=if(shown) View.GONE else View.VISIBLE
            if(shown) (logo.drawable as? BitmapDrawable)?.bitmap?.let {
                card.tint=NovaGlow.custom("tv:"+c.id,it)
                if(cards[position]===card) halo.tint=card.tint
            }
        }
        // Only a channel that none of its destinations can open on this television is marked.
        val unavailable=!a.demo && c.routes.none {a.live.available(c,it)}
        if(unavailable) {
            val mark=View(a).apply {background=s.shape(0xffe0a458.toInt(),7);tag="zap:unavailable"}
            s.place(tile,mark,240,17,13,13)
        }
        holder.contentDescription=c.number.toString()+" · "+c.name+if(unavailable) " · "+t("Application absente","App missing") else ""
        return card
    }

    private fun lift(card:Card,on:Boolean,animate:Boolean) {
        card.holder.translationZ=if(on) s.px(6).toFloat() else 0f
        card.holder.isSelected=on
        card.tile.foreground=if(on) outline() else null
        card.tile.animate().cancel();card.tile.translationX=0f
        val scale=if(on) ZapMotion.lift else 1f
        if(animate && motion) card.tile.animate().scaleX(scale).scaleY(scale).setDuration(ZapMotion.focusMs).setInterpolator(NovaDesign.ease).start()
        else { card.tile.scaleX=scale;card.tile.scaleY=scale }
    }

    private fun window(at:Float):IntRange {
        val first=floor((at-ZapRow.left-ZapRow.cardWidth)/ZapRow.pitch).toInt()
        val last=ceil((at+1920-ZapRow.left)/ZapRow.pitch).toInt()
        return if(loop) first..last else maxOf(0,first)..minOf(channels.lastIndex,last)
    }
    private fun ensure(range:IntRange) {
        for(p in range) if(p !in cards) {
            val c=channels[zapIndex(p,channels.size)]
            val card=spare.remove(c.id) ?: build(c)
            cards[p]=card
            s.place(content,card.holder,0,rowTop,ZapRow.cardWidth,ZapRow.cardHeight)
        }
    }
    private fun prune(range:IntRange) {
        for(p in cards.keys.filter {it !in range && it!=position}) {
            val card=cards.remove(p) ?: continue
            lift(card,false,false);content.removeView(card.holder)
            spare[card.channel.id]=card
        }
        while(spare.size>24) spare.remove(spare.keys.first())
    }
    private fun layoutRow() {
        for((p,card) in cards) card.holder.translationX=(ZapRow.left+p*ZapRow.pitch-scroll)*s.unit
        cards[position]?.let {halo.translationX=(ZapRow.left+position*ZapRow.pitch-scroll)*s.unit-s.px(ZapRow.left)}
    }

    /** Puts the selection at [target]. A new move retargets the slide in progress: moves never queue. */
    fun select(target:Int,animate:Boolean,fast:Boolean=false) {
        edge.text=""
        if(channels.isEmpty()) { describe();return }
        val old=cards[position]
        position=target
        val goal=zapScroll(target,channels.size,loop).toFloat()
        slide?.cancel();slide=null
        val moving=animate && motion && goal!=scroll && abs(goal-scroll)<=ZapRow.pitch*12 && ValueAnimator.areAnimatorsEnabled()
        val from=scroll
        if(!moving) scroll=goal
        ensure(window(goal))
        if(moving) ensure(window(from))
        val card=cards.getValue(position)
        if(old!=null && old!==card) lift(old,false,animate)
        lift(card,true,animate)
        halo.tint=card.tint
        layoutRow()
        if(moving) slide=ValueAnimator.ofFloat(from,goal).apply {
            duration=if(fast) ZapMotion.fastSlideMs else ZapMotion.slideMs
            interpolator=NovaDesign.ease
            addUpdateListener {scroll=it.animatedValue as Float;layoutRow()}
            addListener(object:AnimatorListenerAdapter() {
                private var cancelled=false
                override fun onAnimationCancel(animation:Animator) {cancelled=true}
                override fun onAnimationEnd(animation:Animator) {if(!cancelled) prune(window(goal))}
            })
            start()
        } else prune(window(goal))
        halo.light(true)
        val channel=channels[zapIndex(position,channels.size)]
        val number=channel.number.toString()
        identity.text=SpannableString(number+"  ·  "+channel.name).apply {
            setSpan(ForegroundColorSpan(NovaDesign.accent),0,number.length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val place=listOf(zapIndex(position,channels.size)+1,channels.size).joinToString(" / ")
        val line=listOf(a.live.routeName(channel.preferred),place).joinToString("     ")
        provider.text=line
        describe()
        details.animate().cancel()
        if(animate && !fast && motion) {
            details.alpha=.35f
            details.animate().alpha(1f).setDuration(ZapMotion.fadeMs).start()
        } else details.alpha=1f
    }

    /** The listings of the selected channel, from what NOVA already holds. Nothing is requested here. */
    fun describe() {
        if(channels.isEmpty()) {
            identity.text=t("Aucune chaîne active","No enabled channels")
            nowTitle.text=t("Activez des chaînes dans Télévision › Gestion des chaînes.","Enable channels in Television › Manage channels.")
            nowTag.text="";nextTag.text="";track.visibility=View.GONE;fill.visibility=View.GONE
            return
        }
        val live=a.live
        val channel=channels[zapIndex(position,channels.size)]
        val now=live.guideClock.millis()
        val listing=zapListing(live.programmes(channel),now)
        val stale=!a.demo && (live.guideState=="stale" || live.guideStamp>0 && now-live.guideStamp>=86_400_000L)
        notice.text=if(stale) t("Guide TV non actualisé","TV guide not up to date") else ""
        nowTag.text=t("EN COURS","ON NOW");nextTag.text=t("À SUIVRE","UP NEXT")
        val current=listing.current
        nowTitle.text=current?.title ?: t("Programme en cours indisponible","Current programme unavailable")
        nowTitle.setTextColor(if(current!=null) NovaDesign.pearl else NovaDesign.muted)
        val left=listing.remaining
        nowTime.text=if(current==null || left==null) "" else live.time(current.start)+" – "+live.time(current.end)+"     ·     "+
            t(zapDuration(left)+if(left==1) " restante" else " restantes",zapDuration(left)+" left")
        track.visibility=if(current!=null) View.VISIBLE else View.GONE
        fill.visibility=track.visibility
        fill.scaleX=listing.progress ?: 0f
        nowText.text=if(compact) "" else current?.description.orEmpty().replace('\n',' ')
        val next=listing.next
        nextTitle.text=next?.title ?: t("Programme suivant indisponible","Next programme unavailable")
        nextTitle.setTextColor(if(next!=null) NovaDesign.pearl else NovaDesign.muted)
        nextTime.text=next?.let {live.time(it.start)+" – "+live.time(it.end)}.orEmpty()
        val until=listing.until
        nextUntil.text=if(compact || until==null || until>180) "" else t("Commence dans ","Starts in ")+zapDuration(until)
    }

    /** The end of a row that does not turn: a short push of the card and a few words. */
    fun boundary(forward:Boolean) {
        edge.text=if(forward) t("Dernière chaîne","Last channel") else t("Première chaîne","First channel")
        val tile=cards[position]?.tile ?: return
        if(!motion) return
        tile.animate().cancel()
        tile.scaleX=ZapMotion.lift;tile.scaleY=ZapMotion.lift
        tile.animate().translationX(s.px(if(forward) 14 else -14).toFloat()).setDuration(70).withEndAction {
            tile.animate().translationX(0f).setDuration(90).start()
        }.start()
    }

    fun enter(done:()->Unit) {
        if(!motion) { done();return }
        shade.alpha=0f;content.alpha=0f;content.translationY=s.px(70).toFloat()
        shade.animate().alpha(1f).setDuration(ZapMotion.shadeMs).start()
        cards[position]?.let {it.tile.scaleX=1f;it.tile.scaleY=1f;lift(it,true,true)}
        content.animate().alpha(1f).translationY(0f).setDuration(ZapMotion.revealMs).setInterpolator(NovaDesign.ease).withEndAction(done).start()
    }
    fun leave(done:()->Unit) {
        slide?.cancel();slide=null
        isClickable=false
        importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if(!motion) { done();return }
        shade.animate().cancel();content.animate().cancel()
        shade.animate().alpha(0f).setDuration(ZapMotion.closeMs).start()
        content.animate().alpha(0f).translationY(s.px(70).toFloat()).setDuration(ZapMotion.closeMs).setInterpolator(NovaDesign.ease).withEndAction(done).start()
    }
    /** Pictures that arrive later leave a released overlay alone. */
    fun release() {
        s.released=true
        slide?.cancel();slide=null
        shade.animate().cancel();content.animate().cancel();details.animate().cancel()
        for(card in cards.values) card.tile.animate().cancel()
        cards.clear();spare.clear()
    }
    /** Channel ids of the cards that exist at this moment. */
    internal fun built()=cards.values.map {it.channel.id}
    internal fun card(position:Int):View?=cards[position]?.holder
}
