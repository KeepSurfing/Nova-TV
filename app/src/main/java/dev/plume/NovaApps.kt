package dev.plume

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import java.util.Locale

internal data class NovaApp(val pkg: String, val label: String, val icon: Drawable? = null, val component: ComponentName? = null,
    val kind: AppArt = AppArt.NAME, val updated: Long = 0, val category: Int = -1,val halo:Int=NovaGlow.fallback(pkg))

internal enum class AppArt { BANNER, LOGO, ICON, NAME }

internal fun plumeLaunchers(pm: PackageManager, mobile: Boolean): List<Pair<ActivityInfo, String>> {
    fun query(cat: String) = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(cat), 0).map { it.activityInfo to cat }
    return preferTvApps(query(Intent.CATEGORY_LEANBACK_LAUNCHER), if (mobile) query(Intent.CATEGORY_LAUNCHER) else emptyList()) { it.first.packageName }
}

internal fun resolveAppArt(a: ActivityInfo,asset: (Int)->Drawable?): Pair<Drawable,AppArt>? {
    val info=a.applicationInfo
    return sequenceOf(a.banner to AppArt.BANNER,info.banner to AppArt.BANNER,a.logo to AppArt.LOGO,
        info.logo to AppArt.LOGO,a.icon to AppArt.ICON,info.icon to AppArt.ICON).filter { it.first!=0 }.mapNotNull { (id,kind) ->
        asset(id)?.let { it to kind }
    }.firstOrNull()
}

internal fun installedTvApps(c: Context): List<NovaApp> = plumeLaunchers(c.packageManager, true)
    .filter { it.first.packageName != c.packageName && it.first.exported && it.first.enabled }
    .map { (a, _) ->
        val pm = c.packageManager
        val info = a.applicationInfo
        fun asset(id: Int) = if (id == 0) null else runCatching { pm.getDrawable(a.packageName,id,info) }.getOrNull()
        val art = resolveAppArt(a,::asset)
        val updated=runCatching { pm.getPackageInfo(a.packageName,0).lastUpdateTime }.getOrDefault(0L)
        NovaApp(a.packageName, a.loadLabel(pm).toString(), art?.first, ComponentName(a.packageName,a.name), art?.second ?: AppArt.NAME,
            updated, info.category,runCatching {NovaGlow.banner(a.packageName,updated,art?.first)}.getOrDefault(NovaGlow.neutral))
    }
    .sortedBy { it.label.lowercase(Locale.ROOT) }

internal val preferredPackages = listOf("com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "com.canal.android.canal")

internal fun validResumeUri(pkg: String, uri: java.net.URI): Boolean {
    if (uri.rawUserInfo != null || uri.toString().length > 8192) return false
    return when (uri.scheme?.lowercase(Locale.ROOT)) {
        "https" -> !uri.host.isNullOrBlank()
        "nflx", "netflix" -> pkg == preferredPackages[0]
        "aiv", "primevideo" -> pkg == preferredPackages[1]
        else -> false
    }
}

internal data class PublisherLink(val intent:Intent?,val parsed:Boolean,val action:String,val scheme:String,val reason:String)
internal data class PlaybackAttempt(val pkg:String,val supplied:Boolean,val parsed:Boolean,val action:String,val scheme:String,
    val resolved:Boolean,val usedLink:Boolean,val fallback:Boolean,val reason:String,val launched:Boolean,val at:Long,val flags:Int?=null)

internal fun publisherLink(pkg:String,raw:String?):PublisherLink {
    if(raw.isNullOrBlank() || raw.length>8192) return PublisherLink(null,false,"—","—",if(raw.isNullOrBlank()) "missing" else "invalid")
    return try {
        val p=if(raw.startsWith("intent:")) Intent.parseUri(raw,Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW,Uri.parse(raw))
        val data=p.data
        val scheme=data?.scheme?.lowercase(Locale.ROOT)?.takeIf { it in setOf("https","http","aiv","primevideo","netflix","nflx","content") } ?: "—"
        val valid=p.action==Intent.ACTION_VIEW && p.selector==null && (p.component==null || p.component?.packageName==pkg) &&
            (p.`package`==null || p.`package`==pkg) && data!=null && validResumeUri(pkg,java.net.URI(data.toString()))
        val safe=if(valid) Intent(Intent.ACTION_VIEW,data).setPackage(pkg).also { rebuilt->
            if(pkg==preferredPackages[1]) for(key in listOf("asin","contentId")) {
                p.getStringExtra(key)?.takeIf { it.matches(Regex("[a-zA-Z0-9._:-]{1,128}")) }?.let { rebuilt.putExtra(key,it) }
            }
        } else null
        PublisherLink(safe,true,if(p.action==Intent.ACTION_VIEW) "VIEW" else "—",scheme,if(valid) "ok" else "policy")
    } catch(_:Exception) { PublisherLink(null,false,"—","—","invalid") }
}
internal fun safeResume(pkg:String,raw:String?)=publisherLink(pkg,raw).intent

private val netflixContent=Regex("/(?:watch|title)/([0-9]{1,12})/?")
/**
 * The publisher's content identifier carried by an accepted link, for the publishers whose link format NOVA
 * knows. Only the identifier is returned: the link itself is never kept.
 */
internal fun publisherContentId(pkg:String,raw:String?):String? {
    val intent=safeResume(pkg,raw) ?: return null
    val data=intent.data ?: return null
    fun valid(value:String?)=value?.takeIf {it.matches(Regex("[a-zA-Z0-9._:-]{4,128}"))}
    return when(pkg) {
        preferredPackages[1] -> valid(intent.getStringExtra("asin")) ?: valid(intent.getStringExtra("contentId")) ?:
            if(data.isHierarchical) valid(data.getQueryParameter("asin")) ?: valid(data.getQueryParameter("gti")) else null
        preferredPackages[0] -> netflixContent.find(data.path.orEmpty())?.groupValues?.get(1)
        else -> null
    }
}

internal fun <T> preferTvApps(tv: List<T>, other: List<T>, pkg: (T) -> String) = (tv + other).distinctBy(pkg)
