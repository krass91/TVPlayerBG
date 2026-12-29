package com.tvplayerbg.app.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Runtime UI language of the app: Bulgarian (default) or English.
 * Every user-visible string goes through [tr]; switching the language updates the UI live.
 */
object AppText {
    var english by mutableStateOf(false)
        private set

    fun applyFrom(context: Context) {
        val prefs = context.getSharedPreferences("tvplayerbg", Context.MODE_PRIVATE)
        val saved = prefs.getString("language", LocaleHelper.SYSTEM)
        english = when (saved) {
            LocaleHelper.EN -> true
            LocaleHelper.BG -> false
            else -> {
                // First launch of a brand-new install: follow the device language so users
                // outside Bulgaria get English straight away. Updates keep Bulgarian by default.
                if (prefs.all.isEmpty()) {
                    val deviceLang = context.resources.configuration.locales[0].language
                    val useEnglish = deviceLang != "bg"
                    LocaleHelper.save(context, if (useEnglish) LocaleHelper.EN else LocaleHelper.BG)
                    useEnglish
                } else {
                    false
                }
            }
        }
    }

    fun setEnglish(context: Context, value: Boolean) {
        english = value
        LocaleHelper.save(context, if (value) LocaleHelper.EN else LocaleHelper.BG)
    }
}

/** Returns the English translation of a Bulgarian UI string when English is selected. */
fun tr(bg: String): String = if (AppText.english) EnStrings.map[bg] ?: bg else bg

/**
 * Translation for strings with placeholders ({0}, {1}, …), interpolated after translation
 * so English word order and grammar stay natural.
 */
fun trf(bg: String, vararg args: Any?): String {
    var s = tr(bg)
    args.forEachIndexed { index, arg ->
        s = s.replace("{" + index + "}", arg?.toString() ?: "")
    }
    return s
}
