package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.trf
import com.tvplayerbg.app.util.tr
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tvplayerbg.app.AppController
import com.tvplayerbg.app.AppTab
import com.tvplayerbg.app.util.StorageAccess
import com.tvplayerbg.app.model.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PickedM3u(
    val text: String = "",
    val name: String = "",
    val size: Long = 0L,
    val error: String? = null
)

/** Reads a user-picked M3U file off the main thread (SAF content URI, up to 32 MB). */
private fun readPickedM3u(context: Context, uri: Uri): PickedM3u {
    return try {
        val resolver = context.contentResolver
        var displayName = "playlist.m3u"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && !cursor.isNull(index)) displayName = cursor.getString(index) ?: displayName
            }
        }
        val maxBytes = 32L * 1024L * 1024L
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(32 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxBytes) throw IllegalStateException("too_large")
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        } ?: throw IllegalStateException("unreadable")
        var text = String(bytes, Charsets.UTF_8)
        if (text.startsWith("\uFEFF")) text = text.substring(1)
        if (!text.trimStart().startsWith("#EXTM3U") && !text.contains("#EXTINF")) {
            return PickedM3u(error = tr("Файлът не изглежда да е M3U плейлист (липсва #EXTM3U или #EXTINF)."))
        }
        PickedM3u(text = text, name = displayName, size = bytes.size.toLong())
    } catch (e: Exception) {
        PickedM3u(
            error = when (e.message) {
                "too_large" -> tr("Файлът е твърде голям (максимум 32 MB).")
                else -> tr("Файлът не можа да бъде прочетен. Опитайте с друг файл.")
            }
        )
    } catch (e: OutOfMemoryError) {
        PickedM3u(error = tr("Файлът е твърде голям за това устройство."))
    }
}

// ---------------------------------------------------------------- sources screen

@Composable
fun SourcesScreen(controller: AppController, wide: Boolean, modifier: Modifier = Modifier) {
    val profiles = controller.profiles
    var deleteCandidate by remember { mutableStateOf<Profile?>(null) }

    Box(modifier.fillMaxSize().background(Palette.Bg)) {
        Box(
            Modifier.fillMaxWidth().height(320.dp).background(
                Brush.radialGradient(
                    listOf(Color(0xFF3DE0B0).copy(alpha = 0.12f), Palette.Blue.copy(alpha = 0.10f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(240f, -60f),
                    radius = 1000f
                )
            )
        )
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val phone = maxWidth < 700.dp
            val hp = if (phone) 20.dp else 48.dp
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = hp, end = hp, top = if (phone) 14.dp else 30.dp, bottom = 120.dp)
            ) {
                item(key = "sources-header") {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("ИЗТОЧНИЦИ"), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, fontSize = if (phone) 10.sp else 11.sp), color = Color(0xFF3DE0B0))
                            Spacer(Modifier.height(5.dp))
                            Text(tr("Вашите източници"), style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold, fontSize = if (phone) 27.sp else 36.sp, lineHeight = if (phone) 32.sp else 42.sp, letterSpacing = (-0.6).sp), color = Color.White)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                tr("Плейлисти, MAG портали и Xtream Codes акаунти на едно място"),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (phone) 12.5.sp else 14.sp),
                                color = Palette.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!phone) {
                            Spacer(Modifier.width(16.dp))
                            PrimaryPill(tr("Добави източник"), Icons.Rounded.Add, { controller.openAddSource(Profile.TYPE_M3U) }, height = 46.dp)
                        }
                    }
                    Spacer(Modifier.height(if (phone) 16.dp else 22.dp))
                }

                if (profiles.isEmpty()) {
                    item(key = "sources-empty") {
                        GlassPanel(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(64.dp).background(Color.White.copy(alpha = 0.05f), CircleShape).border(1.dp, Palette.Stroke, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = Color(0xFF3DE0B0), modifier = Modifier.size(30.dp))
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(tr("Още няма добавени източници"), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp), color = Color.White)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    tr("Изберете тип по-долу и свържете своя плейлист или портал. Всичко остава само на това устройство."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Palette.TextSecondary,
                                    modifier = Modifier.widthIn(max = 520.dp)
                                )
                            }
                        }
                    }
                } else {
                    items(profiles.size, key = { "profile-${profiles[it].id}" }) { index ->
                        val p = profiles[index]
                        ProfileCard(
                            profile = p,
                            active = controller.activeProfile?.id == p.id,
                            channelCount = if (controller.activeProfile?.id == p.id) controller.channels.size else null,
                            onUse = { controller.useProfile(p) },
                            onRefresh = {
                                controller.refreshChannels(true)
                                controller.showToast(tr("Обновяване на източника…"))
                            },
                            onEdit = { controller.openEditSource(p) },
                            onDelete = { deleteCandidate = p },
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    item(key = "sources-spacer") { Spacer(Modifier.height(12.dp)) }
                }

                item(key = "sources-add") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            tr("ДОБАВИ НОВ ИЗТОЧНИК"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, fontSize = 11.sp),
                            color = Palette.TextSecondary
                        )
                        Box(Modifier.weight(1f).height(1.dp).background(Palette.StrokeSoft))
                    }
                    Spacer(Modifier.height(14.dp))
                    if (phone) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SourceTypeCard(Profile.TYPE_M3U, compact = true, onClick = { controller.openAddSource(Profile.TYPE_M3U) })
                            SourceTypeCard(Profile.TYPE_STALKER, compact = true, onClick = { controller.openAddSource(Profile.TYPE_STALKER) })
                            SourceTypeCard(Profile.TYPE_XTREAM, compact = true, onClick = { controller.openAddSource(Profile.TYPE_XTREAM) })
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                            SourceTypeCard(Profile.TYPE_M3U, compact = false, onClick = { controller.openAddSource(Profile.TYPE_M3U) }, modifier = Modifier.weight(1f))
                            SourceTypeCard(Profile.TYPE_STALKER, compact = false, onClick = { controller.openAddSource(Profile.TYPE_STALKER) }, modifier = Modifier.weight(1f))
                            SourceTypeCard(Profile.TYPE_XTREAM, compact = false, onClick = { controller.openAddSource(Profile.TYPE_XTREAM) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    deleteCandidate?.let { profile ->
        DeleteSourceDialog(
            profile = profile,
            onDismiss = { deleteCandidate = null },
            onConfirm = {
                deleteCandidate = null
                controller.deleteProfile(profile)
                controller.showToast(tr("Източникът е изтрит"))
            }
        )
    }
}

@Composable
private fun ProfileCard(
    profile: Profile,
    active: Boolean,
    channelCount: Int?,
    onUse: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val accent = when (profile.type) {
        Profile.TYPE_M3U -> Palette.Cyan
        Profile.TYPE_XTREAM -> Color(0xFFB18CFF)
        else -> Color(0xFF3DE0B0)
    }
    val shape = RoundedCornerShape(20.dp)
    val icon: ImageVector = when (profile.type) {
        Profile.TYPE_M3U -> Icons.Rounded.LiveTv
        else -> Icons.Rounded.Dns
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) Palette.SurfaceHigh else Palette.SurfaceGlass)
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White.copy(alpha = 0.85f) else if (active) accent.copy(alpha = 0.35f) else Palette.Stroke, shape)
            .onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.10f))))
                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    profile.displayName(),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 19.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Tag(profileTypeLabel(profile.type), color = accent)
                if (active) {
                    Row(
                        modifier = Modifier
                            .background(Palette.Green.copy(alpha = 0.12f), RoundedCornerShape(50))
                            .border(1.dp, Palette.Green.copy(alpha = 0.35f), RoundedCornerShape(50))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(Modifier.size(5.dp).background(Palette.Green, CircleShape))
                        Text(tr("АКТИВЕН"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, letterSpacing = 0.7.sp), color = Palette.Green)
                    }
                }
                
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = profileSummary(profile),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = Palette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (active && channelCount != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = trf("{0} канала в активния източник", channelCount),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    color = accent
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!active) {
                GhostPill(tr("Използвай"), Icons.Rounded.CheckCircle, onUse, height = 40.dp)
            } else {
                GhostPill(tr("Обнови"), Icons.Rounded.Refresh, onRefresh, height = 40.dp)
            }
            CircleIconButton(Icons.Rounded.Edit, tr("Редактирай"), onEdit, size = 40.dp, iconSize = 18.dp, background = Color(0xFF121218), borderColor = Palette.Stroke)
            CircleIconButton(Icons.Rounded.Delete, tr("Изтрий"), onDelete, size = 40.dp, iconSize = 18.dp, tint = Color(0xFFFF8A92), background = Color(0xFF121218), borderColor = Palette.Stroke)
        }
    }
}

private fun profileSummary(p: Profile): String {
    return when {
        p.isM3u() && !p.localPlaylist.isNullOrBlank() -> trf("M3U файл от устройството  •  {0}", p.localPlaylistName?.ifBlank { "playlist.m3u" } ?: "playlist.m3u")
        p.isM3u() && p.url.isNullOrBlank() && !p.playlistText.isNullOrBlank() -> trf("Поставен M3U текст  •  {0} канала", p.playlistText!!.lineSequence().count { it.trim().startsWith("#EXTINF") })
        p.isXtream() -> trf("{0}  •  потребител {1}", hostOf(p.url), p.username.orEmpty().ifBlank { "—" })
        p.isStalker() -> "${hostOf(p.url)}  •  MAC ${maskMac(p.mac)}"
        else -> hostOf(p.url)
    }
}

private fun hostOf(url: String?): String {
    if (url.isNullOrBlank()) return "—"
    return try {
        val uri = Uri.parse(url.trim())
        val host = uri.host ?: return url.trim().take(60)
        val port = if (uri.port > 0) ":${uri.port}" else ""
        val path = uri.path?.takeIf { it.isNotBlank() && it != "/" }.orEmpty()
        (host + port + path).take(64)
    } catch (_: Exception) {
        url.trim().take(60)
    }
}

private fun maskMac(mac: String?): String {
    val m = mac?.trim().orEmpty()
    return if (m.length >= 8) m.take(8) + ":XX:XX:XX" else m.ifBlank { "—" }
}

@Composable
private fun DeleteSourceDialog(profile: Profile, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC020204))
                .focusClickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            GlassPanel(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .focusClickable(onClick = {}),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(26.dp)) {
                    Box(
                        Modifier.size(54.dp).background(Palette.Live.copy(alpha = 0.12f), RoundedCornerShape(16.dp)).border(1.dp, Palette.Live.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(tr("Изтриване на източник?"), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp), color = Color.White)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        trf("„{0}“ и неговият кеш ще бъдат премахнати от устройството. Любимите канали и историята за този източник също се изтриват.", profile.displayName()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextSecondary
                    )
                    Spacer(Modifier.height(22.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                        GhostPill(tr("Отказ"), null, onDismiss, height = 44.dp)
                        Row(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Palette.Live)
                                .focusClickable(onClick = onConfirm)
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(tr("Изтрий"), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- add / edit dialog

@Composable
fun AddSourceDialog(controller: AppController) {
    val editing = controller.editingProfile
    var type by remember(editing?.id) { mutableStateOf(controller.addSourceInitialType) }
    var name by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
    var url by remember(editing?.id) { mutableStateOf(editing?.url.orEmpty()) }
    val existingFileContent = remember(editing?.id) {
        if (editing != null && editing.isM3u() && !editing.localPlaylist.isNullOrBlank()) controller.readLocalPlaylist(editing) else ""
    }
    var playlistText by remember(editing?.id) { mutableStateOf(editing?.playlistText.orEmpty()) }
    var pickedFileText by remember(editing?.id) { mutableStateOf(existingFileContent) }
    var pickedFileName by remember(editing?.id) {
        mutableStateOf(
            if (existingFileContent.isNotEmpty()) editing?.localPlaylistName?.ifBlank { "playlist.m3u" } ?: "playlist.m3u" else null
        )
    }
    var pickedFileSize by remember(editing?.id) { mutableStateOf(existingFileContent.toByteArray(Charsets.UTF_8).size.toLong()) }
    var fileError by remember { mutableStateOf<String?>(null) }
    // Built-in file browser (used when the device has no system document picker, e.g. Fire TV).
    var showLocalPicker by remember { mutableStateOf(false) }
    // Local EPG file picker (XMLTV .xml / .xml.gz from device storage).
    var showEpgPicker by remember { mutableStateOf(false) }
    var epgPickedName by remember(editing?.id) { mutableStateOf<String?>(null) }
    var epgError by remember { mutableStateOf<String?>(null) }
    var mac by remember(editing?.id) { mutableStateOf(editing?.mac.orEmpty()) }
    var username by remember(editing?.id) { mutableStateOf(editing?.username.orEmpty()) }
    var password by remember(editing?.id) { mutableStateOf(editing?.password.orEmpty()) }
    var epgUrl by remember(editing?.id) { mutableStateOf(editing?.epgUrl.orEmpty()) }
    var formError by remember(editing?.id) { mutableStateOf<String?>(null) }
    var localBusy by remember(editing?.id) { mutableStateOf(false) }
    val busy = controller.sourceConnecting || localBusy
    val context = LocalContext.current
    val pickerScope = rememberCoroutineScope()

    // Storage picker (SAF): reads an .m3u / .m3u8 file chosen from the device off the
    // main thread and stores its text as the playlist exactly like a pasted M3U.
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        fileError = null
        pickerScope.launch {
            val picked = withContext(Dispatchers.IO) { readPickedM3u(context, uri) }
            if (picked.error != null) {
                fileError = picked.error
            } else {
                pickedFileText = picked.text
                pickedFileName = picked.name.ifBlank { "playlist.m3u" }
                pickedFileSize = picked.size
                playlistText = ""
                fileError = null
                formError = null
            }
        }
    }

    // System document picker for a local EPG file (XMLTV) — falls back to the built-in browser.
    val epgSystemPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        pickerScope.launch {
            val picked = withContext(Dispatchers.IO) { StorageAccess.importEpgFile(context, uri, null, null) }
            if (picked.first != null) {
                epgUrl = picked.first!!
                epgPickedName = tr("EPG файл от устройството")
                epgError = null
                formError = null
            } else {
                epgError = picked.second
            }
        }
    }

    fun openEpgPicker() {
        if (busy) return
        epgError = null
        if (!StorageAccess.hasSystemPicker(context)) {
            showEpgPicker = true
            return
        }
        try {
            epgSystemPicker.launch(arrayOf("*/*"))
        } catch (_: Throwable) {
            showEpgPicker = true
        }
    }

    /**
     * Opens the system document picker when the device has one; otherwise (Amazon Fire TV and some
     * TV boxes without a file manager) opens the built-in file browser. Never crashes when no
     * activity handles the picker intent — falls back to the in-app browser instead.
     */
    fun openFilePicker() {
        if (busy) return
        fileError = null
        if (!StorageAccess.hasSystemPicker(context)) {
            showLocalPicker = true
            return
        }
        try {
            filePicker.launch(arrayOf("*/*"))
        } catch (_: Throwable) {
            showLocalPicker = true
        }
    }

    BackHandler(enabled = !busy) { controller.closeAddSource() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9020204))
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        val phone = maxWidth < 700.dp
        GlassPanel(
            modifier = Modifier
                .padding(horizontal = if (phone) 12.dp else 24.dp, vertical = 12.dp)
                .widthIn(max = 780.dp)
                .fillMaxWidth()
                .heightIn(max = maxHeight - 24.dp),
            shape = RoundedCornerShape(if (phone) 22.dp else 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (phone) 18.dp else 28.dp, vertical = if (phone) 18.dp else 24.dp)
            ) {
                // Header.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(46.dp).background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp)).border(1.dp, Palette.Stroke, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (editing == null) tr("Добави източник") else tr("Редактирай източник"),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = if (phone) 21.sp else 24.sp),
                            color = Color.White
                        )
                        Text(
                            tr("Свържете своя IPTV източник и гледайте веднага"),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = Palette.TextSecondary
                        )
                    }
                    CircleIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = tr("Затвори"),
                        onClick = { controller.closeAddSource() },
                        size = 40.dp,
                        iconSize = 19.dp,
                        enabled = !busy,
                        background = Color(0xFF15151C),
                        borderColor = Palette.Stroke
                    )
                }
                Spacer(Modifier.height(18.dp))

                // Type tabs.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SourceTypeTab("M3U", tr("Плейлист"), Icons.Rounded.LiveTv, Palette.Cyan, type == Profile.TYPE_M3U, enabled = !busy, compact = phone) { type = Profile.TYPE_M3U; formError = null; fileError = null }
                    SourceTypeTab("MAG", tr("Портал"), Icons.Rounded.LiveTv, Color(0xFF3DE0B0), type == Profile.TYPE_STALKER, enabled = !busy, compact = phone) { type = Profile.TYPE_STALKER; formError = null; fileError = null }
                    SourceTypeTab("Xtream", tr("Акаунт"), Icons.Rounded.Dns, Color(0xFFB18CFF), type == Profile.TYPE_XTREAM, enabled = !busy, compact = phone) { type = Profile.TYPE_XTREAM; formError = null; fileError = null }
                }
                Spacer(Modifier.height(18.dp))

                // Form fields.
                ArcField(
                    label = tr("Име (по избор)"),
                    value = name,
                    onValueChange = { name = it },
                    placeholder = when (type) {
                        Profile.TYPE_M3U -> tr("Например: Български плейлист")
                        Profile.TYPE_XTREAM -> tr("Например: Моят Xtream акаунт")
                        else -> tr("Например: Домашен MAG портал")
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))

                when (type) {
                    Profile.TYPE_M3U -> {
                        val pickedName = pickedFileName
                        if (pickedName != null) {
                            // Selected local playlist file (from device storage).
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Palette.Cyan.copy(alpha = 0.08f))
                                    .border(1.dp, Palette.Cyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(44.dp).background(Palette.Cyan.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(23.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        tr("M3U ФАЙЛ ОТ УСТРОЙСТВОТО"),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp, fontSize = 10.sp),
                                        color = Palette.Cyan
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        pickedName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        trf("{0}  •  {1} канала", formatFileSize(pickedFileSize), pickedFileText.lineSequence().count { it.trim().startsWith("#EXTINF") }),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        color = Palette.TextSecondary,
                                        maxLines = 1
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    GhostPill(
                                        tr("Смени"),
                                        Icons.Rounded.FolderOpen,
                                        { openFilePicker() },
                                        height = 38.dp
                                    )
                                    CircleIconButton(
                                        Icons.Rounded.Close,
                                        tr("Премахни файла"),
                                        {
                                            pickedFileText = ""
                                            pickedFileName = null
                                            pickedFileSize = 0L
                                            fileError = null
                                        },
                                        size = 38.dp,
                                        iconSize = 17.dp,
                                        enabled = !busy,
                                        background = Color(0xFF15151C),
                                        borderColor = Palette.Stroke
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                tr("Файлът се използва вместо URL. Можете да го смените или премахнете по всяко време."),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = Palette.TextTertiary
                            )
                        } else {
                            ArcField(
                                label = tr("URL на плейлиста"),
                                value = url,
                                onValueChange = { url = it },
                                placeholder = "https://example.com/playlist.m3u8",
                                enabled = !busy,
                                keyboardType = KeyboardType.Uri,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(12.dp))
                            Column {
                                GhostPill(
                                    tr("Избери M3U файл от устройството"),
                                    Icons.Rounded.FolderOpen,
                                    { openFilePicker() },
                                    height = 44.dp,
                                    tint = Palette.Cyan
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    tr("Файлът се използва вместо URL. Можете също да поставите съдържанието ръчно по-долу."),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                                    color = Palette.TextTertiary
                                )
                            }
                            fileError?.let { message ->
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(16.dp))
                                    Text(message, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = Color(0xFFFFB4BA))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            ArcField(
                                label = tr("M3U текст (по избор)"),
                                value = playlistText,
                                onValueChange = { playlistText = it },
                                placeholder = tr("#EXTM3U\n#EXTINF:-1 tvg-logo=\"https://…\",Канал"),
                                enabled = !busy,
                                singleLine = false,
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        EpgUrlField(
                            epgUrl = epgUrl,
                            onEpgUrlChange = { epgUrl = it },
                            enabled = !busy,
                            placeholder = tr("https://example.com/epg.xml или .xml.gz"),
                            epgPickedName = epgPickedName,
                            epgError = epgError,
                            onPickEpgFile = { openEpgPicker() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Profile.TYPE_STALKER -> {
                        ArcField(
                            label = "Portal URL",
                            value = url,
                            onValueChange = { url = it },
                            placeholder = "http://portal.example.com:8080/c/",
                            enabled = !busy,
                            keyboardType = KeyboardType.Uri,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(14.dp))
                        ArcField(
                            label = tr("MAC адрес"),
                            value = mac,
                            onValueChange = { mac = it.uppercase() },
                            placeholder = "00:1A:79:XX:XX:XX",
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr("Използвайте MAC адреса, който е регистриран във вашия MAG портал."),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = Palette.TextTertiary
                        )
                        Spacer(Modifier.height(12.dp))
                        EpgUrlField(
                            epgUrl = epgUrl,
                            onEpgUrlChange = { epgUrl = it },
                            enabled = !busy,
                            placeholder = tr("Оставете празно за EPG от портала или глобалния гид"),
                            epgPickedName = epgPickedName,
                            epgError = epgError,
                            onPickEpgFile = { openEpgPicker() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    else -> {
                        ArcField(
                            label = tr("Сървър (URL)"),
                            value = url,
                            onValueChange = { url = it },
                            placeholder = "http://server.example.com:8080",
                            enabled = !busy,
                            keyboardType = KeyboardType.Uri,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ArcField(
                                label = tr("Потребителско име"),
                                value = username,
                                onValueChange = { username = it },
                                placeholder = tr("Потребител"),
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            )
                            ArcField(
                                label = tr("Парола"),
                                value = password,
                                onValueChange = { password = it },
                                placeholder = tr("Парола"),
                                enabled = !busy,
                                password = true,
                                imeAction = ImeAction.Done,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        EpgUrlField(
                            epgUrl = epgUrl,
                            onEpgUrlChange = { epgUrl = it },
                            enabled = !busy,
                            placeholder = tr("Оставете празно за EPG от Xtream сървъра"),
                            epgPickedName = epgPickedName,
                            epgError = epgError,
                            onPickEpgFile = { openEpgPicker() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                formError?.let { message ->
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Palette.Live.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                            .border(1.dp, Palette.Live.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(18.dp))
                        Text(message, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = Color(0xFFFFB4BA))
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Palette.Green.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
                    Text(
                        tr("Връзката се осъществява директно от вашето устройство. Данните се пазят само на него."),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = Palette.TextTertiary
                    )
                }
                Spacer(Modifier.height(18.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    GhostPill(tr("Отказ"), null, { controller.closeAddSource() }, height = 46.dp, tint = if (busy) Palette.TextTertiary else Color.White)
                    ConnectButton(
                        busy = busy,
                        label = if (editing == null) tr("Свържи и запази") else if (editing.id == controller.activeProfile?.id) tr("Запази и свържи") else tr("Запази промените"),
                        onClick = {
                            val problem = validateSource(type, url, playlistText, mac, username, password, epgUrl, pickedFileText)
                            if (problem != null) {
                                formError = problem
                                return@ConnectButton
                            }
                            formError = null
                            localBusy = true
                            val profile = buildProfile(editing, type, name, url, playlistText, mac, username, password, epgUrl, pickedFileText, pickedFileName)
                            val makeActive = editing == null || editing.id == controller.activeProfile?.id
                            controller.connectProfile(profile, makeActive) { ok, error ->
                                localBusy = false
                                if (ok) {
                                    controller.closeAddSource()
                                    controller.selectTab(AppTab.HOME)
                                    controller.showToast(if (makeActive) tr("Източникът е свързан успешно") else tr("Промените са запазени"))
                                } else {
                                    formError = error ?: tr("Източникът не можа да бъде свързан.")
                                    controller.sourceConnecting = false
                                }
                            }
                        }
                    )
                }
            }
        }
        // Built-in file browser overlay (Fire TV / devices without a system document picker).
        if (showLocalPicker) {
            LocalFilePicker(
                onDismiss = { showLocalPicker = false },
                onPicked = { text, pickedName, size ->
                    pickedFileText = text
                    pickedFileName = pickedName.ifBlank { "playlist.m3u" }
                    pickedFileSize = size
                    playlistText = ""
                    fileError = null
                    formError = null
                    showLocalPicker = false
                }
            )
        }
        // Built-in file browser in EPG mode (local XMLTV .xml / .xml.gz file).
        if (showEpgPicker) {
            LocalFilePicker(
                title = tr("Избери EPG файл"),
                kind = "epg",
                onDismiss = { showEpgPicker = false },
                onPicked = { _, _, _ -> },
                onPickedFile = { file, pickedName ->
                    pickerScope.launch {
                        val picked = withContext(Dispatchers.IO) { StorageAccess.importEpgFile(context, null, file, pickedName) }
                        if (picked.first != null) {
                            epgUrl = picked.first!!
                            epgPickedName = pickedName
                            epgError = null
                            formError = null
                            showEpgPicker = false
                        } else {
                            epgError = picked.second
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun RowScope.SourceTypeTab(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    enabled: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (compact) 13.dp else 15.dp)
    Row(
        modifier = Modifier
            .weight(1f)
            .height(if (compact) 48.dp else 60.dp)
            .clip(shape)
            .background(if (selected) Color(0xFF1B1B24) else Color(0xFF0C0C11))
            .border(
                if (focused || selected) 1.5.dp else 1.dp,
                when {
                    focused -> Color.White
                    selected -> Color.White.copy(alpha = 0.65f)
                    else -> Palette.Stroke
                },
                shape
            )
            .focusClickable(enabled = enabled, onClick = onClick) { focused = it }
            .padding(horizontal = if (compact) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        Box(
            Modifier.size(if (compact) 24.dp else 32.dp).background(accent.copy(alpha = if (selected) 0.22f else 0.10f), RoundedCornerShape(if (compact) 8.dp else 10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(if (compact) 14.dp else 17.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = if (compact) 13.sp else 14.sp), color = if (enabled) Color.White else Palette.TextTertiary, maxLines = 1)
            if (!compact) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = Palette.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** EPG guide field: URL (XMLTV) or a local .xml / .xml.gz file picked from the device. */
@Composable
private fun EpgUrlField(
    epgUrl: String,
    onEpgUrlChange: (String) -> Unit,
    enabled: Boolean,
    placeholder: String,
    epgPickedName: String?,
    epgError: String?,
    onPickEpgFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        ArcField(
            label = tr("EPG гид (URL или локален файл, по избор)"),
            value = epgUrl,
            onValueChange = onEpgUrlChange,
            placeholder = placeholder,
            enabled = enabled,
            keyboardType = KeyboardType.Uri,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostPill(
                tr("Избери EPG файл от устройството"),
                Icons.Rounded.CalendarMonth,
                onPickEpgFile,
                height = 40.dp,
                tint = if (enabled) Palette.Cyan else Palette.TextTertiary
            )
            if (!epgPickedName.isNullOrBlank()) {
                Text(
                    epgPickedName,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = Palette.Green,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (!epgError.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(16.dp))
                Text(epgError, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = Color(0xFFFFB4BA))
            }
        }
    }
}

@Composable
fun ArcField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    password: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    autoFocus: Boolean = false
) {
    val context = LocalContext.current
    val isTv = remember {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        uiMode == Configuration.UI_MODE_TYPE_TELEVISION || context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
    var focused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var restoreGate by remember { mutableStateOf(false) }
    var reveal by remember { mutableStateOf(false) }
    val inputFocus = remember { FocusRequester() }
    val gateFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(14.dp)
    val active = focused || editing

    // TV / Fire TV: after the on-screen keyboard is dismissed, put D-pad focus back on the field card.
    LaunchedEffect(editing) {
        if (isTv && !editing && restoreGate) {
            restoreGate = false
            delay(60)
            runCatching { gateFocus.requestFocus() }
        }
    }
    // Optional initial focus on the field card (when a dialog opens on TV).
    LaunchedEffect(Unit) {
        if (isTv && autoFocus && enabled) {
            delay(260)
            runCatching { gateFocus.requestFocus() }
        }
    }

    Column(modifier) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp, fontSize = 10.sp),
            color = if (active) Palette.Cyan else Palette.TextSecondary
        )
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth()) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = singleLine,
                minLines = minLines,
                textStyle = TextStyle(
                    fontFamily = DMSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = if (enabled) Color.White else Palette.TextTertiary
                ),
                cursorBrush = SolidColor(Palette.Cyan),
                visualTransformation = if (password && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (password) KeyboardType.Password else keyboardType,
                    imeAction = imeAction
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (isTv) focusManager.clearFocus() },
                    onGo = { if (isTv) focusManager.clearFocus() },
                    onSend = { if (isTv) focusManager.clearFocus() },
                    onSearch = { if (isTv) focusManager.clearFocus() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(inputFocus)
                    // On TV the text field itself cannot take D-pad focus (that is what popped the
                    // keyboard on every focus move). It only becomes focusable while editing.
                    .then(if (isTv) Modifier.focusProperties { canFocus = editing } else Modifier)
                    .onFocusChanged { state ->
                        if (isTv) {
                            if (state.isFocused) {
                                editing = true
                                focused = false
                            } else if (editing) {
                                editing = false
                                restoreGate = true
                            }
                        } else {
                            focused = state.isFocused
                        }
                    },
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (singleLine) 50.dp else 96.dp)
                            .clip(shape)
                            .background(Color(0xFF0B0B10))
                            .border(if (active) 1.5.dp else 1.dp, if (active) Color.White.copy(alpha = 0.8f) else Palette.Stroke, shape)
                            .padding(horizontal = 14.dp, vertical = if (singleLine) 14.dp else 12.dp),
                        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
                    ) {
                        Box(Modifier.weight(1f)) {
                            if (value.isEmpty()) {
                                Text(
                                    placeholder,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                                    color = Palette.TextTertiary,
                                    maxLines = if (singleLine) 1 else 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                        if (password) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .focusClick { reveal = !reveal },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (reveal) tr("Скрий паролата") else tr("Покажи паролата"),
                                    tint = Palette.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            )
            if (isTv && !editing) {
                // Focusable card above the field: D-pad moves onto it without opening the keyboard.
                // Pressing OK (second press) starts editing and only then the soft keyboard appears.
                Box(
                    Modifier
                        .matchParentSize()
                        .focusRequester(gateFocus)
                        .onFocusChanged { focused = it.isFocused }
                        .focusClickable(enabled = enabled, onClick = {
                            editing = true
                            inputFocus.requestFocus()
                        }, onFocusChange = { focused = it })
                )
            }
        }
    }
}

@Composable
private fun ConnectButton(busy: Boolean, label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.03f else 1f, tween(140), label = "connectScale")
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .height(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (busy) Color(0xFFD8D8DE) else if (focused) Color.White else Color(0xFFF2F2F5))
            .then(if (focused) Modifier.border(2.dp, Palette.Cyan, shape) else Modifier)
            .focusClickable(enabled = !busy, onClick = onClick) { focused = it }
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF08080C), strokeWidth = 2.2.dp, trackColor = Color.Black.copy(alpha = 0.12f))
        }
        Text(
            text = if (busy) tr("Свързване…") else label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
            color = Color(0xFF08080C),
            maxLines = 1
        )
    }
}

// ---------------------------------------------------------------- validation + profile build

private fun ensureScheme(raw: String): String {
    val v = raw.trim()
    if (v.isEmpty()) return v
    return if (v.startsWith("http://", true) || v.startsWith("https://", true) || v.startsWith("rtsp://", true)) v else "http://$v"
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}

private fun validateSource(type: String, url: String, text: String, mac: String, user: String, pass: String, epgUrl: String = "", fileText: String = ""): String? {
    val epg = epgUrl.trim()
    if (epg.isNotEmpty() && !Regex("^(https?|file)://", RegexOption.IGNORE_CASE).containsMatchIn(epg)) {
        return tr("EPG адресът трябва да започва с http://, https:// или file:// (или го оставете празно).")
    }
    return when (type) {
        Profile.TYPE_M3U -> {
            val hasText = text.trim().isNotEmpty() || fileText.isNotBlank()
            val hasUrl = url.trim().isNotEmpty()
            when {
                !hasText && !hasUrl -> tr("Въведете URL, изберете M3U файл от устройството или поставете M3U съдържание.")
                !hasText && !(url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true)) ->
                    tr("URL адресът трябва да започва с http:// или https://.")
                else -> null
            }
        }
        Profile.TYPE_STALKER -> {
            val macClean = mac.trim()
            when {
                url.trim().isEmpty() -> tr("Въведете Portal URL адреса на MAG портала.")
                !Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$").matches(macClean) ->
                    tr("MAC адресът трябва да е във формат 00:1A:79:XX:XX:XX.")
                else -> null
            }
        }
        else -> {
            when {
                url.trim().isEmpty() -> tr("Въведете адреса на Xtream сървъра.")
                user.trim().isEmpty() -> tr("Въведете потребителското име за Xtream акаунта.")
                pass.isEmpty() -> tr("Въведете паролата за Xtream акаунта.")
                else -> null
            }
        }
    }
}

private fun buildProfile(
    editing: Profile?,
    type: String,
    name: String,
    url: String,
    playlistText: String,
    mac: String,
    username: String,
    password: String,
    epgUrl: String,
    fileText: String = "",
    localFileName: String? = null
): Profile {
    val p = Profile.create(type)
    if (editing != null) {
        p.id = editing.id
        p.resolvedUrl = editing.resolvedUrl
        p.userAgent = editing.userAgent
        p.insecureTls = editing.insecureTls
        p.subscription = editing.subscription
        p.epgOffsetMinutes = editing.epgOffsetMinutes
        p.httpMethod = editing.httpMethod
    }
    p.type = type
    p.name = name.trim()
    p.url = when (type) {
        Profile.TYPE_STALKER -> ensureScheme(url)
        Profile.TYPE_XTREAM -> ensureScheme(url).trimEnd('/')
        else -> ensureScheme(url)
    }
    p.localPlaylist = ""
    p.localPlaylistName = ""
    if (type == Profile.TYPE_M3U) {
        if (fileText.isNotBlank()) {
            // Persisted to filesDir/playlists by AppController.persistPlaylist().
            p.playlistText = fileText
            p.localPlaylistName = localFileName?.takeIf { it.isNotBlank() } ?: "playlist.m3u"
        } else {
            p.playlistText = playlistText.trim()
        }
    } else {
        p.playlistText = ""
    }
    p.mac = if (type == Profile.TYPE_STALKER) mac.trim().uppercase() else ""
    p.username = if (type == Profile.TYPE_XTREAM) username.trim() else ""
    p.password = if (type == Profile.TYPE_XTREAM) password else ""
    p.epgUrl = epgUrl.trim()
    if (type == Profile.TYPE_M3U) p.httpMethod = "GET"
    if (p.httpMethod.isNullOrBlank()) p.httpMethod = "POST"
    return p
}
