package dev.plume

import android.content.Context
import android.graphics.*
import android.graphics.drawable.*
import java.time.*

internal object NovaDemo {
    const val available = true
    val scenarios = listOf("cinema","empty","missing","denied","offline","slow","long","invalid","episodes","season","nba_stale","nba_error","nba_empty","nba_extra")
    fun scenarioLabel(mode: String,fr: Boolean) = when(mode) {
        "episodes" -> if(fr) "Épisodes suivants et nouveaux" else "Next and new episodes"
        "season" -> if(fr) "Changement de saison" else "Season boundary"
        "nba_stale" -> if(fr) "NBA · cache ancien" else "NBA · stale cache"
        "nba_error" -> if(fr) "NBA · indisponible" else "NBA · unavailable"
        "nba_extra" -> if(fr) "NBA · prolongations et incidents" else "NBA · overtime and exceptions"
        else -> if(fr) "NBA · calendrier vide" else "NBA · empty calendar"
    }
    fun apps(): List<NovaApp> {
        fun studio(name: String, banner: Boolean): Drawable {
            val bmp=Bitmap.createBitmap(if(banner) 576 else 144,if(banner) 324 else 144,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(bmp); val pen=Paint(Paint.ANTI_ALIAS_FLAG)
            if(banner) {
                pen.shader=LinearGradient(0f,0f,576f,324f,0xff295759.toInt(),0xff14282f.toInt(),Shader.TileMode.CLAMP)
                canvas.drawRect(0f,0f,576f,324f,pen); pen.shader=null
                pen.style=Paint.Style.STROKE; pen.strokeWidth=2f; pen.color=0x5879b6aa
                for(i in 0..5) canvas.drawCircle(515f,285f,45f+i*31,pen)
                pen.style=Paint.Style.FILL; pen.color=Color.WHITE; pen.textSize=62f; pen.typeface=Typeface.create("serif",Typeface.NORMAL)
                pen.textAlign=Paint.Align.CENTER; canvas.drawText(name,288f,185f,pen)
            } else {
                pen.color=0xffe2b47a.toInt(); canvas.drawCircle(72f,72f,48f,pen); pen.color=0xff584b66.toInt(); canvas.drawCircle(91f,53f,32f,pen)
            }
            return BitmapDrawable(android.content.res.Resources.getSystem(),bmp)
        }
        return preferredPackages.zip(listOf("Netflix","Prime Video","CANAL+")).map { NovaApp(it.first,it.second) }+listOf(
            NovaApp("demo.atelier","Atelier",studio("Atelier",true),kind=AppArt.BANNER),
            NovaApp("demo.lune","Lune",studio("",false),kind=AppArt.LOGO),
            NovaApp("demo.orbite","Orbite",AdaptiveIconDrawable(ColorDrawable(0xff2c4357.toInt()),studio("",false)),kind=AppArt.ICON),
            NovaApp("demo.pixel","Pixel",BitmapDrawable(android.content.res.Resources.getSystem(),Bitmap.createBitmap(24,24,Bitmap.Config.ARGB_8888).apply { eraseColor(Color.TRANSPARENT); val p=Paint(); p.color=0xff91bcb5.toInt()
                val c=Canvas(this); c.drawRect(2f,10f,18f,14f,p); c.drawRect(6f,6f,22f,10f,p); c.drawRect(6f,14f,22f,18f,p)
                p.color=0xffe2b47a.toInt(); c.drawRect(2f,2f,6f,6f,p); c.drawRect(2f,18f,6f,22f,p) }),kind=AppArt.ICON),
            NovaApp("demo.studio","Studio des images indépendantes"))
    }
    fun board(day: LocalDate,zone: ZoneId,night: Boolean,mode: String): NbaBoard {
        if(mode=="nba_error") return NbaBoard(failed=true)
        val base=day.atTime(if(night) 20 else 12,0).atZone(zone).toInstant()
        val epoch=base.toEpochMilli()
        if(mode=="nba_empty") return NbaBoard(saved=epoch)
        val bos=NbaTeam("2","Boston Celtics","BOS",color="277a63")
        val ny=NbaTeam("18","New York Knicks","NYK",color="c17a3c")
        val lal=NbaTeam("13","Los Angeles Lakers","LAL",color="654888")
        val den=NbaTeam("7","Denver Nuggets","DEN",color="426482")
        val teams=listOf(bos to ny,lal to den,den to bos,ny to lal,bos to lal,ny to den,den to lal,lal to ny,ny to bos,bos to den)
        val statuses=listOf(GameState.LIVE,GameState.UPCOMING,GameState.FINAL,GameState.POSTPONED,GameState.LIVE,GameState.CANCELLED,
            GameState.LIVE,GameState.SUSPENDED,GameState.LIVE,GameState.DELAYED)
        return NbaBoard(teams.mapIndexed { i,(away,home) ->
            val st=statuses[i]
            val start=if(i==1 && night) day.plusDays(1).atTime(1,30).atZone(zone).toInstant() else base.plusSeconds(i*900L)
            NbaGame("fixture-${day}-$i",start,away,home,st,
                if(i==8 || st==GameState.UPCOMING) null else listOf(27,0,110,0,96,0,115,0,0,0)[i],
                if(i==8 || st==GameState.UPCOMING) null else listOf(24,0,113,0,92,0,114,0,0,0)[i],
                when(i) { 0->1; 4->4; 6,2->5; else->null },when(i) { 0->"02:18"; 4->"03:41"; 6->"01:09"; else->null },"Demo Arena")
        }.filterIndexed { i,_ -> mode=="nba_extra" || i in listOf(0,1,2,4,9) }.map { if(mode!="nba_extra" && it.state==GameState.DELAYED) it.copy(state=GameState.UPCOMING) else it },if(mode=="nba_stale") epoch-86400000 else epoch,stale=mode=="nba_stale")
    }
    /** Fictional weather around [now]; the shape of the day follows the city's clock. */
    fun weather(now: Instant,place: WeatherPlace): Forecast? {
        val zone=place.zoneId
        val local=now.atZone(zone)
        val today=local.toLocalDate()
        fun daylight(t: Instant)=t.atZone(zone).hour in 8..17
        fun degreesAt(t: Instant)=listOf(7,7,6,6,6,6,7,7,8,9,11,12,13,14,14,13,12,11,10,10,9,9,8,8)[t.atZone(zone).hour].toDouble()
        val start=local.withMinute(0).withSecond(0).withNano(0).toInstant()
        val skies=listOf(2,2,3,3,61,61,80,3,2,1,0,0,45,3)
        val hours=(0..40).map { i-> val t=start.plusSeconds(i*3600L)
            WeatherHour(t,degreesAt(t),if(i in 4..6) 70 else (i*7)%35,skies[i%skies.size],daylight(t)) }
        val days=(0..6).map { i-> val d=today.plusDays(i.toLong())
            WeatherDay(d,listOf(2,61,3,0,1,80,95)[i],listOf(6.0,7.0,5.0,2.0,3.0,8.0,9.0)[i],listOf(14.0,12.0,11.0,10.0,12.0,15.0,13.0)[i],
                listOf(40,85,25,5,0,60,75)[i],d.atTime(8,20).atZone(zone).toInstant(),d.atTime(17,21).atZone(zone).toInstant()) }
        val current=WeatherNow(now,degreesAt(now),degreesAt(now)-2,2,daylight(now),18.0,78,0.0)
        return Forecast(zone,current,hours,days)
    }
    /** Fictional results of one night: finals, an overtime, a game still running and a postponed one. */
    fun night(session: LocalDate): List<NbaGame> {
        fun team(id: String,name: String,abbr: String,color: String)=NbaTeam(id,name,abbr,color=color)
        val bos=team("2","Boston Celtics","BOS","277a63");val lal=team("13","Los Angeles Lakers","LAL","654888")
        val ny=team("18","New York Knicks","NYK","c17a3c");val den=team("7","Denver Nuggets","DEN","426482")
        val okc=team("25","Oklahoma City Thunder","OKC","2e7fc1");val mia=team("14","Miami Heat","MIA","98203a")
        val por=team("22","Portland Trail Blazers","POR","b02a30");val chi=team("4","Chicago Bulls","CHI","ce1141")
        fun at(minutes: Long)=session.atTime(19,0).atZone(easternZone).toInstant().plusSeconds(minutes*60)
        fun game(i: Int,away: NbaTeam,home: NbaTeam,state: GameState,a: Int?,h: Int?,period: Int?=null,clock: String?=null) =
            NbaGame("night-$i",at(i*30L),away,home,state,a,h,period,clock,"Demo Arena")
        return listOf(game(0,bos,lal,GameState.FINAL,118,112,4),game(1,okc,den,GameState.FINAL,124,116,5),
            game(2,ny,mia,GameState.FINAL,105,101,4),game(3,por,chi,GameState.FINAL,99,121,4),
            game(4,lal,ny,GameState.LIVE,88,92,4,"03:41"),game(5,den,bos,GameState.FINAL,131,134,6),
            game(6,mia,okc,GameState.POSTPONED,null,null),game(7,chi,por,GameState.FINAL,108,97,4))
    }
    /** Fictional players and figures, consistent from one reading to the next. */
    internal fun box(g: NbaGame): BoxScore {
        val names=listOf("A. Martin","B. Leroy","C. Dubois","D. Moreau","E. Laurent","F. Simon","G. Michel","H. Garcia","I. Roux","J. Fontaine","K. Mercier","L. Blanc","M. Perrin")
        fun side(team: NbaTeam,score: Int?,offset: Int): TeamBox {
            val players=names.mapIndexed { i,name->
                val seed=(i*7+offset*5+g.id.length+(score ?: 0))%13
                val played=i<11
                val stats=if(!played) emptyMap() else buildMap {
                    put(Stat.MIN,(if(i<5) 34-i else 22-i).toString());put(Stat.PTS,(if(i<5) 30-i*4+seed%5 else 12-i+seed%4).coerceAtLeast(0).toString())
                    put(Stat.REB,(seed%9+1).toString());put(Stat.AST,((seed+i)%8).toString());put(Stat.STL,(seed%3).toString())
                    if(i!=7) put(Stat.BLK,(seed%2).toString())
                    put(Stat.FG,"${seed%7+3}-${seed%7+11}");put(Stat.THREE,"${seed%4}-${seed%4+4}");put(Stat.FT,"${seed%5}-${seed%5+1}")
                    put(Stat.OREB,(seed%3).toString());put(Stat.DREB,(seed%6).toString());put(Stat.TO,(seed%4).toString());put(Stat.PF,(seed%5).toString())
                    put(Stat.PM,(seed-6).let { if(it>0) "+$it" else it.toString() })
                }
                PlayerLine("$offset-$i",name,(i*3+offset+1).toString(),i<5,played,stats)
            }
            val periods=maxOf(g.period ?: 4,4)
            val total=score ?: 0
            val lines=(0 until periods).map { i->if(i<periods-1) total/periods+(if(i%2==0) 2 else -2) else 0 }
            val closed=lines.dropLast(1)+(total-lines.sum())
            return TeamBox(team,score,closed,players,mapOf("fieldGoalPct" to "${44+offset*3}","threePointFieldGoalPct" to "${33+offset*4}",
                "freeThrowPct" to "${81-offset*2}","totalRebounds" to "${42+offset*5}",Stat.AST to "${27-offset*3}",Stat.STL to "${7+offset}",
                Stat.BLK to "${4+offset}","totalTurnovers" to "${13-offset}"))
        }
        return BoxScore(g.id,g.state,g.period,g.clock,side(g.away,g.awayScore,0),side(g.home,g.homeScore,1))
    }
    fun broadcasts(g: NbaGame): List<Broadcast> {
        val canal=Broadcast(NbaService.BEIN,"beIN SPORTS 1","demo")
        val prime=Broadcast(NbaService.PRIME,null,"demo")
        return when(g.id.substringAfterLast('-')) { "0"->listOf(canal,prime); "1","4"->listOf(canal); "6"->listOf(prime); else->emptyList() }
    }
    fun feed(c: Context, mode: String, hidden: Set<String>): NovaFeed {
        val a = NovaProgram(preferredPackages[0], "1", c.getString(R.string.demo_meridian), NovaProgram.Source.DEMO,
            contentId="meridian", description=c.getString(R.string.demo_meridian_desc), artwork="resource:" + R.drawable.nova_meridian,
            duration=6840000, position=3180000, engaged=1760000000000L, continueType=0, mediaType=0, genre=c.getString(R.string.demo_scifi), year="2025")
        val b = a.copy(rowId="2", title=c.getString(R.string.demo_sounding), contentId="sounding-1-4", seriesId="sounding",
            season="1", episode="4", description=c.getString(R.string.demo_sounding_desc), artwork="resource:" + R.drawable.nova_sounding,
            duration=3060000, position=1920000, engaged=1759999900000L, mediaType=3, genre=c.getString(R.string.demo_thriller), year="2024")
        val d = b.copy(pkg=preferredPackages[1], rowId="3", title=c.getString(R.string.demo_glass), contentId="glass-2-1", seriesId="glass",
            season="2", episode="1", description=c.getString(R.string.demo_glass_desc), artwork="resource:" + R.drawable.nova_glasshouse,
            duration=2760000, position=660000, engaged=1759999800000L, genre=c.getString(R.string.demo_drama), year="2025")
        val entries = when(mode) {
            "episodes","season" -> {
                val next=b.copy(contentId="sounding-next",season=if(mode=="season") "2" else "1",episode=if(mode=="season") "1" else "5",continueType=1,position=null)
                listOf(a,b.copy(position=b.duration),next,next.copy(rowId="duplicate"),d.copy(continueType=2,position=null),
                    a.copy(contentId="ended",position=a.duration),d.copy(contentId="ended-series",seriesId="ended-series",position=d.duration),
                    a.copy(contentId="unknown",continueType=1),b.copy(seriesId=null,contentId="watchlist",continueType=3))
            }
            "empty" -> return NovaFeed(emptyList(), ListingStatus.EMPTY)
            "denied" -> return NovaFeed(emptyList(), ListingStatus.RESTRICTED)
            "missing" -> listOf(a.copy(artwork=null,duration=null),b,d)
            "offline" -> return NovaFeed(listOf(a,b,d).filter { it.hiddenKey !in hidden }, ListingStatus.OFFLINE)
            "long" -> listOf(a.copy(title=c.getString(R.string.demo_long)),b,d)
            "invalid" -> listOf(a.copy(resume="file:///invalid"),b,d)
            else -> listOf(a,b,d.copy(continueType=1,position=null),b.copy(contentId="conflict",episode="5",continueType=1,position=null),b.copy(rowId="duplicate"),a.copy(rowId="finished",contentId="finished",position=a.duration))
        }
        return NovaFeed(rankedPrograms(entries, hidden, 1760000001000L))
    }
}
