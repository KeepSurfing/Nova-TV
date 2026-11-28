package dev.plume

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

/** A foreground cache shared by the hero and cards. No titles, links or bitmaps are written to disk. */
internal class NovaArtwork(private val context: Context) {
    private val io = ThreadPoolExecutor(2,2,0L,TimeUnit.MILLISECONDS,ArrayBlockingQueue(8))
    private val lowRam = context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice == true
    private val main = Handler(Looper.getMainLooper())
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory()/6).coerceIn(6L shl 20,48L shl 20).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val waiting = mutableMapOf<String, MutableList<(Bitmap?) -> Unit>>()
    private val tasks = mutableMapOf<String,Future<*>>()
    private val retryAfter = LruCache<String,Long>(16)
    private var generation = 0
    fun load(key: String?, pkg: String, online: Boolean, target: Int = 1920, apply: (Bitmap?) -> Unit) {
        if (key == null) return apply(null)
        val prefs = context.getSharedPreferences("nova.v1",Context.MODE_PRIVATE)
        val budget = cache.maxSize()
        val quality = prefs.getString("quality","auto")
        val high = budget >= (40 shl 20) && (quality=="quality" || quality=="auto" && !lowRam)
        val width = target.coerceIn(128,if (high) 3840 else 1920)
        val token = "$pkg|$width|$key"
        cache.get(token)?.let { apply(it); return }
        if ((retryAfter.get(token) ?: 0) > SystemClock.elapsedRealtime()) return apply(null)
        waiting[token]?.let { it.add(apply); return }
        waiting[token] = mutableListOf(apply)
        val ticket = generation
        try { tasks[token] = io.submit {
            val bitmap = try {
                val uri = Uri.parse(key)
                val bytes = when (uri.scheme) {
                    "resource" -> context.resources.openRawResource(uri.schemeSpecificPart.toInt()).use(::readLimited)
                    "picked" -> {
                        val saved = prefs.getString("art:$pkg",null)
                        if (saved != uri.schemeSpecificPart) null else context.contentResolver.openInputStream(Uri.parse(saved))?.use(::readLimited)
                    }
                    "content" -> {
                        if (context.packageManager.resolveContentProvider(uri.authority.orEmpty(), 0)?.packageName != pkg) null
                        else context.contentResolver.openInputStream(uri)?.use(::readLimited)
                    }
                    "https" -> if (online && uri.userInfo == null) remote(key) else null
                    else -> null
                }
                bytes?.let { decode(it,width,budget) }
            } catch (_: Exception) { null }
            main.post {
                if (ticket == generation) {
                    tasks.remove(token)
                    if (bitmap != null) cache.put(token, bitmap)
                    else retryAfter.put(token,SystemClock.elapsedRealtime()+30_000)
                    waiting.remove(token)?.forEach { it(bitmap) }
                }
            }
        } } catch (_: RejectedExecutionException) { waiting.remove(token)?.forEach { it(null) } }
    }
    private fun remote(key: String): ByteArray? {
        val c = URL(key).openConnection() as HttpsURLConnection
        return try {
            c.connectTimeout = 3500
            c.readTimeout = 4000
            c.instanceFollowRedirects = false
            c.useCaches = false
            if (c.responseCode != 200 || c.contentLengthLong > MAX_BYTES) null else c.inputStream.use(::readLimited)
        } finally { c.disconnect() }
    }
    fun cancelPending(): Boolean {
        val interrupted=tasks.isNotEmpty()
        generation++
        tasks.values.forEach { it.cancel(true) }
        tasks.clear(); waiting.clear(); io.purge()
        return interrupted
    }
    fun clear() { cancelPending(); cache.evictAll(); retryAfter.evictAll() }
    fun close() { clear(); io.shutdownNow() }
    companion object {
        private const val MAX_BYTES = 6 * 1024 * 1024
        private fun readLimited(input: InputStream): ByteArray? {
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16384)
            while (true) {
                val n = input.read(buf)
                if (n < 0) return out.toByteArray()
                if (out.size() + n > MAX_BYTES || Thread.currentThread().isInterrupted) return null
                out.write(buf, 0, n)
            }
        }
        private fun decode(bytes: ByteArray, target: Int, budget: Int): Bitmap? {
            val opt = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opt)
            if (opt.outWidth !in 1..12000 || opt.outHeight !in 1..12000 || opt.outWidth.toLong() * opt.outHeight > 48_000_000) return null
            opt.inJustDecodeBounds = false
            opt.inSampleSize = 1
            val pixels = opt.outWidth.toLong()*opt.outHeight
            val limit = minOf(budget/4L,target.toLong()*target*9/8)
            while (maxOf(opt.outWidth,opt.outHeight)/opt.inSampleSize >= target*2 ||
                pixels/opt.inSampleSize/opt.inSampleSize > limit) opt.inSampleSize *= 2
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opt)
        }
    }
}
