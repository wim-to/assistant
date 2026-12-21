package com.wstxda.switchai.ui.component

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.wstxda.switchai.R
import com.wstxda.switchai.databinding.ItemAssistantCardBinding
import com.wstxda.switchai.databinding.ItemAssistantCardRowBinding
import com.wstxda.switchai.logic.AssistantGroups
import com.wstxda.switchai.logic.AssistantSelection
import com.wstxda.switchai.logic.StoredChoices
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.ui.utils.VibrationService.buttonVibration
import com.wstxda.switchai.widget.utils.WidgetAssistants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections
import kotlin.math.roundToInt

/**
 * The Assistants screen's cards: one per installed app, with the app and its modes, each with a
 * Widget chip (shown on the widget) and a Picker chip (pinned in the picker). Dragging a card
 * reorders both. The first entry of the top card is the widget's main button: it is always on the
 * widget, so its chip reads "Main button" and can't be turned off. Dragging another card to the
 * top makes that app the main button.
 * Changes save at once.
 */
class AssistantCardsEditor(private val context: Context) {

    data class Row(
        val key: String,
        val title: String,
        val iconRes: Int,
        val onWidget: Boolean,
        val inPicker: Boolean,
        val isMain: Boolean,
    )

    data class Card(
        val app: String,
        val title: String,
        val rows: List<Row>,
        val canMoveUp: Boolean,
        val canMoveDown: Boolean,
    )

    private val resources = AssistantResourcesManager(context)
    private val adapter = CardsAdapter()
    private val touchHelper = ItemTouchHelper(ReorderCallback())
    private var attached: RecyclerView? = null
    private var empty: View? = null
    private var selection: AssistantSelection? = null

    /** Shows the cards in [list], or [empty] when none of the supported apps is installed. */
    fun attach(list: RecyclerView, empty: View) {
        this.empty = empty
        empty.isVisible = selection?.cards?.isEmpty() == true
        if (attached === list) return
        attached?.let { touchHelper.attachToRecyclerView(null) }
        attached = list
        list.layoutManager = LinearLayoutManager(list.context)
        list.adapter = adapter
        touchHelper.attachToRecyclerView(list)
    }

    suspend fun load() {
        val app = context.applicationContext
        publish(withContext(Dispatchers.IO) { WidgetAssistants.load(app) })
    }

    private fun toggleWidget(key: String) {
        if (key != selection?.main) edit { it.toggleWidget(key) }
    }

    private fun togglePicker(key: String) = edit { it.togglePicker(key) }

    private fun shownApps() = selection?.cards.orEmpty().map { AssistantGroups.appOf(it.first()) }

    /** Moves the card of [app] one place, for people who can't drag it. */
    private fun moveCard(app: String, step: Int): Boolean {
        val apps = shownApps().toMutableList()
        val from = apps.indexOf(app)
        val to = from + step
        if (from < 0 || to !in apps.indices) return false
        Collections.swap(apps, from, to)
        saveOrder(apps)
        return true
    }

    private fun saveOrder(apps: List<String>) = edit { it.arrangeCards(apps) }

    private fun edit(change: (AssistantSelection) -> StoredChoices) {
        val current = selection ?: return
        val choices = change(current)
        WidgetAssistants.save(context, choices)
        publish(AssistantSelection(choices, current.installed, resources::getAssistantName))
    }

    private fun publish(new: AssistantSelection) {
        selection = new
        empty?.isVisible = new.cards.isEmpty()
        adapter.submitList(new.cards.mapIndexed { index, keys ->
            val app = AssistantGroups.appOf(keys.first())
            Card(
                app = app,
                title = resources.getAssistantName(app),
                rows = keys.map { key ->
                    Row(
                        key = key,
                        title = resources.getAssistantMode(key) ?: resources.getAssistantName(key),
                        iconRes = resources.getAssistantIcon(key),
                        onWidget = key == new.main || key in new.widget,
                        inPicker = key in new.picker,
                        isMain = key == new.main,
                    )
                },
                canMoveUp = index > 0,
                canMoveDown = index < new.cards.lastIndex,
            )
        })
    }

    private inner class CardsAdapter : ListAdapter<Card, CardHolder>(CardDiff) {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = CardHolder(
            ItemAssistantCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )

        override fun onBindViewHolder(holder: CardHolder, position: Int) = holder.bind(getItem(position))

        fun move(from: Int, to: Int) {
            val list = currentList.toMutableList()
            Collections.swap(list, from, to)
            submitList(list)
        }
    }

    private inner class CardHolder(private val binding: ItemAssistantCardBinding) :
        RecyclerView.ViewHolder(binding.root) {

        @SuppressLint("ClickableViewAccessibility")
        fun bind(card: Card) {
            binding.cardTitle.text = card.title
            binding.cardDragHandle.contentDescription =
                context.getString(R.string.assistants_move, card.title)
            binding.cardDragHandle.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) touchHelper.startDrag(this)
                false
            }
            bindMove(R.id.action_move_up, R.string.assistants_move_up, card.canMoveUp) { moveCard(card.app, -1) }
            bindMove(R.id.action_move_down, R.string.assistants_move_down, card.canMoveDown) { moveCard(card.app, 1) }
            val inflater = LayoutInflater.from(binding.root.context)
            val rows = binding.cardRows
            while (rows.childCount > card.rows.size) rows.removeViewAt(rows.childCount - 1)
            while (rows.childCount < card.rows.size) {
                rows.addView(ItemAssistantCardRowBinding.inflate(inflater, rows, false).root)
            }
            card.rows.forEachIndexed { index, row ->
                bindRow(ItemAssistantCardRowBinding.bind(rows.getChildAt(index)), row, index)
            }
        }

        /** Offers the move to screen readers, except where the card has nowhere to go. */
        private fun bindMove(actionId: Int, label: Int, enabled: Boolean, move: () -> Boolean) {
            val handle = binding.cardDragHandle
            if (enabled) {
                ViewCompat.replaceAccessibilityAction(
                    handle, AccessibilityActionCompat(actionId, null), context.getString(label),
                ) { _, _ -> move() }
            } else {
                ViewCompat.removeAccessibilityAction(handle, actionId)
            }
        }

        private fun bindRow(row: ItemAssistantCardRowBinding, item: Row, index: Int) {
            val fullName = listOf(resources.getAssistantName(item.key), item.title).distinct()
                .joinToString(" · ")
            row.rowDivider.isVisible = index > 0
            // Modes sit a step in from their app.
            row.root.setPaddingRelative(
                dp(if (index > 0) ROW_PADDING_DP + MODE_INDENT_DP else ROW_PADDING_DP),
                row.root.paddingTop, row.root.paddingEnd, row.root.paddingBottom,
            )
            row.rowName.text = item.title
            row.rowIcon.setImageResource(if (item.iconRes != 0) item.iconRes else R.drawable.ic_assistant)

            row.rowWidgetChip.text = context.getString(
                if (item.isMain) R.string.widget_settings_main_button else R.string.assistants_chip_widget
            )
            row.rowWidgetChip.bindToggle(
                item.onWidget,
                if (item.isMain) "$fullName, ${context.getString(R.string.widget_settings_main_button)}"
                else context.getString(R.string.assistants_show_on_widget, fullName),
            ) { toggleWidget(item.key) }
            // The main button is always on the widget: show it as on, but don't let it toggle.
            // Disabling it instead would grey it out and make it read as off.
            row.rowWidgetChip.isClickable = !item.isMain
            row.rowWidgetChip.isFocusable = !item.isMain
            row.rowPickerChip.bindToggle(
                item.inPicker, context.getString(R.string.assistants_pin_in_picker, fullName),
            ) { togglePicker(item.key) }
        }

        private fun Chip.bindToggle(checked: Boolean, label: String, onToggle: () -> Unit) {
            setOnCheckedChangeListener(null)
            isChecked = checked
            // On: filled chip with a check mark. Off: outlined chip with a plus.
            isChipIconVisible = !checked
            contentDescription = label
            setOnCheckedChangeListener { chip, _ ->
                chip.context.buttonVibration()
                onToggle()
            }
        }
    }

    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).roundToInt()

    private object CardDiff : DiffUtil.ItemCallback<Card>() {
        override fun areItemsTheSame(old: Card, new: Card) = old.app == new.app
        override fun areContentsTheSame(old: Card, new: Card) = old == new
    }

    private inner class ReorderCallback :
        ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {

        override fun isLongPressDragEnabled() = true

        override fun onMove(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder,
        ): Boolean {
            val from = viewHolder.bindingAdapterPosition
            val to = target.bindingAdapterPosition
            if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false
            adapter.move(from, to)
            return true
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

        override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            super.clearView(recyclerView, viewHolder)
            val apps = adapter.currentList.map { it.app }
            if (apps != shownApps()) saveOrder(apps)
        }
    }

    private companion object {
        const val ROW_PADDING_DP = 16
        const val MODE_INDENT_DP = 16
    }
}
