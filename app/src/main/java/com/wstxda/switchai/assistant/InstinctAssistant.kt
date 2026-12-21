package com.wstxda.switchai.assistant

import android.content.Intent
import androidx.core.net.toUri
import com.wstxda.switchai.R
import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.logic.openAssistant
import com.wstxda.switchai.utils.AssistantProperties

// Instinct is reached through a WhatsApp chat, so this opens that conversation in WhatsApp.
class InstinctAssistant : AssistantActivity() {

    companion object : AssistantProperties {
        override val packageName = "com.whatsapp"
        private const val CONVERSATION_ACTIVITY = "com.whatsapp.Conversation"
        private const val INSTINCT_NUMBER = "16508702892"
        private const val INSTINCT_JID = "$INSTINCT_NUMBER@s.whatsapp.net"
    }

    override fun onCreateInternal() {
        openAssistant(
            intents = listOf(createInstinctIntent(), createChatLinkIntent()),
            errorMessage = R.string.assistant_application_not_found
        )
    }

    /** WhatsApp's public link to the same chat, for when its conversation screen has changed. */
    private fun createChatLinkIntent() =
        Intent(Intent.ACTION_VIEW, "https://wa.me/$INSTINCT_NUMBER".toUri())
            .setPackage(Companion.packageName)

    private fun createInstinctIntent() = Intent(Intent.ACTION_VIEW).apply {
        setClassName(Companion.packageName, CONVERSATION_ACTIVITY)
        putExtra("jid", INSTINCT_JID)
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
