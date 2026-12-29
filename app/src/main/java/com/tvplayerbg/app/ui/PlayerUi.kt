package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.trf
import com.tvplayerbg.app.util.tr
import android.content.Context
import android.view.LayoutInflater
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.tvplayerbg.app.AppController
import com.tvplayerbg.app.PlaybackStatus
import com.tvplayerbg.app.PlayerBackend
import com.tvplayerbg.app.R
import com.tvplayerbg.app.player.MpvEngine
import com.tvplayerbg.app.model.Channel
import com.tvplayerbg.app.model.Programme
import com.tvplayerbg.app.util.TimeUtil
import kotlinx.coroutines.delay

fun resizeModeFor(aspect: Int): Int = when (aspect) {
    1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
}

/**
 * Media3 video surface backed by a TextureView so Compose overlays, clipping and
 * the glowing Arc-style chrome render correctly on top of live video.
 */
@Composable
fun PlayerSurface(
    player: ExoPlayer,
    resizeMode: Int,
    modifier: Modifier = Modifier,
    useSurfaceView: Boolean = false
) {
    // TextureView works for rounded/clipped inline previews, but 4K/HDR hardware decoding on
    // Android TV boxes is only reliable on a real SurfaceView (direct hardware composition).
    key(useSurfaceView) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                val layout = if (useSurfaceView) R.layout.view_player_surface else R.layout.view_player
                val view = LayoutInflater.from(ctx).inflate(layout, null) as PlayerView
                view.useController = false
                view.player = player
                view.resizeMode = resizeMode
                view.keepScreenOn = true
                view
            },
            update = { view ->
                if (view.player !== player) view.player = player
                view.resizeMode = resizeMode
                view.keepScreenOn = true
            },
            onRelease = { view ->
                view.keepScreenOn = false
                view.player = null
            }
        )
    }
}

/**
 * SurfaceView fed by the shared libmpv core. It attaches/detaches only the Android surface, so the
 * stream keeps running while the picture moves between inline hero, fullscreen and mini player.
 */
class MpvVideoView(context: Context, private val engine: MpvEngine) : SurfaceView(context), SurfaceHolder.Callback {
    init {
        setBackgroundColor(android.graphics.Color.BLACK)
        keepScreenOn = true
        holder.addCallback(this)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        engine.attachSurface(holder.surface)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        engine.setSurfaceSize(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        engine.detachSurface(holder.surface)
    }

    fun releaseView() {
        keepScreenOn = false
        runCatching { holder.removeCallback(this) }
        runCatching { engine.detachSurface(holder.surface) }
    }
}

/**
 * Chooses the video surface for the active playback backend: ExoPlayer on a TextureView or libmpv
 * on a SurfaceView. Both support Compose overlays on top.
 */
@Composable
fun PlayerVideoView(
    controller: AppController,
    resizeMode: Int,
    modifier: Modifier = Modifier,
    useSurfaceView: Boolean = false
) {
    if (controller.backend == PlayerBackend.MPV) {
        val engine = controller.mpvViewEngine()
        if (engine != null) {
            AndroidView(
                modifier = modifier,
                factory = { ctx -> MpvVideoView(ctx, engine) },
                onRelease = { view -> view.releaseView() }
            )
        } else {
            Box(modifier.background(Color.Black))
        }
    } else {
        PlayerSurface(
            player = controller.player,
            resizeMode = resizeMode,
            modifier = modifier,
            useSurfaceView = useSurfaceView
        )
    }
}

/** Group-aware abstract hero backdrop used whenever no live video is painted. */
@Composable
fun HeroBackdrop(
    channel: Channel?,
    modifier: Modifier = Modifier,
    showLogoCard: Boolean = true,
    dim: Float = 0f
) {
    val palette = paletteForGroup(channel?.group, channel?.key().orEmpty())
    val accent = channelAccent(channel?.group, channel?.key().orEmpty())
    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(brush = Brush.linearGradient(listOf(palette[0], palette[1], palette[2], Palette.Bg), start = Offset(0f, 0f), end = Offset(w, h)))
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.46f), Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.22f),
                    radius = w * 0.52f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Palette.Cyan.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(w * 0.10f, h * 0.05f),
                    radius = w * 0.45f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Palette.Violet.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(w * 0.42f, h * 0.72f),
                    radius = w * 0.46f
                )
            )
            // Soft sweeping light ribbons.
            for (i in 0..5) {
                val y = h * (0.08f + i * 0.11f)
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.07f), accent.copy(alpha = 0.16f), Color.Transparent)
                    ),
                    start = Offset(w * 0.22f, y + h * 0.10f),
                    end = Offset(w * 1.04f, y - h * 0.08f),
                    strokeWidth = 1.4f + i * 0.3f
                )
            }
            // Subtle dot grid near the logo side.
            val step = 44f
            var gx = w * 0.58f
            while (gx < w) {
                var gy = h * 0.06f
                while (gy < h * 0.78f) {
                    drawCircle(Color.White.copy(alpha = 0.055f), radius = 1.15f, center = Offset(gx, gy))
                    gy += step
                }
                gx += step
            }
        }
        // Left-to-right vignette for title legibility, plus bottom fade into the app background.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color(0xD9050508),
                        0.34f to Color(0x8C050508),
                        0.68f to Color(0x1A050508),
                        1f to Color(0x4D050508)
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x66050508),
                        0.28f to Color.Transparent,
                        0.62f to Color(0x59050508),
                        1f to Palette.Bg
                    )
                )
        )
        if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))

        if (showLogoCard && channel != null) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val cardW = (maxWidth * 0.26f).coerceIn(180.dp, 360.dp)
                val cardH = (cardW * 0.66f).coerceAtMost(maxHeight * 0.48f)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 44.dp, bottom = 70.dp)
                        .width(cardW)
                        .height(cardH)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color.White.copy(alpha = 0.075f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                ) {
                    ChannelLogo(
                        channel = channel,
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        radius = 20.dp,
                        padding = 22.dp,
                        background = Color.White.copy(alpha = 0.08f),
                        initialsSize = (cardW.value * 0.23f).sp
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroControlButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    primary: Boolean = false,
    tint: Color = Color.White
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                when {
                    primary -> Color.White
                    focused -> Color(0xFF2A2A36)
                    else -> Color(0xB308080C)
                }
            )
            .border(
                if (focused) 2.5.dp else 1.dp,
                if (focused) Palette.Cyan else if (primary) Color.White else Color.White.copy(alpha = 0.18f),
                CircleShape
            )
            .focusClickable(onClick = onClick) { focused = it },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (primary && focused) Color(0xFF08080C) else if (focused) Color.White else if (primary) Color(0xFF08080C) else tint,
            modifier = Modifier.size(if (primary) size * 0.50f else size * 0.48f)
        )
    }
}

/** Fullscreen-only glass pill used for the channel list / TV guide / archive / live shortcuts. */
@Composable
private fun OverlayPill(text: String, icon: ImageVector, onClick: () -> Unit, accent: Color = Palette.Cyan) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(if (focused) Color(0xFF2A2A36) else Color(0xB308080C))
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) accent else Color.White.copy(alpha = 0.18f),
                RoundedCornerShape(50)
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (focused) accent else Color.White, modifier = Modifier.size(18.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
            color = Color.White,
            maxLines = 1
        )
    }
}

/** Fullscreen-only pill that opens the channel list without leaving the player. */
@Composable
private fun ChannelListPill(onClick: () -> Unit) = OverlayPill(tr("Канали"), Icons.Rounded.FormatListBulleted, onClick)

/** Fullscreen-only pill that opens the TV guide (what is on across all channels). */
@Composable
private fun GuidePill(onClick: () -> Unit) = OverlayPill(tr("ТВ гид"), Icons.Rounded.CalendarMonth, onClick)

/** Fullscreen-only pill that opens the server archive (catch-up recordings) of the channel. */
@Composable
private fun ArchivePill(onClick: () -> Unit) = OverlayPill(tr("Архив"), Icons.Rounded.History, onClick, Palette.Amber)

/** Fullscreen-only pill shown while playing a recording: back to the live broadcast. */
@Composable
private fun LivePill(onClick: () -> Unit) = OverlayPill(tr("На живо"), Icons.Rounded.LiveTv, onClick, Palette.Green)

/** Fullscreen-only pill that starts / stops recording (DVR) of the current live channel. */
@Composable
private fun RecordPill(recording: Boolean, onClick: () -> Unit) =
    OverlayPill(
        if (recording) tr("Спри записа") else tr("Запис"),
        if (recording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
        onClick,
        Palette.Live
    )

private fun timeRange(p: Programme?): String {
    if (p == null) return ""
    return "${TimeUtil.clock(p.start)} – ${TimeUtil.clock(p.end)}"
}

/** Media-player clock: mm:ss (or h:mm:ss for recordings longer than an hour). */
private fun clockMs(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    return if (h > 0L) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s) else String.format(java.util.Locale.US, "%02d:%02d", m, s)
}

/** Loading / error / paused overlays drawn on top of (or instead of) the inline video. */
@Composable
fun HeroPlaybackOverlay(
    controller: AppController,
    channel: Channel,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    primaryControlRequester: FocusRequester? = null
) {
    val status = controller.status
    // Archive / catch-up or local DVR recording playback state (media bar with progress + seek).
    val archive = controller.archiveProgramme
    val localRec = controller.localRecording
    val media = archive != null || localRec != null
    val recording = controller.isRecording
    var archivePos by remember { mutableStateOf(0L) }
    var archiveDur by remember { mutableStateOf(0L) }
    LaunchedEffect(archive, localRec, status, controller.backend) {
        if (media) {
            while (true) {
                archivePos = controller.archivePositionMs()
                archiveDur = controller.archiveDurationMs()
                delay(500L)
            }
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        // Scrims for overlay chrome.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xB3050508),
                        0.24f to Color.Transparent,
                        0.62f to Color.Transparent,
                        1f to Color(0xE6050508)
                    )
                )
        )

        // Top-left identity + top-right quick actions.
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = if (compact) 16.dp else 28.dp, vertical = if (compact) 12.dp else 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelBadge(channel, size = if (compact) 40.dp else 46.dp, radius = 13.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        channel.safeName(),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 21.sp),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (media) {
                        Tag(if (archive != null) tr("АРХИВ") else tr("ЗАПИС"), color = Palette.Amber)
                    } else {
                        LiveBadge(compact = true)
                        if (controller.previewChannel != null) {
                            Tag(tr("ПРЕГЛЕД"), color = Palette.Amber)
                        }
                    }
                    if (recording) {
                        Tag(trf("● ЗАПИС {0}", clockMs(controller.recordingElapsedSec * 1000L)), color = Palette.Live)
                    }
                    if (!compact) {
                        Tag(
                            controller.activeEngineLabel(),
                            color = if (controller.backend == PlayerBackend.MPV) Palette.Cyan else Palette.TextSecondary
                        )
                    }
                }
                Text(
                    text = if (media) {
                        listOfNotNull(
                            channel.group?.takeIf { it.isNotBlank() },
                            if (archive != null) tr("Запис от архива") else tr("Запис от устройството")
                        ).joinToString("  •  ")
                    } else {
                        listOfNotNull(
                            channel.group?.takeIf { it.isNotBlank() },
                            controller.nowProgramme?.title?.takeIf { it.isNotBlank() }
                        ).joinToString("  •  ").ifBlank { tr("IPTV на живо") }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = Color.White.copy(alpha = 0.74f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (compact && controller.isFullscreen) {
                    CircleIconButton(
                        icon = Icons.Rounded.CalendarMonth,
                        contentDescription = tr("ТВ гид"),
                        onClick = { controller.openFullscreenGuide() },
                        size = 40.dp,
                        iconSize = 19.dp
                    )
                    if (!media && controller.channelHasArchive(channel)) {
                        CircleIconButton(
                            icon = Icons.Rounded.History,
                            contentDescription = tr("Архив"),
                            onClick = { controller.openFullscreenArchive() },
                            size = 40.dp,
                            iconSize = 19.dp
                        )
                    }
                    if (!media) {
                        CircleIconButton(
                            icon = if (recording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                            contentDescription = if (recording) tr("Спри записа") else tr("Запис"),
                            onClick = { controller.toggleRecording() },
                            size = 40.dp,
                            iconSize = 19.dp,
                            tint = if (recording) Palette.Live else Color.White
                        )
                    }
                }
                CircleIconButton(
                    icon = if (controller.isFavorite(channel)) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = tr("Любим"),
                    onClick = { controller.toggleFavorite(channel) },
                    size = if (compact) 40.dp else 44.dp,
                    iconSize = if (compact) 19.dp else 22.dp,
                    tint = if (controller.isFavorite(channel)) Palette.Pink else Color.White
                )
                CircleIconButton(
                    icon = if (controller.isFullscreen && controller.previewChannel == null) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = if (controller.isFullscreen && controller.previewChannel == null) tr("Изход от цял екран") else tr("Цял екран"),
                    onClick = {
                        if (controller.previewChannel != null) controller.promotePreview(true) else controller.toggleFullscreen()
                    },
                    size = if (compact) 40.dp else 44.dp,
                    iconSize = if (compact) 19.dp else 22.dp
                )
            }
        }

        // Center state overlays.
        when {
            status == PlaybackStatus.RESOLVING -> {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)), contentAlignment = Alignment.Center) {
                    PlaybackSpinner(label = tr("Свързване с потока…"))
                }
            }
            status == PlaybackStatus.BUFFERING && controller.isBuffering -> {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)), contentAlignment = Alignment.Center) {
                    PlaybackSpinner(label = tr("Зареждане…"))
                }
            }
            status == PlaybackStatus.ERROR -> {
                Box(Modifier.fillMaxSize().background(Color(0xD9050508)), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier.width(520.dp).padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.size(62.dp).background(Palette.Live.copy(alpha = 0.12f), CircleShape).border(1.dp, Palette.Live.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(tr("Каналът не можа да стартира"), style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            controller.playerError ?: tr("Възникна грешка при свързване с потока."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (controller.canTryMpvForCurrent()) {
                                PrimaryPill(text = tr("Пусни с MPV"), icon = Icons.Rounded.PlayArrow, onClick = { controller.retryWithMpv() }, height = 44.dp)
                                if (!compact) {
                                    GhostPill(text = tr("Опитай отново"), icon = Icons.Rounded.Refresh, onClick = { controller.retryPlayback() }, height = 44.dp)
                                }
                            } else {
                                PrimaryPill(text = tr("Опитай отново"), icon = Icons.Rounded.Refresh, onClick = { controller.retryPlayback() }, height = 44.dp)
                            }
                            if (compact) {
                                GhostPill(text = tr("Друг канал"), icon = Icons.Rounded.FormatListBulleted, onClick = { controller.selectTab(com.tvplayerbg.app.AppTab.CHANNELS) }, height = 44.dp)
                            }
                        }
                    }
                }
            }
            status == PlaybackStatus.PAUSED -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    HeroControlButton(
                        icon = Icons.Rounded.PlayArrow,
                        description = tr("Продължи"),
                        onClick = { controller.togglePlayPause() },
                        size = 76.dp,
                        primary = true
                    )
                }
            }
        }

        // Bottom programme / archive + transport controls (hidden behind the full-screen error panel).
        if (status != PlaybackStatus.ERROR) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 16.dp else 28.dp, vertical = if (compact) 12.dp else 20.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Live: only the current programme title (no heading labels). Archive: recording title,
                // progress bar and position/duration (media player). In a narrow fullscreen live player
                // the block is hidden so the transport controls never squeeze text vertically.
                if (!(compact && controller.isFullscreen && archive == null)) {
                    Column(modifier = Modifier.weight(1f).padding(end = if (compact) 8.dp else 16.dp)) {
                        if (media) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (archive != null) (archive.title?.takeIf { it.isNotBlank() } ?: tr("Запис от архива"))
                                    else (localRec?.nameWithoutExtension ?: tr("Запис от устройството")),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 13.sp else 17.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (!compact) {
                                    Text(
                                        if (archive != null) "${timeRange(archive)}  •  ${channel.safeName()}"
                                        else trf("Запис от устройството  •  {0} MB", ((localRec?.length() ?: 0L) / (1024L * 1024L)).coerceAtLeast(1L)),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = Color.White.copy(alpha = 0.66f),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            val frac = if (archiveDur > 0L) (archivePos.toFloat() / archiveDur.toFloat()).coerceIn(0f, 1f) else 0f
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.22f))
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(frac)
                                        .fillMaxHeight()
                                        .background(Palette.Amber)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "${clockMs(archivePos)} / ${if (archiveDur > 0L) clockMs(archiveDur) else "--:--"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 10.5.sp else 11.5.sp),
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1
                                )
                                if (!compact) {
                                    Text(
                                        if (archive != null) tr("Запис от архива  •  −10 / +10 сек") else tr("Запис от устройството  •  −10 / +10 сек"),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        color = Palette.Amber,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            val now = controller.nowProgramme
                            if (now != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        now.title ?: tr("Програма"),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 13.sp else 17.sp),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (!compact) {
                                        Text(timeRange(now), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = Color.White.copy(alpha = 0.66f), maxLines = 1)
                                    }
                                }
                            } else if (controller.nextProgramme != null) {
                                Text(
                                    trf("Следва: {0}", controller.nextProgramme?.title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 13.sp else 16.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
                    if (!compact) {
                        if (controller.isFullscreen && !media) {
                            ChannelListPill(onClick = { controller.openFullscreenChannels() })
                            GuidePill(onClick = { controller.openFullscreenGuide() })
                            if (controller.channelHasArchive(channel)) {
                                ArchivePill(onClick = { controller.openFullscreenArchive() })
                            }
                            RecordPill(recording = recording, onClick = { controller.toggleRecording() })
                        }
                        if (media) {
                            LivePill(onClick = { controller.returnToLive() })
                            HeroControlButton(Icons.Rounded.Replay10, tr("Назад 10 секунди"), { controller.seekArchiveBy(-10_000L) })
                        } else {
                            HeroControlButton(Icons.Rounded.SkipPrevious, tr("Предишен канал"), { controller.prevNextChannel(-1) })
                        }
                    } else if (media) {
                        HeroControlButton(Icons.Rounded.Replay10, tr("Назад 10 секунди"), { controller.seekArchiveBy(-10_000L) }, size = 46.dp)
                    }
                    HeroControlButton(
                        icon = if (controller.previewChannel != null) Icons.Rounded.PlayArrow else if (controller.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        description = if (controller.previewChannel != null) tr("Гледай със звук") else if (controller.isPlaying) tr("Пауза") else tr("Пусни"),
                        onClick = { controller.togglePlayPause() },
                        size = if (compact) 46.dp else 54.dp,
                        primary = true,
                        modifier = if (primaryControlRequester != null) Modifier.focusRequester(primaryControlRequester) else Modifier
                    )
                    if (!compact) {
                        if (media) {
                            HeroControlButton(Icons.Rounded.Forward10, tr("Напред 10 секунди"), { controller.seekArchiveBy(10_000L) })
                        } else {
                            HeroControlButton(Icons.Rounded.SkipNext, tr("Следващ канал"), { controller.prevNextChannel(1) })
                        }
                        HeroControlButton(
                            icon = if (controller.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            description = tr("Звук"),
                            onClick = { controller.toggleMute() }
                        )
                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xB308080C))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                                .focusClick { controller.cycleAspect() }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (controller.aspectMode()) {
                                    1 -> tr("РАЗТЯГАНЕ")
                                    2 -> tr("ПЪЛНО")
                                    else -> tr("ПОБИРАНЕ")
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, fontSize = 10.sp),
                                color = Color.White
                            )
                        }
                    } else if (media) {
                        HeroControlButton(Icons.Rounded.Forward10, tr("Напред 10 секунди"), { controller.seekArchiveBy(10_000L) }, size = 46.dp)
                        HeroControlButton(Icons.Rounded.LiveTv, tr("На живо"), { controller.returnToLive() }, size = 46.dp)
                    }
                }
            }
        }
    }
}

/** Fullscreen live player with Arc-style overlay controls, an in-player channel list and TV guide. */
@Composable
fun FullscreenPlayer(controller: AppController, requestInitialFocus: Boolean = false) {
    val channel = controller.selectedChannel ?: return
    val playFocus = remember { FocusRequester() }
    val rootFocus = remember { FocusRequester() }
    // Phones in portrait get the compact overlay (small transport row, no squeezed programme text).
    val narrow = LocalConfiguration.current.screenWidthDp < 600 || LocalConfiguration.current.screenHeightDp > LocalConfiguration.current.screenWidthDp * 1.4f

    // Controls auto-hide after 15 seconds without any remote/touch interaction, leaving only the
    // picture. Any key or tap brings them back (and restarts the 15 s timer).
    var controlsVisible by remember { mutableStateOf(true) }
    var localInteraction by remember { mutableIntStateOf(0) }
    val overlayOpen = controller.showFullscreenChannels || controller.showFullscreenGuide ||
        controller.showFullscreenArchive || controller.channelInput.isNotEmpty()
    val playing = controller.status == PlaybackStatus.PLAYING ||
        (controller.status == PlaybackStatus.PAUSED && !controller.isBuffering)
    fun wake() {
        controlsVisible = true
        localInteraction++
    }

    // Any remote key (also the ones handled globally: CH+/CH−, digits, media keys) wakes the controls.
    LaunchedEffect(controller.interactionTick, channel.key()) {
        controlsVisible = true
    }
    // Inactivity timer: only while the plain player is showing and the stream is actually running.
    LaunchedEffect(controlsVisible, overlayOpen, playing, controller.interactionTick, localInteraction, channel.key()) {
        if (controlsVisible && !overlayOpen && playing) {
            delay(15_000L)
            controlsVisible = false
        }
    }
    // Focus: the play button while controls are shown, the bare player root while hidden (so OK only
    // brings the controls back instead of activating an invisible button).
    LaunchedEffect(controlsVisible, overlayOpen, channel.key()) {
        if (overlayOpen) return@LaunchedEffect
        if (!controlsVisible) {
            runCatching { rootFocus.requestFocus() }
        } else {
            delay(150)
            runCatching { playFocus.requestFocus() }
        }
    }

    BackHandler {
        when {
            controller.showFullscreenArchive -> controller.closeFullscreenArchive()
            controller.showFullscreenGuide -> controller.closeFullscreenGuide()
            controller.channelInput.isNotEmpty() -> controller.cancelChannelInput()
            controller.showFullscreenChannels -> controller.closeFullscreenChannels()
            else -> controller.exitFullscreen()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    if (!controlsVisible && !overlayOpen) {
                        wake()
                        return@onPreviewKeyEvent true
                    }
                    if (controlsVisible && !overlayOpen) localInteraction++
                }
                false
            }
            .focusable()
            .pointerInput(Unit) {
                detectTapGestures {
                    if (!controlsVisible) wake() else localInteraction++
                }
            }
    ) {
        if (controller.status == PlaybackStatus.ERROR) {
            HeroBackdrop(channel = channel, modifier = Modifier.fillMaxSize(), showLogoCard = true, dim = 0.35f)
        } else {
            PlayerVideoView(
                controller = controller,
                resizeMode = resizeModeFor(controller.aspectMode()),
                modifier = Modifier.fillMaxSize(),
                useSurfaceView = true
            )
        }
        if (controlsVisible && !controller.showFullscreenGuide && !controller.showFullscreenArchive) {
            HeroPlaybackOverlay(
                controller = controller,
                channel = channel,
                modifier = Modifier.fillMaxSize(),
                compact = narrow,
                primaryControlRequester = playFocus
            )
        }
        if (controller.showFullscreenChannels) {
            FullscreenChannelList(controller)
        }
        if (controller.showFullscreenGuide) {
            FullscreenGuideOverlay(controller)
        }
        if (controller.showFullscreenArchive) {
            FullscreenArchivePanel(controller)
        }
    }
}

/** Compact floating video card shown while browsing other tabs. */
@Composable
fun MiniPlayer(controller: AppController) {
    val channel = controller.selectedChannel ?: return
    if (controller.playingChannel == null) return
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .width(264.dp)
            .clip(shape)
            .background(Color(0xF2101016))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Palette.Stroke, shape)
            .focusClickable(onClick = { controller.selectTab(com.tvplayerbg.app.AppTab.HOME) }) { focused = it }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .background(Color.Black)
        ) {
            if (controller.status == PlaybackStatus.ERROR) {
                HeroBackdrop(channel = channel, modifier = Modifier.fillMaxSize(), showLogoCard = true, dim = 0.25f)
            } else {
                PlayerVideoView(
                    controller = controller,
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0f to Color.Transparent, 1f to Color(0xB3050508)))
            )
            if (controller.status == PlaybackStatus.RESOLVING || (controller.status == PlaybackStatus.BUFFERING && controller.isBuffering)) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(26.dp), color = Color.White, trackColor = Color.White.copy(alpha = 0.18f), strokeWidth = 2.5.dp
                    )
                }
            }
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LiveBadge(compact = true)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(0xB308080C))
                    .focusClickable(onClick = { controller.stopPlayback(clearSelection = false) })
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = tr("Спри мини плейъра"), tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(channel.safeName(), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    controller.nowProgramme?.title ?: tr("На живо"),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = Palette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .focusClickable(onClick = { controller.togglePlayPause() }),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (controller.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (controller.isPlaying) tr("Пауза") else tr("Пусни"),
                    tint = Color(0xFF08080C),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
