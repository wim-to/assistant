package com.wstxda.switchai.data

data class AssistantItem(
    val key: String,
    val name: String,
    val mode: String? = null,
    val iconRes: Int,
    val badgeRes: Int? = null,
    val isPinned: Boolean,
    val isInstalled: Boolean,
    /** Modes of this app listed right next to it, shown as round buttons on its row. */
    val modes: List<AssistantItem> = emptyList(),
    /** Extra line under the name, such as where it sits on the widget. */
    val note: String? = null,
    /** Whether the row shows its pin (or add/remove) button. */
    val canPin: Boolean = true,
)
