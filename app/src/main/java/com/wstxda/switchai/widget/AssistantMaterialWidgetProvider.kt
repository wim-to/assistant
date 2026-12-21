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
import com.wstxda.switchai.logic.AssistantSelection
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
        val selection = WidgetAssistants.load(context)
        val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Let the launcher pick the layout for the size the widget really has, in either
            // orientation. It takes the closest size that fits, and since these sizes form a
            // grid, that is the one with the most columns and rows the widget has room for.
            RemoteViews(SIZES.associate { (width, height) ->
                SizeF(width, height) to buildViews(
                    context, appWidgetManager, appWidgetId, Layout.forSize(width, height), resources, selection
                )
            })
        } else {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            // Before Android 12 the provider has to choose; use the portrait size.
            val layout = if (width == 0 || height == 0) {
                Layout.forSize(WIDE, TWO_ROWS)
            } else {
                Layout.forSize(width.toFloat(), height.toFloat())
            }
            buildViews(context, appWidgetManager, appWidgetId, layout, resources, selection)
        }
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    /** The one-row layout as the widget shows it, for the debug build's preview screen. */
    internal fun previewRow(context: Context, tall: Boolean): RemoteViews = buildViews(
        context,
        AppWidgetManager.getInstance(context),
        AppWidgetManager.INVALID_APPWIDGET_ID,
        Layout.forSize(WIDE, if (tall) TALL_ROW else 0f),
        AssistantResourcesManager(context),
        WidgetAssistants.load(context),
    )

    private fun buildViews(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        layout: Layout,
        resources: AssistantResourcesManager,
        selection: AssistantSelection,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layout.resId)

        val default = selection.main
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

        val modes = selection.foldedModes.filter { resources.getModeBadge(it) != null }.take(layout.maxModes)
        setupModeButtons(context, appWidgetId, views, layout, resources, modes)
        if (layout.kind == Kind.ROW) {
            val showTitle = layout.rowTitle && modes.size <= 1
            views.setViewVisibility(
                R.id.button_assistant_title, if (showTitle) View.VISIBLE else View.GONE
            )
            val endPadding = when {
                !showTitle -> if (modes.isEmpty()) 12 else 8
                modes.isEmpty() -> 18
                else -> 14
            }
            views.setViewPadding(
                R.id.button_assistant,
                dp(context, if (showTitle) 14 else 12), 0, dp(context, endPadding), 0,
            )
        }

        if (layout.kind == Kind.TALL) {
            setupGrid(context, appWidgetManager, appWidgetId, views, layout.maxModes)
        } else if (layout.kind != Kind.TINY) {
            val shown = if (layout.kind == Kind.ROW) {
                layout.slots.take(rowPins(layout, modes.size))
            } else {
                layout.slots
            }
            setupSlots(
                context, appWidgetId, views, layout, shown, resources, selection,
            )
        }
        return views
    }

    /**
     * How many pins a row has room for once the split button takes its share: every cell,
     * the picker's included, gets at least [ROW_CELL] dp so the circles keep a gap between them.
     */
    private fun rowPins(layout: Layout, modes: Int): Int {
        val showTitle = layout.rowTitle && modes <= 1
        val button = (if (showTitle) ROW_BUTTON_WITH_NAME else ROW_BUTTON_ICON) + modes * ROW_MODE
        val cells = ((layout.rowWidth - ROW_PADDING - button) / ROW_CELL).toInt()
        return (cells - 1).coerceIn(0, layout.slots.size)
    }

    /**
     * Fills the layout's pin buttons: [shown] are the indexes into [SLOT_IDS] that get a pin, in
     * order. The layout's other slots are hidden, so the remaining cells share the width.
     */
    private fun setupSlots(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        layout: Layout,
        shown: List<Int>,
        resources: AssistantResourcesManager,
        selection: AssistantSelection,
    ) {
        val pinned = selection.smallButtons(layout.maxModes)
        val visible = pinned.take(shown.size) + selection.main
        views.setViewVisibility(R.id.slot_row, if (shown.isEmpty()) View.GONE else View.VISIBLE)

        SLOT_IDS.take(layout.slotsInLayout).forEachIndexed { index, slot ->
            val (slotId, iconId, labelId, subtitleId) = slot
            val position = shown.indexOf(index)
            val key = pinned.getOrNull(position)
            when {
                position < 0 -> views.setViewVisibility(slotId, View.GONE)

                key != null -> {
                    val name = resources.getAssistantFullName(key)
                    views.setViewVisibility(slotId, View.VISIBLE)
                    // The app's name, and in small type under it the mode or where it opens. Without
                    // room for that line, a mode next to its own app shows its mode instead.
                    val asMode = !layout.subtitles && selection.needsMode(key, visible)
                    val glyph = resources.getModeBadge(key).takeIf { asMode && layout.kind == Kind.ROW }
                    views.setImageViewResource(iconId, glyph ?: resources.getAssistantIcon(key))
                    views.setTextViewText(
                        labelId,
                        resources.getAssistantMode(key).takeIf { asMode } ?: resources.getAssistantName(key),
                    )
                    setSubtitle(
                        views, subtitleId,
                        resources.getAssistantSubtitle(key).takeIf { layout.subtitles },
                        layout.subtitles,
                    )
                    views.setContentDescription(
                        slotId, context.getString(R.string.widget_open_assistant, name)
                    )
                    views.setOnClickPendingIntent(
                        slotId, openPendingIntent(context, appWidgetId, index, key)
                    )
                }

                position == 0 && pinned.isEmpty() -> {
                    // Nothing pinned yet: the first slot opens the picker, where assistants are pinned.
                    val label = context.getString(R.string.widget_add_assistants)
                    views.setViewVisibility(slotId, View.VISIBLE)
                    views.setImageViewResource(iconId, R.drawable.ic_add)
                    setSubtitle(views, subtitleId, null, layout.subtitles)
                    views.setTextViewText(labelId, label)
                    views.setContentDescription(slotId, label)
                    views.setOnClickPendingIntent(slotId, pickerPendingIntent(context, appWidgetId))
                }

                // Fewer pins than cells: keep the cell, empty, so the columns stay in line.
                else -> views.setViewVisibility(slotId, View.INVISIBLE)
            }
        }
    }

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
            // Wide layouts have room to name a lone mode; two share the width with glyphs only.
            views.setTextViewText(button.labelId, resources.getAssistantMode(mode).orEmpty())
            views.setViewVisibility(
                button.labelId, if (modes.size == 1 && layout.modeLabel) View.VISIBLE else View.GONE
            )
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

    private fun setSubtitle(views: RemoteViews, subtitleId: Int, text: String?, shown: Boolean) {
        // Invisible rather than gone, so names stay level across a row of the grid.
        views.setTextViewText(subtitleId, text.orEmpty())
        views.setViewVisibility(
            subtitleId,
            when {
                !shown -> View.GONE
                text == null -> View.INVISIBLE
                else -> View.VISIBLE
            },
        )
    }

    private fun setupGrid(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, views: RemoteViews,
        maxModes: Int,
    ) {
        val serviceIntent = Intent(context, WidgetAssistantListService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            // Modes that don't fit on the main button show in the grid (see AssistantSelection.smallButtons).
            putExtra(WidgetAssistantList.EXTRA_MAX_MODES, maxModes)
            data = toUri(Intent.URI_INTENT_SCHEME).toUri()
        }
        @Suppress("DEPRECATION") views.setRemoteAdapter(R.id.assistant_grid, serviceIntent)

        // Each row fills in its assistant key; the template must stay mutable for that.
        val template = PendingIntent.getActivity(
            context,
            requestCode(appWidgetId, SLOT_LIST),
            Intent(context, AssistantService::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        views.setPendingIntentTemplate(R.id.assistant_grid, template)
        @Suppress("DEPRECATION") appWidgetManager.notifyAppWidgetViewDataChanged(
            appWidgetId, R.id.assistant_grid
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

    private enum class Kind { TINY, ROW, SQUARE, GRID, TALL }

    /**
     * One drawn layout. [slots] are the indexes into [SLOT_IDS] that hold pins, in order;
     * [slotsInLayout] is how many slot views the layout file has.
     */
    private enum class Layout(
        val resId: Int,
        val kind: Kind,
        val shape: Shape,
        val slots: List<Int> = emptyList(),
        val slotsInLayout: Int = 0,
        val maxModes: Int = AssistantSelection.MAX_FOLDED_MODES,
        val rowTitle: Boolean = false,
        /** A row's usual width on a Pixel (dp), to work out how many pins fit beside the button. */
        val rowWidth: Float = 0f,
        val subtitles: Boolean = false,
        val modeLabel: Boolean = false,
    ) {
        /** 1 column: the main assistant alone. */
        TINY(R.layout.widget_assistants_tiny, Kind.TINY, Shape.BLOCK, maxModes = 0),

        /** 2×1: the main button and the picker; no room for a mode beside them. */
        ROW_NARROW_SHORT(
            R.layout.widget_assistants_row_short, Kind.ROW, Shape.PILL,
            slots = listOf(0, 1, 2), slotsInLayout = 3, maxModes = 0, rowWidth = 141f,
        ),
        ROW_NARROW(
            R.layout.widget_assistants_row, Kind.ROW, Shape.PILL,
            slots = listOf(0, 1, 2), slotsInLayout = 3, maxModes = 0, rowWidth = 141f,
        ),

        /** 3×1: the split pill as icons, then as many pins as keep their gaps. */
        ROW_MEDIUM_SHORT(
            R.layout.widget_assistants_row_short, Kind.ROW, Shape.PILL,
            slots = listOf(0, 1, 2), slotsInLayout = 3, rowWidth = 219f,
        ),
        ROW_MEDIUM(
            R.layout.widget_assistants_row, Kind.ROW, Shape.PILL,
            slots = listOf(0, 1, 2), slotsInLayout = 3, rowWidth = 219f,
        ),

        /** 4×1: the split pill as icons, then the pins that fit. */
        ROW_WIDE_SHORT(
            R.layout.widget_assistants_row_short, Kind.ROW, Shape.PILL,
            slots = listOf(0, 1, 2), slotsInLayout = 3, rowWidth = 297f,
        ),
        ROW_WIDE(
            R.layout.widget_assistants_row, Kind.ROW, Shape.PILL,
            slots = listOf(0, 1, 2), slotsInLayout = 3, rowWidth = 297f,
        ),

        /** 5×1 and wider: the name (unless two modes need the room), then the pins that fit. */
        ROW_FULL_SHORT(
            R.layout.widget_assistants_row_short, Kind.ROW, Shape.PILL,
            slots = listOf(0, 1, 2), slotsInLayout = 3, rowTitle = true, rowWidth = 373f,
        ),
        ROW_FULL(
            R.layout.widget_assistants_row, Kind.ROW, Shape.PILL,
            slots = listOf(0, 1, 2), slotsInLayout = 3, rowTitle = true, rowWidth = 373f,
        ),

        /** 2×2: a split pill with the name, then three pins with names and the picker. */
        SQUARE(
            R.layout.widget_assistants_square, Kind.SQUARE, Shape.PILL,
            slots = listOf(0, 1, 2), slotsInLayout = 3, maxModes = 1,
        ),

        /** 4×2: three columns, five pins and the picker; the mode segment as a glyph. */
        GRID_WIDE(
            R.layout.widget_assistants_grid, Kind.GRID, Shape.HERO,
            slots = listOf(0, 1, 2, 3, 4), slotsInLayout = 5, subtitles = true,
        ),

        /** 5×2 and wider: as 4×2, with room to name the mode. */
        GRID_FULL(
            R.layout.widget_assistants_grid, Kind.GRID, Shape.HERO,
            slots = listOf(0, 1, 2, 3, 4), slotsInLayout = 5, subtitles = true, modeLabel = true,
        ),

        /** Three rows or more: the split bar on top, a grid of every pin under it. */
        TALL_NARROW(R.layout.widget_assistants_tall_narrow, Kind.TALL, Shape.PILL, maxModes = 1),
        TALL_WIDE(R.layout.widget_assistants_tall, Kind.TALL, Shape.BLOCK, modeLabel = true);

        companion object {
            /** The layout for a widget of [width] × [height] dp. */
            fun forSize(width: Float, height: Float): Layout {
                val column = COLUMNS.indexOfLast { width >= it }
                val row = ROWS.indexOfLast { height >= it }
                return when {
                    column == 0 -> TINY
                    row >= 3 -> if (column == 1) TALL_NARROW else TALL_WIDE
                    // 3×2 is too narrow for the hero tile beside a grid, so it uses the 2×2 layout.
                    row == 2 -> when (column) {
                        1, 2 -> SQUARE
                        3 -> GRID_WIDE
                        else -> GRID_FULL
                    }
                    else -> {
                        val short = row == 0
                        when (column) {
                            1 -> if (short) ROW_NARROW_SHORT else ROW_NARROW
                            2 -> if (short) ROW_MEDIUM_SHORT else ROW_MEDIUM
                            3 -> if (short) ROW_WIDE_SHORT else ROW_WIDE
                            else -> if (short) ROW_FULL_SHORT else ROW_FULL
                        }
                    }
                }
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
        /**
         * Where the layouts change (dp). On a 5-column Pixel home screen a widget is about 63,
         * 141, 219, 297 or 373 dp wide and 100 dp tall per row, so these sit between 1 to 5
         * columns, and between a short row, a row, 2 rows and 3 rows.
         */
        val COLUMNS = listOf(0f, 110f, 190f, 270f, 350f)
        val ROWS = listOf(0f, TALL_ROW, 150f, 260f)

        /**
         * Every column and row boundary, at most the 16 sizes a RemoteViews takes. One column is
         * always TINY, so it needs one size; a 2-column row shorter than [TALL_ROW] is left out
         * to stay within 16 and gets TINY too.
         */
        val SIZES = listOf(0f to 0f) +
            COLUMNS.drop(1).flatMap { width -> ROWS.map { height -> width to height } }
                .filterNot { (width, height) -> width == COLUMNS[1] && height == 0f }

        const val SLOT_DEFAULT = 90
        const val SLOT_PICKER = 91
        const val SLOT_LIST = 93
        const val SLOT_MODE = 94

        /** A row this tall gets the bar of fixed height instead of one that fills it. */
        const val TALL_ROW = 88f

        /** Widths in a row (dp): its padding, the split button's parts and the least per cell. */
        const val ROW_PADDING = 30f
        const val ROW_BUTTON_WITH_NAME = 124f
        const val ROW_BUTTON_ICON = 60f
        const val ROW_MODE = 50f
        const val ROW_CELL = 52f
        const val WIDE = 350f
        const val TWO_ROWS = 200f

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
