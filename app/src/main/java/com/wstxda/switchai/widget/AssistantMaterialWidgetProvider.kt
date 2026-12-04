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
import com.wstxda.switchai.utils.AssistantsMap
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

    /** The one-row layout as the widget shows it, for the debug build's preview screen. */
    internal fun previewRow(context: Context, tall: Boolean): RemoteViews = buildViews(
        context,
        AppWidgetManager.getInstance(context),
        AppWidgetManager.INVALID_APPWIDGET_ID,
        if (tall) Layout.ROW else Layout.ROW_SHORT,
        AssistantResourcesManager(context),
    )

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
            R.id.button_assistant,
            context.getString(R.string.widget_open_assistant, resources.getAssistantFullName(default))
        )
        views.setOnClickPendingIntent(
            R.id.button_assistant, openPendingIntent(context, appWidgetId, SLOT_DEFAULT, default)
        )
        views.setOnClickPendingIntent(R.id.button_more, pickerPendingIntent(context, appWidgetId))

        if (layout == Layout.LIST) {
            setupList(context, appWidgetManager, appWidgetId, views)
        } else {
            val shortcuts = WidgetAssistants.shortcuts(context)
            val modes = if (layout.showSlots) foldedModes(context, default, resources) else emptyList()
            setupModeButtons(context, appWidgetId, views, layout, resources, modes)
            // A main button with a mode on it takes the room of one more pin per mode.
            val slotCount = (layout.slots - modes.size).coerceAtLeast(0)
            setupSlots(
                context, appWidgetId, views, layout, slotCount, resources, shortcuts
            )
        }
        return views
    }

    private fun setupSlots(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        layout: Layout,
        slotCount: Int,
        resources: AssistantResourcesManager,
        pinned: List<String>,
    ) {
        val shortcuts = pinned.take(slotCount)
        views.setViewVisibility(
            R.id.slot_row, if (layout.showSlots && slotCount > 0) View.VISIBLE else View.GONE
        )

        SLOT_IDS.take(layout.slots).forEachIndexed { index, slot ->
            val (slotId, iconId, labelId) = slot
            val key = shortcuts.getOrNull(index)
            when {
                index >= slotCount -> views.setViewVisibility(slotId, View.GONE)

                key != null -> {
                    val name = resources.getAssistantFullName(key)
                    views.setViewVisibility(slotId, View.VISIBLE)
                    views.setImageViewResource(iconId, resources.getAssistantIcon(key))
                    setBadge(views, slot.badgeId, resources.getModeBadge(key))
                    // The logo already says which app, so a mode entry is labelled by its mode.
                    views.setTextViewText(
                        labelId,
                        resources.getAssistantMode(key) ?: resources.getAssistantName(key),
                    )
                    views.setContentDescription(
                        slotId, context.getString(R.string.widget_open_assistant, name)
                    )
                    views.setOnClickPendingIntent(
                        slotId, openPendingIntent(context, appWidgetId, index, key)
                    )
                }

                index == 0 && shortcuts.isEmpty() -> {
                    // Nothing pinned yet: the first slot opens the picker, where assistants are pinned.
                    val label = context.getString(R.string.widget_add_assistants)
                    views.setViewVisibility(slotId, View.VISIBLE)
                    views.setImageViewResource(iconId, R.drawable.ic_add)
                    setBadge(views, slot.badgeId, null)
                    views.setTextViewText(labelId, label)
                    views.setContentDescription(slotId, label)
                    views.setOnClickPendingIntent(slotId, pickerPendingIntent(context, appWidgetId))
                }

                else -> views.setViewVisibility(slotId, View.INVISIBLE)
            }
        }
    }

    /** Modes of the main assistant chosen for the widget, shown on its main button. */
    private fun foldedModes(
        context: Context, default: String, resources: AssistantResourcesManager,
    ): List<String> = WidgetAssistants.foldedModes(default, WidgetAssistants.onWidget(context))
        .filter { resources.getModeBadge(it) != null }

    private fun setupModeButtons(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        layout: Layout,
        resources: AssistantResourcesManager,
        modes: List<String>,
    ) {
        // The row and square buttons end in text; with round buttons the end padding shrinks.
        if (layout != Layout.GRID) {
            val endPadding = if (modes.isEmpty()) 18 else 8
            views.setViewPadding(R.id.button_assistant, dp(context, 14), 0, dp(context, endPadding), 0)
        }
        MODE_BUTTONS.forEachIndexed { index, buttonId ->
            val mode = modes.getOrNull(index)
            val badge = mode?.let { resources.getModeBadge(it) }
            if (mode == null || badge == null) {
                views.setViewVisibility(buttonId, View.GONE)
                return@forEachIndexed
            }
            views.setViewVisibility(buttonId, View.VISIBLE)
            views.setImageViewResource(buttonId, badge)
            views.setContentDescription(
                buttonId,
                context.getString(R.string.widget_open_assistant, resources.getAssistantFullName(mode)),
            )
            views.setOnClickPendingIntent(
                buttonId, openPendingIntent(context, appWidgetId, SLOT_MODE + index, mode)
            )
        }
    }

    private fun dp(context: Context, value: Int) =
        (value * context.resources.displayMetrics.density).toInt()

    private fun setBadge(views: RemoteViews, badgeId: Int, badgeRes: Int?) {
        if (badgeRes == null) {
            views.setViewVisibility(badgeId, View.GONE)
        } else {
            views.setImageViewResource(badgeId, badgeRes)
            views.setViewVisibility(badgeId, View.VISIBLE)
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

    private fun requestCode(appWidgetId: Int, slot: Int) = appWidgetId * 100 + slot

    /**
     * [minWidth] and [minHeight] (dp): the smallest size each layout fits in. On Android 12+ the
     * launcher picks, among the layouts that fit, the one whose size is closest to the widget's,
     * so these sit near real cell sizes (4×1 ≈ 350×60, 4×2 ≈ 350×230, 2×2 ≈ 170×180).
     */
    private enum class Layout(
        val resId: Int,
        val slots: Int,
        val minWidth: Float,
        val minHeight: Float,
        val showSlots: Boolean = true,
    ) {
        SINGLE(R.layout.widget_assistants_square, 0, 0f, 0f, showSlots = false),
        SQUARE(R.layout.widget_assistants_square, 2, 110f, 110f),
        ROW_SHORT(R.layout.widget_assistants_row_short, 3, 180f, 50f),
        ROW(R.layout.widget_assistants_row, 3, 180f, 88f),
        GRID(R.layout.widget_assistants_grid, 5, 250f, 110f),
        LIST(R.layout.widget_assistants_list, 0, 250f, 280f);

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

    private data class Slot(
        val id: Int,
        val iconId: Int,
        val labelId: Int,
        val badgeId: Int,
    )

    private companion object {
        const val SLOT_DEFAULT = 90
        const val SLOT_PICKER = 91
        const val SLOT_LIST = 93
        const val SLOT_MODE = 94

        val MODE_BUTTONS = listOf(R.id.button_mode, R.id.button_mode_2)

        val SLOT_IDS = listOf(
            Slot(R.id.slot_1, R.id.slot_1_icon, R.id.slot_1_label, R.id.slot_1_badge),
            Slot(R.id.slot_2, R.id.slot_2_icon, R.id.slot_2_label, R.id.slot_2_badge),
            Slot(R.id.slot_3, R.id.slot_3_icon, R.id.slot_3_label, R.id.slot_3_badge),
            Slot(R.id.slot_4, R.id.slot_4_icon, R.id.slot_4_label, R.id.slot_4_badge),
            Slot(R.id.slot_5, R.id.slot_5_icon, R.id.slot_5_label, R.id.slot_5_badge),
        )
    }
}
