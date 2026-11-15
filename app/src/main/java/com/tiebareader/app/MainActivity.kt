package com.tiebareader.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.design.theme.TiebaReaderTheme
import com.tiebareader.app.feature.sign.SignNotificationManager
import com.tiebareader.app.navigation.AppNavHost
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val deepLinkFlow = MutableStateFlow<String?>(null)
    private val openSignRunSeq = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleNavigationIntent(intent)
        setContent {
            val app = application as TiebaApplication
            val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val deepLink by deepLinkFlow.collectAsStateWithLifecycle()
            val signRunSeq by openSignRunSeq.collectAsStateWithLifecycle()
            TiebaReaderTheme(
                themeMode = settings.themeMode,
                animationLevel = settings.animationLevel,
                hapticsEnabled = settings.hapticsEnabled,
                appSettings = settings,
            ) {
                AppNavHost(
                    initialDeepLink = deepLink,
                    openSignRunSeq = signRunSeq,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    private fun handleNavigationIntent(intent: Intent?) {
        intent?.dataString?.let { deepLinkFlow.value = it }
        val openSignRun = intent?.action == SignNotificationManager.ACTION_OPEN_SIGN_RUN ||
            intent?.getBooleanExtra(SignNotificationManager.EXTRA_OPEN_SIGN_RUN, false) == true
        if (openSignRun) {
            openSignRunSeq.value += 1
        }
    }
}
