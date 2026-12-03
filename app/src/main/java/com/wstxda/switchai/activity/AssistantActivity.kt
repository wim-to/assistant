package com.wstxda.switchai.activity

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

abstract class AssistantActivity : BaseActivity() {

    private var finishAfterCreate = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onCreateInternal()
        if (finishAfterCreate) finish()
    }

    abstract fun onCreateInternal()

    fun openAndFinish(block: suspend () -> Unit) {
        finishAfterCreate = false
        lifecycleScope.launch {
            try {
                block()
            } finally {
                finish()
            }
        }
    }

    fun createAssistantIntent(
        packageName: String, defaultActivity: String
    ): Intent {
        // Start the app on its main screen, as from the launcher, instead of bringing back
        // whatever screen (such as an old conversation) its task was left on.
        return Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(packageName, defaultActivity))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}