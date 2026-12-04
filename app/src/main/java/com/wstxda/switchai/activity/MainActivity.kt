package com.wstxda.switchai.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.fragment.NavHostFragment
import com.wstxda.switchai.R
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

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (savedInstanceState == null) openAssistantsIfAsked(intent)
    }

    // The app may already be open (singleTop): the widget's Settings then arrives here.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openAssistantsIfAsked(intent)
    }

    private fun openAssistantsIfAsked(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_ASSISTANTS, false) != true) return
        val host = supportFragmentManager.findFragmentById(R.id.nav_host_container) as? NavHostFragment
        val navController = host?.navController ?: return
        if (navController.currentDestination?.id == R.id.assistantsPreferencesFragment) return
        navController.popBackStack(R.id.settingsFragment, false)
        navController.navigate(R.id.settingsFragmentAssistants)
    }

    companion object {
        private const val EXTRA_OPEN_ASSISTANTS = "open_assistants"

        /** Opens the app on the Assistants screen, as the widget's Settings does. */
        fun assistantsIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN_ASSISTANTS, true)
    }
}
