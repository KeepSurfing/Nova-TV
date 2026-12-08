package dev.plume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val paris:ZoneId=ZoneId.of("Europe/Paris")
private fun at(local:String):Instant=ZonedDateTime.parse(local+"[Europe/Paris]").toInstant()

/** A response in the provider's shape: hourly instants in seconds, daily stamps at local midnight. */
private fun answer(from:Instant,hours:Int=48,days:Int=7,offset:Int=3600,observed:Instant=from,gaps:Boolean=false):String {
    val first=from.atZone(paris).toLocalDate()
    val start=from.epochSecond/3600*3600
    fun list(n:Int,value:(Int)->Any?)=JSONArray().apply {for(i in 0 until n) put(value(i) ?: JSONObject.NULL)}
    val dayStarts=(0 until days).map {first.plusDays(it.toLong()).atStartOfDay(paris).toEpochSecond()}
    return JSONObject().put("timezone","Europe/Paris").put("utc_offset_seconds",offset)
        .put("current",JSONObject().put("time",observed.epochSecond).put("temperature_2m",12.4).put("apparent_temperature",if(gaps) JSONObject.NULL else 10.2)
            .put("weather_code",2).put("is_day",1).put("wind_speed_10m",18.2).put("relative_humidity_2m",78).put("precipitation",0))
        .put("hourly",JSONObject().put("time",list(hours) {start+it*3600L}).put("temperature_2m",list(hours) {if(gaps && it==2) null else 5.0+it%9})
            .put("precipitation_probability",list(hours) {if(gaps) null else 10}).put("weather_code",list(hours) {3}).put("is_day",list(hours) {0}))
        .put("daily",JSONObject().put("time",list(days) {dayStarts[it]}).put("weather_code",list(days) {61})
            .put("temperature_2m_max",list(days) {14.0}).put("temperature_2m_min",list(days) {if(gaps && it==0) null else 8.0})
            .put("precipitation_probability_max",list(days) {if(gaps) null else 40})
            .put("sunrise",list(days) {dayStarts[it]+8*3600}).put("sunset",list(days) {dayStarts[it]+17*3600}))
        .toString()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaWeatherTest {
    @Test fun missingMeasuresStayMissingAndAreNeverZeros() {
        val now=at("2026-12-05T16:35+01:00")
        val f=parseForecast(answer(now,gaps=true),paris)
        assertNull(f.now!!.apparent);assertNull(f.hours[2].temperature);assertNull(f.hours[0].chance)
        assertNull(f.days[0].min);assertNull(f.days[0].chance)
        assertEquals("—",degrees(null));assertEquals("—",percent(null));assertEquals("0°",degrees(-.2));assertEquals("0 %",percent(0))
        assertThrows(Exception::class.java) {parseForecast("""{"error":true,"reason":"x"}""",paris)}
        assertThrows(Exception::class.java) {parseForecast("""{"hourly":{"time":[]},"daily":{}}""",paris)}
        assertThrows(Exception::class.java) {parseForecast("<html>blocked</html>",paris)}
        val wild=parseForecast("""{"hourly":{"time":[${now.epochSecond}],"temperature_2m":[999],"precipitation_probability":[250],"weather_code":[1234]}}""",paris)
        assertNull(wild.hours[0].temperature);assertNull(wild.hours[0].chance);assertNull(wild.hours[0].code);assertNull(wild.hours[0].day)
    }

    @Test fun theHourlyRowStartsAfterNowAndRunsIntoTheNextDay() {
        val afternoon=at("2026-12-05T16:35+01:00")
        val f=parseForecast(answer(at("2026-12-05T00:10+01:00")),paris)
        fun hours(now:Instant,n:Int=8)=upcomingHours(f,now,n).map {it.time.atZone(paris).hour}
        assertEquals(listOf(17,18,19,20,21,22,23,0),hours(afternoon))
        assertEquals(listOf(0,1,2,3,4,5,6,7),hours(at("2026-12-05T23:35+01:00")))
        assertEquals(LocalDate.parse("2026-12-06"),upcomingHours(f,at("2026-12-05T23:35+01:00")).first().time.atZone(paris).toLocalDate())
        // The window advances with the clock alone, without a new answer.
        assertEquals(18,hours(at("2026-12-05T17:00+01:00")).first())
        assertEquals(24,upcomingHours(f,afternoon).size)
    }

    @Test fun theClockChangesNeitherInventNorLoseAnHour() {
        val autumn=parseForecast(answer(at("2026-10-24T22:30+02:00"),offset=7200),paris)
        assertEquals(listOf(23,0,1,2,2,3,4),upcomingHours(autumn,at("2026-10-24T22:30+02:00"),7).map {it.time.atZone(paris).hour})
        assertEquals((0..6).map {LocalDate.parse("2026-10-24").plusDays(it.toLong())},autumn.days.map {it.date})
        val spring=parseForecast(answer(at("2027-03-27T23:30+01:00"),offset=3600),paris)
        assertEquals(listOf(0,1,3,4),upcomingHours(spring,at("2027-03-27T23:30+01:00"),4).map {it.time.atZone(paris).hour})
        assertEquals((0..6).map {LocalDate.parse("2027-03-27").plusDays(it.toLong())},spring.days.map {it.date})
    }

    @Test fun maintenantUsesARecentObservationThenTheForecastThenNothing() {
        val seen=at("2026-12-05T16:30+01:00")
        val f=parseForecast(answer(seen,observed=seen),paris)
        val fresh=weatherNow(f,seen.plusSeconds(20*60))!!
        assertTrue(fresh.observed);assertEquals(12.4,fresh.temperature!!,.001);assertEquals(10,fresh.chance)
        val later=weatherNow(f,seen.plusSeconds(3*3600))!!
        assertFalse(later.observed);assertNull(later.apparent);assertNull(later.wind)
        assertNull(weatherNow(f,seen.plusSeconds(90L*86400)))
        assertTrue(upcomingHours(f,seen.plusSeconds(90L*86400)).isEmpty());assertTrue(forecastDays(f,seen.plusSeconds(90L*86400)).isEmpty())
        assertEquals("Aujourd’hui comes first",LocalDate.parse("2026-12-06"),forecastDays(f,seen.plusSeconds(86400)).first().date)
    }

    @Test fun nightIsNeverDrawnWithASun() {
        val f=parseForecast(answer(at("2026-12-05T12:00+01:00")),paris)
        assertTrue(isNight(false,at("2026-12-05T12:00+01:00"),f));assertFalse(isNight(true,at("2026-12-05T23:00+01:00"),f))
        // Without the provider's flag, the day's sunrise and sunset decide.
        assertTrue(isNight(null,at("2026-12-05T07:30+01:00"),f));assertFalse(isNight(null,at("2026-12-05T12:00+01:00"),f))
        assertTrue(isNight(null,at("2026-12-05T18:00+01:00"),f))
        for(kind in Sky.entries) for(night in listOf(false,true)) {
            val bitmap=Bitmap.createBitmap(100,100,Bitmap.Config.ARGB_8888)
            NovaSkyIcon(kind,night).apply {setBounds(0,0,100,100)}.draw(Canvas(bitmap))
            assertTrue("$kind draws",(0 until 100).any {y->(0 until 100).any {x->bitmap.getPixel(x,y)!=0}})
            bitmap.recycle()
        }
        for(code in listOf(0,1,2,3,45,48,51,53,55,56,57,61,63,65,66,67,71,73,75,77,80,81,82,85,86,95,96,99))
            assertNotEquals("code $code",Sky.UNKNOWN,sky(code))
        assertEquals("Conditions inconnues",skyText(null,true));assertEquals(Sky.UNKNOWN,sky(42))
    }

    @Test fun addressesCarryTheCityOnlyAndPlacesAreValidated() {
        val url=forecastUrl(bordeaux)
        assertTrue(url.startsWith("https://api.open-meteo.com/v1/forecast?latitude=44.84&longitude=-0.58&"))
        assertTrue("timezone=Europe%2FParis" in url);assertTrue("timeformat=unixtime" in url);assertFalse("apikey" in url)
        assertEquals(bordeaux,decodePlace(bordeaux.encode()))
        assertNull(decodePlace("{}"));assertNull(decodePlace(null))
        assertNull(weatherPlace("x","",91.0,0.0,"Europe/Paris"));assertNull(weatherPlace("x","",0.0,0.0,"Nowhere/City"));assertNull(weatherPlace(" ","",0.0,0.0,"Europe/Paris"))
        assertEquals(45.76,weatherPlace("Lyon","",45.757814,4.832011,"Europe/Paris")!!.latitude,0.0)
        val found=parseCities("""{"results":[{"name":"Lyon","latitude":45.75,"longitude":4.85,"timezone":"Europe/Paris","country":"France","admin1":"Auvergne-Rhône-Alpes"},
            {"name":"Nowhere","latitude":1,"longitude":1},{"name":"Lyons","latitude":40.2,"longitude":-105.2,"timezone":"America/Denver"}]}""")
        assertEquals(listOf("Lyon","Lyons"),found.map {it.name});assertEquals("Auvergne-Rhône-Alpes, France",found[0].area);assertEquals("",found[1].area)
        assertTrue(parseCities("{}").isEmpty())
    }

    @Test fun theCacheHoldsOneForecastAndSurvivesDamage() {
        val file=File(RuntimeEnvironment.getApplication().cacheDir,"w-test/forecast")
        val cache=WeatherCache(file)
        assertNull(cache.read())
        cache.write(WeatherEntry("a",5,byteArrayOf(1,2,3)));cache.write(WeatherEntry("b",9,byteArrayOf(4)))
        val read=cache.read()!!
        assertEquals("b",read.place);assertEquals(9,read.saved);assertArrayEquals(byteArrayOf(4),read.bytes)
        assertEquals(1,file.parentFile!!.listFiles()!!.size)
        file.writeBytes(byteArrayOf(0,1));assertNull(cache.read())
        cache.clear();assertFalse(file.exists())
    }

    private class Screen(val a:NovaHomeActivity) {
        fun settle(ms:Long=600) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)) }
        /** Waits for the worker thread of the weather controller. */
        fun until(what:String,condition:()->Boolean) {
            val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10)
            while(!condition() && System.nanoTime()<end) { Thread.sleep(10);settle(20) }
            assertTrue(what,condition())
        }
        fun quiet() { repeat(15) {Thread.sleep(10);settle(20)} }
        fun view(tag:String)=requireNotNull(a.ui.findViewWithTag<View>(tag)) {tag+" on "+a.page}
        fun focused()=a.ui.findFocus()?.tag?.toString()
        fun key(code:Int) { for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(action,code));settle() }
        fun move(direction:Int) { a.ui.findFocus()?.focusSearch(direction)?.requestFocus();settle() }
        fun open() { a.go("today",true,"nav:today");settle() }
        fun source()=(view("today:source") as TextView).text.toString()
        fun texts(root:View):List<String> = if(root is TextView) listOf(root.text.toString()) else if(root is android.view.ViewGroup) (0 until root.childCount).flatMap {texts(root.getChildAt(it))} else emptyList()
        fun hours():List<View> {
            fun collect(v:View):List<View> = if(v.tag?.toString()?.startsWith("today:hour:")==true) listOf(v) else if(v is android.view.ViewGroup) (0 until v.childCount).flatMap {collect(v.getChildAt(it))} else emptyList()
            return collect(a.ui)
        }
        fun snap(name:String) {
            val root=a.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap));save(bitmap,name)
        }
    }
    private fun withActivity(block:Screen.()->Unit) {
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val screen=Screen(ctrl.get())
            screen.until("demo feed loaded") {screen.a.loaded}
            screen.settle()
            screen.block()
        } finally { ctrl.pause().stop().destroy() }
    }

    private class Provider(var reply:(String)->ByteArray):WeatherSource {
        val calls=java.util.Collections.synchronizedList(mutableListOf<String>())
        override fun fetch(url:String):ByteArray { calls+=url;return reply(url) }
    }
    private fun Screen.live(clock:LongArray,provider:Provider) {
        a.toggleDemo("real");settle()
        a.wallClock={clock[0]};a.weather.source=provider;a.weather.connected={true}
    }

    @Test fun nothingIsAskedBeforeConsentAndTheForecastIsAskedOnceThenKept()=withActivity {
        val clock=longArrayOf(at("2026-12-05T16:35+01:00").toEpochMilli())
        val provider=Provider {answer(Instant.ofEpochMilli(clock[0])).toByteArray()}
        live(clock,provider)
        open();quiet()
        assertTrue("no request without consent",provider.calls.isEmpty())
        assertNotNull(view("today:enable"));snap("v90-today-off")
        key(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals("today:enable",focused())
        a.weather.enable()
        until("forecast shown") {a.ui.findViewWithTag<View>("today:now")!=null}
        assertEquals(1,provider.calls.size);assertTrue(provider.calls[0].startsWith(WEATHER_FORECAST))
        assertTrue(source(),source().startsWith("Open-Meteo.com · CC BY 4.0   ·   Mis à jour 16:35"))
        // Leaving and coming back within the refresh interval costs nothing.
        a.go("home",true,"nav:home");settle();clock[0]+=20*60_000;open();quiet()
        assertEquals(1,provider.calls.size)
        a.go("home",true,"nav:home");settle();clock[0]+=40*60_000;open()
        until("old data asked again") {provider.calls.size==2}
        quiet();assertEquals(2,provider.calls.size)
        // The page off screen stays quiet however long it takes.
        a.go("home",true,"nav:home");clock[0]+=5*3600_000;settle(10*60_000);quiet()
        assertEquals(2,provider.calls.size)
    }

    @Test fun failuresBackOffKeepTheLastForecastAndSayHowOldItIs()=withActivity {
        val clock=longArrayOf(at("2026-12-05T10:00+01:00").toEpochMilli())
        var broken=false
        val provider=Provider {if(broken) throw java.io.IOException("blocked") else answer(Instant.ofEpochMilli(clock[0])).toByteArray()}
        live(clock,provider)
        a.prefs.edit().putBoolean("weather_network",true).apply();open()
        until("first forecast") {a.ui.findViewWithTag<View>("today:now")!=null}
        broken=true;clock[0]+=3*3600_000;settle(61_000)
        until("failure reported") {a.weather.state.failed}
        quiet();val asked=provider.calls.size
        assertNotNull("the last forecast stays",a.ui.findViewWithTag<View>("today:now"))
        assertTrue(source(),"Actualisation impossible · données de 10:00" in source())
        snap("v90-today-stale")
        settle(500);quiet();assertEquals("no immediate retry",asked,provider.calls.size)
        clock[0]+=61_000;settle(61_000);until("retried after the delay") {provider.calls.size==asked+1}
        quiet();clock[0]+=61_000;settle(61_000);quiet()
        assertEquals("the delay doubles",asked+1,provider.calls.size)
        // A request to slow down is respected even when the viewer asks.
        provider.reply={throw WeatherHttp(429,0)}
        a.weather.refresh();until("429 received") {provider.calls.size==asked+2}
        quiet();a.weather.refresh();quiet()
        assertEquals(asked+2,provider.calls.size)
        // Far beyond the forecast: an explicit state, not old figures.
        a.go("home",true,"nav:home");settle();clock[0]+=30L*86_400_000;open();quiet()
        assertNull(a.ui.findViewWithTag<View>("today:now"));assertNotNull(view("today:retry"))
    }

    @Test fun theSavedForecastIsReadAgainAndRevokingConsentErasesIt()=withActivity {
        val clock=longArrayOf(at("2026-12-05T10:00+01:00").toEpochMilli())
        val provider=Provider {answer(Instant.ofEpochMilli(clock[0])).toByteArray()}
        live(clock,provider)
        a.prefs.edit().putBoolean("weather_network",true).apply();open()
        until("first forecast") {a.ui.findViewWithTag<View>("today:now")!=null}
        val file=File(a.cacheDir,"weather/forecast")
        until("saved") {file.isFile}
        val other=NovaWeather(a,WeatherCache(file))
        other.source=Provider {throw java.io.IOException("offline")}
        other.enter();until("read from disk") {other.state.forecast!=null};other.close()
        // Another city starts again, without the previous figures.
        a.weather.choose(weatherPlace("Lyon","France",45.76,4.84,"Europe/Paris")!!)
        until("the new city is asked") {provider.calls.size==2 && a.weather.state.forecast!=null}
        assertTrue("latitude=45.76&longitude=4.84" in provider.calls[1])
        assertTrue(texts(view("today:now")).contains("LYON"))
        a.weather.disable();quiet()
        assertFalse(a.weather.consent);assertNull(a.weather.state.forecast);assertFalse(file.exists())
        assertNotNull(view("today:enable"))
        assertFalse("consent is never exported",String(SettingsTransfer.encode(a.prefs.all)).contains("weather"))
    }

    @Test fun theDashboardIsReachedAndCrossedWithTheRemote()=withActivity {
        a.go("nba",true,"nav:nba");settle();view("nav:nba").requestFocus();settle()
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("today",a.page);assertEquals("nav:today",focused())
        assertEquals(listOf("home","tv","nba","today","discover","apps","settings"),novaSections)
        until("demo weather") {a.ui.findViewWithTag<View>("today:now")!=null}
        snap("v90-today")
        key(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals("today:now",focused())
        move(View.FOCUS_RIGHT);val first=focused()!!;assertTrue(first,first.startsWith("today:hour:"))
        move(View.FOCUS_LEFT);assertEquals("today:now",focused())
        move(View.FOCUS_RIGHT)
        val hours=hours();assertEquals(24,hours.size)
        repeat(23) {move(View.FOCUS_RIGHT)}
        assertEquals(hours.last().tag,focused());snap("v90-today-last-hour")
        val last=hours.last()
        val scroller=last.parent.parent as android.widget.HorizontalScrollView
        assertTrue("the last hour is whole",last.right<=scroller.scrollX+scroller.width && last.left>=scroller.scrollX)
        assertTrue("hours scrolled away stay out of sight",(scroller.parent as android.view.ViewGroup).clipChildren)
        move(View.FOCUS_DOWN);assertTrue(focused(),focused()!!.startsWith("today:day:"))
        move(View.FOCUS_UP);move(View.FOCUS_UP);assertEquals("nav:today",focused())
        // Discover follows, then back.
        key(KeyEvent.KEYCODE_DPAD_RIGHT);assertEquals("discover",a.page);key(KeyEvent.KEYCODE_DPAD_LEFT);assertEquals("today",a.page)
        a.onBackPressed();settle();assertEquals("home",a.page)
    }

    @Test fun theMinuteTickMovesTheWindowWithoutMovingTheFocus()=withActivity {
        val clock=longArrayOf(at("2026-12-05T16:59+01:00").toEpochMilli())
        val provider=Provider {answer(Instant.ofEpochMilli(clock[0])).toByteArray()}
        live(clock,provider)
        a.prefs.edit().putBoolean("weather_network",true).apply();open()
        until("forecast") {a.ui.findViewWithTag<View>("today:now")!=null}
        val third=hours()[2].tag.toString()
        view(third).requestFocus();settle()
        val before=hours().size;val head=hours().first().tag
        clock[0]+=2*60_000;settle(61_000)
        assertNotEquals("17 h has begun and left the row",head,hours().first().tag)
        assertEquals(third,focused());assertEquals(before,hours().size);assertEquals(1,provider.calls.size)
    }

    @Test fun theBadgeAndTheTabsDoNotOverlap()=withActivity {
        open()
        val pill=view("nav-pill");val clock=a.ui.chrome
        val badge=(0 until clock.childCount).map {clock.getChildAt(it)}.filterIsInstance<TextView>().single {it.text.toString()=="Démo"}
        assertTrue("pill ${pill.right}, badge ${badge.left}",pill.right<=badge.left)
        assertEquals("Aujourd’hui",(view("nav:today") as TextView).text.toString())
        val tab=view("nav:today") as TextView
        assertTrue("the name fits its tab",tab.paint.measureText(tab.text.toString())<tab.width)
    }
}

private fun save(bitmap:Bitmap,name:String) {
    val out=File(System.getProperty("user.dir"),"build/reports/nova-views").apply {mkdirs()}
    File(out,name+".png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
    bitmap.recycle()
}
