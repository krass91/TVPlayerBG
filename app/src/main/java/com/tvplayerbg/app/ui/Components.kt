@file:OptIn(ExperimentalFoundationApi::class)

package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.tr
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.tvplayerbg.app.model.Channel
import com.tvplayerbg.app.model.Profile
import kotlin.math.absoluteValue

/** Trailing-lambda friendly variant: Modifier.focusClick { ... }. */
@Composable
fun Modifier.focusClick(enabled: Boolean = true, onClick: () -> Unit): Modifier =
    focusClickable(enabled = enabled, onClick = onClick)

/** Clickable + focusable without a ripple, the interaction style used by the Arc TV UI. */
@Composable
fun Modifier.focusClickable(
    enabled: Boolean = true,
    onClick: () -> Unit,
    onFocusChange: (Boolean) -> Unit = {}
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this
        .onFocusChanged { onFocusChange(it.isFocused) }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

// ---------------------------------------------------------------- palettes & initials

private val PaletteTeal = listOf(Color(0xFF0F766E), Color(0xFF0B4F6C), Color(0xFF04161C))
private val PaletteBlue = listOf(Color(0xFF1D4ED8), Color(0xFF1E3A8A), Color(0xFF070D24))
private val PaletteViolet = listOf(Color(0xFF7C3AED), Color(0xFF4C1D95), Color(0xFF130624))
private val PalettePink = listOf(Color(0xFFDB2777), Color(0xFF831843), Color(0xFF1C0614))
private val PaletteAmber = listOf(Color(0xFFD97706), Color(0xFF7C2D12), Color(0xFF1F0C05))
private val PaletteIndigo = listOf(Color(0xFF2563EB), Color(0xFF1E1B4B), Color(0xFF060616))

fun paletteForGroup(group: String?, key: String = ""): List<Color> {
    val g = group?.lowercase().orEmpty()
    val base = when {
        listOf("спорт", "sport", "футбол", "football", "sportv", "sport tv").any { g.contains(it) } -> PaletteTeal
        listOf("новин", "news", "информац", "политик").any { g.contains(it) } -> PaletteBlue
        listOf("филм", "movie", "кино", "cinema", "сериал", "series").any { g.contains(it) } -> PaletteViolet
        listOf("дет", "kids", "child", "cartoon", "анимац").any { g.contains(it) } -> PaletteAmber
        listOf("музик", "music", "radio").any { g.contains(it) } -> PalettePink
        listOf("докум", "document", "наук", "science", "history", "истор").any { g.contains(it) } -> PaletteIndigo
        listOf("развл", "entertain", "general", "общ").any { g.contains(it) } -> PalettePink
        else -> listOf(PaletteBlue, PaletteViolet, PaletteTeal, PaletteIndigo, PalettePink)[(key.hashCode().absoluteValue) % 5]
    }
    return base
}

fun channelAccent(group: String?, key: String = ""): Color {
    val g = group?.lowercase().orEmpty()
    return when {
        listOf("спорт", "sport", "футбол", "football").any { g.contains(it) } -> Color(0xFF3DE0B0)
        listOf("новин", "news").any { g.contains(it) } -> Color(0xFF60A5FA)
        listOf("филм", "movie", "кино", "series").any { g.contains(it) } -> Color(0xFFB18CFF)
        listOf("дет", "kids", "cartoon").any { g.contains(it) } -> Color(0xFFFFC24B)
        listOf("музик", "music").any { g.contains(it) } -> Color(0xFFFF7AB8)
        else -> listOf(Palette.Cyan, Color(0xFF9B8CFF), Color(0xFF3DE0B0), Palette.Pink)[(key.hashCode().absoluteValue) % 4]
    }
}

fun initialsOf(name: String?): String {
    val parts = name?.trim().orEmpty().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "TV"
    if (parts.size == 1) return parts[0].take(2).uppercase()
    return (parts[0].take(1) + parts[1].take(1)).uppercase()
}

@Composable
fun InitialsBadge(
    name: String?,
    modifier: Modifier = Modifier,
    textSize: TextUnit = 22.sp,
    palette: List<Color> = PaletteViolet
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(palette[0], palette[1])),
            RoundedCornerShape(14.dp)
        ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset.Zero
                    )
                )
        )
        Text(
            text = initialsOf(name),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = DMSans,
                fontWeight = FontWeight.ExtraBold,
                fontSize = textSize,
                letterSpacing = (-0.5).sp
            ),
            color = Color.White
        )
    }
}

// ---------------------------------------------------------------- channel logo

@Composable
fun ChannelLogo(
    channel: Channel,
    modifier: Modifier = Modifier,
    radius: Dp = 14.dp,
    padding: Dp = 10.dp,
    background: Color = Color.White.copy(alpha = 0.055f),
    initialsSize: TextUnit = 22.sp
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        val logo = channel.logo?.trim().orEmpty()
        val palette = paletteForGroup(channel.group, channel.key())
        if (logo.startsWith("http://") || logo.startsWith("https://")) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(logo).crossfade(true).build(),
                contentDescription = channel.safeName(),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(padding),
                loading = { },
                error = {
                    InitialsBadge(
                        name = channel.safeName(),
                        modifier = Modifier.fillMaxSize(),
                        textSize = initialsSize,
                        palette = palette
                    )
                },
                success = { SubcomposeAsyncImageContent() }
            )
        } else {
            InitialsBadge(
                name = channel.safeName(),
                modifier = Modifier.fillMaxSize().padding(if (padding > 6.dp) 6.dp else padding),
                textSize = initialsSize,
                palette = palette
            )
        }
    }
}

@Composable
fun ChannelBadge(channel: Channel, size: Dp = 44.dp, radius: Dp = 12.dp) {
    ChannelLogo(
        channel = channel,
        modifier = Modifier.size(size),
        radius = radius,
        padding = 5.dp,
        background = Color.White.copy(alpha = 0.10f),
        initialsSize = (size.value * 0.30f).sp
    )
}

// ---------------------------------------------------------------- small UI atoms

@Composable
fun LiveBadge(text: String = "LIVE", modifier: Modifier = Modifier, compact: Boolean = false) {
    Row(
        modifier = modifier
            .background(Color(0xD908080C), RoundedCornerShape(50))
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier
                .size(if (compact) 5.dp else 6.dp)
                .background(Palette.Live, CircleShape)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 9.sp else 10.sp,
                letterSpacing = 0.8.sp
            ),
            color = Color.White
        )
    }
}

@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color = Palette.TextSecondary) {
    Text(
        text = text.uppercase(),
        modifier = modifier
            .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp, fontSize = 10.sp),
        color = color,
        maxLines = 1
    )
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color = Color.White,
    background: Color = Color(0xB308080C),
    borderColor: Color = Color.White.copy(alpha = 0.14f),
    enabled: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.10f else 1f, tween(140), label = "iconScale")
    val border by animateColorAsState(if (focused) Color.White else borderColor, tween(140), label = "iconBorder")
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else 0.4f }
            .clip(CircleShape)
            .background(if (focused) Color(0xFF22222C) else background)
            .border(if (focused) 2.dp else 1.dp, border, CircleShape)
            .focusClickable(enabled = enabled, onClick = onClick) { focused = it },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun PrimaryPill(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, tween(140), label = "pillScale")
    Row(
        modifier = modifier
            .height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(50))
            .background(if (focused) Color.White else Color(0xFFF2F2F5))
            .then(if (focused) Modifier.border(2.dp, Palette.Cyan, RoundedCornerShape(50)) else Modifier)
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color(0xFF08080C), modifier = Modifier.size(20.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
            color = Color(0xFF08080C),
            maxLines = 1
        )
    }
}

@Composable
fun GhostPill(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    tint: Color = Color.White
) {
    var focused by remember { mutableStateOf(false) }
    val border by animateColorAsState(if (focused) Color.White else Color.White.copy(alpha = 0.28f), tween(140), label = "ghostBorder")
    val bg by animateColorAsState(if (focused) Color.White.copy(alpha = 0.16f) else Color(0x5908080C), tween(140), label = "ghostBg")
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(if (focused) 2.dp else 1.dp, border, RoundedCornerShape(50))
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp), color = tint, maxLines = 1)
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 21.sp,
                    shadow = Shadow(Color.Black.copy(alpha = 0.8f), Offset(0f, 2f), 8f)
                ),
                color = Palette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        shadow = Shadow(Color.Black.copy(alpha = 0.8f), Offset(0f, 1.5f), 6f)
                    ),
                    color = Palette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .background(Color.White.copy(alpha = 0.05f), CircleShape)
                .border(1.dp, Palette.Stroke, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Palette.TextPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.width(460.dp))
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

@Composable
fun PlaybackSpinner(modifier: Modifier = Modifier, label: String = tr("Свързване с потока…")) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        androidx.compose.material3.CircularProgressIndicator(
            modifier = Modifier.size(38.dp),
            color = Color.White,
            trackColor = Color.White.copy(alpha = 0.16f),
            strokeWidth = 3.dp
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.86f))
    }
}

// ---------------------------------------------------------------- cards

/** Landscape 16:9 card used in the "Продължи гледането" / recents row (Arc wide card style). */
@Composable
fun LandscapeChannelCard(
    channel: Channel,
    nowTitle: String?,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onFocusChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    glass: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.055f else 1f, tween(150), label = "wideScale")
    val palette = paletteForGroup(channel.group, channel.key())
    val accent = channelAccent(channel.group, channel.key())
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .width(252.dp)
            .height(142.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (glass) Color(0xE6121626) else Palette.Surface)
            .border(
                width = if (focused) 2.dp else if (isPlaying) 1.5.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    isPlaying -> accent.copy(alpha = 0.9f)
                    else -> if (glass) Color.White.copy(alpha = 0.16f) else Palette.StrokeSoft
                },
                shape = shape
            )
            .focusClickable(onClick = onClick) {
                focused = it
                onFocusChange(it)
            }
    ) {
        // Backdrop art built from the group palette plus the channel logo watermark.
        // Glass variant: dark navy card floating over the live background picture.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    if (glass) Brush.linearGradient(listOf(palette[0].copy(alpha = 0.44f), Color(0xE6141830), Color(0xF20C1020)))
                    else Brush.linearGradient(listOf(palette[0].copy(alpha = 0.85f), palette[1], palette[2]))
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = if (glass) 0.22f else 0.38f), Color.Transparent),
                        center = Offset(140f, 10f),
                        radius = 360f
                    )
                )
        )
        ChannelLogo(
            channel = channel,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp, top = 20.dp, bottom = 20.dp)
                .width(128.dp)
                .height(100.dp)
                .graphicsLayer { alpha = 0.94f },
            radius = 12.dp,
            padding = 8.dp,
            background = Color.White.copy(alpha = 0.10f),
            initialsSize = 30.sp
        )
        // Readability gradients.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    if (glass) Brush.horizontalGradient(
                        0f to Color(0x59050508),
                        0.55f to Color(0x26050508),
                        1f to Color(0x33050508)
                    ) else Brush.horizontalGradient(
                        0f to Color(0xF0050508),
                        0.50f to Color(0xB3050508),
                        1f to Color(0x33050508)
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    if (glass) Brush.verticalGradient(0f to Color.Transparent, 0.50f to Color.Transparent, 1f to Color(0x99050508))
                    else Brush.verticalGradient(0f to Color.Transparent, 0.55f to Color.Transparent, 1f to Color(0xE6050508))
                )
        )

        // Text block.
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
        ) {
            Text(
                text = channel.safeName(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val show = nowTitle?.takeIf { it.isNotBlank() }
            Text(
                text = show ?: (channel.group?.takeIf { it.isNotBlank() } ?: tr("На живо")),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Top-right live badge / playing indicator.
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isPlaying) {
                Row(
                    modifier = Modifier
                        .background(Color(0xD908080C), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(Modifier.size(6.dp).background(Palette.Green, CircleShape))
                    Text(tr("ГЛЕДАТЕ"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp), color = Color.White)
                }
            } else {
                LiveBadge(compact = true)
            }
        }

        // Accent bar mimics the Arc continue-watching progress line.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.White.copy(alpha = 0.10f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (isPlaying) 0.72f else 0.42f)
                    .height(3.dp)
                    .background(accent, RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
            )
        }
    }
}

/** Poster-style tile used in channel grids (Arc library/grid card style). */
@Composable
fun ChannelTile(
    channel: Channel,
    isFavorite: Boolean,
    isPlaying: Boolean,
    showNumber: Boolean,
    onFavorite: () -> Unit,
    onClick: () -> Unit,
    onFocusChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    glass: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.045f else 1f, tween(150), label = "tileScale")
    val shape = RoundedCornerShape(16.dp)
    val palette = paletteForGroup(channel.group, channel.key())
    val accent = channelAccent(channel.group, channel.key())
    val borderColor by animateColorAsState(
        when {
            focused -> Color.White
            isPlaying -> accent
            else -> if (glass) Color.White.copy(alpha = 0.16f) else Palette.StrokeSoft
        },
        tween(150),
        label = "tileBorder"
    )

    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(
                if (glass) (if (focused) Color(0xF21C2036) else Color(0xE6121626))
                else (if (focused) Palette.SurfaceHigh else Palette.Surface)
            )
            .border(if (focused) 2.dp else 1.dp, borderColor, shape)
            .focusClickable(onClick = onClick) {
                focused = it
                onFocusChange(it)
            }
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.linearGradient(listOf(palette[0].copy(alpha = 0.55f), palette[1].copy(alpha = 0.45f), palette[2])))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), center = Offset(40f, 0f), radius = 320f))
            )
            ChannelLogo(
                channel = channel,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                radius = 10.dp,
                padding = 6.dp,
                background = Color.Transparent,
                initialsSize = 30.sp
            )
            if (showNumber && !channel.number.isNullOrBlank()) {
                Text(
                    text = channel.number!!,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .background(Color(0xA608080C), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isFavorite) Color(0xCC1A0C12) else Color(0x9908080C))
                    .focusClickable(onClick = onFavorite)
                    .border(if (isFavorite) 1.dp else 0.dp, Palette.Pink.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) tr("Премахни от любими") else tr("Добави в любими"),
                    tint = if (isFavorite) Palette.Pink else Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.size(17.dp)
                )
            }
            if (isPlaying) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(7.dp)
                        .background(Color(0xD908080C), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(Modifier.size(5.dp).background(Palette.Green, CircleShape))
                    Text(tr("В ЕФИР"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp), color = Color.White)
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = channel.safeName(),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
            color = Palette.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 3.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = channel.group?.takeIf { it.isNotBlank() } ?: tr("Без категория"),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = Palette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
        )
        Spacer(Modifier.height(4.dp))
    }
}

/** One selectable genre/category chip. */
@Composable
fun CategoryChip(
    label: String,
    count: Int?,
    selected: Boolean,
    glass: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    val bg by animateColorAsState(
        when {
            focused -> Color(0xFF24242E)
            selected -> Color.White
            else -> if (glass) Color(0xB3101016) else Color(0xFF101016)
        },
        tween(130),
        label = "chipBg"
    )
    val fg = when {
        selected -> Color(0xFF08080C)
        else -> Palette.TextPrimary
    }
    Row(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(
                if (focused) 2.dp else 1.dp,
                when {
                    focused -> Color.White
                    selected -> Color.White
                    else -> if (glass) Color.White.copy(alpha = 0.24f) else Palette.Stroke
                },
                shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium), color = fg, maxLines = 1)
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = if (selected) Color(0xFF08080C).copy(alpha = 0.62f) else Palette.TextTertiary,
                maxLines = 1
            )
        }
    }
}

/** Source type icon + colour used across source cards and the add sheet. */
fun profileIcon(type: String?): ImageVector = when (type) {
    Profile.TYPE_M3U -> Icons.Rounded.LiveTv
    Profile.TYPE_XTREAM -> Icons.Rounded.Dns
    else -> Icons.Rounded.Dns
}

fun profileTypeLabel(type: String?): String = when (type) {
    Profile.TYPE_M3U -> "M3U / M3U8"
    Profile.TYPE_XTREAM -> "XTREAM CODES"
    else -> "MAG STALKER"
}

fun profileTypeDescription(type: String?): String = when (type) {
    Profile.TYPE_M3U -> tr("URL, файл от устройството или текст")
    Profile.TYPE_XTREAM -> tr("Сървър, потребител и парола")
    else -> tr("Портал и MAC адрес")
}

/** Shared modal surface styling. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(26.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .background(Color(0xF5121218), shape)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape),
        content = content
    )
}

/** Bottom padding helper so lazy grids clear the mini player / nav bar. */
fun gridPadding(horizontal: Dp = 28.dp, bottom: Dp = 110.dp) = PaddingValues(start = horizontal, end = horizontal, top = 12.dp, bottom = bottom)
