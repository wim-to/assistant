package com.wstxda.switchai.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.wstxda.switchai.databinding.ListItemAssistantCategoryBinding
import com.wstxda.switchai.databinding.ListItemAssistantListViewBinding
import com.wstxda.switchai.databinding.ListItemAssistantReorderTipBinding
import com.wstxda.switchai.ui.viewholder.AssistantSelectorCategoryViewHolder
import com.wstxda.switchai.ui.viewholder.AssistantSelectorItemViewHolder
import com.wstxda.switchai.ui.viewholder.ReorderTipViewHolder
import com.wstxda.switchai.utils.Constants
import java.util.Collections

class AssistantSelectorAdapter(

    private val onAssistantClicked: (String) -> Unit,
    private val onPinClicked: (String) -> Unit,
    private val onDismissTipClicked: () -> Unit,
    val showCounter: Boolean = true,
    /** Icons and labels of the pin button; the widget settings use it to add and remove. */
    private val pinStyle: PinStyle = PinStyle.PIN,
) : ListAdapter<AssistantSelectorRecyclerView, RecyclerView.ViewHolder>(
    AssistantSelectorDiffCallback()
) {

    /** Two-across grid: plain apps share a row, apps with modes keep a full-width row. */
    var grid: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            spans = null
            notifyItemRangeChanged(0, itemCount)
        }

    private var spans: IntArray? = null

    override fun onCurrentListChanged(
        previousList: MutableList<AssistantSelectorRecyclerView>,
        currentList: MutableList<AssistantSelectorRecyclerView>,
    ) {
        spans = null
    }

    /** Columns the item at [position] takes out of [GRID_COLUMNS]. */
    fun spanSize(position: Int): Int {
        if (!grid) return GRID_COLUMNS
        val sizes = spans ?: gridSpans(currentList.map(::isWide)).also { spans = it }
        return sizes.getOrElse(position) { GRID_COLUMNS }
    }

    private fun isWide(item: AssistantSelectorRecyclerView) =
        item !is AssistantSelectorRecyclerView.AssistantSelector || item.assistantItem.modes.isNotEmpty()

    override fun getItemViewType(position: Int) = when (getItem(position)) {
        is AssistantSelectorRecyclerView.CategoryHeader -> Constants.VIEW_TYPE_CATEGORY_HEADER
        is AssistantSelectorRecyclerView.AssistantSelector -> Constants.VIEW_TYPE_ASSISTANT_ITEM
        is AssistantSelectorRecyclerView.ReorderTip -> Constants.VIEW_TYPE_REORDER_TIP
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = when (viewType) {
        Constants.VIEW_TYPE_CATEGORY_HEADER -> AssistantSelectorCategoryViewHolder(
            ListItemAssistantCategoryBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
        )

        Constants.VIEW_TYPE_ASSISTANT_ITEM -> AssistantSelectorItemViewHolder(
            ListItemAssistantListViewBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
        )

        Constants.VIEW_TYPE_REORDER_TIP -> ReorderTipViewHolder(
            ListItemAssistantReorderTipBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
        )

        else -> throw IllegalArgumentException("Unknown viewType: $viewType")
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is AssistantSelectorRecyclerView.CategoryHeader -> (holder as AssistantSelectorCategoryViewHolder).bind(
                item, showCounter
            )

            is AssistantSelectorRecyclerView.AssistantSelector -> (holder as AssistantSelectorItemViewHolder).bind(
                item, onAssistantClicked, onPinClicked, pinStyle,
                half = spanSize(position) == 1,
            )

            is AssistantSelectorRecyclerView.ReorderTip -> (holder as ReorderTipViewHolder).bind(
                onDismissTipClicked
            )
        }
    }

    fun moveItem(fromPosition: Int, toPosition: Int) {
        submitList(currentList.toMutableList().apply {
            Collections.swap(this, fromPosition, toPosition)
        })
    }

    companion object {
        const val GRID_COLUMNS = 2

        /**
         * Span of each item in the two-across grid. Wide items take the whole row. A plain item
         * that would sit alone, before a wide item or at the end, stretches over the row.
         */
        fun gridSpans(wide: List<Boolean>): IntArray {
            val result = IntArray(wide.size)
            var column = 0
            wide.forEachIndexed { i, isWide ->
                val alone = column == 0 && (i + 1 >= wide.size || wide[i + 1])
                if (isWide || alone) {
                    result[i] = GRID_COLUMNS
                    column = 0
                } else {
                    result[i] = 1
                    column = (column + 1) % GRID_COLUMNS
                }
            }
            return result
        }
    }

    /** PIN: pin and unpin. WIDGET: add and remove, on the Assistants screen. NONE: no button. */
    enum class PinStyle { PIN, WIDGET, NONE }
}
