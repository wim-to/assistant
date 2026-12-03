package com.wstxda.switchai.ui.viewholder

import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.wstxda.switchai.databinding.ListItemAssistantReorderTipBinding
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView

class ReorderTipViewHolder(
    private val binding: ListItemAssistantReorderTipBinding
) : RecyclerView.ViewHolder(binding.root) {

    fun bind(tip: AssistantSelectorRecyclerView.ReorderTip, onDismissClicked: () -> Unit) {
        binding.tipTextView.setText(tip.text)
        binding.dismissButton.isVisible = tip.dismissible
        binding.dismissButton.setOnClickListener {
            onDismissClicked()
        }
    }
}
