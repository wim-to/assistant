package com.wstxda.switchai.assistant

import android.content.ComponentName
import android.content.Intent
import com.wstxda.switchai.utils.AssistantProperties

// Clauder is Wim's companion app for Claude (github.com/wimvdon/clauder). Its main screen is
// exported and takes the same actions as its own long-press shortcuts, so these entries open
// Clauder itself, its Issues tab or its Sessions tab.
private const val CLAUDER = "to.wim.clauder"
private const val CLAUDER_MAIN = "$CLAUDER.MainActivity"

private fun clauderIntent(action: String) = Intent(action)
    .setComponent(ComponentName(CLAUDER, CLAUDER_MAIN))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

class ClauderAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CLAUDER
    }

    override fun createIntents() =
        listOf(clauderIntent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER))
}

// Opens the Issues tab, which replaced notes. Its key is still "clauder_new_note_assistant" so
// pins, cards and shortcuts saved while it opened a new note keep working.
class ClauderIssuesAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CLAUDER
    }

    override fun createIntents() = listOf(clauderIntent("to.wim.clauder.action.ISSUES"))
}

class ClauderSessionsAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CLAUDER
    }

    override fun createIntents() = listOf(clauderIntent("to.wim.clauder.action.SESSIONS"))
}
