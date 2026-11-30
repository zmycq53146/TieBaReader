package com.tiebareader.app.feature.thread

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.tiebareader.app.core.design.component.CompactTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.component.Avatar
import com.tiebareader.app.core.design.component.ComposerTrigger
import com.tiebareader.app.core.design.component.ContentBlocks
import com.tiebareader.app.core.design.component.EmoticonImage
import com.tiebareader.app.core.design.component.ErrorState
import com.tiebareader.app.core.design.component.FloorSeparator
import com.tiebareader.app.core.design.component.LevelBadge
import com.tiebareader.app.core.design.component.LoadingDots
import com.tiebareader.app.core.design.component.ReplyComposerSheet
import com.tiebareader.app.core.design.component.RestorePositionPill
import com.tiebareader.app.core.design.component.ScrollToTopFab
import com.tiebareader.app.core.design.component.ShimmerBox
import com.tiebareader.app.core.design.component.ToolRail
import com.tiebareader.app.core.design.component.ToolRailButton
import com.tiebareader.app.core.design.component.floorReplyTarget
import com.tiebareader.app.core.design.component.newFloorTarget
import com.tiebareader.app.core.design.component.rememberScrollToTopState
import com.tiebareader.app.core.design.component.tapToScrollToTop
import com.tiebareader.app.core.design.contentPreviewText
import com.tiebareader.app.core.design.formatCount
import com.tiebareader.app.core.design.formatTime
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.design.theme.LocalHapticsEnabled
import com.tiebareader.app.core.design.threadLink
import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.model.Post
import com.tiebareader.app.core.model.ThreadPage
import com.tiebareader.app.core.model.TiebaEmoticon
import com.tiebareader.app.core.model.ThreadReplySort
import com.tiebareader.app.navigation.appViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(
    threadId: Long,
    forumId: Long?,
    initialPostId: ULong?,
    initialPage: Int?,
    initialFloor: Int?,
    onBack: () -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenSubposts: (Long, ULong, Long, String) -> Unit,
    onOpenMedia: () -> Unit,
    onLogin: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: ThreadViewModel = appViewModel(key = "thread-$threadId") {
        ThreadViewModel(it, threadId, forumId, initialPostId, initialPage, initialFloor)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val isFavorite by vm.isFavorite.collectAsStateWithLifecycle(initialValue = false)
    val listState = rememberLazyListState()
    val scrollToTopState = rememberScrollToTopState()
    val snackbar = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }
    var shareRequest by remember { mutableStateOf<ThreadShareRequest?>(null) }
    var replyPost by remember { mutableStateOf<Post?>(null) }
    var replySheetVisible by remember { mutableStateOf(false) }
    val openReply: (Post?) -> Unit = { post ->
        when {
            !settings.writesEnabled -> Unit
            account == null -> scope.launch {
                val result = snackbar.showSnackbar("登录后才能回复", actionLabel = "去登录")
                if (result == SnackbarResult.ActionPerformed) onLogin()
            }
            else -> {
                replyPost = post
                replySheetVisible = true
            }
        }
    }
    val openShareThread: () -> Unit = {
        menuExpanded = false
        if (state.page == null) {
            scope.launch { snackbar.showSnackbar("帖子还在加载") }
        } else {
            shareRequest = ThreadShareRequest.Thread
        }
    }

    val sharePage = state.page
    if (shareRequest != null && sharePage != null) {
        ThreadShareSheet(
            request = shareRequest!!,
            page = sharePage,
            sort = state.sort,
            onlyThreadAuthor = state.onlyThreadAuthor,
            onDismiss = { shareRequest = null },
        )
    }

    LaunchedEffect(listState, state.page) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                val count = state.page?.posts?.size ?: 0
                if (count > 0 && last >= count) vm.loadMore()
            }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    val savedPosition = state.savedPosition
    var restorePromptVisible by remember(threadId) { mutableStateOf(false) }
    var restoreEvaluated by remember(threadId) { mutableStateOf(false) }
    LaunchedEffect(savedPosition, state.page) {
        if (restoreEvaluated || savedPosition == null || state.page == null) return@LaunchedEffect
        if (initialPostId != null || (initialFloor ?: 0) > 1) {
            restoreEvaluated = true
            return@LaunchedEffect
        }
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        val visibleKeys = listState.layoutInfo.visibleItemsInfo.map { it.key }
        restorePromptVisible = savedPosition.postId.toString() !in visibleKeys
        restoreEvaluated = true
    }
    LaunchedEffect(state.pendingRestore, state.page, state.loading, state.refreshing) {
        val target = state.pendingRestore ?: return@LaunchedEffect
        if (state.loading || state.refreshing) return@LaunchedEffect
        val page = state.page ?: return@LaunchedEffect
        val posts = threadListPosts(page)
        var index = posts.indexOfFirst { it.id == target.postId }
        if (index < 0 && target.floor > 0 && state.error == null && posts.isNotEmpty()) {
            index = posts.indices.minByOrNull { abs(posts[it].floor - target.floor) } ?: -1
        }
        when {
            index >= 0 -> {
                // 前导项：header + controls（加载完成时进度条项已移除）
                listState.scrollToItem(2 + index)
                vm.consumeRestoreTarget()
            }
            target.floor > 0 -> vm.restoreFailed()
            else -> vm.consumeRestoreTarget()
        }
    }
    LaunchedEffect(listState, state.page) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .mapNotNull { it.key as? String }
                .firstOrNull { it.toULongOrNull() != null }
        }.distinctUntilChanged()
            .collect { key ->
                val postId = key?.toULongOrNull() ?: return@collect
                val posts = state.page?.let { threadListPosts(it) } ?: return@collect
                val index = posts.indexOfFirst { it.id == postId }
                if (index >= SAVE_POSITION_MIN_POST_INDEX) {
                    vm.noteReadingPosition(postId, posts[index].floor)
                }
            }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                vm.flushReadingPosition()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.flushReadingPosition()
        }
    }

    if (replySheetVisible) {
        val target = replyPost
        val composerTarget = target?.let { post ->
            floorReplyTarget(
                floor = post.floor,
                author = post.author.resolvedName,
                quoteText = post.blocks.contentPreviewText(),
            )
        } ?: newFloorTarget()
        ReplyComposerSheet(
            target = composerTarget,
            placeholder = target?.let { "回复 @${it.author.resolvedName}…" } ?: "发一层楼…",
            sending = state.replySending,
            progressText = state.replyProgress,
            onDismiss = { if (!state.replySending) replySheetVisible = false },
            onSend = { text, imageUris ->
                scope.launch {
                    vm.submitReply(
                        content = text,
                        postId = target?.id,
                        replyUid = target?.author?.id,
                        imageUris = imageUris,
                    ).onSuccess {
                        replySheetVisible = false
                    }
                }
            },
        )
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
                            state.page?.thread?.title?.takeIf { it.isNotBlank() } ?: "帖子详情",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    actions = {
                        IconButton(onClick = vm::toggleFavorite) {
                            Icon(
                                if (isFavorite) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "收藏",
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "更多")
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("生成分享图") },
                                    onClick = openShareThread,
                                )
                                DropdownMenuItem(
                                    text = { Text("复制帖子链接") },
                                    onClick = {
                                        menuExpanded = false
                                        clipboard.setText(AnnotatedString(threadLink(threadId)))
                                        scope.launch { snackbar.showSnackbar("链接已复制") }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("在浏览器中打开") },
                                    onClick = {
                                        menuExpanded = false
                                        uriHandler.openUri(threadLink(threadId))
                                    },
                                )
                            }
                        }
                    },
                )
            },
            floatingActionButton = {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RestorePositionPill(
                        label = savedPosition?.let { "回到上次位置 · ${it.floor}楼" } ?: "回到上次位置",
                        visible = restorePromptVisible && savedPosition != null,
                        listState = listState,
                        onClick = {
                            restorePromptVisible = false
                            vm.restoreReadingPosition()
                        },
                    )
                    ScrollToTopFab(listState = listState, state = scrollToTopState)
                }
            },
            bottomBar = {
                if (settings.writesEnabled) {
                    Surface(tonalElevation = 3.dp) {
                        val startOffset = if (useRail) Adaptive.ToolRailWidth + 1.dp else 0.dp
                        val contentWidth = maxWidth - startOffset
                        val side = Adaptive.sidePadding(contentWidth, Adaptive.ThreadReadingMaxWidth)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = startOffset + side,
                                    end = side,
                                    top = 8.dp,
                                    bottom = 8.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ComposerTrigger(
                                placeholder = if (account == null) "登录后发一层楼" else "发一层楼…",
                                onClick = { openReply(null) },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { openReply(null) }) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "发一层楼")
                            }
                        }
                    }
                }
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
                            icon = if (isFavorite) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            label = "收藏",
                            active = isFavorite,
                            onClick = vm::toggleFavorite,
                        )
                        Box {
                            ToolRailButton(
                                icon = Icons.Outlined.MoreVert,
                                label = "更多",
                                onClick = { menuExpanded = true },
                            )
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("生成分享图") },
                                    onClick = openShareThread,
                                )
                                DropdownMenuItem(
                                    text = { Text("复制帖子链接") },
                                    onClick = {
                                        menuExpanded = false
                                        clipboard.setText(AnnotatedString(threadLink(threadId)))
                                        scope.launch { snackbar.showSnackbar("链接已复制") }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("在浏览器中打开") },
                                    onClick = {
                                        menuExpanded = false
                                        uriHandler.openUri(threadLink(threadId))
                                    },
                                )
                            }
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val page = state.page
                    when {
                        state.showSkeleton -> {
                            BoxWithConstraints(Modifier.fillMaxSize()) {
                                val side = Adaptive.sidePadding(maxWidth, Adaptive.ThreadReadingMaxWidth)
                                ThreadSkeleton(Modifier.fillMaxSize().padding(horizontal = side))
                            }
                        }
                        state.error != null && page == null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ErrorState(state.error.orEmpty(), onRetry = vm::refresh)
                            }
                        }
                        page == null -> Unit
                        else -> {
                            BoxWithConstraints(Modifier.fillMaxSize()) {
                                val mediaMaxHeight = minOf(
                                    Adaptive.DetailImageMaxHeight,
                                    (maxHeight * 0.62f).coerceAtLeast(220.dp),
                                )
                                val posts = threadListPosts(page)
                                val interactionsEnabled = settings.interactionsEnabled && account != null
                                val onLikePost: (Post) -> Unit = { vm.toggleLike(it) }
                                val onReplyPost: (Post) -> Unit = { post -> openReply(post) }
                                val onOpenUserPost: (Post) -> Unit = {
                                    onOpenUser(it.author.id, it.author.resolvedName)
                                }
                                val onOpenSubpostsPost: (Post) -> Unit = {
                                    onOpenSubposts(threadId, it.id, page.forum.id, page.forum.name)
                                }
                                val onOpenMediaPost: (Post, List<ImageContent>, Int) -> Unit = { _, images, index ->
                                    app.container.mediaViewer.open(images, index)
                                    onOpenMedia()
                                }
                                val onBlockUserPost: (Post) -> Unit = { vm.blockUser(it.author.id) }
                                val onOpenLinkUrl: (String) -> Unit = { uriHandler.openUri(it) }
                                val onCopyLink: () -> Unit = {
                                    clipboard.setText(AnnotatedString(threadLink(threadId)))
                                    scope.launch { snackbar.showSnackbar("链接已复制") }
                                }
                                val onShareFloor: (Post) -> Unit = { post ->
                                    shareRequest = ThreadShareRequest.Floor(post.floor)
                                }

                                ThreadFloorList(
                                    posts = posts,
                                    listState = listState,
                                    opAuthorId = page.thread.author.id,
                                    interactionsEnabled = interactionsEnabled,
                                    writesEnabled = settings.writesEnabled,
                                    likingPostId = state.likingPostId,
                                    loadingMore = state.loadingMore,
                                    hasMore = state.hasMore,
                                    showProgress = state.refreshing || state.loading,
                                    mediaMaxHeight = mediaMaxHeight,
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    onLike = onLikePost,
                                    onReply = onReplyPost,
                                    onOpenUser = onOpenUserPost,
                                    onOpenSubposts = onOpenSubpostsPost,
                                    onOpenMedia = onOpenMediaPost,
                                    onBlockUser = onBlockUserPost,
                                    onOpenLink = onOpenLinkUrl,
                                    onCopyPostLink = onCopyLink,
                                    onShareImage = onShareFloor,
                                    modifier = Modifier.fillMaxSize(),
                                    header = {
                                        ThreadHeader(
                                            page = page,
                                            onOpenForum = { onOpenForum(page.forum.name) },
                                        )
                                    },
                                    controls = {
                                        ThreadControls(
                                            sort = state.sort,
                                            onlyThreadAuthor = state.onlyThreadAuthor,
                                            onSort = vm::setSort,
                                            onOnlyAuthor = vm::setOnlyThreadAuthor,
                                        )
                                    },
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
private fun ThreadHeader(page: ThreadPage, onOpenForum: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            page.thread.title.ifBlank { "无标题" },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(page.thread.author, size = 32)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        page.thread.author.resolvedName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (page.thread.author.level > 0) {
                        Spacer(Modifier.width(5.dp))
                        LevelBadge(page.thread.author.level)
                    }
                }
                Text(
                    formatTime(page.thread.createdAtEpochSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                page.forum.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onOpenForum)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "${formatCount(page.thread.replyCount)} 回复",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${formatCount(page.thread.viewCount)} 浏览",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (page.thread.likeCount > 0) {
                Text(
                    "${formatCount(page.thread.likeCount)} 赞",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThreadControls(
    sort: ThreadReplySort,
    onlyThreadAuthor: Boolean,
    onSort: (ThreadReplySort) -> Unit,
    onOnlyAuthor: (Boolean) -> Unit,
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ThreadReplySort.entries.forEach { item ->
            AssistChip(
                onClick = { onSort(item) },
                label = { Text(item.label) },
                leadingIcon = {
                    if (sort == item) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    }
                },
            )
        }
        AssistChip(
            onClick = { onOnlyAuthor(!onlyThreadAuthor) },
            label = { Text("只看楼主") },
            leadingIcon = {
                if (onlyThreadAuthor) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
            },
        )
    }
}

@Composable
private fun ThreadFloorList(
    posts: List<Post>,
    listState: LazyListState,
    opAuthorId: Long,
    interactionsEnabled: Boolean,
    writesEnabled: Boolean,
    likingPostId: ULong?,
    loadingMore: Boolean,
    hasMore: Boolean,
    showProgress: Boolean,
    mediaMaxHeight: Dp,
    contentPadding: PaddingValues,
    onLike: (Post) -> Unit,
    onReply: (Post) -> Unit,
    onOpenUser: (Post) -> Unit,
    onOpenSubposts: (Post) -> Unit,
    onOpenMedia: (Post, List<ImageContent>, Int) -> Unit,
    onBlockUser: (Post) -> Unit,
    onOpenLink: (String) -> Unit,
    onCopyPostLink: () -> Unit,
    onShareImage: (Post) -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    controls: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        if (showProgress) {
            item(key = "progress") {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        header?.let {
            item(key = "header") {
                Column(Modifier.fillMaxWidth()) {
                    it()
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        controls?.let {
            item(key = "controls") {
                Column(Modifier.fillMaxWidth()) {
                    it()
                    Spacer(Modifier.height(10.dp))
                    FloorSeparator(strong = true)
                }
            }
        }
        itemsIndexed(posts, key = { _, post -> post.id.toString() }) { index, post ->
            Column(Modifier.animateItem()) {
                if (index > 0) {
                    FloorSeparator()
                }
                FloorCard(
                    post = post,
                    isFirst = index == 0,
                    isOp = post.author.id == opAuthorId,
                    interactionsEnabled = interactionsEnabled,
                    writesEnabled = writesEnabled,
                    liking = likingPostId == post.id,
                    mediaMaxHeight = mediaMaxHeight,
                    onLike = { onLike(post) },
                    onReply = { onReply(post) },
                    onOpenUser = { onOpenUser(post) },
                    onOpenSubposts = { onOpenSubposts(post) },
                    onOpenMedia = { images, imageIndex ->
                        onOpenMedia(post, images, imageIndex)
                    },
                    onBlockUser = { onBlockUser(post) },
                    onOpenLink = onOpenLink,
                    onCopyPostLink = onCopyPostLink,
                    onShareImage = { onShareImage(post) },
                )
            }
        }
        if (loadingMore) {
            item(key = "loadingMore") {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    LoadingDots()
                }
            }
        } else if (!hasMore && posts.isNotEmpty()) {
            item(key = "footer") {
                Text(
                    "没有更多楼层了",
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloorCard(
    post: Post,
    isFirst: Boolean,
    isOp: Boolean,
    interactionsEnabled: Boolean,
    writesEnabled: Boolean,
    liking: Boolean,
    mediaMaxHeight: Dp,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onOpenUser: () -> Unit,
    onOpenSubposts: () -> Unit,
    onOpenMedia: (List<ImageContent>, Int) -> Unit,
    onBlockUser: () -> Unit,
    onOpenLink: (String) -> Unit,
    onCopyPostLink: () -> Unit,
    onShareImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val currentOnReply by rememberUpdatedState(onReply)
    val currentWritesEnabled by rememberUpdatedState(writesEnabled)
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val animationLevel = LocalAnimationLevel.current
    val accent = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    val openMenu = {
        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        menuExpanded = true
    }
    val pressedHighlight = animateColorAsState(
        targetValue = if (pressed && animationLevel > 0) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
        } else {
            Color.Transparent
        },
        animationSpec = if (animationLevel == 0) snap() else tween(durationMillis = 140),
        label = "floorPressHighlight",
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Box {
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind { drawRect(pressedHighlight.value) }
                    .pointerInput(hapticsEnabled) {
                        detectTapGestures(
                            onPress = {
                                pressed = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    pressed = false
                                }
                            },
                            onTap = {
                                if (currentWritesEnabled) currentOnReply()
                            },
                            onLongPress = { openMenu() },
                        )
                    },
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (isFirst) {
                            Modifier.drawBehind {
                                drawRect(color = accent, size = Size(3.dp.toPx(), 44.dp.toPx()))
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.author, size = 26)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            post.author.resolvedName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .combinedClickable(
                                    onClick = onOpenUser,
                                    onLongClick = openMenu,
                                ),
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
                        Text(
                            "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        Text(
                            formatTime(post.createdAtEpochSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        post.ipLocation?.let {
                            Text(
                                "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Box {
                    if (post.likeCount > 0 || interactionsEnabled) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (post.isLiked) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                    else Color.Transparent
                                )
                                .combinedClickable(
                                    enabled = interactionsEnabled && !liking,
                                    onClick = onLike,
                                    onLongClick = openMenu,
                                )
                                .padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                if (post.isLiked) Icons.Outlined.ThumbUp else Icons.Outlined.ThumbUpOffAlt,
                                contentDescription = "点赞",
                                modifier = Modifier.size(15.dp),
                                tint = if (post.isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            )
                            if (post.likeCount > 0) {
                                Text(
                                    formatCount(post.likeCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (post.isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        if (writesEnabled) {
                            DropdownMenuItem(
                                text = { Text("回复") },
                                onClick = {
                                    menuExpanded = false
                                    onReply()
                                },
                            )
                        }
                        if (post.subpostCount > 0) {
                            DropdownMenuItem(
                                text = { Text("查看楼中楼") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenSubposts()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("生成分享图") },
                            onClick = {
                                menuExpanded = false
                                onShareImage()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("复制帖子链接") },
                            onClick = {
                                menuExpanded = false
                                onCopyPostLink()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("屏蔽此用户") },
                            onClick = {
                                menuExpanded = false
                                onBlockUser()
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            if (post.blocks.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .clickable(enabled = writesEnabled, onClick = onReply)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                ) {
                    Text(
                        "此楼层暂无可见内容，可能已被系统折叠",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (writesEnabled) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "轻触此楼层回复",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            } else {
                ContentBlocks(
                    blocks = post.blocks,
                    onImageClick = onOpenMedia,
                    onUserClick = { },
                    onOpenLink = onOpenLink,
                    onVideoClick = onOpenLink,
                    mediaMaxHeight = mediaMaxHeight,
                )
            }

            if (post.previewSubposts.isNotEmpty() || post.subpostCount > 0) {
                Spacer(Modifier.height(7.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .combinedClickable(onClick = onOpenSubposts, onLongClick = openMenu)
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    post.previewSubposts.take(3).forEach { subpost ->
                        Row {
                            Text(
                                "${subpost.author.resolvedName}：",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                            SubpostPreviewText(
                                blocks = subpost.blocks,
                                modifier = Modifier.weight(1f),
                            )
                        }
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
}

@Composable
private fun SubpostPreviewText(
    blocks: List<ContentBlock>,
    modifier: Modifier = Modifier,
) {
    val inlineContent = mutableMapOf<String, InlineTextContent>()
    val annotated = buildAnnotatedString {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is ContentBlock.Text -> append(block.text)
                is ContentBlock.Link -> append(block.text)
                is ContentBlock.Mention -> append("@${block.name}")
                is ContentBlock.Image -> append("[图片]")
                is ContentBlock.Voice -> append("[语音]")
                is ContentBlock.Video -> append("[视频]")
                is ContentBlock.Emoticon -> {
                    val key = "subpost_emoticon_$index"
                    appendInlineContent(key, TiebaEmoticon.label(block))
                    inlineContent[key] = InlineTextContent(
                        Placeholder(
                            width = 16.sp,
                            height = 16.sp,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                        ),
                    ) {
                        EmoticonImage(block, size = 16.dp)
                    }
                }
            }
        }
    }
    if (annotated.text.isEmpty()) return
    Text(
        text = annotated,
        inlineContent = inlineContent,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

private const val SAVE_POSITION_MIN_POST_INDEX = 2

private fun threadListPosts(page: ThreadPage): List<Post> {
    val main = page.mainPost ?: return page.posts
    return listOf(main) + page.posts.filter { it.id != main.id }
}

@Composable
private fun ThreadSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ShimmerBox(Modifier.fillMaxWidth().height(24.dp))
        ShimmerBox(Modifier.fillMaxWidth(0.66f).height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(Modifier.size(32.dp), corner = 16)
            Spacer(Modifier.width(8.dp))
            ShimmerBox(Modifier.size(90.dp, 14.dp))
        }
        repeat(3) {
            ShimmerBox(Modifier.fillMaxWidth().height(90.dp), corner = 12)
        }
    }
}
