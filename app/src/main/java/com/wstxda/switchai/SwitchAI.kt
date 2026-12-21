package com.wstxda.switchai

import android.app.Application
import com.google.android.material.color.DynamicColors
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.ui.ShortcutManager
import com.wstxda.switchai.ui.ThemeManager
import com.wstxda.switchai.utils.Constants

class SwitchAI : Application() {

    private val prefs by lazy { PreferenceHelper(this) }

    override fun onCreate() {
        super.onCreate()
        ThemeManager.applyTheme(
            prefs.getString(Constants.THEME_PREF_KEY, Constants.THEME_SYSTEM)
                ?: Constants.THEME_SYSTEM
        )
        DynamicColors.applyToActivitiesIfAvailable(this, ThemeManager.dynamicColorOptions(prefs))
        ShortcutManager.requestUpdate(this)
    }
}
