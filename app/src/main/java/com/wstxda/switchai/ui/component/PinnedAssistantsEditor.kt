package com.wstxda.switchai.ui.component

import android.content.Context
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.wstxda.switchai.R
import com.wstxda.switchai.data.AssistantItem
import com.wstxda.switchai.logic.PackageChecker
import com.wstxda.switchai.ui.adapter.AssistantSelectorAdapter
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.ui.utils.VibrationService.buttonVibration
import com.wstxda.switchai.widget.utils.WidgetAssistants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Edits the pinned assistants with the picker's rows: add and remove in place of pin, tap and
 * hold to reorder. The default assistant comes first as the widget's main button, and its pinned
 * modes are marked as round buttons on it. Changes save at once.
 */
class PinnedAssistantsEditor(private val context: Context) {

    private val resources = AssistantResourcesManager(context)
    private val adapter = AssistantSelectorAdapter(
        onAssistantClicked = ::toggle,
        onPinClicked = { key ->
            toggle(key)
            context.buttonVibration()
        },
        onDismissTipClicked = {},
        pinStyle = AssistantSelectorAdapter.PinStyle.WIDGET,
    )
    private val touchHelper = ItemTouchHelper(ReorderCallback())
    private var attached: RecyclerView? = null
    private var defaultKey = ""
    private var chosen = listOf<String>()
    private var installed = listOf<String>()

    fun attach(list: RecyclerView) {
        if (attached === list) return
        attached?.let { touchHelper.attachToRecyclerView(null) }
        attached = list
        list.layoutManager = LinearLayoutManager(list.context)
        list.adapter = adapter
        touchHelper.attachToRecyclerView(list)
    }

    suspend fun load() {
        val app = context.applicationContext
        val (stored, apps) = withContext(Dispatchers.IO) {
            WidgetAssistants.pinned(app) to PackageChecker(app).installedAssistants()
        }
        defaultKey = WidgetAssistants.defaultAssistant(app)
        chosen = (if (defaultKey in stored) stored else listOf(defaultKey) + stored).distinct()
        installed = apps.toList()
        publish()
    }

    private fun toggle(key: String) {
        if (key == defaultKey) return
        chosen = if (key in chosen) chosen - key else chosen + key
        save()
    }

    private fun save() {
        WidgetAssistants.setPinned(context, chosen)
        publish()
    }

    private fun publish() {
        val folded = WidgetAssistants.foldedModes(defaultKey, chosen).toSet()
        fun item(key: String, pinned: Boolean) = AssistantItem(
            key = key,
            name = resources.getAssistantName(key),
            mode = resources.getAssistantMode(key),
            iconRes = resources.getAssistantIcon(key),
            badgeRes = resources.getModeBadge(key),
            isPinned = pinned,
            isInstalled = true,
            note = when (key) {
                defaultKey -> context.getString(R.string.widget_settings_main_button)
                in folded -> context.getString(R.string.widget_settings_on_main_button)
                else -> null
            },
            canPin = key != defaultKey,
        )

        val others = installed.filterNot { it in chosen }
            .sortedBy { resources.getAssistantFullName(it).lowercase() }
        adapter.submitList(buildList {
            add(
                AssistantSelectorRecyclerView.CategoryHeader(
                    context.getString(R.string.selector_category_pin), chosen.size
                )
            )
            chosen.forEach { add(AssistantSelectorRecyclerView.AssistantSelector(item(it, true))) }
            if (others.isNotEmpty()) {
                add(
                    AssistantSelectorRecyclerView.CategoryHeader(
                        context.getString(R.string.selector_category_all), others.size
                    )
                )
                others.forEach { add(AssistantSelectorRecyclerView.AssistantSelector(item(it, false))) }
            }
        })
    }

    private inner class ReorderCallback :
        ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {

        private fun isPinned(position: Int) =
            (adapter.currentList.getOrNull(position) as? AssistantSelectorRecyclerView.AssistantSelector)
                ?.assistantItem?.isPinned == true

        override fun getDragDirs(
            recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
        ) = if (isPinned(viewHolder.bindingAdapterPosition)) super.getDragDirs(recyclerView, viewHolder) else 0

        override fun onMove(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder,
        ): Boolean {
            val from = viewHolder.bindingAdapterPosition
            val to = target.bindingAdapterPosition
            if (from == RecyclerView.NO_POSITION || !isPinned(to)) return false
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
