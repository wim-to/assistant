package com.wstxda.switchai.ui

import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.view.View
import com.google.android.material.snackbar.Snackbar
import com.wstxda.switchai.R
import com.wstxda.switchai.service.AssistantTileService
import java.util.function.Consumer

class TileManager(private val context: Context) {

    fun requestAddTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val tileServiceComponent = ComponentName(context, AssistantTileService::class.java)
            // Runs on the main thread: the callback shows a Snackbar.
            val resultCallback = Consumer<Int> { result ->
                val messageRes = when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.tile_added_success
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.tile_already_added
                    else -> null
                }
                val rootView = (context as? Activity)?.takeUnless { it.isFinishing || it.isDestroyed }
                    ?.findViewById<View>(android.R.id.content)
                if (messageRes != null && rootView != null) {
                    Snackbar.make(rootView, messageRes, Snackbar.LENGTH_SHORT).show()
                }
            }
            context.getSystemService(StatusBarManager::class.java)?.requestAddTileService(
                tileServiceComponent,
                context.getString(R.string.assistant_label),
                Icon.createWithResource(context, R.drawable.ic_assistant),
                context.mainExecutor,
                resultCallback
            )
        }
    }
}
