package com.tvplayerbg.app

import com.tvplayerbg.app.util.trf
import com.tvplayerbg.app.util.tr
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.tvplayerbg.app.model.Category
import com.tvplayerbg.app.model.Channel
import com.tvplayerbg.app.model.Programme
import com.tvplayerbg.app.model.Profile
import com.tvplayerbg.app.model.SourceData
import com.tvplayerbg.app.net.Net
import com.tvplayerbg.app.net.StreamInfo
import com.tvplayerbg.app.player.MpvCallbacks
import com.tvplayerbg.app.player.MpvEngine
import com.tvplayerbg.app.player.RecordingManager
import com.tvplayerbg.app.player.TvRenderersFactory
import com.tvplayerbg.app.repo.SourceRepository
import com.tvplayerbg.app.store.Prefs
import java.io.File
import java.util.Locale

enum class AppTab(private val labelBg: String, val icon: ImageVector) {
    HOME("Начало", Icons.Rounded.Home),
    CHANNELS("Канали", Icons.Rounded.LiveTv),
    GUIDE("ТВ гид", Icons.Rounded.CalendarMonth),
    FAVORITES("Любими", Icons.Rounded.Favorite),
    SEARCH("Търсене", Icons.Rounded.Search),
    SOURCES("Източници", Icons.Rounded.Dns),
    SETTINGS("Настройки", Icons.Rounded.Settings);

    /** Read at composition time so the tab label follows live language changes. */
    val label: String get() = tr(labelBg)

    companion object {
        val bottomBarItems = listOf(HOME, CHANNELS, GUIDE, FAVORITES, SOURCES, SETTINGS)
    }
}

enum class PlaybackStatus { IDLE, RESOLVING, PLAYING, PAUSED, BUFFERING, ERROR }

enum class PlayerBackend { EXO, MPV }

/**
 * Holds application state, the single ExoPlayer instance and all source/playback actions.
 * Created once per Activity and released when the Activity is destroyed.
 */
class AppController(context: Context) {

    private val appContext = context.applicationContext
    val prefs: Prefs = Prefs(appContext)
    val repo: SourceRepository = SourceRepository.get(appContext)
    private val handler = Handler(Looper.getMainLooper())

    // ------------------------------------------------------------- navigation / data
    var tab by mutableStateOf(AppTab.HOME)
    var profiles by mutableStateOf(prefs.profiles())
    var activeProfile by mutableStateOf(prefs.activeProfile())
    var channels by mutableStateOf<List<Channel>>(emptyList())
    var categories by mutableStateOf<List<Category>>(emptyList())
    var favorites by mutableStateOf<List<Channel>>(emptyList())
    var favoriteKeys by mutableStateOf<Set<String>>(emptySet())
    var recents by mutableStateOf<List<Channel>>(emptyList())
    var loadingChannels by mutableStateOf(false)
    var loadError by mutableStateOf<String?>(null)
    var channelsFromCache by mutableStateOf(false)
    var selectedCategoryId by mutableStateOf(Category.ALL)
    var searchQuery by mutableStateOf("")

    // ------------------------------------------------------------- source sheet
    var addSourceOpen by mutableStateOf(false)
    var addSourceInitialType by mutableStateOf(Profile.TYPE_M3U)
    var editingProfile by mutableStateOf<Profile?>(null)
    var sourceConnecting by mutableStateOf(false)

    // ------------------------------------------------------------- playback state
    var selectedChannel by mutableStateOf<Channel?>(null)
    var playingChannel by mutableStateOf<Channel?>(null)
    var status by mutableStateOf(PlaybackStatus.IDLE)
    var isBuffering by mutableStateOf(false)
    var isPlaying by mutableStateOf(false)
    var isMuted by mutableStateOf(false)
    var playerError by mutableStateOf<String?>(null)
    var isFullscreen by mutableStateOf(false)
    var nowProgramme by mutableStateOf<Programme?>(null)
    var nextProgramme by mutableStateOf<Programme?>(null)

    var toastMessage by mutableStateOf<String?>(null)
    var addSourceRefreshKey by mutableIntStateOf(0)
    var guideTick by mutableIntStateOf(0)
    var bufferMsState by mutableIntStateOf(prefs.bufferMs())
    var aspectState by mutableIntStateOf(prefs.aspect())
    var autoPlayLastState by mutableStateOf(prefs.autoPlayLast())
    var showNumbersState by mutableStateOf(prefs.showNumbers())
    var defaultEpgState by mutableStateOf(prefs.defaultEpg())
    var epgLoading by mutableStateOf(false)
    var epgStatus by mutableStateOf<String?>(null)
    var epgError by mutableStateOf<String?>(null)
    var settingsStartAtData by mutableStateOf(false)
    var playbackEngineState by mutableStateOf(prefs.playbackEngine())

    // ------------------------------------------------------------- TV remote / fullscreen UI
    var backend by mutableStateOf(PlayerBackend.EXO)
    var showFullscreenChannels by mutableStateOf(false)
    /** True while the TV guide grid is shown on top of the fullscreen player. */
    var showFullscreenGuide by mutableStateOf(false)
    /** True while the archive (catch-up) programme list is shown on top of the fullscreen player. */
    var showFullscreenArchive by mutableStateOf(false)
    /** Non-null while a past programme is playing from the server archive (catch-up media player). */
    var archiveProgramme by mutableStateOf<Programme?>(null)
    /** Channel the archive recording belongs to. */
    var archiveChannel by mutableStateOf<Channel?>(null)
    /** Non-null while a local recording (DVR file) is played in the fullscreen player. */
    var localRecording by mutableStateOf<File?>(null)

    // DVR recording of the current live channel (saved on the device as .ts).
    var isRecording by mutableStateOf(false)
        private set
    var recordingChannelName by mutableStateOf<String?>(null)
        private set
    var recordingElapsedSec by mutableIntStateOf(0)
        private set
    /** Bumped when a recording is saved or deleted so the recordings list refreshes. */
    var recordingsVersion by mutableIntStateOf(0)
        private set
    private var recorder: RecordingManager? = null
    private val recordingTicker = object : Runnable {
        override fun run() {
            if (released || !isRecording) return
            recordingElapsedSec = ((System.currentTimeMillis() - recordingStartedAt) / 1000L).toInt().coerceAtLeast(0)
            handler.postDelayed(this, 1000L)
        }
    }
    private var recordingStartedAt = 0L
    /** Bumped on every remote-key interaction; the fullscreen player uses it to wake its controls. */
    var interactionTick by mutableIntStateOf(0)
        private set
    var fullscreenCategoryId by mutableStateOf(Category.ALL)
    var channelInput by mutableStateOf("")
    /** Non-null while the live preview (with sound) is playing in the embedded interface. */
    var previewChannel by mutableStateOf<Channel?>(null)

    private val dataSourceFactory: OkHttpDataSource.Factory
    private val mediaSourceFactory: DefaultMediaSourceFactory
    val player: ExoPlayer

    private var mpvEngine: MpvEngine? = null
    private var mpvTriedForCurrent = false
    private var mpvPaused = false

    private var currentStream: StreamInfo? = null
    private val alternatives = ArrayList<String>()
    private var alternativeIndex = 0
    private var playRequestId = 0
    private var loadToken = 0

    // "Audio plays but picture stays black" guard (typical for 4K HEVC/10-bit streams whose
    // hardware decoder fails and silently lands on an unusably slow software decoder).
    private var streamHasVideo = false
    private var videoFrameRendered = false
    private var videoWatchdogAttempts = 0
    private var videoWatchdogArmed = false

    private val videoWatchdog = object : Runnable {
        override fun run() {
            if (released || backend != PlayerBackend.EXO) {
                videoWatchdogArmed = false
                return
            }
            if (!streamHasVideo || videoFrameRendered || status == PlaybackStatus.ERROR) {
                videoWatchdogArmed = false
                return
            }
            if (!player.isPlaying || player.playbackState != Player.STATE_READY) {
                // Still connecting / buffering: not a black-picture symptom yet.
                if (videoWatchdogAttempts < 25) {
                    videoWatchdogAttempts++
                    handler.postDelayed(this, 1_000L)
                } else {
                    videoWatchdogArmed = false
                }
                return
            }
            videoWatchdogArmed = false
            if (playbackEngineState != "exo" && !mpvTriedForCurrent) {
                val info = currentStream ?: return
                Log.w(TAG, "Audio is playing but no video frame was rendered for ${7 + videoWatchdogAttempts}s; handing the stream over to MPV")
                mpvTriedForCurrent = true
                startMpv(info)
            }
        }
    }

    private fun resetVideoWatchdog() {
        handler.removeCallbacks(videoWatchdog)
        videoFrameRendered = false
        streamHasVideo = false
        videoWatchdogAttempts = 0
        videoWatchdogArmed = false
    }

    private fun updateStreamTracks(tracks: Tracks) {
        streamHasVideo = tracks.groups.any { group ->
            group.type == C.TRACK_TYPE_VIDEO && group.isSelected
        }
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_VIDEO && group.type != C.TRACK_TYPE_AUDIO) continue
            for (i in 0 until group.length) {
                val f = group.getTrackFormat(i)
                Log.i(TAG, "Track type=${group.type} selected=${group.isSelected} mime=${f.sampleMimeType} ${f.width}x${f.height} codecs=${f.codecs} bitrate=${f.bitrate}")
            }
        }
    }

    private fun armVideoWatchdogIfNeeded() {
        if (released || backend != PlayerBackend.EXO) return
        if (!streamHasVideo || videoFrameRendered || videoWatchdogArmed) return
        videoWatchdogArmed = true
        videoWatchdogAttempts = 0
        // Give the decoder a fair chance (zapping, first key frame, HLS segment fetch).
        handler.postDelayed(videoWatchdog, 7_000L)
    }
    private var autoPlayAttempted = false
    private var released = false

    private val channelInputCommit = Runnable { commitChannelInput() }

    private val epgTicker = object : Runnable {
        override fun run() {
            if (released) return
            updateNowPlaying()
            handler.postDelayed(this, 20_000L)
        }
    }

    private val repoListener = object : SourceRepository.Listener {
        override fun onGuideUpdated() {
            updateNowPlaying()
        }

        override fun onProviderGuideUpdated() {
            updateNowPlaying()
        }
    }

    init {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(5_000, bufferMax(), bufferPlay(), bufferRebuffer())
            .build()
        dataSourceFactory = OkHttpDataSource.Factory(Net.get(appContext).client(prefs.insecureTls()))
        mediaSourceFactory = DefaultMediaSourceFactory(appContext).setDataSourceFactory(dataSourceFactory)
        // Hardware MediaCodec first (HEVC 4K), with bundled FFmpeg audio + dav1d AV1 software
        // decoders as fallback, before the controller switches the stream to libmpv.
        val renderersFactory = TvRenderersFactory(appContext)
        player = ExoPlayer.Builder(appContext, renderersFactory)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
        player.setAudioAttributes(AudioAttributes.DEFAULT, true)
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (backend != PlayerBackend.EXO) return
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        isBuffering = true
                        if (status != PlaybackStatus.ERROR) status = PlaybackStatus.BUFFERING
                    }
                    Player.STATE_READY -> {
                        isBuffering = false
                        if (status != PlaybackStatus.ERROR) {
                            status = if (player.isPlaying) PlaybackStatus.PLAYING else PlaybackStatus.PAUSED
                        }
                        updateNowPlaying()
                        if (player.isPlaying) armVideoWatchdogIfNeeded()
                    }
                    Player.STATE_ENDED -> {
                        isBuffering = false
                        if (status != PlaybackStatus.ERROR) status = PlaybackStatus.PAUSED
                    }
                    Player.STATE_IDLE -> {
                        isBuffering = false
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                if (backend != PlayerBackend.EXO) return
                isPlaying = playing
                if (status == PlaybackStatus.ERROR || status == PlaybackStatus.RESOLVING) return
                status = when {
                    isBuffering -> PlaybackStatus.BUFFERING
                    playing -> PlaybackStatus.PLAYING
                    player.playbackState == Player.STATE_READY -> PlaybackStatus.PAUSED
                    else -> status
                }
                if (playing && player.playbackState == Player.STATE_READY) armVideoWatchdogIfNeeded()
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (backend != PlayerBackend.EXO) return
                updateStreamTracks(tracks)
                if (player.isPlaying) armVideoWatchdogIfNeeded()
            }

            override fun onRenderedFirstFrame() {
                if (backend != PlayerBackend.EXO) return
                videoFrameRendered = true
                videoWatchdogArmed = false
                handler.removeCallbacks(videoWatchdog)
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (backend != PlayerBackend.EXO) return
                Log.i(TAG, "Video size changed: ${videoSize.width}x${videoSize.height} (unapplied rotation=${videoSize.unappliedRotationDegrees})")
            }

            override fun onPlayerError(error: PlaybackException) {
                handler.removeCallbacks(videoWatchdog)
                videoWatchdogArmed = false
                if (backend != PlayerBackend.EXO) return
                if (alternativeIndex < alternatives.size) {
                    val next = alternatives[alternativeIndex++]
                    val info = StreamInfo(next)
                    currentStream?.headers?.let { info.headers.putAll(it) }
                    playExoStream(info)
                    return
                }
                // 4K HDR channels often use HEVC Main10 + AC-3/E-AC-3/DTS, which ExoPlayer cannot
                // decode on every TV box. In automatic mode hand the same stream to libmpv.
                if (shouldFallbackToMpv(error)) {
                    mpvTriedForCurrent = true
                    val info = currentStream
                    if (info != null) {
                        startMpv(info)
                        return
                    }
                }
                isBuffering = false
                isPlaying = false
                status = PlaybackStatus.ERROR
                playerError = translatePlaybackError(error)
            }
        })
        repo.addListener(repoListener)
        handler.postDelayed(epgTicker, 20_000L)
        startLoad(force = false, autoPlay = true, onDone = null)
    }

    private fun bufferMax(): Int = when {
        prefs.bufferMs() <= 1300 -> 25_000
        prefs.bufferMs() <= 2400 -> 50_000
        else -> 95_000
    }

    private fun bufferPlay(): Int = when {
        prefs.bufferMs() <= 1300 -> 800
        prefs.bufferMs() <= 2400 -> 1500
        else -> 3000
    }

    private fun bufferRebuffer(): Int = when {
        prefs.bufferMs() <= 1300 -> 1200
        prefs.bufferMs() <= 2400 -> 2500
        else -> 5000
    }

    // ------------------------------------------------------------- loading

    fun refreshProfiles() {
        profiles = prefs.profiles()
        activeProfile = prefs.activeProfile()
    }

    fun refreshChannels(force: Boolean = true) {
        if (activeProfile == null) {
            loadingChannels = false
            loadError = null
            return
        }
        startLoad(force = force, autoPlay = false, onDone = null)
    }

    fun loadActive(force: Boolean = false) {
        startLoad(force = force, autoPlay = false, onDone = null)
    }

    private fun startLoad(
        force: Boolean,
        autoPlay: Boolean,
        onDone: ((SourceData?, Boolean, String?) -> Unit)?
    ) {
        val token = ++loadToken
        loadingChannels = true
        loadError = null
        launchWhenRepoReady(token, force, autoPlay, onDone)
    }

    private fun launchWhenRepoReady(
        token: Int,
        force: Boolean,
        autoPlay: Boolean,
        onDone: ((SourceData?, Boolean, String?) -> Unit)?
    ) {
        if (released) return
        if (repo.isLoadingChannels) {
            handler.postDelayed({
                if (token == loadToken) launchWhenRepoReady(token, force, autoPlay, onDone)
            }, 300L)
            return
        }
        repo.loadActive(force) { data, cached, error ->
            if (token != loadToken || released) return@loadActive
            applyLoadResult(data, cached, error, autoPlay, onDone)
        }
    }

    private fun applyLoadResult(
        data: SourceData?,
        cached: Boolean,
        error: String?,
        autoPlay: Boolean,
        onDone: ((SourceData?, Boolean, String?) -> Unit)?
    ) {
        loadingChannels = false
        if (data == null) {
            val message = translateError(error ?: "source_failed")
            if (channels.isEmpty()) loadError = message
            onDone?.invoke(null, cached, error)
            return
        }
        loadError = null
        channelsFromCache = cached
        channels = data.channels.toList()
        categories = if (data.categories.isEmpty()) repo.categories().toList() else data.categories.toList()
        refreshProfiles()
        updateFavoritesState()
        updateRecentsState()

        val profile = activeProfile ?: data.profile
        val lastKey = profile?.let { prefs.lastChannel(it.id) }.orEmpty()
        val existing = selectedChannel
        if (existing == null || channels.none { it.key() == existing.key() }) {
            selectedChannel = channels.firstOrNull { it.key() == lastKey } ?: channels.firstOrNull()
        }
        if (playingChannel != null && channels.none { it.key() == playingChannel?.key() }) {
            stopPlayback(clearSelection = false)
        }
        updateNowPlaying()

        if (autoPlay && !autoPlayAttempted && prefs.autoPlayLast() && lastKey.isNotEmpty()) {
            autoPlayAttempted = true
            val last = channels.firstOrNull { it.key() == lastKey }
            if (last != null && playingChannel == null) {
                handler.post { if (!released && playingChannel == null) playChannel(last) }
            }
        }
        onDone?.invoke(data, cached, error)
    }

    private fun updateFavoritesState() {
        val pid = activeProfile?.id ?: ""
        val keys = prefs.favoritesFor(pid)
        favoriteKeys = keys
        favorites = channels.filter { keys.contains(it.key()) }
        for (c in channels) c.favorite = keys.contains(c.key())
    }

    private fun updateRecentsState() {
        val pid = activeProfile?.id ?: ""
        val keys = prefs.recentChannels(pid)
        val byKey = channels.associateBy { it.key() }
        val list = ArrayList<Channel>()
        for (key in keys) {
            val c = byKey[key]
            if (c != null && !list.contains(c)) list.add(c)
        }
        recents = list
    }

    // ------------------------------------------------------------- navigation

    fun selectTab(tab: AppTab) {
        // The live picture belongs to the Home screen only: leaving Home stops playback instead of
        // minimising the picture into a floating player on the other tabs.
        if (this.tab != tab && (playingChannel != null || previewChannel != null || status != PlaybackStatus.IDLE)) {
            stopPlayback(clearSelection = false)
        }
        this.tab = tab
        cancelChannelInput()
        if (tab != AppTab.HOME) {
            showFullscreenChannels = false
            showFullscreenGuide = false
        }
    }

    fun openSearch() {
        selectTab(AppTab.SEARCH)
    }

    fun openAddSource(type: String = Profile.TYPE_M3U) {
        editingProfile = null
        addSourceInitialType = type
        addSourceOpen = true
    }

    fun openEditSource(profile: Profile) {
        editingProfile = profile
        addSourceInitialType = profile.type ?: Profile.TYPE_M3U
        addSourceOpen = true
    }

    fun closeAddSource() {
        if (!sourceConnecting) {
            addSourceOpen = false
            editingProfile = null
        }
    }

    /** Called on every remote-key press so the fullscreen controls can wake up and reset their timer. */
    fun noteInteraction() {
        interactionTick++
    }

    fun showToast(message: String) {
        toastMessage = message
    }

    fun consumeToast() {
        toastMessage = null
    }

    // ------------------------------------------------------------- playback

    fun aspectMode(): Int = aspectState

    fun setAspect(mode: Int) {
        prefs.setAspect(mode)
        aspectState = mode
        mpvEngine?.setAspect(mode)
        addSourceRefreshKey++
    }

    fun cycleAspect(): Int {
        val next = (aspectState + 1) % 3
        setAspect(next)
        return next
    }

    fun aspectLabel(mode: Int): String = when (mode) {
        1 -> tr("Разтягане")
        2 -> tr("Пълно екранно покритие")
        else -> tr("Побиране")
    }

    fun setPlaybackEngine(value: String) {
        prefs.setPlaybackEngine(value)
        playbackEngineState = prefs.playbackEngine()
        addSourceRefreshKey++
    }

    fun engineSettingLabel(): String = when (playbackEngineState) {
        "mpv" -> "MPV"
        "exo" -> "ExoPlayer"
        else -> tr("Автоматично")
    }

    fun activeEngineLabel(): String = if (backend == PlayerBackend.MPV) "MPV" else "ExoPlayer"

    fun canTryMpvForCurrent(): Boolean =
        backend == PlayerBackend.EXO && !mpvTriedForCurrent &&
            currentStream != null && status == PlaybackStatus.ERROR

    fun mpvViewEngine(): MpvEngine? = mpvEngine

    private fun ensureMpv(): MpvEngine {
        val existing = mpvEngine
        if (existing != null) return existing
        val engine = MpvEngine(appContext, prefs, object : MpvCallbacks {
            override fun onMpvFileLoaded() {
                if (released || backend != PlayerBackend.MPV) return
                isBuffering = false
                isPlaying = true
                mpvPaused = false
                if (status != PlaybackStatus.ERROR) status = PlaybackStatus.PLAYING
                updateNowPlaying()
            }

            override fun onMpvPauseChanged(paused: Boolean) {
                if (released || backend != PlayerBackend.MPV) return
                mpvPaused = paused
                if (status == PlaybackStatus.ERROR || status == PlaybackStatus.RESOLVING) return
                isPlaying = !paused
                status = when {
                    isBuffering -> PlaybackStatus.BUFFERING
                    paused -> PlaybackStatus.PAUSED
                    else -> PlaybackStatus.PLAYING
                }
            }

            override fun onMpvBuffering(buffering: Boolean) {
                if (released || backend != PlayerBackend.MPV) return
                isBuffering = buffering
                if (status == PlaybackStatus.ERROR || status == PlaybackStatus.RESOLVING) return
                status = when {
                    buffering -> PlaybackStatus.BUFFERING
                    mpvPaused -> PlaybackStatus.PAUSED
                    else -> PlaybackStatus.PLAYING
                }
            }

            override fun onMpvError(message: String?) {
                if (released || backend != PlayerBackend.MPV) return
                isBuffering = false
                isPlaying = false
                status = PlaybackStatus.ERROR
                playerError = message ?: tr("Потокът не можа да бъде възпроизведен с MPV.")
            }

            override fun onMpvEnded() {
                if (released || backend != PlayerBackend.MPV) return
                isBuffering = false
                isPlaying = false
                if (status != PlaybackStatus.ERROR) status = PlaybackStatus.PAUSED
            }
        })
        mpvEngine = engine
        return engine
    }

    private fun shouldFallbackToMpv(error: PlaybackException): Boolean {
        if (playbackEngineState == "exo" || mpvTriedForCurrent) return false
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> false
            else -> true
        }
    }

    fun togglePlayPause() {
        // In preview mode (embedded Home picture / channel browsing) the play button promotes the
        // live preview into normal playback.
        if (previewChannel != null) {
            promotePreview(isFullscreen)
            return
        }
        if (status == PlaybackStatus.ERROR) {
            retryPlayback()
            return
        }
        if (backend == PlayerBackend.MPV) {
            val engine = mpvEngine ?: return
            if (status == PlaybackStatus.RESOLVING) return
            engine.setPaused(!mpvPaused)
            return
        }
        if (player.playbackState == Player.STATE_IDLE) {
            selectedChannel?.let { playChannel(it, forceRestart = true, keepFullscreen = isFullscreen) }
            return
        }
        if (player.isPlaying) player.pause() else player.play()
    }

    fun toggleMute() {
        isMuted = !isMuted
        player.volume = if (isMuted) 0f else 1f
        mpvEngine?.setVolume(if (isMuted) 0 else 100)
    }

    fun toggleFullscreen() {
        if (selectedChannel != null) {
            isFullscreen = !isFullscreen
            if (!isFullscreen) {
                showFullscreenChannels = false
                showFullscreenGuide = false
                showFullscreenArchive = false
                if (archiveProgramme != null || localRecording != null) returnToLive()
            }
        }
    }

    fun exitFullscreen() {
        showFullscreenChannels = false
        showFullscreenGuide = false
        showFullscreenArchive = false
        cancelChannelInput()
        if (archiveProgramme != null || localRecording != null) {
            // Leaving the big screen from an archive / local recording returns to the live channel.
            isFullscreen = false
            returnToLive()
            return
        }
        isFullscreen = false
    }

    fun retryPlayback() {
        selectedChannel?.let { playChannel(it, forceRestart = true, keepFullscreen = isFullscreen) }
    }

    /** Manual "play with MPV" action shown on the ExoPlayer error card. */
    fun retryWithMpv() {
        val info = currentStream
        if (info != null && !released) {
            mpvTriedForCurrent = true
            startMpv(info)
        } else {
            retryPlayback()
        }
    }

    // ------------------------------------------------------------- Netflix-style live preview while browsing

    /**
     * Starts a live preview of [channel] (picture + sound) while the viewer browses the interface.
     * The normal playback state is reused, so opening the channel later is instant and keeps playing.
     */
    fun startPreview(channel: Channel?) {
        if (channel == null || channels.isEmpty() || released) return
        val activePreview = previewChannel
        if (activePreview?.key() == channel.key() &&
            (status == PlaybackStatus.RESOLVING || status == PlaybackStatus.PLAYING ||
                status == PlaybackStatus.PAUSED || status == PlaybackStatus.BUFFERING)
        ) return
        // Do not interrupt normal playback of this same channel (for example a running mini player).
        if (previewChannel == null && selectedChannel?.key() == channel.key() && playingChannel?.key() == channel.key() &&
            status != PlaybackStatus.IDLE && status != PlaybackStatus.ERROR
        ) return

        showFullscreenGuide = false
        showFullscreenArchive = false
        archiveProgramme = null
        archiveChannel = null
        localRecording = null
        previewChannel = channel
        playRequestId++
        player.stop()
        player.clearMediaItems()
        mpvEngine?.stop()
        currentStream = null
        alternatives.clear()
        alternativeIndex = 0
        selectedChannel = channel
        playingChannel = channel
        playerError = null
        status = PlaybackStatus.RESOLVING
        isBuffering = false
        isPlaying = false
        mpvPaused = false
        mpvTriedForCurrent = false
        // Preview is audible: the embedded picture plays the channel with its sound, so the viewer
        // already hears what is on while browsing / switching channels.
        isMuted = false
        player.volume = 1f
        mpvEngine?.setVolume(100)
        updateNowPlaying()
        val requestId = ++playRequestId
        repo.resolveLive(channel) { info, error ->
            if (released || requestId != playRequestId) return@resolveLive
            if (info == null) {
                status = PlaybackStatus.ERROR
                isBuffering = false
                isPlaying = false
                playerError = translateError(error ?: "no_stream")
            } else {
                currentStream = info
                if (info.alternatives != null) alternatives.addAll(info.alternatives)
                if (playbackEngineState == "mpv") {
                    mpvTriedForCurrent = true
                    startMpv(info)
                } else {
                    playExoStream(info)
                }
            }
        }
    }

    /** Turns the live preview into normal playback in the embedded Home screen or in full screen. */
    fun promotePreview(fullscreen: Boolean = false) {
        val ch = previewChannel ?: return
        previewChannel = null
        isMuted = false
        player.volume = 1f
        mpvEngine?.setVolume(100)
        selectedChannel = ch
        playingChannel = ch
        tab = AppTab.HOME
        showFullscreenChannels = false
        showFullscreenGuide = false
        isFullscreen = fullscreen
        when (status) {
            PlaybackStatus.ERROR -> playChannel(ch, forceRestart = true, keepFullscreen = fullscreen)
            PlaybackStatus.PAUSED -> {
                togglePlayPause()
                updateNowPlaying()
            }
            else -> updateNowPlaying()
        }
    }

    fun stopPreview() {
        if (previewChannel == null) return
        previewChannel = null
        isMuted = false
        stopPlayback(clearSelection = false)
    }

    /**
     * Opens [channel] on the big screen (fullscreen) with sound. Used when the viewer picks a channel
     * from a channel list / grid / guide: the embedded preview (if it was already showing the same
     * channel) is promoted without restarting the stream.
     */
    fun openChannelFullscreen(channel: Channel) {
        if (channel == null) return
        playChannel(channel, keepFullscreen = true)
        previewChannel = null
        isMuted = false
        player.volume = 1f
        mpvEngine?.setVolume(100)
        isFullscreen = true
        showFullscreenChannels = false
    }

    fun playChannel(channel: Channel, forceRestart: Boolean = false, keepFullscreen: Boolean = false) {
        if (channel == null) return
        if (previewChannel != null) {
            previewChannel = null
            isMuted = false
            player.volume = 1f
            mpvEngine?.setVolume(100)
        }
        selectedChannel = channel
        tab = AppTab.HOME
        showFullscreenChannels = false
        showFullscreenGuide = false
        showFullscreenArchive = false
        archiveProgramme = null
        archiveChannel = null
        localRecording = null
        if (!keepFullscreen) {
            isFullscreen = false
            cancelChannelInput()
        }
        val same = playingChannel?.key() == channel.key() && !forceRestart
        if (same && status != PlaybackStatus.ERROR && status != PlaybackStatus.IDLE) {
            if (backend == PlayerBackend.MPV) {
                if (mpvPaused) mpvEngine?.setPaused(false)
            } else if (!player.isPlaying) {
                player.play()
            }
            updateNowPlaying()
            return
        }
        playingChannel = channel
        playerError = null
        status = PlaybackStatus.RESOLVING
        isBuffering = false
        isPlaying = false
        mpvPaused = false
        mpvTriedForCurrent = false
        alternatives.clear()
        alternativeIndex = 0
        currentStream = null
        val pid = activeProfile?.id
        if (pid != null) prefs.setLastChannel(pid, channel.key())
        if (pid != null) prefs.pushRecentChannel(pid, channel.key())
        updateRecentsState()
        updateNowPlaying()
        val requestId = ++playRequestId
        repo.resolveLive(channel) { info, error ->
            if (released || requestId != playRequestId) return@resolveLive
            if (info == null) {
                status = PlaybackStatus.ERROR
                isBuffering = false
                isPlaying = false
                playerError = translateError(error ?: "no_stream")
            } else {
                currentStream = info
                if (info.alternatives != null) alternatives.addAll(info.alternatives)
                if (playbackEngineState == "mpv") {
                    mpvTriedForCurrent = true
                    startMpv(info)
                } else {
                    playExoStream(info)
                }
            }
        }
    }

    private fun looksUltraHd(channel: Channel?): Boolean {
        val c = channel ?: return false
        val text = ((c.name ?: "") + " " + (c.group ?: "") + " " + (c.url ?: "")).lowercase(Locale.ROOT)
        if (text.contains("4k") || text.contains("4к") || text.contains("uhd") || text.contains("2160") || text.contains("hdr")) return true
        return false
    }

    /** Starts ExoPlayer for the current stream. */
    private fun playExoStream(info: StreamInfo) {
        if (info.url.isNullOrBlank()) {
            status = PlaybackStatus.ERROR
            playerError = tr("Каналът няма валиден адрес за възпроизвеждане.")
            return
        }
        backend = PlayerBackend.EXO
        resetVideoWatchdog()
        // 4K/UHD in automatic mode: offer ExoPlayer only hardware video decoders. A failed hardware
        // decoder then surfaces as an error and switches to MPV instead of silently playing audio
        // over a black picture from an unusably slow software 4K decoder.
        val uhd = looksUltraHd(playingChannel ?: selectedChannel)
        TvRenderersFactory.uhdHardwareOnly = playbackEngineState != "exo" && uhd
        if (uhd) Log.i(TAG, "4K/UHD channel detected (${playingChannel?.name ?: selectedChannel?.name}); hardware-only video decoders for ExoPlayer")
        mpvEngine?.stop()
        dataSourceFactory.setDefaultRequestProperties(info.headers)
        val builder = MediaItem.Builder().setUri(info.url)
            .setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setTargetOffsetMs(prefs.bufferMs().toLong())
                    .build()
            )
        val item = builder.build()
        playerError = null
        isBuffering = true
        status = PlaybackStatus.RESOLVING
        try {
            player.volume = if (isMuted) 0f else 1f
            if (info.url.lowercase(Locale.US).startsWith("rtsp://")) {
                player.setMediaSource(RtspMediaSource.Factory().createMediaSource(item))
            } else {
                player.setMediaItem(item)
            }
            player.prepare()
            player.playWhenReady = true
        } catch (e: Exception) {
            status = PlaybackStatus.ERROR
            isBuffering = false
            playerError = tr("Потокът не можа да бъде стартиран.")
        }
    }

    /** Starts (or hands the stream to) the libmpv / FFmpeg fallback engine. */
    private fun startMpv(info: StreamInfo) {
        if (info.url.isNullOrBlank()) {
            status = PlaybackStatus.ERROR
            playerError = tr("Каналът няма валиден адрес за възпроизвеждане.")
            return
        }
        resetVideoWatchdog()
        backend = PlayerBackend.MPV
        player.stop()
        player.clearMediaItems()
        playerError = null
        status = PlaybackStatus.RESOLVING
        isBuffering = true
        isPlaying = false
        mpvPaused = false
        currentStream = info
        val engine = ensureMpv()
        engine.setVolume(if (isMuted) 0 else 100)
        engine.setAspect(aspectState)
        engine.load(info)
    }

    fun prevNextChannel(direction: Int) {
        val current = selectedChannel ?: return
        if (channels.isEmpty()) return
        val list = channelsForCategory(selectedCategoryId).ifEmpty { channels }
        val idx = list.indexOfFirst { it.key() == current.key() }
        val nextChannel = if (idx < 0) list.first() else list[(idx + direction + list.size) % list.size]
        if (previewChannel != null) {
            // While previewing, zapping switches the embedded preview to the next channel.
            startPreview(nextChannel)
        } else {
            playChannel(nextChannel, keepFullscreen = isFullscreen)
        }
    }

    fun stopPlayback(clearSelection: Boolean = true) {
        playRequestId++
        resetVideoWatchdog()
        player.stop()
        player.clearMediaItems()
        mpvEngine?.stop()
        showFullscreenChannels = false
        showFullscreenGuide = false
        showFullscreenArchive = false
        archiveProgramme = null
        archiveChannel = null
        localRecording = null
        cancelChannelInput()
        previewChannel = null
        currentStream = null
        alternatives.clear()
        alternativeIndex = 0
        status = PlaybackStatus.IDLE
        isBuffering = false
        isPlaying = false
        mpvPaused = false
        playerError = null
        playingChannel = null
        if (clearSelection) {
            nowProgramme = null
            nextProgramme = null
        }
    }

    // ------------------------------------------------------------- TV remote: fullscreen list + numeric zapping

    fun openFullscreenChannels() {
        if (selectedChannel == null) return
        fullscreenCategoryId = Category.ALL
        showFullscreenGuide = false
        showFullscreenArchive = false
        showFullscreenChannels = true
    }

    fun closeFullscreenChannels() {
        showFullscreenChannels = false
    }

    fun toggleFullscreenChannels() {
        if (showFullscreenChannels) closeFullscreenChannels() else openFullscreenChannels()
    }

    /** Opens the TV guide grid on top of the fullscreen player (loads the EPG on first use). */
    fun openFullscreenGuide() {
        if (selectedChannel == null && channels.isEmpty()) return
        ensureGuideLoaded()
        showFullscreenChannels = false
        showFullscreenArchive = false
        showFullscreenGuide = true
    }

    fun closeFullscreenGuide() {
        showFullscreenGuide = false
    }

    fun toggleFullscreenGuide() {
        if (showFullscreenGuide) closeFullscreenGuide() else openFullscreenGuide()
    }

    // ------------------------------------------------------------- archive / catch-up media player

    /** True when the server offers a TV archive / catch-up for this channel. */
    fun channelHasArchive(channel: Channel?): Boolean {
        val c = channel ?: return false
        val profile = activeProfile ?: return false
        return when {
            profile.isStalker() -> c.archiveHours > 0
            profile.isXtream() -> c.archiveHours > 0
            profile.isM3u() -> !c.catchupSource.isNullOrBlank() && (c.catchupDays > 0 || c.archiveHours > 0)
            else -> false
        }
    }

    /** True when this specific (already finished) programme is still available in the server archive. */
    fun canPlayArchive(channel: Channel?, programme: Programme?): Boolean {
        if (channel == null || programme == null) return false
        return repo.archivePlayable(channel, programme)
    }

    /** Finished programmes of [channel] still kept by the server archive, newest first. */
    fun archiveProgrammes(channel: Channel?, limit: Int = 80): List<Programme> {
        guideTick
        val ch = channel ?: return emptyList()
        val feed = repo.epg() ?: return emptyList()
        val offset = activeProfile?.epgOffsetMinutes ?: 0
        val out = ArrayList<Programme>()
        try {
            for (p in feed.programmesFor(ch, offset)) {
                if (repo.archivePlayable(ch, p)) out.add(p)
            }
        } catch (_: Exception) {
        }
        out.sortByDescending { it.start }
        return if (out.size > limit) out.subList(0, limit) else out
    }

    fun openFullscreenArchive() {
        val ch = archiveChannel ?: selectedChannel ?: return
        if (!channelHasArchive(ch)) return
        ensureGuideLoaded()
        showFullscreenChannels = false
        showFullscreenGuide = false
        showFullscreenArchive = true
    }

    fun closeFullscreenArchive() {
        showFullscreenArchive = false
    }

    /**
     * Starts a recording from the server archive (catch-up) for [programme] of [channel] on the big
     * screen. The stream is resolved by the provider client (M3U catchup template / Xtream timeshift
     * / Stalker tv_archive) and played like a normal VOD file: pause and ±10 s seeking work.
     */
    fun playArchive(channel: Channel, programme: Programme) {
        if (released) return
        playRequestId++
        resetVideoWatchdog()
        previewChannel = null
        localRecording = null
        selectedChannel = channel
        playingChannel = channel
        archiveChannel = channel
        archiveProgramme = programme
        tab = AppTab.HOME
        showFullscreenChannels = false
        showFullscreenGuide = false
        showFullscreenArchive = false
        isFullscreen = true
        cancelChannelInput()
        player.stop()
        player.clearMediaItems()
        mpvEngine?.stop()
        currentStream = null
        alternatives.clear()
        alternativeIndex = 0
        playerError = null
        status = PlaybackStatus.RESOLVING
        isBuffering = false
        isPlaying = false
        mpvPaused = false
        mpvTriedForCurrent = false
        isMuted = false
        player.volume = 1f
        mpvEngine?.setVolume(100)
        updateNowPlaying()
        val requestId = ++playRequestId
        repo.resolveArchive(channel, programme) { info, error ->
            if (released || requestId != playRequestId) return@resolveArchive
            if (info == null) {
                status = PlaybackStatus.ERROR
                isBuffering = false
                isPlaying = false
                playerError = translateError(error ?: "no_stream")
            } else {
                currentStream = info
                if (info.alternatives != null) alternatives.addAll(info.alternatives)
                if (playbackEngineState == "mpv") {
                    mpvTriedForCurrent = true
                    startMpv(info)
                } else {
                    playExoStream(info)
                }
            }
        }
    }

    /** True while an archive recording or a local DVR recording is played in the player. */
    fun isMediaPlayback(): Boolean = archiveProgramme != null || localRecording != null

    /** Leaves the archive / local recording and returns to the live broadcast of the channel. */
    fun returnToLive() {
        val ch = archiveChannel ?: selectedChannel ?: return
        archiveProgramme = null
        archiveChannel = null
        localRecording = null
        showFullscreenArchive = false
        playChannel(ch, forceRestart = true, keepFullscreen = isFullscreen)
    }

    /** Jumps [deltaMs] forward/back inside the archive or local recording (negative = back in time). */
    fun seekArchiveBy(deltaMs: Long) {
        if (!isMediaPlayback() || backend != PlayerBackend.EXO) return
        val dur = player.duration
        var target = (player.currentPosition + deltaMs).coerceAtLeast(0L)
        if (dur > 0L) target = target.coerceAtMost(dur)
        player.seekTo(target)
        noteInteraction()
    }

    fun archivePositionMs(): Long {
        if (!isMediaPlayback() || backend != PlayerBackend.EXO) return 0L
        return player.currentPosition.coerceAtLeast(0L)
    }

    fun archiveDurationMs(): Long {
        if (!isMediaPlayback() || backend != PlayerBackend.EXO) return 0L
        val d = player.duration
        return if (d > 0L) d else 0L
    }

    // ------------------------------------------------------------- DVR: record the current broadcast

    private fun ensureRecorder(): RecordingManager {
        val existing = recorder
        if (existing != null) return existing
        val created = RecordingManager(appContext, Net.get(appContext).client(prefs.insecureTls()))
        recorder = created
        return created
    }

    /** Starts or stops recording of the current live channel. */
    fun toggleRecording() {
        if (isRecording) stopRecording() else startRecording()
    }

    fun startRecording() {
        if (released || isRecording) return
        val info = currentStream
        if (info == null || info.url.isNullOrBlank()) {
            showToast(tr("Няма активен поток за запис."))
            return
        }
        val name = playingChannel?.safeName() ?: selectedChannel?.safeName() ?: "channel"
        val rec = ensureRecorder()
        val started = rec.start(info.url, info.headers, name, object : RecordingManager.Listener {
            override fun onRecordingStarted(file: File) {
                isRecording = true
                recordingStartedAt = System.currentTimeMillis()
                recordingElapsedSec = 0
                recordingChannelName = name
                handler.removeCallbacks(recordingTicker)
                handler.postDelayed(recordingTicker, 1000L)
                showToast(tr("Записът започна…"))
            }

            override fun onRecordingStopped(file: File?, error: String?) {
                isRecording = false
                recordingElapsedSec = 0
                recordingChannelName = null
                handler.removeCallbacks(recordingTicker)
                recordingsVersion++
                if (file != null) {
                    val mb = (file.length() / (1024L * 1024L)).coerceAtLeast(1L)
                    showToast(trf("Записът е запазен: {0} ({1} MB)", file.name, mb))
                } else {
                    showToast(error ?: tr("Записът не успя."))
                }
            }
        })
        if (!started) showToast(tr("Записът не можа да стартира."))
    }

    fun stopRecording() {
        if (!isRecording) return
        recorder?.stop()
    }

    /** Local DVR recordings (newest first). Reads [recordingsVersion] so callers recompose. */
    fun recordings(): List<File> {
        recordingsVersion
        return recorder?.recordings().orEmpty()
    }

    fun deleteRecording(file: File) {
        runCatching { file.delete() }
        recordingsVersion++
        if (localRecording?.absolutePath == file.absolutePath) localRecording = null
        showToast(tr("Записът е изтрит"))
    }

    /** Plays a locally recorded file (DVR .ts) in the fullscreen player. */
    fun playRecording(file: File) {
        if (released) return
        if (!file.exists()) {
            showToast(tr("Файлът не е намерен."))
            return
        }
        playRequestId++
        resetVideoWatchdog()
        previewChannel = null
        archiveProgramme = null
        archiveChannel = null
        showFullscreenChannels = false
        showFullscreenGuide = false
        showFullscreenArchive = false
        isFullscreen = true
        cancelChannelInput()
        player.stop()
        player.clearMediaItems()
        mpvEngine?.stop()
        currentStream = null
        alternatives.clear()
        alternativeIndex = 0
        backend = PlayerBackend.EXO
        playerError = null
        status = PlaybackStatus.RESOLVING
        isBuffering = true
        isPlaying = false
        mpvTriedForCurrent = false
        isMuted = false
        player.volume = 1f
        localRecording = file
        try {
            val item = MediaItem.Builder()
                .setUri(android.net.Uri.fromFile(file))
                .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle(file.nameWithoutExtension).build())
                .build()
            player.setMediaItem(item)
            player.prepare()
            player.playWhenReady = true
        } catch (_: Throwable) {
            status = PlaybackStatus.ERROR
            isBuffering = false
            playerError = tr("Записът не може да бъде пуснат.")
        }
    }

    fun handleChannelDigit(digit: Char) {
        if (channels.isEmpty()) return
        val current = channelInput
        if (current.length >= 5) return
        channelInput = current + digit
        handler.removeCallbacks(channelInputCommit)
        handler.postDelayed(channelInputCommit, 1700L)
    }

    fun handleChannelBackspace() {
        if (channelInput.isEmpty()) return
        channelInput = channelInput.dropLast(1)
        handler.removeCallbacks(channelInputCommit)
        if (channelInput.isNotEmpty()) handler.postDelayed(channelInputCommit, 1700L)
    }

    fun cancelChannelInput() {
        handler.removeCallbacks(channelInputCommit)
        channelInput = ""
    }

    fun commitChannelInputNow() {
        commitChannelInput()
    }

    private fun commitChannelInput() {
        handler.removeCallbacks(channelInputCommit)
        val raw = channelInput
        channelInput = ""
        if (raw.isEmpty()) return
        val number = raw.toIntOrNull() ?: return
        val found = findChannelByNumber(number)
        if (found != null) {
            playChannel(found, keepFullscreen = isFullscreen)
        } else {
            showToast(trf("Канал {0} не е намерен", number))
        }
    }

    fun findChannelByNumber(number: Int): Channel? {
        if (number <= 0 || channels.isEmpty()) return null
        channels.firstOrNull { c -> c.number?.trim()?.toIntOrNull() == number }?.let { return it }
        // Fallback for providers that do not send channel numbers: use list position.
        val index = number - 1
        return if (index in channels.indices) channels[index] else null
    }

    private fun updateNowPlaying() {
        guideTick++
        val ch = selectedChannel ?: playingChannel ?: return
        try {
            nowProgramme = repo.now(ch)
            nextProgramme = repo.next(ch)
        } catch (_: Exception) {
        }
    }

    /** Current programme title for a channel card, without touching Compose state. */
    fun nowTitleFor(channel: Channel): String? {
        guideTick // read so guide updates recompose callers
        return try {
            repo.now(channel)?.title
        } catch (_: Exception) {
            null
        }
    }

    // ------------------------------------------------------------- EPG TV guide

    fun openSettingsData() {
        settingsStartAtData = true
        showFullscreenChannels = false
        showFullscreenGuide = false
        showFullscreenArchive = false
        isFullscreen = false
        if (tab != AppTab.SETTINGS && (playingChannel != null || previewChannel != null || status != PlaybackStatus.IDLE)) {
            stopPlayback(clearSelection = false)
        }
        tab = AppTab.SETTINGS
    }

    fun consumeSettingsStart(): Boolean {
        val value = settingsStartAtData
        settingsStartAtData = false
        return value
    }

    /** Loads the active source's XMLTV guide the first time the TV guide tab is opened. */
    fun ensureGuideLoaded() {
        if (activeProfile == null) return
        if (repo.epg() == null && !epgLoading) refreshEpg()
    }

    fun hasLoadedGuide(): Boolean = repo.epg() != null

    /**
     * Channels for the TV guide: follows the channel list / category the viewer currently has
     * selected (for example „4K“, „HD“, favourites), falling back to all channels when empty.
     */
    fun guideChannels(): List<Channel> {
        return when (val cat = selectedCategoryId) {
            Category.ALL -> channels
            Category.FAVOURITES -> favorites.ifEmpty { channels }
            else -> channels.filter { it.groupKey() == cat }.ifEmpty { channels }
        }
    }

    fun guideProgrammes(channel: Channel?, dayStart: Long, dayEnd: Long): List<Programme> {
        guideTick // observe guide refreshes
        val ch = channel ?: return emptyList()
        val feed = repo.epg() ?: return emptyList()
        val offset = activeProfile?.epgOffsetMinutes ?: 0
        return try {
            feed.programmesFor(ch, offset).filter { it.end > dayStart && it.start < dayEnd }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ------------------------------------------------------------- favourites / categories

    fun isFavorite(channel: Channel?): Boolean {
        if (channel == null) return false
        return favoriteKeys.contains(channel.key())
    }

    fun toggleFavorite(channel: Channel): Boolean {
        val added = repo.toggleFavorite(channel)
        updateFavoritesState()
        showToast(if (added) tr("Добавено в любими") else tr("Премахнато от любими"))
        return added
    }

    fun channelsForCategory(categoryId: String): List<Channel> {
        return when (categoryId) {
            Category.ALL -> channels
            Category.FAVOURITES -> favorites
            else -> channels.filter { it.groupKey() == categoryId }
        }
    }

    fun searchChannels(query: String): List<Channel> {
        val q = query.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) return emptyList()
        return channels.filter { c ->
            c.safeName().lowercase(Locale.getDefault()).contains(q) ||
                (c.group ?: "").lowercase(Locale.getDefault()).contains(q) ||
                (c.number ?: "").lowercase(Locale.getDefault()).contains(q)
        }
    }

    // ------------------------------------------------------------- sources

    /** Large or device-picked M3U lists live in filesDir/playlists instead of SharedPreferences. */
    private fun persistPlaylist(profile: Profile) {
        if (!profile.isM3u) {
            profile.localPlaylist = ""
            profile.localPlaylistName = ""
            return
        }
        val text = profile.playlistText.orEmpty()
        val fromFile = !profile.localPlaylistName.isNullOrBlank() || text.length > 65_536
        if (text.isNotEmpty() && fromFile) {
            val dir = File(appContext.filesDir, "playlists")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, profile.id + ".m3u")
            file.writeText(text, Charsets.UTF_8)
            profile.localPlaylist = "playlists/${profile.id}.m3u"
            if (profile.localPlaylistName.isNullOrBlank()) profile.localPlaylistName = "playlist.m3u"
            profile.playlistText = ""
        } else {
            profile.localPlaylist = ""
            profile.localPlaylistName = ""
        }
    }

    /** Reads a stored local M3U back into the editor (used when editing a file-based source). */
    fun readLocalPlaylist(profile: Profile): String {
        val rel = profile.localPlaylist.orEmpty()
        if (rel.isBlank()) return ""
        return try {
            val file = File(rel).takeIf { it.isAbsolute } ?: File(appContext.filesDir, rel)
            if (file.exists() && file.length() <= 34L * 1024L * 1024L) file.readText(Charsets.UTF_8) else ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun deleteLocalPlaylist(profile: Profile) {
        val rel = profile.localPlaylist.orEmpty()
        if (rel.isBlank()) return
        try {
            val file = File(rel).takeIf { it.isAbsolute } ?: File(appContext.filesDir, rel)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }

    fun connectProfile(profile: Profile, makeActive: Boolean, onResult: (Boolean, String?) -> Unit) {
        if (sourceConnecting) return
        persistPlaylist(profile)
        prefs.upsertProfile(profile)
        refreshProfiles()
        if (!makeActive) {
            onResult(true, null)
            return
        }
        sourceConnecting = true
        prefs.setActiveProfile(profile.id)
        activeProfile = prefs.activeProfile()
        repo.reset()
        repo.clearCache(profile)
        stopPlayback(clearSelection = true)
        selectedChannel = null
        channels = emptyList()
        categories = emptyList()
        favorites = emptyList()
        favoriteKeys = emptySet()
        recents = emptyList()
        selectedCategoryId = Category.ALL
        loadError = null
        channelsFromCache = false
        loadingChannels = true
        autoPlayAttempted = false
        startLoad(force = true, autoPlay = false) { data, _, error ->
            sourceConnecting = false
            refreshProfiles()
            if (data != null) {
                onResult(true, null)
            } else {
                onResult(false, translateError(error ?: "source_failed"))
            }
        }
    }

    fun useProfile(profile: Profile) {
        if (activeProfile?.id == profile.id && channels.isNotEmpty()) {
            tab = AppTab.HOME
            return
        }
        prefs.setActiveProfile(profile.id)
        activeProfile = prefs.activeProfile()
        repo.reset()
        stopPlayback(clearSelection = true)
        selectedChannel = null
        channels = emptyList()
        categories = emptyList()
        favorites = emptyList()
        favoriteKeys = emptySet()
        recents = emptyList()
        selectedCategoryId = Category.ALL
        loadError = null
        channelsFromCache = false
        autoPlayAttempted = false
        tab = AppTab.HOME
        startLoad(force = false, autoPlay = true, onDone = null)
    }

    fun deleteProfile(profile: Profile) {
        val wasActive = activeProfile?.id == profile.id
        deleteLocalPlaylist(profile)
        prefs.deleteProfile(profile.id)
        repo.clearCache(profile)
        refreshProfiles()
        if (wasActive) {
            repo.reset()
            stopPlayback(clearSelection = true)
            selectedChannel = null
            channels = emptyList()
            categories = emptyList()
            favorites = emptyList()
            favoriteKeys = emptySet()
            recents = emptyList()
            loadError = null
            channelsFromCache = false
            autoPlayAttempted = false
            val next = activeProfile
            if (next != null) {
                startLoad(force = false, autoPlay = true, onDone = null)
            } else {
                loadingChannels = false
            }
        }
    }

    fun deleteCurrentSource() {
        val p = activeProfile ?: return
        deleteProfile(p)
    }

    // ------------------------------------------------------------- settings

    fun setBufferMs(value: Int) {
        prefs.setBufferMs(value)
        bufferMsState = value
    }

    fun setAutoPlayLast(value: Boolean) {
        prefs.setAutoPlayLast(value)
        autoPlayLastState = value
    }

    fun setShowNumbers(value: Boolean) {
        prefs.setShowNumbers(value)
        showNumbersState = value
    }

    fun clearRecents() {
        activeProfile?.let { prefs.clearRecentChannels(it.id) }
        recents = emptyList()
        showToast(tr("Историята е изчистена"))
    }

    /** Saves the guide URL used by M3U / MAG sources that do not define their own EPG link. */
    fun setDefaultEpg(url: String) {
        val clean = url.trim()
        prefs.setDefaultEpg(clean)
        defaultEpgState = clean
        epgStatus = null
        epgError = null
    }

    /** Downloads and parses the active source's EPG guide (per-source URL, Xtream XMLTV or the default URL). */
    fun refreshEpg() {
        if (epgLoading) return
        val profile = activeProfile
        if (profile == null) {
            epgError = tr("Няма активен източник. Първо добавете източник.")
            epgStatus = null
            return
        }
        epgLoading = true
        epgError = null
        epgStatus = null
        repo.loadEpgForced { feed, error ->
            epgLoading = false
            if (feed != null) {
                val channelsWithGuide = feed.programmes.size
                val programmes = feed.programmes.values.sumOf { it.size }
                epgStatus = trf("EPG гидът е зареден: {0} предавания за {1} канала.", programmes, channelsWithGuide)
                epgError = null
                updateNowPlaying()
            } else {
                epgStatus = null
                epgError = if (error == "no_epg_url") {
                    tr("Няма зададен EPG URL. Въведете адрес по-долу или в настройките на източника.")
                } else {
                    translateError(error ?: "epg_failed")
                }
            }
        }
    }

    /** Text shown next to the EPG field based on the active source's effective guide. */
    fun activeEpgHint(): String {
        val profile = activeProfile ?: return tr("Няма активен източник")
        return when {
            !profile.epgUrl.isNullOrBlank() -> tr("Активният източник използва собствен EPG URL.")
            profile.isXtream() -> tr("Xtream източникът използва EPG от своя сървър (xmltv.php).")
            !defaultEpgState.isBlank() -> tr("Активният източник използва EPG гйда по подразбиране.")
            else -> tr("Няма зададен EPG URL за активния източник.")
        }
    }

    fun clearAllCaches() {
        repo.clearAllCaches()
        showToast(tr("Кешът е изчистен"))
        if (activeProfile != null) startLoad(force = true, autoPlay = false, onDone = null)
    }

    fun appVersion(): String = BuildConfig.VERSION_NAME

    // ------------------------------------------------------------- error messages

    fun translateError(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return tr("Възникна неочаквана грешка.")
        val lower = value.lowercase(Locale.US)
        return when {
            lower == "no_profile" -> tr("Няма избран източник.")
            lower == "epg_file_missing" -> tr("EPG файлът не е намерен. Изберете го отново от устройството.")
            lower == "epg_empty" || lower == "epg_too_large" -> tr("EPG файлът е празен или твърде голям.")
            lower == "no_channels" || lower == "empty_playlist" || lower == "no_playlist" ->
                tr("Не са намерени канали в този източник.")
            lower == "handshake_failed" || lower == "portal_error" || lower == "html_reply" ->
                tr("Порталът отхвърли връзката. Проверете адреса и MAC адреса.")
            lower == "profile_rejected" -> tr("Порталът отказа профила. MAC адресът не е разрешен.")
            lower == "invalid_url" -> tr("Адресът не е валиден. Използвайте http:// или https://.")
            lower == "account_inactive" -> tr("Акаунтът е неактивен или е изтекъл.")
            lower == "invalid_reply" || lower == "invalid_json" || lower == "empty_body" ->
                tr("Сървърът върна невалиден отговор. Проверете адреса.")
            lower.startsWith("http 401") || lower.startsWith("http 403") ->
                tr("Достъпът е отказан. Проверете потребителското име и паролата.")
            lower.startsWith("http 404") -> tr("Адресът не е намерен (HTTP 404).")
            lower.startsWith("http 5") -> tr("Сървърът е временно недостъпен. Опитайте отново.")
            lower.startsWith("http ") -> trf("Сървърът върна грешка ({0}).", value)
            lower == "playlist_too_large" -> tr("Плейлистът е твърде голям.")
            lower == "playlist_gzip_failed" -> tr("Плейлистът е повреден (gzip).")
            lower == "no_stream" -> tr("Каналът няма достъпен поток в момента.")
            lower == "unsupported_stream" -> tr("Форматът на потока не се поддържа.")
            lower == "no_endpoint" -> tr("Не е намерен работещ адрес на портала.")
            lower == "source_failed" -> tr("Източникът не можа да бъде зареден.")
            lower.contains("timeout") || lower.contains("timed out") -> tr("Сървърът не отговаря навреме. Опитайте отново.")
            lower.contains("failed to connect") || lower.contains("unknownhost") || lower.contains("unable to resolve") || lower.contains("connectexception") ->
                tr("Няма връзка със сървъра. Проверете интернет и адреса.")
            lower.contains("ssl") || lower.contains("certificate") -> tr("Проблем със SSL сертификата на сървъра.")
            else -> trf("Грешка: {0}", value)
        }
    }

    fun translatePlaybackError(error: PlaybackException): String {
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                tr("Няма връзка с потока. Проверете интернет връзката.")
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                tr("Сървърът отказа потока. Възможно е връзката да е изтекла.")
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                tr("Потокът не е намерен (404).")
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ->
                tr("Потокът използва неподдържан аудио или видео формат.")
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                tr("Потокът е повреден или с неподдържан формат.")
            else -> tr("Потокът не можа да се възпроизведе. Опитайте отново.")
        }
    }

    fun release() {
        released = true
        playRequestId++
        loadToken++
        cancelChannelInput()
        handler.removeCallbacksAndMessages(null)
        repo.removeListener(repoListener)
        try {
            recorder?.stop()
        } catch (_: Throwable) {
        }
        try {
            mpvEngine?.release()
        } catch (_: Throwable) {
        }
        mpvEngine = null
        try {
            player.release()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "TVPlayerBG"
    }
}
