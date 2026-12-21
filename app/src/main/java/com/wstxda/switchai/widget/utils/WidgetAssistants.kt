package com.wstxda.switchai.widget.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.wstxda.switchai.logic.AssistantSelection
import com.wstxda.switchai.logic.PackageChecker
import com.wstxda.switchai.logic.StoredChoices
import com.wstxda.switchai.ui.ShortcutManager
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.utils.Constants

/**
 * Reads and stores what the picker pins, what the widget shows, the main button and the order of
 * the Assistants screen's cards. The rules are in [AssistantSelection].
 */
object WidgetAssistants {

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)

    /** The choices for the apps installed now. Asks the system about each app, so call it once. */
    fun load(context: Context): AssistantSelection = AssistantSelection(
        stored = stored(context),
        installed = PackageChecker(context).installedAssistants(),
        nameOf = AssistantResourcesManager(context)::getAssistantName,
    )

    private fun stored(context: Context): StoredChoices {
        migrateWidgetList(context)
        val prefs = prefs(context)
        return StoredChoices(
            main = PreferenceManager.getDefaultSharedPreferences(context)
                .getString(Constants.DIGITAL_ASSISTANT_SELECT_PREF_KEY, null),
            picker = when (val value = prefs.all[Constants.CAT_PINNED_ASSISTANTS_KEY]) {
                is String -> value.toKeys()
                // Older versions stored an unordered set.
                is Set<*> -> value.filterIsInstance<String>()
                else -> null
            },
            widget = prefs.getString(Constants.WIDGET_SHORTCUTS_KEY, null)?.toKeys(),
            cardOrder = prefs.getString(Constants.ASSISTANT_ORDER_KEY, null)?.toKeys().orEmpty(),
        )
    }

    /** Stores [choices] and brings the widgets and the app icon's shortcuts in line with them. */
    fun save(context: Context, choices: StoredChoices) {
        choices.main?.let { main ->
            PreferenceManager.getDefaultSharedPreferences(context).edit {
                putString(Constants.DIGITAL_ASSISTANT_SELECT_PREF_KEY, main)
            }
        }
        prefs(context).edit {
            choices.picker?.let { putString(Constants.CAT_PINNED_ASSISTANTS_KEY, it.joinToString(",")) }
            choices.widget?.let { putString(Constants.WIDGET_SHORTCUTS_KEY, it.joinToString(",")) }
            if (choices.cardOrder.isNotEmpty()) {
                putString(Constants.ASSISTANT_ORDER_KEY, choices.cardOrder.joinToString(","))
            }
        }
        refresh(context)
    }

    fun refresh(context: Context) {
        ShortcutManager.requestUpdate(context)
        AssistantWidgetUpdater.updateAllWidgets(context)
    }

    /**
     * Versions 0.8 to 0.10 kept a separate list for the widget. It was the more recently
     * arranged one, so it becomes the pinned list.
     */
    private fun migrateWidgetList(context: Context) {
        val prefs = prefs(context)
        val stored = prefs.getString(Constants.WIDGET_ASSISTANTS_KEY, null) ?: return
        prefs.edit {
            putString(Constants.CAT_PINNED_ASSISTANTS_KEY, stored)
            remove(Constants.WIDGET_ASSISTANTS_KEY)
        }
    }

    private fun String.toKeys() = split(',').filter { it.isNotEmpty() }
}
