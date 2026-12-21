package com.wstxda.switchai.preference

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import androidx.recyclerview.widget.RecyclerView
import com.wstxda.switchai.R

/**
 * The pinned assistants as an editable list inside a settings screen: the list the picker's
 * Pinned section and the widget share. The screen hands the list to [onBindList].
 */
class PinnedAssistantsPreference @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : Preference(context, attrs) {

    var onBindList: ((RecyclerView, View) -> Unit)? = null

    init {
        layoutResource = R.layout.preference_pinned_assistants
        isSelectable = false
        isPersistent = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        holder.isDividerAllowedAbove = false
        holder.isDividerAllowedBelow = false
        val list = holder.findViewById(R.id.pinned_assistants_list) as? RecyclerView ?: return
        onBindList?.invoke(list, holder.findViewById(R.id.pinned_assistants_empty))
    }
}
