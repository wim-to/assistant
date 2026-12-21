package com.wstxda.switchai.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wstxda.switchai.ui.ShortcutManager

/**
 * Takes an uninstalled app off the widget and out of the app icon's menu. Android doesn't announce
 * new apps to apps that aren't running, so those show from the next time Assistant is used.
 */
class AppRemovedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_PACKAGE_FULLY_REMOVED) ShortcutManager.requestUpdate(context)
    }
}
