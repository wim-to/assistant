package com.wstxda.switchai.fragment.preferences

import androidx.lifecycle.lifecycleScope
import com.wstxda.switchai.R
import com.wstxda.switchai.fragment.BasePreferenceFragment
import com.wstxda.switchai.preference.PinnedAssistantsPreference
import com.wstxda.switchai.ui.component.AssistantCardsEditor
import kotlinx.coroutines.launch

/**
 * A card per installed app where each entry can be made the widget's main button, shown on the
 * widget and pinned in the picker. The widget's Settings (long-press) opens this screen too.
 */
class AssistantsPreferencesFragment : BasePreferenceFragment() {

    private val cardsEditor by lazy { AssistantCardsEditor(requireContext()) }

    override val preferencesResId: Int get() = R.xml.preferences_assistants

    override fun setupViews() {
        findPreference<PinnedAssistantsPreference>(PINNED_LIST_PREF_KEY)?.onBindList =
            cardsEditor::attach
    }

    override fun onResume() {
        super.onResume()
        // Reload on return: the installed apps may have changed.
        viewLifecycleOwner.lifecycleScope.launch { cardsEditor.load() }
    }

    private companion object {
        const val PINNED_LIST_PREF_KEY = "pinned_assistants_list"
    }
}
