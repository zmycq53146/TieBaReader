package com.tiebareader.app.feature.thread

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.tiebareader.app.core.design.component.CompactTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.component.Avatar
import com.tiebareader.app.core.design.component.ComposerTrigger
import com.tiebareader.app.core.design.component.ContentBlocks
import com.tiebareader.app.core.design.component.ErrorState
import com.tiebareader.app.core.design.component.FloorSeparator
import com.tiebareader.app.core.design.component.LevelBadge
import com.tiebareader.app.core.design.component.LoadingDots
import com.tiebareader.app.core.design.component.ReplyComposerSheet
import com.tiebareader.app.core.design.component.ReplyComposerTarget
import com.tiebareader.app.core.design.component.ToolRail
import com.tiebareader.app.core.design.component.ToolRailButton
import com.tiebareader.app.core.design.component.subpostReplyTarget
import com.tiebareader.app.core.design.contentPreviewText
import com.tiebareader.app.core.design.formatTime
import com.tiebareader.app.core.model.Post
import com.tiebareader.app.core.model.Subpost
import com.tiebareader.app.navigation.appViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubpostsScreen(
    threadId: Long,
    postId: ULong,
    forumId: Long,
    forumName: String,
    onBack: () -> Unit,
    onOpenMedia: () -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onLogin: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: SubpostsViewModel = appViewModel(key = "subposts-$threadId-$postId") {
        SubpostsViewModel(it, threadId, postId, forumId, forumName)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var composerVisible by remember { mutableStateOf(false) }
    var replySubpost by remember { mutableStateOf<Subpost?>(null) }
    var scrollToBottom by remember { mutableStateOf(false) }
    val openReply: (Subpost?) -> Unit = { target ->
        when {
            !settings.writesEnabled -> Unit
            account == null -> scope.launch {
                val result = snackbar.showSnackbar("登录后才能回复", actionLabel = "去登录")
                if (result == SnackbarResult.ActionPerformed) onLogin()
            }
            else -> {
                replySubpost = target
                composerVisible = true
            }
        }
    }

    LaunchedEffect(listState, state.page) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                val count = state.page?.subposts?.size ?: 0
                if (count > 0 && last >= count) vm.loadMore()
            }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }
    LaunchedEffect(state.page) {
        val loaded = state.page
        if (scrollToBottom && loaded != null) {
            if (loaded.subposts.isNotEmpty()) {
                listState.animateScrollToItem(loaded.subposts.size)
            }
            scrollToBottom = false
        }
    }

    val page = state.page
    if (composerVisible && page != null) {
        val composerTarget = replySubpost?.let { subpost ->
            subpostReplyTarget(
                parentFloor = page.parentPost.floor,
                author = subpost.author.resolvedName,
                quoteText = subpost.blocks.contentPreviewText(),
            )
        } ?: ReplyComposerTarget(
            title = "回复层主 @${page.parentPost.author.resolvedName}",
            hint = "将作为 ${page.parentPost.floor} 楼的楼中楼显示",
            quoteAuthor = page.parentPost.author.resolvedName,
            quoteText = page.parentPost.blocks.contentPreviewText().ifBlank { "该楼层暂无可见内容" },
            allowImages = false,
        )
        ReplyComposerSheet(
            target = composerTarget,
            placeholder = replySubpost?.let { "回复 @${it.author.resolvedName}…" } ?: "回复层主…",
            sending = state.replySending,
            progressText = null,
            onDismiss = { if (!state.replySending) composerVisible = false },
            onSend = { content, _ ->
                scope.launch {
                    vm.reply(content, replySubpost).onSuccess {
                        composerVisible = false
                        scrollToBottom = true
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
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                        }
                    },
                    title = { Text("楼中楼") },
                )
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
                        ) {
                            ComposerTrigger(
                                placeholder = if (account == null) "登录后回复层主" else "回复层主…",
                                onClick = { openReply(null) },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { openReply(null) }) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "回复层主")
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (useRail) {
                    ToolRail {
                        ToolRailButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            label = "返回",
                            onClick = onBack,
                        )
                        if (settings.writesEnabled) {
                            ToolRailButton(
                                icon = Icons.AutoMirrored.Outlined.Send,
                                label = "回复层主",
                                onClick = { openReply(null) },
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val page = state.page
                    when {
                        state.loading && page == null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                LoadingDots()
                            }
                        }
                        state.error != null && page == null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ErrorState(state.error.orEmpty(), onRetry = vm::retry)
                            }
                        }
                        page != null -> {
                            BoxWithConstraints(Modifier.fillMaxSize()) {
                                val mediaMaxHeight = minOf(
                                    Adaptive.DetailImageMaxHeight,
                                    (maxHeight * 0.62f).coerceAtLeast(220.dp),
                                )
                                val openMedia: (List<com.tiebareader.app.core.model.ImageContent>, Int) -> Unit =
                                    { images, index ->
                                        app.container.mediaViewer.open(images, index)
                                        onOpenMedia()
                                    }
                                val openLink: (String) -> Unit = { url -> uriHandler.openUri(url) }
                                val side = Adaptive.sidePadding(maxWidth, Adaptive.ThreadReadingMaxWidth)
                                SubpostList(
                                    subposts = page.subposts,
                                    listState = listState,
                                    loadingMore = state.loadingMore,
                                    writesEnabled = settings.writesEnabled,
                                    mediaMaxHeight = mediaMaxHeight,
                                    contentPadding = PaddingValues(
                                        start = side,
                                        end = side,
                                        top = 10.dp,
                                        bottom = 24.dp,
                                    ),
                                    onReply = openReply,
                                    onOpenMedia = openMedia,
                                    onOpenUser = onOpenUser,
                                    onOpenLink = openLink,
                                    modifier = Modifier.fillMaxSize(),
                                    parent = {
                                        ParentPostCard(
                                            post = page.parentPost,
                                            writesEnabled = settings.writesEnabled,
                                            mediaMaxHeight = mediaMaxHeight,
                                            onReply = { openReply(null) },
                                            onOpenMedia = openMedia,
                                            onOpenUser = onOpenUser,
                                            onOpenLink = openLink,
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
private fun SubpostList(
    subposts: List<Subpost>,
    listState: LazyListState,
    loadingMore: Boolean,
    writesEnabled: Boolean,
    mediaMaxHeight: Dp,
    contentPadding: PaddingValues,
    onReply: (Subpost?) -> Unit,
    onOpenMedia: (List<com.tiebareader.app.core.model.ImageContent>, Int) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    parent: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        parent?.let {
            item(key = "parent") {
                Column(Modifier.fillMaxWidth()) {
                    it()
                    Spacer(Modifier.height(10.dp))
                    FloorSeparator(strong = true)
                }
            }
        }
        itemsIndexed(subposts, key = { _, subpost -> subpost.id.toString() }) { index, subpost ->
            Column(Modifier.animateItem()) {
                if (index > 0) {
                    FloorSeparator()
                }
                SubpostCard(
                    subpost = subpost,
                    writesEnabled = writesEnabled,
                    mediaMaxHeight = mediaMaxHeight,
                    onReply = { onReply(subpost) },
                    onOpenMedia = onOpenMedia,
                    onOpenUser = onOpenUser,
                    onOpenLink = onOpenLink,
                )
            }
        }
        if (!loadingMore && subposts.isEmpty()) {
            item(key = "empty") {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("还没有楼中楼", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "来抢占第一条回复吧",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (writesEnabled) {
                        Spacer(Modifier.height(14.dp))
                        FilledTonalButton(onClick = { onReply(null) }) {
                            Text("回复层主")
                        }
                    }
                }
            }
        }
        if (loadingMore) {
            item(key = "loadingMore") {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    LoadingDots()
                }
            }
        }
    }
}

@Composable
private fun ParentPostCard(
    post: Post,
    writesEnabled: Boolean,
    mediaMaxHeight: Dp,
    onReply: () -> Unit,
    onOpenMedia: (List<com.tiebareader.app.core.model.ImageContent>, Int) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = writesEnabled, onClick = onReply),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.author, size = 30)
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        post.author.resolvedName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable { onOpenUser(post.author.id, post.author.resolvedName) },
                    )
                    if (post.author.level > 0) {
                        Spacer(Modifier.width(5.dp))
                        LevelBadge(post.author.level)
                    }
                }
                Text(
                    "${post.floor}楼",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Spacer(Modifier.padding(top = 8.dp))
            if (post.blocks.isEmpty()) {
                Text(
                    "此楼层暂无可见内容，可能已被系统折叠",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ContentBlocks(
                    blocks = post.blocks,
                    onImageClick = onOpenMedia,
                    onUserClick = { onOpenUser(it, "") },
                    onOpenLink = onOpenLink,
                    onVideoClick = onOpenLink,
                    mediaMaxHeight = mediaMaxHeight,
                )
            }
        }
    }
}

@Composable
private fun SubpostCard(
    subpost: Subpost,
    writesEnabled: Boolean,
    mediaMaxHeight: Dp,
    onReply: () -> Unit,
    onOpenMedia: (List<com.tiebareader.app.core.model.ImageContent>, Int) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = writesEnabled, onClick = onReply),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(subpost.author, size = 26)
                Spacer(Modifier.width(7.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        subpost.author.resolvedName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onOpenUser(subpost.author.id, subpost.author.resolvedName) },
                    )
                    if (subpost.author.level > 0) {
                        Spacer(Modifier.width(5.dp))
                        LevelBadge(subpost.author.level)
                    }
                }
                Text(
                    formatTime(subpost.createdAtEpochSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Spacer(Modifier.padding(top = 7.dp))
            if (subpost.blocks.isEmpty()) {
                Text(
                    "此楼中楼暂无可见内容",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ContentBlocks(
                    blocks = subpost.blocks,
                    onImageClick = onOpenMedia,
                    onUserClick = { onOpenUser(it, "") },
                    onOpenLink = onOpenLink,
                    onVideoClick = onOpenLink,
                    mediaMaxHeight = mediaMaxHeight,
                )
            }
        }
    }
}
