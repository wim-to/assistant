package com.wstxda.switchai.data

data class AssistantItem(
    val key: String,
    val name: String,
    val mode: String? = null,
    val iconRes: Int,
    val badgeRes: Int? = null,
    val isPinned: Boolean,
    val isInstalled: Boolean,
    val lastUsedTime: Long
)