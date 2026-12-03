package com.wstxda.switchai.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import com.wstxda.switchai.activity.MainActivity
import com.wstxda.switchai.activity.WidgetSettingsActivity

/**
 * Opens when a widget's Settings is chosen on the home screen. The assistants widget goes to its
 * own settings; the invisible widget has none, so it opens the app's settings.
 */
class WidgetConfigureActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider
            val target = if (provider?.className == AssistantMaterialWidgetProvider::class.java.name) {
                WidgetSettingsActivity::class.java
            } else {
                MainActivity::class.java
            }
            startActivity(Intent(this, target))
        }
        finish()
    }
}
