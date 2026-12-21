package com.wstxda.switchai.widget.utils

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import com.wstxda.switchai.logic.PackageChecker
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.widget.AssistantMaterialWidgetProvider

object AssistantWidgetUpdater {

    fun updateAllWidgets(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val componentName = ComponentName(context, AssistantMaterialWidgetProvider::class.java)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
        if (appWidgetIds.isNotEmpty()) {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
                component = componentName
            }
            context.sendBroadcast(intent)
        }
    }

    /** Redraws the widgets when an assistant app came or went since the last check. */
    fun updateIfAppsChanged(context: Context) {
        val prefs = context.getSharedPreferences(Constants.DEVICE_PREFS_NAME, Context.MODE_PRIVATE)
        val installed = PackageChecker(context).installedAssistants()
        if (prefs.getStringSet(Constants.INSTALLED_ASSISTANTS_KEY, null) == installed) return
        prefs.edit { putStringSet(Constants.INSTALLED_ASSISTANTS_KEY, installed) }
        updateAllWidgets(context)
    }
}
