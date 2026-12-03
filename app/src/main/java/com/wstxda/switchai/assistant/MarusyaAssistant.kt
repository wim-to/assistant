package com.wstxda.switchai.assistant

import com.wstxda.switchai.R
import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.logic.openAssistant
import com.wstxda.switchai.utils.AssistantProperties

class MarusyaAssistant : AssistantActivity() {

    companion object : AssistantProperties {
        override val packageName = "ru.mail.search.electroscope"
    }

    override fun onCreateInternal() {
        openMarusya()
    }

    private fun openMarusya() {
        openAssistant(
            intents = listOf(createMarusyaIntent()),
            errorMessage = R.string.assistant_application_not_found
        )
    }

    private fun createMarusyaIntent() = createAssistantIntent(
        packageName = Companion.packageName,
        defaultActivity = "ru.mail.search.electroscope.ui.InputTextActivity"
    )
}