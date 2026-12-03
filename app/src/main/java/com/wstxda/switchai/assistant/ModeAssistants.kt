package com.wstxda.switchai.assistant

import android.content.Intent
import androidx.core.net.toUri
import com.wstxda.switchai.R
import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.logic.openAssistant
import com.wstxda.switchai.utils.AssistantProperties

// Entries that open one specific mode of an assistant app (voice, new chat, camera...).
// Each one uses a public deep link or an exported activity of that app, checked on a
// Pixel 9a (December 2026), so it works without Shizuku.
abstract class ModeAssistant : AssistantActivity() {

    abstract fun createIntents(): List<Intent>

    override fun onCreateInternal() {
        openAssistant(
            intents = createIntents(), errorMessage = R.string.assistant_application_not_found
        )
    }

    protected fun viewIntent(uri: String, packageName: String) =
        Intent(Intent.ACTION_VIEW, uri.toUri()).setPackage(packageName)
}

private const val CHATGPT = "com.openai.chatgpt"
private const val CLAUDE = "com.anthropic.claude"
private const val GOOGLE = "com.google.android.googlequicksearchbox"
private const val NOTION = "notion.id"

class ChatGPTVoiceAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CHATGPT
    }

    override fun createIntents() = listOf(
        viewIntent("https://chatgpt.com/?mode=voice", CHATGPT),
        viewIntent("https://chatgpt.com/voice", CHATGPT),
    )
}

class ChatGPTNewChatAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CHATGPT
    }

    override fun createIntents() = listOf(viewIntent("https://chatgpt.com/", CHATGPT))
}

class ChatGPTImagesAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CHATGPT
    }

    override fun createIntents() = listOf(viewIntent("https://chatgpt.com/images", CHATGPT))
}

class ClaudeNewChatAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CLAUDE
    }

    override fun createIntents() = listOf(viewIntent("https://claude.ai/new", CLAUDE))
}

class ClaudeCodeAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CLAUDE
    }

    override fun createIntents() = listOf(viewIntent("claude://code/new", CLAUDE))
}

class NotionAIAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = NOTION
    }

    override fun createIntents() =
        listOf(Intent("notion.local.id.OPEN_NOTION_AI").setPackage(NOTION))
}

class GoogleAIModeAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = GOOGLE
    }

    // Opens AI Mode in the Google app; without the app it opens AI Mode in the browser.
    override fun createIntents() = listOf(
        viewIntent("https://www.google.com/gasearch?udm=50", GOOGLE),
        Intent(Intent.ACTION_VIEW, "https://www.google.com/search?udm=50".toUri()),
    )
}

class GoogleSearchLiveAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = GOOGLE
    }

    override fun createIntents() =
        listOf(viewIntent("https://www.google.com/searchliveapp", GOOGLE))
}
