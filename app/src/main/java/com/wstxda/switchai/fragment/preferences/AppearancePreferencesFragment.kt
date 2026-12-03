package com.wstxda.switchai.fragment.preferences

import android.os.Bundle
import androidx.fragment.app.activityViewModels
import androidx.preference.ListPreference
import androidx.preference.SwitchPreferenceCompat
import com.google.android.material.color.DynamicColors
import com.wstxda.switchai.R
import com.wstxda.switchai.fragment.BasePreferenceFragment
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.viewmodel.SettingsViewModel

class AppearancePreferencesFragment : BasePreferenceFragment() {

    private val settingsViewModel: SettingsViewModel by activityViewModels()

    override val preferencesResId: Int get() = R.xml.preferences_appearance

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        // Dynamic color needs Android 12. Without it, Theme stands alone in its group.
        if (DynamicColors.isDynamicColorAvailable()) {
            findPreference<ListPreference>(Constants.THEME_PREF_KEY)?.layoutResource =
                R.layout.preference_material_top
            findPreference<SwitchPreferenceCompat>(Constants.DYNAMIC_COLOR_PREF_KEY)?.isVisible = true
        }
    }

    override fun setupListeners() {
        findPreference<ListPreference>(Constants.THEME_PREF_KEY)?.setOnPreferenceChangeListener { _, newValue ->
            settingsViewModel.applyTheme(newValue.toString())
            true
        }
        findPreference<SwitchPreferenceCompat>(Constants.DYNAMIC_COLOR_PREF_KEY)?.setOnPreferenceChangeListener { _, _ ->
            // Colours are applied when an activity is created, so redraw this one with the new choice.
            view?.post { activity?.recreate() }
            true
        }
    }
}
