package com.wstxda.switchai.ui.viewholder

import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import androidx.appcompat.widget.TooltipCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.wstxda.switchai.R
import com.wstxda.switchai.data.AssistantItem
import com.wstxda.switchai.databinding.ListItemAssistantListViewBinding
import com.wstxda.switchai.ui.adapter.AssistantSelectorAdapter
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView
import com.wstxda.switchai.ui.utils.VibrationService.buttonVibration

class AssistantSelectorItemViewHolder(
    private val binding: ListItemAssistantListViewBinding,
) : RecyclerView.ViewHolder(binding.root) {

    fun bind(
        wrapper: AssistantSelectorRecyclerView.AssistantSelector,
        onAssistantClicked: (String) -> Unit,
        onPinClicked: (String) -> Unit,
        pinStyle: AssistantSelectorAdapter.PinStyle = AssistantSelectorAdapter.PinStyle.PIN,
        half: Boolean = false,
    ) {
        val item = wrapper.assistantItem
        binding.assistantName.text = item.name
        // A half-width grid card keeps the mode, so two entries of one app stay apart, but drops
        // the note, such as Instinct's "WhatsApp chat".
        val subtitle = listOfNotNull(item.mode, item.note.takeUnless { half }).joinToString(" · ")
        binding.assistantMode.text = subtitle
        binding.assistantMode.isVisible = subtitle.isNotEmpty()

        val showPin = item.isInstalled && item.canPin &&
            pinStyle != AssistantSelectorAdapter.PinStyle.NONE
        binding.pinButton.visibility = if (showPin) View.VISIBLE else View.GONE

        binding.assistantIcon.setImageResource(
            if (item.iconRes != 0) item.iconRes else R.drawable.ic_assistant
        )

        val isWidget = pinStyle == AssistantSelectorAdapter.PinStyle.WIDGET
        binding.pinButton.setIconResource(
            when {
                isWidget && item.isPinned -> R.drawable.ic_remove
                isWidget -> R.drawable.ic_add
                item.isPinned -> R.drawable.ic_pin_filled
                else -> R.drawable.ic_pin_outline
            }
        )

        val fullName = listOfNotNull(item.name, item.mode).joinToString(" · ")
        val pinLabel = itemView.context.getString(
            when {
                isWidget && item.isPinned -> R.string.widget_settings_remove
                isWidget -> R.string.widget_settings_add
                item.isPinned -> R.string.selector_unpin
                else -> R.string.selector_pin
            },
            fullName,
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

        bindModeButtons(item, onAssistantClicked)
    }

    private fun bindModeButtons(
        item: AssistantItem,
        onAssistantClicked: (String) -> Unit,
    ) {
        val container = binding.modeButtons
        container.removeAllViews()
        container.isVisible = item.modes.isNotEmpty()
        val inflater = LayoutInflater.from(container.context)
        item.modes.forEach { mode ->
            val button = inflater.inflate(
                R.layout.item_assistant_mode_button, container, false
            ) as ImageButton
            mode.badgeRes?.let { button.setImageResource(it) }
            val fullName = listOfNotNull(mode.name, mode.mode).joinToString(" · ")
            button.contentDescription =
                itemView.context.getString(R.string.widget_open_assistant, fullName)
            button.setOnClickListener { onAssistantClicked(mode.key) }
            container.addView(button)
        }
    }
}
