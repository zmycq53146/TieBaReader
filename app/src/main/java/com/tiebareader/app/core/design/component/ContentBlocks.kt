package com.tiebareader.app.core.design.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.theme.LocalAppSettings
import com.tiebareader.app.core.design.theme.LocalTabVisible
import com.tiebareader.app.core.media.GifMemoryCache
import com.tiebareader.app.core.media.canPlayGif
import com.tiebareader.app.core.media.gifUrlOf
import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.ImageContent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentBlocks(
    blocks: List<ContentBlock>,
    modifier: Modifier = Modifier,
    onImageClick: (List<ImageContent>, Int) -> Unit,
    onUserClick: (Long) -> Unit = {},
    onOpenLink: (String) -> Unit = {},
    onVideoClick: (String) -> Unit = {},
    showMedia: Boolean = true,
    mediaMaxHeight: Dp = Adaptive.DetailImageMaxHeight,
    staticCapture: Boolean = false,
) {
    val images = blocks.mapNotNull { (it as? ContentBlock.Image)?.content }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        var inline = mutableListOf<ContentBlock>()

        @Composable
        fun flushInline() {
            if (inline.isEmpty()) return
            val snapshot = inline.toList()
            inline = mutableListOf()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                snapshot.forEach { block ->
                    when (block) {
                        is ContentBlock.Text -> if (staticCapture) {
                            Text(
                                text = block.text,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        } else {
                            SelectionContainer {
                                Text(
                                    text = block.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        }
                        is ContentBlock.Link -> {
                            Text(
                                text = block.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = if (staticCapture) {
                                    Modifier
                                } else {
                                    Modifier.clickable { block.url?.let(onOpenLink) }
                                },
                            )
                        }
                        is ContentBlock.Mention -> {
                            Text(
                                text = "@${block.name}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                modifier = if (staticCapture) {
                                    Modifier
                                } else {
                                    Modifier.clickable { block.uid?.takeIf { it > 0 }?.let(onUserClick) }
                                },
                            )
                        }
                        is ContentBlock.Emoticon -> EmoticonImage(block)
                        is ContentBlock.Voice -> VoiceChip(block.durationSeconds, interactive = !staticCapture)
                        is ContentBlock.Video -> if (staticCapture) {
                            StaticVideoBlock(block.coverUrl, mediaMaxHeight)
                        } else {
                            VideoPlaceholder(onOpen = block.webUrl?.let { url -> { onVideoClick(url) } })
                        }
                        is ContentBlock.Image -> Unit
                    }
                }
            }
        }

        blocks.forEach { block ->
            if (block is ContentBlock.Image || block is ContentBlock.Video) {
                flushInline()
                when (block) {
                    is ContentBlock.Image -> if (showMedia) {
                        val index = images.indexOf(block.content)
                        if (block.content.isAnimated && !staticCapture) {
                            InlineGif(
                                image = block.content,
                                maxHeight = mediaMaxHeight,
                                onClick = { onImageClick(images, index.coerceAtLeast(0)) },
                            )
                        } else {
                            MediaGrid(
                                images = listOf(block.content),
                                maxVisible = 1,
                                maxCellHeight = mediaMaxHeight,
                                onImageClick = { onImageClick(images, index.coerceAtLeast(0)) },
                                interactive = !staticCapture,
                            )
                        }
                    }
                    is ContentBlock.Video -> if (staticCapture) {
                        StaticVideoBlock(block.coverUrl, mediaMaxHeight)
                    } else {
                        VideoPlaceholder(onOpen = block.webUrl?.let { url -> { onVideoClick(url) } })
                    }
                }
            } else {
                inline.add(block)
            }
        }
        flushInline()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InlineGif(image: ImageContent, maxHeight: Dp, onClick: () -> Unit) {
    val context = LocalContext.current
    val settings = LocalAppSettings.current
    val cacheVersion by GifMemoryCache.version.collectAsState()
    val url = gifUrlOf(image) ?: return
    val shouldPlay = remember(image, settings, cacheVersion) {
        canPlayGif(context, settings, image)
    }
    var gifReady by remember(url, shouldPlay) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val ratio = image.aspectRatio.coerceIn(0.45f, 2.4f)
        val height = (maxWidth / ratio).coerceIn(160.dp, maxHeight)
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                ),
            contentAlignment = Alignment.Center,
        ) {
            // GIF 加载完成后隐藏静态预览，避免透明帧透出第一帧预览图
            if (!(shouldPlay && gifReady)) {
                StaticAsyncImage(
                    model = image.thumbnailUrl ?: image.originalUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (shouldPlay) {
                GifImage(
                    url = url,
                    playing = LocalTabVisible.current,
                    showSpinner = false,
                    modifier = Modifier.fillMaxSize(),
                    onLoaded = { gifReady = true },
                )
            }
            if (!(shouldPlay && gifReady)) {
                GifBadge(Modifier.align(Alignment.BottomEnd).padding(6.dp))
            }
            MediaActionsMenu(
                image = image,
                expanded = menuExpanded,
                onDismiss = { menuExpanded = false },
            )
        }
    }
}

@Composable
private fun StaticVideoBlock(coverUrl: String?, maxHeight: Dp) {
    if (coverUrl.isNullOrBlank()) {
        VideoPlaceholder(onOpen = null, description = "视频")
        return
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(maxHeight.coerceAtMost(240.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
            StaticAsyncImage(
                model = coverUrl,
                contentDescription = "视频",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Text(
                "视频",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xB3000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
    }
}

@Composable
private fun VoiceChip(seconds: Int, interactive: Boolean = true) {
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .then(if (interactive) Modifier.clickable { } else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "语音 ${seconds}s",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
