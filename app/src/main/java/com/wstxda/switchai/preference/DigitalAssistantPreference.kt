package com.wstxda.switchai.preference

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import com.wstxda.switchai.utils.Constants

class DigitalAssistantPreference(private val fragment: PreferenceFragmentCompat) {

    private val context: Context get() = fragment.requireContext()

    fun setDigitalAssistSetupStatus(isSetupDone: Boolean) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit { putBoolean(Constants.IS_ASSIST_SETUP_DONE, isSetupDone) }
    }
}