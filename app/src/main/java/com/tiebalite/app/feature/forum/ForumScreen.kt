package com.tiebalite.app.feature.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.data.AppSettings
import com.tiebalite.app.core.design.displayForumName
import com.tiebalite.app.core.design.formatCount
import com.tiebalite.app.core.design.component.ErrorState
import com.tiebalite.app.core.design.component.LoadingDots
import com.tiebalite.app.core.design.component.SkeletonThreadCard
import com.tiebalite.app.core.design.component.ThreadCard
import com.tiebalite.app.core.design.threadLink
import com.tiebalite.app.core.model.ForumThreadCategory
import com.tiebalite.app.navigation.appViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumScreen(
    forumName: String,
    onBack: () -> Unit,
    onOpenSearch: (String) -> Unit,
    onOpenThread: (Long, Long?, ULong?) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenMedia: () -> Unit,
    onOpenComposer: (Long, String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: ForumViewModel = appViewModel(key = "forum-$forumName") { ForumViewModel(it, forumName) }
    val state by vm.state.collectAsStateWithLifecycle()
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(listState, state.threads.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                if (state.threads.isNotEmpty() && last >= state.threads.lastIndex + 2) vm.loadMore()
            }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Text(
                        displayForumName(state.forumName),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(onClick = { onOpenSearch(state.forumName) }) {
                        Icon(Icons.Outlined.Search, contentDescription = "吧内搜索")
                    }
                    if (settings.writesEnabled && account != null) {
                        IconButton(
                            onClick = { onOpenComposer(state.forum.id, state.forum.name) },
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "发帖")
                        }
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = vm::refresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when {
                state.showSkeleton -> {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(4) { SkeletonThreadCard() }
                    }
                }
                state.error != null && state.threads.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ErrorState(state.error.orEmpty(), onRetry = vm::refresh)
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(12.dp, 10.dp, 12.dp, 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "header") {
                            ForumHeader(
                                state = state,
                                canSign = account != null && settings.interactionsEnabled,
                                onSign = vm::sign,
                            )
                        }
                        item(key = "categories") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ForumThreadCategory.entries.forEach { category ->
                                    FilterChip(
                                        selected = state.category == category,
                                        onClick = { vm.setCategory(category) },
                                        label = { Text(category.label) },
                                    )
                                }
                            }
                        }
                        if (state.limitedMode) {
                            item(key = "limited") {
                                Text(
                                    "当前网络下匿名吧页受限，正在显示搜索到的相关帖子。登录后可浏览完整吧页。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f))
                                        .padding(10.dp),
                                )
                            }
                        }
                        if (state.threads.isEmpty()) {
                            item {
                                Text(
                                    "这个吧暂时没有可显示的帖子",
                                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        itemsIndexed(state.threads, key = { _, item -> item.id }) { _, thread ->
                            ThreadCard(
                                thread = thread,
                                modifier = Modifier.animateItem(),
                                onClick = { onOpenThread(thread.id, thread.forumId ?: state.forum.id, null) },
                                onForumClick = {},
                                onUserClick = { onOpenUser(it, thread.author.resolvedName) },
                                onImageClick = { images, index ->
                                    app.container.mediaViewer.open(images, index)
                                    onOpenMedia()
                                },
                                onBlockForum = { name -> vm.blockForum(name) },
                                onBlockUser = { id -> vm.blockUser(id) },
                                onCopyLink = {
                                    clipboard.setText(AnnotatedString(threadLink(thread.id)))
                                    scope.launch { snackbar.showSnackbar("链接已复制") }
                                },
                            )
                        }
                        if (state.loadingMore) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    LoadingDots()
                                }
                            }
                        } else if (!state.hasMore && state.threads.isNotEmpty()) {
                            item {
                                Text(
                                    "没有更多了",
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumHeader(
    state: ForumUiState,
    canSign: Boolean,
    onSign: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (!state.forum.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = state.forum.avatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        state.forum.title.take(1),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    state.forum.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "${formatCount(state.forum.memberCount)} 关注",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${formatCount(state.forum.threadCount)} 帖子",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (canSign) {
                Button(onClick = onSign, enabled = !state.signing) {
                    Text(if (state.signing) "签到中" else "签到")
                }
            }
        }
        if (state.forum.introduction.isNotBlank()) {
            Text(
                state.forum.introduction,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
