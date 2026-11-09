package com.tiebareader.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.design.theme.TiebaReaderTheme
import com.tiebareader.app.navigation.AppNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val deepLink = intent?.dataString
        setContent {
            val app = application as TiebaApplication
            val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            TiebaReaderTheme(
                themeMode = settings.themeMode,
                animationLevel = settings.animationLevel,
                hapticsEnabled = settings.hapticsEnabled,
                appSettings = settings,
            ) {
                AppNavHost(initialDeepLink = deepLink)
            }
        }
    }
}
