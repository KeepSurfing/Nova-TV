package dev.plume

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Private copies of the pictures NOVA showed for the titles the optional history keeps. A publisher may withdraw
 * an address, or the permission to read it, when another profile is selected: the card then keeps its picture.
 * Only pictures are stored, under digests, and the history alone decides which titles may have one.
 */
internal class NovaStills(private val directory:File,private val budget:Long=48L shl 20) {
    @Volatile private var held:Set<String> = emptySet()
    /** What was last written under a name, so that the same picture shown again is not written again. */
    private val written=ConcurrentHashMap<String,String>()
    private fun name(key:String,hero:Boolean)=mediaDigest(key)+if(hero) ".h" else ".c"

    /** The titles the history keeps. The copies of any other title are erased. */
    fun retain(keys:Set<String>) {
        if(keys==held && keys.isNotEmpty()) return
        held=keys
        writer.execute {sweep()}
    }
    /** How many times every copy was erased: what had been copied is then wanted again. */
    var erasures=0
        private set
    fun clear() { erasures++;held=emptySet();written.clear();writer.execute {directory.listFiles()?.forEach {it.delete()}} }
    fun holds(key:String)=key in held

    /** [source] tells one address from another. It is only compared, never stored. */
    fun save(key:String,hero:Boolean,image:Bitmap,source:String) {
        if(key !in held) return
        val file=name(key,hero)
        val stamp=mediaDigest(source)+"/"+image.width+"x"+image.height
        if(written.put(file,stamp)==stamp) return
        writer.execute {
            if(key !in held) return@execute
            val target=File(directory,file)
            val old=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            if(target.isFile) BitmapFactory.decodeFile(target.path,old)
            // A smaller picture, from an address tried after a failure, never replaces a better copy.
            if(old.outWidth>0 && old.outWidth.toLong()*old.outHeight>image.width.toLong()*image.height) return@execute
            runCatching {
                directory.mkdirs();val atomic=AtomicFile(target);val out=atomic.startWrite()
                try {check(image.compress(Bitmap.CompressFormat.JPEG,88,out));atomic.finishWrite(out)}
                catch(e:Exception) {atomic.failWrite(out);throw e}
            }.onFailure {written.remove(file)}
            sweep()
        }
    }
    /** The name of the copy of a title's picture, when there is one. */
    fun find(key:String,hero:Boolean):String? = name(key,hero).takeIf {File(directory,it).isFile}
    fun read(file:String):ByteArray? {
        if(!file.matches(Regex("[0-9a-f]{64}[.][hc]"))) return null
        return runCatching {File(directory,file).inputStream().use(::readArt)}.getOrNull()
    }
    val count get()=directory.listFiles()?.size ?: 0
    val occupancy get()=directory.listFiles()?.sumOf {it.length()} ?: 0L

    private fun sweep() {
        val keep=held.flatMapTo(HashSet()) {listOf(name(it,true),name(it,false))}
        var bytes=0L
        directory.listFiles().orEmpty().sortedByDescending {it.lastModified()}.forEach {file->
            if(file.name !in keep || bytes+file.length()>budget) {written.remove(file.name);file.delete()}
            else bytes+=file.length()
        }
    }
    /** Waits for the pending writes. For the tests. */
    fun settle() { writer.submit {}.get(10,TimeUnit.SECONDS) }
    companion object { private val writer=Executors.newSingleThreadExecutor() }
}
