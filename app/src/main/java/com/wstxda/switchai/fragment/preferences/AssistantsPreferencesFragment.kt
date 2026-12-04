package com.wstxda.switchai.fragment.preferences

import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import com.wstxda.switchai.R
import com.wstxda.switchai.fragment.BasePreferenceFragment
import com.wstxda.switchai.preference.PinnedAssistantsPreference
import com.wstxda.switchai.ui.component.AssistantCardsEditor
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.widget.utils.AssistantWidgetUpdater
import kotlinx.coroutines.launch

/**
 * The default assistant, then a card per installed app where each entry can be shown on the
 * widget and pinned in the picker. The widget's Settings (long-press) opens this screen too.
 */
class AssistantsPreferencesFragment : BasePreferenceFragment() {

    private val cardsEditor by lazy { AssistantCardsEditor(requireContext()) }

    override val preferencesResId: Int get() = R.xml.preferences_assistants

    override fun setupViews() {
        findPreference<PinnedAssistantsPreference>(PINNED_LIST_PREF_KEY)?.onBindList =
            cardsEditor::attach
    }

    override fun setupListeners() {
        val resources = AssistantResourcesManager(requireContext())
        val defaultPreference =
            findPreference<ListPreference>(Constants.DIGITAL_ASSISTANT_SELECT_PREF_KEY) ?: return
        defaultPreference.setOnPreferenceChangeListener { preference, newValue ->
            resources.updatePreferenceIcon(preference as ListPreference, newValue.toString())
            AssistantWidgetUpdater.updateAllWidgets(requireContext())
            // The new default becomes the widget's main button.
            viewLifecycleOwner.lifecycleScope.launch { cardsEditor.load() }
            true
        }
        resources.updatePreferenceIcon(defaultPreference, defaultPreference.value)
    }

    override fun onResume() {
        super.onResume()
        // Reload on return: the default assistant or the installed apps may have changed.
        viewLifecycleOwner.lifecycleScope.launch { cardsEditor.load() }
    }

    private companion object {
        const val PINNED_LIST_PREF_KEY = "pinned_assistants_list"
    }
}
