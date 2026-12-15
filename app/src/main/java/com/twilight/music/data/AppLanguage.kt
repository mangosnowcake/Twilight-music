package com.twilight.music.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.twilight.music.R

/**
 * The app's language: the phone's language by default, or one picked in Settings.
 *
 * On Android 13+ the choice is stored by the system (it's the same setting as the phone's
 * Settings › Apps › Twilight › Language), and Android switches the whole app over by itself.
 * On Android 12 the app keeps the choice and applies it to its own screens and texts.
 */
object AppLanguage {
    class Option(val tag: String?, @StringRes val label: Int)

    /** What Settings offers. A null tag means "follow the phone". */
    val options = listOf(
        Option(null, R.string.language_system),
        Option("en", R.string.language_en),
        Option("ja", R.string.language_ja),
        Option("zh-Hant", R.string.language_zh_hant),
        Option("zh-Hans", R.string.language_zh_hans),
        Option("ko", R.string.language_ko),
    )

    private const val PREFS = "language"
    private const val KEY = "tag"
    private val usesSystemSetting get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** The chosen language's tag, or null when following the phone. */
    fun current(context: Context): String? {
        val tag = if (usesSystemSetting) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        }
        if (tag.isNullOrEmpty()) return null
        // Match what Settings offers (e.g. "zh-Hant-TW" is Traditional Chinese).
        val first = tag.substringBefore(',')
        return options.mapNotNull { it.tag }.firstOrNull { first.equals(it, true) || first.startsWith("$it-", true) }
            ?: options.mapNotNull { it.tag }.firstOrNull { first.substringBefore('-').equals(it.substringBefore('-'), true) }
    }

    /** Switches the app to [tag] (null: follow the phone). The screen reloads in the new language. */
    fun set(activity: Activity, tag: String?) {
        if (usesSystemSetting) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { putString(KEY, tag) }
            activity.recreate()
        }
    }

    /**
     * "Device default", written in the phone's own language (not the app's), so someone who picked a
     * language they can't read can still find the way back.
     */
    fun phoneDefaultLabel(context: Context): String {
        // On Android 13+ the app's own language also shows up in Resources.getSystem(), so ask the
        // LocaleManager for the phone's real one.
        val phoneLocales = if (usesSystemSetting) context.getSystemService(LocaleManager::class.java).systemLocales
        else Resources.getSystem().configuration.locales
        val config = Configuration(context.resources.configuration).apply { setLocales(phoneLocales) }
        return context.createConfigurationContext(config).getString(R.string.language_system)
    }

    /**
     * [base] with the chosen language applied (Android 12; newer versions do this themselves).
     * Use it for the activity, and for texts made outside any screen, like "Unknown artist".
     */
    fun localized(base: Context): Context {
        if (usesSystemSetting) return base
        val tag = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return base
        val config = Configuration(base.resources.configuration).apply { setLocales(LocaleList.forLanguageTags(tag)) }
        return base.createConfigurationContext(config)
    }
}
