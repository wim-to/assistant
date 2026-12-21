package com.wstxda.switchai.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.wstxda.switchai.ui.ThemeManager

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    fun applyTheme(themeKey: String) {
        ThemeManager.applyTheme(themeKey)
    }
}