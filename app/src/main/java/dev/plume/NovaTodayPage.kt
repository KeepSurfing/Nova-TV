package dev.plume

import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val todayCard=0xd9172130.toInt()
private const val rainInk=0xff8fc0f5.toInt()
internal const val todayWeatherTop=232

/** Night follows the provider's flag; without one, the sunrise and sunset of that day decide. */
internal fun isNight(flag:Boolean?,time:Instant,f:Forecast):Boolean {
    if(flag!=null) return !flag
    val local=time.atZone(f.zone)
    val day=f.days.firstOrNull {it.date==local.toLocalDate()}
    val rise=day?.sunrise;val set=day?.sunset
    return if(rise!=null && set!=null) time<rise || time>=set else local.hour<7 || local.hour>=20
}

/** The daily page: weather of the chosen city, built from the data at hand and updated in place. */
internal class NovaTodayPage(private val a:NovaHomeActivity):NovaSectionPage {
    private val u=a.ui
    private val weather get()=a.weather
    private val locale=a.resources.configuration.locales[0]
    private val fr=locale.language=="fr"
    private val amber=NovaDesign.accent
    private var tabs=listOf<View>()
    private val date=u.label("",40,NovaDesign.pearl,"sans-serif-light")
    private val source=u.label("",21,NovaDesign.muted).apply {gravity=Gravity.END or Gravity.CENTER_VERTICAL;tag="today:source"}
    private val area=u.frame()
    private var built:Any?=null
    private var weatherRows=listOf<List<View>>()
    private var strip:HorizontalScrollView?=null
    private val eyebrow=u.label("",20,amber,"sans-serif-medium").apply {letterSpacing=.19f}
    private val night=NovaNightSection(a,this)
    private fun t(fr:String,en:String)=a.words(fr,en)

    fun show() {
        u.setBackgroundColor(NovaDesign.obsidian)
        u.place(u,View(a).apply {background=u.fade(0xff233248.toInt(),0xff121b29.toInt(),NovaDesign.obsidian)},0,0,1920,620)
        tabs=novaHeader(a)
        eyebrow.text=t("NOVA  /  AUJOURD’HUI","NOVA  /  TODAY")
        u.place(u,eyebrow,76,132,700,30)
        u.place(u,date,76,166,900,52)
        u.place(u,source,860,174,984,38)
        u.place(u,area,0,todayWeatherTop,1920,590)
        u.place(u,night.overview,0,826,1920,244)
        u.place(u,night.detail,0,128,1920,952)
        u.onTabFocus={night.close(false,focus=false)}
        update()
        link()
        u.focus(a.focusKey,entry())
    }
    override fun enter(tabs:List<View>) {
        this.tabs=tabs
        night.enter()
        update()
        if(a.focusKey?.startsWith("nav:")!=false) strip?.scrollTo(0,0)
        link()
        u.focus(a.focusKey,entry())
    }

    override fun leave() {night.leave();dim(false)}
    override fun release() {night.leave()}
    internal fun entry():View=weatherRows.firstOrNull()?.firstOrNull() ?: night.overviewRow.firstOrNull() ?: tabs.first {it.tag=="nav:today"}
    internal fun link() {
        val dashboard=weatherRows+listOf(night.overviewRow).filter {it.isNotEmpty()}
        u.linkRows(listOf(tabs)+dashboard)
        // Down from any tab enters the first control of the dashboard, or the open game.
        val first=if(night.open) night.focusTarget() else dashboard.firstOrNull()?.firstOrNull()
        first?.let {view->tabs.forEach {it.nextFocusDownId=view.id}}
    }
    fun weatherChanged() {updateWeather();if(!night.open) link()}
    fun nightChanged() {night.update();if(!night.open) link()}
    fun boxChanged()=night.boxChanged()
    fun boxAllowed()=night.boxAllowed()
    internal val matchOpen get()=night.open
    /** Back closes an open game first. */
    fun back():Boolean {
        if(!night.open) return false
        night.close(true);return true
    }
    /** The split view takes the place of the dashboard, which keeps its state underneath. */
    internal fun dim(hidden:Boolean) {
        for(view in listOf(eyebrow,date,source,area,night.overview)) view.visibility=if(hidden) View.INVISIBLE else View.VISIBLE
    }
    internal fun focusAboveResults() {
        link()
        (weatherRows.lastOrNull()?.firstOrNull() ?: tabs.first {it.tag=="nav:today"}).requestFocus()
    }

    private fun clock(time:Instant,f:Forecast?)=DateTimeFormatter.ofPattern("HH:mm",locale).withZone(f?.zone ?: weather.place.zoneId).format(time)
    private fun freshness(now:Instant):String {
        val state=weather.state
        if(a.demo) return t("Démonstration · données fictives","Demo · fictional data")
        if(!weather.consent || state.forecast==null) return if(weather.consent) "Open-Meteo.com · CC BY 4.0" else ""
        val zone=weather.place.zoneId
        val saved=Instant.ofEpochMilli(state.saved)
        val sameDay=saved.atZone(zone).toLocalDate()==now.atZone(zone).toLocalDate()
        val at=DateTimeFormatter.ofPattern(if(sameDay) "HH:mm" else "d MMM HH:mm",locale).withZone(zone).format(saved)
        val age=when {
            !weather.connected()->t("Hors ligne · données de ","Offline · data from ")+at
            state.failed->t("Actualisation impossible · données de ","Refresh failed · data from ")+at
            now.toEpochMilli()-state.saved>=weatherStaleMs->t("Données anciennes · ","Old data · ")+at
            else->t("Mis à jour ","Updated ")+at
        }
        return "Open-Meteo.com · CC BY 4.0   ·   "+age+if(state.loading) t("   ·   Actualisation…","   ·   Refreshing…") else ""
    }

    /** Rebuilds the weather only when something shown changed; the focus and the scroll position stay. */
    fun update() {
        updateWeather()
        night.update()
    }
    private fun updateWeather() {
        val now=Instant.ofEpochMilli(weather.now())
        val place=weather.place
        val state=weather.state
        val today=now.atZone(place.zoneId).toLocalDate()
        val day=today.format(DateTimeFormatter.ofPattern("EEEE d MMMM",locale)).replaceFirstChar {it.titlecase(locale)}
        if(date.text.toString()!=day) date.text=day
        val line=freshness(now)
        if(source.text.toString()!=line) source.text=line
        val forecast=state.forecast?.takeIf {a.demo || weather.consent}
        val reading=forecast?.let {weatherNow(it,now)}
        val hours=forecast?.let {upcomingHours(it,now)}.orEmpty()
        val days=forecast?.let {forecastDays(it,now)}.orEmpty()
        val mode=when {
            !a.demo && !weather.consent->"off"
            forecast==null->if(state.failed || !weather.connected()) "unavailable" else "loading"
            reading==null && hours.isEmpty()->"expired"
            else->"ready"
        }
        val next=listOf(mode,place,reading,hours,days,today,forecast==null && !weather.connected(),reading?.let {sunEvent(forecast!!,now)})
        if(next==built) return
        built=next
        val focused=(area.findFocus()?.tag as? String)
        val scrolled=strip?.scrollX ?: 0
        area.removeAllViews();strip=null
        weatherRows=when(mode) {
            "ready"->ready(forecast!!,reading,hours,days,today,now)
            "off"->notice(t("Météo désactivée","Weather is off"),
                t("Activez Open-Meteo pour afficher la météo de ${place.name}. Rien n’est demandé sans votre accord.",
                    "Enable Open-Meteo to see the weather in ${place.name}. Nothing is requested without your consent."),
                listOf(Triple("today:enable",t("Activer la météo","Enable weather")) {weather.consentMenu()}))
            "loading"->notice(t("Chargement de la météo…","Loading the weather…"),place.name,
                listOf(Triple("today:options",t("Options météo","Weather options")) {weather.menu()}))
            else->notice(if(mode=="expired") t("Prévisions expirées","Forecast expired") else t("Prévisions indisponibles","Forecast unavailable"),
                when {
                    !weather.connected()->t("Le téléviseur est hors ligne et aucune prévision à jour n’est enregistrée.","The TV is offline and no current forecast is saved.")
                    state.failed->t("Open-Meteo n’a pas répondu. NOVA réessaiera plus tard.","Open-Meteo did not answer. NOVA will try again later.")
                    else->t("La dernière prévision enregistrée est trop ancienne.","The last saved forecast is too old.")
                },
                listOf(Triple("today:retry",t("Réessayer","Try again")) {weather.refresh()},
                    Triple("today:options",t("Options météo","Weather options")) {weather.menu()}))
        }
        strip?.let {view->view.post {view.scrollTo(scrolled,0)}}
        if(a.todayView===this) {
            link()
            if(focused!=null) u.focus(focused,entry())
        }
    }

    private fun notice(title:String,text:String,actions:List<Triple<String,String,()->Unit>>):List<List<View>> {
        val box=u.frame().apply {background=u.shape(todayCard,22)}
        u.place(area,box,76,0,1768,356)
        u.place(box,u.label(title,44,NovaDesign.pearl,"sans-serif-light"),52,56,1660,62)
        u.place(box,u.label(text,26,NovaDesign.muted,lines=3),52,132,1300,80)
        val buttons=actions.mapIndexed {i,(key,label,action)->
            u.button(label,key,primary=i==0,lift=false,click=action).also {u.place(box,it,52+i*338,250,318,62)}
        }
        return listOf(buttons)
    }

    private fun sunEvent(f:Forecast,now:Instant):String? {
        val events=f.days.flatMap {day->listOfNotNull(day.sunrise?.let {it to t("Lever ","Sunrise ")},day.sunset?.let {it to t("Coucher ","Sunset ")})}
        val next=events.filter {it.first>now}.minByOrNull {it.first} ?: return null
        if(Duration.between(now,next.first)>Duration.ofHours(24)) return null
        return next.second+clock(next.first,f)
    }

    private fun card(key:String,description:String,click:()->Unit):FrameLayout {
        val box=u.frame().apply {background=u.shape(todayCard,20)}
        u.interactive(box,key,20,lift=false,click=click)
        box.contentDescription=description
        return box
    }
    private fun symbol(box:FrameLayout,code:Int?,night:Boolean,x:Int,y:Int,side:Int) {
        u.place(box,ImageView(a).apply {setImageDrawable(NovaSkyIcon(sky(code),night));importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO},x,y,side,side)
    }
    private fun text(box:FrameLayout,value:String,size:Int,color:Int,x:Int,y:Int,w:Int,h:Int,centred:Boolean=false,face:String="sans-serif"):TextView {
        val label=u.label(value,size,color,face)
        if(centred) label.gravity=Gravity.CENTER
        u.place(box,label,x,y,w,h)
        return label
    }
    private fun rain(chance:Int?)=t("Pluie ","Rain ")+percent(chance)
    private fun dayName(d:LocalDate,today:LocalDate)=if(d==today) t("Aujourd’hui","Today") else
        d.format(DateTimeFormatter.ofPattern("EEE d",locale)).replaceFirstChar {it.titlecase(locale)}

    private fun ready(f:Forecast,reading:WeatherReading?,hours:List<WeatherHour>,days:List<WeatherDay>,today:LocalDate,now:Instant):List<List<View>> {
        val todays=days.firstOrNull {it.date==today}
        val place=weather.place
        val range="Min "+degrees(todays?.min)+"   Max "+degrees(todays?.max)
        val first=t("Ressenti ","Feels like ")+degrees(reading?.apparent)+"   ·   "+range
        val chance=todays?.chance ?: reading?.chance
        val second=rain(chance)+"   ·   "+t("Vent ","Wind ")+(reading?.wind?.let {Math.round(it).toString()+" km/h"} ?: "—")
        val third=listOfNotNull(reading?.humidity?.let {t("Humidité ","Humidity ")+percent(it)},sunEvent(f,now),
            if(reading?.observed==false) t("Prévision de l’heure","Forecast for this hour") else null).joinToString("   ·   ")
        val sky=reading?.let {skyText(it.code,fr)} ?: t("Conditions actuelles indisponibles","Current conditions unavailable")
        val current=card("today:now",listOf(place.name,degrees(reading?.temperature),sky,first,second,third).filter {it.isNotEmpty()}.joinToString(", ")) {weather.menu()}
        u.place(area,current,76,0,600,356)
        text(current,place.name.uppercase(locale),22,amber,30,20,540,30,face="sans-serif-medium").letterSpacing=.12f
        symbol(current,reading?.code,isNight(reading?.day,now,f),26,62,136)
        text(current,degrees(reading?.temperature),118,NovaDesign.pearl,188,62,382,136,face="sans-serif-light")
        text(current,sky,33,NovaDesign.pearl,30,206,540,42)
        text(current,first,24,NovaDesign.pearl,30,254,545,32)
        text(current,second,23,NovaDesign.muted,30,290,545,30)
        text(current,third,18,NovaDesign.muted,30,324,545,24)

        u.place(area,u.label(t("Heure par heure","Hour by hour"),24,NovaDesign.muted),704,0,500,32)
        val row=LinearLayout(a).apply {clipChildren=false;clipToPadding=false;setPadding(u.px(12),u.px(6),u.px(12),u.px(6))}
        val margin=u.px(12)
        val scroll=object:HorizontalScrollView(a) {
            // The first and the last hour keep their whole outline when focused.
            override fun computeScrollDeltaToGetChildRectOnScreen(rect:Rect)=
                super.computeScrollDeltaToGetChildRectOnScreen(Rect(rect.left-margin,rect.top,rect.right+margin,rect.bottom))
        }.apply {isFocusable=false;isHorizontalScrollBarEnabled=false;addView(row)}
        strip=scroll
        // A plain frame clips its child, here to the bounds of the scroller: NOVA frames do not.
        u.place(area,FrameLayout(a).apply {addView(scroll,-1,-1)},692,36,1164,320)
        var previous=today
        val hourCards=hours.map {hour->
            val local=hour.time.atZone(f.zone)
            val d=local.toLocalDate()
            val label=if(fr) local.hour.toString()+" h" else DateTimeFormatter.ofPattern("HH:mm",locale).format(local)
            val caption=when {
                d==today->""
                d!=previous && d==today.plusDays(1)->t("DEMAIN","TOMORROW")
                else->d.format(DateTimeFormatter.ofPattern("EEE d",locale)).uppercase(locale)
            }
            val turn=d!=previous
            previous=d
            val description=listOf(dayName(d,today),label,degrees(hour.temperature),skyText(hour.code,fr),rain(hour.chance)).joinToString(", ")
            val box=card("today:hour:"+hour.time.epochSecond,description) {detail(dayName(d,today)+" · "+label,description)}
            row.addView(box,LinearLayout.LayoutParams(u.px(128),u.px(308)).apply {rightMargin=u.px(14)})
            text(box,caption,17,if(turn) amber else NovaDesign.muted,0,14,128,24,true,"sans-serif-medium")
            text(box,label,28,NovaDesign.pearl,0,44,128,36,true,"sans-serif-medium")
            symbol(box,hour.code,isNight(hour.day,hour.time,f),26,96,76)
            text(box,degrees(hour.temperature),42,NovaDesign.pearl,0,188,128,52,true)
            text(box,rain(hour.chance),19,rainInk,0,256,128,28,true)
            box as View
        }

        u.place(area,u.label(t("Sur 7 jours","7-day forecast"),24,NovaDesign.muted),76,372,600,32)
        val dayCards=days.mapIndexed {i,day->
            val name=dayName(day.date,today)
            val description=listOf(name,skyText(day.code,fr),"Min "+degrees(day.min),"Max "+degrees(day.max),rain(day.chance)).joinToString(", ")
            val sun=listOfNotNull(day.sunrise?.let {t("Lever ","Sunrise ")+clock(it,f)},day.sunset?.let {t("Coucher ","Sunset ")+clock(it,f)}).joinToString("   ·   ")
            val box=card("today:day:"+day.date,description) {detail(name,listOf(description,sun).filter {it.isNotEmpty()}.joinToString("\n"))}
            u.place(area,box,76+i*255,410,238,172)
            text(box,name,26,NovaDesign.pearl,0,12,238,34,true,"sans-serif-medium")
            symbol(box,day.code,false,22,54,78)
            text(box,degrees(day.max),42,NovaDesign.pearl,116,52,116,50)
            text(box,degrees(day.min),27,NovaDesign.muted,118,102,116,34)
            text(box,rain(day.chance),19,rainInk,0,138,238,26,true)
            box as View
        }
        return listOf(listOf<View>(current)+hourCards,dayCards).filter {it.isNotEmpty()}
    }
    private fun detail(title:String,body:String)=a.menu(title,body,listOf(a.getString(R.string.n_close) to {}),bodyLines=6)
}
