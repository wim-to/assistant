package com.wstxda.switchai.ui

import android.app.Activity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.utils.Constants

object ThemeManager {

    fun applyTheme(theme: String) {
        AppCompatDelegate.setDefaultNightMode(
            when (theme) {
                Constants.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                Constants.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                Constants.THEME_SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }

    /** The app's own green palette by default; wallpaper colours only when the user turns them on. */
    fun dynamicColorOptions(prefs: PreferenceHelper): DynamicColorsOptions =
        DynamicColorsOptions.Builder().setPrecondition { _, _ ->
            prefs.getBoolean(Constants.DYNAMIC_COLOR_PREF_KEY, false)
        }.build()

    /**
     * Re-applies wallpaper colours after something has reset the activity's theme, such as the
     * splash screen switching to its post-splash theme.
     */
    fun applyDynamicColor(activity: Activity) {
        DynamicColors.applyToActivityIfAvailable(
            activity, dynamicColorOptions(PreferenceHelper(activity))
        )
    }
}
