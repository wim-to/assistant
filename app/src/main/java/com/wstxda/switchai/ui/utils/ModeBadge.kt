package com.wstxda.switchai.ui.utils

import android.widget.ImageView
import androidx.core.view.isVisible

/** Shows [badgeRes] as the small mode symbol on an assistant icon, or hides the badge. */
fun ImageView.showModeBadge(badgeRes: Int?) {
    isVisible = badgeRes != null
    if (badgeRes != null) setImageResource(badgeRes)
}
