package com.wstxda.switchai.ui.viewholder

import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.widget.TooltipCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.wstxda.switchai.R
import com.wstxda.switchai.data.AssistantItem
import com.wstxda.switchai.databinding.ListItemAssistantListViewBinding
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView
import com.wstxda.switchai.ui.utils.VibrationService.buttonVibration
import com.wstxda.switchai.ui.utils.showModeBadge

class AssistantSelectorItemViewHolder(
    private val binding: ListItemAssistantListViewBinding,
) : RecyclerView.ViewHolder(binding.root) {

    fun bind(
        wrapper: AssistantSelectorRecyclerView.AssistantSelector,
        onAssistantClicked: (String) -> Unit,
        onPinClicked: (String) -> Unit,
    ) {
        val item = wrapper.assistantItem
        binding.assistantName.text = item.name
        binding.assistantMode.text = item.mode
        binding.assistantMode.isVisible = item.mode != null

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

        bindModeButtons(item, onAssistantClicked, onPinClicked)
    }

    private fun bindModeButtons(
        item: AssistantItem,
        onAssistantClicked: (String) -> Unit,
        onPinClicked: (String) -> Unit,
    ) {
        val container = binding.modeButtons
        container.removeAllViews()
        container.isVisible = item.modes.isNotEmpty()
        val inflater = LayoutInflater.from(container.context)
        item.modes.forEach { mode ->
            val button = inflater.inflate(
                R.layout.item_assistant_mode_button, container, false
            ) as MaterialButton
            mode.badgeRes?.let { button.setIconResource(it) }
            val fullName = listOfNotNull(mode.name, mode.mode).joinToString(" · ")
            button.contentDescription =
                itemView.context.getString(R.string.widget_open_assistant, fullName)
            button.setOnClickListener { onAssistantClicked(mode.key) }
            // Long-press pins or unpins the mode on its own, like the pin button does for the app.
            button.setOnLongClickListener {
                onPinClicked(mode.key)
                it.context.buttonVibration()
                true
            }
            ViewCompat.replaceAccessibilityAction(
                button,
                AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_LONG_CLICK,
                itemView.context.getString(
                    if (mode.isPinned) R.string.selector_unpin else R.string.selector_pin, fullName
                ),
                null,
            )
            container.addView(button)
        }
    }
}
