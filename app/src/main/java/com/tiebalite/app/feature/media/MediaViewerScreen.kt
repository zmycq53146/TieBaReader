package com.tiebalite.app.feature.media

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import com.tiebalite.app.core.model.ImageContent
import com.tiebalite.app.core.share.MediaSave
import com.tiebalite.app.core.share.MediaShare
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    var sharing by remember { mutableStateOf(false) }
    val currentImage = data.images.getOrNull(pagerState.currentPage)

    LaunchedEffect(pagerState.currentPage) {
        scale = 1f
        offset = Offset.Zero
        playing = shouldAutoPlayGif(context, settings.gifPolicy)
    }

    var pendingSave by remember { mutableStateOf<ImageContent?>(null) }

    val performSave: (ImageContent) -> Unit = { image ->
        scope.launch {
            saving = true
            val ok = runCatching {
                val url = image.bestUrl ?: return@runCatching false
                val bytes = MediaShare.downloadBytes(app.container.client.httpClient, url)
                    ?: return@runCatching false
                val extension = MediaShare.extensionOf(bytes, image.isAnimated, url)
                val fileName = "tieba_${System.currentTimeMillis()}.$extension"
                MediaSave.saveImage(context, bytes, fileName, MediaShare.mimeTypeOf(extension))
            }.getOrDefault(false)
            saving = false
            snackbar.showSnackbar(
                if (ok) "已保存到 Pictures/${MediaSave.ALBUM_NAME}" else "保存失败",
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val image = pendingSave
        pendingSave = null
        if (granted && image != null) {
            performSave(image)
        } else if (!granted) {
            scope.launch { snackbar.showSnackbar("未授予存储权限，无法保存") }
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
                    IconButton(
                        enabled = !sharing,
                        onClick = {
                            val image = currentImage ?: return@IconButton
                            scope.launch {
                                sharing = true
                                val ok = runCatching {
                                    MediaShare.shareImage(context, app.container.client.httpClient, image)
                                }.getOrDefault(false)
                                sharing = false
                                if (!ok) snackbar.showSnackbar("分享失败")
                            }
                        },
                    ) {
                        if (sharing) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Share, contentDescription = "分享", tint = Color.White)
                        }
                    }
                    IconButton(
                        enabled = !saving,
                        onClick = {
                            val image = currentImage ?: return@IconButton
                            val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                pendingSave = image
                                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                performSave(image)
                            }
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
