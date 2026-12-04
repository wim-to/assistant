package com.wstxda.switchai.fragment.preferences

import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import com.wstxda.switchai.R
import com.wstxda.switchai.fragment.BasePreferenceFragment
import com.wstxda.switchai.preference.PinnedAssistantsPreference
import com.wstxda.switchai.ui.component.PinnedAssistantsEditor
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.widget.utils.AssistantWidgetUpdater
import kotlinx.coroutines.launch

/**
 * The default assistant and the pinned assistants, shared by the picker's Pinned section and the widget. The widget's
 * Settings (long-press) opens this screen too.
 */
class AssistantsPreferencesFragment : BasePreferenceFragment() {

    private val pinnedEditor by lazy { PinnedAssistantsEditor(requireContext()) }

    override val preferencesResId: Int get() = R.xml.preferences_assistants

    override fun setupViews() {
        findPreference<PinnedAssistantsPreference>(PINNED_LIST_PREF_KEY)?.onBindList =
            pinnedEditor::attach
    }

    override fun setupListeners() {
        val resources = AssistantResourcesManager(requireContext())
        val defaultPreference =
            findPreference<ListPreference>(Constants.DIGITAL_ASSISTANT_SELECT_PREF_KEY) ?: return
        defaultPreference.setOnPreferenceChangeListener { preference, newValue ->
            resources.updatePreferenceIcon(preference as ListPreference, newValue.toString())
            AssistantWidgetUpdater.updateAllWidgets(requireContext())
            // The new default moves to the top of the list, as the widget's main button.
            viewLifecycleOwner.lifecycleScope.launch { pinnedEditor.load() }
            true
        }
        resources.updatePreferenceIcon(defaultPreference, defaultPreference.value)
    }

    override fun onResume() {
        super.onResume()
        // Reload on return: the default assistant or the installed apps may have changed.
        viewLifecycleOwner.lifecycleScope.launch { pinnedEditor.load() }
    }

    private companion object {
        const val PINNED_LIST_PREF_KEY = "pinned_assistants_list"
    }
}
