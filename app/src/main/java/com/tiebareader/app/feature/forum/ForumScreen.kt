package com.tiebareader.app.feature.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import com.tiebareader.app.core.design.component.CompactTopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.displayForumName
import com.tiebareader.app.core.design.formatCount
import com.tiebareader.app.core.design.component.ErrorState
import com.tiebareader.app.core.design.component.LevelBadge
import com.tiebareader.app.core.design.component.LoadingDots
import com.tiebareader.app.core.design.component.PinnedThreadsSection
import com.tiebareader.app.core.design.component.ScrollToTopFab
import com.tiebareader.app.core.design.component.SkeletonThreadCard
import com.tiebareader.app.core.design.component.ThreadCard
import com.tiebareader.app.core.design.component.ToolRail
import com.tiebareader.app.core.design.component.ToolRailButton
import com.tiebareader.app.core.design.component.rememberScrollToTopState
import com.tiebareader.app.core.design.component.tapToScrollToTop
import com.tiebareader.app.core.design.threadLink
import com.tiebareader.app.core.model.ForumThreadCategory
import com.tiebareader.app.navigation.appViewModel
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
    onLogin: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: ForumViewModel = appViewModel(key = "forum-$forumName") { ForumViewModel(it, forumName) }
    val state by vm.state.collectAsStateWithLifecycle()
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val collapsePinned = settings.collapsePinnedThreads
    val pinnedThreads = remember(state.threads) { state.threads.filter { it.isTop } }
    val feedThreads = remember(state.threads, collapsePinned) {
        if (collapsePinned) state.threads.filterNot { it.isTop } else state.threads
    }
    val hasPinnedSection = collapsePinned && pinnedThreads.isNotEmpty()
    var pinnedExpanded by rememberSaveable(forumName) { mutableStateOf(false) }
    val listState = rememberLazyStaggeredGridState()
    val scrollToTopState = rememberScrollToTopState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(listState, feedThreads.size) {
        snapshotFlow {
            listState.isScrollInProgress to (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0)
        }
            .distinctUntilChanged()
            .collect { (scrolling, last) ->
                if (scrolling && feedThreads.isNotEmpty() && last >= feedThreads.lastIndex + 2) {
                    vm.loadMore()
                }
            }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= Adaptive.RailBreakpoint
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                if (!useRail) CompactTopAppBar(
                    modifier = Modifier.tapToScrollToTop(listState, scrollToTopState),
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
            floatingActionButton = {
                ScrollToTopFab(listState = listState, state = scrollToTopState)
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (useRail) {
                    ToolRail(Modifier.tapToScrollToTop(listState, scrollToTopState)) {
                        ToolRailButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            label = "返回",
                            onClick = onBack,
                        )
                        ToolRailButton(
                            icon = Icons.Outlined.Search,
                            label = "搜索",
                            onClick = { onOpenSearch(state.forumName) },
                        )
                        if (settings.writesEnabled && account != null) {
                            ToolRailButton(
                                icon = Icons.Outlined.Edit,
                                label = "发帖",
                                onClick = { onOpenComposer(state.forum.id, state.forum.name) },
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    PullToRefreshBox(
                        isRefreshing = state.refreshing,
                        onRefresh = vm::refresh,
                        modifier = Modifier.fillMaxSize(),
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
                            state.error != null && state.threads.isEmpty() -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    ErrorState(state.error.orEmpty(), onRetry = vm::refresh)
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
                                        item(key = "header", span = StaggeredGridItemSpan.FullLine) {
                                            ForumHeader(
                                                state = state,
                                                canFollow = settings.interactionsEnabled,
                                                canSign = account != null && settings.interactionsEnabled,
                                                canPost = settings.writesEnabled,
                                                postRequiresLogin = account == null,
                                                onFollow = {
                                                    if (account == null) onLogin() else vm.toggleFollow()
                                                },
                                                onSign = vm::sign,
                                                onPost = {
                                                    if (account == null) {
                                                        onLogin()
                                                    } else {
                                                        onOpenComposer(state.forum.id, state.forum.name)
                                                    }
                                                },
                                            )
                                        }
                                        item(key = "categories", span = StaggeredGridItemSpan.FullLine) {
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
                                            item(key = "limited", span = StaggeredGridItemSpan.FullLine) {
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
                                        if (hasPinnedSection) {
                                            item(key = "pinned", span = StaggeredGridItemSpan.FullLine) {
                                                PinnedThreadsSection(
                                                    pinned = pinnedThreads,
                                                    expanded = pinnedExpanded,
                                                    onToggleExpanded = { pinnedExpanded = !pinnedExpanded },
                                                    onClick = { thread ->
                                                        onOpenThread(thread.id, thread.forumId ?: state.forum.id, null)
                                                    },
                                                    onCopyLink = { thread ->
                                                        clipboard.setText(AnnotatedString(threadLink(thread.id)))
                                                        scope.launch { snackbar.showSnackbar("链接已复制") }
                                                    },
                                                    onBlockForum = vm::blockForum,
                                                    onBlockUser = vm::blockUser,
                                                )
                                            }
                                        }
                                        if (feedThreads.isEmpty() && !hasPinnedSection) {
                                            item(span = StaggeredGridItemSpan.FullLine) {
                                                Text(
                                                    "这个吧暂时没有可显示的帖子",
                                                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                                                    textAlign = TextAlign.Center,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        itemsIndexed(feedThreads, key = { _, item -> item.id }) { _, thread ->
                                            ThreadCard(
                                                thread = thread,
                                                showAuthorLevel = true,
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
                                            item(span = StaggeredGridItemSpan.FullLine) {
                                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                                    LoadingDots()
                                                }
                                            }
                                        } else if (!state.hasMore && feedThreads.isNotEmpty()) {
                                            item(span = StaggeredGridItemSpan.FullLine) {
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
            }
        }
    }
}

@Composable
private fun ForumHeader(
    state: ForumUiState,
    canFollow: Boolean,
    canSign: Boolean,
    canPost: Boolean,
    postRequiresLogin: Boolean,
    onFollow: () -> Unit,
    onSign: () -> Unit,
    onPost: () -> Unit,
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${formatCount(state.forum.memberCount)} 关注",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        "${formatCount(state.forum.threadCount)} 帖子",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        state.forumLevel?.takeIf { it.userLevel > 0 }?.let { level ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "本吧等级",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LevelBadge(level.userLevel)
                if (level.levelName.isNotBlank()) {
                    Text(
                        level.levelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (canFollow || canSign || canPost) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canPost) {
                    Button(onClick = onPost) {
                        Text(if (postRequiresLogin) "登录后发帖" else "发帖")
                    }
                }
                if (canFollow) {
                    FilledTonalButton(onClick = onFollow, enabled = !state.followBusy) {
                        Text(
                            when {
                                state.followBusy -> "处理中"
                                state.forum.isFollowed -> "已关注"
                                else -> "关注"
                            },
                        )
                    }
                }
                if (canSign) {
                    Button(
                        onClick = onSign,
                        enabled = !state.signing && !state.isSignedToday,
                    ) {
                        Text(
                            when {
                                state.signing -> "签到中"
                                state.isSignedToday -> "今日已签到"
                                else -> "签到"
                            },
                        )
                    }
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
