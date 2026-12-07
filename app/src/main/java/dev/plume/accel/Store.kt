package dev.plume.accel

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The lab's own file: the last measurement of each combination and the last discovery. It stays on the television,
 * outside any backup and outside the settings transfer.
 */
internal class AccelStore(private val file:File,private val limit:Int=200) {
    private val records=LinkedHashMap<String,AccelRecord>()
    var facts:List<Fact> = emptyList()
        private set
    private var read=false

    private fun load() {
        if(read) return
        read=true
        val root=runCatching {JSONObject(file.readText())}.getOrNull() ?: return
        root.optJSONArray("records")?.let {a->for(i in 0 until a.length()) AccelRecord.read(a.getJSONObject(i))?.let {records[it.key]=it}}
        facts=runCatching {factsFrom(root.optJSONArray("facts")?.toString() ?: "[]")}.getOrDefault(emptyList())
    }

    fun all():List<AccelRecord> {load();return records.values.toList()}
    fun discovered():List<Fact> {load();return facts}

    fun put(record:AccelRecord) {
        load()
        records.remove(record.key);records[record.key]=record
        while(records.size>limit) records.remove(records.keys.first())
        save()
    }
    fun put(found:List<Fact>) {load();facts=found;save()}
    fun clear() {records.clear();facts=emptyList();read=true;file.delete()}

    private fun save() {
        // Written beside and moved over: a process stopped in the middle leaves the former file whole.
        val next=File(file.path+".new")
        runCatching {
            file.parentFile?.mkdirs()
            next.writeText(json())
            Files.move(next.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)
        }.onFailure {next.delete()}
    }

    /** The export: every record and the facts of the last discovery. */
    fun json():String {
        load()
        return JSONObject().put("format","nova-accel").put("version",1)
            .put("records",JSONArray(records.values.map {it.json()}))
            .put("facts",JSONArray(factsJson(facts))).toString(1)
    }
    fun csvText():String=csv(all())
}
