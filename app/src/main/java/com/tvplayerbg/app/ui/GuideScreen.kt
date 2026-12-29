package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.trf
import com.tvplayerbg.app.util.tr
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvplayerbg.app.AppController
import com.tvplayerbg.app.AppTab
import com.tvplayerbg.app.model.Channel
import com.tvplayerbg.app.model.Programme
import com.tvplayerbg.app.util.AppText
import com.tvplayerbg.app.util.TimeUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GuideScreen(controller: AppController, wide: Boolean, modifier: Modifier = Modifier) {
    LaunchedEffect(controller.activeProfile?.id) { controller.ensureGuideLoaded() }

    // The guide follows the channel list / category currently selected by the viewer.
    val channels = controller.guideChannels()
    if (channels.isEmpty()) {
        Box(modifier.fillMaxSize().background(Palette.Bg), contentAlignment = Alignment.TopCenter) {
            EmptyState(
                icon = Icons.Rounded.CalendarMonth,
                title = tr("Няма канали за ТВ гид"),
                body = tr("Добавете източник с канали и EPG гид. След това програмата на всички канали ще се показва тук по дни и часове."),
                action = { PrimaryPill(tr("Към източниците"), Icons.Rounded.Dns, { controller.selectTab(AppTab.SOURCES) }) },
                modifier = Modifier.padding(top = 40.dp)
            )
        }
        return
    }

    var dayOffset by remember { mutableStateOf(0) }
    val todayStart = remember { TimeUtil.startOfDay(System.currentTimeMillis()) }
    val dayStart = remember(dayOffset, todayStart) { TimeUtil.addDays(todayStart, dayOffset) }
    val dayEnd = dayStart + 86_400_000L
    val now = System.currentTimeMillis()
    val isToday = TimeUtil.startOfDay(dayStart) == todayStart

    var selectedKey by remember(controller.activeProfile?.id) {
        mutableStateOf(controller.selectedChannel?.key() ?: channels.first().key())
    }
    val channel = channels.firstOrNull { it.key() == selectedKey } ?: channels.first()
    val programmes = controller.guideProgrammes(channel, dayStart, dayEnd)
    val hasGuide = controller.hasLoadedGuide()
    val epgLoading = controller.epgLoading
    val epgError = controller.epgError
    val dayText = dayTitle(dayStart, todayStart)
    val hp = if (wide) 48.dp else 20.dp

    Box(modifier.fillMaxSize().background(Palette.Bg)) {
        Box(
            Modifier.fillMaxWidth().height(300.dp).background(
                Brush.radialGradient(
                    listOf(Palette.Cyan.copy(alpha = 0.11f), Palette.Blue.copy(alpha = 0.14f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(260f, -80f),
                    radius = 1000f
                )
            )
        )
        Column(Modifier.fillMaxSize()) {
            // ---------------------------------------------------------------- header
            Column(Modifier.fillMaxWidth().padding(start = hp, end = hp, top = if (wide) 28.dp else 14.dp, bottom = 8.dp)) {
                Text(
                    tr("ПРОГРАМА"),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, fontSize = if (wide) 11.sp else 10.sp),
                    color = Palette.Cyan
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("ТВ гид"),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = if (wide) 36.sp else 27.sp,
                                lineHeight = if (wide) 42.sp else 32.sp,
                                letterSpacing = (-0.6).sp
                            ),
                            color = Color.White
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = buildString {
                                append(channels.size).append(tr(" канала  •  ")).append(dayText)
                                if (epgLoading) append(tr("  •  зареждане на EPG…"))
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (wide) 14.sp else 12.5.sp),
                            color = Palette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (wide) {
                        DayNavigator(
                            dayText = dayText,
                            canGoBack = dayOffset > -7,
                            canGoForward = dayOffset < 7,
                            onPrevious = { dayOffset = (dayOffset - 1).coerceAtLeast(-7) },
                            onNext = { dayOffset = (dayOffset + 1).coerceAtMost(7) },
                            onToday = { dayOffset = 0 },
                            onEpgSettings = { controller.openSettingsData() }
                        )
                    }
                }
                if (!wide) {
                    Spacer(Modifier.height(10.dp))
                    DayNavigator(
                        dayText = dayText,
                        canGoBack = dayOffset > -7,
                        canGoForward = dayOffset < 7,
                        onPrevious = { dayOffset = (dayOffset - 1).coerceAtLeast(-7) },
                        onNext = { dayOffset = (dayOffset + 1).coerceAtMost(7) },
                        onToday = { dayOffset = 0 },
                        onEpgSettings = { controller.openSettingsData() },
                        compact = true
                    )
                }
            }

            // ---------------------------------------------------------------- body
            // TiviMate-style multi-channel grid on every screen size (channel column + 24h timeline).
            when {
                !hasGuide && epgLoading -> {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = hp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = Palette.Cyan, trackColor = Color.White.copy(alpha = 0.14f), strokeWidth = 3.dp, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(14.dp))
                        Text(tr("Зареждане на EPG гайда…"), style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        Text(tr("Изтегляме телевизионната програма от източника."), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                    }
                }
                !hasGuide -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = hp, vertical = 10.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(Modifier.widthIn(max = 860.dp).verticalScroll(rememberScrollState())) {
                            GuideSetupPanel(controller, epgError, compact = !wide)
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
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DayNavigator(
    dayText: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onEpgSettings: () -> Unit,
    compact: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
        CircleIconButton(
            icon = Icons.Rounded.ChevronLeft,
            contentDescription = tr("Предишен ден"),
            onClick = onPrevious,
            size = if (compact) 36.dp else 42.dp,
            iconSize = 19.dp,
            enabled = canGoBack,
            background = Color(0xFF121218),
            borderColor = Palette.Stroke
        )
        Row(
            modifier = Modifier
                .height(if (compact) 36.dp else 42.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF121218))
                .border(1.dp, Palette.Stroke, RoundedCornerShape(50))
                .focusClick(onClick = onToday)
                .padding(horizontal = if (compact) 10.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(if (compact) 14.dp else 16.dp))
            Text(
                dayText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 11.5.sp else 13.5.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = if (compact) 112.dp else 200.dp)
            )
        }
        CircleIconButton(
            icon = Icons.Rounded.ChevronRight,
            contentDescription = tr("Следващ ден"),
            onClick = onNext,
            size = if (compact) 36.dp else 42.dp,
            iconSize = 19.dp,
            enabled = canGoForward,
            background = Color(0xFF121218),
            borderColor = Palette.Stroke
        )
        if (!compact) {
            GhostPill(tr("EPG настройки"), Icons.Rounded.Settings, onEpgSettings, height = 42.dp)
        } else {
            CircleIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = tr("EPG настройки"),
                onClick = onEpgSettings,
                size = 36.dp,
                iconSize = 17.dp,
                background = Color(0xFF121218),
                borderColor = Palette.Stroke
            )
        }
    }
}

@Composable
private fun ColumnScope.GuidePanelBody(
    controller: AppController,
    channel: Channel,
    programmes: List<Programme>,
    hasGuide: Boolean,
    epgLoading: Boolean,
    epgError: String?,
    isToday: Boolean,
    now: Long,
    dayText: String,
    compact: Boolean
) {
    GuideChannelHeader(controller, channel, now, isToday, compact)
    Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

    when {
        !hasGuide && epgLoading -> {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = Palette.Cyan, trackColor = Color.White.copy(alpha = 0.14f), strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(14.dp))
                Text(tr("Зареждане на EPG гайда…"), style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(tr("Изтегляме телевизионната програма от източника."), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
        }
        !hasGuide -> {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Top
            ) {
                GuideSetupPanel(controller, epgError, compact)
                Spacer(Modifier.height(20.dp))
            }
        }
        programmes.isEmpty() -> {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyState(
                    icon = Icons.Rounded.CalendarMonth,
                    title = tr("Няма програма за този канал"),
                    body = trf("За {0} няма данни за „{1}“. Проверете дали EPG гайдът съдържа канала (tvg-id / epg-id) или изберете друг ден.", dayText, channel.safeName()),
                    modifier = Modifier.padding(top = if (compact) 8.dp else 20.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    controller.activeProfile?.let { profile ->
                        GhostPill(tr("Редактирай EPG"), Icons.Rounded.Edit, { controller.openEditSource(profile) }, height = 44.dp)
                    }
                    GhostPill(tr("EPG настройки"), Icons.Rounded.Settings, { controller.openSettingsData() }, height = 44.dp)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
        else -> {
            // Horizontal timeline of programme cards.
            LazyRow(
                modifier = Modifier.fillMaxWidth().height(if (compact) 208.dp else 232.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 6.dp, horizontal = 2.dp)
            ) {
                itemsIndexed(programmes, key = { index, p -> "guide-card-${p.start}-${p.end}-$index" }) { _, p ->
                    val isNow = isToday && p.liveAt(now)
                    val isPast = p.end <= now
                    GuideProgrammeCard(
                        programme = p,
                        isNow = isNow,
                        isPast = isPast,
                        onClick = { controller.openChannelFullscreen(channel) }
                    )
                }
            }
            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
            Text(
                trf("ЦЯЛАТА ПРОГРАМА  •  {0} ПРЕДАВАНИЯ", programmes.size),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp, fontSize = 10.sp),
                color = Palette.TextSecondary,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = if (compact) 24.dp else 26.dp)
            ) {
                itemsIndexed(programmes, key = { index, p -> "guide-row-${p.start}-${p.end}-$index" }) { _, p ->
                    GuideProgrammeRow(
                        programme = p,
                        isNow = isToday && p.liveAt(now),
                        isPast = p.end <= now,
                        onClick = { controller.openChannelFullscreen(channel) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideChannelHeader(
    controller: AppController,
    channel: Channel,
    now: Long,
    isToday: Boolean,
    compact: Boolean
) {
    val accent = channelAccent(channel.group, channel.key())
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(if (compact) 18.dp else 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelLogo(
                channel = channel,
                modifier = Modifier.width(if (compact) 64.dp else 96.dp).height(if (compact) 46.dp else 64.dp),
                radius = 12.dp,
                padding = 5.dp,
                background = Color.White.copy(alpha = 0.08f),
                initialsSize = if (compact) 18.sp else 24.sp
            )
            Spacer(Modifier.width(if (compact) 10.dp else 14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    channel.safeName(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 18.sp else 24.sp,
                        lineHeight = if (compact) 22.sp else 29.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        channel.group?.takeIf { it.isNotBlank() },
                        channel.number?.takeIf { it.isNotBlank() }?.let { "№ $it" },
                        controller.activeEngineLabel()
                    ).joinToString("  •  "),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 11.5.sp else 12.5.sp),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val currentTitle = controller.nowProgramme?.takeIf { isToday }?.title
                if (!currentTitle.isNullOrBlank() && !compact) {
                    Text(
                        trf("Сега: {0}", currentTitle),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = Palette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            PrimaryPill(
                text = if (compact) tr("Гледай") else tr("Гледай канала"),
                icon = Icons.Rounded.PlayArrow,
                onClick = { controller.openChannelFullscreen(channel) },
                height = if (compact) 42.dp else 46.dp
            )
        }
    }
}

@Composable
private fun GuideSetupPanel(controller: AppController, epgError: String?, compact: Boolean) {
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 18.dp else 24.dp, vertical = if (compact) 20.dp else 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).background(Palette.Cyan.copy(alpha = 0.12f), RoundedCornerShape(15.dp)).border(1.dp, Palette.Cyan.copy(alpha = 0.35f), RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(27.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Няма зареден EPG гид"), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = if (compact) 19.sp else 22.sp), color = Color.White)
                    Text(
                        tr("Добавете телевизионна програма, за да виждате какво дават по каналите."),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = Palette.TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                tr("EPG гидът е XMLTV файл (.xml или .xml.gz) с програмата за каналите. Можете да го зададете по два начина:\n• индивидуален EPG URL за конкретния източник (бутон „Редактирай източника“);\n• EPG гид по подразбиране за всички M3U / MAG източници в Настройки → Данни.\nXtream източниците използват автоматично xmltv.php на своя сървър."),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (compact) 13.sp else 14.sp, lineHeight = if (compact) 19.sp else 22.sp),
                color = Palette.TextSecondary
            )
            if (!epgError.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Palette.Live.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                        .border(1.dp, Palette.Live.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("!", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Palette.Live)
                    Text(epgError, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = Color(0xFFFFB4BA))
                }
            }
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                controller.activeProfile?.let { profile ->
                    PrimaryPill(
                        text = tr("Добави / редактирай EPG на източника"),
                        icon = Icons.Rounded.Edit,
                        onClick = { controller.openEditSource(profile) },
                        height = 46.dp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    GhostPill(tr("EPG настройки"), Icons.Rounded.Settings, { controller.openSettingsData() }, height = 44.dp)
                    GhostPill(tr("Опитай отново"), Icons.Rounded.Refresh, { controller.refreshEpg() }, height = 44.dp)
                }
            }
        }
    }
}

@Composable
private fun GuideChannelRow(
    channel: Channel,
    selected: Boolean,
    playing: Boolean,
    showNumber: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.025f else 1f, tween(140), label = "guideChScale")
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(
                when {
                    focused -> Color(0xFF20202A)
                    selected -> Color(0xFF12171C)
                    else -> Color(0xFF0F0F15)
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    selected -> Palette.Cyan.copy(alpha = 0.55f)
                    else -> Palette.StrokeSoft
                },
                shape = shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChannelBadge(channel, size = 42.dp, radius = 11.dp)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                channel.safeName(),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOfNotNull(
                    if (showNumber) channel.number?.takeIf { it.isNotBlank() }?.let { "№ $it" } else null,
                    channel.group?.takeIf { it.isNotBlank() }
                ).joinToString("  •  ").ifBlank { tr("Канал") },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = Palette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (playing) {
            Box(Modifier.size(7.dp).background(Palette.Green, CircleShape))
            Spacer(Modifier.width(5.dp))
        }
    }
}

@Composable
private fun GuideChannelChip(channel: Channel, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                when {
                    focused -> Color(0xFF24242E)
                    selected -> Color.White
                    else -> Color(0xFF101016)
                }
            )
            .border(
                if (focused || selected) 2.dp else 1.dp,
                when {
                    focused -> Color.White
                    selected -> Color.White
                    else -> Palette.Stroke
                },
                shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        ChannelBadge(channel, size = 30.dp, radius = 9.dp)
        Text(
            channel.safeName(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 12.5.sp),
            color = if (selected) Color(0xFF08080C) else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp)
        )
    }
}

@Composable
private fun GuideProgrammeCard(
    programme: Programme,
    isNow: Boolean,
    isPast: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(140), label = "guideCardScale")
    val accent = Palette.Cyan
    val minutes = ((programme.end - programme.start) / 60_000L).coerceAtLeast(15L)
    val cardWidth: Dp = (minutes * 3.4f).coerceIn(154f, 332f).dp
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier
            .width(cardWidth)
            .fillMaxHeight()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(
                when {
                    isNow -> Brush.linearGradient(listOf(Palette.Cyan.copy(alpha = 0.30f), Palette.Blue.copy(alpha = 0.24f), Palette.SurfaceHigh))
                    isPast -> Brush.linearGradient(listOf(Color(0xFF131318), Color(0xFF0E0E13)))
                    else -> Brush.linearGradient(listOf(Palette.Violet.copy(alpha = 0.20f), Palette.SurfaceHigh, Palette.Surface))
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    isNow -> accent.copy(alpha = 0.75f)
                    else -> Palette.Stroke
                },
                shape = shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${TimeUtil.clock(programme.start)} – ${TimeUtil.clock(programme.end)}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                color = if (isNow) Color.White else Palette.TextSecondary,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            when {
                isNow -> LiveBadge(text = tr("СЕГА"), compact = true)
                isPast -> Tag(tr("МИНАЛО"))
                else -> Tag(trf("{0} МИН", minutes), color = Palette.Cyan)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = programme.title?.takeIf { it.isNotBlank() } ?: tr("Без заглавие"),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 23.sp),
            color = if (isPast) Palette.TextSecondary else Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!programme.description.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = programme.description!!,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                color = if (isPast) Palette.TextTertiary else Palette.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (isPast) Palette.TextTertiary else accent, modifier = Modifier.size(17.dp))
            Text(
                if (isPast) tr("Гледай канала на живо") else tr("Гледай канала"),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                color = if (isPast) Palette.TextTertiary else accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GuideProgrammeRow(
    programme: Programme,
    isNow: Boolean,
    isPast: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                when {
                    focused -> Color(0xFF20202A)
                    isNow -> Color(0xFF101A1D)
                    else -> Color(0xFF0F0F15)
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    isNow -> Palette.Cyan.copy(alpha = 0.5f)
                    else -> Palette.StrokeSoft
                },
                shape = shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(56.dp)) {
            Text(
                TimeUtil.clock(programme.start),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = if (isNow) 16.sp else 15.sp),
                color = if (isNow) Palette.Cyan else if (isPast) Palette.TextTertiary else Color.White
            )
            Text(
                TimeUtil.clock(programme.end),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = Palette.TextTertiary
            )
        }
        Box(Modifier.width(1.dp).height(38.dp).background(Palette.StrokeSoft))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    programme.title?.takeIf { it.isNotBlank() } ?: tr("Без заглавие"),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                    color = if (isPast) Palette.TextSecondary else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isNow) LiveBadge(text = tr("СЕГА"), compact = true)
            }
            if (!programme.description.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    programme.description!!,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = Palette.TextTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Rounded.PlayArrow,
            contentDescription = tr("Гледай канала"),
            tint = if (focused) Color.White else if (isPast) Palette.TextTertiary else Palette.Cyan,
            modifier = Modifier.size(22.dp)
        )
    }
}

fun dayTitle(dayStart: Long, todayStart: Long): String {
    val diff = Math.round((dayStart - todayStart) / 86_400_000.0)
    val locale = if (AppText.english) Locale.US else Locale("bg", "BG")
    val prefix = when (diff) {
        0L -> tr("Днес")
        -1L -> tr("Вчера")
        1L -> tr("Утре")
        else -> null
    }
    val formatted = SimpleDateFormat("EEEE, d MMMM", locale).format(Date(dayStart))
    val label = if (formatted.isNotEmpty()) formatted.substring(0, 1).uppercase(locale) + formatted.substring(1) else formatted
    return if (prefix != null) "$prefix · $label" else label
}
