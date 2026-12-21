package com.wstxda.switchai.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class AssistantGroupsTest {

    @Test
    fun `groups put the app before its modes, arranged apps before the rest by name`() {
        val groups = AssistantGroups.group(
            listOf("claude_code_assistant", "poe_assistant", "claude_assistant", "grok_assistant"),
            order = listOf("claude_assistant"),
            nameOf = { it },
        )
        assertEquals(
            listOf(
                listOf("claude_assistant", "claude_code_assistant"),
                listOf("grok_assistant"),
                listOf("poe_assistant"),
            ),
            groups,
        )
    }

    @Test
    fun `merging keeps hidden apps behind the app they followed`() {
        val stored = listOf("a", "x", "b", "c", "y")
        assertEquals(listOf("c", "y", "a", "x", "b"), AssistantGroups.mergeOrder(stored, listOf("c", "a", "b")))
    }

    @Test
    fun `merging never puts a hidden app above the top card`() {
        assertEquals(
            listOf("b", "x", "y", "a"), AssistantGroups.mergeOrder(listOf("x", "y", "a", "b"), listOf("b", "a")),
        )
    }

    @Test
    fun `merging takes new apps and an empty order as they come`() {
        assertEquals(listOf("b", "a"), AssistantGroups.mergeOrder(emptyList(), listOf("b", "a")))
        assertEquals(listOf("a", "x"), AssistantGroups.mergeOrder(listOf("a", "x"), listOf("a")))
    }
}
