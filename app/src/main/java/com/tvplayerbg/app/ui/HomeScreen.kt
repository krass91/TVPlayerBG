package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.trf
import com.tvplayerbg.app.util.tr
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvplayerbg.app.AppController
import com.tvplayerbg.app.AppTab
import com.tvplayerbg.app.PlaybackStatus
import com.tvplayerbg.app.model.Category
import com.tvplayerbg.app.model.Channel
import com.tvplayerbg.app.model.Profile
import androidx.media3.ui.AspectRatioFrameLayout
import com.tvplayerbg.app.util.TimeUtil
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(controller: AppController, wide: Boolean, modifier: Modifier = Modifier) {
    if (controller.channels.isEmpty()) {
        HomeEmptyState(controller = controller, modifier = modifier)
        return
    }
    val selected = controller.selectedChannel ?: controller.channels.first()
    val videoMode = controller.playingChannel != null

    // Embedded live preview (picture + sound): the selected / focused channel plays in the video
    // panel on the right side of the start screen. Moving the selection to another channel switches
    // the panel, so the viewer sees and hears what is on before pressing play / fullscreen.
    var focusedPreviewKey by remember(controller.activeProfile?.id) { mutableStateOf<String?>(null) }
    val idle = controller.playingChannel == null && controller.status == PlaybackStatus.IDLE

    LaunchedEffect(idle, controller.channels.size, controller.activeProfile?.id) {
        if (idle && controller.tab == AppTab.HOME && controller.channels.isNotEmpty() && controller.previewChannel == null) {
            delay(700)
            if (controller.status == PlaybackStatus.IDLE && controller.playingChannel == null &&
                controller.previewChannel == null && controller.tab == AppTab.HOME
            ) {
                (controller.selectedChannel ?: controller.channels.firstOrNull())?.let { controller.startPreview(it) }
            }
        }
    }

    LaunchedEffect(focusedPreviewKey) {
        val key = focusedPreviewKey
        if (key != null) {
            // Dwell before switching the embedded preview: long enough that fast D-pad scrubbing on
            // slower TV sticks (Fire TV etc.) does not restart the stream on every focus step.
            delay(800)
            if (controller.tab == AppTab.HOME) {
                val ch = controller.channels.firstOrNull { it.key() == key }
                if (ch != null) {
                    if (controller.selectedChannel?.key() != ch.key()) controller.selectedChannel = ch
                    controller.startPreview(ch)
                }
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().background(Palette.Bg)) {
        val maxW = maxWidth
        // `wide` comes from the whole window (sidebar visible on TV/tablet). The content area next
        // to the sidebar is narrower than 700dp on a 1080p TV, so use the window flag to avoid
        // falling into the portrait phone layout on Android TV.
        val phone = !wide && maxW < 700.dp
        val hp = when {
            phone -> 20.dp
            maxW < 760.dp -> 30.dp
            else -> 44.dp
        }

        // Rows scroll on the clean dark background; the picture lives only in its right-side panel.
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item(key = "hero-info") {
                if (phone) {
                    // Portrait phone: the embedded panel sits on top, channel info and rows follow.
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        HomeVideoPanel(
                            controller = controller,
                            channel = selected,
                            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9f)
                        )
                        Spacer(Modifier.height(12.dp))
                        HeroInfo(
                            controller = controller,
                            channel = selected,
                            compact = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = hp),
                            onOpenChannels = {
                                controller.selectedCategoryId = Category.ALL
                                controller.selectTab(AppTab.CHANNELS)
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                } else {
                    // TV / tablet: channel info on the left, live picture ONLY in the right panel.
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = hp, end = hp, top = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeroInfo(
                            controller = controller,
                            channel = selected,
                            compact = false,
                            modifier = Modifier.weight(1f).padding(end = 24.dp),
                            onOpenChannels = {
                                controller.selectedCategoryId = Category.ALL
                                controller.selectTab(AppTab.CHANNELS)
                            }
                        )
                        HomeVideoPanel(
                            controller = controller,
                            channel = selected,
                            modifier = Modifier
                                .width((maxW * 0.42f).coerceIn(240.dp, 620.dp))
                                .aspectRatio(16f / 9f)
                        )
                    }
                }
            }
            homeRowItems(
                controller = controller,
                compact = phone,
                horizontalPadding = hp,
                glass = false,
                onCardFocus = { ch -> focusedPreviewKey = ch?.key() }
            )
        }
    }
}

/**
 * The single embedded live picture on the start screen. It sits on the right side of the hero
 * (top on phones) and never overlaps the channel title, rows or channel cards. It plays the
 * selected channel with sound; the loading / error states are drawn inside the panel only.
 */
@Composable
private fun HomeVideoPanel(controller: AppController, channel: Channel, modifier: Modifier = Modifier) {
    val status = controller.status
    val isCurrent = controller.playingChannel?.key() == channel.key()
    val failed = isCurrent && status == PlaybackStatus.ERROR
    val loading = isCurrent && (status == PlaybackStatus.RESOLVING || (status == PlaybackStatus.BUFFERING && controller.isBuffering))
    Box(modifier.background(Color(0xFF0A0A12)).border(1.dp, Color.White.copy(alpha = 0.14f))) {
        if (isCurrent && !failed) {
            PlayerVideoView(
                controller = controller,
                resizeMode = resizeModeFor(controller.aspectMode()),
                modifier = Modifier.fillMaxSize(),
                useSurfaceView = true
            )
        } else if (!failed) {
            // Preview is about to start: show the channel mark instead of an empty black hole.
            Box(Modifier.fillMaxSize().background(Palette.Surface), contentAlignment = Alignment.Center) {
                ChannelBadge(channel, size = 84.dp, radius = 22.dp)
            }
        }
        when {
            failed -> {
                Column(
                    modifier = Modifier.fillMaxSize().background(Color(0xE6050508)).padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        controller.playerError ?: tr("Каналът не можа да стартира."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryPill(text = tr("Опитай отново"), icon = Icons.Rounded.Refresh, onClick = { controller.retryPlayback() }, height = 40.dp)
                        if (controller.canTryMpvForCurrent()) {
                            GhostPill(text = "MPV", icon = Icons.Rounded.PlayArrow, onClick = { controller.retryWithMpv() }, height = 40.dp)
                        }
                    }
                }
            }
            loading -> {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = Color.White, trackColor = Color.White.copy(alpha = 0.2f), strokeWidth = 2.6.dp)
                        Text(
                            text = if (status == PlaybackStatus.BUFFERING) tr("Зареждане…") else tr("Свързване…"),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- hero info

@Composable
private fun HeroInfo(
    controller: AppController,
    channel: Channel,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onOpenChannels: () -> Unit = { controller.selectTab(AppTab.CHANNELS) }
) {
    val accent = channelAccent(channel.group, channel.key())
    val now = controller.nowProgramme
    val next = controller.nextProgramme
    val fav = controller.isFavorite(channel)
    // The embedded panel is already playing this channel: opening fullscreen promotes the same
    // stream without restarting it.
    val openFullscreen: () -> Unit = { controller.openChannelFullscreen(channel) }

    Column(modifier = modifier) {
        if (compact) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChannelBadge(channel, size = 50.dp, radius = 14.dp)
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(Modifier.size(6.dp).background(accent, CircleShape))
                        Text(
                            text = (channel.group?.takeIf { it.isNotBlank() } ?: "IPTV").uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, fontSize = 10.sp),
                            color = accent,
                            maxLines = 1
                        )
                        if (controller.prefs.showNumbers() && !channel.number.isNullOrBlank()) {
                            Text("•  № ${channel.number}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = Palette.TextSecondary)
                        }
                    }
                    Text(
                        text = channel.safeName(),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 28.sp, letterSpacing = (-0.3).sp),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.width(18.dp).height(2.dp).background(accent, RoundedCornerShape(2.dp)))
                Text(
                    text = (channel.group?.takeIf { it.isNotBlank() } ?: tr("IPTV КАНАЛ")).uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, fontSize = 12.sp),
                    color = accent,
                    maxLines = 1
                )
                Text("•", style = MaterialTheme.typography.labelLarge, color = Palette.TextSecondary)
                Text(
                    text = "LIVE TV",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, fontSize = 12.sp),
                    color = Palette.TextSecondary
                )
                if (controller.prefs.showNumbers() && !channel.number.isNullOrBlank()) {
                    Text("•", style = MaterialTheme.typography.labelLarge, color = Palette.TextSecondary)
                    Text("№ ${channel.number}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp), color = Palette.TextSecondary)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = channel.safeName(),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    letterSpacing = (-0.8).sp
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
        }

        // Now / next programme line.
        if (now != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    tr("СЕГА"),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, fontSize = if (compact) 9.sp else 10.sp),
                    color = accent
                )
                Text(
                    text = now.title ?: tr("Програма"),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 14.sp else 16.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    "${TimeUtil.clock(now.start)} – ${TimeUtil.clock(now.end)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 11.sp else 12.sp),
                    color = Color.White.copy(alpha = 0.66f),
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(3.dp))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(6.dp).background(Palette.Live, CircleShape))
                Text(
                    text = tr("На живо сега"),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 14.sp else 16.sp),
                    color = Color.White
                )
                Text(
                    text = "•  ${controller.activeProfile?.displayName() ?: "TVPlayerBG"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = Palette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(3.dp))
        }
        val nextLine = next?.let { trf("Следва  {0}  {1}", TimeUtil.clock(it.start), it.title.orEmpty()) }
        if (!nextLine.isNullOrBlank()) {
            Text(
                text = nextLine,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (compact) 12.sp else 13.5.sp, lineHeight = if (compact) 17.sp else 20.sp),
                color = Palette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(if (compact) 10.dp else 14.dp))

        // Buttons: watch on the big screen (fullscreen with sound), favourite and fullscreen.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val roomy = !compact && maxWidth >= 390.dp
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
                PrimaryPill(
                    text = if (compact || !roomy) tr("Гледай") else tr("Гледай сега"),
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { controller.openChannelFullscreen(channel) },
                    height = if (compact) 44.dp else 48.dp
                )
                CircleIconButton(
                    icon = if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = tr("Любим"),
                    onClick = { controller.toggleFavorite(channel) },
                    tint = if (fav) Palette.Pink else Color.White,
                    size = if (compact) 44.dp else 48.dp
                )
                if (roomy) {
                    GhostPill(text = tr("Цял екран"), icon = Icons.Rounded.Fullscreen, onClick = openFullscreen)
                } else {
                    CircleIconButton(
                        icon = Icons.Rounded.Fullscreen,
                        contentDescription = tr("Цял екран"),
                        onClick = openFullscreen,
                        size = if (compact) 44.dp else 48.dp
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- home rows

private fun LazyListScope.homeRowItems(
    controller: AppController,
    compact: Boolean,
    horizontalPadding: Dp,
    glass: Boolean = false,
    onCardFocus: (Channel?) -> Unit = {}
) {
    val channels = controller.channels
    val recents = controller.recents
    val favorites = controller.favorites
    val categories = controller.categories
    val categoryId = controller.selectedCategoryId
    val selected = controller.selectedChannel
    val playing = controller.playingChannel
    val showNumbers = controller.prefs.showNumbers()
    controller.guideTick // observe guide refreshes

    if (recents.isNotEmpty()) {
        item(key = "row-recents") {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                SectionTitle(
                    title = tr("Продължи гледането"),
                    subtitle = tr("Последно гледани канали"),
                    modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 4.dp)
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = horizontalPadding - 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(recents, key = { "recent-${it.key()}" }) { ch ->
                        LandscapeChannelCard(
                            channel = ch,
                            nowTitle = controller.nowTitleFor(ch),
                            isPlaying = playing?.key() == ch.key() || (playing == null && selected?.key() == ch.key()),
                            onClick = { controller.openChannelFullscreen(ch) },
                            onFocusChange = { focused -> onCardFocus(if (focused) ch else null) },
                            glass = glass,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }

    if (favorites.isNotEmpty()) {
        item(key = "row-favorites") {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                SectionTitle(
                    title = tr("Любими канали"),
                    subtitle = trf("{0} запазени", favorites.size),
                    modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 4.dp),
                    trailing = { TrailingLink(tr("Всички любими")) { controller.selectTab(AppTab.FAVORITES) } }
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(favorites.take(24), key = { "fav-${it.key()}" }) { ch ->
                        ChannelTile(
                            channel = ch,
                            isFavorite = true,
                            isPlaying = playing?.key() == ch.key(),
                            showNumber = showNumbers,
                            onFavorite = { controller.toggleFavorite(ch) },
                            onClick = { controller.openChannelFullscreen(ch) },
                            onFocusChange = { focused -> onCardFocus(if (focused) ch else null) },
                            glass = glass,
                            modifier = Modifier.width(if (compact) 164.dp else 190.dp)
                        )
                    }
                }
            }
        }
    }

    item(key = "row-all") {
        val effectiveCategory = categories.firstOrNull { it.id == categoryId } ?: categories.firstOrNull()
        val catId = effectiveCategory?.id ?: Category.ALL
        val list = when (catId) {
            Category.ALL -> channels
            Category.FAVOURITES -> favorites
            else -> channels.filter { it.groupKey() == catId }
        }
        Column(Modifier.fillMaxWidth().padding(top = if (recents.isEmpty() && favorites.isEmpty()) 0.dp else 12.dp)) {
            SectionTitle(
                title = if (catId == Category.ALL) tr("Всички канали") else (effectiveCategory?.name ?: tr("Канали")),
                subtitle = trf("{0} канала  •  {1}", list.size, controller.activeProfile?.displayName() ?: "TVPlayerBG"),
                modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 4.dp),
                trailing = {
                    TrailingLink(tr("Всички канали")) {
                        controller.selectedCategoryId = catId
                        controller.selectTab(AppTab.CHANNELS)
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            // Category chips.
            LazyRow(
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "chip-all") {
                    CategoryChip(tr("Всички"), channels.size, catId == Category.ALL, glass = glass) {
                        controller.selectedCategoryId = Category.ALL
                    }
                }
                if (favorites.isNotEmpty()) {
                    item(key = "chip-fav") {
                        CategoryChip(tr("Любими"), favorites.size, catId == Category.FAVOURITES, glass = glass) {
                            controller.selectedCategoryId = Category.FAVOURITES
                        }
                    }
                }
                items(categories.filter { it.id != Category.ALL && it.id != Category.FAVOURITES }, key = { "chip-${it.id}" }) { cat ->
                    CategoryChip(cat.name, cat.count, catId == cat.id, glass = glass) {
                        controller.selectedCategoryId = cat.id
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            androidx.compose.runtime.key(catId) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = horizontalPadding - 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(list.take(40), key = { "all-${it.key()}" }) { ch ->
                        LandscapeChannelCard(
                            channel = ch,
                            nowTitle = controller.nowTitleFor(ch),
                            isPlaying = playing?.key() == ch.key() || (playing == null && selected?.key() == ch.key()),
                            onClick = { controller.openChannelFullscreen(ch) },
                            onFocusChange = { focused -> onCardFocus(if (focused) ch else null) },
                            glass = glass,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
            if (list.isEmpty()) {
                Text(
                    tr("Няма канали в тази категория."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 18.dp)
                )
            }
        }
    }
}

@Composable
private fun TrailingLink(text: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (focused) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .border(if (focused) 1.dp else 0.dp, if (focused) Color.White.copy(alpha = 0.65f) else Color.Transparent, RoundedCornerShape(50))
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp), color = Palette.TextSecondary)
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(18.dp))
    }
}

// ---------------------------------------------------------------- welcome / loading / error

@Composable
private fun HomeEmptyState(controller: AppController, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize().background(Palette.Bg)) {
        val phone = maxWidth < 700.dp
        HeroBackdrop(channel = null, modifier = Modifier.fillMaxSize(), showLogoCard = false, dim = 0.1f)

        if (!phone) {
            Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 34.dp)) {
                Spacer(Modifier.weight(0.35f))
                WelcomeContent(controller, compact = false)
                Spacer(Modifier.weight(0.65f))
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            ) {
                WelcomeContent(controller, compact = true)
            }
        }
    }
}

@Composable
private fun WelcomeContent(controller: AppController, compact: Boolean) {
    val hasProfile = controller.activeProfile != null
    if (hasProfile) {
        if (controller.loadingChannels) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = if (compact) 36.dp else 40.dp),
                horizontalAlignment = if (compact) Alignment.CenterHorizontally else Alignment.Start
            ) {
                CircularProgressIndicator(color = Color.White, trackColor = Color.White.copy(alpha = 0.14f), strokeWidth = 3.dp, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(18.dp))
                Text(
                    tr("Зареждане на каналите…"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    trf("Свързваме се с „{0}“. Това може да отнеме няколко секунди.", controller.activeProfile?.displayName() ?: tr("източника")),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary
                )
            }
            return
        }
        // Active source failed or returned no channels.
        Column(
            modifier = Modifier.fillMaxWidth(if (compact) 1f else 0.64f),
            horizontalAlignment = if (compact) Alignment.CenterHorizontally else Alignment.Start
        ) {
            Box(
                Modifier.size(66.dp).background(Palette.Live.copy(alpha = 0.12f), CircleShape).border(1.dp, Palette.Live.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                tr("Източникът не можа да бъде зареден"),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, fontSize = if (compact) 26.sp else 36.sp),
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                controller.loadError ?: tr("Няма намерени канали. Проверете настройките на източника и опитайте отново."),
                style = MaterialTheme.typography.bodyLarge,
                color = Palette.TextSecondary
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryPill(tr("Опитай отново"), Icons.Rounded.Refresh, { controller.refreshChannels(true) })
                GhostPill(tr("Източници"), Icons.Rounded.Dns, { controller.selectTab(AppTab.SOURCES) })
            }
        }
        return
    }

    // First launch: no sources yet.
    if (compact) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            BrandMark(size = 84.dp)
            GlowWordmark(fontSize = 34.sp, glow = 1f, animated = false, letterSpacing = (-1.1).sp)
            Spacer(Modifier.height(16.dp))
            Text(
                tr("Добре дошли в TVPlayerBG"),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 25.sp),
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                tr("Добавете своя M3U плейлист, MAG Stalker портал или Xtream Codes акаунт и гледайте каналите директно в красивия интерфейс на приложението."),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary
            )
            Spacer(Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceTypeCard(Profile.TYPE_M3U, compact = true, onClick = { controller.openAddSource(Profile.TYPE_M3U) })
                SourceTypeCard(Profile.TYPE_STALKER, compact = true, onClick = { controller.openAddSource(Profile.TYPE_STALKER) })
                SourceTypeCard(Profile.TYPE_XTREAM, compact = true, onClick = { controller.openAddSource(Profile.TYPE_XTREAM) })
            }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(size = 92.dp)
            Spacer(Modifier.width(6.dp))
            GlowWordmark(fontSize = 42.sp, glow = 1.05f, animated = false, letterSpacing = (-1.4).sp)
        }
        Spacer(Modifier.height(22.dp))
        Text(
            tr("Добре дошли в TVPlayerBG"),
            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold, fontSize = 42.sp, lineHeight = 48.sp, letterSpacing = (-0.9).sp),
            color = Color.White
        )
        Spacer(Modifier.height(10.dp))
        Text(
            tr("Един красив IPTV плейър за вашите M3U плейлисти, MAG Stalker портали и Xtream Codes акаунти.\nДобавете източник и гледайте канала директно в интерфейса — с любими, история и EPG програма."),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp),
            color = Palette.TextSecondary,
            modifier = Modifier.widthIn(max = 760.dp)
        )
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth(0.92f)) {
            SourceTypeCard(Profile.TYPE_M3U, compact = false, onClick = { controller.openAddSource(Profile.TYPE_M3U) }, modifier = Modifier.weight(1f))
            SourceTypeCard(Profile.TYPE_STALKER, compact = false, onClick = { controller.openAddSource(Profile.TYPE_STALKER) }, modifier = Modifier.weight(1f))
            SourceTypeCard(Profile.TYPE_XTREAM, compact = false, onClick = { controller.openAddSource(Profile.TYPE_XTREAM) }, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FeatureTag(Icons.Rounded.PlayArrow, tr("Вграден плейър"))
            FeatureTag(Icons.Rounded.LiveTv, tr("Хиляди канали"))
            FeatureTag(Icons.Rounded.Schedule, tr("EPG програма"))
            FeatureTag(Icons.Rounded.Star, tr("Любими и история"))
        }
    }
}

@Composable
private fun FeatureTag(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.055f), RoundedCornerShape(50))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(50))
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(15.dp))
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = Palette.TextSecondary)
    }
}

@Composable
fun SourceTypeCard(
    type: String,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.025f else 1f, tween(150), label = "sourceCardScale")
    val accent = when (type) {
        Profile.TYPE_M3U -> Palette.Cyan
        Profile.TYPE_XTREAM -> Color(0xFFB18CFF)
        else -> Color(0xFF3DE0B0)
    }
    val title = when (type) {
        Profile.TYPE_M3U -> tr("M3U плейлист")
        Profile.TYPE_XTREAM -> "Xtream Codes"
        else -> "MAG Stalker"
    }
    val desc = when (type) {
        Profile.TYPE_M3U -> tr("URL, M3U файл от устройството или поставен текст с EPG")
        Profile.TYPE_XTREAM -> tr("Сървър, потребителско име и парола")
        else -> tr("Portal URL и MAC адрес на устройството")
    }
    val icon = when (type) {
        Profile.TYPE_M3U -> Icons.Rounded.LiveTv
        Profile.TYPE_XTREAM -> Icons.Rounded.Dns
        else -> Icons.Rounded.Tv
    }
    val shape = RoundedCornerShape(22.dp)

    if (compact) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(shape)
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.20f), Palette.SurfaceHigh, Palette.Surface)))
                .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else accent.copy(alpha = 0.36f), shape)
                .focusClickable(onClick = onClick) { focused = it }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(48.dp).background(accent.copy(alpha = 0.18f), RoundedCornerShape(14.dp)).border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp), color = Color.White)
                Text(desc, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp), color = Palette.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        return
    }

    Column(
        modifier = modifier
            .height(190.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.22f), Palette.SurfaceHigh, Palette.Surface)))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else accent.copy(alpha = 0.34f), shape)
            .focusClickable(onClick = onClick) { focused = it }
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                Modifier.size(52.dp).background(accent.copy(alpha = 0.18f), RoundedCornerShape(15.dp)).border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(27.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(36.dp).background(Color.White.copy(alpha = if (focused) 0.18f else 0.07f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 21.sp), color = Color.White)
        Spacer(Modifier.height(4.dp))
        Text(desc, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp), color = Palette.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Text(
            text = profileTypeLabel(type) + "  →",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp, fontSize = 11.sp),
            color = accent
        )
    }
}
