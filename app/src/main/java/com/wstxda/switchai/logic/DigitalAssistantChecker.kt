package com.wstxda.switchai.logic

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings

object DigitalAssistantChecker {

    /** Whether this app is the phone's digital assistant app right now. */
    fun isSetupDone(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)
                ?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
        } else {
            // Settings.Secure.ASSISTANT, which has no public constant.
            Settings.Secure.getString(context.contentResolver, "assistant")
                ?.let(ComponentName::unflattenFromString)?.packageName == context.packageName
        }
}
