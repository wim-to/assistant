package com.wstxda.switchai.activity

import android.os.Bundle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.wstxda.switchai.databinding.ActivityMainBinding
import com.wstxda.switchai.ui.ThemeManager

class MainActivity : BaseActivity() {

    private val binding by lazy { ActivityMainBinding.inflate(layoutInflater) }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        // The splash screen swaps in the plain app theme, which drops the wallpaper colours.
        ThemeManager.applyDynamicColor(this)
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
    }
}