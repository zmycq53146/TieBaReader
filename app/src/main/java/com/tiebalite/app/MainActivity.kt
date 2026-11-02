package com.tiebalite.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebalite.app.core.data.AppSettings
import com.tiebalite.app.core.design.theme.TiebaLiteTheme
import com.tiebalite.app.navigation.AppNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val deepLink = intent?.dataString
        setContent {
            val app = application as TiebaApplication
            val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            TiebaLiteTheme(
                themeMode = settings.themeMode,
                animationLevel = settings.animationLevel,
                hapticsEnabled = settings.hapticsEnabled,
            ) {
                AppNavHost(initialDeepLink = deepLink)
            }
        }
    }
}
