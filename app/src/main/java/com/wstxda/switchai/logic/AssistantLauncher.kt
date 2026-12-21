package com.wstxda.switchai.logic

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri
import com.wstxda.switchai.ui.utils.VibrationService.openAssistantVibration
import com.wstxda.switchai.utils.AssistantProperties
import kotlin.reflect.full.companionObjectInstance

fun Context.onAssistantOpened() {
    openAssistantVibration()
}

fun Context.openAssistant(
    intents: List<Intent>,
    errorMessage: Int,
): Boolean {
    intents.forEach { intent ->
        if (openAssistant(intent)) {
            onAssistantOpened()
            return true
        }
    }

    val pkg = intents.firstNotNullOfOrNull { intent ->
        (intent.component?.packageName ?: intent.`package`)?.takeIf { it.isNotBlank() }
    } ?: runCatching {
        (this::class.companionObjectInstance as? AssistantProperties)?.packageName?.takeIf { it.isNotBlank() }
    }.getOrNull()

    // The app may have renamed or closed the screen asked for: open it on its main screen then.
    val mainScreen = pkg?.let { runCatching { packageManager.getLaunchIntentForPackage(it) }.getOrNull() }
        ?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
    if (mainScreen != null && openAssistant(mainScreen)) {
        onAssistantOpened()
        return true
    }

    val handled = pkg?.let { openOnStore(it) } ?: false

    showToast(errorMessage)
    return handled
}

fun Context.openAssistant(intent: Intent): Boolean = runCatching {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
    true
}.getOrElse { false }

fun Context.openOnStore(packageName: String): Boolean {
    if (packageName.isBlank()) return false

    val marketIntent = Intent(
        Intent.ACTION_VIEW, "market://details?id=$packageName".toUri()
    )

    val webSearchIntent = Intent(
        Intent.ACTION_VIEW,
        "https://www.google.com/search".toUri().buildUpon()
            .appendQueryParameter("q", "$packageName android app").build()
    )

    return openAssistant(marketIntent) || openAssistant(webSearchIntent)
}

fun Context.showToast(message: Int) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}