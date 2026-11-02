package com.tiebalite.app.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.design.Adaptive
import com.tiebalite.app.core.design.component.Avatar
import com.tiebalite.app.core.design.component.ErrorState
import com.tiebalite.app.core.design.component.LoadingDots
import com.tiebalite.app.core.design.component.SectionHeader
import com.tiebalite.app.core.design.component.ThreadCard
import com.tiebalite.app.core.design.displayForumName
import com.tiebalite.app.core.design.formatCount
import com.tiebalite.app.navigation.appViewModel
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserProfileScreen(
    userId: Long,
    fallbackName: String,
    onBack: () -> Unit,
    onOpenThread: (Long, Long?) -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenMedia: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: UserViewModel = appViewModel(key = "user-$userId") {
        UserViewModel(it, userId, fallbackName)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyStaggeredGridState()

    LaunchedEffect(listState, state.threads.size, state.hasMore) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                if (state.hasMore && state.threads.isNotEmpty() && last >= state.threads.lastIndex) {
                    vm.loadMore()
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Text(
                        state.profile?.user?.resolvedName ?: fallbackName.ifBlank { "用户主页" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { padding ->
        when {
            state.loading && state.profile == null -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { LoadingDots() }
            }
            state.error != null && state.profile == null -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    ErrorState(state.error.orEmpty(), onRetry = vm::retry)
                }
            }
            else -> {
                val profile = state.profile
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                    val side = Adaptive.sidePadding(maxWidth, Adaptive.FeedMaxWidth)
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Adaptive(Adaptive.FeedMinColumnWidth),
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(side, 10.dp, side, 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                    ) {
                    if (profile != null) {
                        item(key = "profile", span = StaggeredGridItemSpan.FullLine) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Column(
                                    Modifier
                                        .widthIn(max = Adaptive.ReadingMaxWidth)
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Avatar(
                                        com.tiebalite.app.core.model.UserSummary(
                                            id = profile.user.id,
                                            name = profile.user.name,
                                            displayName = profile.user.resolvedName,
                                            portraitUrl = profile.user.portraitUrl,
                                            level = profile.user.level,
                                        ),
                                        size = 72,
                                    )
                                    Spacer(Modifier.padding(top = 8.dp))
                                    Text(
                                        profile.user.resolvedName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (profile.user.name.isNotBlank() && profile.user.name != profile.user.resolvedName) {
                                        Text(
                                            "@${profile.user.name}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (profile.intro.isNotBlank()) {
                                        Spacer(Modifier.padding(top = 6.dp))
                                        Text(
                                            profile.intro,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.padding(top = 12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                        Stat(profile.followingCount, "关注")
                                        Stat(profile.followerCount, "粉丝")
                                        Stat(profile.threadCount, "发帖")
                                        Stat(profile.agreeCount, "获赞")
                                    }
                                }
                            }
                        }
                        if (profile.followedForums.isNotEmpty()) {
                            item(key = "forums", span = StaggeredGridItemSpan.FullLine) {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Column(Modifier.widthIn(max = Adaptive.ReadingMaxWidth).fillMaxWidth()) {
                                    SectionHeader("关注的吧 ${profile.followedForumCount}")
                                    Spacer(Modifier.padding(top = 4.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        profile.followedForums.take(20).forEach { forum ->
                                            AssistChip(
                                                onClick = { onOpenForum(forum.name) },
                                                label = { Text(displayForumName(forum.name)) },
                                            )
                                        }
                                    }
                                    }
                                }
                            }
                        }
                    }
                    item(key = "threads-title", span = StaggeredGridItemSpan.FullLine) {
                        SectionHeader("发布的主题")
                    }
                    if (state.threads.isEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                "暂无公开主题",
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    } else {
                        items(state.threads, key = { it.id }) { thread ->
                            ThreadCard(
                                thread = thread,
                                modifier = Modifier.animateItem(),
                                onClick = { onOpenThread(thread.id, thread.forumId) },
                                onForumClick = onOpenForum,
                                onUserClick = { id -> onOpenUser(id, thread.author.resolvedName) },
                                onImageClick = { images, index ->
                                    app.container.mediaViewer.open(images, index)
                                    onOpenMedia()
                                },
                            )
                        }
                        if (state.hasMore) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                                    LoadingDots()
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(count: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(formatCount(count), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
