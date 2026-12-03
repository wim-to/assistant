package com.wstxda.switchai.assistant

import android.content.Intent
import androidx.core.net.toUri
import com.wstxda.switchai.R
import com.wstxda.switchai.activity.AssistantActivity
import com.wstxda.switchai.logic.openAssistant
import com.wstxda.switchai.utils.AssistantProperties

// Entries that open one specific mode of an assistant app (voice, new chat, camera...).
// Each one uses a public deep link or an exported activity of that app, checked on a
// real device, so it keeps working without Shizuku.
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
private const val AI_MODE_URL = "https://www.google.com/search?udm=50"

class ChatGPTVoiceAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CHATGPT
    }

    override fun createIntents() = listOf(
        viewIntent("https://chatgpt.com/voice", CHATGPT),
        viewIntent("https://chatgpt.com/?mode=voice", CHATGPT),
    )
}

class ChatGPTImagesAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CHATGPT
    }

    override fun createIntents() = listOf(viewIntent("https://chatgpt.com/images", CHATGPT))
}

class ChatGPTTemporaryAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CHATGPT
    }

    override fun createIntents() =
        listOf(viewIntent("chatgpt://privacy-center/temporary-chat", CHATGPT))
}

class ClaudeNewChatAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CLAUDE
    }

    override fun createIntents() = listOf(viewIntent("https://claude.ai/new", CLAUDE))
}

class ClaudeVoiceAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CLAUDE
    }

    override fun createIntents() = listOf(
        Intent(Intent.ACTION_VOICE_ASSIST).setClassName(
            CLAUDE, "com.anthropic.claude.mainactivity.AssistantOverlayActivity"
        )
    )
}

class ClaudeCodeAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = CLAUDE
    }

    override fun createIntents() = listOf(viewIntent("claude://code/new", CLAUDE))
}

class GeminiVoiceAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = GOOGLE
    }

    override fun createIntents() = listOf(Intent(Intent.ACTION_VOICE_ASSIST).setPackage(GOOGLE))
}

class GoogleLensAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = GOOGLE
    }

    override fun createIntents() = listOf(viewIntent("googleapp://lens", GOOGLE))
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

    // The Google app may not take this link; then it opens AI Mode in the browser.
    override fun createIntents() = listOf(
        viewIntent(AI_MODE_URL, GOOGLE),
        Intent(Intent.ACTION_VIEW, AI_MODE_URL.toUri()),
    )
}

class GoogleSearchLiveAssistant : ModeAssistant() {
    companion object : AssistantProperties {
        override val packageName = GOOGLE
    }

    override fun createIntents() =
        listOf(viewIntent("https://www.google.com/searchliveapp", GOOGLE))
}
