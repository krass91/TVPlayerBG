package com.tvplayerbg.app.player

import com.tvplayerbg.app.util.tr
import android.content.Context
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Log
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Live recorder (DVR) for the channel that is currently being watched.
 *
 * Writes the stream to an MPEG-TS file in the app's external Movies folder
 * (`Android/data/com.tvplayerbg.app/files/Movies/TVPlayerBG/`). HLS streams (m3u8) are recorded by
 * following the media playlist and downloading each new segment as it appears; plain HTTP MPEG-TS
 * streams are copied directly. Recording runs on its own thread, so zapping channels does not stop
 * it — stop it with [stop].
 */
class RecordingManager(
    private val context: Context,
    private val client: OkHttpClient
) {
    interface Listener {
        fun onRecordingStarted(file: File)
        fun onRecordingStopped(file: File?, error: String?)
    }

    @Volatile
    var isRecording: Boolean = false
        private set

    @Volatile
    var outputFile: File? = null
        private set

    @Volatile
    var startedAt: Long = 0L
        private set

    private val stopFlag = AtomicBoolean(false)
    private var thread: Thread? = null
    private var listener: Listener? = null

    @Volatile
    private var activeCall: Call? = null

    fun start(url: String, headers: Map<String, String>, channelName: String, listener: Listener?): Boolean {
        if (isRecording) return false
        if (url.isBlank()) return false
        return try {
            val dir = recordingsDir()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safe = channelName.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').take(40).ifBlank { "channel" }
            val file = File(dir, "TVPlayerBG_${safe}_$stamp.ts")
            this.listener = listener
            outputFile = file
            startedAt = System.currentTimeMillis()
            stopFlag.set(false)
            isRecording = true
            thread = Thread({ runRecord(url, headers.toMap(), file) }, "tvplayerbg-recorder").also { it.start() }
            listener?.onRecordingStarted(file)
            true
        } catch (_: Throwable) {
            isRecording = false
            listener?.onRecordingStopped(null, tr("Записът не можа да стартира."))
            false
        }
    }

    fun stop() {
        if (!isRecording) return
        stopFlag.set(true)
        runCatching { activeCall?.cancel() }
    }

    fun recordingsDir(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val dir = File(base, "TVPlayerBG")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun recordings(): List<File> {
        val files = recordingsDir().listFiles()
        return files?.filter { it.isFile && it.length() > 0 }?.sortedByDescending { it.lastModified() }.orEmpty()
    }

    private fun applyHeaders(builder: Request.Builder, headers: Map<String, String>) {
        headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank() && !k.equals("User-Agent", ignoreCase = true)) {
                runCatching { builder.header(k, v) }
            }
        }
        builder.header("User-Agent", headers["User-Agent"]?.takeIf { it.isNotBlank() } ?: "TVPlayerBG/1.0")
        builder.header("Accept", "*/*")
    }

    private fun resolveUrl(base: String, ref: String): String {
        return try {
            base.toHttpUrlOrNull()?.resolve(ref)?.toString() ?: ref
        } catch (_: Throwable) {
            ref
        }
    }

    private fun runRecord(url: String, headers: Map<String, String>, outFile: File) {
        var error: String? = null
        var out: OutputStream? = null
        try {
            out = BufferedOutputStream(FileOutputStream(outFile), 128 * 1024)
            var target = url
            var playlistUrl: String? = null
            var nextSeq = -1L
            var guard = 0
            while (!stopFlag.get() && guard++ < 200_000) {
                val request = Request.Builder().url(target).build().newBuilder().also { applyHeaders(it, headers) }.build()
                val call = client.newCall(request)
                activeCall = call
                try {
                    call.execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    val body = resp.body ?: throw IllegalStateException("empty body")
                    val finalUrl = resp.request.url.toString()
                    val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
                    val input = BufferedInputStream(body.byteStream(), 64 * 1024)
                    input.mark(64)
                    val head = ByteArray(24)
                    val hn = input.read(head)
                    input.reset()
                    val headStr = String(head, 0, hn.coerceAtLeast(0), Charsets.UTF_8).trimStart()
                    val looksHls = headStr.startsWith("#EXTM3U") || contentType.contains("mpegurl") || target.contains(".m3u8", ignoreCase = true)
                    if (looksHls) {
                        val text = input.readBytes().toString(Charsets.UTF_8)
                        if (text.contains("#EXT-X-STREAM-INF")) {
                            // Master playlist: follow the first variant stream.
                            val variant = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                            if (variant != null) {
                                target = resolveUrl(finalUrl, variant)
                                playlistUrl = target
                                nextSeq = -1L
                                return@use
                            }
                        }
                        if (playlistUrl == null) playlistUrl = finalUrl
                        var seq = 0L
                        for (line in text.lineSequence()) {
                            val l = line.trim()
                            if (l.startsWith("#EXT-X-MEDIA-SEQUENCE:")) {
                                seq = l.substringAfter(":").trim().toLongOrNull() ?: 0L
                            }
                        }
                        val segments = ArrayList<Pair<Long, String>>()
                        var idx = 0
                        for (line in text.lineSequence()) {
                            val l = line.trim()
                            if (l.isEmpty() || l.startsWith("#")) continue
                            segments.add((seq + idx) to resolveUrl(playlistUrl, l))
                            idx++
                        }
                        val pending = if (nextSeq < 0L) segments.takeLast(3) else segments.filter { it.first >= nextSeq }
                        for ((segSeq, segUrl) in pending) {
                            if (stopFlag.get()) break
                            val segReq = Request.Builder().url(segUrl).build().newBuilder().also { applyHeaders(it, headers) }.build()
                            val segCall = client.newCall(segReq)
                            activeCall = segCall
                            segCall.execute().use { sr ->
                                if (sr.isSuccessful) {
                                    sr.body?.byteStream()?.use { ins ->
                                        val buf = ByteArray(64 * 1024)
                                        while (!stopFlag.get()) {
                                            val n = ins.read(buf)
                                            if (n <= 0) break
                                            out.write(buf, 0, n)
                                        }
                                    }
                                }
                            }
                            nextSeq = segSeq + 1
                        }
                        if (text.contains("#EXT-X-ENDLIST")) break
                    } else {
                        // Progressive stream (MPEG-TS): copy bytes until stopped or the stream closes.
                        val buf = ByteArray(64 * 1024)
                        while (!stopFlag.get()) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                        }
                        if (stopFlag.get()) break
                    }
                    } // use(resp)
                } finally {
                    activeCall = null
                }
                if (stopFlag.get()) break
                if (playlistUrl != null) {
                    target = playlistUrl
                    Thread.sleep(1500L)
                } else {
                    // Progressive stream closed on its own — reconnect after a short pause.
                    Thread.sleep(1200L)
                }
            }
        } catch (t: Throwable) {
            if (!stopFlag.get()) error = t.message ?: "record_failed"
            Log.w("RecordingManager", "record error: ${t.message}")
        } finally {
            try {
                out?.flush()
                out?.close()
            } catch (_: Throwable) {
            }
            isRecording = false
            activeCall = null
            val file = outputFile
            val err: String? = when {
                file == null -> tr("Записът не можа да стартира.")
                file.length() < 1024L -> {
                    file.delete()
                    error ?: tr("Записът е празен (няма данни от потока).")
                }
                else -> error
            }
            Handler(Looper.getMainLooper()).post {
                listener?.onRecordingStopped(if (err == null) file else null, err)
            }
        }
    }
}
