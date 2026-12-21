package com.wstxda.switchai.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.InsetDrawable
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toDrawable
import com.wstxda.switchai.R
import com.wstxda.switchai.activity.AssistantSelectorActivity
import com.wstxda.switchai.service.AssistantService
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.widget.utils.AssistantWidgetUpdater
import com.wstxda.switchai.widget.utils.WidgetAssistants
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class ShortcutManager private constructor(private val context: Context) {
    private val resources by lazy { AssistantResourcesManager(context) }

    private fun updateDynamicShortcuts() {
        if (ShortcutManagerCompat.isRateLimitingActive(context)) {
            return
        }

        // The picker first, then the assistants in the order of the Assistants screen. Launchers
        // show only the first few.
        val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context)
        val selector = createShortcut(
            id = SELECTOR_ID,
            label = context.getString(R.string.assistant_label_selector),
            longLabel = context.getString(R.string.assistant_label_long_selector),
            iconRes = R.drawable.ic_select,
            target = AssistantSelectorActivity::class.java,
            rank = 0,
        )
        val assistants = WidgetAssistants.load(context).launcherShortcuts.take((max - 1).coerceAtLeast(0)).mapIndexed { index, key ->
            createShortcut(
                id = ASSISTANT_PREFIX + key,
                label = resources.getAssistantMode(key) ?: resources.getAssistantName(key),
                longLabel = resources.getAssistantFullName(key),
                iconRes = resources.getAssistantIcon(key),
                target = AssistantService::class.java,
                assistantKey = key,
                rank = index + 1,
            )
        }
        val shortcuts = (listOf(selector) + assistants).filterNotNull()
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
        disableRetired()
    }

    /**
     * A shortcut pinned to the home screen for an entry that was removed (Clauder · Issues) would
     * open the default assistant instead. It is greyed out, saying why, as launchers do for a
     * removed shortcut.
     */
    private fun disableRetired() {
        runCatching {
            val pinned = ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED).map { it.id }
            val retired = pinned.filter { id ->
                id != SELECTOR_ID && id.startsWith(ASSISTANT_PREFIX) && id.removePrefix(ASSISTANT_PREFIX) !in AssistantsMap.assistantActivity
            }
            if (retired.isNotEmpty()) {
                ShortcutManagerCompat.disableShortcuts(context, retired, context.getString(R.string.shortcut_removed))
            }
        }
    }

    companion object {
        private const val SELECTOR_ID = "assistant_selector_shortcut"
        private const val ASSISTANT_PREFIX = "assistant_"

        private val worker = Executors.newSingleThreadExecutor()
        private val waiting = AtomicBoolean()

        /**
         * Updates the shortcuts, and the widgets when an app came or went, in the background.
         * Requests made before it starts share one update.
         */
        fun requestUpdate(context: Context) {
            val app = context.applicationContext
            if (!waiting.compareAndSet(false, true)) return
            worker.execute {
                waiting.set(false)
                runCatching { ShortcutManager(app).updateDynamicShortcuts() }
                runCatching { AssistantWidgetUpdater.updateIfAppsChanged(app) }
            }
        }
    }

    private fun createShortcut(
        id: String,
        label: String?,
        longLabel: String?,
        iconRes: Int?,
        target: Class<*>,
        assistantKey: String? = null,
        rank: Int = 0,
    ): ShortcutInfoCompat? {
        if (label.isNullOrEmpty() || iconRes == null) return null

        val intent = Intent(context, target).apply {
            action = Intent.ACTION_VIEW
            putExtra(ShortcutManagerCompat.EXTRA_SHORTCUT_ID, id)
            assistantKey?.let { putExtra(Constants.EXTRA_ASSISTANT_KEY, it) }
        }

        return ShortcutInfoCompat.Builder(context, id).setShortLabel(label)
            .setLongLabel(longLabel ?: label).setRank(rank).setIcon(createAdaptiveIcon(iconRes)).setIntent(intent)
            .build()
    }

    private fun createAdaptiveIcon(iconRes: Int): IconCompat {
        val size = dp108
        val inset = (size * 0.54f).toInt()
        val background =
            ContextCompat.getColor(context, R.color.ic_shortcut_background).toDrawable()
        val foreground = ContextCompat.getDrawable(context, iconRes) ?: ContextCompat.getDrawable(
            context, R.drawable.ic_assistant_default
        )!!
        foreground.mutate().setTint(ContextCompat.getColor(context, R.color.ic_shortcut_icon))
        val insetDrawable = InsetDrawable(foreground, inset)
        val adaptiveIcon = AdaptiveIconDrawable(background, insetDrawable)
        val bitmap = createBitmap(size, size).apply {
            val canvas = Canvas(this)
            adaptiveIcon.setBounds(0, 0, size, size)
            adaptiveIcon.draw(canvas)
        }
        return IconCompat.createWithAdaptiveBitmap(bitmap)
    }

    private val dp108: Int = (108 * context.resources.displayMetrics.density).toInt()
}