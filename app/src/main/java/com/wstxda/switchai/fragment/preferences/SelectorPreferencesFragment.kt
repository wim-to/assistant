package com.wstxda.switchai.fragment.preferences

import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import com.wstxda.switchai.R
import com.wstxda.switchai.fragment.BasePreferenceFragment
import com.wstxda.switchai.preference.MultiSelectListPreference
import com.wstxda.switchai.preference.PinnedAssistantsPreference
import com.wstxda.switchai.ui.component.AssistantManagerDialog
import com.wstxda.switchai.ui.component.PinnedAssistantsEditor
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.viewmodel.AssistantSelectorViewModel
import kotlinx.coroutines.launch

class SelectorPreferencesFragment : BasePreferenceFragment() {

    private val assistantSelectorViewModel: AssistantSelectorViewModel by viewModels {
        ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
    }

    private val pinnedEditor by lazy { PinnedAssistantsEditor(requireContext()) }

    override val preferencesResId: Int get() = R.xml.preferences_selector

    override fun setupViews() {
        findPreference<PinnedAssistantsPreference>(PINNED_LIST_PREF_KEY)?.onBindList =
            pinnedEditor::attach
    }

    override fun onResume() {
        super.onResume()
        // Reload on return: the default assistant or the installed apps may have changed.
        viewLifecycleOwner.lifecycleScope.launch { pinnedEditor.load() }
    }

    override fun setupObservers() {
        assistantSelectorViewModel.isDynamicModeEnabled.observe(viewLifecycleOwner) { isDynamic ->
            findPreference<MultiSelectListPreference>(
                Constants.SELECTOR_MANAGER_MANUAL_PREF_KEY
            )?.isVisible = !isDynamic
        }
    }

    override fun onDisplayPreferenceDialog(preference: Preference) {
        if (preference is MultiSelectListPreference) {
            val dialog = AssistantManagerDialog.newInstance(preference.key)
            @Suppress("DEPRECATION") dialog.setTargetFragment(this, 0)
            dialog.show(parentFragmentManager, Constants.PREFERENCE_DIALOG)
        } else {
            super.onDisplayPreferenceDialog(preference)
        }
    }

    companion object {
        private const val PINNED_LIST_PREF_KEY = "pinned_assistants_list"
    }
}
