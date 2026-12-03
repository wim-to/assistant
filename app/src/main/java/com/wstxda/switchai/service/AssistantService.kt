package com.wstxda.switchai.service

import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.utils.Assistant
import com.wstxda.switchai.utils.Constants

class AssistantService : AssistantActivity() {

    override fun onCreateInternal() {
        // A key means a widget button; without one the default assistant opens.
        Assistant.open(this, intent?.getStringExtra(Constants.EXTRA_ASSISTANT_KEY))
        finish()
    }
}
