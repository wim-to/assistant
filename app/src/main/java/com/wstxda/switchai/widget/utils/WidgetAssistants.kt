package com.wstxda.switchai.widget.utils

import android.content.Context
import androidx.core.content.edit
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.utils.Constants

/**
 * The assistants the widget shows. The widget has its own ordered list, set in the widget's
 * settings, apart from the picker's pinned assistants. Until it is set, it starts from the pins.
 */
object WidgetAssistants {

    const val FALLBACK_DEFAULT = "chatgpt_assistant"
    private val INITIAL_PINS = listOf("instinct_assistant")

    /** How many modes of the main assistant can show as round buttons on its button. */
    const val MAX_FOLDED_MODES = 2

    fun defaultAssistant(context: Context): String {
        val selected = PreferenceHelper(context).getString(
            Constants.DIGITAL_ASSISTANT_SELECT_PREF_KEY, null
        )
        return selected?.takeIf { it in AssistantsMap.assistantActivity } ?: FALLBACK_DEFAULT
    }

    fun pinned(context: Context): List<String> {
        val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        val keys = when (val value = prefs.all[Constants.CAT_PINNED_ASSISTANTS_KEY]) {
            is String -> value.split(',').filter { it.isNotEmpty() }
            is Set<*> -> value.filterIsInstance<String>()
            else -> INITIAL_PINS
        }
        return keys.filter { it in AssistantsMap.assistantActivity }.distinct()
    }

    /** The widget's assistants in order, the default assistant included where the user put it. */
    fun widgetList(context: Context): List<String> {
        val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(Constants.WIDGET_ASSISTANTS_KEY, null)
            ?: return (listOf(defaultAssistant(context)) + pinned(context)).distinct()
        return stored.split(',').filter { it in AssistantsMap.assistantActivity }.distinct()
    }

    fun setWidgetList(context: Context, keys: List<String>) {
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(Constants.WIDGET_ASSISTANTS_KEY, keys.distinct().joinToString(","))
        }
        AssistantWidgetUpdater.updateAllWidgets(context)
    }

    /** The widget's assistants without the default one, which already has the big button. */
    fun shortcuts(context: Context): List<String> {
        val default = defaultAssistant(context)
        return widgetList(context).filterNot { it == default }
    }

    /**
     * Modes of [default] placed right next to it in [list], such as Claude New chat just after
     * Claude. They show as round buttons on the main button instead of as pins of their own.
     */
    fun foldedModes(default: String, list: List<String>): List<String> {
        val index = list.indexOf(default)
        if (index < 0) return emptyList()
        fun isMode(key: String) = AssistantsMap.assistantMode[key]?.first == default
        val after = list.drop(index + 1).takeWhile(::isMode)
        val before = list.take(index).takeLastWhile(::isMode)
        return (after + before).take(MAX_FOLDED_MODES)
    }
}
