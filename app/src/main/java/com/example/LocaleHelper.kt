package com.example

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LocaleHelper {
    private const val PREFS_NAME = "glass_touch_prefs"
    private const val KEY_LANG = "key_language"

    fun getSavedLanguage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LANG, "ar") ?: "ar"
    }

    fun saveLanguage(context: Context, lang: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANG, lang).apply()
    }

    fun applyLocale(context: Context, lang: String): Context {
        val locale = Locale(lang)
        Locale.setDefault(locale)

        val resources = context.resources
        val config = Configuration(resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)

        resources.updateConfiguration(config, resources.displayMetrics)

        val appContext = context.applicationContext
        if (appContext != context) {
            val appResources = appContext.resources
            val appConfig = Configuration(appResources.configuration)
            appConfig.setLocale(locale)
            appConfig.setLayoutDirection(locale)
            appResources.updateConfiguration(appConfig, appResources.displayMetrics)
        }

        return context.createConfigurationContext(config)
    }
}
