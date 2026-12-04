package com.wstxda.switchai.debug

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.wstxda.switchai.widget.AssistantMaterialWidgetProvider

/** The one-row widget in a 4×1 cell of several heights, so a screenshot shows it as a launcher would. */
class WidgetPreviewActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val provider = AssistantMaterialWidgetProvider()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(70, 90, 110))
            setPadding(dp(16), dp(48), dp(16), dp(16))
        }
        listOf(64, 100, 120).forEach { height ->
            column.addView(TextView(this).apply {
                text = "4×1 cell, $height dp tall"
                setTextColor(Color.WHITE)
                setPadding(0, dp(16), 0, dp(4))
            })
            val cell = FrameLayout(this).apply { setBackgroundColor(Color.argb(60, 255, 255, 255)) }
            column.addView(cell, LinearLayout.LayoutParams(dp(360), dp(height)))
            cell.addView(provider.previewRow(this, tall = height >= 80).apply(this, cell))
        }
        setContentView(column)
    }

    private fun dp(value: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()
}
