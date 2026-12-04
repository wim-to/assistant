package com.wstxda.switchai.service

import android.content.SharedPreferences
import android.service.quicksettings.Tile
import androidx.core.graphics.drawable.IconCompat
import com.wstxda.switchai.R
import com.wstxda.switchai.logic.PreferenceHelper
import com.wstxda.switchai.utils.Constants

class AssistantTileService : BaseTileService(), SharedPreferences.OnSharedPreferenceChangeListener {

    private val preferenceHelper by lazy { PreferenceHelper(applicationContext) }

    override fun onStartListening() {
        preferenceHelper.registerListener(this)
        super.onStartListening()
    }

    override fun onStopListening() {
        preferenceHelper.unregisterListener(this)
        super.onStopListening()
    }

    override fun onDestroy() {
        preferenceHelper.unregisterListener(this)
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        if (!isListening) return
        when (key) {
            Constants.DIGITAL_ASSISTANT_SELECT_PREF_KEY, Constants.IS_ASSIST_SETUP_DONE, null -> updateTile()
        }
    }

    override fun onClick() {
        startActivityAndCollapse(DigitalAssistantService::class.java)
    }

    override fun updateTile() {
        // The tile opens the picker, so it works whether or not this app is the device's
        // digital assistant.
        setTileState(
            state = Tile.STATE_ACTIVE,
            label = getString(R.string.assistant_label),
            subtitle = getString(R.string.assistant_label_select),
            icon = IconCompat.createWithResource(this, R.drawable.ic_assistant).toIcon(this)
        )
    }
}
