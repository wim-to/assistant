package com.wstxda.switchai.service

import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.utils.Assistant
import com.wstxda.switchai.utils.Constants

class AssistantService : AssistantActivity() {

    override fun onCreateInternal() {
        val key = intent?.getStringExtra(Constants.EXTRA_ASSISTANT_KEY)
        // A key means a widget button: open that app's main screen, as the launcher would.
        Assistant.open(this, key, openMainScreen = key != null)
        finish()
    }
}
