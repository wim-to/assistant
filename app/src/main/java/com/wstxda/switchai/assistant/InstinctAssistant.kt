package com.wstxda.switchai.assistant

import android.content.Intent
import com.wstxda.switchai.R
import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.logic.openAssistant
import com.wstxda.switchai.utils.AssistantProperties

// Instinct is reached through a WhatsApp chat, so this opens that conversation in WhatsApp.
class InstinctAssistant : AssistantActivity() {

    companion object : AssistantProperties {
        override val packageName = "com.whatsapp"
        private const val CONVERSATION_ACTIVITY = "com.whatsapp.Conversation"
        private const val INSTINCT_JID = "16508702892@s.whatsapp.net"
    }

    override fun onCreateInternal() {
        openAssistant(
            intents = listOf(createInstinctIntent()),
            errorMessage = R.string.assistant_application_not_found
        )
    }

    private fun createInstinctIntent() = Intent(Intent.ACTION_VIEW).apply {
        setClassName(Companion.packageName, CONVERSATION_ACTIVITY)
        putExtra("jid", INSTINCT_JID)
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
