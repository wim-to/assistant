package com.wstxda.switchai.debug

import android.app.Activity
import android.os.Bundle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.wstxda.switchai.R
import com.wstxda.switchai.data.AssistantItem
import com.wstxda.switchai.ui.adapter.AssistantSelectorAdapter
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView.AssistantSelector
import com.wstxda.switchai.ui.utils.AssistantResourcesManager

/** Picker rows and Assistants screen rows, with mode buttons, for the emulator's screenshots. */
class RowPreviewActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.AppTheme)
        super.onCreate(savedInstanceState)
        val res = AssistantResourcesManager(this)
        fun item(key: String, modes: List<String> = emptyList(), pinned: Boolean = false): AssistantItem =
            AssistantItem(
                key = key,
                name = res.getAssistantName(key),
                mode = res.getAssistantMode(key),
                iconRes = res.getAssistantIcon(key),
                badgeRes = res.getModeBadge(key),
                isPinned = pinned,
                isInstalled = true,
                modes = modes.map { item(it) },
            )
        val rows = listOf(
            item("claude_assistant", listOf("claude_code_assistant", "claude_new_chat_assistant")),
            item("instinct_assistant"),
            item("google_ai_mode_assistant"),
            item("notion_assistant", listOf("notion_ai_assistant")),
        )
        val list = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(context)
            setPadding(48, 120, 48, 48)
            clipToPadding = false
        }
        val picker = AssistantSelectorAdapter({}, {}, {}, pinStyle = AssistantSelectorAdapter.PinStyle.NONE)
        val editor = AssistantSelectorAdapter({}, {}, {}, pinStyle = AssistantSelectorAdapter.PinStyle.WIDGET)
        list.adapter = androidx.recyclerview.widget.ConcatAdapter(picker, editor)
        picker.submitList(rows.map { AssistantSelector(it) })
        editor.submitList(rows.map { AssistantSelector(it.copy(modes = emptyList(), isPinned = true)) })
        setContentView(list)
    }
}
