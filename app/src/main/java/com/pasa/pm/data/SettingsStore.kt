package com.pasa.pm.data

import android.content.Context

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("pasa_pm_settings", Context.MODE_PRIVATE)

    fun introSeenText(): String = prefs.getString(KEY_INTRO, "").orEmpty()

    fun setIntroSeenText(text: String) {
        prefs.edit().putString(KEY_INTRO, text).commit()
    }

    fun lastVersionCode(): Int = prefs.getInt(KEY_VERSION, 0)

    fun setLastVersionCode(code: Int) {
        prefs.edit().putInt(KEY_VERSION, code).commit()
    }

    companion object {
        private const val KEY_INTRO = "intro_text"
        private const val KEY_VERSION = "version_code"
    }
}
