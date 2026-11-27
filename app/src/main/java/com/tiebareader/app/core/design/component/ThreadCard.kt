package com.tiebareader.app.core.design.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiebareader.app.core.design.formatCount
import com.tiebareader.app.core.design.formatTime
import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.model.ThreadSummary
import com.tiebareader.app.core.model.TiebaEmoticon

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ThreadCard(
    thread: ThreadSummary,
    modifier: Modifier = Modifier,
    showAuthorLevel: Boolean = false,
    onClick: () -> Unit,
    onForumClick: (String) -> Unit = {},
    onUserClick: (Long) -> Unit = {},
    onImageClick: (List<ImageContent>, Int) -> Unit = { _, _ -> },
    onBlockForum: (String) -> Unit = {},
    onBlockUser: (Long) -> Unit = {},
    onCopyLink: () -> Unit = {},
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                ),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (thread.isTop) {
                        ChipLabel("置顶", Modifier.padding(end = 6.dp))
                    } else if (thread.isGood) {
                        ChipLabel("精华", Modifier.padding(end = 6.dp))
                    }
                    Text(
                        text = thread.forumName?.let { com.tiebareader.app.core.design.displayForumName(it) } ?: "贴吧",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .combinedClickable(
                                onClick = { thread.forumName?.let(onForumClick) },
                                onLongClick = {},
                            ),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        formatTime(thread.lastReplyAtEpochSeconds ?: thread.createdAtEpochSeconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = thread.title.ifBlank { "无标题" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (thread.previewText.isNotBlank()) {
                    ThreadPreview(
                        blocks = thread.blocks,
                        fallback = thread.previewText,
                        maxLines = 4,
                    )
                }

                if (thread.images.isNotEmpty()) {
                    MediaGrid(
                        images = thread.images,
                        maxCellHeight = com.tiebareader.app.core.design.Adaptive.FeedImageMaxHeight,
                        onImageClick = { index -> onImageClick(thread.images, index) },
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(thread.author, size = 24)
                    Spacer(Modifier.width(7.dp))
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = thread.author.resolvedName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .combinedClickable(
                                    onClick = { if (thread.author.id > 0) onUserClick(thread.author.id) },
                                    onLongClick = {},
                                ),
                        )
                        if (showAuthorLevel && thread.author.level > 0) {
                            Spacer(Modifier.width(5.dp))
                            LevelBadge(thread.author.level)
                        }
                    }
                    Stat(Icons.Outlined.ChatBubbleOutline, formatCount(thread.replyCount))
                    Stat(Icons.Outlined.Visibility, formatCount(thread.viewCount))
                    if (thread.likeCount > 0) {
                        Stat(Icons.Outlined.ThumbUp, formatCount(thread.likeCount))
                    }
                }
            }
        }

        ThreadActionsMenu(
            expanded = menuExpanded,
            onDismiss = { menuExpanded = false },
            thread = thread,
            onBlockForum = onBlockForum,
            onBlockUser = onBlockUser,
            onCopyLink = onCopyLink,
        )
    }
}

@Composable
fun ThreadActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    thread: ThreadSummary,
    onBlockForum: (String) -> Unit = {},
    onBlockUser: (Long) -> Unit = {},
    onCopyLink: () -> Unit = {},
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("复制帖子链接") },
            onClick = {
                onDismiss()
                onCopyLink()
            },
        )
        val forumName = thread.forumName
        if (!forumName.isNullOrBlank()) {
            DropdownMenuItem(
                text = { Text("屏蔽此吧") },
                onClick = {
                    onDismiss()
                    onBlockForum(forumName)
                },
            )
        }
        if (thread.author.id > 0) {
            DropdownMenuItem(
                text = { Text("屏蔽此用户") },
                onClick = {
                    onDismiss()
                    onBlockUser(thread.author.id)
                },
            )
        }
    }
}

@Composable
private fun Stat(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.padding(start = 12.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.outline)
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun ThreadPreview(
    blocks: List<ContentBlock>,
    fallback: String,
    maxLines: Int,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val (annotated, inlineContent) = remember(blocks, primaryColor) {
        val inlineMap = mutableMapOf<String, InlineTextContent>()
        val text = buildAnnotatedString {
            var appended = false
            blocks.forEachIndexed { index, block ->
                when (block) {
                    is ContentBlock.Text -> {
                        val value = block.text.trim()
                        if (value.isEmpty()) return@forEachIndexed
                        if (appended) append(' ')
                        append(value)
                        appended = true
                    }
                    is ContentBlock.Link -> {
                        val value = block.text.trim()
                        if (value.isEmpty()) return@forEachIndexed
                        if (appended) append(' ')
                        withStyle(SpanStyle(color = primaryColor)) { append(value) }
                        appended = true
                    }
                    is ContentBlock.Mention -> {
                        if (appended) append(' ')
                        withStyle(SpanStyle(color = primaryColor)) { append("@${block.name}") }
                        appended = true
                    }
                    is ContentBlock.Emoticon -> {
                        if (appended) append(' ')
                        val key = "emoticon_$index"
                        appendInlineContent(key, TiebaEmoticon.label(block))
                        inlineMap[key] = InlineTextContent(
                            Placeholder(
                                width = 18.sp,
                                height = 18.sp,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                            ),
                        ) {
                            EmoticonImage(block, size = 18.dp)
                        }
                        appended = true
                    }
                    is ContentBlock.Voice -> {
                        if (appended) append(' ')
                        append("[语音]")
                        appended = true
                    }
                    is ContentBlock.Video -> {
                        if (appended) append(' ')
                        append("[视频]")
                        appended = true
                    }
                    is ContentBlock.Image -> Unit
                }
            }
        }
        text to inlineMap
    }
    if (annotated.text.isEmpty()) {
        Text(
            text = fallback,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }
    Text(
        text = annotated,
        inlineContent = inlineContent,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun SkeletonThreadCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShimmerBox(Modifier.size(42.dp, 18.dp), corner = 5)
                Spacer(Modifier.width(8.dp))
                ShimmerBox(Modifier.size(70.dp, 12.dp), corner = 4)
                Spacer(Modifier.weight(1f))
                ShimmerBox(Modifier.size(40.dp, 10.dp), corner = 4)
            }
            ShimmerBox(Modifier.fillMaxWidth().height(20.dp), corner = 5)
            ShimmerBox(Modifier.fillMaxWidth(0.72f).height(20.dp), corner = 5)
            ShimmerBox(Modifier.fillMaxWidth().height(14.dp), corner = 4)
            ShimmerBox(Modifier.fillMaxWidth(0.55f).height(14.dp), corner = 4)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) {
                    ShimmerBox(Modifier.weight(1f).height(90.dp), corner = 9)
                }
            }
        }
    }
}
