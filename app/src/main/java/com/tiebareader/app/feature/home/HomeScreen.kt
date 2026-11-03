package com.tiebareader.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.tiebareader.app.core.design.component.CompactTopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.component.ErrorState
import com.tiebareader.app.core.design.component.LoadingDots
import com.tiebareader.app.core.design.component.ScrollToTopFab
import com.tiebareader.app.core.design.component.SkeletonThreadCard
import com.tiebareader.app.core.design.component.ThreadCard
import com.tiebareader.app.core.design.component.rememberScrollToTopState
import com.tiebareader.app.core.design.component.tapToScrollToTop
import com.tiebareader.app.core.design.displayForumName
import com.tiebareader.app.core.design.formatCount
import com.tiebareader.app.core.design.threadLink
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.navigation.appViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
private fun HotForumFeed(
    forums: List<Forum>,
    message: String?,
    onOpenForum: (String) -> Unit,
    onRetry: () -> Unit,
    listState: LazyStaggeredGridState,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val side = Adaptive.sidePadding(maxWidth, Adaptive.FeedMaxWidth, minPadding = 6.dp)
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(Adaptive.FeedMinColumnWidth),
            state = listState,
            contentPadding = PaddingValues(side, 5.dp, side, 10.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalItemSpacing = 5.dp,
        ) {
            if (message != null) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.fillMaxWidth().padding(8.dp)) {
                        Text("推荐流暂时不可用", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "网络请求失败或推荐接口暂时不可用，先看看热门吧。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onRetry) { Text("重试推荐流") }
                    }
                }
            }
            item(span = StaggeredGridItemSpan.FullLine) {
                Text("热门吧", style = MaterialTheme.typography.titleMedium)
            }
            items(forums, key = { it.id }) { forum ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onOpenForum(forum.name) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(forum.title.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(forum.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${formatCount(forum.memberCount)} 热度",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("进入", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenThread: (Long, Long?) -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenMedia: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: HomeViewModel = appViewModel { HomeViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyStaggeredGridState()
    val scrollToTopState = rememberScrollToTopState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(listState, state.threads.size) {
        snapshotFlow {
            listState.isScrollInProgress to (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0)
        }
            .distinctUntilChanged()
            .collect { (scrolling, last) ->
                if (scrolling && state.threads.isNotEmpty() && last >= state.threads.lastIndex - 1) {
                    vm.loadMore()
                }
            }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CompactTopAppBar(
                modifier = Modifier.tapToScrollToTop(listState, scrollToTopState),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("贴吧阅读器", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "轻量浏览 · 安静地看贴",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Outlined.Search, contentDescription = "搜索")
                    }
                },
            )
        },
        floatingActionButton = {
            ScrollToTopFab(listState = listState, state = scrollToTopState)
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = vm::refresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when {
                state.showSkeleton -> {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val side = Adaptive.sidePadding(maxWidth, Adaptive.FeedMaxWidth, minPadding = 6.dp)
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Adaptive(Adaptive.FeedMinColumnWidth),
                            contentPadding = PaddingValues(side, 5.dp, side, 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalItemSpacing = 5.dp,
                        ) {
                            items(6) { SkeletonThreadCard() }
                        }
                    }
                }
                state.threads.isEmpty() && state.hotForums.isNotEmpty() -> {
                    HotForumFeed(
                        forums = state.hotForums,
                        message = state.error,
                        onOpenForum = onOpenForum,
                        onRetry = vm::retry,
                        listState = listState,
                    )
                }
                state.error != null && state.threads.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ErrorState(state.error.orEmpty(), onRetry = vm::retry)
                    }
                }
                state.threads.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ErrorState(
                            message = "没有获取到帖子，试试刷新或稍后再来",
                            onRetry = vm::refresh,
                        )
                    }
                }
                else -> {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val side = Adaptive.sidePadding(maxWidth, Adaptive.FeedMaxWidth, minPadding = 6.dp)
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Adaptive(Adaptive.FeedMinColumnWidth),
                            state = listState,
                            contentPadding = PaddingValues(side, 5.dp, side, 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalItemSpacing = 5.dp,
                        ) {
                            itemsIndexed(state.threads, key = { _, item -> item.id }) { _, thread ->
                                ThreadCard(
                                    thread = thread,
                                    onClick = { onOpenThread(thread.id, thread.forumId) },
                                    onForumClick = onOpenForum,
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
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                        LoadingDots()
                                    }
                                }
                            } else if (!state.hasMore) {
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    Text(
                                        "没有更多了",
                                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
