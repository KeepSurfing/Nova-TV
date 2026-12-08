package dev.plume

import android.view.View

/**
 * The five section pages are kept between visits (audit step D): changing tab slides two existing views.
 * A kept page is rebuilt when [pageStamp] changes, and updates in place what it can.
 */
internal interface NovaSectionPage {
    /** The kept page is shown again, with the header already attached: link the tabs, refresh, restore the focus. */
    fun enter(tabs:List<View>)
    /** The page goes off screen and stays: stop its requests, keep its views. */
    fun leave() {}
    /** NOVA itself leaves the screen while the page is kept. */
    fun trim() {}
    /** The page is dropped. */
    fun release() {}
}

/** How long the applications page, the heaviest one, survives once left. */
internal const val appsKeepMs=30_000L

/** What a section page is built from, apart from what it updates in place. */
internal fun NovaHomeActivity.pageStamp(section:String,unit:Float,motion:Boolean,width:Int,height:Int):List<Any?> {
    val settings=prefs.all.filterKeys {key->when {
        // Written during ordinary use, and shown through the data below.
        key=="had_listings_grant" || key.startsWith("extra_") -> false
        key=="recent_apps" -> section=="apps"
        key=="nba_extra" -> true
        key.startsWith("nba_") -> section=="nba" || section=="settings"
        // The Today page updates in place; Settings shows whether the weather is on.
        key.startsWith("weather_") -> section=="settings"
        key.startsWith("tv_") -> section=="tv"
        key=="zap_selected" -> false
        key.startsWith("zap_") -> section=="settings"
        else -> true
    }}
    val common=listOf(width,height,NovaHeader.signature(this,unit,motion),demo,HashMap(settings))
    val installed=apps.map {Triple(it.pkg,it.label,it.updated)}
    return common+when(section) {
        "home" -> {
            val empty=homeItems().isEmpty()
            listOf(installed,rawBackdrop,empty,if(empty) loaded to feed.status else null)
        }
        "tv" -> listOf(installed,live.group,live.filter,live.dataStamp)
        "nba" -> listOf(installed,nba.day,nba.nowDay,nba.filter,offline)
        "today" -> emptyList()
        "discover" -> listOf(discover.revision,tmdb.hasKey,offline,discover.watched())
        "apps" -> listOf(installed,libraryFilter,libraryQuery)
        else -> listOf(history.enabled,checkSelfPermission("android.permission.READ_TV_LISTINGS"),tmdb.hasKey)
    }
}
