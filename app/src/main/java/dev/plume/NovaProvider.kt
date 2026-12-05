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
        val name = it.getString(2).orEmpty()
        if (pkg != self) items += Triple(it.getLong(0), pkg, name)
    } }
    return items
}

internal class NovaProvider(private val context: Context) {
    private val supported=mutableMapOf<Boolean, Array<String>>()
    fun read(hidden: Set<String>, signal: CancellationSignal, retained: Int): NovaFeed {
        var status = ListingStatus.EMPTY
        var watch = ListingStatus.EMPTY
        val items = mutableListOf<NovaProgram>()
        val dismissed=mutableSetOf<String>()
        val counts = mutableMapOf<String,Int>()
        fun source(block: () -> Unit): ListingStatus = try { block(); ListingStatus.READY }
            catch (e: OperationCanceledException) { throw e }
            catch (_: SecurityException) { ListingStatus.RESTRICTED }
            catch (_: RuntimeException) { ListingStatus.UNAVAILABLE }
        watch=source { readRows(TvContract.WatchNextPrograms.CONTENT_URI,null,signal,items,counts,dismissed) }
        val channels=source {
            val channels=plumeChannels(context.contentResolver,context.packageName,signal)
            counts["channels"]=channels.size
            counts["channel_access"]=1
            for((id,pkg,name) in channels) {
                counts["channels:$pkg"]=(counts["channels:$pkg"] ?: 0)+1
                if(name.trim().lowercase(java.util.Locale.ROOT) in setOf("continue watching","watch next","reprendre la lecture","continuer à regarder","reprendre le visionnage","poursuivre la lecture","reprendre la lecture avec netflix","continuer à regarder avec netflix")) {
                    counts["resume_channels"]=(counts["resume_channels"] ?: 0)+1
                    val result=source { readRows(TvContract.buildPreviewProgramsUriForChannel(id),pkg,signal,items,counts,dismissed) }
                    if(result!=ListingStatus.READY) { status=result;counts["preview_error:$pkg"]=1 }
                }
            }
        }
        val states=listOf(watch,channels,status)
        val error=listOf(ListingStatus.RESTRICTED,ListingStatus.UNAVAILABLE).firstOrNull { it in states }
        for((watchSource,cols) in supported) {
            val uri=if(watchSource) TvContract.WatchNextPrograms.CONTENT_URI else TvContract.PreviewPrograms.CONTENT_URI
            for(col in optionalColumns(uri)-cols.toSet()) counts["unsupported:"+col]=1
        }
        counts["normalized"]=items.size
        var eligible=emptyList<NovaProgram>()
        var candidates=emptyList<NovaProgram>()
        val list=rankedPrograms(items,hidden,System.currentTimeMillis(),retained,counts) {current,all->eligible=current;candidates=all}
        val access=error ?: ListingStatus.READY
        // Without a stable identity a title cannot be kept once its publisher withdraws it: the diagnostics say so.
        for(p in candidates) if(p.archiveKey==null) counts["unidentified:"+p.pkg]=(counts["unidentified:"+p.pkg] ?: 0)+1
        // A resume channel that fails must not stop the history: what Watch Next did publish is still evidence.
        val publication=if(watch==ListingStatus.READY) Publication(items,dismissed,eligible,candidates,partial=error!=null) else null
        return NovaFeed(list,if(list.isNotEmpty()) ListingStatus.READY else error ?: ListingStatus.EMPTY,
            counts,access,watch,System.currentTimeMillis(),publication=publication)
    }

    private fun optionalColumns(uri:Uri)=(plumeProgramColumns(uri).toList()+listOf("_id","content_id","internal_provider_id","series_id","short_description",
        "episode_title","live","logo_uri","thumbnail_aspect_ratio","backdrop_uri")).distinct().filterNot { it=="package_name" || it=="title" }

    /** Count-only, opened explicitly from diagnostics. Ordinary preview channels never enter the home feed. */
    fun netflixPreviews(signal:CancellationSignal):String {
        val netflix=preferredPackages.first()
        return try {
            val channels=plumeChannels(context.contentResolver,context.packageName,signal).filter { it.second==netflix }
            var total=0
            for((id,_,_) in channels) {
                val uri=TvContract.buildPreviewProgramsUriForChannel(id)
                context.contentResolver.query(uri,arrayOf("package_name"),null,null,null,signal)?.use { cursor->
                    while(cursor.moveToNext()) {signal.throwIfCanceled();if(cursor.getString(0)==netflix) total++ }
                } ?: return "unavailable"
            }
            total.toString()
        } catch(e:OperationCanceledException) { throw e }
        catch(_:SecurityException) { "permission" } catch(_:RuntimeException) { "unavailable" }
    }

    private fun readRows(uri: Uri, channelPackage: String?, signal: CancellationSignal, out: MutableList<NovaProgram>, counts: MutableMap<String,Int>, dismissed:MutableSet<String>) {
        val watch=channelPackage==null
        val base=arrayOf("package_name","title")
        val extras=optionalColumns(uri)
        fun query(cols: Array<String>) = context.contentResolver.query(uri,cols,null,null,null,signal) ?: throw IllegalStateException("TV provider unavailable")
        fun schemaFailure(e: RuntimeException) = e is IllegalArgumentException || e is android.database.sqlite.SQLiteException
        val requested=supported[watch] ?: (base+extras)
        val cursor=try { query(requested) } catch(e: RuntimeException) {
            if(!schemaFailure(e)) throw e
            // Some providers reject a single optional column. Probe explicit subsets only on schema errors.
            query(base).close()
            val valid=base.toMutableList()
            fun probe(columns: List<String>) {
                if(columns.isEmpty()) return
                try { query((base+columns).distinct().toTypedArray()).close(); valid.addAll(columns) }
                catch(err: RuntimeException) {
                    if(!schemaFailure(err)) throw err
                    if(columns.size>1) { val mid=columns.size/2; probe(columns.take(mid)); probe(columns.drop(mid)) }
                }
            }
            probe(extras); query(valid.toTypedArray()).also { supported[watch]=valid.toTypedArray() }
        }
        fun count(key: String) { counts[key]=(counts[key] ?: 0)+1 }
        cursor.use { c ->
            fun str(key: String) = c.getColumnIndex(key).let { if (it < 0 || c.isNull(it)) null else c.getString(it)?.trim()?.takeIf(String::isNotEmpty) }
            while (c.moveToNext()) {
                signal.throwIfCanceled()
                val pkg=str("package_name")
                val title=str("title")
                val source=if(watch) "watch" else "preview"
                count(source); if(pkg!=null) count("$source:$pkg")
                if(watch) count("type:"+(str("watch_next_type") ?: "?"))
                val content=str("content_id") ?: str("internal_provider_id")
                if(pkg!=null && (watch || channelPackage==pkg) && str("browsable")=="0"){
                    NovaProgram(pkg,"","",if(watch) NovaProgram.Source.WATCH_NEXT else NovaProgram.Source.CHANNEL,
                        contentId=content,seriesId=str("series_id"),season=displayNumber(str("season_display_number")),
                        episode=displayNumber(str("episode_display_number"))).archiveKey?.let(dismissed::add)
                }
                val reason=when {
                    pkg==null || title==null -> "missing_identity"
                    channelPackage!=null && channelPackage!=pkg -> "owner"
                    str("browsable")=="0" -> "dismissed"
                    else -> null
                }
                if(reason!=null) { count("reject:"+reason); if(pkg!=null) count("why:"+pkg+":"+reason); continue }
                val p = NovaProgram(requireNotNull(pkg), str("_id").orEmpty(), requireNotNull(title),
                    if (channelPackage == null) NovaProgram.Source.WATCH_NEXT else NovaProgram.Source.CHANNEL,
                    contentId = content, seriesId = str("series_id"),
                    season = displayNumber(str("season_display_number")), episode = displayNumber(str("episode_display_number")),
                    episodeTitle = str("episode_title"), description = str("short_description"), thumbnail=str("thumbnail_uri"), poster=str("poster_art_uri"), backdrop=str("backdrop_uri"), logo=str("logo_uri"),
                    thumbAspect=str("thumbnail_aspect_ratio")?.toIntOrNull(), posterAspect=str("poster_art_aspect_ratio")?.toIntOrNull(), resume = str("intent_uri"),
                    duration = str("duration_millis")?.toLongOrNull(), position = str("last_playback_position_millis")?.toLongOrNull(),
                    engaged = str("last_engagement_time_utc_millis")?.toLongOrNull(), continueType = str("watch_next_type")?.toIntOrNull(),
                    mediaType = str("type")?.toIntOrNull(), live = str("live") == "1")
                out += if(content==null) p.copy(linkId=publisherContentId(p.pkg,p.resume)) else p
            }
        }
    }
}

internal fun displayNumber(s: String?) = s?.trim()?.takeIf { it.length in 1..6 && it.any(Char::isDigit) }
