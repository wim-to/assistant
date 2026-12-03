package com.wstxda.switchai.ui.adapter

import androidx.annotation.StringRes
import com.wstxda.switchai.R
import com.wstxda.switchai.data.AssistantItem

sealed interface AssistantSelectorRecyclerView {

    data class CategoryHeader(val title: String, val count: Int) : AssistantSelectorRecyclerView
    data class AssistantSelector(val assistantItem: AssistantItem) : AssistantSelectorRecyclerView
    data class ReorderTip(
        @param:StringRes val text: Int = R.string.selector_tip_reorder,
        val dismissible: Boolean = true,
    ) : AssistantSelectorRecyclerView
}