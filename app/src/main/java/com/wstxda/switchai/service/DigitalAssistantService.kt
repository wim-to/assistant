package com.wstxda.switchai.service

import android.content.Intent
import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.activity.AssistantSelectorActivity

/** Assistant always opens the picker. */
class DigitalAssistantService : AssistantActivity() {

    override fun onCreateInternal() {
        startActivity(Intent(this, AssistantSelectorActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        })
        finish()
    }
}
