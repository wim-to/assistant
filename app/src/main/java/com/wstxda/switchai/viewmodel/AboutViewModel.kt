package com.wstxda.switchai.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel

class AboutViewModel (application: Application) : AndroidViewModel(application) {

    val links: Map<String, String> = mapOf(
        "developer" to "https://github.com/WSTxda",
        "github_repository" to "https://github.com/wimvdon/assistant",
        "license" to "https://github.com/wimvdon/assistant/blob/main/LICENSE"
    )
}