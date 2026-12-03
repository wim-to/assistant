package com.wstxda.switchai.assistant

import com.wstxda.switchai.R
import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.logic.openAssistant
import com.wstxda.switchai.utils.AssistantProperties

class GeminiAssistant : AssistantActivity() {

    companion object : AssistantProperties {
        override val packageName = "com.google.android.apps.bard"
    }

    override fun onCreateInternal() {
        openGemini()
    }

    private fun openGemini() {
        openAssistant(
            intents = listOf(createGeminiIntent()),
            errorMessage = R.string.assistant_application_not_found
        )
    }

    private fun createGeminiIntent() = createAssistantIntent(
        packageName = Companion.packageName,
        defaultActivity = "com.google.android.apps.bard.shellapp.BardEntryPointActivity"
    )
}