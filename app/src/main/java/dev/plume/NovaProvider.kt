package dev.plume

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.media.tv.TvContract
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException

/** The same narrow projection used by Plume avoids querying OEM columns absent after TV upgrades. */
internal fun plumeProgramColumns(uri: Uri): Array<String> {
    val common = arrayOf("browsable", "title", "package_name", "season_display_number", "episode_display_number",
        "duration_millis", "last_playback_position_millis", "thumbnail_uri", "poster_art_uri", "poster_art_aspect_ratio", "type", "intent_uri")
    return if (uri.pathSegments.firstOrNull() == TvContract.WatchNextPrograms.CONTENT_URI.pathSegments.first())
        common + arrayOf("watch_next_type", "last_engagement_time_utc_millis") else common + "weight"
}

internal fun plumeChannels(resolver: ContentResolver, self: String, signal: CancellationSignal? = null): List<Triple<Long, String, String>> {
    val items = mutableListOf<Triple<Long, String, String>>()
    val cursor = resolver.query(TvContract.Channels.CONTENT_URI, arrayOf("_id","package_name","display_name"), null, null, null, signal)
        ?: throw IllegalStateException("TV channels unavailable")
    cursor.use { while (it.moveToNext()) {
        val pkg = it.getString(1) ?: continue
        val name = it.getString(2) ?: continue
        if (pkg != self) items += Triple(it.getLong(0), pkg, name)
    } }
    return items
}

internal class NovaProvider(private val context: Context) {
    fun read(hidden: Set<String>, signal: CancellationSignal, threshold: Int): NovaFeed {
        var status = ListingStatus.EMPTY
        val items = mutableListOf<NovaProgram>()
        fun trySource(block: () -> Unit) {
            try { block() }
            catch (e: OperationCanceledException) { throw e }
            catch (_: SecurityException) { status = ListingStatus.RESTRICTED }
            catch (_: RuntimeException) { if (status != ListingStatus.RESTRICTED) status = ListingStatus.UNAVAILABLE }
        }
        trySource { readRows(TvContract.WatchNextPrograms.CONTENT_URI, null, signal, items) }
        trySource {
            for ((id, pkg, name) in plumeChannels(context.contentResolver, context.packageName, signal)) {
                if (channelOn(name, "", emptySet()) || name.equals("Reprendre la lecture", true))
                    trySource { readRows(TvContract.buildPreviewProgramsUriForChannel(id), pkg, signal, items) }
            }
        }
        val ranked = rankedPrograms(items, hidden, System.currentTimeMillis(), threshold)
        if (ranked.isEmpty() && status == ListingStatus.EMPTY && items.isEmpty() &&
            context.checkSelfPermission("android.permission.READ_TV_LISTINGS") != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            context.checkSelfPermission("com.android.providers.tv.permission.READ_EPG_DATA") != android.content.pm.PackageManager.PERMISSION_GRANTED)
            status = ListingStatus.RESTRICTED
        return NovaFeed(ranked, if (ranked.isEmpty()) status else ListingStatus.READY)
    }

    private fun readRows(uri: Uri, channelPackage: String?, signal: CancellationSignal, out: MutableList<NovaProgram>) {
        val resolver = context.contentResolver
        val base = plumeProgramColumns(uri)
        fun query(cols: Array<String>): Cursor = resolver.query(uri, cols, null, null, null, signal) ?: throw IllegalStateException("TV provider unavailable")
        val cursor = try { query(base + arrayOf("_id","content_id","internal_provider_id","series_id","short_description","live")) }
            catch (e: RuntimeException) {
                if (e is SecurityException || e is OperationCanceledException) throw e
                // Some older provider schemas lack series_id. Keep live/type filtering in the fallback.
                query(base + arrayOf("_id","live"))
            }
        cursor.use { c ->
            fun str(key: String) = c.getColumnIndex(key).let { if (it < 0 || c.isNull(it)) null else c.getString(it)?.trim()?.takeIf(String::isNotEmpty) }
            while (c.moveToNext()) {
                signal.throwIfCanceled()
                if (str("browsable") == "0") continue
                val pkg = str("package_name") ?: continue
                if (channelPackage != null && channelPackage != pkg) continue
                val p = NovaProgram(pkg, str("_id").orEmpty(), str("title") ?: continue,
                    if (channelPackage == null) NovaProgram.Source.WATCH_NEXT else NovaProgram.Source.CHANNEL,
                    contentId = str("content_id") ?: str("internal_provider_id"), seriesId = str("series_id"),
                    season = displayNumber(str("season_display_number")), episode = displayNumber(str("episode_display_number")),
                    description = str("short_description"), artwork = str("thumbnail_uri") ?: str("poster_art_uri"), resume = str("intent_uri"),
                    duration = str("duration_millis")?.toLongOrNull(), position = str("last_playback_position_millis")?.toLongOrNull(),
                    engaged = str("last_engagement_time_utc_millis")?.toLongOrNull(), continueType = str("watch_next_type")?.toIntOrNull(),
                    mediaType = str("type")?.toIntOrNull(), live = str("live") == "1")
                out += p
            }
        }
    }
}
