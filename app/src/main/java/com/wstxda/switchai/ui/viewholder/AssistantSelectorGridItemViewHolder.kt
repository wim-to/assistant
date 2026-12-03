package com.wstxda.switchai.ui.viewholder

import android.view.View
import androidx.appcompat.widget.TooltipCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.wstxda.switchai.R
import com.wstxda.switchai.databinding.ListItemAssistantGridViewBinding
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView
import com.wstxda.switchai.ui.utils.VibrationService.buttonVibration
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.ui.utils.showModeBadge

class AssistantSelectorGridItemViewHolder(
    private val binding: ListItemAssistantGridViewBinding,
) : RecyclerView.ViewHolder(binding.root) {

    fun bind(
        wrapper: AssistantSelectorRecyclerView.AssistantSelector,
        onAssistantClicked: (String) -> Unit,
        onPinClicked: (String) -> Unit,
        columnCount: Int,
    ) {
        val item = wrapper.assistantItem

        val showName = columnCount <= Constants.MAX_GRID_COLUMNS_WITH_LABEL
        binding.assistantName.isVisible = showName

        // Without a visible name the card still needs one for screen readers.
        itemView.contentDescription = if (showName) null else listOfNotNull(item.name, item.mode).joinToString(" · ")

        binding.assistantName.text = item.name
        binding.assistantMode.text = item.mode
        binding.assistantMode.isVisible = showName && item.mode != null

        val isItemEnabled = item.isInstalled
        binding.pinButton.visibility = if (isItemEnabled) View.VISIBLE else View.GONE

        binding.assistantIcon.setImageResource(
            if (item.iconRes != 0) item.iconRes else R.drawable.ic_assistant
        )
        binding.assistantBadge.showModeBadge(item.badgeRes)

        binding.pinButton.setIconResource(
            if (item.isPinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outline
        )

        val fullName = listOfNotNull(item.name, item.mode).joinToString(" · ")
        val pinLabel = itemView.context.getString(
            if (item.isPinned) R.string.selector_unpin else R.string.selector_pin, fullName
        )
        binding.pinButton.contentDescription = pinLabel
        TooltipCompat.setTooltipText(binding.pinButton, pinLabel)

        binding.pinButton.setOnClickListener {
            onPinClicked(item.key)
            it.context.buttonVibration()
        }

        itemView.setOnClickListener {
            onAssistantClicked(item.key)
        }
    }
}