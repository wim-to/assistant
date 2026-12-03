package com.wstxda.switchai.widget.utils

import android.content.Context
import androidx.core.content.edit
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.utils.Constants

/**
 * The assistants the widget shows. They are the pinned assistants, so the widget, the picker
 * and the "Widget assistants" setting all share one ordered list.
 */
object WidgetAssistants {

    const val FALLBACK_DEFAULT = "chatgpt_assistant"
    private val INITIAL_PINS = listOf("instinct_assistant")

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

    fun setPinned(context: Context, keys: List<String>) {
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(Constants.CAT_PINNED_ASSISTANTS_KEY, keys.distinct().joinToString(","))
        }
        AssistantWidgetUpdater.updateAllWidgets(context)
    }

    /** Pinned assistants without the default one, which already has the big button. */
    fun shortcuts(context: Context): List<String> {
        val default = defaultAssistant(context)
        return pinned(context).filterNot { it == default }
    }
}
