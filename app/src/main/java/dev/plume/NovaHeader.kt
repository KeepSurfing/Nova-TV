package dev.plume

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextClock
import android.widget.TextView

private val headerEntries=listOf(Triple("home",R.string.n_home,126),Triple("tv",R.string.n_tv,72),Triple("nba",R.string.n_nba,90),Triple("today",R.string.n_today,172),Triple("discover",R.string.n_discover,158),Triple("apps",R.string.n_apps,178),Triple("settings",R.string.n_settings,74))
internal const val pillMs=150L
private fun headerOffset(index:Int)=headerEntries.take(index).sumOf {it.third+8}

/**
 * The mark, the tabs, the status badge and the clocks are built once, then moved to the stage being shown.
 * They stay direct children of the stage chrome, so focus links, tag lookups and the cinema mode keep working.
 * A new header is only built when [signature] changes: window scale, animation choice, clock settings or language.
 */
internal class NovaHeader(private val a:NovaHomeActivity,val signature:String,unit:Float,motion:Boolean) {
    // The views are built by a stage of their own: their focus listeners must not keep a page alive.
    private val factory=NovaStage(a,unit,motion)
    private class Slot(val view:View,val x:Int,val y:Int,val w:Int,val h:Int)
    private val slots=mutableListOf<Slot>()
    private val indicator=View(a)
    private val tabs=mutableListOf<TextView>()
    private val lit=factory.shape(NovaDesign.navPill,35)
    private val resting=factory.shape(NovaDesign.navResting,35)
    /** For a tab that has the focus while another section is shown. */
    private val aside=factory.shape(NovaDesign.navPill,35)
    private val gear=a.getDrawable(R.drawable.ic_gear)!!.mutate()
    private var shown:NovaStage?=null
    private val badge:TextView

    init {
        val u=factory; val edge=NovaDesign.edge
        fun slot(v:View,x:Int,y:Int,w:Int,h:Int) { slots+=Slot(v,x,y,w,h) }
        slot(ImageView(a).apply { setImageResource(R.drawable.nova_mark) },edge,49,38,38)
        slot(u.label("NOVA",38,NovaDesign.pearl,"sans-serif-medium").apply { letterSpacing=.20f },edge+53,41,173,54)
        val pill=u.frame().apply {background=u.shape(NovaDesign.navBar,46,0x4c4d5d78);tag="nav-pill"}
        slot(pill,320-13,28,headerEntries.sumOf {it.third}+8*(headerEntries.size-1)+26,81)
        indicator.background=resting;indicator.tag="nav-indicator"
        u.place(pill,indicator,13,11,headerEntries[0].third,59)
        for((i,entry) in headerEntries.withIndex()) {
            val (key,res,w)=entry
            val icon=key=="settings"
            val tab=u.label(if(icon) "" else a.getString(res),26,NovaDesign.navInk).apply { gravity=Gravity.CENTER }
            if(icon) {
                tab.contentDescription=a.getString(res)
                gear.setBounds(0,0,u.px(34),u.px(34))
                tab.setCompoundDrawables(null,gear,null,null);tab.setPadding(0,u.px(12),0,0);tab.gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL
            }
            u.interactive(tab,"nav:"+key,32,lift=false) { if(a.page!=key || a.currentFocus?.tag!="nav:"+key) a.go(key,fromTab=true,restore=if(a.page!=key)"nav:"+key else null) }
            val own=tab.onFocusChangeListener
            // The tabs outlive the pages: a page reacts to them through its stage, never by wrapping their listeners.
            tab.setOnFocusChangeListener {v,on->own.onFocusChange(v,on);paint();if(on) shown?.onTabFocus?.invoke(v)}
            u.place(pill,tab,13+headerOffset(i),11,w,59);tabs+=tab
        }
        val clock=a.prefs.getBoolean("clock",true)
        badge=u.label("",21,NovaDesign.muted).apply { gravity=Gravity.END or Gravity.CENTER_VERTICAL }
        slot(badge,1262,42,if(clock) 170 else 582,48)
        if(clock) {
            val device=a.applicationContext
            val loc=device.resources.configuration.locales[0]
            fun textClock(pattern12:String,pattern24:String,size:Int,color:Int)=TextClock(device).apply {
                format12Hour=pattern12; format24Hour=pattern24; gravity=Gravity.END or Gravity.CENTER_VERTICAL
                typeface=android.graphics.Typeface.create("sans-serif-light",android.graphics.Typeface.NORMAL); fontFeatureSettings="tnum"; includeFontPadding=false
                setShadowLayer(u.px(4).toFloat(),0f,u.px(1).toFloat(),0xcc080b11.toInt())
                setTextColor(color); setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u.px(size).toFloat())
            }
            val size=when(a.prefs.getString("clock_size","large")) { "normal"->38; "xl"->65; else->53 }
            slot(textClock(android.text.format.DateFormat.getBestDateTimePattern(loc,"hm"),android.text.format.DateFormat.getBestDateTimePattern(loc,"Hm"),size,NovaDesign.pearl),1432,14,412,74)
            if(a.prefs.getBoolean("clock_date",true)) {
                val pattern=if(loc.language=="fr") "EEEE d MMMM" else android.text.format.DateFormat.getBestDateTimePattern(loc,"EEEEdMMMM")
                slot(textClock(pattern,pattern,25,NovaDesign.pearl),1360,86,484,36)
            }
        }
    }

    /** Moves the header to [u] and shows the current section. Returns the tabs, for the page's focus links. */
    fun attach(u:NovaStage):List<View> {
        shown=u
        u.buildingHeader=true
        for(s in slots) {
            (s.view.parent as? ViewGroup)?.removeView(s.view)
            u.place(u,s.view,s.x,s.y,s.w,s.h)
        }
        u.buildingHeader=false
        select(u.motion)
        return tabs
    }

    private fun select(motion:Boolean) {
        val section=novaSection(a.page)
        val current=headerEntries.indexOfFirst {it.first==section}.coerceAtLeast(0)
        indicator.animate().cancel()
        indicator.layoutParams=(indicator.layoutParams as FrameLayout.LayoutParams).apply {
            leftMargin=factory.px(13+headerOffset(current));width=factory.px(headerEntries[current].third)
        }
        indicator.translationX=0f
        val old=headerEntries.indexOfFirst {it.first==a.previousSection}
        if(motion && old>=0 && old!=current) {
            indicator.translationX=factory.px(headerOffset(old)-headerOffset(current)).toFloat()
            indicator.animate().translationX(0f).setDuration(pillMs).setInterpolator(NovaDesign.ease).start()
        }
        for((i,tab) in tabs.withIndex()) {
            val active=headerEntries[i].first==section
            tab.typeface=android.graphics.Typeface.create(if(active) "sans-serif-medium" else "sans-serif",android.graphics.Typeface.NORMAL)
            tab.isSelected=active
            // Links left by the previous page would point at views that are gone.
            tab.nextFocusUpId=View.NO_ID;tab.nextFocusDownId=View.NO_ID
        }
        paint()
        badge.text=listOfNotNull(if(a.demo) a.getString(R.string.n_demo) else null,
            if(a.feed.status==ListingStatus.OFFLINE || !a.demo && a.offline) a.getString(R.string.n_offline) else null).joinToString("  ·  ")
    }

    /**
     * One pill marks the current section: bright while its tab has the focus, subdued while the focus is in the
     * page. Called on every focus change of a tab.
     */
    private fun paint() {
        val section=novaSection(a.page)
        val focused=tabs.indexOfFirst {it.isFocused}
        for((i,tab) in tabs.withIndex()) {
            val active=headerEntries[i].first==section
            val ink=if(active || i==focused) Color.WHITE else NovaDesign.navInk
            tab.setTextColor(ink)
            if(headerEntries[i].first=="settings") gear.setTint(ink)
            val own=if(i==focused && !active) aside else null
            if(tab.background!==own) tab.background=own
        }
        val shownPill=if(focused>=0 && headerEntries[focused].first==section) lit else resting
        if(indicator.background!==shownPill) indicator.background=shownPill
    }

    companion object {
        fun signature(a:NovaHomeActivity,unit:Float,motion:Boolean)=listOf(unit,motion,a.prefs.getBoolean("clock",true),
            a.prefs.getString("clock_size","large"),a.prefs.getBoolean("clock_date",true),
            a.applicationContext.resources.configuration.locales[0],a.resources.configuration.locales[0],
            a.resources.configuration.fontScale).joinToString("|")
    }
}
