package com.wstxda.switchai.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Clauder's counts (github.com/wimvdon/clauder): how many Claude sessions wait on you, are working
 * and are ready for review. Clauder reads claude.ai and shares only these numbers, through a
 * provider that apps signed with the same key may read. The widget turns them into one mark on
 * the Claude button: see [mark].
 */
data class ClauderStatus(val waiting: Int, val working: Int, val review: Int) {

    sealed interface Mark {
        /** Sessions wait on you: a count badge. */
        data class Waiting(val count: Int) : Mark

        /** A session is running: a small spinner. */
        data object Working : Mark
    }

    /** At most one mark, as claude.ai shows it: a waiting count beats the spinner. */
    fun mark(): Mark? = when {
        waiting > 0 -> Mark.Waiting(waiting)
        working > 0 -> Mark.Working
        else -> null
    }

    companion object {
        const val PACKAGE = "to.wim.clauder"

        /** The assistant whose button carries the mark: plain Claude, not its mode entries. */
        const val CLAUDE_KEY = "claude_assistant"

        private val URI = "content://$PACKAGE.status/status".toUri()

        /** Clauder's counts, or null when Clauder is missing, signed out or doesn't let us read. */
        fun read(context: Context): ClauderStatus? = try {
            context.contentResolver.query(URI, null, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return null
                ClauderStatus(
                    c.getInt(c.getColumnIndexOrThrow("waiting")),
                    c.getInt(c.getColumnIndexOrThrow("working")),
                    c.getInt(c.getColumnIndexOrThrow("review")),
                )
            }
        } catch (e: SecurityException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}

/** Clauder says its counts changed (the broadcast carries no data): redraw the widgets. */
class ClauderStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, AssistantMaterialWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(provider)
        if (ids.isEmpty()) return
        context.sendBroadcast(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setComponent(provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        )
    }
}
