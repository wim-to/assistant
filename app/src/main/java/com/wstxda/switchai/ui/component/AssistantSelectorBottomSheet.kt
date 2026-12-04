package com.wstxda.switchai.ui.component

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.divider.MaterialDivider
import com.wstxda.switchai.R
import com.wstxda.switchai.databinding.DialogAssistantSelectorBinding
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.ui.adapter.AssistantSelectorAdapter
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.viewmodel.AssistantSelectorViewModel

class AssistantSelectorBottomSheet : BaseBottomSheet<DialogAssistantSelectorBinding>() {

    private val viewModel: AssistantSelectorViewModel by viewModels()
    private val preferenceHelper by lazy { PreferenceHelper(requireContext()) }
    private lateinit var assistantSelectorAdapter: AssistantSelectorAdapter

    override val topDivider: MaterialDivider get() = binding.dividerTop
    override val bottomDivider: MaterialDivider get() = binding.dividerBottom
    override val titleTextView: TextView get() = binding.dialogTitle
    override val titleResId: Int get() = R.string.assistant_selector_title

    override fun getBinding(inflater: LayoutInflater, container: ViewGroup?) =
        DialogAssistantSelectorBinding.inflate(inflater, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupTitle()
        setupSearch()
        setupRecyclerView()
        setupObservers()
    }

    private fun activeComponents(): Set<String> = preferenceHelper.getStringSet(
        Constants.SELECTOR_COMPONENTS_PREF_KEY, setOf(
            Constants.SELECTOR_COMPONENT_SEARCH_BAR,
            Constants.SELECTOR_COMPONENT_SELECTOR_TITLE,
            Constants.SELECTOR_COMPONENT_COUNTER
        )
    )

    private fun setupTitle() {
        titleTextView.isVisible = Constants.SELECTOR_COMPONENT_SELECTOR_TITLE in activeComponents()
    }

    private fun setupSearch() {
        val isSearchBarEnabled = Constants.SELECTOR_COMPONENT_SEARCH_BAR in activeComponents()
        binding.dialogSearchInput.isVisible = isSearchBarEnabled
        if (isSearchBarEnabled) {
            binding.dialogSearchEditText.doOnTextChanged { text, _, _, _ ->
                viewModel.searchAssistants(text?.toString())
            }
        }
    }

    private fun setupRecyclerView() {
        assistantSelectorAdapter = AssistantSelectorAdapter(
            onAssistantClicked = { key ->
                openAssistant(key)
                dismiss()
            },
            onPinClicked = { key -> viewModel.togglePinAssistant(key) },
            onDismissTipClicked = { viewModel.dismissReorderTip() },
            showCounter = Constants.SELECTOR_COMPONENT_COUNTER in activeComponents(),
            // Pins are added, removed and ordered on the Assistants screen in settings.
            pinStyle = AssistantSelectorAdapter.PinStyle.NONE,
        )
        binding.dialogRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.dialogRecyclerView.adapter = assistantSelectorAdapter
    }

    private fun setupObservers() {
        viewModel.assistantItems.observe(viewLifecycleOwner) { items ->
            assistantSelectorAdapter.submitList(items) { refreshDividers() }
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.dialogLoading.isVisible = isLoading
            binding.dialogRecyclerView.isInvisible = isLoading
        }

        viewModel.emptyState.observe(viewLifecycleOwner) { state ->
            binding.dialogEmpty.isVisible = state != AssistantSelectorViewModel.EmptyState.NONE
            binding.dialogEmpty.setText(
                if (state == AssistantSelectorViewModel.EmptyState.NO_ASSISTANTS) R.string.selector_empty
                else R.string.selector_search_empty
            )
        }
    }

    override fun setupScrollListener() {
        binding.dialogRecyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = refreshDividers()
        })
        binding.dialogRecyclerView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> refreshDividers() }
    }

    /** A divider only where the list continues past the edge. */
    private fun refreshDividers() {
        val list = (view ?: return).findViewById<RecyclerView>(R.id.dialog_recycler_view)
        updateDividerVisibility(list.canScrollVertically(-1), list.canScrollVertically(1))
    }

    private fun openAssistant(assistantKey: String) {
        val context = this.context ?: return
        AssistantsMap.assistantActivity[assistantKey]?.let { activityClass ->
            context.startActivity(
                Intent(context, activityClass).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
        } ?: Toast.makeText(context, R.string.assistant_open_error, Toast.LENGTH_SHORT).show()
    }
}