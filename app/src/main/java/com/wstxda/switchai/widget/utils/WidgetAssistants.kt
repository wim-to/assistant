package com.wstxda.switchai.widget.utils

import android.content.Context
import androidx.core.content.edit
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.utils.Constants

/**
 * The pinned assistants: one ordered list shared by the picker's Pinned section and the widget.
 * The widget's main button is the default assistant; pinned modes of it sit on that button as
 * round buttons, and the rest of the list fills the widget's other buttons.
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
        migrateWidgetList(context)
        val keys = when (val value = prefs.all[Constants.CAT_PINNED_ASSISTANTS_KEY]) {
            is String -> value.split(',').filter { it.isNotEmpty() }
            is Set<*> -> value.filterIsInstance<String>()
            else -> INITIAL_PINS
        }
        return keys.filter { it in AssistantsMap.assistantActivity }.distinct()
    }

    /**
     * Versions 0.8 to 0.10 kept a separate list for the widget. It was the more recently
     * arranged one, so it becomes the pinned list.
     */
    fun migrateWidgetList(context: Context) {
        val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(Constants.WIDGET_ASSISTANTS_KEY, null) ?: return
        prefs.edit {
            putString(Constants.CAT_PINNED_ASSISTANTS_KEY, stored)
            remove(Constants.WIDGET_ASSISTANTS_KEY)
        }
    }

    fun setPinned(context: Context, keys: List<String>) {
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(Constants.CAT_PINNED_ASSISTANTS_KEY, keys.distinct().joinToString(","))
        }
        AssistantWidgetUpdater.updateAllWidgets(context)
    }

    /** The widget's pins: the pinned list without the default assistant and its folded modes. */
    fun shortcuts(context: Context): List<String> {
        val default = defaultAssistant(context)
        val pinned = pinned(context)
        val folded = foldedModes(default, pinned).toSet()
        return pinned.filterNot { it == default || it in folded }
    }

    /** Pinned modes of [default], such as Claude New chat, shown on the main button. */
    fun foldedModes(default: String, pinned: List<String>): List<String> =
        pinned.filter { AssistantsMap.assistantMode[it]?.first == default }.take(MAX_FOLDED_MODES)
}
