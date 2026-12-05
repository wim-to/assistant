package com.wstxda.switchai.ui.component

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.color.MaterialColors
import com.wstxda.switchai.R
import com.wstxda.switchai.databinding.ItemAssistantCardBinding
import com.wstxda.switchai.databinding.ItemAssistantCardRowBinding
import com.wstxda.switchai.logic.AssistantGroups
import com.wstxda.switchai.logic.PackageChecker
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
 * reorders both. The home button beside a name makes it the widget's main button; that entry is
 * always on the widget, so its chip reads "Main button" and can't be turned off.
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

    data class Card(val app: String, val title: String, val rows: List<Row>)

    private val resources = AssistantResourcesManager(context)
    private val adapter = CardsAdapter()
    private val touchHelper = ItemTouchHelper(ReorderCallback())
    private var attached: RecyclerView? = null
    private var defaultKey = ""
    private var groups = listOf<List<String>>()
    private var onWidget = listOf<String>()
    private var pinned = listOf<String>()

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
        val installed = withContext(Dispatchers.IO) { PackageChecker(app).installedAssistants() }
        defaultKey = WidgetAssistants.defaultAssistant(app)
        onWidget = WidgetAssistants.onWidget(app)
        pinned = WidgetAssistants.pinned(app)
        // Until the cards are arranged, apps follow their first place on the widget or in the picker.
        val order = WidgetAssistants.cardOrder(app)
            .ifEmpty { (onWidget + pinned).map(AssistantGroups::appOf).distinct() }
        groups = AssistantGroups.group(installed, order, resources::getAssistantName)
        publish()
    }

    private fun toggleWidget(key: String) {
        if (key == defaultKey) return
        onWidget = if (key in onWidget) onWidget - key else onWidget + key
        WidgetAssistants.setOnWidget(context, AssistantGroups.arrange(onWidget, groups))
        publish()
    }

    private fun makeMain(key: String) {
        if (key == defaultKey) return
        defaultKey = key
        WidgetAssistants.setDefaultAssistant(context, key)
        publish()
    }

    private fun togglePicker(key: String) {
        pinned = if (key in pinned) pinned - key else pinned + key
        WidgetAssistants.setPinned(context, AssistantGroups.arrange(pinned, groups))
        publish()
    }

    private fun saveOrder(apps: List<String>) {
        val byApp = groups.associateBy { it.first().let(AssistantGroups::appOf) }
        groups = apps.mapNotNull { byApp[it] }
        WidgetAssistants.setCardOrder(context, apps)
        onWidget = AssistantGroups.arrange(onWidget, groups)
        pinned = AssistantGroups.arrange(pinned, groups)
        WidgetAssistants.setOnWidget(context, onWidget)
        WidgetAssistants.setPinned(context, pinned)
        publish()
    }

    private fun publish() {
        adapter.submitList(groups.map { keys ->
            val app = AssistantGroups.appOf(keys.first())
            Card(
                app = app,
                title = resources.getAssistantName(app),
                rows = keys.map { key ->
                    Row(
                        key = key,
                        title = resources.getAssistantMode(key) ?: resources.getAssistantName(key),
                        iconRes = resources.getAssistantIcon(key),
                        onWidget = key == defaultKey || key in onWidget,
                        inPicker = key in pinned,
                        isMain = key == defaultKey,
                    )
                },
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

            row.rowMainButton.apply {
                setImageResource(if (item.isMain) R.drawable.ic_home_filled else R.drawable.ic_home)
                if (item.isMain) {
                    setBackgroundResource(R.drawable.bg_main_button_on)
                } else {
                    setBackgroundResource(selectableBorderless)
                }
                imageTintList = ColorStateList.valueOf(
                    MaterialColors.getColor(
                        this,
                        if (item.isMain) com.google.android.material.R.attr.colorOnPrimary
                        else com.google.android.material.R.attr.colorOnSecondaryContainer,
                    )
                )
                contentDescription = context.getString(
                    if (item.isMain) R.string.assistants_is_main else R.string.assistants_make_main,
                    fullName,
                )
                setOnClickListener {
                    if (!item.isMain) {
                        it.context.buttonVibration()
                        makeMain(item.key)
                    }
                }
            }

            row.rowWidgetChip.text = context.getString(
                if (item.isMain) R.string.widget_settings_main_button else R.string.assistants_chip_widget
            )
            row.rowWidgetChip.bindToggle(
                item.onWidget, context.getString(R.string.assistants_show_on_widget, fullName),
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

    private val selectableBorderless: Int by lazy {
        TypedValue().also {
            context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, it, true)
        }.resourceId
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
            if (apps != groups.map { AssistantGroups.appOf(it.first()) }) saveOrder(apps)
        }
    }

    private companion object {
        const val ROW_PADDING_DP = 16
        const val MODE_INDENT_DP = 16
    }
}
