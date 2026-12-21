package com.wstxda.switchai.utils

import android.content.Context
import android.content.Intent
import com.wstxda.switchai.widget.utils.WidgetAssistants

object Assistant {

    /**
     * Opens [assistantKey], or the chosen default assistant when it is null. Works whether or not
     * this app is the device's digital assistant: without a choice it is ChatGPT, or the first
     * installed app.
     */
    fun open(context: Context, assistantKey: String? = null) {
        val key = assistantKey?.takeIf { it in AssistantsMap.assistantActivity }
            ?: WidgetAssistants.load(context).main
        val activityClass = AssistantsMap.assistantActivity[key] ?: return
        val intent = Intent(context, activityClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }
}
