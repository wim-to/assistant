package com.wstxda.switchai.ui.component

import android.annotation.SuppressLint
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.wstxda.switchai.R
import com.wstxda.switchai.logic.PackageChecker
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.ui.utils.showModeBadge
import com.wstxda.switchai.widget.utils.WidgetAssistants
import kotlinx.coroutines.launch

/** Lets the user choose which assistants the widget shows, and in which order. */
class WidgetAssistantsDialog : DialogFragment() {

    private data class Row(
        val key: String, val name: String, val iconRes: Int, val badgeRes: Int?, var checked: Boolean,
    )

    private val rows = mutableListOf<Row>()
    private val adapter = RowAdapter()
    private lateinit var touchHelper: ItemTouchHelper

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = layoutInflater.inflate(R.layout.dialog_widget_assistants, null)
        val list = view.findViewById<RecyclerView>(R.id.widget_assistants_list)
        list.layoutManager = LinearLayoutManager(requireContext())
        list.adapter = adapter
        touchHelper = ItemTouchHelper(ReorderCallback()).also { it.attachToRecyclerView(list) }

        val restoredOrder = savedInstanceState?.getStringArray(STATE_ORDER)
        val restoredChecked = savedInstanceState?.getStringArray(STATE_CHECKED)?.toSet()
        loadRows(restoredOrder?.toList(), restoredChecked)

        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.pref_widget_assistants)
            .setIcon(R.drawable.ic_widget)
            .setView(view)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.pref_widget_assistants_save) { _, _ -> save() }
            .create()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArray(STATE_ORDER, rows.map { it.key }.toTypedArray())
        outState.putStringArray(
            STATE_CHECKED, rows.filter { it.checked }.map { it.key }.toTypedArray()
        )
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun loadRows(restoredOrder: List<String>?, restoredChecked: Set<String>?) {
        val context = requireContext().applicationContext
        lifecycleScope.launch {
            val resources = AssistantResourcesManager(context)
            val pinned = WidgetAssistants.pinned(context)
            val installed = PackageChecker(context).installedAssistants()
            val others = installed.filterNot { it in pinned }
                .sortedBy { resources.getAssistantFullName(it).lowercase() }
            val keys = restoredOrder ?: (pinned + others)
            val checked = restoredChecked ?: pinned.toSet()

            rows.clear()
            keys.distinct().forEach { key ->
                rows += Row(
                    key = key,
                    name = resources.getAssistantFullName(key),
                    iconRes = resources.getAssistantIcon(key),
                    badgeRes = resources.getModeBadge(key),
                    checked = key in checked
                )
            }
            adapter.notifyDataSetChanged()
        }
    }

    private fun save() {
        WidgetAssistants.setPinned(requireContext(), rows.filter { it.checked }.map { it.key })
        parentFragmentManager.setFragmentResult(RESULT_KEY, Bundle.EMPTY)
    }

    private inner class RowAdapter : RecyclerView.Adapter<RowHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = RowHolder(
            LayoutInflater.from(parent.context)
                .inflate(R.layout.list_item_widget_assistant, parent, false)
        )

        override fun getItemCount() = rows.size

        override fun onBindViewHolder(holder: RowHolder, position: Int) = holder.bind(rows[position])
    }

    @SuppressLint("ClickableViewAccessibility")
    private inner class RowHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val check: MaterialCheckBox = view.findViewById(R.id.widget_assistant_check)
        private val icon: ImageView = view.findViewById(R.id.widget_assistant_icon)
        private val badge: ImageView = view.findViewById(R.id.widget_assistant_badge)
        private val name: TextView = view.findViewById(R.id.widget_assistant_name)
        private val drag: ImageView = view.findViewById(R.id.widget_assistant_drag)

        init {
            view.setOnClickListener { check.toggle() }
            drag.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) touchHelper.startDrag(this)
                false
            }
        }

        fun bind(row: Row) {
            icon.setImageResource(row.iconRes)
            badge.showModeBadge(row.badgeRes)
            name.text = row.name
            drag.contentDescription = getString(R.string.pref_widget_assistants_drag, row.name)
            check.setOnCheckedChangeListener(null)
            check.isChecked = row.checked
            check.setOnCheckedChangeListener { _, isChecked -> row.checked = isChecked }
            itemView.contentDescription = row.name
        }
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
            rows.add(to, rows.removeAt(from))
            adapter.notifyItemMoved(from, to)
            return true
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}
    }

    companion object {
        const val TAG = "WidgetAssistantsDialog"
        const val RESULT_KEY = "widget_assistants_saved"
        private const val STATE_ORDER = "order"
        private const val STATE_CHECKED = "checked"

        fun show(fragmentManager: FragmentManager) {
            if (fragmentManager.findFragmentByTag(TAG) == null) {
                WidgetAssistantsDialog().show(fragmentManager, TAG)
            }
        }
    }
}
