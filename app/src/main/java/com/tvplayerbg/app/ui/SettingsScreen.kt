package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.tr
import com.tvplayerbg.app.util.trf
import com.tvplayerbg.app.util.AppText
import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.tvplayerbg.app.AppController
import com.tvplayerbg.app.model.Category
import com.tvplayerbg.app.util.StorageAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsSection(val icon: ImageVector, private val labelBg: String, private val eyebrowBg: String, private val descriptionBg: String) {
    PLAYBACK(Icons.Rounded.PlayArrow, "Възпроизвеждане", "ПЛЕЙЪР", "Буфер, картина и автоматично пускане"),
    INTERFACE(Icons.Rounded.Palette, "Интерфейс", "ИЗГЛЕД", "Номера, език и визуален стил"),
    DATA(Icons.Rounded.Storage, "Данни", "СЪХРАНЕНИЕ", "История, кеш и локални данни"),
    ABOUT(Icons.Rounded.Info, "Относно", "TVPLAYERBG", "Версия, характеристики и информация");

    /** Read at composition time so the labels follow live language changes. */
    val label: String get() = tr(labelBg)
    val eyebrow: String get() = tr(eyebrowBg)
    val description: String get() = tr(descriptionBg)
}

@Composable
fun SettingsScreen(controller: AppController, wide: Boolean, modifier: Modifier = Modifier) {
    val startAtData = remember { controller.consumeSettingsStart() }
    var section by remember { mutableStateOf(if (startAtData) SettingsSection.DATA else SettingsSection.PLAYBACK) }

    Box(modifier.fillMaxSize().background(Palette.Bg)) {
        Box(
            Modifier.fillMaxWidth().height(320.dp).background(
                Brush.radialGradient(
                    listOf(Palette.Blue.copy(alpha = 0.18f), Palette.Violet.copy(alpha = 0.08f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(280f, -80f),
                    radius = 1000f
                )
            )
        )
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val phone = maxWidth < 700.dp
            val hp = if (phone) 20.dp else 48.dp
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth().padding(start = hp, end = hp, top = if (phone) 14.dp else 30.dp, bottom = 8.dp)) {
                    Text(tr("НАСТРОЙКИ"), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, fontSize = if (phone) 10.sp else 11.sp), color = Palette.Cyan)
                    Spacer(Modifier.height(5.dp))
                    Text(tr("Настройки"), style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold, fontSize = if (phone) 27.sp else 36.sp, lineHeight = if (phone) 32.sp else 42.sp, letterSpacing = (-0.6).sp), color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    Text(tr("Настройте TVPlayerBG според вашия екран и връзка"), style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (phone) 12.5.sp else 14.sp), color = Palette.TextSecondary)
                }

                if (phone) {
                    // Compact horizontal section tabs.
                    androidx.compose.foundation.lazy.LazyRow(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = hp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        items(SettingsSection.entries.size) { index ->
                            val s = SettingsSection.entries[index]
                            CategoryChip(s.label, null, section == s) { section = s }
                        }
                    }
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = hp, end = hp, top = 8.dp, bottom = 120.dp)
                    ) {
                        SettingsDetail(controller, section, phone = true)
                    }
                } else {
                    Row(Modifier.fillMaxSize().padding(start = hp, end = hp, top = 16.dp, bottom = 28.dp)) {
                        // Arc-style settings rail.
                        Column(Modifier.width(252.dp).fillMaxHeight().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SettingsSection.entries.forEach { s ->
                                SettingsRailItem(s.label, s.icon, section == s) { section = s }
                            }
                            Spacer(Modifier.weight(1f))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.035f), RoundedCornerShape(16.dp))
                                    .border(1.dp, Palette.StrokeSoft, RoundedCornerShape(16.dp))
                                    .padding(14.dp)
                            ) {
                                Column {
                                    GlowWordmark(fontSize = 17.sp, glow = 0.65f, letterSpacing = (-0.6).sp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(trf("Версия {0}", controller.appVersion()), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = Palette.TextSecondary)
                                }
                            }
                        }
                        Spacer(Modifier.width(36.dp))
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(end = 8.dp, bottom = 20.dp)
                        ) {
                            SettingsDetail(controller, section, phone = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRailItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val bg by animateColorAsState(
        when {
            focused -> Color(0xFF1E1E27)
            selected -> Color(0xFF15151C)
            else -> Color.Transparent
        },
        tween(140), label = "railBg"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(bg)
            .border(
                if (focused) 2.dp else if (selected) 1.dp else 0.dp,
                when {
                    focused -> Color.White
                    selected -> Color.White.copy(alpha = 0.30f)
                    else -> Color.Transparent
                },
                shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (focused || selected) Color.White else Palette.TextSecondary, modifier = Modifier.size(21.dp))
        Text(label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, fontSize = 15.sp), color = if (focused || selected) Color.White else Palette.TextSecondary)
    }
}

@Composable
private fun SettingsDetail(controller: AppController, section: SettingsSection, phone: Boolean) {
    Column(Modifier.fillMaxWidth().widthIn(max = 980.dp)) {
        Text(section.eyebrow, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, fontSize = 10.sp), color = Palette.Cyan)
        Spacer(Modifier.height(4.dp))
        Text(section.label, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, fontSize = if (phone) 23.sp else 28.sp), color = Color.White)
        Spacer(Modifier.height(3.dp))
        Text(section.description, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = Palette.TextSecondary)
        Spacer(Modifier.height(18.dp))

        when (section) {
            SettingsSection.PLAYBACK -> PlaybackSettings(controller)
            SettingsSection.INTERFACE -> InterfaceSettings(controller)
            SettingsSection.DATA -> DataSettings(controller)
            SettingsSection.ABOUT -> AboutSettings(controller)
        }
    }
}

@Composable
private fun SettingsCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    GlassPanel(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp)).border(1.dp, Palette.StrokeSoft, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp), color = Color.White)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp), color = Palette.TextSecondary)
        }
        Spacer(Modifier.width(14.dp))
        trailing()
    }
}

@Composable
private fun CardDivider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Palette.StrokeSoft))
}

@Composable
private fun PlaybackSettings(controller: AppController) {
    // Playback engine: ExoPlayer, mpv (FFmpeg) or automatic fallback for 4K / HEVC / AC-3 streams.
    SettingsCard {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).background(Palette.Cyan.copy(alpha = 0.10f), RoundedCornerShape(12.dp)).border(1.dp, Palette.Cyan.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Двигател за възпроизвеждане"), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp), color = Color.White)
                    Text(
                        tr("ExoPlayer е най-бърз. MPV използва FFmpeg и възпроизвежда 4K HEVC 10-bit, AV1, VP9, AC-3, E-AC-3 и DTS, които ExoPlayer не поддържа на някои устройства."),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                        color = Palette.TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OptionPill(tr("Автоматично"), "Exo → MPV", controller.playbackEngineState == "auto", Modifier.weight(1f)) { controller.setPlaybackEngine("auto") }
                OptionPill("ExoPlayer", tr("само Exo"), controller.playbackEngineState == "exo", Modifier.weight(1f)) { controller.setPlaybackEngine("exo") }
                OptionPill("MPV", tr("4K / всички"), controller.playbackEngineState == "mpv", Modifier.weight(1f)) { controller.setPlaybackEngine("mpv") }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when (controller.playbackEngineState) {
                    "mpv" -> tr("Всички канали се пускат през MPV. Най-добра съвместимост с 4K и нестандартни аудио формати.")
                    "exo" -> tr("Само ExoPlayer. Ако даден канал не тръгне, натиснете „Пусни с MPV“ върху съобщението за грешка.")
                    else -> tr("При неподдържан аудио или видео формат ExoPlayer автоматично предава потока на MPV, без да излизате от канала.")
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                color = Palette.TextTertiary
            )
        }
    }
    Spacer(Modifier.height(14.dp))

    // Buffer profile.
    SettingsCard {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp)).border(1.dp, Palette.StrokeSoft, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Буфер на потока"), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp), color = Color.White)
                    Text(tr("По-голям буфер помага при нестабилна връзка, по-малък ускорява превключването."), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp), color = Palette.TextSecondary)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OptionPill(tr("Нисък"), tr("1.2 сек"), controller.bufferMsState == 1200, Modifier.weight(1f)) { controller.setBufferMs(1200) }
                OptionPill(tr("Стандартен"), tr("1.8 сек"), controller.bufferMsState == 1800, Modifier.weight(1f)) { controller.setBufferMs(1800) }
                OptionPill(tr("Висок"), tr("3.2 сек"), controller.bufferMsState == 3200, Modifier.weight(1f)) { controller.setBufferMs(3200) }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                tr("Промяната на буфера засяга новите потоци и влиза напълно в сила след следващо стартиране."),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = Palette.TextTertiary
            )
        }
    }
    Spacer(Modifier.height(14.dp))

    // Aspect ratio.
    SettingsCard {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp)).border(1.dp, Palette.StrokeSoft, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = Color(0xFFB18CFF), modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Режим на картината"), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp), color = Color.White)
                    Text(tr("Как видео потокът да се показва в hero плейъра и на цял екран."), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp), color = Palette.TextSecondary)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OptionPill(tr("Побиране"), tr("цялата картина"), controller.aspectMode() == 0, Modifier.weight(1f)) { controller.setAspect(0) }
                OptionPill(tr("Разтягане"), tr("за цял екран"), controller.aspectMode() == 1, Modifier.weight(1f)) { controller.setAspect(1) }
                OptionPill(tr("Пълно"), tr("без черни ленти"), controller.aspectMode() == 2, Modifier.weight(1f)) { controller.setAspect(2) }
            }
        }
    }
    Spacer(Modifier.height(14.dp))

    SettingsCard {
        SettingRow(
            icon = Icons.Rounded.PlayArrow,
            title = tr("Автоматично пускане"),
            subtitle = tr("Пусни последно гледания канал веднага при стартиране")
        ) {
            ArcToggle(controller.autoPlayLastState) { controller.setAutoPlayLast(it) }
        }
    }
    Spacer(Modifier.height(14.dp))

    GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(18.dp))
            Text(
                tr("Съвет: бутонът за режим на картината е до контролите на плейъра — можете да сменяте режима и по време на гледане."),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                color = Palette.TextSecondary
            )
        }
    }
}

@Composable
private fun InterfaceSettings(controller: AppController) {
    val context = LocalContext.current
    SettingsCard {
        SettingRow(
            icon = Icons.Rounded.Tag,
            title = tr("Номера на каналите"),
            subtitle = tr("Показвай номерата в списъците и в началния екран")
        ) {
            ArcToggle(controller.showNumbersState) { controller.setShowNumbers(it) }
        }
        CardDivider()
        SettingRow(
            icon = Icons.Rounded.Palette,
            title = tr("Тема"),
            subtitle = tr("Тъмна • Arc стил с неонови акценти")
        ) {
            Tag(tr("Тъмна"), color = Palette.Cyan)
        }
    }
    Spacer(Modifier.height(14.dp))

    // Interface language: Bulgarian or English, applied live and remembered.
    SettingsCard {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).background(Palette.Cyan.copy(alpha = 0.10f), RoundedCornerShape(12.dp)).border(1.dp, Palette.Cyan.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Език"), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp), color = Color.White)
                    Text(
                        tr("Изберете езика на интерфейса на приложението"),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                        color = Palette.TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OptionPill("Български", "BG", !AppText.english, Modifier.weight(1f)) { AppText.setEnglish(context, false) }
                OptionPill("English", "EN", AppText.english, Modifier.weight(1f)) { AppText.setEnglish(context, true) }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                tr("Промяната се прилага веднага и се запазва за следващото стартиране."),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = Palette.TextTertiary
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandMark(86.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                GlowWordmark(fontSize = 27.sp, glow = 0.85f, letterSpacing = (-0.9).sp)
                Spacer(Modifier.height(5.dp))
                Text(
                    tr("Модерният интерфейс на TVPlayerBG е вдъхновен от Nuvio Arc: тъмна сцена, плаваща навигация, hero изглед и неоново сияние около логото."),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                    color = Palette.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun FileAccessCard(controller: AppController) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val granted = remember(tick) { StorageAccess.hasFileAccess(context) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .background(Palette.Cyan.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                        .border(1.dp, Palette.Cyan.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Достъп до файлове"), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp), color = Color.White)
                    Text(
                        tr("За избор на локален M3U файл от паметта на устройството (важно за Amazon Fire TV и TV кутии без файлов мениджър)."),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                        color = Palette.TextSecondary
                    )
                }
                Spacer(Modifier.width(10.dp))
                Tag(if (granted) tr("РАЗРЕШЕНО") else tr("НЕ Е РАЗРЕШЕНО"), color = if (granted) Palette.Green else Palette.Amber)
            }
            Spacer(Modifier.height(12.dp))
            if (granted) {
                Text(
                    tr("TVPlayerBG има достъп до файловете. При „Избери M3U файл от устройството“ ще се отвори системният избор или вграденият преглед на папки."),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                    color = Palette.TextSecondary
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryPill(
                        text = if (android.os.Build.VERSION.SDK_INT >= 30) tr("Разреши достъп до файлове") else tr("Разреши достъп"),
                        icon = Icons.Rounded.FolderOpen,
                        onClick = {
                            if (android.os.Build.VERSION.SDK_INT >= 30) {
                                if (!StorageAccess.openAccessSettings(context)) permission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                            } else {
                                permission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                            }
                        },
                        height = 42.dp
                    )
                    GhostPill(tr("Провери отново"), Icons.Rounded.Refresh, { tick++ }, height = 42.dp)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("Android не дава достъп до файлове автоматично при инсталиране — разрешете го оттук. Без него локалният M3U файл може да не е достъпен."),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = Palette.TextTertiary
                )
            }
        }
    }
}

@Composable
private fun RecordingsCard(controller: AppController) {
    val files = controller.recordings()
    GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .background(Palette.Live.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .border(1.dp, Palette.Live.copy(alpha = 0.30f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Записи (DVR)"), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp), color = Color.White)
                    Text(
                        tr("Записани предавания на устройството. На цял екран натиснете „Запис“, за да запишете текущия канал, и „Спри записа“, за да го запазите."),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                        color = Palette.TextSecondary
                    )
                }
            }
            if (files.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    tr("Още няма записи."),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = Palette.TextTertiary
                )
            } else {
                Spacer(Modifier.height(10.dp))
                files.take(8).forEach { file ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                file.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                                color = Color.White,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Text(
                                "${(file.length() / (1024L * 1024L)).coerceAtLeast(1L)} MB",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = Palette.TextSecondary,
                                maxLines = 1
                            )
                        }
                        GhostPill(tr("Пусни"), Icons.Rounded.PlayArrow, { controller.playRecording(file) }, height = 36.dp)
                        GhostPill(tr("Изтрий"), Icons.Rounded.Delete, { controller.deleteRecording(file) }, height = 36.dp, tint = Color(0xFFFF8A8A))
                    }
                }
            }
        }
    }
}

@Composable
private fun DataSettings(controller: AppController) {
    FileAccessCard(controller)
    Spacer(Modifier.height(14.dp))
    EpgGuideCard(controller)
    Spacer(Modifier.height(14.dp))
    RecordingsCard(controller)
    Spacer(Modifier.height(14.dp))
    SettingsCard {
        SettingRow(
            icon = Icons.Rounded.History,
            title = tr("История на гледането"),
            subtitle = if (controller.recents.isEmpty()) tr("Още няма гледани канали") else trf("{0} последно гледани канала в „Продължи гледането“", controller.recents.size)
        ) {
            GhostPill(tr("Изчисти"), Icons.Rounded.DeleteSweep, { controller.clearRecents() }, height = 40.dp)
        }
        CardDivider()
        SettingRow(
            icon = Icons.Rounded.SdStorage,
            title = tr("Кеш на източниците и EPG"),
            subtitle = trf("Кеширани канали: {0}  •  Източници: {1}", controller.channels.size, controller.profiles.size)
        ) {
            GhostPill(tr("Изчисти кеша"), Icons.Rounded.Refresh, { controller.clearAllCaches() }, height = 40.dp)
        }
        CardDivider()
        SettingRow(
            icon = Icons.Rounded.LiveTv,
            title = tr("Активен източник"),
            subtitle = controller.activeProfile?.let { "${it.displayName()}  •  ${profileTypeLabel(it.type)}" } ?: tr("Няма избран източник")
        ) {
            GhostPill(tr("Смени"), Icons.Rounded.ChevronRight, { controller.selectTab(com.tvplayerbg.app.AppTab.SOURCES) }, height = 40.dp)
        }
    }
    Spacer(Modifier.height(14.dp))
    GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.SdStorage, contentDescription = null, tint = Palette.Green, modifier = Modifier.size(18.dp))
            Text(
                tr("Всички източници, пароли, любими канали и история се пазят само на това устройство. TVPlayerBG не изпраща данни към външни сървъри."),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                color = Palette.TextSecondary
            )
        }
    }
}

@Composable
private fun EpgGuideCard(controller: AppController) {
    var url by remember(controller.defaultEpgState) { mutableStateOf(controller.defaultEpgState) }
    var fieldError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEpgFilePicker by remember { mutableStateOf(false) }

    fun saveEpg(reload: Boolean) {
        val clean = url.trim()
        if (clean.isNotEmpty() && !Regex("^(https?|file)://", RegexOption.IGNORE_CASE).containsMatchIn(clean)) {
            fieldError = tr("EPG адресът трябва да започва с http://, https:// или file:// (локален файл).")
            return
        }
        fieldError = null
        controller.setDefaultEpg(clean)
        if (reload) {
            controller.refreshEpg()
        } else if (clean.isEmpty()) {
            controller.showToast(tr("EPG гайдът по подразбиране е изчистен"))
        }
    }

    val epgSystemPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val picked = withContext(Dispatchers.IO) { StorageAccess.importEpgFile(context, uri, null, null) }
            if (picked.first != null) {
                url = picked.first!!
                fieldError = null
                saveEpg(reload = true)
            } else {
                fieldError = picked.second
            }
        }
    }

    fun openEpgFilePicker() {
        fieldError = null
        if (!StorageAccess.hasSystemPicker(context)) {
            showEpgFilePicker = true
            return
        }
        try {
            epgSystemPicker.launch(arrayOf("*/*"))
        } catch (_: Throwable) {
            showEpgFilePicker = true
        }
    }

    GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).background(Palette.Cyan.copy(alpha = 0.10f), RoundedCornerShape(12.dp)).border(1.dp, Palette.Cyan.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("EPG гид"), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp), color = Color.White)
                    Text(
                        tr("XMLTV адрес (.xml или .xml.gz) за телевизионната програма. Може да зададете и индивидуален EPG гид за всеки източник при добавяне или редактиране."),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                        color = Palette.TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            ArcField(
                label = tr("EPG гид по подразбиране (URL)"),
                value = url,
                onValueChange = { url = it; fieldError = null },
                placeholder = tr("https://example.com/epg.xml или epg.xml.gz"),
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = controller.activeEpgHint(),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = Palette.TextTertiary
            )
            val problem = fieldError ?: controller.epgError
            if (problem != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Palette.Live.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                        .border(1.dp, Palette.Live.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(17.dp))
                    Text(problem, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = Color(0xFFFFB4BA))
                }
            }
            controller.epgStatus?.let { status ->
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Palette.Green, modifier = Modifier.size(16.dp))
                    Text(status, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = Palette.Green)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (controller.epgLoading) Color(0xFFD8D8DE) else Color(0xFFF2F2F5))
                        .focusClick(enabled = !controller.epgLoading) { saveEpg(reload = true) }
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (controller.epgLoading) {
                        androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(17.dp), color = Color(0xFF08080C), strokeWidth = 2.dp, trackColor = Color.Black.copy(alpha = 0.12f))
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, tint = Color(0xFF08080C), modifier = Modifier.size(18.dp))
                    }
                    Text(
                        if (controller.epgLoading) tr("Зареждане на EPG…") else tr("Запази и зареди EPG"),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                        color = Color(0xFF08080C),
                        maxLines = 1
                    )
                }
                GhostPill(tr("Обнови гайда"), Icons.Rounded.Refresh, { controller.refreshEpg() }, height = 44.dp)
            }
            Spacer(Modifier.height(10.dp))
            GhostPill(tr("Избери EPG файл от устройството"), Icons.Rounded.CalendarMonth, { openEpgFilePicker() }, height = 42.dp, tint = Palette.Cyan)
        }
    }
    if (showEpgFilePicker) {
        Dialog(
            onDismissRequest = { showEpgFilePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            LocalFilePicker(
                title = tr("Избери EPG файл"),
                kind = "epg",
                onDismiss = { showEpgFilePicker = false },
                onPicked = { _, _, _ -> },
                onPickedFile = { file, name ->
                    scope.launch {
                        val picked = withContext(Dispatchers.IO) { StorageAccess.importEpgFile(context, null, file, name) }
                        if (picked.first != null) {
                            url = picked.first!!
                            fieldError = null
                            showEpgFilePicker = false
                            saveEpg(reload = true)
                        } else {
                            fieldError = picked.second
                            showEpgFilePicker = false
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun AboutSettings(controller: AppController) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark(120.dp)
            Spacer(Modifier.height(4.dp))
            GlowWordmark(fontSize = 38.sp, glow = 1.05f, animated = false, letterSpacing = (-1.2).sp)
            Spacer(Modifier.height(8.dp))
            Text(
                tr("IPTV ПЛЕЙЪР ЗА БЪЛГАРИЯ"),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 2.2.sp, fontSize = 10.5.sp),
                color = Palette.Cyan
            )
            Spacer(Modifier.height(16.dp))
            Text(
                tr("TVPlayerBG е бърз и красив IPTV плейър за вашите M3U плейлисти, MAG Stalker портали и Xtream Codes акаунти. Изберете канал и той се възпроизвежда директно в началния екран — с EPG програма, любими, история и мини плейър."),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 22.sp),
                color = Palette.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 620.dp)
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag(trf("Версия {0}", controller.appVersion()), color = Palette.Cyan)
                Tag("M3U / M3U8", color = Palette.TextSecondary)
                Tag("MAG STALKER", color = Palette.TextSecondary)
                Tag("XTREAM CODES", color = Palette.TextSecondary)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    SettingsCard {
        SettingRow(
            icon = Icons.Rounded.Settings,
            title = "TVPlayerBG",
            subtitle = tr("Вдъхновен от модерния интерфейс на Nuvio Arc. Икони: Material Icons. Шрифтове: DM Sans и Montserrat (SIL OFL).")
        ) {
            Text("1.0", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Palette.TextTertiary)
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(
        tr("Приложението не съдържа вградени канали или плейлисти. Вие добавяте свои собствени източници и носите отговорност за съдържанието, което гледате."),
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
        color = Palette.TextTertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    )
}

@Composable
private fun OptionPill(title: String, subtitle: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val bg by animateColorAsState(
        when {
            selected -> Color.White
            focused -> Color(0xFF22222C)
            else -> Color(0xFF0C0C11)
        },
        tween(140), label = "optionBg"
    )
    val fg = if (selected) Color(0xFF08080C) else Color.White
    Column(
        modifier = modifier
            .height(62.dp)
            .clip(shape)
            .background(bg)
            .border(if (focused) 2.dp else 1.dp, when { focused -> Color.White; selected -> Color.White; else -> Palette.Stroke }, shape)
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp), color = fg, maxLines = 1)
        Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = if (selected) Color(0xFF08080C).copy(alpha = 0.60f) else Palette.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ArcToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val offset by animateDpAsState(if (checked) 24.dp else 3.dp, tween(150), label = "toggleOffset")
    val track by animateColorAsState(if (checked) Palette.Cyan else Color(0xFF2A2A34), tween(150), label = "toggleTrack")
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, tween(120), label = "toggleScale")
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .width(50.dp)
            .height(29.dp)
            .clip(RoundedCornerShape(50))
            .background(track)
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
            .focusClickable(onClick = { onChange(!checked) }) { focused = it }
    ) {
        Box(
            Modifier
                .padding(top = 3.dp)
                .padding(start = offset)
                .size(23.dp)
                .background(if (checked) Color(0xFF061318) else Color.White, CircleShape)
        )
    }
}
