package com.tiebalite.app.core.design.component

import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.ImageDecoder
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.model.ImageContent
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Request

@Composable
fun MediaGrid(
    images: List<ImageContent>,
    modifier: Modifier = Modifier,
    maxVisible: Int = 9,
    onImageClick: (Int) -> Unit,
) {
    if (images.isEmpty()) return
    val visible = images.take(maxVisible)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when {
            visible.size == 1 -> {
                MediaCell(
                    image = visible[0],
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    onClick = { onImageClick(0) },
                )
            }
            visible.size == 2 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    visible.forEachIndexed { index, image ->
                        MediaCell(
                            image = image,
                            modifier = Modifier
                                .weight(1f)
                                .height(140.dp),
                            onClick = { onImageClick(index) },
                        )
                    }
                }
            }
            else -> {
                visible.chunked(3).forEachIndexed { rowIndex, rowImages ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowImages.forEachIndexed { columnIndex, image ->
                            val index = rowIndex * 3 + columnIndex
                            Box(Modifier.weight(1f)) {
                                MediaCell(
                                    image = image,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                    onClick = { onImageClick(index) },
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

@Composable
private fun MediaCell(
    image: ImageContent,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = image.thumbnailUrl ?: image.originalUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (image.isAnimated) {
            GifBadge(Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }
    }
}

@Composable
fun GifImage(
    url: String,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
        return
    }
    val context = LocalContext.current
    val app = context.applicationContext as TiebaApplication
    val bytes by produceState<ByteArray?>(initialValue = null, url) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36")
                    .build()
                app.container.client.httpClient.newCall(request).execute().use { it.body.bytes() }
            }.getOrNull()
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
    LaunchedEffect(drawable, playing) {
        val animated = drawable as? AnimatedImageDrawable ?: return@LaunchedEffect
        animated.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        if (playing) {
            animated.start()
            while (isActive) {
                withFrameNanos { frameTick++ }
            }
        } else {
            animated.stop()
        }
    }
    if (drawable == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
        }
    } else {
        Canvas(modifier) {
            frameTick
            drawable.setBounds(0, 0, size.width.toInt(), size.height.toInt())
            drawable.draw(drawContext.canvas.nativeCanvas)
        }
    }
}

@Composable
fun VideoPlaceholder(
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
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
                if (onOpen != null) "点击在浏览器中打开" else "当前版本暂不内嵌播放",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun EmoticonImage(code: String, modifier: Modifier = Modifier) {
    val number = code.filter(Char::isDigit)
    if (number.isEmpty()) {
        Text("[$code]", modifier = modifier)
        return
    }
    AsyncImage(
        model = "https://tb2.bdstatic.com/tb/editor/images/client/image_emoticon$number.png",
        contentDescription = code,
        modifier = modifier.size(24.dp),
    )
}

@Composable
fun MediaLoadingPlaceholder(modifier: Modifier = Modifier) {
    ShimmerBox(modifier.fillMaxWidth().height(180.dp), corner = 10)
}
