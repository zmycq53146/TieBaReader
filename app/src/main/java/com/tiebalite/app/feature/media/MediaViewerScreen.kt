package com.tiebalite.app.feature.media

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.data.AppSettings
import com.tiebalite.app.core.design.component.GifBadge
import com.tiebalite.app.core.design.component.GifImage
import com.tiebalite.app.core.model.GifPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

class MediaViewerViewModel(application: TiebaApplication) : ViewModel() {
    val settings = application.container.settings.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettings(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as TiebaApplication
    val request by app.container.mediaViewer.request.collectAsState()
    val settings by app.container.settings.settings.collectAsState(initial = AppSettings())
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(request) {
        if (request == null) onBack()
    }
    val data = request ?: return

    val pagerState = rememberPagerState(initialPage = data.initialIndex) { data.images.size }
    var playing by remember { mutableStateOf(shouldAutoPlayGif(context, settings.gifPolicy)) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var saving by remember { mutableStateOf(false) }
    val currentImage = data.images.getOrNull(pagerState.currentPage)

    LaunchedEffect(pagerState.currentPage) {
        scale = 1f
        offset = Offset.Zero
        playing = shouldAutoPlayGif(context, settings.gifPolicy)
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/*")) { uri ->
        val image = currentImage ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            saving = true
            val ok = runCatching {
                val url = image.originalUrl ?: image.thumbnailUrl ?: return@runCatching false
                val bytes = withContext(Dispatchers.IO) {
                    val request = Request.Builder()
                        .url(url)
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                        .build()
                    app.container.client.httpClient.newCall(request).execute().use { it.body.bytes() }
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
                true
            }.getOrDefault(false)
            saving = false
            snackbar.showSnackbar(if (ok) "图片已保存" else "保存失败")
        }
    }

    Scaffold(
        containerColor = Color.Black,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "${pagerState.currentPage + 1} / ${data.images.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        app.container.mediaViewer.close()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = Color.White)
                    }
                },
                actions = {
                    if (currentImage?.isAnimated == true) {
                        IconButton(onClick = { playing = !playing }) {
                            Icon(
                                if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = if (playing) "暂停" else "播放",
                                tint = Color.White,
                            )
                        }
                    }
                    IconButton(onClick = {
                        val url = currentImage?.let { threadImageLink(it.originalUrl ?: it.thumbnailUrl) }
                        if (url != null) {
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, url)
                                    },
                                    "分享图片链接",
                                ),
                            )
                        }
                    }) {
                        Icon(Icons.Outlined.Share, contentDescription = "分享", tint = Color.White)
                    }
                    IconButton(
                        enabled = !saving,
                        onClick = {
                            val extension = if (currentImage?.isAnimated == true) "gif" else "jpg"
                            saveLauncher.launch("tieba_${System.currentTimeMillis()}.$extension")
                        },
                    ) {
                        if (saving) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Download, contentDescription = "保存", tint = Color.White)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black.copy(alpha = 0.72f)),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = scale <= 1.01f,
            ) { page ->
                val image = data.images[page]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page, scale) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                },
                            )
                        }
                        .transformable(
                            state = rememberTransformableState { zoomChange, panChange, _ ->
                                val next = (scale * zoomChange).coerceIn(1f, 5f)
                                scale = next
                                offset = if (next > 1f) offset + panChange else Offset.Zero
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val mediaModifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                    if (image.isAnimated) {
                        GifImage(
                            url = image.originalUrl ?: image.thumbnailUrl.orEmpty(),
                            playing = playing,
                            modifier = mediaModifier,
                        )
                    } else {
                        AsyncImage(
                            model = image.originalUrl ?: image.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = mediaModifier,
                        )
                    }
                    if (image.isAnimated) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GifBadge()
                                Text(
                                    if (playing) "GIF 播放中" else "GIF 已暂停",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(settings.gifPolicy) {
        playing = shouldAutoPlayGif(context, settings.gifPolicy)
    }
}

private fun shouldAutoPlayGif(context: Context, policy: GifPolicy): Boolean = when (policy) {
    GifPolicy.Always -> true
    GifPolicy.Never -> false
    GifPolicy.WifiOnly -> {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val capabilities = manager?.activeNetwork?.let(manager::getNetworkCapabilities)
        capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }
}

private fun threadImageLink(url: String?): String? = url?.takeIf { it.isNotBlank() }
