package com.wstxda.switchai.widget

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.wstxda.switchai.R
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.widget.utils.WidgetAssistants

/** Rows of the tall widget: the default assistant first, then the pinned ones in their order. */
class WidgetAssistantList(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    @Volatile
    private var assistants: List<String> = emptyList()
    private val resources by lazy { AssistantResourcesManager(context) }

    override fun onCreate() {
        onDataSetChanged()
    }

    override fun onDataSetChanged() {
        assistants = listOf(WidgetAssistants.defaultAssistant(context)) +
            WidgetAssistants.shortcuts(context)
    }

    override fun onDestroy() {}

    override fun getCount(): Int = assistants.size

    override fun getViewAt(position: Int): RemoteViews {
        val key = assistants.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_assistants_list_item)
        val isDefault = position == 0
        val layout = if (isDefault) {
            R.layout.widget_assistants_list_item_default
        } else {
            R.layout.widget_assistants_list_item
        }
        val subtitle = when {
            isDefault -> context.getString(R.string.widget_default_assistant)
            key == INSTINCT -> context.getString(R.string.widget_instinct_subtitle)
            else -> resources.getAssistantMode(key)
        }

        return RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.assistant_name, resources.getAssistantName(key))
            setImageViewResource(R.id.assistant_icon, resources.getAssistantIcon(key))
            val badge = if (isDefault) null else resources.getModeBadge(key)
            if (badge != null) {
                setImageViewResource(R.id.assistant_badge, badge)
                setViewVisibility(R.id.assistant_badge, View.VISIBLE)
            } else {
                setViewVisibility(R.id.assistant_badge, View.GONE)
            }
            if (subtitle != null) {
                setTextViewText(R.id.assistant_subtitle, subtitle)
                setViewVisibility(R.id.assistant_subtitle, View.VISIBLE)
            } else {
                setViewVisibility(R.id.assistant_subtitle, View.GONE)
            }
            setOnClickFillInIntent(
                R.id.assistant_item_container,
                Intent().putExtra(Constants.EXTRA_ASSISTANT_KEY, key)
            )
        }
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 2
    override fun getItemId(position: Int): Long = assistants.getOrNull(position)?.hashCode()?.toLong() ?: position.toLong()
    override fun hasStableIds(): Boolean = true

    private companion object {
        const val INSTINCT = "instinct_assistant"
    }
}
