package com.xitora.autoclicker.util

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Per-app language helper supporting:
 * - API 33+: native [LocaleManager.setApplicationLocales]
 * - API 26-32: synchronous SharedPreferences mirror applied in `attachBaseContext`
 */
object AppLocaleHelper {
    const val LANG_SYSTEM = "system"
    const val LANG_KO = "ko"
    const val LANG_EN = "en"

    private const val PREFS_NAME = "autoclicker_locale_prefs"
    private const val KEY_APP_LANGUAGE = "app_language"

    fun normalizeLanguageTag(raw: String?): String = when (raw?.trim()?.lowercase(Locale.ROOT)) {
        LANG_KO -> LANG_KO
        LANG_EN -> LANG_EN
        else -> LANG_SYSTEM
    }

    fun getStoredLanguageTag(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return normalizeLanguageTag(prefs.getString(KEY_APP_LANGUAGE, LANG_SYSTEM))
    }

    fun saveStoredLanguageTag(context: Context, languageTag: String) {
        val normalized = normalizeLanguageTag(languageTag)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LANGUAGE, normalized)
            .apply()
    }

    /**
     * Persists and applies the selected language.
     * @return `true` if the host Activity should call `recreate()` (API 26-32).
     */
    fun applyAppLanguage(context: Context, languageTag: String): Boolean {
        val normalized = normalizeLanguageTag(languageTag)
        val previous = getStoredLanguageTag(context)
        saveStoredLanguageTag(context, normalized)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                val desired = if (normalized == LANG_SYSTEM) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(normalized)
                }
                if (localeManager.applicationLocales != desired) {
                    localeManager.applicationLocales = desired
                }
            }
            return false
        }
        return previous != normalized
    }

    /**
     * Wraps a base context with the saved per-app locale on API 26-32.
     * On API 33+, the OS handles per-app locales automatically via [LocaleManager].
     */
    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val tag = getStoredLanguageTag(base)
        val locale = if (tag == LANG_SYSTEM) {
            android.content.res.Resources.getSystem().configuration.locales.get(0) ?: Locale.getDefault()
        } else {
            Locale.forLanguageTag(tag)
        }
        Locale.setDefault(locale)
        if (tag == LANG_SYSTEM) {
            return base
        }
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
