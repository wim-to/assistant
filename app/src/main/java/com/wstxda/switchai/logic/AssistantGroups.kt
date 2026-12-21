package com.wstxda.switchai.logic

import com.wstxda.switchai.utils.AssistantsMap

/** Assistants grouped per app, as the cards of the Assistants screen: the app, then its modes. */
object AssistantGroups {

    /** The app a key belongs to: the key itself, or the app of a mode such as Claude New chat. */
    fun appOf(key: String): String = AssistantsMap.assistantMode[key]?.first ?: key

    /**
     * Groups [keys] per app. Apps in [order] come first, in that order, then the rest by name.
     * Inside a group the app comes first, then its modes in their fixed order.
     */
    fun group(
        keys: Collection<String>, order: List<String>, nameOf: (String) -> String,
    ): List<List<String>> {
        val byApp = keys.distinct().groupBy(::appOf)
        val modeOrder = AssistantsMap.assistantMode.keys.toList()
        fun rank(app: String) = order.indexOf(app).let { if (it < 0) Int.MAX_VALUE else it }
        return byApp.keys
            .sortedWith(compareBy<String> { rank(it) }.thenBy { nameOf(it).lowercase() })
            .map { app -> byApp.getValue(app).sortedBy { if (it == app) -1 else modeOrder.indexOf(it) } }
    }

    /** [chosen] in the order of [groups]; chosen keys outside the groups keep their place at the end. */
    fun arrange(chosen: Collection<String>, groups: List<List<String>>): List<String> {
        val listed = groups.flatten()
        val set = chosen.toSet()
        return listed.filter { it in set } + chosen.filterNot { it in listed }.distinct()
    }

    /**
     * [visible] as the new order of the cards. Apps of [stored] that aren't visible, because they
     * aren't installed now, stay behind the app they followed, but never above the top card.
     */
    fun mergeOrder(stored: List<String>, visible: List<String>): List<String> {
        val result = visible.distinct().toMutableList()
        var previous = visible.firstOrNull()
        stored.distinct().forEach { app ->
            if (app !in visible) result.add(result.indexOf(previous) + 1, app)
            previous = app
        }
        return result
    }
}
