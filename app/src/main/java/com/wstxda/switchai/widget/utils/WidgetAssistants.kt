package com.wstxda.switchai.widget.utils

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.wstxda.switchai.logic.AssistantGroups
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.ui.ShortcutManager
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.utils.Constants

/**
 * What the picker pins and what the widget shows, chosen separately on the Assistants screen and
 * kept in the order of that screen's cards. The widget's main button is the default assistant;
 * its modes chosen for the widget sit on that button as round buttons, and the rest fill the
 * widget's other buttons.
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

    fun setDefaultAssistant(context: Context, key: String) {
        PreferenceManager.getDefaultSharedPreferences(context).edit {
            putString(Constants.DIGITAL_ASSISTANT_SELECT_PREF_KEY, key)
        }
        ShortcutManager(context).updateDynamicShortcuts()
        AssistantWidgetUpdater.updateAllWidgets(context)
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
        ShortcutManager(context).updateDynamicShortcuts()
        AssistantWidgetUpdater.updateAllWidgets(context)
    }

    /** What the widget shows. Until chosen on its own, the same as the picker's pins. */
    fun onWidget(context: Context): List<String> {
        val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(Constants.WIDGET_SHORTCUTS_KEY, null)
            ?: return pinned(context)
        return stored.split(',').filter { it in AssistantsMap.assistantActivity }.distinct()
    }

    fun setOnWidget(context: Context, keys: List<String>) {
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(Constants.WIDGET_SHORTCUTS_KEY, keys.distinct().joinToString(","))
        }
        ShortcutManager(context).updateDynamicShortcuts()
        AssistantWidgetUpdater.updateAllWidgets(context)
    }

    /** The order of the apps' cards on the Assistants screen, empty until arranged. */
    fun cardOrder(context: Context): List<String> =
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(Constants.ASSISTANT_ORDER_KEY, null)
            ?.split(',')?.filter { it.isNotEmpty() }.orEmpty()

    fun setCardOrder(context: Context, apps: List<String>) {
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(Constants.ASSISTANT_ORDER_KEY, apps.distinct().joinToString(","))
        }
        ShortcutManager(context).updateDynamicShortcuts()
    }

    /**
     * The assistants for the app icon's long-press menu: the main button, then everything on the
     * widget or pinned in the picker, in the order of the Assistants screen's cards.
     */
    fun launcherShortcuts(context: Context): List<String> {
        val default = defaultAssistant(context)
        val cards = cardOrder(context)
        return (listOf(default) + onWidget(context) + pinned(context)).distinct().sortedWith(
            compareBy(
                { key -> if (key == default) -1 else cards.indexOf(AssistantGroups.appOf(key)).takeIf { it >= 0 } ?: Int.MAX_VALUE },
                { key -> if (AssistantGroups.appOf(key) == key) 0 else 1 },
            )
        )
    }

    /**
     * The widget's small buttons: what it shows, without the default assistant and the modes
     * folded onto its button. A size with room for fewer round buttons ([maxModes]) keeps the
     * other modes as small buttons, so no mode chosen for the widget goes missing.
     */
    fun shortcuts(context: Context, maxModes: Int = MAX_FOLDED_MODES): List<String> {
        val default = defaultAssistant(context)
        val shown = onWidget(context)
        val folded = foldedModes(default, shown).take(maxModes).toSet()
        return shown.filterNot { it == default || it in folded }
    }

    /** Modes of [default] on the widget, such as Claude New chat, shown on the main button. */
    fun foldedModes(default: String, shown: List<String>): List<String> =
        shown.filter { AssistantsMap.assistantMode[it]?.first == default }.take(MAX_FOLDED_MODES)
}
