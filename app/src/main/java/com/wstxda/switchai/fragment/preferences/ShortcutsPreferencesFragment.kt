package com.wstxda.switchai.fragment.preferences

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.preference.Preference
import com.wstxda.switchai.R
import com.wstxda.switchai.fragment.BasePreferenceFragment
import com.wstxda.switchai.logic.DigitalAssistantChecker
import com.wstxda.switchai.ui.TileManager
import com.wstxda.switchai.ui.WidgetManager
import com.wstxda.switchai.ui.component.DigitalAssistantSetupDialog
import com.wstxda.switchai.utils.Constants

/**
 * Ways to open Assistant: a Quick Settings tile (Android 13+), the home-screen widget, and
 * making Assistant the device's digital assistant.
 */
class ShortcutsPreferencesFragment : BasePreferenceFragment() {

    private val widgetManager by lazy { WidgetManager(requireContext()) }

    private val digitalAssistantLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { updateDigitalAssistant() }

    override val preferencesResId: Int get() = R.xml.preferences_shortcuts

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        childFragmentManager.setFragmentResultListener(
            DigitalAssistantSetupDialog.REQUEST_OPEN_SETTINGS, this
        ) { _, _ -> openAssistantSettings() }
    }

    override fun setupViews() {
        // Adding a tile from the app needs Android 13.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            listOf(TILE_HEADER_PREF_KEY, Constants.SHORTCUT_TILE_PREF_KEY, TILE_INFO_PREF_KEY)
                .forEach { findPreference<Preference>(it)?.isVisible = false }
        }
    }

    override fun setupListeners() {
        setupTilePreference()
        setupWidgetPreference()
        findPreference<Preference>(Constants.DIGITAL_ASSISTANT_SETUP_PREF_KEY)
            ?.setOnPreferenceClickListener {
                if (DigitalAssistantChecker.isSetupDone(requireContext())) {
                    openAssistantSettings()
                } else {
                    DigitalAssistantSetupDialog.show(childFragmentManager)
                }
                true
            }
    }

    override fun onResume() {
        super.onResume()
        updateDigitalAssistant()
    }

    private fun updateDigitalAssistant() {
        val pref = findPreference<Preference>(Constants.DIGITAL_ASSISTANT_SETUP_PREF_KEY) ?: return
        val done = DigitalAssistantChecker.isSetupDone(requireContext())
        pref.setTitle(if (done) R.string.pref_shortcut_assistant_done else R.string.pref_shortcut_assistant)
        pref.setIcon(if (done) R.drawable.ic_check_circle else R.drawable.ic_open)
    }

    private fun openAssistantSettings() {
        runCatching { digitalAssistantLauncher.launch(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }
    }

    private fun setupTilePreference() {
        findPreference<Preference>(Constants.SHORTCUT_TILE_PREF_KEY)?.setOnPreferenceClickListener {
            TileManager(requireContext()).requestAddTile()
            true
        }
    }

    private fun setupWidgetPreference() {
        findPreference<Preference>(Constants.SHORTCUT_WIDGET_PREF_KEY)?.setOnPreferenceClickListener {
            widgetManager.requestAddAssistantWidget()
            true
        }
    }

    private companion object {
        const val TILE_HEADER_PREF_KEY = "shortcut_tile_header"
        const val TILE_INFO_PREF_KEY = "shortcut_tile_info"
    }
}
