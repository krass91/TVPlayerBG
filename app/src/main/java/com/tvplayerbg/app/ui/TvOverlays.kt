package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.trf
import com.tvplayerbg.app.util.tr
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvplayerbg.app.AppController
import com.tvplayerbg.app.PlaybackStatus
import com.tvplayerbg.app.model.Category
import com.tvplayerbg.app.model.Channel
import com.tvplayerbg.app.model.Programme
import com.tvplayerbg.app.util.AppText
import com.tvplayerbg.app.util.TimeUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Numeric channel entry overlay for TV remotes. Digits are accumulated by the controller and
 * committed after a short pause (or immediately with OK).
 */
@Composable
fun ChannelNumberOverlay(input: String, modifier: Modifier = Modifier) {
    if (input.isEmpty()) return
    GlassPanel(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(Palette.Cyan.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                    .border(1.dp, Palette.Cyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("#", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp), color = Palette.Cyan)
            }
            Column {
                Text(
                    tr("ИЗБЕРИ КАНАЛ"),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, fontSize = 9.5.sp),
                    color = Palette.Cyan
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        input,
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, letterSpacing = 3.sp, lineHeight = 34.sp),
                        color = Color.White
                    )
                    Text(
                        tr("OK – потвърди  •  Back – отказ"),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Netflix-style live preview (with sound) shown while browsing channels (triggered by focusing a
 * channel card on TV or a remote/keyboard). "Гледай" opens it inline in the hero, "Цял екран" goes fullscreen.
 */
@Composable
fun ChannelPreviewCard(controller: AppController, compact: Boolean = false) {
    val channel = controller.previewChannel ?: return
    val cardWidth = if (compact) 310.dp else 392.dp
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .width(cardWidth)
            .clip(shape)
            .background(Color(0xF7101016))
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
        ) {
            if (controller.status == PlaybackStatus.ERROR) {
                HeroBackdrop(channel = channel, modifier = Modifier.fillMaxSize(), showLogoCard = true, dim = 0.2f)
            } else {
                PlayerVideoView(
                    controller = controller,
                    resizeMode = resizeModeFor(2),
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x99050508),
                            0.28f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1f to Color(0xE6050508)
                        )
                    )
            )
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tag(tr("ПРЕГЛЕД"), color = Palette.Cyan)
                Tag(controller.activeEngineLabel(), color = Color.White.copy(alpha = 0.72f))
            }
            CircleIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = tr("Спри прегледа"),
                onClick = { controller.stopPreview() },
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                size = 32.dp,
                iconSize = 16.dp,
                background = Color(0xB308080C),
                borderColor = Color.White.copy(alpha = 0.18f)
            )
            when {
                controller.status == PlaybackStatus.RESOLVING ||
                    (controller.status == PlaybackStatus.BUFFERING && controller.isBuffering) -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.18f),
                            strokeWidth = 2.6.dp
                        )
                    }
                }
                controller.status == PlaybackStatus.ERROR -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            tr("Няма картина"),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                            color = Color.White
                        )
                        Text(
                            controller.playerError ?: tr("Потокът не можа да се възпроизведе."),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = Palette.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 9.dp)) {
                Text(
                    channel.safeName(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    controller.nowProgramme?.title?.takeIf { it.isNotBlank() }
                        ?: (channel.group?.takeIf { it.isNotBlank() } ?: tr("На живо")),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = Color.White.copy(alpha = 0.74f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PrimaryPill(
                text = tr("Гледай"),
                icon = Icons.Rounded.PlayArrow,
                onClick = { controller.promotePreview(false) },
                height = 38.dp
            )
            GhostPill(
                text = tr("Цял екран"),
                icon = Icons.Rounded.Fullscreen,
                onClick = { controller.promotePreview(true) },
                height = 38.dp
            )
        }
    }
}

/**
 * Channel picker rendered on top of the full-screen player. Selecting a row switches the stream
 * immediately and keeps full-screen mode, so the viewer never leaves the big picture.
 */
@Composable
fun FullscreenChannelList(controller: AppController) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelWidth = (maxWidth * 0.40f).coerceIn(340.dp, 500.dp)
        val all = controller.channels
        val groups = controller.categories.filter { it.id != Category.ALL && it.id != Category.FAVOURITES }
        val selectedCat = controller.fullscreenCategoryId
        val list = remember(all, groups, selectedCat, controller.favoriteKeys) {
            when (selectedCat) {
                Category.ALL -> all
                Category.FAVOURITES -> all.filter { controller.favoriteKeys.contains(it.key()) }
                else -> all.filter { it.groupKey() == selectedCat }
            }
        }
        val currentKey = controller.selectedChannel?.key()
        val currentIndex = list.indexOfFirst { it.key() == currentKey }.let { if (it < 0) 0 else it }
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 2).coerceAtLeast(0))
        val rowRequester = remember { FocusRequester() }

        LaunchedEffect(selectedCat) {
            delay(100)
            runCatching { rowRequester.requestFocus() }
        }

        Row(Modifier.fillMaxSize()) {
            // Left side: live video stays visible; a tap closes the picker.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.16f))
                    .pointerInput(Unit) { detectTapGestures { controller.closeFullscreenChannels() } }
            )
            Column(
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight()
                    .background(Color(0xF20A0A10))
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("НА ЖИВО"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, fontSize = 10.sp),
                            color = Palette.Cyan
                        )
                        Text(
                            tr("Канали"),
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
                            color = Color.White
                        )
                        Text(
                            trf("{0} канала  •  {1}  •  {2}", all.size, controller.activeEngineLabel(), controller.activeProfile?.displayName() ?: "TVPlayerBG"),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = Palette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CircleIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = tr("Затвори списъка"),
                        onClick = { controller.closeFullscreenChannels() },
                        size = 40.dp,
                        iconSize = 19.dp,
                        background = Color(0xFF15151C),
                        borderColor = Palette.Stroke
                    )
                }
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 8.dp)) {
                    item(key = "fs-cat-all") {
                        CategoryChip(tr("Всички"), all.size, selectedCat == Category.ALL) {
                            controller.fullscreenCategoryId = Category.ALL
                        }
                    }
                    val favCount = all.count { controller.favoriteKeys.contains(it.key()) }
                    if (favCount > 0) {
                        item(key = "fs-cat-fav") {
                            CategoryChip(tr("Любими"), favCount, selectedCat == Category.FAVOURITES) {
                                controller.fullscreenCategoryId = Category.FAVOURITES
                            }
                        }
                    }
                    items(groups, key = { "fs-cat-${it.id}" }) { cat ->
                        CategoryChip(cat.name, cat.count, selectedCat == cat.id) {
                            controller.fullscreenCategoryId = cat.id
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (list.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(tr("Няма канали в тази категория."), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 10.dp)
                    ) {
                        itemsIndexed(list, key = { _, ch -> ch.key() }) { index, ch ->
                            FullscreenChannelRow(
                                channel = ch,
                                isCurrent = ch.key() == currentKey,
                                showNumber = controller.prefs.showNumbers(),
                                nowTitle = controller.nowTitleFor(ch),
                                requester = if (index == currentIndex) rowRequester else null,
                                onClick = {
                                    // Selecting a channel from the list keeps (and guarantees) fullscreen.
                                    controller.openChannelFullscreen(ch)
                                    controller.closeFullscreenChannels()
                                }
                            )
                        }
                    }
                }
                Text(
                    tr("OK – гледай  •  CH+/CH− – канал  •  0–9 – номер  •  Back – затвори"),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.2.sp),
                    color = Palette.TextTertiary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun FullscreenChannelRow(
    channel: Channel,
    isCurrent: Boolean,
    showNumber: Boolean,
    nowTitle: String?,
    requester: FocusRequester?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.02f else 1f, tween(140), label = "fsRowScale")
    val shape = RoundedCornerShape(14.dp)
    val focusModifier = if (requester != null) Modifier.focusRequester(requester) else Modifier
    val accent = channelAccent(channel.group, channel.key())

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .then(focusModifier)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(
                when {
                    focused -> Color(0xFF22222D)
                    isCurrent -> Color(0xFF11171A)
                    else -> Color(0xFF101016)
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    isCurrent -> Palette.Green.copy(alpha = 0.55f)
                    else -> Palette.StrokeSoft
                },
                shape = shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showNumber) {
            Text(
                text = channel.number?.takeIf { it.isNotBlank() } ?: "–",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                color = if (focused) Color.White else Palette.TextSecondary,
                maxLines = 1,
                modifier = Modifier.width(32.dp)
            )
        }
        ChannelBadge(channel, size = 46.dp, radius = 12.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                channel.safeName(),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                nowTitle?.takeIf { it.isNotBlank() } ?: (channel.group?.takeIf { it.isNotBlank() } ?: tr("На живо")),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = if (focused) Color.White.copy(alpha = 0.78f) else Palette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isCurrent) {
            Row(
                modifier = Modifier
                    .background(Palette.Green.copy(alpha = 0.13f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(Modifier.size(6.dp).background(Palette.Green, CircleShape))
                Text(
                    tr("В ЕФИР"),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, letterSpacing = 0.6.sp),
                    color = Palette.Green
                )
            }
        } else {
            LiveBadge(compact = true)
        }
    }
}

/**
 * TiviMate-style TV guide (multi-channel grid) shown on top of the fullscreen player. Opened from
 * the "ТВ гид" pill in fullscreen; OK on a programme switches straight to that channel and closes
 * the guide, keeping fullscreen mode. EPG is loaded on demand the first time it is opened.
 */
@Composable
fun FullscreenGuideOverlay(controller: AppController) {
    // Follow the channel list / category the viewer currently has selected and start on the
    // channel that is being watched (with its neighbouring channels around it).
    val channels = controller.guideChannels()
    val hasGuide = controller.hasLoadedGuide()
    val loading = controller.epgLoading
    val error = controller.epgError
    var dayOffset by remember { mutableStateOf(0) }
    val todayStart = remember { TimeUtil.startOfDay(System.currentTimeMillis()) }
    val dayStart = remember(dayOffset, todayStart) { TimeUtil.addDays(todayStart, dayOffset) }
    val dayEnd = dayStart + 86_400_000L
    val now = System.currentTimeMillis()
    val isToday = TimeUtil.startOfDay(dayStart) == todayStart
    val dayText = dayTitle(dayStart, todayStart)
    val compact = LocalConfiguration.current.screenWidthDp < 700
    val hp = if (compact) 14.dp else 24.dp

    Box(Modifier.fillMaxSize().background(Color(0xF7050508))) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = hp, end = hp, top = if (compact) 12.dp else 18.dp, bottom = if (compact) 10.dp else 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("ПРОГРАМА"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, fontSize = if (compact) 9.sp else 11.sp),
                        color = Palette.Cyan
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            tr("ТВ гид"),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = if (compact) 24.sp else 30.sp,
                                lineHeight = if (compact) 28.sp else 36.sp
                            ),
                            color = Color.White
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = trf("{0} канала  •  {1}", channels.size, dayText) + (if (loading) tr("  •  зареждане на EPG…") else ""),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 11.sp else 13.sp),
                            color = Palette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = if (compact) 2.dp else 4.dp)
                        )
                    }
                }
                DayNavigator(
                    dayText = dayText,
                    canGoBack = dayOffset > -7,
                    canGoForward = dayOffset < 7,
                    onPrevious = { dayOffset = (dayOffset - 1).coerceAtLeast(-7) },
                    onNext = { dayOffset = (dayOffset + 1).coerceAtMost(7) },
                    onToday = { dayOffset = 0 },
                    onEpgSettings = {
                        controller.closeFullscreenGuide()
                        controller.openSettingsData()
                    },
                    compact = compact
                )
                Spacer(Modifier.width(8.dp))
                CircleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = tr("Затвори ТВ гида"),
                    onClick = { controller.closeFullscreenGuide() },
                    size = if (compact) 38.dp else 42.dp,
                    iconSize = 20.dp,
                    background = Color(0xFF15151C),
                    borderColor = Palette.Stroke
                )
            }
            Spacer(Modifier.height(8.dp))
            when {
                !hasGuide && loading -> {
                    Column(
                        Modifier.weight(1f).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = Palette.Cyan,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(tr("Зареждане на EPG гайда…"), style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        Text(tr("Изтегляме телевизионната програма от източника."), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                    }
                }
                !hasGuide -> {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(tr("Няма зареден EPG гид"), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            error ?: tr("Добавете EPG URL към източника или в Настройки → Данни, за да виждате какво дават по всички канали."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 620.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            PrimaryPill(
                                text = if (loading) tr("Зарежда се…") else tr("Зареди EPG"),
                                icon = Icons.Rounded.Refresh,
                                onClick = { if (!loading) controller.refreshEpg() },
                                height = 44.dp
                            )
                            GhostPill(
                                text = tr("Настройки на EPG"),
                                icon = Icons.Rounded.CalendarMonth,
                                onClick = {
                                    controller.closeFullscreenGuide()
                                    controller.openSettingsData()
                                },
                                height = 44.dp
                            )
                            GhostPill(text = tr("Затвори"), icon = Icons.Rounded.Close, onClick = { controller.closeFullscreenGuide() }, height = 44.dp)
                        }
                    }
                }
                else -> {
                    GuideGrid(
                        controller = controller,
                        channels = channels,
                        dayStart = dayStart,
                        dayEnd = dayEnd,
                        isToday = isToday,
                        now = now,
                        canPreviousDay = dayOffset > -7,
                        canNextDay = dayOffset < 7,
                        onPreviousDay = { dayOffset = (dayOffset - 1).coerceAtLeast(-7) },
                        onNextDay = { dayOffset = (dayOffset + 1).coerceAtMost(7) },
                        initialChannelKey = controller.selectedChannel?.key(),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Archive / catch-up programme picker shown on top of the fullscreen player for channels whose
 * server offers a TV archive. Lists the finished programmes still kept by the server (newest
 * first); OK on a row plays that recording in the fullscreen media player.
 */
@Composable
fun FullscreenArchivePanel(controller: AppController) {
    val channel = controller.archiveChannel ?: controller.selectedChannel
    val hasGuide = controller.hasLoadedGuide()
    val loading = controller.epgLoading
    val error = controller.epgError
    val programmes = if (hasGuide && channel != null) controller.archiveProgrammes(channel) else emptyList()
    val compact = LocalConfiguration.current.screenWidthDp < 700
    val hp = if (compact) 14.dp else 24.dp
    val listState = rememberLazyListState()
    val firstFocus = remember { FocusRequester() }
    val playing = controller.archiveProgramme

    LaunchedEffect(channel?.key(), hasGuide, programmes.size) {
        if (programmes.isNotEmpty()) {
            delay(220)
            runCatching { firstFocus.requestFocus() }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xF7050508))) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = hp, end = hp, top = if (compact) 12.dp else 18.dp, bottom = if (compact) 10.dp else 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("АРХИВ"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, fontSize = if (compact) 9.sp else 11.sp),
                        color = Palette.Amber
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tr("Записи от предаванията"),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 24.sp else 30.sp,
                            lineHeight = if (compact) 28.sp else 36.sp
                        ),
                        color = Color.White
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = trf("{0}  •  {1} записа в архива", channel?.safeName() ?: tr("Канал"), programmes.size) + (if (loading) tr("  •  зареждане на EPG…") else ""),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 11.sp else 13.sp),
                        color = Palette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (playing != null) {
                    GhostPill(text = tr("На живо"), icon = Icons.Rounded.LiveTv, onClick = { controller.returnToLive() }, height = 42.dp)
                    Spacer(Modifier.width(8.dp))
                }
                CircleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = tr("Затвори архива"),
                    onClick = { controller.closeFullscreenArchive() },
                    size = if (compact) 38.dp else 42.dp,
                    iconSize = 20.dp,
                    background = Color(0xFF15151C),
                    borderColor = Palette.Stroke
                )
            }
            Spacer(Modifier.height(12.dp))
            when {
                !hasGuide && loading -> {
                    Column(
                        Modifier.weight(1f).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = Palette.Amber,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(tr("Зареждане на EPG гайда…"), style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        Text(tr("Изтегляме телевизионната програма от източника."), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                    }
                }
                !hasGuide -> {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Palette.Amber, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(tr("Няма зареден EPG гид"), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            error ?: tr("За да избирате запис от архива, трябва да е заредена телевизионната програма (EPG) на канала."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 620.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            PrimaryPill(text = if (loading) tr("Зарежда се…") else tr("Зареди EPG"), icon = Icons.Rounded.Refresh, onClick = { if (!loading) controller.refreshEpg() }, height = 44.dp)
                            GhostPill(
                                text = tr("Настройки на EPG"),
                                icon = Icons.Rounded.CalendarMonth,
                                onClick = {
                                    controller.closeFullscreenArchive()
                                    controller.openSettingsData()
                                },
                                height = 44.dp
                            )
                            GhostPill(text = tr("Затвори"), icon = Icons.Rounded.Close, onClick = { controller.closeFullscreenArchive() }, height = 44.dp)
                        }
                    }
                }
                programmes.isEmpty() -> {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = Palette.Amber, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(tr("Няма налични записи"), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr("За този канал няма излъчени предавания в архивния прозорец на сървъра (или EPG няма програма за тях)."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 620.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (playing != null) {
                                PrimaryPill(text = tr("На живо"), icon = Icons.Rounded.LiveTv, onClick = { controller.returnToLive() }, height = 44.dp)
                            }
                            GhostPill(text = tr("Затвори"), icon = Icons.Rounded.Close, onClick = { controller.closeFullscreenArchive() }, height = 44.dp)
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        itemsIndexed(programmes, key = { index, p -> "arch-${p.start}-$index" }) { index, p ->
                            ArchiveProgrammeRow(
                                programme = p,
                                isPlaying = playing != null && playing.start == p.start,
                                requester = if (index == 0) firstFocus else null,
                                onClick = { channel?.let { controller.playArchive(it, p) } }
                            )
                        }
                    }
                }
            }
            Text(
                tr("OK – пусни записа  •  Back – затвори  •  ▲▼ – избор"),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.2.sp),
                color = Palette.TextTertiary,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun ArchiveProgrammeRow(
    programme: Programme,
    isPlaying: Boolean,
    requester: FocusRequester?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val focusModifier = if (requester != null) Modifier.focusRequester(requester) else Modifier
    val dayText = remember(programme.start, AppText.english) {
        SimpleDateFormat("EEE, d MMM", if (AppText.english) Locale.US else Locale("bg", "BG")).format(Date(programme.start))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(focusModifier)
            .clip(shape)
            .background(if (focused) Color(0xFF1E2136) else Color(0xFF11131F))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    isPlaying -> Palette.Amber
                    else -> Color.White.copy(alpha = 0.12f)
                },
                shape = shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(150.dp)) {
            Text(
                dayText.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                color = Palette.Amber,
                maxLines = 1
            )
            Text(
                "${TimeUtil.clock(programme.start)} – ${TimeUtil.clock(programme.end)}",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                programme.title?.takeIf { it.isNotBlank() } ?: tr("Без заглавие"),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!programme.description.isNullOrBlank()) {
                Text(
                    programme.description!!,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = Palette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (isPlaying) {
            Tag(tr("ГЛЕДА СЕ"), color = Palette.Amber)
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (focused) Color.White else Color(0x33FFFFFF))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (focused) Color(0xFF08080C) else Color.White, modifier = Modifier.size(17.dp))
                Text(
                    tr("Гледай"),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    color = if (focused) Color(0xFF08080C) else Color.White,
                    maxLines = 1
                )
            }
        }
    }
}
