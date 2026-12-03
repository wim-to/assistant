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
import androidx.core.content.ContextCompat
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
        // Read once per update; every layout size shows the same counts.
        val clauder = ClauderStatus.read(context)?.takeUnless { it.isEmpty }
        val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Let the launcher pick the layout for the size the widget really has, in either
            // orientation. Each size is the smallest the layout still fits in.
            RemoteViews(Layout.entries.associate { layout ->
                SizeF(layout.minWidth, layout.minHeight) to
                    buildViews(context, appWidgetManager, appWidgetId, layout, resources, clauder)
            })
        } else {
            val layout = Layout.forOptions(appWidgetManager.getAppWidgetOptions(appWidgetId))
            buildViews(context, appWidgetManager, appWidgetId, layout, resources, clauder)
        }
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun buildViews(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        layout: Layout,
        resources: AssistantResourcesManager,
        clauder: ClauderStatus?,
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
        setupClauder(context, appWidgetId, views, layout, clauder)
        return views
    }

    /**
     * Clauder's status: a row of pills in the larger sizes; in the 1-row sizes, which have no room
     * for a row, the most urgent count takes the last pin's place. Hidden when nothing is going on.
     */
    private fun setupClauder(
        context: Context, appWidgetId: Int, views: RemoteViews, layout: Layout, clauder: ClauderStatus?,
    ) {
        val open = PendingIntent.getActivity(
            context,
            requestCode(appWidgetId, SLOT_CLAUDER),
            ClauderStatus.sessionsIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (layout.compactStatus) {
            val urgent = clauder?.mostUrgent()
            if (urgent == null) {
                views.setViewVisibility(R.id.clauder_compact, View.GONE)
                return
            }
            val (kind, count) = urgent
            val label = context.getString(labelOf(kind))
            val needsYou = kind == ClauderStatus.Kind.WAITING
            views.setViewVisibility(R.id.slot_4, View.GONE)
            views.setViewVisibility(R.id.clauder_compact, View.VISIBLE)
            views.setTextViewText(R.id.clauder_compact_count, count.toString())
            views.setTextViewText(R.id.clauder_compact_label, label)
            views.setInt(
                R.id.clauder_compact_count, "setBackgroundResource",
                if (needsYou) R.drawable.widget_status_circle_urgent else R.drawable.widget_status_circle,
            )
            views.setTextColor(
                R.id.clauder_compact_count,
                ContextCompat.getColor(
                    context, if (needsYou) R.color.widget_on_primary else R.color.widget_on_secondary_container
                ),
            )
            views.setContentDescription(
                R.id.clauder_compact, "$count $label · ${context.getString(R.string.clauder_status_open)}"
            )
            views.setOnClickPendingIntent(R.id.clauder_compact, open)
            return
        }
        if (clauder == null || !layout.showSlots) {
            views.setViewVisibility(R.id.clauder_status, View.GONE)
            return
        }
        views.setViewVisibility(R.id.clauder_status, View.VISIBLE)
        views.setContentDescription(R.id.clauder_status, context.getString(R.string.clauder_status_open))
        views.setOnClickPendingIntent(R.id.clauder_status, open)
        listOf(
            Triple(R.id.status_waiting, R.id.status_waiting_count, clauder.waiting),
            Triple(R.id.status_working, R.id.status_working_count, clauder.working),
            Triple(R.id.status_review, R.id.status_review_count, clauder.review),
        ).forEach { (pill, countView, count) ->
            views.setViewVisibility(pill, if (count > 0) View.VISIBLE else View.GONE)
            views.setTextViewText(countView, count.toString())
        }
    }

    private fun labelOf(kind: ClauderStatus.Kind) = when (kind) {
        ClauderStatus.Kind.WAITING -> R.string.clauder_status_waiting
        ClauderStatus.Kind.WORKING -> R.string.clauder_status_working
        ClauderStatus.Kind.REVIEW -> R.string.clauder_status_review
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
                    setBadge(views, slot.badgeId, null)
                    views.setTextViewText(labelId, label)
                    views.setContentDescription(slotId, label)
                    views.setOnClickPendingIntent(slotId, settingsPendingIntent(context, appWidgetId))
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
        /** 1-row sizes: Clauder's most urgent count replaces the last pin instead of a row. */
        val compactStatus: Boolean = false,
    ) {
        SINGLE(R.layout.widget_assistants_square, 0, 0f, 0f, showSlots = false),
        SQUARE(R.layout.widget_assistants_square, 3, 110f, 110f),
        ROW_COMPACT(R.layout.widget_assistants_row_compact, 4, 180f, 50f, compactStatus = true),
        ROW(R.layout.widget_assistants_row, 4, 290f, 50f, compactStatus = true),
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

    private data class Slot(val id: Int, val iconId: Int, val labelId: Int, val badgeId: Int)

    private companion object {
        const val SLOT_DEFAULT = 90
        const val SLOT_PICKER = 91
        const val SLOT_SETTINGS = 92
        const val SLOT_LIST = 93
        const val SLOT_CLAUDER = 94

        val SLOT_IDS = listOf(
            Slot(R.id.slot_1, R.id.slot_1_icon, R.id.slot_1_label, R.id.slot_1_badge),
            Slot(R.id.slot_2, R.id.slot_2_icon, R.id.slot_2_label, R.id.slot_2_badge),
            Slot(R.id.slot_3, R.id.slot_3_icon, R.id.slot_3_label, R.id.slot_3_badge),
            Slot(R.id.slot_4, R.id.slot_4_icon, R.id.slot_4_label, R.id.slot_4_badge),
            Slot(R.id.slot_5, R.id.slot_5_icon, R.id.slot_5_label, R.id.slot_5_badge),
        )
    }
}
