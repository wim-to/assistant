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
        val mark = ClauderStatus.read(context)?.mark()
        val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Let the launcher pick the layout for the size the widget really has, in either
            // orientation. Each size is the smallest the layout still fits in.
            RemoteViews(Layout.entries.associate { layout ->
                SizeF(layout.minWidth, layout.minHeight) to
                    buildViews(context, appWidgetManager, appWidgetId, layout, resources, mark)
            })
        } else {
            val layout = Layout.forOptions(appWidgetManager.getAppWidgetOptions(appWidgetId))
            buildViews(context, appWidgetManager, appWidgetId, layout, resources, mark)
        }
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun buildViews(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        layout: Layout,
        resources: AssistantResourcesManager,
        mark: ClauderStatus.Mark?,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layout.resId)

        val default = WidgetAssistants.defaultAssistant(context)
        val defaultName = resources.getAssistantName(default)
        views.setImageViewResource(R.id.button_assistant_icon, resources.getAssistantIcon(default))
        views.setTextViewText(R.id.button_assistant_title, defaultName)
        val defaultMark = mark.takeIf { default == ClauderStatus.CLAUDE_KEY }
        views.setContentDescription(
            R.id.button_assistant, describe(context, defaultName, defaultMark)
        )
        setMark(views, HERO_MARK, defaultMark)
        views.setOnClickPendingIntent(
            R.id.button_assistant, openPendingIntent(context, appWidgetId, SLOT_DEFAULT, default)
        )
        views.setOnClickPendingIntent(R.id.button_more, pickerPendingIntent(context, appWidgetId))

        if (layout == Layout.LIST) {
            setupList(context, appWidgetManager, appWidgetId, views)
        } else {
            setupSlots(context, appWidgetId, views, layout, resources, mark)
        }
        return views
    }

    private fun setupSlots(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        layout: Layout,
        resources: AssistantResourcesManager,
        mark: ClauderStatus.Mark?,
    ) {
        val shortcuts = WidgetAssistants.shortcuts(context).take(layout.slots)
        views.setViewVisibility(R.id.slot_row, if (layout.showSlots) View.VISIBLE else View.GONE)

        SLOT_IDS.take(layout.slots).forEachIndexed { index, slot ->
            val (slotId, iconId, labelId) = slot
            val key = shortcuts.getOrNull(index)
            when {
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
                    val slotMark = mark.takeIf { key == ClauderStatus.CLAUDE_KEY }
                    setMark(views, slot.waitingId to slot.workingId, slotMark)
                    views.setContentDescription(slotId, describe(context, name, slotMark))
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
                    setMark(views, slot.waitingId to slot.workingId, null)
                    views.setTextViewText(labelId, label)
                    views.setContentDescription(slotId, label)
                    views.setOnClickPendingIntent(slotId, pickerPendingIntent(context, appWidgetId))
                }

                else -> views.setViewVisibility(slotId, View.INVISIBLE)
            }
        }
    }

    private fun setBadge(views: RemoteViews, badgeId: Int, badgeRes: Int?) {
        if (badgeRes == null) {
            views.setViewVisibility(badgeId, View.GONE)
        } else {
            views.setImageViewResource(badgeId, badgeRes)
            views.setViewVisibility(badgeId, View.VISIBLE)
        }
    }

    /** Clauder's mark on Claude's button: a count when sessions wait on you, else a spinner. */
    private fun setMark(views: RemoteViews, ids: Pair<Int, Int>, mark: ClauderStatus.Mark?) {
        val (waitingId, workingId) = ids
        if (mark is ClauderStatus.Mark.Waiting) {
            views.setTextViewText(waitingId, mark.count.toString())
            views.setViewVisibility(waitingId, View.VISIBLE)
        } else {
            views.setViewVisibility(waitingId, View.GONE)
        }
        views.setViewVisibility(
            workingId, if (mark == ClauderStatus.Mark.Working) View.VISIBLE else View.GONE
        )
    }

    private fun describe(context: Context, name: String, mark: ClauderStatus.Mark?): String {
        val open = context.getString(R.string.widget_open_assistant, name)
        return when (mark) {
            is ClauderStatus.Mark.Waiting -> context.getString(R.string.widget_claude_waiting, open, mark.count)
            ClauderStatus.Mark.Working -> context.getString(R.string.widget_claude_working, open)
            null -> open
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
        ROW(R.layout.widget_assistants_row, 3, 180f, 50f),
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
        val waitingId: Int,
        val workingId: Int,
    )

    private companion object {
        const val SLOT_DEFAULT = 90
        const val SLOT_PICKER = 91
        const val SLOT_LIST = 93

        val HERO_MARK = R.id.button_assistant_waiting to R.id.button_assistant_working

        val SLOT_IDS = listOf(
            Slot(
                R.id.slot_1, R.id.slot_1_icon, R.id.slot_1_label, R.id.slot_1_badge,
                R.id.slot_1_waiting, R.id.slot_1_working,
            ),
            Slot(
                R.id.slot_2, R.id.slot_2_icon, R.id.slot_2_label, R.id.slot_2_badge,
                R.id.slot_2_waiting, R.id.slot_2_working,
            ),
            Slot(
                R.id.slot_3, R.id.slot_3_icon, R.id.slot_3_label, R.id.slot_3_badge,
                R.id.slot_3_waiting, R.id.slot_3_working,
            ),
            Slot(
                R.id.slot_4, R.id.slot_4_icon, R.id.slot_4_label, R.id.slot_4_badge,
                R.id.slot_4_waiting, R.id.slot_4_working,
            ),
            Slot(
                R.id.slot_5, R.id.slot_5_icon, R.id.slot_5_label, R.id.slot_5_badge,
                R.id.slot_5_waiting, R.id.slot_5_working,
            ),
        )
    }
}
