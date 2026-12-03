package com.wstxda.switchai.activity

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.wstxda.switchai.R
import com.wstxda.switchai.data.AssistantItem
import com.wstxda.switchai.logic.PackageChecker
import com.wstxda.switchai.ui.ThemeManager
import com.wstxda.switchai.ui.adapter.AssistantSelectorAdapter
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.ui.utils.VibrationService.buttonVibration
import com.wstxda.switchai.widget.utils.WidgetAssistants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The widget's own settings: which assistants it shows and in which order. Changes save at once.
 * It uses the picker's rows, with add and remove in place of pin. It also opens from the widget
 * itself (long-press, then Settings), as its configure activity.
 */
class WidgetSettingsActivity : BaseActivity() {

    private lateinit var resources: AssistantResourcesManager
    private lateinit var adapter: AssistantSelectorAdapter
    private var defaultKey = ""
    private var chosen = listOf<String>()
    private var installed = listOf<String>()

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
        adapter = AssistantSelectorAdapter(
            onAssistantClicked = ::toggle,
            onPinClicked = { key ->
                toggle(key)
                buttonVibration()
            },
            onDismissTipClicked = {},
            pinStyle = AssistantSelectorAdapter.PinStyle.WIDGET,
        )
        val list = findViewById<RecyclerView>(R.id.widget_assistants_list)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter
        ItemTouchHelper(ReorderCallback()).attachToRecyclerView(list)
        load()
    }

    private fun load() {
        val context = applicationContext
        lifecycleScope.launch {
            val (stored, apps) = withContext(Dispatchers.IO) {
                WidgetAssistants.widgetList(context) to PackageChecker(context).installedAssistants()
            }
            defaultKey = WidgetAssistants.defaultAssistant(context)
            chosen = (if (defaultKey in stored) stored else listOf(defaultKey) + stored).distinct()
            installed = apps.toList()
            publish()
        }
    }

    private fun toggle(key: String) {
        if (key == defaultKey) return
        chosen = if (key in chosen) chosen - key else chosen + key
        save()
    }

    private fun save() {
        WidgetAssistants.setWidgetList(this, chosen)
        publish()
    }

    private fun publish() {
        val folded = WidgetAssistants.foldedModes(defaultKey, chosen).toSet()
        fun item(key: String, onWidget: Boolean) = AssistantItem(
            key = key,
            name = resources.getAssistantName(key),
            mode = resources.getAssistantMode(key),
            iconRes = resources.getAssistantIcon(key),
            badgeRes = resources.getModeBadge(key),
            isPinned = onWidget,
            isInstalled = true,
            note = when (key) {
                defaultKey -> getString(R.string.widget_settings_main_button)
                in folded -> getString(R.string.widget_settings_on_main_button)
                else -> null
            },
            canPin = key != defaultKey,
        )

        val others = installed.filterNot { it in chosen }
            .sortedBy { resources.getAssistantFullName(it).lowercase() }
        adapter.submitList(buildList {
            add(AssistantSelectorRecyclerView.ReorderTip(R.string.widget_settings_hint, false))
            add(
                AssistantSelectorRecyclerView.CategoryHeader(
                    getString(R.string.widget_settings_category_on), chosen.size
                )
            )
            chosen.forEach { add(AssistantSelectorRecyclerView.AssistantSelector(item(it, true))) }
            if (others.isNotEmpty()) {
                add(
                    AssistantSelectorRecyclerView.CategoryHeader(
                        getString(R.string.widget_settings_category_off), others.size
                    )
                )
                others.forEach { add(AssistantSelectorRecyclerView.AssistantSelector(item(it, false))) }
            }
        })
    }

    /** Tap and hold an assistant on the widget, then drag it, as with pins in the picker. */
    private inner class ReorderCallback :
        ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {

        private fun onWidget(position: Int) =
            (adapter.currentList.getOrNull(position) as? AssistantSelectorRecyclerView.AssistantSelector)
                ?.assistantItem?.isPinned == true

        override fun getDragDirs(
            recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
        ) = if (onWidget(viewHolder.bindingAdapterPosition)) super.getDragDirs(recyclerView, viewHolder) else 0

        override fun onMove(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder,
        ): Boolean {
            val from = viewHolder.bindingAdapterPosition
            val to = target.bindingAdapterPosition
            if (from == RecyclerView.NO_POSITION || !onWidget(to)) return false
            adapter.moveItem(from, to)
            return true
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

        override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            super.clearView(recyclerView, viewHolder)
            val order = adapter.currentList
                .filterIsInstance<AssistantSelectorRecyclerView.AssistantSelector>()
                .map { it.assistantItem }
                .filter { it.isPinned }
                .map { it.key }
            if (order != chosen) {
                chosen = order
                save()
            }
        }
    }
}
