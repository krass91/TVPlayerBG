package com.tvplayerbg.app.util

import com.tvplayerbg.app.util.tr
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Storage / file-picker helpers with safe fallbacks for TV devices.
 *
 * Amazon Fire TV and some Android TV boxes have no system document picker (SAF), so launching
 * ACTION_OPEN_DOCUMENT there throws ActivityNotFoundException. The app checks for a handler first
 * and otherwise uses its own in-app file browser (see ui/LocalFilePicker.kt), which reads files
 * from shared storage using the classic storage permissions / "All files access".
 */
object StorageAccess {

    /** True when the app can read .m3u files from shared storage with plain File paths. */
    fun hasFileAccess(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                    PackageManager.PERMISSION_GRANTED
            }
        } catch (_: Throwable) {
            false
        }
    }

    /** True when another app on the device handles the system document picker (SAF). */
    fun hasSystemPicker(context: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
            intent.resolveActivity(context.packageManager) != null
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Opens the OS screen where the user grants file access: "All files access" on Android 11+
     * or the app details screen as a fallback. Returns false when no such screen exists.
     */
    fun openAccessSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val candidates = listOf(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName)),
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            )
            for (intent in candidates) {
                try {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(intent)
                        return true
                    }
                } catch (_: Throwable) {
                }
            }
        }
        return try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** A sensible folder to start the in-app file browser in. */
    fun startDirectory(context: Context): File {
        val candidates = listOf(
            @Suppress("DEPRECATION") Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            File(@Suppress("DEPRECATION") Environment.getExternalStorageDirectory(), "Download"),
            @Suppress("DEPRECATION") Environment.getExternalStorageDirectory(),
            context.getExternalFilesDir(null)
        )
        for (c in candidates) {
            try {
                if (c != null && c.exists() && c.canRead()) return c
            } catch (_: Throwable) {
            }
        }
        return File("/")
    }

    /**
     * Copies a picked EPG file (XMLTV .xml / .xml.gz, from a content URI or a local File) into the
     * app's private storage and returns a "file://" URL that EpgStore can load like a remote guide.
     * Returns Pair(fileUrl, error).
     */
    fun importEpgFile(context: Context, source: Uri?, file: File?, displayName: String?): Pair<String?, String?> {
        var out: File? = null
        return try {
            val dir = File(context.filesDir, "epg_local").apply { mkdirs() }
            val rawName = displayName ?: file?.name ?: "guide.xml"
            val safe = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60).ifBlank { "guide.xml" }
            val target = File(dir, "${System.currentTimeMillis()}_$safe")
            val input = if (file != null) java.io.FileInputStream(file) else if (source != null) context.contentResolver.openInputStream(source) else null
            if (input == null) return null to tr("EPG файлът не може да бъде прочетен.")
            input.use { ins -> target.outputStream().use { outs -> ins.copyTo(outs) } }
            out = target
            when {
                target.length() < 16L -> {
                    target.delete()
                    null to tr("Файлът е празен или не е валиден EPG.")
                }
                target.length() > 96L * 1024L * 1024L -> {
                    target.delete()
                    null to tr("Файлът е твърде голям (максимум 96 MB).")
                }
                else -> Uri.fromFile(target).toString() to null
            }
        } catch (_: Throwable) {
            try {
                out?.delete()
            } catch (_: Throwable) {
            }
            null to tr("EPG файлът не може да бъде прочетен.")
        }
    }

    /** Reads a local .m3u / .m3u8 file with plain java.io (used by the in-app file browser). */
    fun readLocalM3u(file: File): Pair<String?, String?> {
        return try {
            val maxBytes = 32L * 1024L * 1024L
            if (!file.exists() || !file.canRead()) return null to tr("Файлът не може да бъде прочетен (няма достъп).")
            if (file.length() > maxBytes) return null to tr("Файлът е твърде голям (максимум 32 MB).")
            val bytes = file.readBytes()
            var text = String(bytes, Charsets.UTF_8)
            if (text.startsWith("\uFEFF")) text = text.substring(1)
            if (!text.trimStart().startsWith("#EXTM3U") && !text.contains("#EXTINF")) {
                return null to tr("Файлът не изглежда да е M3U плейлист (липсва #EXTM3U или #EXTINF).")
            }
            text to null
        } catch (_: OutOfMemoryError) {
            null to tr("Файлът е твърде голям за това устройство.")
        } catch (_: Throwable) {
            null to tr("Файлът не можа да бъде прочетен. Опитайте с друг файл.")
        }
    }
}
