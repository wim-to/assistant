package com.wstxda.switchai.widget

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.wstxda.switchai.R
import com.wstxda.switchai.logic.AssistantSelection
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.widget.utils.WidgetAssistants

/**
 * Cells of the tall widget's grid: the pinned assistants in their order, then one cell that opens
 * the picker. The main assistant and its modes sit above the grid, so they are left out here.
 */
class WidgetAssistantList(
    private val context: Context,
    private val maxModes: Int = AssistantSelection.MAX_FOLDED_MODES,
) : RemoteViewsService.RemoteViewsFactory {

    companion object {
        const val EXTRA_MAX_MODES = "max_modes"
    }

    @Volatile
    private var assistants: List<String> = emptyList()
    private val resources by lazy { AssistantResourcesManager(context) }

    override fun onCreate() {
        onDataSetChanged()
    }

    override fun onDataSetChanged() {
        assistants = WidgetAssistants.load(context).smallButtons(maxModes)
    }

    override fun onDestroy() {}

    override fun getCount(): Int = assistants.size + 1

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_assistants_grid_item)
        val key = assistants.getOrNull(position) ?: return views.asPickerCell()
        return views.apply {
            setImageViewResource(R.id.assistant_icon, resources.getAssistantIcon(key))
            setInt(R.id.assistant_icon, "setBackgroundResource", R.drawable.widget_assistants_circle)
            setInt(R.id.assistant_icon, "setColorFilter", context.getColor(R.color.widget_on_pin_container))
            setTextViewText(R.id.assistant_name, resources.getAssistantName(key))
            // Invisible rather than gone, so names stay level across a row.
            val subtitle = resources.getAssistantSubtitle(key)
            setTextViewText(R.id.assistant_subtitle, subtitle.orEmpty())
            setViewVisibility(
                R.id.assistant_subtitle, if (subtitle == null) View.INVISIBLE else View.VISIBLE
            )
            setContentDescription(
                R.id.assistant_item_container,
                context.getString(R.string.widget_open_assistant, resources.getAssistantFullName(key)),
            )
            setOnClickFillInIntent(
                R.id.assistant_item_container,
                Intent().putExtra(Constants.EXTRA_ASSISTANT_KEY, key)
            )
        }
    }

    /** The last cell: three dots without a circle, like the other sizes' picker button. */
    private fun RemoteViews.asPickerCell(): RemoteViews = apply {
        setImageViewResource(R.id.assistant_icon, R.drawable.ic_select)
        setInt(R.id.assistant_icon, "setBackgroundResource", 0)
        setInt(R.id.assistant_icon, "setColorFilter", context.getColor(R.color.widget_on_surface_variant))
        setTextViewText(R.id.assistant_name, context.getString(R.string.widget_more_label))
        setTextViewText(R.id.assistant_subtitle, "")
        setViewVisibility(R.id.assistant_subtitle, View.INVISIBLE)
        setContentDescription(
            R.id.assistant_item_container, context.getString(R.string.widget_all_assistants)
        )
        setOnClickFillInIntent(
            R.id.assistant_item_container,
            Intent().putExtra(Constants.EXTRA_OPEN_PICKER, true)
        )
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long =
        assistants.getOrNull(position)?.hashCode()?.toLong() ?: -1L
    override fun hasStableIds(): Boolean = true
}
