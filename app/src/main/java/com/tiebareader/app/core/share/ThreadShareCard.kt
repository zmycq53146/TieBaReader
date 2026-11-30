package com.tiebareader.app.core.share

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tiebareader.app.core.design.component.Avatar
import com.tiebareader.app.core.design.component.ContentBlocks
import com.tiebareader.app.core.design.component.LevelBadge
import com.tiebareader.app.core.design.contentPreviewText
import com.tiebareader.app.core.design.displayForumName
import com.tiebareader.app.core.design.formatTime
import com.tiebareader.app.core.design.threadLink
import com.tiebareader.app.core.model.Post
import kotlin.math.roundToInt

private val ShareCardBackground = Color(0xFFFFFFFF)
private val ShareDivider = Color(0xFFE3E6EE)
private val ShareMediaMaxHeight = 320.dp
private const val FOOTER_SLICE = 10_000

@Composable
fun ThreadShareCard(
    forumName: String,
    title: String,
    threadId: Long,
    opAuthorId: Long,
    posts: List<Post>,
    includeTitle: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().background(ShareCardBackground)) {
        if (includeTitle) {
            ShareSlice(0) {
                ShareTitle(forumName = forumName, title = title)
            }
        }
        posts.forEachIndexed { index, post ->
            key(post.id) {
                ShareSlice(index + 1) {
                    ShareFloor(
                        post = post,
                        isOp = opAuthorId > 0 && post.author.id == opAuthorId,
                        showDivider = includeTitle || index > 0,
                    )
                }
            }
        }
        ShareSlice(FOOTER_SLICE) {
            ShareFooter(
                forumName = forumName,
                threadId = threadId,
                floors = posts.map { it.floor }.filter { it > 0 },
            )
        }
    }
}

@Composable
private fun ShareSlice(index: Int, content: @Composable () -> Unit) {
    val host = LocalShareCaptureHost.current
    val layer = rememberGraphicsLayer()
    DisposableEffect(host, index, layer) {
        host?.set(index, layer)
        onDispose { host?.remove(index, layer) }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .drawWithContent {
                val intSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                if (intSize.width > 0 && intSize.height > 0) {
                    layer.record(intSize) {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(layer)
                } else {
                    drawContent()
                }
            },
    ) {
        content()
    }
}

@Composable
private fun ShareTitle(forumName: String, title: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(ShareCardBackground)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
    ) {
        Text(
            displayForumName(forumName),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            title.ifBlank { "无标题" },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ShareFloor(post: Post, isOp: Boolean, showDivider: Boolean) {
    Column(Modifier.fillMaxWidth().background(ShareCardBackground)) {
        if (showDivider) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(ShareDivider))
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.author, size = 28)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            post.author.resolvedName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (post.author.level > 0) {
                            Spacer(Modifier.width(5.dp))
                            LevelBadge(post.author.level)
                        }
                        if (isOp) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "楼主",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "${post.floor}楼",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        val time = formatTime(post.createdAtEpochSeconds)
                        if (time.isNotBlank()) {
                            Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Text(time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                        post.ipLocation?.takeIf { it.isNotBlank() }?.let { location ->
                            Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Text(
                                location,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (post.blocks.isEmpty()) {
                Text(
                    "此楼层暂无可见内容",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ContentBlocks(
                    blocks = post.blocks,
                    onImageClick = { _, _ -> },
                    staticCapture = true,
                    mediaMaxHeight = ShareMediaMaxHeight,
                )
            }
            if (post.previewSubposts.isNotEmpty() || post.subpostCount > 0) {
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    post.previewSubposts.take(3).forEach { subpost ->
                        Text(
                            "${subpost.author.resolvedName}：${subpost.blocks.contentPreviewText()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (post.subpostCount > 0) {
                        Text(
                            "共 ${post.subpostCount} 条回复",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareFooter(forumName: String, threadId: Long, floors: List<Int>) {
    val range = when {
        floors.isEmpty() -> ""
        floors.min() == floors.max() -> "${floors.min()}楼"
        else -> "${floors.min()}–${floors.max()}楼"
    }
    val source = listOf(displayForumName(forumName), range).filter { it.isNotBlank() }.joinToString(" · ")
    Column(
        Modifier
            .fillMaxWidth()
            .background(ShareCardBackground)
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(ShareDivider))
        Spacer(Modifier.height(10.dp))
        Text(source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(
            threadLink(threadId),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}
