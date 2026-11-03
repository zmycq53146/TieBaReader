package com.tiebareader.app.feature.account

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.tiebareader.app.core.design.component.CompactTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.design.component.ErrorState
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as TiebaApplication
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf(0) }
    var loggingIn by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pageLoaded by remember { mutableStateOf(false) }
    val cookieManager = remember { CookieManager.getInstance().apply { setAcceptCookie(true) } }
    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    progress = 10
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    progress = 100
                    pageLoaded = true
                }
            }
            loadUrl("https://tieba.baidu.com/index.html")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    LaunchedEffect(pageLoaded) {
        if (!pageLoaded) return@LaunchedEffect
        while (isActive) {
            val cookies = cookieManager.getCookie("https://tieba.baidu.com").orEmpty()
            val bduss = cookies.cookieValue("BDUSS")
            val stoken = cookies.cookieValue("STOKEN")
            if (!bduss.isNullOrBlank() && !stoken.isNullOrBlank() && !loggingIn && error == null) {
                loggingIn = true
                scope.launch {
                    runCatching { app.container.client.login(bduss, stoken) }
                        .onSuccess { account ->
                            app.container.accountStore.save(account)
                            loggingIn = false
                            onBack()
                        }
                        .onFailure {
                            loggingIn = false
                            error = it.userMessage()
                        }
                }
                break
            }
            delay(900)
        }
    }

    Scaffold(
        topBar = {
            CompactTopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("登录贴吧账号") },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "通过百度通行证登录。应用只保存加密后的 BDUSS 与 STOKEN，不保存密码。登录不会自动开启发帖或回复。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            )
            if (progress in 1..99) {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(Modifier.weight(1f)) {
                if (error != null) {
                    ErrorState(
                        message = error.orEmpty(),
                        onRetry = {
                            error = null
                            pageLoaded = false
                            webView.loadUrl("https://tieba.baidu.com/index.html")
                        },
                    )
                } else {
                    AndroidView(
                        factory = { webView },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (loggingIn) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator()
                            Text("正在同步账号信息…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

private fun String.cookieValue(name: String): String? =
    split(';').map { it.trim() }.firstOrNull { it.startsWith("$name=") }?.substringAfter('=')
