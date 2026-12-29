package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.tr
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvplayerbg.app.AppController
import com.tvplayerbg.app.model.Channel
import com.tvplayerbg.app.model.Programme
import com.tvplayerbg.app.util.TimeUtil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HOURS_IN_DAY = 24
private const val DAY_MS = 86_400_000L

/**
 * TiviMate-style multi-channel TV guide for TV / wide screens:
 * a fixed channel column on the left, a 24-hour timeline on the right with programme blocks,
 * a red "now" line, a horizontal day ruler and remote-control navigation:
 *   ▲/▼ — channel, ◀/▶ — programme, OK — watch channel (inline hero, not fullscreen).
 * A detail strip at the bottom always describes the currently highlighted programme.
 */
@Composable
fun GuideGrid(
    controller: AppController,
    channels: List<Channel>,
    dayStart: Long,
    dayEnd: Long,
    isToday: Boolean,
    now: Long,
    canPreviousDay: Boolean = false,
    canNextDay: Boolean = false,
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    /** Channel that should be focused / scrolled into view first (usually the one being watched). */
    initialChannelKey: String? = null,
    modifier: Modifier = Modifier
) {
    if (channels.isEmpty()) return
    val density = LocalDensity.current
    val compact = LocalConfiguration.current.screenWidthDp < 700
    val hourWidth = if (compact) 132.dp else 152.dp
    val hourWidthPx = with(density) { hourWidth.toPx() }
    val channelColWidth = if (compact) 108.dp else 240.dp
    val channelColWidthPx = with(density) { channelColWidth.toPx() }
    val pxPerMinute = hourWidthPx / 60f
    val dpPerMinute = hourWidth.value / 60f
    val totalWidth = hourWidth * HOURS_IN_DAY
    val rowHeight = if (compact) 64.dp else 78.dp
    val rulerHeight = if (compact) 32.dp else 38.dp

    // Start at the channel the viewer is currently watching / has selected in the list, so the
    // guide opens right on it with the neighbouring channels around it.
    val initialChannelIndex = remember(channels, initialChannelKey) {
        channels.indexOfFirst { it.key() == initialChannelKey }.let { if (it < 0) 0 else it }
    }
    val currentChannelKey = controller.selectedChannel?.key()

    val hScroll = rememberScrollState()
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (initialChannelIndex - 1).coerceAtLeast(0))
    val scope = rememberCoroutineScope()
    val gridFocus = remember { FocusRequester() }

    var gridHasFocus by remember { mutableStateOf(false) }
    var focusedChannelIdx by remember(channels, initialChannelKey) { mutableIntStateOf(initialChannelIndex) }
    var focusedProgIdx by remember { mutableIntStateOf(0) }
    var focusedTime by remember { mutableLongStateOf(if (isToday) now else dayStart + 19L * 3_600_000L) }
    val nowOffsetPx: Float? = if (isToday) {
        ((now - dayStart).coerceIn(0L, DAY_MS) / 60_000f) * pxPerMinute
    } else {
        null
    }

    fun programmesOf(channel: Channel?): List<Programme> = controller.guideProgrammes(channel, dayStart, dayEnd)

    fun ensureRowVisible(index: Int) {
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) return
        val first = visible.first().index
        val last = visible.last().index
        if (index < first) {
            scope.launch { listState.animateScrollToItem(index) }
        } else if (index > last) {
            scope.launch { listState.animateScrollToItem((index - 3).coerceAtLeast(0)) }
        }
    }

    // Called inside BoxWithConstraints below through this closure holder.
    var ensureTimeVisible: (Long, Long?) -> Unit = { _, _ -> }

    fun selectProgramme(channelIdx: Int, progIdx: Int, preserveTime: Boolean) {
        val ch = channels.getOrNull(channelIdx) ?: return
        val list = programmesOf(ch)
        focusedChannelIdx = channelIdx
        if (list.isEmpty()) {
            focusedProgIdx = 0
            ensureRowVisible(channelIdx)
            return
        }
        val idx = if (preserveTime) {
            val current = list.indexOfFirst { it.start <= focusedTime && it.end > focusedTime }
            if (current >= 0) current else {
                val next = list.indexOfFirst { it.start >= focusedTime }
                if (next >= 0) next else list.lastIndex
            }
        } else {
            progIdx.coerceIn(0, list.lastIndex)
        }
        focusedProgIdx = idx
        val p = list[idx]
        focusedTime = p.start
        ensureRowVisible(channelIdx)
        ensureTimeVisible(p.start, p.end)
    }

    fun moveChannel(delta: Int) {
        val next = (focusedChannelIdx + delta).coerceIn(0, channels.lastIndex)
        if (next == focusedChannelIdx) return
        selectProgramme(next, 0, preserveTime = true)
    }

    fun moveProgramme(delta: Int) {
        val list = programmesOf(channels.getOrNull(focusedChannelIdx))
        if (list.isEmpty()) return
        val next = (focusedProgIdx + delta).coerceIn(0, list.lastIndex)
        if (next == focusedProgIdx) return
        focusedProgIdx = next
        val p = list[next]
        focusedTime = p.start
        ensureTimeVisible(p.start, p.end)
    }

    // Initial focus + initial time window for the selected day (on the current channel).
    LaunchedEffect(dayStart, channels.size, initialChannelKey) {
        if (initialChannelKey != null) {
            val idx = channels.indexOfFirst { it.key() == initialChannelKey }
            if (idx >= 0) focusedChannelIdx = idx
        }
        focusedChannelIdx = focusedChannelIdx.coerceIn(0, channels.lastIndex)
        val initialTime = if (isToday) now else dayStart + 19L * 3_600_000L
        focusedTime = initialTime
        val list = programmesOf(channels[focusedChannelIdx])
        var idx = list.indexOfFirst { it.start <= initialTime && it.end > initialTime }
        if (idx < 0) idx = list.indexOfFirst { it.start >= initialTime }
        if (idx < 0) idx = 0
        focusedProgIdx = idx
        val targetTime = list.getOrNull(idx)?.start ?: initialTime
        val targetMinute = ((targetTime - dayStart).coerceAtLeast(0L) / 60_000f) - 40f
        delay(70)
        hScroll.scrollTo((targetMinute.coerceAtLeast(0f) * pxPerMinute).toInt())
    }

    LaunchedEffect(Unit) {
        delay(280)
        runCatching { gridFocus.requestFocus() }
    }

    // Detail programme for the highlight strip.
    val focusedChannel = channels.getOrNull(focusedChannelIdx) ?: channels.first()
    val focusedProgrammes = remember(focusedChannel.key(), dayStart, controller.guideTick, controller.hasLoadedGuide()) {
        controller.guideProgrammes(focusedChannel, dayStart, dayEnd)
    }
    val focusedProgramme = focusedProgrammes.getOrNull(focusedProgIdx)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(gridFocus)
            .onFocusChanged { gridHasFocus = it.isFocused }
            .onPreviewKeyEvent { event ->
                handleGuideGridKey(
                    event = event,
                    channels = channels,
                    focusedChannelIdx = focusedChannelIdx,
                    focusedProgIdx = focusedProgIdx,
                    canPreviousDay = canPreviousDay,
                    canNextDay = canNextDay,
                    onUp = { moveChannel(-1) },
                    onDown = { moveChannel(1) },
                    onLeft = { moveProgramme(-1) },
                    onRight = { moveProgramme(1) },
                    onPlay = {
                        val ch = channels.getOrNull(focusedChannelIdx)
                        val p = focusedProgrammes.getOrNull(focusedProgIdx)
                        when {
                            // A finished programme still kept in the server archive plays as a recording.
                            ch != null && p != null && controller.canPlayArchive(ch, p) -> controller.playArchive(ch, p)
                            ch != null -> controller.openChannelFullscreen(ch)
                        }
                    },
                    onPreviousDay = onPreviousDay,
                    onNextDay = onNextDay
                )
            }
            .focusable()
    ) {
        val viewportPx = (constraints.maxWidth - channelColWidthPx).coerceAtLeast(1f).toInt()
        ensureTimeVisible = { start, end ->
            val startPx = (((start - dayStart).coerceAtLeast(0L) / 60_000f) * pxPerMinute).toInt()
            val endPx = ((((end ?: (start + 30 * 60_000L)) - dayStart).coerceAtLeast(0L) / 60_000f) * pxPerMinute).toInt()
            val margin = (hourWidthPx * 0.30f).toInt()
            val current = hScroll.value
            val target = when {
                startPx < current + margin -> (startPx - margin).coerceAtLeast(0)
                endPx > current + viewportPx - margin -> (endPx - viewportPx + margin).coerceAtLeast(0)
                else -> null
            }
            if (target != null && target != current) {
                scope.launch { hScroll.animateScrollTo(target) }
            }
        }

        Column(Modifier.fillMaxSize()) {
            // ------------------------------------------------------------ time ruler
            Row(Modifier.fillMaxWidth().height(rulerHeight).background(Color(0xFF0B0B10))) {
                Box(
                    modifier = Modifier.width(channelColWidth).fillMaxHeight().padding(start = if (compact) 6.dp else 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        if (compact) tr("КАНАЛ") else tr("КАНАЛ / ЧАС"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = if (compact) 0.8.sp else 1.2.sp, fontSize = if (compact) 9.sp else 10.sp),
                        color = Palette.TextSecondary,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(Palette.Stroke)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clipToBounds()
                        .background(Color(0xFF0B0B10))
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                scope.launch { hScroll.scrollBy(-dragAmount) }
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .width(totalWidth)
                            .fillMaxHeight()
                            .graphicsLayer { translationX = -hScroll.value.toFloat() }
                    ) {
                        for (hour in 0 until HOURS_IN_DAY) {
                            Row(
                                modifier = Modifier
                                    .offset(x = hourWidth * hour)
                                    .width(hourWidth)
                                    .fillMaxHeight()
                                    .padding(start = if (compact) 6.dp else 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = String.format(java.util.Locale.US, "%02d:00", hour),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 10.5.sp else 12.5.sp),
                                    color = if (hour % 3 == 0) Color.White else Palette.TextSecondary
                                )
                            }
                            Box(
                                Modifier
                                    .offset(x = hourWidth * hour)
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(Color.White.copy(alpha = 0.06f))
                            )
                            Box(
                                Modifier
                                    .offset(x = hourWidth * hour + hourWidth / 2)
                                    .width(1.dp)
                                    .height(8.dp)
                                    .align(Alignment.BottomStart)
                                    .background(Color.White.copy(alpha = 0.10f))
                            )
                        }
                        if (nowOffsetPx != null) {
                            Box(
                                Modifier
                                    .offset { IntOffset(nowOffsetPx.toInt(), 0) }
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(Palette.Live)
                            )
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Stroke))

            // ------------------------------------------------------------ channel rows + timeline
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            scope.launch { hScroll.scrollBy(-dragAmount) }
                        }
                    }
            ) {
                itemsIndexed(channels, key = { _, ch -> "guide-grid-${ch.key()}" }) { index, ch ->
                    GuideGridRow(
                        controller = controller,
                        channel = ch,
                        index = index,
                        dayStart = dayStart,
                        dayEnd = dayEnd,
                        isToday = isToday,
                        now = now,
                        hScrollValue = { hScroll.value },
                        hourWidth = hourWidth,
                        rowHeight = rowHeight,
                        channelColWidth = channelColWidth,
                        compact = compact,
                        totalWidth = totalWidth,
                        nowOffsetPx = nowOffsetPx,
                        dpPerMinute = dpPerMinute,
                        focusedProgrammeIndex = if (gridHasFocus && index == focusedChannelIdx) focusedProgIdx else -1,
                        isCurrentChannel = currentChannelKey != null && ch.key() == currentChannelKey,
                        onProgrammeClick = { progIdx, programme ->
                            focusedChannelIdx = index
                            focusedProgIdx = progIdx
                            focusedTime = programme.start
                            if (controller.canPlayArchive(ch, programme)) controller.playArchive(ch, programme)
                            else controller.openChannelFullscreen(ch)
                        }
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF15151E)))
                }
            }

            // ------------------------------------------------------------ programme detail strip
            GuideDetailStrip(
                controller = controller,
                channel = focusedChannel,
                programme = focusedProgramme,
                compact = compact
            )
        }
    }
}

/** D-pad handling for the guide grid. Returns false for keys that should move focus out of the grid. */
private fun handleGuideGridKey(
    event: KeyEvent,
    channels: List<Channel>,
    focusedChannelIdx: Int,
    focusedProgIdx: Int,
    canPreviousDay: Boolean,
    canNextDay: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onPlay: () -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.nativeKeyEvent.keyCode) {
        AndroidKeyEvent.KEYCODE_CHANNEL_UP,
        AndroidKeyEvent.KEYCODE_PAGE_UP -> {
            if (canNextDay) onNextDay()
            true
        }
        AndroidKeyEvent.KEYCODE_CHANNEL_DOWN,
        AndroidKeyEvent.KEYCODE_PAGE_DOWN -> {
            if (canPreviousDay) onPreviousDay()
            true
        }
        AndroidKeyEvent.KEYCODE_DPAD_UP -> {
            if (focusedChannelIdx <= 0) false else {
                onUp()
                true
            }
        }
        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
            if (focusedChannelIdx >= channels.lastIndex) true else {
                onDown()
                true
            }
        }
        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
            if (focusedProgIdx <= 0) false else {
                onLeft()
                true
            }
        }
        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
            onRight()
            true
        }
        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
        AndroidKeyEvent.KEYCODE_ENTER,
        AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
            onPlay()
            true
        }
        else -> false
    }
}

@Composable
private fun GuideGridRow(
    controller: AppController,
    channel: Channel,
    index: Int,
    dayStart: Long,
    dayEnd: Long,
    isToday: Boolean,
    now: Long,
    hScrollValue: () -> Int,
    hourWidth: androidx.compose.ui.unit.Dp,
    rowHeight: androidx.compose.ui.unit.Dp,
    channelColWidth: androidx.compose.ui.unit.Dp,
    compact: Boolean,
    totalWidth: androidx.compose.ui.unit.Dp,
    nowOffsetPx: Float?,
    dpPerMinute: Float,
    focusedProgrammeIndex: Int,
    isCurrentChannel: Boolean,
    onProgrammeClick: (Int, Programme) -> Unit
) {
    val programmes = remember(channel.key(), dayStart, dayEnd, controller.guideTick, controller.hasLoadedGuide()) {
        controller.guideProgrammes(channel, dayStart, dayEnd)
    }
    val accent = channelAccent(channel.group, channel.key())
    val showNumbers = controller.prefs.showNumbers() && !compact

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .background(if (index % 2 == 0) Color(0xFF08080D) else Color(0xFF0A0A10))
    ) {
        // Fixed channel cell. The channel that is currently selected / being watched keeps a
        // permanent white outline so it is easy to find while moving through the guide.
        Box(
            modifier = Modifier
                .width(channelColWidth)
                .fillMaxHeight()
                .background(if (isCurrentChannel) Color(0xFF141A2E) else Color(0xFF0D0D14))
        ) {
            if (isCurrentChannel) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .border(2.dp, Color.White, RoundedCornerShape(if (compact) 8.dp else 10.dp))
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 5.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showNumbers) {
                    Text(
                        text = channel.number?.takeIf { it.isNotBlank() } ?: "–",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 11.5.sp),
                        color = if (isCurrentChannel) Color.White else Palette.TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.width(26.dp)
                    )
                }
                ChannelBadge(channel, size = if (compact) 32.dp else 42.dp, radius = if (compact) 9.dp else 11.dp)
                Spacer(Modifier.width(if (compact) 5.dp else 8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        channel.safeName(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 11.sp else 13.5.sp, lineHeight = if (compact) 14.sp else 18.sp),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!compact) {
                        Text(
                            channel.group?.takeIf { it.isNotBlank() } ?: tr("Канал"),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = if (isCurrentChannel) Color.White.copy(alpha = 0.78f) else Palette.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(Palette.Stroke))
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
            Box(
                modifier = Modifier
                    .width(totalWidth)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = -hScrollValue().toFloat() }
            ) {
                // Vertical hour grid lines.
                for (hour in 1..HOURS_IN_DAY) {
                    Box(
                        Modifier
                            .offset(x = hourWidth * hour)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.045f))
                    )
                }
                if (programmes.isEmpty()) {
                    Text(
                        tr("Няма програма за този канал"),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = Palette.TextTertiary,
                        modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)
                    )
                }
                programmes.forEachIndexed { progIdx, programme ->
                    val startMin = (programme.start - dayStart).coerceIn(0L, DAY_MS) / 60_000f
                    val endMin = (programme.end - dayStart).coerceIn(0L, DAY_MS) / 60_000f
                    val widthMin = (endMin - startMin).coerceAtLeast(12f)
                    val isNow = isToday && programme.liveAt(now)
                    val isPast = programme.end <= now
                    GuideProgrammeBlock(
                        programme = programme,
                        isNow = isNow,
                        isPast = isPast,
                        accent = accent,
                        compact = compact,
                        showFocus = focusedProgrammeIndex == progIdx,
                        modifier = Modifier
                            .offset(x = (startMin * dpPerMinute).dp)
                            .width((widthMin * dpPerMinute).dp)
                            .fillMaxHeight()
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        onClick = { onProgrammeClick(progIdx, programme) }
                    )
                }
                if (nowOffsetPx != null) {
                    Box(
                        Modifier
                            .offset { IntOffset(nowOffsetPx.toInt(), 0) }
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(Palette.Live.copy(alpha = 0.9f))
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideProgrammeBlock(
    programme: Programme,
    isNow: Boolean,
    isPast: Boolean,
    accent: Color,
    compact: Boolean,
    showFocus: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (compact) 7.dp else 9.dp)
    val background: Brush = when {
        isNow -> Brush.linearGradient(listOf(Palette.Cyan.copy(alpha = 0.34f), Palette.Blue.copy(alpha = 0.30f), Palette.SurfaceHigh))
        isPast -> Brush.linearGradient(listOf(Color(0xFF131319), Color(0xFF0F0F15)))
        else -> Brush.linearGradient(listOf(accent.copy(alpha = 0.22f), Palette.SurfaceHigh, Color(0xFF121219)))
    }
    val borderColor = when {
        showFocus -> Color.White
        isNow -> Palette.Cyan.copy(alpha = 0.85f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(if (showFocus) 2.dp else 1.dp, borderColor, shape)
            .pointerInput(programme.start, programme.end) {
                detectTapGestures { onClick() }
            }
            .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = if (compact) 4.dp else 6.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${TimeUtil.clock(programme.start)} – ${TimeUtil.clock(programme.end)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = if (compact) 9.sp else 10.5.sp),
                    color = if (isNow) Color.White else Palette.TextSecondary,
                    maxLines = 1
                )
                if (isNow) {
                    Box(Modifier.size(if (compact) 4.dp else 5.dp).background(Palette.Live, CircleShape))
                    if (!compact) {
                        Text(
                            tr("СЕГА"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 8.5.sp, letterSpacing = 0.5.sp),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = programme.title?.takeIf { it.isNotBlank() } ?: tr("Без заглавие"),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (compact) 11.sp else 13.5.sp,
                    lineHeight = if (compact) 13.5.sp else 17.sp
                ),
                color = if (isPast) Palette.TextSecondary else Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GuideDetailStrip(
    controller: AppController,
    channel: Channel?,
    programme: Programme?,
    compact: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 72.dp else 66.dp)
            .background(Color(0xFF0A0A10))
            .padding(horizontal = if (compact) 16.dp else 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (channel != null && programme != null) {
            val accent = channelAccent(channel.group, channel.key())
            Box(Modifier.width(4.dp).height(if (compact) 32.dp else 38.dp).background(accent, RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = programme.title?.takeIf { it.isNotBlank() } ?: tr("Без заглавие"),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 13.sp else 15.sp),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!compact && programme.liveAt(System.currentTimeMillis())) LiveBadge(text = tr("СЕГА"), compact = true)
                }
                Text(
                    text = if (compact) {
                        "${TimeUtil.clock(programme.start)} – ${TimeUtil.clock(programme.end)}  •  ${channel.safeName()}"
                    } else {
                        "${TimeUtil.clock(programme.start)} – ${TimeUtil.clock(programme.end)}  •  ${channel.safeName()}  •  ${channel.group?.takeIf { it.isNotBlank() } ?: tr("Канал")}"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 10.5.sp else 12.sp),
                    color = Palette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!compact && !programme.description.isNullOrBlank()) {
                Spacer(Modifier.width(20.dp))
                Text(
                    text = programme.description!!,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                    color = Palette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(360.dp)
                )
            }
            Spacer(Modifier.width(if (compact) 8.dp else 16.dp))
            val canArchive = controller.canPlayArchive(channel, programme)
            PrimaryPill(
                text = if (canArchive) tr("Гледай запис") else tr("Гледай"),
                icon = if (canArchive) Icons.Rounded.History else Icons.Rounded.PlayArrow,
                onClick = { if (canArchive) controller.playArchive(channel, programme) else controller.openChannelFullscreen(channel) },
                height = if (compact) 36.dp else 40.dp
            )
        } else {
            if (!compact) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(
                if (compact) {
                    tr("▲▼ канал  •  ◀▶ предаване  •  OK гледай")
                } else {
                    tr("Дистанционно: ▲▼ канал  •  ◀▶ предаване  •  OK гледай  •  CH+/CH− ден  •  ◀ от първото предаване – меню")
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 11.sp else 12.sp),
                color = Palette.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
