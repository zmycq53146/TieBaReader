package com.tiebareader.app.core.design.component

import android.content.Context
import android.content.Intent
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.ImageDecoder
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.decode.BitmapFactoryDecoder
import coil3.decode.Decoder
import coil3.decode.StaticImageDecoder
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.share.LocalShareImageTracker
import com.tiebareader.app.core.share.TrackShareImage
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.theme.LocalAppSettings
import com.tiebareader.app.core.design.theme.LocalTabVisible
import com.tiebareader.app.core.media.GifMemoryCache
import com.tiebareader.app.core.media.GifTypeDetector
import com.tiebareader.app.core.media.canPlayGif
import com.tiebareader.app.core.media.gifUrlOf
import com.tiebareader.app.core.media.isAnimatedImage
import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.model.TiebaEmoticon
import com.tiebareader.app.core.network.ImageDownloadProgressTracker
import com.tiebareader.app.core.share.MediaShare
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

private fun ImageContent.isTallImage(): Boolean =
    width > 0 && height > 0 && aspectRatio < Adaptive.TallImageAspectThreshold

@Composable
fun MediaGrid(
    images: List<ImageContent>,
    modifier: Modifier = Modifier,
    maxVisible: Int = 9,
    maxCellHeight: Dp = Adaptive.DetailImageMaxHeight,
    onImageClick: (Int) -> Unit,
    interactive: Boolean = true,
) {
    if (images.isEmpty()) return
    val visible = images.take(maxVisible)
    val gap = 4.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        when {
            visible.size == 1 -> {
                val image = visible[0]
                val ratio = image.aspectRatio.coerceIn(0.45f, 2.4f)
                val height = (maxWidth / ratio).coerceIn(140.dp, maxCellHeight)
                val width = (height * ratio).coerceAtMost(maxWidth)
                val tall = image.isTallImage()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    MediaCell(
                        image = image,
                        modifier = Modifier
                            .width(width)
                            .height(height),
                        contentScale = if (tall) ContentScale.Crop else ContentScale.Fit,
                        alignment = if (tall) Alignment.TopCenter else Alignment.Center,
                        onClick = { onImageClick(0) },
                        interactive = interactive,
                    )
                }
            }
            visible.size == 2 -> {
                val cellWidth = (maxWidth - gap) / 2
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.Top,
                ) {
                    visible.forEachIndexed { index, image ->
                        val ratio = image.aspectRatio.coerceIn(0.45f, 2.4f)
                        val height = (cellWidth / ratio).coerceIn(100.dp, maxCellHeight)
                        val width = (height * ratio).coerceAtMost(cellWidth)
                        val tall = image.isTallImage()
                        Box(
                            Modifier.weight(1f).height(height),
                            contentAlignment = Alignment.Center,
                        ) {
                            MediaCell(
                                image = image,
                                modifier = Modifier
                                    .width(width)
                                    .height(height),
                                contentScale = if (tall) ContentScale.Crop else ContentScale.Fit,
                                alignment = if (tall) Alignment.TopCenter else Alignment.Center,
                                onClick = { onImageClick(index) },
                                interactive = interactive,
                            )
                        }
                    }
                }
            }
            else -> {
                val cellWidth = (maxWidth - gap * 2) / 3
                val cellHeight = cellWidth.coerceIn(80.dp, maxCellHeight)
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    visible.chunked(3).forEachIndexed { rowIndex, rowImages ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            rowImages.forEachIndexed { columnIndex, image ->
                                val index = rowIndex * 3 + columnIndex
                                Box(Modifier.weight(1f).height(cellHeight)) {
                                    MediaCell(
                                        image = image,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = if (image.isTallImage()) ContentScale.Crop else ContentScale.Fit,
                                        alignment = if (image.isTallImage()) Alignment.TopCenter else Alignment.Center,
                                        onClick = { onImageClick(index) },
                                        interactive = interactive,
                                    )
                                    if (index == visible.lastIndex && images.size > maxVisible) {
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0x99000000)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                "+${images.size - maxVisible}",
                                                color = Color.White,
                                                style = MaterialTheme.typography.titleLarge,
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(3 - rowImages.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaCell(
    image: ImageContent,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    alignment: Alignment = Alignment.Center,
    onClick: () -> Unit,
    interactive: Boolean = true,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val settings = LocalAppSettings.current
    val cacheVersion by GifMemoryCache.version.collectAsState()
    val gifUrl = remember(image) { gifUrlOf(image) }
    val animated = remember(image, cacheVersion) { isAnimatedImage(image) }
    val app = context.applicationContext as TiebaApplication
    LaunchedEffect(gifUrl, image.isAnimated, interactive) {
        if (interactive && !image.isAnimated) GifTypeDetector.detect(app.container.imageHttpClient, gifUrl)
    }
    val shouldPlay = remember(image, settings, cacheVersion, interactive) {
        interactive && canPlayGif(context, settings, image)
    }
    val tabVisible = LocalTabVisible.current
    var gifReady by remember(gifUrl, shouldPlay, animated) { mutableStateOf(false) }
    val showGif = animated && shouldPlay && gifUrl != null
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(
                if (interactive) {
                    Modifier.combinedClickable(
                        onClick = onClick,
                        onLongClick = { menuExpanded = true },
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        // GIF 加载完成后隐藏静态预览，避免透明帧透出第一帧预览图
        if (!showGif || !gifReady) {
            StaticAsyncImage(
                model = image.thumbnailUrl ?: image.originalUrl,
                contentDescription = null,
                contentScale = contentScale,
                alignment = alignment,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showGif) {
            GifImage(
                url = gifUrl!!,
                playing = tabVisible,
                contentScale = contentScale,
                alignment = alignment,
                showSpinner = false,
                modifier = Modifier.fillMaxSize(),
                onLoaded = { gifReady = true },
            )
        }
        if (animated && !(shouldPlay && gifReady)) {
            GifBadge(Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }
        if (interactive) {
            MediaActionsMenu(
                image = image,
                expanded = menuExpanded,
                onDismiss = { menuExpanded = false },
            )
        }
    }
}

@Composable
internal fun MediaActionsMenu(
    image: ImageContent,
    expanded: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as TiebaApplication
    val scope = rememberCoroutineScope()
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("分享图片") },
            onClick = {
                onDismiss()
                scope.launch {
                    val ok = runCatching {
                        MediaShare.shareImage(context, app.container.imageHttpClient, image)
                    }.getOrDefault(false)
                    if (!ok) Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show()
                }
            },
        )
        DropdownMenuItem(
            text = { Text("分享链接") },
            onClick = {
                onDismiss()
                shareImageLink(context, image.bestUrl)
            },
        )
    }
}

internal fun shareImageLink(context: Context, url: String?) {
    if (url.isNullOrBlank()) return
    context.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            },
            "分享图片链接",
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

fun staticImageDecoderFactory(): Decoder.Factory =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        StaticImageDecoder.Factory()
    } else {
        BitmapFactoryDecoder.Factory()
    }

@Composable
fun StaticAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    alignment: Alignment = Alignment.Center,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var retryCount by remember(model) { mutableIntStateOf(0) }
    val shareCapture = LocalShareImageTracker.current != null
    val request = remember(model, retryCount, shareCapture) {
        model?.let {
            ImageRequest.Builder(context)
                .data(it)
                .decoderFactory(staticImageDecoderFactory())
                .allowHardware(!shareCapture)
                .apply {
                    if (retryCount > 0) {
                        memoryCacheKeyExtra("retry", retryCount.toString())
                    }
                }
                .build()
        }
    }
    var imageState by remember(request) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }
    Box(modifier) {
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = alignment,
            onState = { imageState = it },
            modifier = Modifier.matchParentSize(),
        )
        when (imageState) {
            is AsyncImagePainter.State.Loading -> ShimmerBox(Modifier.matchParentSize(), corner = 10)
            is AsyncImagePainter.State.Error -> if (shareCapture) {
                Box(
                    Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "图片",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            } else {
                ImageErrorOverlay(
                    onRetry = {
                        val key = model?.toString()
                        scope.launch {
                            if (key != null) {
                                withContext(Dispatchers.IO) {
                                    SingletonImageLoader.get(context).diskCache?.remove(key)
                                }
                            }
                            retryCount++
                        }
                    },
                    modifier = Modifier.matchParentSize(),
                )
            }
            else -> Unit
        }
    }
    TrackShareImage(model, imageState)
}

@Composable
fun GifImage(
    url: String,
    playing: Boolean,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    alignment: Alignment = Alignment.Center,
    showSpinner: Boolean = true,
    attempt: Int = 0,
    onLoaded: (() -> Unit)? = null,
    onError: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        val request = remember(context, url, playing, attempt) {
            ImageRequest.Builder(context)
                .data(url)
                .apply {
                    if (!playing) decoderFactory(staticImageDecoderFactory())
                    if (attempt > 0) memoryCacheKeyExtra("attempt", attempt.toString())
                }
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = contentScale,
            alignment = alignment,
            modifier = modifier,
            onSuccess = {
                GifMemoryCache.markAnimated(url, loaded = true)
                onLoaded?.invoke()
            },
            onError = { onError?.invoke() },
        )
        return
    }
    val app = context.applicationContext as TiebaApplication
    val bytes by produceState<ByteArray?>(initialValue = GifMemoryCache.get(url), url, attempt) {
        if (value != null) return@produceState
        val loaded = withContext(Dispatchers.IO) {
            val diskBytes = runCatching {
                SingletonImageLoader.get(context).diskCache?.openSnapshot(url)?.use { snapshot ->
                    snapshot.data.toFile().readBytes()
                }
            }.getOrNull()?.takeIf { it.isNotEmpty() }
            diskBytes ?: runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36")
                    .header(ImageDownloadProgressTracker.HEADER, url)
                    .build()
                app.container.imageHttpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) response.body.bytes() else null
                }
            }.getOrNull()?.takeIf { it.isNotEmpty() }
        }
        if (loaded != null) {
            GifMemoryCache.put(url, loaded)
            value = loaded
        } else {
            onError?.invoke()
        }
    }
    val drawable = remember(bytes) {
        bytes?.let {
            runCatching {
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(it)))
            }.getOrNull()
        }
    }
    var frameTick by remember(drawable) { mutableIntStateOf(0) }
    LaunchedEffect(drawable) {
        if (drawable != null) {
            val width = drawable.intrinsicWidth
            val height = drawable.intrinsicHeight
            if (width > 0 && height > 0) {
                GifMemoryCache.putAspect(url, width.toFloat() / height)
            }
            onLoaded?.invoke()
        }
    }
    LaunchedEffect(drawable, playing) {
        val animated = drawable as? AnimatedImageDrawable ?: return@LaunchedEffect
        animated.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        if (playing) {
            animated.start()
            try {
                while (isActive) {
                    withFrameNanos { frameTick++ }
                }
            } finally {
                animated.stop()
            }
        } else {
            animated.stop()
        }
    }
    if (drawable == null) {
        if (showSpinner) {
            Box(modifier, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
            }
        }
    } else {
        val layoutDirection = LocalLayoutDirection.current
        Canvas(modifier) {
            frameTick
            val intrinsicWidth = drawable.intrinsicWidth
            val intrinsicHeight = drawable.intrinsicHeight
            if (intrinsicWidth > 0 && intrinsicHeight > 0) {
                val factor = contentScale.computeScaleFactor(
                    Size(intrinsicWidth.toFloat(), intrinsicHeight.toFloat()),
                    Size(size.width, size.height),
                )
                val scaled = IntSize(
                    (intrinsicWidth * factor.scaleX).roundToInt(),
                    (intrinsicHeight * factor.scaleY).roundToInt(),
                )
                val offset = alignment.align(
                    scaled,
                    IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    layoutDirection,
                )
                drawable.setBounds(offset.x, offset.y, offset.x + scaled.width, offset.y + scaled.height)
            } else {
                drawable.setBounds(0, 0, size.width.toInt(), size.height.toInt())
            }
            drawable.draw(drawContext.canvas.nativeCanvas)
        }
    }
}

@Composable
fun VideoPlaceholder(
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    description: String? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text("▶", color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f)) {
            Text("视频内容", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(
                description ?: if (onOpen != null) "点击在浏览器中打开" else "当前版本暂不内嵌播放",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun EmoticonImage(
    emoticon: ContentBlock.Emoticon,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    val url = TiebaEmoticon.imageUrl(emoticon)
    val label = TiebaEmoticon.label(emoticon)
    if (url == null) {
        Text(label, modifier = modifier)
        return
    }
    val context = LocalContext.current
    val shareCapture = LocalShareImageTracker.current != null
    val model = remember(url, shareCapture) {
        ImageRequest.Builder(context)
            .data(url)
            .allowHardware(!shareCapture)
            .build()
    }
    var imageState by remember(model) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = model,
            contentDescription = label,
            onState = { imageState = it },
            modifier = Modifier.matchParentSize(),
        )
        if (imageState is AsyncImagePainter.State.Error) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
    }
    TrackShareImage(url, imageState)
}

@Composable
fun MediaLoadingPlaceholder(modifier: Modifier = Modifier) {
    ShimmerBox(modifier.fillMaxWidth().height(180.dp), corner = 10)
}
