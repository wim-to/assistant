package com.wstxda.switchai.logic

import android.content.Context
import android.content.pm.PackageManager
import com.wstxda.switchai.utils.AssistantsMap

/** Every package asked about here must be in the manifest's queries, or it looks uninstalled. */
class PackageChecker(private val context: Context) {

    /** The assistants whose app is installed and turned on. */
    fun installedAssistants(): Set<String> {
        val present = AssistantsMap.assistantPackage.values.toSet().filter(::isAvailable).toSet()
        return AssistantsMap.assistantPackage.filterValues { it in present }.keys
    }

    private fun isAvailable(packageName: String): Boolean = try {
        context.packageManager.getApplicationInfo(packageName, 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
