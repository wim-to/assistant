package com.wstxda.switchai.logic

import com.wstxda.switchai.data.AssistantItem

/** List logic of the assistant picker, kept free of Android so it can be unit tested. */
object AssistantSearch {

    /** Assistants whose name or mode contains [query], ignoring case. */
    fun filter(assistants: List<AssistantItem>, query: String): List<AssistantItem> {
        val needle = query.trim()
        if (needle.isEmpty()) return assistants
        return assistants.filter { assistant ->
            assistant.name.contains(needle, ignoreCase = true) ||
                assistant.mode?.contains(needle, ignoreCase = true) == true
        }
    }

    /**
     * The pinned keys after a drag. [dragged] holds the pinned keys that were on screen, in their
     * new order; pinned keys that were not on screen keep their place in the list.
     */
    fun mergeOrder(pinned: List<String>, dragged: List<String>): List<String> {
        val reordered = dragged.filter { it in pinned }.distinct().iterator()
        val onScreen = dragged.toSet()
        return pinned.map { key -> if (key in onScreen && reordered.hasNext()) reordered.next() else key }
    }
}
