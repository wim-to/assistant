package com.wstxda.switchai.fragment.preferences

import android.content.Intent
import android.os.Bundle
import androidx.core.net.toUri
import androidx.navigation.fragment.findNavController
import androidx.preference.Preference
import com.google.android.material.transition.MaterialSharedAxis
import com.wstxda.switchai.R
import com.wstxda.switchai.fragment.BasePreferenceFragment
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.widget.utils.WidgetAssistants
import com.wstxda.switchai.utils.Constants

class MainPreferencesFragment : BasePreferenceFragment() {

    override val preferencesResId: Int get() = R.xml.preferences_main

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterTransition = null
        returnTransition = null
        exitTransition = MaterialSharedAxis(MaterialSharedAxis.X, true)
        reenterTransition = MaterialSharedAxis(MaterialSharedAxis.X, false)
    }

    override fun setupListeners() {
        setupNavigationPreferences()
        setupFooter()
    }

    override fun onResume() {
        super.onResume()
        updateStateSummaries()
    }

    /** Rows that open a page show that page's state: the main assistant and the theme. Shortcuts has none. */
    private fun updateStateSummaries() {
        val context = requireContext()
        findPreference<Preference>(NAV_ASSISTANTS_PREF_KEY)?.summary =
            AssistantResourcesManager(context).getAssistantName(WidgetAssistants.defaultAssistant(context))
        val theme = when (PreferenceHelper(context).getString(Constants.THEME_PREF_KEY, Constants.THEME_SYSTEM)) {
            Constants.THEME_LIGHT -> R.string.theme_light
            Constants.THEME_DARK -> R.string.theme_dark
            else -> R.string.theme_system
        }
        findPreference<Preference>(Constants.NAV_APPEARANCE_PREF_KEY)?.setSummary(theme)
    }

    override fun getToolbarTitle(): String = getString(R.string.app_settings)

    override fun showNavigationIcon(): Boolean = false

    private fun setupNavigationPreferences() {
        val navActions = mapOf(
            NAV_ASSISTANTS_PREF_KEY to R.id.settingsFragmentAssistants,
            Constants.NAV_SHORTCUTS_PREF_KEY to R.id.settingsFragmentShortcuts,
            Constants.NAV_APPEARANCE_PREF_KEY to R.id.settingsFragmentAppearance,
        )

        navActions.forEach { (key, actionId) ->
            findPreference<Preference>(key)?.setOnPreferenceClickListener {
                val navController = findNavController()
                if (navController.currentDestination?.id == R.id.settingsFragment) {
                    navController.navigate(actionId)
                }
                true
            }
        }
    }

    private fun setupFooter() {
        val footer = findPreference<Preference>(Constants.FOOTER_PREF_KEY) ?: return
        val version = runCatching {
            requireContext().packageManager.getPackageInfo(requireContext().packageName, 0).versionName
        }.getOrNull()
        footer.title = listOfNotNull(getString(R.string.app_name), version).joinToString(" ")
        footer.setOnPreferenceClickListener {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Constants.SOURCE_CODE_URL.toUri())) }
            true
        }
    }

    private companion object {
        const val NAV_ASSISTANTS_PREF_KEY = "nav_assistants"
    }
}
