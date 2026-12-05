package dev.plume

import java.net.URLEncoder
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** Open-Meteo, free for non-commercial use without a key or an account. Data under CC BY 4.0: see PRIVACY.md. */
internal const val WEATHER_FORECAST="https://api.open-meteo.com/v1/forecast"
internal const val WEATHER_GEOCODING="https://geocoding-api.open-meteo.com/v1/search"
internal const val WEATHER_SOURCE="https://open-meteo.com/"

/** A city, never the address of the viewer: coordinates are kept to two decimals, about a kilometre. */
internal data class WeatherPlace(val name:String,val area:String,val latitude:Double,val longitude:Double,val zone:String) {
    val zoneId:ZoneId get()=ZoneId.of(zone)
    val key get()=String.format(Locale.ROOT,"%.2f/%.2f/%s",latitude,longitude,zone)
    fun encode():String=JSONObject().put("name",name).put("area",area).put("lat",latitude).put("lon",longitude).put("zone",zone).toString()
}

internal fun weatherPlace(name:String?,area:String,latitude:Double,longitude:Double,zone:String?):WeatherPlace? {
    val city=name?.trim()?.take(60)?.takeIf {it.isNotEmpty()} ?: return null
    if(!latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    val id=zone?.takeIf {runCatching {ZoneId.of(it)}.isSuccess} ?: return null
    fun round(v:Double)=Math.round(v*100)/100.0
    return WeatherPlace(city,area.trim().take(90),round(latitude),round(longitude),id)
}

internal fun decodePlace(raw:String?):WeatherPlace?=runCatching {
    val o=JSONObject(requireNotNull(raw))
    weatherPlace(o.getString("name"),o.optString("area"),o.getDouble("lat"),o.getDouble("lon"),o.getString("zone"))
}.getOrNull()

internal val bordeaux=WeatherPlace("Bordeaux","Nouvelle-Aquitaine, France",44.84,-0.58,"Europe/Paris")

internal fun forecastUrl(p:WeatherPlace)=WEATHER_FORECAST+
    String.format(Locale.ROOT,"?latitude=%.2f&longitude=%.2f",p.latitude,p.longitude)+
    "&current=temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m,relative_humidity_2m,precipitation"+
    "&hourly=temperature_2m,precipitation_probability,weather_code,is_day"+
    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset"+
    "&timezone="+URLEncoder.encode(p.zone,"UTF-8")+"&timeformat=unixtime&forecast_days=7"

internal fun citySearchUrl(query:String,language:String)=WEATHER_GEOCODING+"?name="+URLEncoder.encode(query.trim().take(60),"UTF-8")+
    "&count=8&language="+(if(language=="fr") "fr" else "en")+"&format=json"

/** Every measure may be missing: an absent value stays absent and is never shown as a zero. */
internal data class WeatherNow(val time:Instant,val temperature:Double?,val apparent:Double?,val code:Int?,val day:Boolean?,
    val wind:Double?,val humidity:Int?,val precipitation:Double?)
internal data class WeatherHour(val time:Instant,val temperature:Double?,val chance:Int?,val code:Int?,val day:Boolean?)
internal data class WeatherDay(val date:LocalDate,val code:Int?,val min:Double?,val max:Double?,val chance:Int?,
    val sunrise:Instant?,val sunset:Instant?)
internal data class Forecast(val zone:ZoneId,val now:WeatherNow?,val hours:List<WeatherHour>,val days:List<WeatherDay>)

private fun JSONObject.number(key:String,range:ClosedRange<Double>):Double? =
    if(isNull(key)) null else optDouble(key).takeIf {it.isFinite() && it in range}
private fun JSONArray?.number(i:Int,range:ClosedRange<Double>):Double? =
    if(this==null || i>=length() || isNull(i)) null else optDouble(i).takeIf {it.isFinite() && it in range}
private fun moment(seconds:Double?)=seconds?.let {Instant.ofEpochSecond(it.toLong())}
private val temperatures=-100.0..70.0
private val shares=0.0..100.0
private val codes=0.0..99.0
private val flags=0.0..1.0
private val epochs=1.0..4.0e9

internal fun parseForecast(json:String,zone:ZoneId):Forecast {
    val root=JSONObject(json)
    require(!root.optBoolean("error")) {"Forecast refused"}
    val now=root.optJSONObject("current")?.let {c->
        moment(c.number("time",epochs))?.let {time->
            WeatherNow(time,c.number("temperature_2m",temperatures),c.number("apparent_temperature",temperatures),
                c.number("weather_code",codes)?.toInt(),c.number("is_day",flags)?.let {it>0.5},c.number("wind_speed_10m",0.0..500.0),
                c.number("relative_humidity_2m",shares)?.toInt(),c.number("precipitation",0.0..2000.0))
        }
    }
    val hourly=root.optJSONObject("hourly")
    val hourTimes=hourly?.optJSONArray("time")
    val hours=(0 until minOf(hourTimes?.length() ?: 0,240)).mapNotNull {i->
        val time=moment(hourTimes.number(i,epochs)) ?: return@mapNotNull null
        WeatherHour(time,hourly!!.optJSONArray("temperature_2m").number(i,temperatures),
            hourly.optJSONArray("precipitation_probability").number(i,shares)?.toInt(),
            hourly.optJSONArray("weather_code").number(i,codes)?.toInt(),hourly.optJSONArray("is_day").number(i,flags)?.let {it>0.5})
    }.distinctBy {it.time}.sortedBy {it.time}
    val daily=root.optJSONObject("daily")
    val dayTimes=daily?.optJSONArray("time")
    // A daily stamp is the local midnight shifted by the response offset. Twelve hours of margin keep the date right
    // when the clocks change inside the seven days.
    val offset=root.optInt("utc_offset_seconds",0).toLong()
    val days=(0 until minOf(dayTimes?.length() ?: 0,16)).mapNotNull {i->
        val stamp=dayTimes.number(i,epochs) ?: return@mapNotNull null
        val date=Instant.ofEpochSecond(stamp.toLong()+offset+12*3600).atZone(ZoneOffset.UTC).toLocalDate()
        WeatherDay(date,daily!!.optJSONArray("weather_code").number(i,codes)?.toInt(),
            daily.optJSONArray("temperature_2m_min").number(i,temperatures),daily.optJSONArray("temperature_2m_max").number(i,temperatures),
            daily.optJSONArray("precipitation_probability_max").number(i,shares)?.toInt(),
            moment(daily.optJSONArray("sunrise").number(i,epochs)),moment(daily.optJSONArray("sunset").number(i,epochs)))
    }.distinctBy {it.date}.sortedBy {it.date}
    require(hours.isNotEmpty() || days.isNotEmpty()) {"Empty forecast"}
    return Forecast(zone,now,hours,days)
}

internal fun parseCities(json:String):List<WeatherPlace> {
    val root=JSONObject(json)
    require(!root.optBoolean("error")) {"Search refused"}
    val results=root.optJSONArray("results") ?: return emptyList()
    return (0 until minOf(results.length(),8)).mapNotNull {i->
        val r=results.optJSONObject(i) ?: return@mapNotNull null
        val area=listOf("admin1","country").mapNotNull {k->r.optString(k).trim().takeIf {it.isNotEmpty()}}.distinct().joinToString(", ")
        weatherPlace(r.optString("name"),area,r.optDouble("latitude"),r.optDouble("longitude"),r.optString("timezone"))
    }.distinctBy {it.key to it.name}
}

/** What the « Maintenant » card shows: the last observation while it is recent, else the forecast of the running hour. */
internal data class WeatherReading(val temperature:Double?,val apparent:Double?,val code:Int?,val day:Boolean?,
    val wind:Double?,val humidity:Int?,val precipitation:Double?,val chance:Int?,val observed:Boolean)
internal val observationLife:Duration=Duration.ofMinutes(60)

internal fun weatherNow(f:Forecast,now:Instant):WeatherReading? {
    val hour=f.hours.lastOrNull {it.time<=now}?.takeIf {Duration.between(it.time,now)<Duration.ofHours(1)}
    val seen=f.now?.takeIf {Duration.between(it.time,now) in Duration.ofMinutes(-15)..observationLife}
    return when {
        seen!=null -> WeatherReading(seen.temperature,seen.apparent,seen.code,seen.day,seen.wind,seen.humidity,seen.precipitation,hour?.chance,true)
        hour!=null -> WeatherReading(hour.temperature,null,hour.code,hour.day,null,null,null,hour.chance,false)
        else -> null
    }
}
/** The hours that follow « Maintenant »: never an hour already begun, and across midnight without a gap. */
internal fun upcomingHours(f:Forecast,now:Instant,count:Int=24)=f.hours.filter {it.time>now}.take(count)
internal fun forecastDays(f:Forecast,now:Instant):List<WeatherDay> {
    val today=now.atZone(f.zone).toLocalDate()
    return f.days.filter {it.date>=today}.take(7)
}

internal enum class Sky { CLEAR, MOSTLY_CLEAR, PARTLY, OVERCAST, FOG, DRIZZLE, RAIN, SLEET, SNOW, SHOWERS, SNOW_SHOWERS, STORM, UNKNOWN }
/** WMO weather interpretation codes used by Open-Meteo. */
private val skies:Map<Int,Triple<Sky,String,String>> = mapOf(
    0 to Triple(Sky.CLEAR,"Ciel dégagé","Clear sky"),
    1 to Triple(Sky.MOSTLY_CLEAR,"Plutôt dégagé","Mainly clear"),
    2 to Triple(Sky.PARTLY,"Partiellement nuageux","Partly cloudy"),
    3 to Triple(Sky.OVERCAST,"Couvert","Overcast"),
    45 to Triple(Sky.FOG,"Brouillard","Fog"),
    48 to Triple(Sky.FOG,"Brouillard givrant","Rime fog"),
    51 to Triple(Sky.DRIZZLE,"Bruine légère","Light drizzle"),
    53 to Triple(Sky.DRIZZLE,"Bruine","Drizzle"),
    55 to Triple(Sky.DRIZZLE,"Bruine dense","Dense drizzle"),
    56 to Triple(Sky.SLEET,"Bruine verglaçante","Freezing drizzle"),
    57 to Triple(Sky.SLEET,"Bruine verglaçante dense","Dense freezing drizzle"),
    61 to Triple(Sky.RAIN,"Pluie faible","Light rain"),
    63 to Triple(Sky.RAIN,"Pluie","Rain"),
    65 to Triple(Sky.RAIN,"Forte pluie","Heavy rain"),
    66 to Triple(Sky.SLEET,"Pluie verglaçante","Freezing rain"),
    67 to Triple(Sky.SLEET,"Forte pluie verglaçante","Heavy freezing rain"),
    71 to Triple(Sky.SNOW,"Neige faible","Light snow"),
    73 to Triple(Sky.SNOW,"Neige","Snow"),
    75 to Triple(Sky.SNOW,"Forte neige","Heavy snow"),
    77 to Triple(Sky.SNOW,"Neige en grains","Snow grains"),
    80 to Triple(Sky.SHOWERS,"Averses faibles","Light showers"),
    81 to Triple(Sky.SHOWERS,"Averses","Showers"),
    82 to Triple(Sky.SHOWERS,"Fortes averses","Violent showers"),
    85 to Triple(Sky.SNOW_SHOWERS,"Averses de neige","Snow showers"),
    86 to Triple(Sky.SNOW_SHOWERS,"Fortes averses de neige","Heavy snow showers"),
    95 to Triple(Sky.STORM,"Orage","Thunderstorm"),
    96 to Triple(Sky.STORM,"Orage et grêle","Thunderstorm with hail"),
    99 to Triple(Sky.STORM,"Orage et forte grêle","Thunderstorm with heavy hail"))
internal fun sky(code:Int?)=skies[code]?.first ?: Sky.UNKNOWN
internal fun skyText(code:Int?,fr:Boolean)=skies[code]?.let {if(fr) it.second else it.third} ?: if(fr) "Conditions inconnues" else "Unknown conditions"

internal fun degrees(value:Double?)=value?.let {Math.round(it).toString()+"°"} ?: "—"
internal fun percent(value:Int?)=value?.let {"$it %"} ?: "—"
