package com.wstxda.switchai.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.core.net.toUri
import com.wstxda.switchai.R
import com.wstxda.switchai.activity.AssistantSelectorActivity
import com.wstxda.switchai.service.AssistantService
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.widget.utils.WidgetAssistantListService
import com.wstxda.switchai.widget.utils.WidgetAssistants

/**
 * The assistants widget: the default assistant as a big button, the pinned assistants beside it
 * and a button for the full picker. Every button starts the assistant's own launcher activity
 * through [AssistantService], so it works whether or not this app is the device assistant.
 */
class AssistantMaterialWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { updateWidget(context, appWidgetManager, it) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle,
    ) {
        updateWidget(context, appWidgetManager, appWidgetId)
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    }

    private fun updateWidget(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int,
    ) {
        val resources = AssistantResourcesManager(context)
        val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Let the launcher pick the layout for the size the widget really has, in either
            // orientation. Each size is the smallest the layout still fits in.
            RemoteViews(Layout.entries.associate { layout ->
                SizeF(layout.minWidth, layout.minHeight) to
                    buildViews(context, appWidgetManager, appWidgetId, layout, resources)
            })
        } else {
            val layout = Layout.forOptions(appWidgetManager.getAppWidgetOptions(appWidgetId))
            buildViews(context, appWidgetManager, appWidgetId, layout, resources)
        }
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun buildViews(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        layout: Layout,
        resources: AssistantResourcesManager,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layout.resId)

        val default = WidgetAssistants.defaultAssistant(context)
        val defaultName = resources.getAssistantName(default)
        views.setImageViewResource(R.id.button_assistant_icon, resources.getAssistantIcon(default))
        views.setTextViewText(R.id.button_assistant_title, defaultName)
        views.setContentDescription(
            R.id.button_assistant, context.getString(R.string.widget_open_assistant, defaultName)
        )
        views.setOnClickPendingIntent(
            R.id.button_assistant, openPendingIntent(context, appWidgetId, SLOT_DEFAULT, default)
        )
        views.setOnClickPendingIntent(R.id.button_more, pickerPendingIntent(context, appWidgetId))

        if (layout == Layout.LIST) {
            setupList(context, appWidgetManager, appWidgetId, views)
        } else {
            setupSlots(context, appWidgetId, views, layout, resources)
        }
        return views
    }

    private fun setupSlots(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        layout: Layout,
        resources: AssistantResourcesManager,
    ) {
        val shortcuts = WidgetAssistants.shortcuts(context).take(layout.slots)
        views.setViewVisibility(R.id.slot_row, if (layout.showSlots) View.VISIBLE else View.GONE)

        SLOT_IDS.take(layout.slots).forEachIndexed { index, (slotId, iconId, labelId) ->
            val key = shortcuts.getOrNull(index)
            when {
                key != null -> {
                    val name = resources.getAssistantName(key)
                    views.setViewVisibility(slotId, View.VISIBLE)
                    views.setImageViewResource(iconId, resources.getAssistantIcon(key))
                    views.setTextViewText(labelId, name)
                    views.setContentDescription(
                        slotId, context.getString(R.string.widget_open_assistant, name)
                    )
                    views.setOnClickPendingIntent(
                        slotId, openPendingIntent(context, appWidgetId, index, key)
                    )
                }

                index == 0 && shortcuts.isEmpty() -> {
                    // Nothing chosen yet: the first slot opens the app to choose.
                    val label = context.getString(R.string.widget_add_assistants)
                    views.setViewVisibility(slotId, View.VISIBLE)
                    views.setImageViewResource(iconId, R.drawable.ic_add)
                    views.setTextViewText(labelId, label)
                    views.setContentDescription(slotId, label)
                    views.setOnClickPendingIntent(slotId, settingsPendingIntent(context, appWidgetId))
                }

                else -> views.setViewVisibility(slotId, View.INVISIBLE)
            }
        }
    }

    private fun setupList(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, views: RemoteViews,
    ) {
        val serviceIntent = Intent(context, WidgetAssistantListService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = toUri(Intent.URI_INTENT_SCHEME).toUri()
        }
        @Suppress("DEPRECATION") views.setRemoteAdapter(R.id.assistant_list, serviceIntent)

        // Each row fills in its assistant key; the template must stay mutable for that.
        val template = PendingIntent.getActivity(
            context,
            requestCode(appWidgetId, SLOT_LIST),
            Intent(context, AssistantService::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        views.setPendingIntentTemplate(R.id.assistant_list, template)
        @Suppress("DEPRECATION") appWidgetManager.notifyAppWidgetViewDataChanged(
            appWidgetId, R.id.assistant_list
        )
    }

    private fun openPendingIntent(
        context: Context, appWidgetId: Int, slot: Int, assistantKey: String,
    ): PendingIntent {
        val intent = Intent(context, AssistantService::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(Constants.EXTRA_ASSISTANT_KEY, assistantKey)
        }
        return PendingIntent.getActivity(
            context,
            requestCode(appWidgetId, slot),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun pickerPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, AssistantSelectorActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            context,
            requestCode(appWidgetId, SLOT_PICKER),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun settingsPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent()
        return PendingIntent.getActivity(
            context,
            requestCode(appWidgetId, SLOT_SETTINGS),
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestCode(appWidgetId: Int, slot: Int) = appWidgetId * 100 + slot

    /** [minWidth] and [minHeight] (dp) are the smallest size each layout fits in. */
    private enum class Layout(
        val resId: Int,
        val slots: Int,
        val minWidth: Float,
        val minHeight: Float,
        val showSlots: Boolean = true,
    ) {
        SINGLE(R.layout.widget_assistants_square, 0, 0f, 0f, showSlots = false),
        SQUARE(R.layout.widget_assistants_square, 2, 100f, 100f),
        ROW(R.layout.widget_assistants_row, 3, 180f, 40f),
        GRID(R.layout.widget_assistants_grid, 5, 180f, 100f),
        LIST(R.layout.widget_assistants_list, 0, 180f, 280f);

        companion object {
            /** Before Android 12 the provider has to choose; use the portrait size. */
            fun forOptions(options: Bundle): Layout {
                val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
                if (width == 0 || height == 0) return GRID
                return entries.last { width >= it.minWidth && height >= it.minHeight }
            }
        }
    }

    private companion object {
        const val SLOT_DEFAULT = 90
        const val SLOT_PICKER = 91
        const val SLOT_SETTINGS = 92
        const val SLOT_LIST = 93

        val SLOT_IDS = listOf(
            Triple(R.id.slot_1, R.id.slot_1_icon, R.id.slot_1_label),
            Triple(R.id.slot_2, R.id.slot_2_icon, R.id.slot_2_label),
            Triple(R.id.slot_3, R.id.slot_3_icon, R.id.slot_3_label),
            Triple(R.id.slot_4, R.id.slot_4_icon, R.id.slot_4_label),
            Triple(R.id.slot_5, R.id.slot_5_icon, R.id.slot_5_label),
        )
    }
}
