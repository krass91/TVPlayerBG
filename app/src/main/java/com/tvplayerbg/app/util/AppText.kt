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
        english = LocaleHelper.EN == LocaleHelper.saved(context)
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
