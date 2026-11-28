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
    val kind: AppArt = AppArt.NAME, val updated: Long = 0, val category: Int = -1)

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
        NovaApp(a.packageName, a.loadLabel(pm).toString(), art?.first, ComponentName(a.packageName,a.name), art?.second ?: AppArt.NAME,
            runCatching { pm.getPackageInfo(a.packageName,0).lastUpdateTime }.getOrDefault(0L), info.category)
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

/** Rebuild from the publisher's URI. Never inherit extras, components, grant flags or selectors. */
internal fun safeResume(pkg: String, raw: String?): Intent? {
    if (raw.isNullOrBlank() || raw.length > 8192) return null
    return try {
        val parsed = if (raw.startsWith("intent:")) Intent.parseUri(raw, Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, Uri.parse(raw))
        val data = parsed.data ?: return null
        if (parsed.action != Intent.ACTION_VIEW || parsed.selector != null || parsed.component?.packageName?.let { it != pkg } == true ||
            parsed.`package`?.let { it != pkg } == true || !validResumeUri(pkg, java.net.URI(data.toString()))) return null
        Intent(Intent.ACTION_VIEW, data).setPackage(pkg)
    } catch (_: Exception) { null }
}
