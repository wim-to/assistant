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
            val (slotId, iconId, labelId, subtitleId) = slot
            val key = shortcuts.getOrNull(index)
            when {
                index >= slotCount -> views.setViewVisibility(slotId, View.GONE)

                key != null -> {
                    val name = resources.getAssistantFullName(key)
                    views.setViewVisibility(slotId, View.VISIBLE)
                    views.setImageViewResource(iconId, resources.getAssistantIcon(key))
                    // The app's name, and in small type under it the mode or where it opens.
                    views.setTextViewText(labelId, resources.getAssistantName(key))
                    setSubtitle(views, subtitleId, resources.getAssistantSubtitle(key))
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
                    setSubtitle(views, subtitleId, null)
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
        // With modes the main button becomes a split button: the assistant, then a segment per
        // mode, each shaped to sit against the next.
        val shapes = layout.shape
        views.setInt(
            R.id.button_assistant, "setBackgroundResource",
            if (modes.isEmpty()) shapes.whole else shapes.first,
        )
        if (shapes == Shape.PILL) {
            val endPadding = if (modes.isEmpty()) 18 else 14
            views.setViewPadding(R.id.button_assistant, dp(context, 14), 0, dp(context, endPadding), 0)
        }
        views.setViewVisibility(R.id.mode_bar, if (modes.isEmpty()) View.GONE else View.VISIBLE)
        MODE_BUTTONS.forEachIndexed { index, button ->
            val mode = modes.getOrNull(index)
            val glyph = mode?.let { resources.getModeBadge(it) }
            if (mode == null || glyph == null) {
                views.setViewVisibility(button.id, View.GONE)
                return@forEachIndexed
            }
            val isLast = index == modes.lastIndex
            views.setViewVisibility(button.id, View.VISIBLE)
            views.setInt(
                button.id, "setBackgroundResource",
                when {
                    modes.size == 1 -> shapes.only
                    isLast -> shapes.last
                    else -> shapes.middle
                },
            )
            views.setImageViewResource(button.iconId, glyph)
            // The 4x2 segment has room to name a lone mode; two share the width with glyphs only.
            views.setTextViewText(button.labelId, resources.getAssistantMode(mode).orEmpty())
            views.setViewVisibility(button.labelId, if (modes.size == 1) View.VISIBLE else View.GONE)
            views.setContentDescription(
                button.id,
                context.getString(R.string.widget_open_assistant, resources.getAssistantFullName(mode)),
            )
            views.setOnClickPendingIntent(
                button.id, openPendingIntent(context, appWidgetId, SLOT_MODE + index, mode)
            )
        }
    }

    private fun dp(context: Context, value: Int) =
        (value * context.resources.displayMetrics.density).toInt()

    private fun setSubtitle(views: RemoteViews, subtitleId: Int, text: String?) {
        // Invisible rather than gone, so names stay level across a row of the grid.
        views.setTextViewText(subtitleId, text.orEmpty())
        views.setViewVisibility(subtitleId, if (text == null) View.INVISIBLE else View.VISIBLE)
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
        val shape: Shape,
        val showSlots: Boolean = true,
    ) {
        SINGLE(R.layout.widget_assistants_square, 0, 0f, 0f, Shape.BLOCK, showSlots = false),
        SQUARE(R.layout.widget_assistants_square, 2, 110f, 110f, Shape.BLOCK),
        ROW_SHORT(R.layout.widget_assistants_row_short, 3, 180f, 50f, Shape.PILL),
        ROW(R.layout.widget_assistants_row, 3, 180f, 88f, Shape.PILL),
        GRID(R.layout.widget_assistants_grid, 5, 250f, 110f, Shape.HERO),
        LIST(R.layout.widget_assistants_list, 0, 250f, 280f, Shape.HERO);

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

    /**
     * Backgrounds of the split main button: [whole] without modes; with modes, [first] for the
     * assistant, then [middle] or [last] per mode, or [only] for a single mode.
     */
    private enum class Shape(
        val whole: Int, val first: Int, val middle: Int, val last: Int, val only: Int,
    ) {
        PILL(
            R.drawable.widget_assistants_pill, R.drawable.widget_split_pill_start,
            R.drawable.widget_split_middle, R.drawable.widget_split_pill_end,
            R.drawable.widget_split_pill_end,
        ),
        BLOCK(
            R.drawable.widget_assistants_hero, R.drawable.widget_split_block_start,
            R.drawable.widget_split_middle, R.drawable.widget_split_block_end,
            R.drawable.widget_split_block_end,
        ),
        HERO(
            R.drawable.widget_assistants_hero, R.drawable.widget_split_hero_top,
            R.drawable.widget_split_hero_bottom_start, R.drawable.widget_split_hero_bottom_end,
            R.drawable.widget_split_hero_bottom,
        ),
    }

    private data class Slot(
        val id: Int,
        val iconId: Int,
        val labelId: Int,
        val subtitleId: Int,
    )

    private data class ModeButton(val id: Int, val iconId: Int, val labelId: Int)

    private companion object {
        const val SLOT_DEFAULT = 90
        const val SLOT_PICKER = 91
        const val SLOT_LIST = 93
        const val SLOT_MODE = 94

        val MODE_BUTTONS = listOf(
            ModeButton(R.id.button_mode, R.id.button_mode_icon, R.id.button_mode_label),
            ModeButton(R.id.button_mode_2, R.id.button_mode_2_icon, R.id.button_mode_2_label),
        )

        val SLOT_IDS = listOf(
            Slot(R.id.slot_1, R.id.slot_1_icon, R.id.slot_1_label, R.id.slot_1_subtitle),
            Slot(R.id.slot_2, R.id.slot_2_icon, R.id.slot_2_label, R.id.slot_2_subtitle),
            Slot(R.id.slot_3, R.id.slot_3_icon, R.id.slot_3_label, R.id.slot_3_subtitle),
            Slot(R.id.slot_4, R.id.slot_4_icon, R.id.slot_4_label, R.id.slot_4_subtitle),
            Slot(R.id.slot_5, R.id.slot_5_icon, R.id.slot_5_label, R.id.slot_5_subtitle),
        )
    }
}
