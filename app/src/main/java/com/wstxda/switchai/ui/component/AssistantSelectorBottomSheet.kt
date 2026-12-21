package com.wstxda.switchai.ui.component

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.TooltipCompat
import androidx.core.content.edit
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.divider.MaterialDivider
import com.wstxda.switchai.R
import com.wstxda.switchai.activity.MainActivity
import com.wstxda.switchai.databinding.DialogAssistantSelectorBinding
import com.wstxda.switchai.ui.adapter.AssistantSelectorAdapter
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.viewmodel.AssistantSelectorViewModel
import kotlin.math.roundToInt

class AssistantSelectorBottomSheet : BaseBottomSheet<DialogAssistantSelectorBinding>() {

    private val viewModel: AssistantSelectorViewModel by viewModels()
    private lateinit var assistantSelectorAdapter: AssistantSelectorAdapter

    override val topDivider: MaterialDivider get() = binding.dividerTop
    override val bottomDivider: MaterialDivider get() = binding.dividerBottom
    override val titleTextView: TextView get() = binding.dialogTitle
    override val titleResId: Int get() = R.string.assistant_selector_title

    // On a wide window the collapsed sheet would show little more than its title.
    override val defaultExpanded: Boolean
        get() = resources.configuration.run { screenWidthDp > screenHeightDp }

    override fun getBinding(inflater: LayoutInflater, container: ViewGroup?) =
        DialogAssistantSelectorBinding.inflate(inflater, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupTitle()
        setupSettingsButton()
        setupRecyclerView()
        setupLayoutToggle()
        setupObservers()
    }

    private val preferences by lazy { PreferenceManager.getDefaultSharedPreferences(requireContext()) }

    /** The list or two-across grid, remembered; the button shows the layout it switches to. */
    private fun setupLayoutToggle() {
        applyLayout(preferences.getBoolean(Constants.PICKER_GRID_PREF_KEY, false))
        binding.dialogLayoutToggle.setOnClickListener {
            val grid = !assistantSelectorAdapter.grid
            preferences.edit { putBoolean(Constants.PICKER_GRID_PREF_KEY, grid) }
            applyLayout(grid)
        }
    }

    /** Two cards side by side need this much width at normal text size, or names break in two. */
    private fun hasRoomForGrid(): Boolean {
        val config = resources.configuration
        return config.screenWidthDp / config.fontScale >= MIN_GRID_WIDTH_DP
    }

    private fun applyLayout(gridChosen: Boolean) {
        val grid = gridChosen && hasRoomForGrid()
        assistantSelectorAdapter.grid = grid
        (binding.dialogRecyclerView.layoutManager as GridLayoutManager).spanSizeLookup.invalidateSpanIndexCache()
        binding.dialogRecyclerView.invalidateItemDecorations()
        val label = getString(if (grid) R.string.selector_show_list else R.string.selector_show_grid)
        binding.dialogLayoutToggle.setIconResource(if (grid) R.drawable.ic_view_list else R.drawable.ic_grid)
        binding.dialogLayoutToggle.contentDescription = label
        TooltipCompat.setTooltipText(binding.dialogLayoutToggle, label)
    }

    private fun setupSettingsButton() {
        binding.dialogSettings.setOnClickListener {
            startActivity(
                Intent(requireContext(), MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            dismiss()
        }
        binding.dialogEmptyButton.setOnClickListener {
            startActivity(
                MainActivity.assistantsIntent(requireContext())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            dismiss()
        }
    }

    private fun setupTitle() {
        titleTextView.isVisible = true
    }

    private fun setupRecyclerView() {
        assistantSelectorAdapter = AssistantSelectorAdapter(
            onAssistantClicked = { key ->
                openAssistant(key)
                dismiss()
            },
            onPinClicked = {},
            onDismissTipClicked = {},
            showCounter = false,
            // Pins are added, removed and ordered on the Assistants screen in settings.
            pinStyle = AssistantSelectorAdapter.PinStyle.NONE,
        )
        val columns = AssistantSelectorAdapter.GRID_COLUMNS
        binding.dialogRecyclerView.layoutManager = GridLayoutManager(requireContext(), columns).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int) = assistantSelectorAdapter.spanSize(position)
            }
        }
        // Cards side by side get the same 4dp gap as the rows have between them.
        val halfGap = (2 * resources.displayMetrics.density).roundToInt()
        binding.dialogRecyclerView.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(
                outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State,
            ) {
                val params = view.layoutParams as GridLayoutManager.LayoutParams
                if (params.spanSize == columns) return
                val gapAtEnd = params.spanIndex == 0
                val rtl = parent.layoutDirection == View.LAYOUT_DIRECTION_RTL
                if (gapAtEnd != rtl) outRect.right = halfGap else outRect.left = halfGap
            }
        })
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

        viewModel.isEmpty.observe(viewLifecycleOwner) { isEmpty ->
            binding.dialogEmpty.isVisible = isEmpty
            binding.dialogEmptyButton.isVisible = isEmpty
            binding.dialogLayoutToggle.isVisible = !isEmpty && hasRoomForGrid()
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

    private companion object {
        const val MIN_GRID_WIDTH_DP = 300
    }
}
