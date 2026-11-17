package com.tiebareader.app.feature.media

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import com.tiebareader.app.core.design.component.CompactTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.DrawableImage
import coil3.Image
import coil3.compose.AsyncImage
import coil3.gif.MovieDrawable
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.maxBitmapSize
import coil3.size.Precision
import coil3.size.Size
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.component.GifBadge
import com.tiebareader.app.core.design.component.GifImage
import com.tiebareader.app.core.design.component.shareImageLink
import com.tiebareader.app.core.design.component.staticImageDecoderFactory
import com.tiebareader.app.core.design.theme.LocalAppSettings
import com.tiebareader.app.core.media.GifMemoryCache
import com.tiebareader.app.core.media.GifTypeDetector
import com.tiebareader.app.core.media.canLoadOriginalImage
import com.tiebareader.app.core.media.gifUrlOf
import com.tiebareader.app.core.media.isAnimatedImage
import com.tiebareader.app.core.media.isOriginalLoaded
import com.tiebareader.app.core.media.shouldAutoLoadOriginal
import com.tiebareader.app.core.media.shouldAutoPlayGif
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.network.ImageDownloadProgressTracker
import com.tiebareader.app.core.share.MediaSave
import com.tiebareader.app.core.share.MediaShare
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val ORIGINAL_MAX_PIXELS = 12_000_000L
private const val PAN_FLING_FRICTION = 5f
private const val PAN_FLING_MIN_VELOCITY = 24f

private data class PendingSave(
    val image: ImageContent,
    val url: String?,
    val original: Boolean,
)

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
    val settings = LocalAppSettings.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(request) {
        if (request == null) onBack()
    }
    val data = request ?: return

    val pagerState = rememberPagerState(initialPage = data.initialIndex) { data.images.size }
    var playing by remember(data) {
        val initialImage = data.images.getOrNull(data.initialIndex)
        mutableStateOf(shouldAutoPlayGif(context, settings.gifPolicy, initialImage))
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var saving by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    val currentPage = pagerState.currentPage
    val currentImage = data.images.getOrNull(currentPage)
    val downloadProgress by ImageDownloadProgressTracker.progress.collectAsState()
    val gifCacheVersion by GifMemoryCache.version.collectAsState()
    val currentAnimated = remember(currentImage, gifCacheVersion) {
        currentImage?.let(::isAnimatedImage) == true
    }

    val manualOriginalPages = remember(data) { mutableStateMapOf<Int, Int>() }
    val readyOriginalPages = remember(data) { mutableStateMapOf<Int, Boolean>() }
    val failedOriginalPages = remember(data) { mutableStateMapOf<Int, Boolean>() }

    val currentAlreadyLoaded = remember(currentImage, gifCacheVersion) {
        isOriginalLoaded(currentImage)
    }
    val currentWantsOriginal = manualOriginalPages.containsKey(currentPage) ||
        remember(currentImage, settings, gifCacheVersion) {
            shouldAutoLoadOriginal(context, settings, currentImage)
        }
    val currentOriginalReady = readyOriginalPages[currentPage] == true
    val currentOriginalFailed = failedOriginalPages[currentPage] == true
    val showingOriginal = currentWantsOriginal && !currentOriginalFailed &&
        (currentOriginalReady || currentAlreadyLoaded)
    val displayedUrl = if (showingOriginal) {
        currentImage?.let { if (currentAnimated) gifUrlOf(it) else it.originalUrl } ?: currentImage?.thumbnailUrl
    } else {
        currentImage?.thumbnailUrl ?: currentImage?.originalUrl
    }

    LaunchedEffect(data) {
        val target = data.initialIndex.coerceIn(0, data.images.lastIndex)
        if (pagerState.currentPage != target) pagerState.scrollToPage(target)
    }

    LaunchedEffect(pagerState.settledPage) {
        scale = 1f
        offset = Offset.Zero
    }

    LaunchedEffect(pagerState.currentPage, settings.gifPolicy) {
        val image = data.images.getOrNull(pagerState.currentPage)
        playing = shouldAutoPlayGif(context, settings.gifPolicy, image)
    }

    var pendingSave by remember { mutableStateOf<PendingSave?>(null) }

    val performSave: (ImageContent, String?, Boolean) -> Unit = { image, url, original ->
        scope.launch {
            saving = true
            val ok = runCatching {
                val target = url?.takeIf { it.isNotBlank() } ?: return@runCatching false
                val bytes = GifMemoryCache.get(target)
                    ?: MediaShare.downloadBytes(app.container.client.httpClient, target)
                    ?: return@runCatching false
                val extension = MediaShare.extensionOf(bytes, isAnimatedImage(image), target)
                val fileName = "tieba_${System.currentTimeMillis()}.$extension"
                MediaSave.saveImage(context, bytes, fileName, MediaShare.mimeTypeOf(extension))
            }.getOrDefault(false)
            saving = false
            snackbar.showSnackbar(
                when {
                    !ok -> "保存失败"
                    original -> "已保存原图"
                    else -> "已保存预览图"
                },
            )
        }
    }

    val performShare: (ImageContent, String?) -> Unit = { image, url ->
        scope.launch {
            sharing = true
            val ok = runCatching {
                MediaShare.shareImage(context, app.container.client.httpClient, image, url)
            }.getOrDefault(false)
            sharing = false
            if (!ok) snackbar.showSnackbar("分享失败")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val pending = pendingSave
        pendingSave = null
        if (granted && pending != null) {
            performSave(pending.image, pending.url, pending.original)
        } else if (!granted) {
            scope.launch { snackbar.showSnackbar("未授予存储权限，无法保存") }
        }
    }

    Scaffold(
        containerColor = Color.Black,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CompactTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "${pagerState.currentPage + 1} / ${data.images.size}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        QualityTag(if (showingOriginal) "原图" else "预览")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        app.container.mediaViewer.close()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = Color.White)
                    }
                },
                actions = {
                    if (currentAnimated && showingOriginal) {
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
                            performShare(image, displayedUrl)
                        },
                    ) {
                        if (sharing) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Share, contentDescription = "分享", tint = Color.White)
                        }
                    }
                    val originalLoading = currentWantsOriginal && !currentOriginalReady &&
                        !currentAlreadyLoaded && !currentOriginalFailed
                    val canLoadOriginal = remember(currentImage, gifCacheVersion) {
                        canLoadOriginalImage(currentImage)
                    }
                    IconButton(
                        enabled = canLoadOriginal && !originalLoading,
                        onClick = {
                            val prevAttempt = manualOriginalPages[currentPage] ?: 0
                            manualOriginalPages[currentPage] = if (currentOriginalFailed) prevAttempt + 1 else prevAttempt
                            failedOriginalPages.remove(currentPage)
                            playing = true
                        },
                    ) {
                        if (originalLoading) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(
                                "原",
                                color = when {
                                    !canLoadOriginal -> Color.White.copy(alpha = 0.35f)
                                    showingOriginal -> MaterialTheme.colorScheme.primary
                                    else -> Color.White
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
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
                                pendingSave = PendingSave(image, displayedUrl, showingOriginal)
                                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                performSave(image, displayedUrl, showingOriginal)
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
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewportSize = it },
                userScrollEnabled = scale <= 1.01f,
                beyondViewportPageCount = 1,
            ) { page ->
                val image = data.images[page]
                var menuExpanded by remember { mutableStateOf(false) }
                var menuPosition by remember { mutableStateOf(Offset.Zero) }
                val animated = remember(image, gifCacheVersion) { isAnimatedImage(image) }
                val previewUrl = image.thumbnailUrl ?: image.originalUrl
                val originalUrl = if (animated) gifUrlOf(image) else image.originalUrl
                val cachedAspect = remember(originalUrl, previewUrl, gifCacheVersion) {
                    GifMemoryCache.getAspect(originalUrl) ?: GifMemoryCache.getAspect(previewUrl)
                }
                var aspectKnown by remember(page) {
                    mutableStateOf((image.width > 0 && image.height > 0) || cachedAspect != null)
                }
                var aspect by remember(page) {
                    mutableFloatStateOf(
                        when {
                            image.width > 0 && image.height > 0 -> image.width.toFloat() / image.height
                            cachedAspect != null -> cachedAspect
                            else -> 0f
                        },
                    )
                }
                var previewLoading by remember(page) { mutableStateOf(true) }
                val flingJob = remember(page) { mutableStateOf<Job?>(null) }
                val isCurrentPage = page == pagerState.currentPage

                val pageAlreadyLoaded = remember(image, gifCacheVersion) { isOriginalLoaded(image) }
                val pageOriginal = manualOriginalPages.containsKey(page) ||
                    remember(image, settings, gifCacheVersion) {
                        shouldAutoLoadOriginal(context, settings, image)
                    }
                val pageOriginalAttempt = manualOriginalPages[page] ?: 0
                val pageOriginalFailed = failedOriginalPages[page] == true
                val pageGifInMemory = animated && !originalUrl.isNullOrBlank() &&
                    remember(originalUrl, gifCacheVersion) { GifMemoryCache.contains(originalUrl) }
                val pageOriginalReady = pageOriginal && !pageOriginalFailed &&
                    (readyOriginalPages[page] == true || pageGifInMemory)
                val pageShowingOriginal = pageOriginal && !pageOriginalFailed &&
                    (pageOriginalReady || pageAlreadyLoaded)
                val isLongImage = aspect > 0f && aspect < Adaptive.TallImageAspectThreshold
                val previewRequest = remember(context, previewUrl) {
                    previewUrl?.let {
                        ImageRequest.Builder(context)
                            .data(it)
                            .precision(Precision.INEXACT)
                            .decoderFactory(staticImageDecoderFactory())
                            .build()
                    }
                }
                LaunchedEffect(image, originalUrl) {
                    if (!image.isAnimated) {
                        GifTypeDetector.detect(app.container.client.httpClient, originalUrl ?: previewUrl)
                    }
                }
                val originalRequestModel = remember(context, originalUrl, aspect, pageOriginalAttempt) {
                    originalRequest(context, originalUrl, aspect, pageOriginalAttempt)
                }
                val pageUrl = if (pageShowingOriginal) {
                    originalUrl ?: previewUrl
                } else {
                    previewUrl ?: originalUrl
                }
                val scrollState = rememberScrollState()
                val openMenu: (Offset) -> Unit = { position ->
                    menuPosition = position
                    menuExpanded = true
                }

                val previewCallbacks = PreviewCallbacks(
                    onLoading = { previewLoading = true },
                    onLoaded = { width, height ->
                        previewLoading = false
                        if (width > 0 && height > 0) {
                            val loadedAspect = width.toFloat() / height
                            previewUrl?.let { GifMemoryCache.putAspect(it, loadedAspect) }
                            if (!aspectKnown) {
                                aspect = loadedAspect
                                aspectKnown = true
                            }
                        }
                    },
                    onError = { previewLoading = false },
                )
                val onOriginalLoaded: (Int, Int, Boolean) -> Unit = { width, height, detectedAnimated ->
                    previewLoading = false
                    if (width > 0 && height > 0) {
                        val loadedAspect = width.toFloat() / height
                        originalUrl?.let { GifMemoryCache.putAspect(it, loadedAspect) }
                        if (!aspectKnown) {
                            aspect = loadedAspect
                            aspectKnown = true
                        }
                    }
                    if (detectedAnimated) {
                        originalUrl?.let { GifMemoryCache.markAnimated(it, loaded = true) }
                        image.originalUrl?.let { GifMemoryCache.markAnimated(it, loaded = true) }
                        readyOriginalPages.remove(page)
                        failedOriginalPages.remove(page)
                        if (isCurrentPage) playing = true
                    } else {
                        originalUrl?.let { GifMemoryCache.markLoaded(it) }
                        image.originalUrl?.let { GifMemoryCache.markLoaded(it) }
                        readyOriginalPages[page] = true
                        failedOriginalPages.remove(page)
                        if (animated && isCurrentPage) playing = true
                    }
                }
                val onOriginalError: () -> Unit = {
                    failedOriginalPages[page] = true
                    scope.launch { snackbar.showSnackbar("原图加载失败") }
                }
                val originalLoading = pageOriginal && !pageOriginalReady &&
                    !pageAlreadyLoaded && !pageOriginalFailed
                val loadingProgress = if (originalLoading) originalUrl?.let(downloadProgress::get) else null

                LaunchedEffect(pageOriginal, pageOriginalReady, pageOriginalFailed, originalUrl) {
                    val key = originalUrl ?: return@LaunchedEffect
                    if (!pageOriginal || pageOriginalReady || pageOriginalFailed) {
                        ImageDownloadProgressTracker.clear(key)
                    }
                }

                LaunchedEffect(pagerState.currentPage) {
                    scrollState.scrollTo(0)
                }

                Box(Modifier.fillMaxSize().clipToBounds()) {
                    if (isLongImage) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .pointerInput(page) {
                                    detectTapGestures(onLongPress = openMenu)
                                },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(scrollState),
                            ) {
                                ViewerMediaLayer(
                                    animated = animated,
                                    previewRequest = previewRequest,
                                    originalUrl = originalUrl,
                                    originalRequest = originalRequestModel,
                                    originalAttempt = pageOriginalAttempt,
                                    showOriginal = pageOriginal,
                                    originalReady = pageOriginalReady,
                                    playing = playing,
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(aspect),
                                    previewCallbacks = previewCallbacks,
                                    onOriginalLoaded = onOriginalLoaded,
                                    onOriginalError = onOriginalError,
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(page) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            flingJob.value?.cancel()
                                            if (scale > 1f) {
                                                scale = 1f
                                                offset = Offset.Zero
                                            } else {
                                                scale = 2.5f
                                            }
                                        },
                                        onLongPress = openMenu,
                                    )
                                }
                                .pointerInput(page) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        flingJob.value?.cancel()
                                        flingJob.value = null
                                        val tracker = VelocityTracker()
                                        tracker.addPosition(down.uptimeMillis, down.position)
                                        var multiTouch = false
                                        var pressed = true
                                        while (pressed) {
                                            val event = awaitPointerEvent()
                                            val active = event.changes.filter { it.pressed }
                                            if (active.size > 1) multiTouch = true
                                            if (active.isNotEmpty()) {
                                                var centroid = Offset.Zero
                                                var time = 0L
                                                for (change in active) {
                                                    centroid += change.position
                                                    if (change.uptimeMillis > time) time = change.uptimeMillis
                                                }
                                                tracker.addPosition(time, centroid / active.size.toFloat())
                                            }
                                            pressed = event.changes.any { it.pressed }
                                        }
                                        if (!multiTouch && scale > 1.01f) {
                                            val velocity = tracker.calculateVelocity()
                                            if (velocity.x != 0f || velocity.y != 0f) {
                                                val max = maxPanOffset(scale, viewportSize, aspect)
                                                flingJob.value = scope.launch {
                                                    flingPan(
                                                        start = offset,
                                                        velocity = Offset(velocity.x, velocity.y),
                                                        max = max,
                                                        onUpdate = { offset = it },
                                                        isActive = { scale > 1.01f },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                .transformable(
                                    state = rememberTransformableState { zoomChange, panChange, _ ->
                                        val next = (scale * zoomChange).coerceIn(1f, 5f)
                                        scale = next
                                        if (next <= 1.01f) {
                                            offset = Offset.Zero
                                        } else {
                                            val max = maxPanOffset(next, viewportSize, aspect)
                                            offset = Offset(
                                                (offset.x + panChange.x).coerceIn(-max.x, max.x),
                                                (offset.y + panChange.y).coerceIn(-max.y, max.y),
                                            )
                                        }
                                    },
                                    canPan = { scale > 1.01f },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            ViewerMediaLayer(
                                animated = animated,
                                previewRequest = previewRequest,
                                originalUrl = originalUrl,
                                originalRequest = originalRequestModel,
                                originalAttempt = pageOriginalAttempt,
                                showOriginal = pageOriginal,
                                originalReady = pageOriginalReady,
                                playing = playing,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val pageScale = if (isCurrentPage) scale else 1f
                                        scaleX = pageScale
                                        scaleY = pageScale
                                        translationX = if (isCurrentPage) offset.x else 0f
                                        translationY = if (isCurrentPage) offset.y else 0f
                                    },
                                previewCallbacks = previewCallbacks,
                                onOriginalLoaded = onOriginalLoaded,
                                onOriginalError = onOriginalError,
                            )
                        }
                    }

                    if (previewLoading && !pageShowingOriginal) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center).size(36.dp),
                            color = Color.White,
                            strokeWidth = 3.dp,
                        )
                    }

                    if (originalLoading) {
                        OriginalLoadingPill(
                            progress = loadingProgress?.fraction,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = if (animated) 72.dp else 28.dp),
                        )
                    }

                    if (animated && !(pageShowingOriginal && playing)) {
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
                                    if (!pageShowingOriginal) "GIF 预览" else "GIF 已暂停",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(menuPosition.x.toInt(), menuPosition.y.toInt())
                            },
                    ) {
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("保存图片") },
                                onClick = {
                                    menuExpanded = false
                                    performSave(image, pageUrl, pageShowingOriginal)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("分享图片") },
                                onClick = {
                                    menuExpanded = false
                                    performShare(image, pageUrl)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("分享链接") },
                                onClick = {
                                    menuExpanded = false
                                    shareImageLink(context, image.bestUrl)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class PreviewCallbacks(
    val onLoading: () -> Unit,
    val onLoaded: (Int, Int) -> Unit,
    val onError: () -> Unit,
)

@Composable
private fun ViewerMediaLayer(
    animated: Boolean,
    previewRequest: ImageRequest?,
    originalUrl: String?,
    originalRequest: ImageRequest?,
    originalAttempt: Int,
    showOriginal: Boolean,
    originalReady: Boolean,
    playing: Boolean,
    contentScale: ContentScale,
    modifier: Modifier,
    previewCallbacks: PreviewCallbacks,
    onOriginalLoaded: (Int, Int, Boolean) -> Unit,
    onOriginalError: () -> Unit,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        if (animated) {
            if (showOriginal && originalUrl != null) {
                if (!originalReady) {
                    ViewerPreviewImage(previewRequest, contentScale, Modifier.fillMaxSize(), previewCallbacks)
                }
                GifImage(
                    url = originalUrl,
                    playing = playing,
                    contentScale = contentScale,
                    showSpinner = false,
                    attempt = originalAttempt,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (originalReady) 1f else 0f },
                    onLoaded = { onOriginalLoaded(0, 0, false) },
                    onError = onOriginalError,
                )
            } else {
                ViewerPreviewImage(previewRequest, contentScale, Modifier.fillMaxSize(), previewCallbacks)
            }
            return@Box
        }

        if (showOriginal && originalRequest != null) {
            if (!originalReady) {
                ViewerPreviewImage(previewRequest, contentScale, Modifier.fillMaxSize(), previewCallbacks)
            }
            AsyncImage(
                model = originalRequest,
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (originalReady) 1f else 0f },
                onSuccess = { state ->
                    val resultImage = state.result.image
                    onOriginalLoaded(
                        resultImage.width,
                        resultImage.height,
                        originalUrl != null && resultImage.isAnimatedDrawable(),
                    )
                },
                onError = { onOriginalError() },
            )
        } else {
            ViewerPreviewImage(previewRequest, contentScale, Modifier.fillMaxSize(), previewCallbacks)
        }
    }
}

@Composable
private fun ViewerPreviewImage(
    request: ImageRequest?,
    contentScale: ContentScale,
    modifier: Modifier,
    callbacks: PreviewCallbacks,
) {
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier,
        onLoading = { callbacks.onLoading() },
        onSuccess = { state ->
            callbacks.onLoaded(state.result.image.width, state.result.image.height)
        },
        onError = { callbacks.onError() },
    )
}

@Composable
private fun QualityTag(label: String) {
    Surface(
        color = if (label == "原图") {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
        } else {
            Color.White.copy(alpha = 0.16f)
        },
        shape = RoundedCornerShape(50),
    ) {
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

private fun Image.isAnimatedDrawable(): Boolean {
    val drawable = (this as? DrawableImage)?.drawable ?: return false
    return drawable is MovieDrawable ||
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable
}

private fun originalRequest(
    context: Context,
    url: String?,
    aspect: Float,
    attempt: Int,
): ImageRequest? {
    if (url.isNullOrBlank()) return null
    return ImageRequest.Builder(context)
        .data(url)
        .httpHeaders(
            NetworkHeaders.Builder()
                .set(ImageDownloadProgressTracker.HEADER, url)
                .build(),
        )
        .size(originalRequestSize(aspect))
        .maxBitmapSize(Size.ORIGINAL)
        .precision(Precision.INEXACT)
        .allowHardware(false)
        .memoryCacheKeyExtra("original_attempt", attempt.toString())
        .build()
}

private fun originalRequestSize(aspect: Float): Size {
    val budget = min(ORIGINAL_MAX_PIXELS, Runtime.getRuntime().maxMemory() / 32)
    if (aspect > 0f) {
        val targetWidth = sqrt(budget.toDouble() * aspect).toInt().coerceAtLeast(1)
        val targetHeight = (targetWidth / aspect).toInt().coerceAtLeast(1)
        return Size(targetWidth, targetHeight)
    }
    return Size.ORIGINAL
}

private suspend fun flingPan(
    start: Offset,
    velocity: Offset,
    max: Offset,
    onUpdate: (Offset) -> Unit,
    isActive: () -> Boolean,
) {
    var x = start.x
    var y = start.y
    var vx = velocity.x
    var vy = velocity.y
    var lastFrameNanos = 0L
    while (isActive()) {
        var stop = false
        withFrameNanos { now ->
            if (lastFrameNanos == 0L) lastFrameNanos = now
            val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = now

            x = (x + vx * dt).coerceIn(-max.x, max.x)
            y = (y + vy * dt).coerceIn(-max.y, max.y)
            if (max.x <= 0f || x <= -max.x || x >= max.x) vx = 0f
            if (max.y <= 0f || y <= -max.y || y >= max.y) vy = 0f

            val decay = exp(-PAN_FLING_FRICTION * dt)
            vx *= decay
            vy *= decay
            onUpdate(Offset(x, y))
            stop = vx * vx + vy * vy < PAN_FLING_MIN_VELOCITY * PAN_FLING_MIN_VELOCITY
        }
        if (stop) break
    }
}

private fun maxPanOffset(scale: Float, viewport: IntSize, aspect: Float): Offset {
    if (scale <= 1.01f || viewport.width <= 0 || viewport.height <= 0) return Offset.Zero
    val viewWidth = viewport.width.toFloat()
    val viewHeight = viewport.height.toFloat()
    val imageWidth: Float
    val imageHeight: Float
    if (aspect > 0f) {
        if (viewWidth / viewHeight > aspect) {
            imageHeight = viewHeight
            imageWidth = viewHeight * aspect
        } else {
            imageWidth = viewWidth
            imageHeight = viewWidth / aspect
        }
    } else {
        imageWidth = viewWidth
        imageHeight = viewHeight
    }
    val maxX = (imageWidth * scale - viewWidth).coerceAtLeast(0f) / 2f
    val maxY = (imageHeight * scale - viewHeight).coerceAtLeast(0f) / 2f
    return Offset(maxX, maxY)
}

@Composable
private fun OriginalLoadingPill(progress: Float?, modifier: Modifier = Modifier) {
    Surface(
        color = Color.Black.copy(alpha = 0.6f),
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (progress != null) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(16.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                    trackColor = Color.White.copy(alpha = 0.2f),
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            }
            Text(
                text = if (progress != null) {
                    "正在加载原图 ${(progress * 100).toInt()}%"
                } else {
                    "正在加载原图…"
                },
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
