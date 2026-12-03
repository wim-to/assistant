package com.wstxda.switchai.utils

import android.content.Context
import android.content.Intent
import com.wstxda.switchai.widget.utils.WidgetAssistants

object Assistant {

    /**
     * Opens [assistantKey], or the chosen default assistant when it is null. Works whether or not
     * this app is the device's digital assistant: the default falls back to ChatGPT when none
     * was ever chosen.
     */
    fun open(context: Context, assistantKey: String? = null, openMainScreen: Boolean = false) {
        val key = assistantKey?.takeIf { it in AssistantsMap.assistantActivity }
            ?: WidgetAssistants.defaultAssistant(context)
        val activityClass = AssistantsMap.assistantActivity[key] ?: return
        val intent = Intent(context, activityClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(Constants.EXTRA_OPEN_MAIN_SCREEN, openMainScreen)
        }
        context.startActivity(intent)
    }
}
