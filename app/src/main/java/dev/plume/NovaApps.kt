package dev.plume

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import java.util.Locale

internal data class NovaApp(val pkg: String, val label: String, val icon: Drawable? = null, val component: ComponentName? = null)

internal fun plumeLaunchers(pm: PackageManager, mobile: Boolean): List<Pair<ActivityInfo, String>> {
    fun query(cat: String) = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(cat), 0).map { it.activityInfo to cat }
    return preferTvApps(query(Intent.CATEGORY_LEANBACK_LAUNCHER), if (mobile) query(Intent.CATEGORY_LAUNCHER) else emptyList()) { it.first.packageName }
}

internal fun installedTvApps(c: Context): List<NovaApp> = plumeLaunchers(c.packageManager, false)
    .filter { it.first.packageName != c.packageName && it.first.exported && it.first.enabled }
    .map { (a, _) -> NovaApp(a.packageName, a.loadLabel(c.packageManager).toString(), a.loadIcon(c.packageManager), ComponentName(a.packageName, a.name)) }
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
