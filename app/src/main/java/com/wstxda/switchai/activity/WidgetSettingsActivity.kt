package com.wstxda.switchai.activity

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.checkbox.MaterialCheckBox
import com.wstxda.switchai.R
import com.wstxda.switchai.logic.PackageChecker
import com.wstxda.switchai.ui.ThemeManager
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.ui.utils.showModeBadge
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.widget.utils.WidgetAssistants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The widget's own settings: which assistants it shows and in which order. Changes save at once.
 * It also opens from the widget itself (long-press, then Settings), as its configure activity.
 */
class WidgetSettingsActivity : BaseActivity() {

    private class Row(
        val key: String,
        val name: String,
        val iconRes: Int,
        val badgeRes: Int?,
        var checked: Boolean,
    )

    private val rows = mutableListOf<Row>()
    private val adapter = RowAdapter()
    private lateinit var touchHelper: ItemTouchHelper
    private lateinit var resources: AssistantResourcesManager
    private var defaultKey = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applyDynamicColor(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_widget_settings)
        setupToolbar(findViewById<MaterialToolbar>(R.id.toolbar))
        title = getString(R.string.widget_settings_title)

        // Opened as the widget's configure activity: report success so the widget stays.
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }

        resources = AssistantResourcesManager(this)
        val list = findViewById<RecyclerView>(R.id.widget_assistants_list)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter
        touchHelper = ItemTouchHelper(ReorderCallback()).also { it.attachToRecyclerView(list) }
        loadRows()
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun loadRows() {
        val context = applicationContext
        lifecycleScope.launch {
            val (chosen, installed) = withContext(Dispatchers.IO) {
                WidgetAssistants.widgetList(context) to PackageChecker(context).installedAssistants()
            }
            defaultKey = WidgetAssistants.defaultAssistant(context)
            val keys = (if (defaultKey in chosen) chosen else listOf(defaultKey) + chosen)
            val others = installed.filterNot { it in keys }
                .sortedBy { resources.getAssistantFullName(it).lowercase() }
            rows.clear()
            (keys + others).distinct().forEach { key ->
                rows += Row(
                    key = key,
                    name = resources.getAssistantFullName(key),
                    iconRes = resources.getAssistantIcon(key),
                    badgeRes = resources.getModeBadge(key),
                    checked = key in keys,
                )
            }
            adapter.notifyDataSetChanged()
        }
    }

    private fun save() {
        WidgetAssistants.setWidgetList(this, rows.filter { it.checked }.map { it.key })
    }

    /** Keys of the rows that show as round buttons on the main button with the current order. */
    private fun foldedKeys(): Set<String> =
        WidgetAssistants.foldedModes(defaultKey, rows.filter { it.checked }.map { it.key }).toSet()

    // Row 0 is the hint above the list.
    private inner class RowAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemViewType(position: Int) = if (position == 0) TYPE_HINT else TYPE_ROW

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return if (viewType == TYPE_HINT) {
                object : RecyclerView.ViewHolder(
                    inflater.inflate(R.layout.list_item_widget_settings_hint, parent, false)
                ) {}
            } else {
                RowHolder(inflater.inflate(R.layout.list_item_widget_assistant, parent, false))
            }
        }

        override fun getItemCount() = if (rows.isEmpty()) 0 else rows.size + 1

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (holder is RowHolder) holder.bind(rows[position - 1], foldedKeys())
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private inner class RowHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val check: MaterialCheckBox = view.findViewById(R.id.widget_assistant_check)
        private val icon: ImageView = view.findViewById(R.id.widget_assistant_icon)
        private val badge: ImageView = view.findViewById(R.id.widget_assistant_badge)
        private val name: TextView = view.findViewById(R.id.widget_assistant_name)
        private val note: TextView = view.findViewById(R.id.widget_assistant_note)
        private val drag: ImageView = view.findViewById(R.id.widget_assistant_drag)

        init {
            drag.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) touchHelper.startDrag(this)
                false
            }
        }

        fun bind(row: Row, folded: Set<String>) {
            val isDefault = row.key == defaultKey
            icon.setImageResource(row.iconRes)
            badge.showModeBadge(row.badgeRes)
            name.text = row.name
            note.isVisible = isDefault || row.key in folded
            note.setText(
                if (isDefault) R.string.widget_settings_main_button
                else R.string.widget_settings_on_main_button
            )
            drag.contentDescription = getString(R.string.widget_settings_drag, row.name)

            // The default assistant always has the main button, so it can't be unchecked.
            check.setOnCheckedChangeListener(null)
            check.isChecked = row.checked
            check.isEnabled = !isDefault
            itemView.isClickable = !isDefault
            itemView.setOnClickListener { if (!isDefault) check.toggle() }
            check.setOnCheckedChangeListener { _, isChecked ->
                row.checked = isChecked
                save()
                refreshNotes()
            }
            itemView.contentDescription = listOfNotNull(
                row.name, note.text.takeIf { note.isVisible }
            ).joinToString(", ")
        }
    }

    private fun refreshNotes() {
        val list = findViewById<RecyclerView>(R.id.widget_assistants_list)
        list.post { adapter.notifyItemRangeChanged(1, rows.size) }
    }

    private inner class ReorderCallback :
        ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {

        override fun isLongPressDragEnabled() = true

        override fun getMovementFlags(
            recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
        ) = if (viewHolder is RowHolder) super.getMovementFlags(recyclerView, viewHolder) else 0

        override fun onMove(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder,
        ): Boolean {
            val from = viewHolder.bindingAdapterPosition
            val to = target.bindingAdapterPosition
            if (from < 1 || to < 1) return false
            rows.add(to - 1, rows.removeAt(from - 1))
            adapter.notifyItemMoved(from, to)
            return true
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

        override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            super.clearView(recyclerView, viewHolder)
            save()
            refreshNotes()
        }
    }

    private companion object {
        const val TYPE_HINT = 0
        const val TYPE_ROW = 1
    }
}
