package com.wstxda.switchai.service

import android.content.Intent
import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.activity.AssistantSelectorActivity
import com.wstxda.switchai.utils.Assistant
import com.wstxda.switchai.utils.Constants

class AssistantService : AssistantActivity() {

    override fun onCreateInternal() {
        if (intent?.getBooleanExtra(Constants.EXTRA_OPEN_PICKER, false) == true) {
            // The tall widget's last cell shares the grid's click template, so it comes here too.
            startActivity(
                Intent(this, AssistantSelectorActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } else {
            // A key means a widget button; without one the default assistant opens.
            Assistant.open(this, intent?.getStringExtra(Constants.EXTRA_ASSISTANT_KEY))
        }
        finish()
    }
}
