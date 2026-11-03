package com.tiebareader.app.core.design.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.formatCount
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.model.ThreadSummary

@Composable
fun PinnedThreadsSection(
    pinned: List<ThreadSummary>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onClick: (ThreadSummary) -> Unit,
    onCopyLink: (ThreadSummary) -> Unit,
    onBlockForum: (String) -> Unit,
    onBlockUser: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pinned.isEmpty()) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        if (pinned.size == 1) {
            val thread = pinned.first()
            PinnedThreadRow(
                thread = thread,
                showPin = true,
                tinted = false,
                onClick = { onClick(thread) },
                onCopyLink = onCopyLink,
                onBlockForum = onBlockForum,
                onBlockUser = onBlockUser,
            )
        } else {
            val level = LocalAnimationLevel.current
            Column {
                PinnedHeader(
                    count = pinned.size,
                    expanded = expanded,
                    onToggle = onToggleExpanded,
                )
                AnimatedVisibility(
                    visible = expanded,
                    enter = if (level <= 0) {
                        EnterTransition.None
                    } else {
                        expandVertically(
                            animationSpec = tween(
                                durationMillis = if (level > 1) 220 else 140,
                                easing = FastOutSlowInEasing,
                            ),
                            expandFrom = Alignment.Top,
                        ) + fadeIn(tween(if (level > 1) 160 else 100))
                    },
                    exit = if (level <= 0) {
                        ExitTransition.None
                    } else {
                        shrinkVertically(
                            animationSpec = tween(
                                durationMillis = if (level > 1) 180 else 120,
                                easing = FastOutSlowInEasing,
                            ),
                            shrinkTowards = Alignment.Top,
                        ) + fadeOut(tween(if (level > 1) 100 else 80))
                    },
                ) {
                    Column {
                        HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                        PinnedThreadGrid(
                            pinned = pinned,
                            onClick = onClick,
                            onCopyLink = onCopyLink,
                            onBlockForum = onBlockForum,
                            onBlockUser = onBlockUser,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val level = LocalAnimationLevel.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = when {
            level <= 0 -> snap()
            level == 1 -> tween(120)
            else -> tween(200, easing = FastOutSlowInEasing)
        },
        label = "pinnedChevron",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(14.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "置顶",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 7.dp, vertical = 2.dp),
        )
        Spacer(Modifier.weight(1f))
        Icon(
            Icons.Outlined.KeyboardArrowDown,
            contentDescription = if (expanded) "收起置顶" else "展开置顶",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(20.dp)
                .rotate(rotation),
        )
    }
}

@Composable
private fun PinnedThreadGrid(
    pinned: List<ThreadSummary>,
    onClick: (ThreadSummary) -> Unit,
    onCopyLink: (ThreadSummary) -> Unit,
    onBlockForum: (String) -> Unit,
    onBlockUser: (Long) -> Unit,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        val columns = ((maxWidth + 5.dp) / (Adaptive.FeedMinColumnWidth + 5.dp))
            .toInt()
            .coerceIn(1, 3)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            pinned.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    rowItems.forEach { thread ->
                        PinnedThreadRow(
                            thread = thread,
                            modifier = Modifier.weight(1f),
                            onClick = { onClick(thread) },
                            onCopyLink = onCopyLink,
                            onBlockForum = onBlockForum,
                            onBlockUser = onBlockUser,
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedThreadRow(
    thread: ThreadSummary,
    modifier: Modifier = Modifier,
    showPin: Boolean = false,
    tinted: Boolean = true,
    onClick: () -> Unit,
    onCopyLink: (ThreadSummary) -> Unit,
    onBlockForum: (String) -> Unit,
    onBlockUser: (Long) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val rowBackground = if (tinted) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
    } else {
        Color.Transparent
    }
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(rowBackground)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                )
                .heightIn(min = 44.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showPin) {
                Icon(
                    Icons.Outlined.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = thread.title.ifBlank { "无标题" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${formatCount(thread.replyCount)}回复",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(16.dp),
            )
        }
        ThreadActionsMenu(
            expanded = menuExpanded,
            onDismiss = { menuExpanded = false },
            thread = thread,
            onBlockForum = onBlockForum,
            onBlockUser = onBlockUser,
            onCopyLink = { onCopyLink(thread) },
        )
    }
}
