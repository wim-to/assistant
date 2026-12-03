package com.wstxda.switchai.ui.utils

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.preference.ListPreference
import com.wstxda.switchai.R
import com.wstxda.switchai.utils.AssistantsMap
import java.util.Locale

class AssistantResourcesManager(private val context: Context) {

    @SuppressLint("DiscouragedApi")
    fun getAssistantIcon(assistantValue: String?): Int {
        if (assistantValue.isNullOrEmpty()) return R.drawable.ic_assistant_default
        AssistantsMap.assistantMode[assistantValue]?.let { (base, _) -> return getAssistantIcon(base) }

        val resourceName = "ic_assistant_" + assistantValue.replace("_assistant", "")
        val resId = context.resources.getIdentifier(resourceName, "drawable", context.packageName)

        return if (resId != 0) resId else R.drawable.ic_assistant_default
    }

    @SuppressLint("DiscouragedApi")
    fun getAssistantName(assistantValue: String?): String {
        if (assistantValue.isNullOrEmpty()) {
            return context.getString(R.string.app_name)
        }
        AssistantsMap.assistantMode[assistantValue]?.let { (base, _) -> return getAssistantName(base) }

        val resourceName = assistantValue.replace("_assistant", "")
        val stringResId =
            context.resources.getIdentifier(resourceName, "string", context.packageName)

        return if (stringResId != 0) {
            context.getString(stringResId)
        } else {
            resourceName.replace("_", " ").capitalizeWords()
        }
    }

    // The mode an entry opens, such as "Voice" for ChatGPT voice; null for a plain assistant.
    fun getAssistantMode(assistantValue: String?): String? =
        AssistantsMap.assistantMode[assistantValue]?.let { (_, modeRes) -> context.getString(modeRes) }

    /** Small symbol shown on the icon of an entry that opens one mode of an app, or null. */
    fun getModeBadge(assistantValue: String?): Int? =
        when (AssistantsMap.assistantMode[assistantValue]?.second) {
            R.string.mode_new_chat -> R.drawable.ic_mode_new_chat
            R.string.mode_voice -> R.drawable.ic_mode_voice
            R.string.mode_images -> R.drawable.ic_mode_images
            R.string.mode_code -> R.drawable.ic_mode_code
            R.string.mode_search_live -> R.drawable.ic_mode_live
            R.string.mode_ai_mode, R.string.mode_ai -> R.drawable.ic_mode_ai
            R.string.mode_new_note -> R.drawable.ic_mode_new_note
            R.string.mode_sessions -> R.drawable.ic_mode_sessions
            else -> null
        }

    // Name plus mode on one line, for places with room for a single label.
    fun getAssistantFullName(assistantValue: String?): String {
        val name = getAssistantName(assistantValue)
        return getAssistantMode(assistantValue)?.let { "$name · $it" } ?: name
    }

    fun updatePreferenceIcon(
        preference: ListPreference?,
        assistantValue: String?,
    ) {
        if (preference == null) return

        val drawableId = getAssistantIcon(assistantValue)
        val drawable = ContextCompat.getDrawable(context, drawableId)
        preference.icon = drawable
    }

    private fun String.capitalizeWords(): String = split(" ").joinToString(" ") {
        it.replaceFirstChar { char ->
            if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
        }
    }
}