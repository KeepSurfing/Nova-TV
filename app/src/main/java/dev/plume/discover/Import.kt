package dev.plume.discover

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.zip.ZipInputStream

/** A file the household chose is untrusted input. Anything outside the limits is refused whole. */
internal class ImportRejected(message:String):Exception(message)

internal object Limits {
    const val ENTRIES=2_000
    const val ENTRY_BYTES=64L*1024*1024
    const val TOTAL_BYTES=128L*1024*1024
    const val CSV_ROWS=200_000
    const val FIELD_CHARS=4_096
}

internal object SafeArchive {
    /** True for a name that stays inside the archive: relative, no parent step, no drive, no backslash. */
    fun safeName(name:String):Boolean =
        name.isNotEmpty() && name.length<=256 && !name.startsWith("/") && !name.contains('\\') && !name.contains(':') &&
            name.split('/').none {it==".."} && name.none {it<' '}

    /**
     * Reads only the entries [wanted] names. The rest is inflated to nowhere and still counts against the total,
     * so that a bomb is stopped whatever it hides in. Nothing is written to disk.
     */
    fun read(input:InputStream,wanted:(String)->Boolean,maxEntries:Int=Limits.ENTRIES,maxEntryBytes:Long=Limits.ENTRY_BYTES,
             maxTotalBytes:Long=Limits.TOTAL_BYTES):Map<String,ByteArray> {
        val found=linkedMapOf<String,ByteArray>()
        var total=0L;var entries=0
        ZipInputStream(input).use {zip->
            while(true) {
                val entry=zip.nextEntry ?: break
                if(++entries>maxEntries) throw ImportRejected("Too many entries")
                if(!safeName(entry.name)) throw ImportRejected("Unsafe entry name")
                if(entry.isDirectory) continue
                val keep=wanted(entry.name)
                val out=if(keep) ByteArrayOutputStream() else null
                val buffer=ByteArray(8192);var size=0L
                while(true) {
                    val n=zip.read(buffer);if(n<0) break
                    size+=n;total+=n
                    if(size>maxEntryBytes) throw ImportRejected("Entry too large")
                    if(total>maxTotalBytes) throw ImportRejected("Archive too large once expanded")
                    out?.write(buffer,0,n)
                }
                if(out!=null) found[entry.name]=out.toByteArray()
            }
        }
        return found
    }
}

internal object Csv {
    /** RFC 4180 without surprises: quotes, doubled quotes, CRLF or LF. Bounded in rows and field size. */
    fun parse(text:String,maxRows:Int=Limits.CSV_ROWS,maxField:Int=Limits.FIELD_CHARS):List<List<String>> {
        val rows=mutableListOf<List<String>>()
        var row=mutableListOf<String>();val field=StringBuilder();var quoted=false;var i=0
        fun endField() {if(field.length>maxField) throw ImportRejected("Field too long");row+=field.toString();field.setLength(0)}
        fun endRow() {endField();if(!(row.size==1 && row[0].isEmpty())) rows+=row;row=mutableListOf();if(rows.size>maxRows) throw ImportRejected("Too many rows")}
        val s=text.removePrefix("\uFEFF")
        while(i<s.length) {
            val c=s[i]
            when {
                quoted -> if(c=='"') {if(i+1<s.length && s[i+1]=='"') {field.append('"');i++} else quoted=false} else field.append(c)
                c=='"' -> quoted=true
                c==',' -> endField()
                c=='\r' -> {}
                c=='\n' -> endRow()
                else -> field.append(c)
            }
            if(field.length>maxField+1) throw ImportRejected("Field too long")
            i++
        }
        if(quoted) throw ImportRejected("Unclosed quote")
        if(field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}

/** One line of a history file, reduced to what recommendations may use. Nothing else of the file is kept. */
internal data class ImportRecord(
    val title:String,
    val at:Long?,
    val series:String? = null,
    val season:Int? = null,
    val episode:Int? = null,
)

internal interface HistoryFormat {
    val provider:ProviderId
    /** Names of the profiles a file contains, so that the household can pick one for a member. */
    fun profiles(rows:List<List<String>>):List<String>
    fun records(rows:List<List<String>>,profile:String?):List<ImportRecord>
}

/**
 * The viewing history a Netflix member can download from their account, as a table with a header. The column names
 * are assumed from the documented export and have not been tried on a real file. Rows say a title was viewed on a
 * date: they never say it was finished.
 */
internal object NetflixViewingActivity:HistoryFormat {
    override val provider=ProviderId.NETFLIX
    private fun columns(rows:List<List<String>>):Map<String,Int> {
        val header=rows.firstOrNull() ?: throw ImportRejected("Empty file")
        val map=header.withIndex().associate {(i,n)->n.trim().lowercase() to i}
        if("title" !in map || "start time" !in map) throw ImportRejected("Not a viewing history")
        return map
    }
    override fun profiles(rows:List<List<String>>):List<String> {
        val c=columns(rows);val p=c["profile name"] ?: return emptyList()
        return rows.drop(1).mapNotNull {it.getOrNull(p)?.trim()?.takeIf(String::isNotEmpty)}.distinct()
    }
    override fun records(rows:List<List<String>>,profile:String?):List<ImportRecord> {
        val c=columns(rows);val p=c["profile name"]
        return rows.drop(1).mapNotNull {r->
            if(profile!=null && p!=null && r.getOrNull(p)?.trim()!=profile) return@mapNotNull null
            val title=r.getOrNull(c.getValue("title"))?.trim().orEmpty()
            if(title.isEmpty()) return@mapNotNull null
            val at=r.getOrNull(c.getValue("start time"))?.trim()?.let {runCatching {LocalDateTime.parse(it.replace(' ','T')).toInstant(ZoneOffset.UTC).toEpochMilli()}.getOrNull()}
            // "Series: Season 2: Episode title" is how an episode is written.
            val parts=title.split(": ")
            val season=parts.getOrNull(1)?.let {Regex("(?i)(?:season|saison)\\s+(\\d{1,3})").find(it)?.groupValues?.get(1)?.toInt()}
            if(parts.size>=3 && season!=null) ImportRecord(title,at,parts[0].trim(),season,null) else ImportRecord(title,at)
        }
    }
}

internal data class Matched(val record:ImportRecord,val content:ContentId)
internal data class Ambiguous(val record:ImportRecord,val candidates:List<ContentId>)
internal data class ImportPreview(
    val importId:String,
    val target:MemberId,
    val provider:ProviderId,
    val matched:List<Matched>,
    val ambiguous:List<Ambiguous>,
    val unmatched:List<ImportRecord>,
    /** Lines of the file naming the same content on the same day: counted once. */
    val duplicatesInFile:Int,
)

internal object HistoryImporter {
    /** Matches records to the shared catalogue. Nothing is stored. Two equal titles are shown, never chosen for the member. */
    fun preview(importId:String,target:MemberId,format:HistoryFormat,records:List<ImportRecord>,catalog:CatalogStore):ImportPreview {
        val byName=catalog.titles().filter {it.id.kind==ContentKind.MOVIE || it.id.kind==ContentKind.SERIES}
            .flatMap {t->listOfNotNull(normalizedTitle(t.originalTitle),t.localizedTitle?.let(::normalizedTitle)).distinct().map {n->n to t.id}}
            .groupBy({it.first},{it.second})
        val matched=mutableListOf<Matched>();val ambiguous=mutableListOf<Ambiguous>();val unmatched=mutableListOf<ImportRecord>()
        val seen=hashSetOf<String>();var duplicates=0
        for(r in records) {
            val name=normalizedTitle(r.series ?: r.title)
            val hits=byName[name].orEmpty().distinct()
            val key=name+"|"+((r.at ?: 0L)/86_400_000L)
            if(!seen.add(key)) {duplicates++;continue}
            when(hits.size) {0->unmatched+=r;1->matched+=Matched(r,hits.single());else->ambiguous+=Ambiguous(r,hits)}
        }
        return ImportPreview(importId,target,format.provider,matched,ambiguous,unmatched,duplicates)
    }

    class Outcome(val added:Int,val skipped:Int,val cancelled:Boolean)

    /**
     * Writes the matched records, and the ambiguous ones the household resolved, as events of the target member.
     * Atomic: a cancellation writes nothing. Run again with a newer file, only the new viewings are added.
     */
    fun commit(preview:ImportPreview,resolved:Map<Int,ContentId>,store:DiscoverStore,cancelled:()->Boolean={false}):Outcome {
        val data=store.open(preview.target)
        val events=mutableListOf<ViewingEvent>()
        var n=0
        fun event(content:ContentId,record:ImportRecord):ViewingEvent {
            // Dated by the file, never completed unless the file says so, which these files do not.
            return ViewingEvent(preview.importId+"-"+(n++),content,preview.provider,record.at ?: 0L,EventKind.IMPORTED_VIEW,null,null,
                Attribution.PROFILE_IMPORT,preview.target,null,preview.importId)
        }
        for(m in preview.matched) {if(cancelled()) return Outcome(0,0,true);events+=event(m.content,m.record)}
        for((i,a) in preview.ambiguous.withIndex()) {
            if(cancelled()) return Outcome(0,0,true)
            val chosen=resolved[i] ?: continue
            require(chosen in a.candidates) { "Not one of the candidates" }
            events+=event(chosen,a.record)
        }
        var added=0;var skipped=0
        for(e in events) if(data.record(e)) added++ else skipped++
        return Outcome(added,skipped,false)
    }
}
