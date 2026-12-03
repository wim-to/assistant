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
 * provider that apps signed with the same key may read; the widget shows them as a status row.
 */
data class ClauderStatus(val waiting: Int, val working: Int, val review: Int) {

    val isEmpty: Boolean get() = waiting == 0 && working == 0 && review == 0

    enum class Kind { WAITING, WORKING, REVIEW }

    /** The one count the 1-row widget has room for: what needs you first. */
    fun mostUrgent(): Pair<Kind, Int>? = when {
        waiting > 0 -> Kind.WAITING to waiting
        review > 0 -> Kind.REVIEW to review
        working > 0 -> Kind.WORKING to working
        else -> null
    }

    companion object {
        const val PACKAGE = "to.wim.clauder"
        private val URI = "content://$PACKAGE.status/status".toUri()

        /** Clauder's counts, or null when Clauder is missing, too old, or doesn't let us read. */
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

        /** Opens Clauder's Sessions tab, the same jump as Clauder's own shortcut. */
        fun sessionsIntent(): Intent = Intent("$PACKAGE.action.SESSIONS")
            .setComponent(ComponentName(PACKAGE, "$PACKAGE.MainActivity"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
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
