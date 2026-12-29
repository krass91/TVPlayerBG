package com.tvplayerbg.app.player

import com.tvplayerbg.app.util.tr
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import com.tvplayerbg.app.net.StreamInfo
import com.tvplayerbg.app.store.Prefs
import java.io.File
import java.util.Locale
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode

/** Events raised by the MPV fallback engine. All callbacks are delivered on the main thread. */
interface MpvCallbacks {
    fun onMpvFileLoaded()
    fun onMpvPauseChanged(paused: Boolean)
    fun onMpvBuffering(buffering: Boolean)
    fun onMpvError(message: String?)
    fun onMpvEnded()
}

/**
 * Persistent libmpv core used as the fallback (or preferred) playback engine.
 *
 * libmpv brings its own FFmpeg decoders and hardware mediacodec integration, so 4K HEVC Main10,
 * AV1/VP9 and AC-3 / E-AC-3 / DTS audio play on boxes where ExoPlayer reports an unsupported
 * audio or video format. One core survives switching between the inline hero, fullscreen and the
 * mini player; only the video output surface is moved between views.
 */
class MpvEngine(
    context: Context,
    private val prefs: Prefs,
    private val callbacks: MpvCallbacks
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val mpv = MPV()

    private var created = false
    private var createFailed = false
    @Volatile
    private var released = false

    private var currentSurface: Surface? = null
    private var pendingDetach: Surface? = null
    private var pendingLoad: StreamInfo? = null
    private var currentInfo: StreamInfo? = null
    private var loadedUrl: String? = null
    private var mediaStarted = false
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var pendingReplace = false
    private var ignoreNextEnd = false
    private var userStopping = false
    private var lastPaused = false
    private var volumeLevel = 100
    private var aspectMode = prefs.aspect()

    private val detachRunnable = Runnable {
        val s = pendingDetach
        pendingDetach = null
        if (s != null && currentSurface === s) detachNow(s)
    }

    private val logObserver = object : MPV.LogObserver {
        override fun logMessage(prefix: String, level: Int, text: String) {
            if (level <= MPV.mpvLogLevel.MPV_LOG_LEVEL_WARN) {
                Log.w("MpvEngine", "$prefix: ${text.trim()}")
            }
        }
    }

    private val observer = object : MPV.EventObserver {
        override fun eventProperty(property: String) {
            // Not used: all observed properties are primitive typed.
        }

        override fun eventProperty(property: String, value: Boolean) {
            if (released) return
            when (property) {
                "pause" -> {
                    lastPaused = value
                    main.post { if (!released) callbacks.onMpvPauseChanged(value) }
                }
                "paused-for-cache" -> main.post { if (!released) callbacks.onMpvBuffering(value) }
            }
        }

        override fun eventProperty(property: String, value: Long) = Unit
        override fun eventProperty(property: String, value: String) = Unit
        override fun eventProperty(property: String, value: Double) = Unit
        override fun eventProperty(property: String, value: MPVNode) = Unit

        override fun event(eventId: Int, data: MPVNode) {
            if (released) return
            when (eventId) {
                MPV.mpvEvent.MPV_EVENT_FILE_LOADED -> main.post {
                    if (!released) callbacks.onMpvFileLoaded()
                }
                MPV.mpvEvent.MPV_EVENT_VIDEO_RECONFIG -> main.post {
                    if (!released) callbacks.onMpvBuffering(false)
                }
                MPV.mpvEvent.MPV_EVENT_END_FILE -> {
                    val reason = try {
                        data.asMap()?.get("reason")?.asInt()?.toInt() ?: -1
                    } catch (_: Throwable) {
                        -1
                    }
                    Log.d("MpvEngine", "end-file reason=$reason ignore=$ignoreNextEnd stopping=$userStopping")
                    main.post {
                        if (released || userStopping || loadedUrl == null) return@post
                        if (ignoreNextEnd) {
                            // This END_FILE belongs to the previous stream being replaced.
                            ignoreNextEnd = false
                            return@post
                        }
                        when (reason) {
                            // 0 = EOF, 2 = stopped, 3 = quit. Anything else (including an unknown
                            // reason -1) means the stream failed to open or decode.
                            0 -> {
                                loadedUrl = null
                                callbacks.onMpvEnded()
                            }
                            2, 3 -> Unit
                            else -> {
                                loadedUrl = null
                                callbacks.onMpvError(tr("MPV не успя да декодира потока. Проверете дали каналът излъчва."))
                            }
                        }
                    }
                }
            }
        }
    }

    val isReady: Boolean
        get() = created && !createFailed && !released

    val isSurfaceAttached: Boolean
        get() = currentSurface != null

    /** Creates and initialises the libmpv core on first use. Returns false when unavailable. */
    fun ensureCreated(): Boolean {
        if (released) return false
        if (created) return true
        if (createFailed) return false
        return try {
            val caFile = File(appContext.filesDir, "cacert.pem")
            if (!caFile.exists() || caFile.length() < 1024L) {
                runCatching {
                    appContext.assets.open("cacert.pem").use { input ->
                        caFile.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
            mpv.addObserver(observer)
            mpv.addLogObserver(logObserver)
            mpv.create(appContext)
            mpv.setOptionString("profile", "fast")
            mpv.setOptionString("msg-level", "all=warn")
            mpv.setOptionString("vo", "gpu")
            mpv.setOptionString("gpu-context", "android")
            mpv.setOptionString("opengl-es", "yes")
            // auto-safe prefers hardware MediaCodec (HEVC Main10, AV1, VP9) and falls back to FFmpeg.
            mpv.setOptionString("hwdec", "auto-safe")
            mpv.setOptionString("hwdec-codecs", "h264,hevc,mpeg2video,vp8,vp9,av1")
            mpv.setOptionString("ao", "audiotrack,opensles")
            mpv.setOptionString("audio-set-media-role", "yes")
            mpv.setOptionString("tls-verify", "yes")
            if (caFile.exists()) mpv.setOptionString("tls-ca-file", caFile.absolutePath)
            mpv.setOptionString("user-agent", prefs.userAgent())
            mpv.setOptionString("demuxer-max-bytes", (64 * 1024 * 1024).toString())
            mpv.setOptionString("demuxer-max-back-bytes", (32 * 1024 * 1024).toString())
            mpv.setOptionString("network-timeout", "15")
            mpv.setOptionString("stream-lavf-o", "reconnect=1,reconnect_streamed=1,reconnect_delay_max=5")
            mpv.setOptionString("keep-open", "no")
            mpv.setOptionString("force-window", "no")
            mpv.setOptionString("volume-max", "100")
            mpv.init()
            mpv.observeProperty("pause", MPV.mpvFormat.MPV_FORMAT_FLAG)
            mpv.observeProperty("paused-for-cache", MPV.mpvFormat.MPV_FORMAT_FLAG)
            mpv.setOptionString("idle", "yes")
            mpv.setOptionString("save-position-on-quit", "no")
            mpv.setPropertyInt("volume", volumeLevel)
            applyAspectInternal()
            created = true
            true
        } catch (t: Throwable) {
            createFailed = true
            runCatching { mpv.destroy() }
            false
        }
    }

    /** Starts a stream. Loading is deferred until a video surface is attached so the first frame renders. */
    fun load(info: StreamInfo) {
        if (released) return
        if (!ensureCreated()) {
            callbacks.onMpvError(tr("MPV двигателят не е наличен на това устройство."))
            return
        }
        userStopping = false
        lastPaused = false
        pendingReplace = mediaStarted
        ignoreNextEnd = false
        currentInfo = info
        loadedUrl = info.url
        pendingLoad = info
        if (currentSurface != null) {
            doLoad()
        }
    }

    private fun doLoad() {
        val info = pendingLoad ?: return
        pendingLoad = null
        try {
            applyHeaders(info.headers)
            mpv.setPropertyInt("volume", volumeLevel)
            mpv.setPropertyBoolean("pause", false)
            applyAspectInternal()
            ignoreNextEnd = pendingReplace && mediaStarted
            pendingReplace = false
            mediaStarted = true
            mpv.command("loadfile", info.url, "replace")
        } catch (t: Throwable) {
            pendingLoad = null
            loadedUrl = null
            callbacks.onMpvError(tr("MPV не можа да стартира потока."))
        }
    }

    private fun applyHeaders(headers: Map<String, String>) {
        if (headers.isEmpty()) {
            runCatching { mpv.setPropertyString("http-header-fields", "") }
            return
        }
        val raw = headers.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .sortedWith(compareBy({ it.key.lowercase(Locale.ROOT) }, { it.value }))
            .joinToString(",") { (key, value) ->
                "$key: $value".replace("\\", "\\\\").replace(",", "\\,")
            }
        mpv.setPropertyString("http-header-fields", raw)
    }

    fun setPaused(paused: Boolean) {
        if (!isReady) return
        runCatching { mpv.setPropertyBoolean("pause", paused) }
    }

    fun setVolume(level: Int) {
        volumeLevel = level.coerceIn(0, 100)
        if (isReady) runCatching { mpv.setPropertyInt("volume", volumeLevel) }
    }

    fun setAspect(mode: Int) {
        aspectMode = mode
        if (isReady) applyAspectInternal()
    }

    private fun applyAspectInternal() {
        if (!isReady && !created) {
            // Options are applied after init; properties only when the core exists.
        }
        if (!isReady) return
        runCatching {
            when (aspectMode) {
                1 -> {
                    // Stretch to fill the surface.
                    mpv.setPropertyString("keepaspect", "no")
                    mpv.setPropertyString("panscan", "0")
                }
                2 -> {
                    // Keep the aspect ratio and zoom/crop to cover the surface.
                    mpv.setPropertyString("keepaspect", "yes")
                    mpv.setPropertyString("panscan", "1.0")
                }
                else -> {
                    mpv.setPropertyString("keepaspect", "yes")
                    mpv.setPropertyString("panscan", "0")
                }
            }
        }
    }

    /** Stops the current stream and clears buffered data, keeping the core ready for reuse. */
    fun stop() {
        userStopping = true
        loadedUrl = null
        pendingLoad = null
        currentInfo = null
        mediaStarted = false
        pendingReplace = false
        ignoreNextEnd = false
        if (isReady) {
            runCatching { mpv.command("stop") }
        }
    }

    /** Called from SurfaceHolder.Callback.surfaceChanged: mpv needs the new pixel size for its EGL surface. */
    fun setSurfaceSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        surfaceWidth = width
        surfaceHeight = height
        if (created) {
            runCatching { mpv.setPropertyString("android-surface-size", "${width}x$height") }
        }
    }

    fun attachSurface(surface: Surface) {
        if (released) return
        main.removeCallbacks(detachRunnable)
        pendingDetach = null
        if (currentSurface === surface) return
        if (!ensureCreated()) {
            callbacks.onMpvError(tr("MPV двигателят не е наличен на това устройство."))
            return
        }
        val previous = currentSurface
        currentSurface = surface
        // The new SurfaceView reports its real size through surfaceChanged right after creation.
        surfaceWidth = 0
        surfaceHeight = 0
        try {
            if (previous != null) {
                // Hard hand-over between two live views (inline <-> fullscreen <-> mini player):
                // fully release the old video output first, otherwise mpv can keep playing audio
                // on a black picture. First-ever attach must NOT touch vo/force-window before
                // attachSurface + loadfile (mirrors the known-good BaseMPVView sequence).
                runCatching { mpv.setPropertyString("vo", "null") }
                runCatching { mpv.setPropertyString("force-window", "no") }
                runCatching { mpv.detachSurface() }
            }
            mpv.attachSurface(surface)
            mpv.setOptionString("force-window", "yes")

            val pending = pendingLoad
            when {
                pending != null -> {
                    // Initial playback: attachSurface -> force-window=yes -> loadfile.
                    doLoad()
                }
                currentInfo != null -> {
                    // Re-attach after a surface hand-over or returning from a detached state.
                    mpv.setPropertyString("vo", "gpu")
                    applyAspectInternal()
                    reloadOnNewSurface(currentInfo!!)
                }
                else -> {
                    mpv.setPropertyString("vo", "gpu")
                    applyAspectInternal()
                }
            }
        } catch (t: Throwable) {
            callbacks.onMpvError(tr("MPV не можа да прикачи видео повърхността."))
        }
    }

    private fun reloadOnNewSurface(info: StreamInfo) {
        try {
            callbacks.onMpvBuffering(true)
            applyHeaders(info.headers)
            mpv.setPropertyInt("volume", volumeLevel)
            lastPaused = false
            mpv.setPropertyBoolean("pause", false)
            applyAspectInternal()
            ignoreNextEnd = mediaStarted
            mediaStarted = true
            mpv.command("loadfile", info.url, "replace")
        } catch (_: Throwable) {
            callbacks.onMpvError(tr("MPV не можа да възстанови картината на новата повърхност."))
        }
    }

    /** Detaches after a short grace period so inline <-> fullscreen transitions can hand over directly. */
    fun detachSurface(surface: Surface) {
        if (currentSurface !== surface) return
        pendingDetach = surface
        main.removeCallbacks(detachRunnable)
        main.postDelayed(detachRunnable, 320L)
    }

    private fun detachNow(surface: Surface) {
        if (currentSurface !== surface) return
        currentSurface = null
        surfaceWidth = 0
        surfaceHeight = 0
        if (!isReady) return
        runCatching {
            mpv.setPropertyString("vo", "null")
            mpv.setPropertyString("force-window", "no")
            mpv.detachSurface()
        }
    }

    fun release() {
        if (released) return
        released = true
        userStopping = true
        main.removeCallbacks(detachRunnable)
        pendingDetach = null
        pendingLoad = null
        currentInfo = null
        loadedUrl = null
        currentSurface = null
        if (created || isReady) {
            runCatching { mpv.command("stop") }
            runCatching { mpv.destroy() }
        }
        created = false
    }
}
