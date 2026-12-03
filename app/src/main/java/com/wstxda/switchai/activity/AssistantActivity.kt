package com.wstxda.switchai.activity

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.utils.Constants
import kotlinx.coroutines.launch

abstract class AssistantActivity : BaseActivity() {

    private val preferenceHelper by lazy { PreferenceHelper(this) }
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
        packageName: String, voiceInputActivity: String, defaultActivity: String
    ): Intent {
        // The widget opens apps the way the launcher does; voice input is for the assist gesture.
        val openMainScreen = intent.getBooleanExtra(Constants.EXTRA_OPEN_MAIN_SCREEN, false)
        val useVoiceInput = !openMainScreen &&
            preferenceHelper.getBoolean(Constants.VOICE_INPUT_PREF_KEY, true)
        if (useVoiceInput) return Intent().setComponent(ComponentName(packageName, voiceInputActivity))

        // Start the app on its main screen, as from the launcher, instead of bringing back
        // whatever screen (such as an old conversation) its task was left on.
        return Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(packageName, defaultActivity))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}