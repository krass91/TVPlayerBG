package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.tr
import android.Manifest
import android.os.Build
import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.tvplayerbg.app.util.StorageAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun isPickedFile(name: String, kind: String): Boolean {
    val lower = name.lowercase()
    return if (kind == "epg") {
        lower.endsWith(".xml") || lower.endsWith(".xml.gz") || lower.endsWith(".gz") || lower.endsWith(".txt")
    } else {
        lower.endsWith(".m3u") || lower.endsWith(".m3u8") || lower.endsWith(".txt")
    }
}

/**
 * Built-in file browser used when the device has no system document picker (Amazon Fire TV and
 * some Android TV boxes) or when the system picker fails to open. Requests storage access itself
 * and browses shared storage with plain java.io — no SAF needed.
 *
 * [kind] = "m3u" reads the picked file as a playlist and reports its text via [onPicked];
 * [kind] = "epg" reports the chosen XMLTV file via [onPickedFile].
 */
@Composable
fun LocalFilePicker(
    onDismiss: () -> Unit,
    onPicked: (text: String, name: String, size: Long) -> Unit,
    title: String = tr("Избери M3U файл"),
    kind: String = "m3u",
    onPickedFile: ((file: File, name: String) -> Unit)? = null
) {
    val context = LocalContext.current
    var accessTick by remember { mutableIntStateOf(0) }
    val hasAccess = remember(accessTick) { StorageAccess.hasFileAccess(context) }
    var dir by remember { mutableStateOf(StorageAccess.startDirectory(context)) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val listFocus = remember { FocusRequester() }
    val accessFocus = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Re-check access when returning from the system permission / "All files access" screen.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) accessTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        accessTick++
        error = when {
            !granted -> tr("Достъпът до файлове не е разрешен. Можете да въведете листата като URL или текст.")
            !StorageAccess.hasFileAccess(context) ->
                tr("Устройството не позволява пълен достъп до файлове. Използвайте URL или поставете текста на листата.")
            else -> null
        }
    }
    BackHandler(onBack = onDismiss)

    fun requestAccess() {
        error = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+: "All files access"; if that settings screen is missing (some TV boxes),
            // fall back to the classic storage permission request.
            if (!StorageAccess.openAccessSettings(context)) {
                permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        } else {
            permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    val entries = remember(dir, accessTick, kind) {
        try {
            val list = dir.listFiles()?.toList().orEmpty()
            val dirs = list.filter { it.isDirectory && !it.name.startsWith(".") }.sortedBy { it.name.lowercase() }
            val files = list.filter { it.isFile && !it.name.startsWith(".") && isPickedFile(it.name, kind) }.sortedBy { it.name.lowercase() }
            dirs + files
        } catch (_: Throwable) {
            emptyList()
        }
    }

    LaunchedEffect(hasAccess, dir, entries.size) {
        delay(160)
        runCatching { if (hasAccess) listFocus.requestFocus() else accessFocus.requestFocus() }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xF2020204)),
        contentAlignment = Alignment.Center
    ) {
        GlassPanel(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .background(Palette.Cyan.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .border(1.dp, Palette.Cyan.copy(alpha = 0.30f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                            color = Color.White
                        )
                        Text(
                            text = if (hasAccess) dir.absolutePath else tr("Достъп до файлове на устройството"),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = Palette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CircleIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = tr("Затвори"),
                        onClick = onDismiss,
                        size = 38.dp,
                        iconSize = 18.dp,
                        background = Color(0xFF15151C),
                        borderColor = Palette.Stroke
                    )
                }
                Spacer(Modifier.height(12.dp))

                if (!hasAccess) {
                    // Permission explanation + buttons.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Palette.Cyan.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                            .border(1.dp, Palette.Cyan.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.SdStorage, contentDescription = null, tint = Palette.Cyan, modifier = Modifier.size(22.dp))
                        Text(
                            (if (kind == "epg") tr("За да изберете EPG файл (.xml / .xml.gz) от паметта на устройството, TVPlayerBG се нуждае от достъп до файлове. ")
                                else tr("За да изберете .m3u / .m3u8 файл от паметта на устройството, TVPlayerBG се нуждае от достъп до файлове. ")) +
                                tr("След разрешаването тук ще се покажат папките (напр. „Изтегляния“)."),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                            color = Palette.TextSecondary
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryPill(
                            text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) tr("Разреши достъп до файлове") else tr("Разреши достъп"),
                            icon = Icons.Rounded.FolderOpen,
                            onClick = { requestAccess() },
                            height = 44.dp,
                            modifier = Modifier.focusRequester(accessFocus)
                        )
                        GhostPill(tr("Провери отново"), Icons.Rounded.Refresh, { accessTick++ }, height = 44.dp)
                    }
                    error?.let { message ->
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(16.dp))
                            Text(message, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = Color(0xFFFFB4BA))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        tr("Ако устройството не позволява достъп до файлове, можете да поставите листата като текст или URL в полето на източника."),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = Palette.TextTertiary
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GhostPill(
                            tr("Изтегляния"),
                            Icons.Rounded.FolderOpen,
                            {
                                dir = StorageAccess.startDirectory(context)
                                error = null
                            },
                            height = 38.dp,
                            modifier = if (entries.isEmpty()) Modifier.focusRequester(listFocus) else Modifier
                        )
                        GhostPill(
                            tr("Нагоре"),
                            Icons.Rounded.ArrowUpward,
                            {
                                val parent = dir.parentFile
                                if (parent != null && parent.exists() && parent.canRead()) {
                                    dir = parent
                                    error = null
                                }
                            },
                            height = 38.dp
                        )
                        GhostPill(
                            tr("Памет"),
                            Icons.Rounded.SdStorage,
                            {
                                @Suppress("DEPRECATION")
                                val root = Environment.getExternalStorageDirectory()
                                if (root.exists() && root.canRead()) {
                                    dir = root
                                    error = null
                                }
                            },
                            height = 38.dp
                        )
                    }
                    error?.let { message ->
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Palette.Live, modifier = Modifier.size(16.dp))
                            Text(message, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = Color(0xFFFFB4BA))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (entries.isEmpty()) {
                        Text(
                            if (kind == "epg") tr("Няма намерени .xml / .xml.gz файлове в тази папка. Отворете „Изтегляния“ или папката, в която сте записали EPG файла.")
                            else tr("Няма намерени .m3u / .m3u8 файлове в тази папка. Отворете „Изтегляния“ или папката, в която сте записали листата."),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                            color = Palette.TextSecondary,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(entries, key = { _, f -> f.absolutePath }) { index, f ->
                                LocalFileRow(
                                    file = f,
                                    requester = if (index == 0) listFocus else null,
                                    onClick = {
                                        if (f.isDirectory) {
                                            if (f.canRead()) {
                                                dir = f
                                                error = null
                                            } else {
                                                error = tr("Папката не може да бъде отворена.")
                                            }
                                        } else if (kind == "epg" && onPickedFile != null) {
                                            onPickedFile(f, f.name)
                                        } else {
                                            scope.launch {
                                                val (text, err) = withContext(Dispatchers.IO) { StorageAccess.readLocalM3u(f) }
                                                if (text != null) onPicked(text, f.name, f.length()) else error = err
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalFileRow(
    file: File,
    requester: FocusRequester?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val focusModifier = if (requester != null) Modifier.focusRequester(requester) else Modifier
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(focusModifier)
            .background(if (focused) Color(0xFF22263A) else Color(0xFF10121C), shape)
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) Color.White else Color.White.copy(alpha = 0.10f),
                shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
            contentDescription = null,
            tint = if (file.isDirectory) Palette.Amber else Palette.Cyan,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = file.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (file.isFile) {
            Text(
                text = "${(file.length() / 1024L).coerceAtLeast(1L)} KB",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = Palette.TextTertiary,
                maxLines = 1
            )
        }
    }
}
