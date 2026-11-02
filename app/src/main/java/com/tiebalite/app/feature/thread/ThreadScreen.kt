package com.tiebalite.app.feature.thread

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.data.AppSettings
import com.tiebalite.app.core.design.Adaptive
import com.tiebalite.app.core.design.component.Avatar
import com.tiebalite.app.core.design.component.ContentBlocks
import com.tiebalite.app.core.design.component.ErrorState
import com.tiebalite.app.core.design.component.LoadingDots
import com.tiebalite.app.core.design.component.ScrollToTopFab
import com.tiebalite.app.core.design.component.ShimmerBox
import com.tiebalite.app.core.design.component.rememberScrollToTopState
import com.tiebalite.app.core.design.component.tapToScrollToTop
import com.tiebalite.app.core.design.formatCount
import com.tiebalite.app.core.design.formatTime
import com.tiebalite.app.core.design.threadLink
import com.tiebalite.app.core.model.ImageContent
import com.tiebalite.app.core.model.Post
import com.tiebalite.app.core.model.ThreadPage
import com.tiebalite.app.core.model.ThreadReplySort
import com.tiebalite.app.navigation.appViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(
    threadId: Long,
    forumId: Long?,
    initialPostId: ULong?,
    onBack: () -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenSubposts: (Long, ULong, Long, String) -> Unit,
    onOpenMedia: () -> Unit,
    onLogin: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: ThreadViewModel = appViewModel(key = "thread-$threadId") {
        ThreadViewModel(it, threadId, forumId, initialPostId)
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
    var replyTarget by remember { mutableStateOf<Post?>(null) }
    var replyDialogVisible by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }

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

    if (replyDialogVisible) {
        AlertDialog(
            onDismissRequest = { if (!state.replySending) replyDialogVisible = false },
            title = { Text(replyTarget?.let { "${it.floor}楼" } ?: "回复帖子") },
            text = {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    minLines = 4,
                    placeholder = { Text("说点什么…") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = replyText.isNotBlank() && !state.replySending,
                    onClick = {
                        scope.launch {
                            vm.submitReply(replyText.trim(), replyTarget?.id).onSuccess {
                                replyDialogVisible = false
                                replyText = ""
                            }
                        }
                    },
                ) {
                    Text(if (state.replySending) "发送中" else "发送")
                }
            },
            dismissButton = {
                TextButton(onClick = { replyDialogVisible = false }, enabled = !state.replySending) {
                    Text("取消")
                }
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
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
            ScrollToTopFab(listState = listState, state = scrollToTopState)
        },
        bottomBar = {
            if (settings.writesEnabled) {
                Surface(tonalElevation = 3.dp) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val side = Adaptive.sidePadding(maxWidth, Adaptive.ReadingMaxWidth)
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = side, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = "",
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                placeholder = { Text(if (account == null) "登录后参与回复" else "参与回复…") },
                                modifier = Modifier.weight(1f).clickable {
                                    if (account == null) onLogin() else {
                                        replyTarget = null
                                        replyDialogVisible = true
                                    }
                                },
                            )
                            IconButton(
                                onClick = {
                                    if (account == null) onLogin() else {
                                        replyTarget = null
                                        replyDialogVisible = true
                                    }
                                },
                            ) {
                                Icon(Icons.Outlined.Send, contentDescription = "回复")
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        val page = state.page
        when {
            state.showSkeleton -> {
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                    val side = Adaptive.sidePadding(maxWidth, Adaptive.ReadingMaxWidth)
                    ThreadSkeleton(Modifier.fillMaxSize().padding(horizontal = side))
                }
            }
            state.error != null && page == null -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    ErrorState(state.error.orEmpty(), onRetry = vm::refresh)
                }
            }
            page == null -> Unit
            else -> {
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                    val side = Adaptive.sidePadding(maxWidth, Adaptive.ReadingMaxWidth)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = side, end = side, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.refreshing || state.loading) {
                            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                        }
                        item(key = "header") {
                            ThreadHeader(
                                page = page,
                                onOpenForum = { onOpenForum(page.forum.name) },
                            )
                        }
                        item(key = "controls") {
                            ThreadControls(
                                sort = state.sort,
                                onlyThreadAuthor = state.onlyThreadAuthor,
                                onSort = vm::setSort,
                                onOnlyAuthor = vm::setOnlyThreadAuthor,
                            )
                        }
                        val main = page.mainPost
                        val posts = if (main != null) {
                            listOf(main) + page.posts.filter { it.id != main.id }
                        } else {
                            page.posts
                        }
                        itemsIndexed(posts, key = { _, post -> post.id.toString() }) { _, post ->
                            FloorCard(
                                post = post,
                                isOp = post.author.id == page.thread.author.id,
                                interactionsEnabled = settings.interactionsEnabled && account != null,
                                writesEnabled = settings.writesEnabled,
                                liking = state.likingPostId == post.id,
                                onLike = { vm.toggleLike(post) },
                                onReply = {
                                    if (account == null) onLogin() else {
                                        replyTarget = post
                                        replyDialogVisible = true
                                    }
                                },
                                onOpenUser = { onOpenUser(post.author.id, post.author.resolvedName) },
                                onOpenSubposts = {
                                    onOpenSubposts(threadId, post.id, page.forum.id, page.forum.name)
                                },
                                onOpenMedia = { images, index ->
                                    app.container.mediaViewer.open(images, index)
                                    onOpenMedia()
                                },
                                onBlockUser = { vm.blockUser(post.author.id) },
                                onOpenLink = { url -> uriHandler.openUri(url) },
                                onCopyPostLink = {
                                    clipboard.setText(AnnotatedString(threadLink(threadId)))
                                    scope.launch { snackbar.showSnackbar("链接已复制") }
                                },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        if (state.loadingMore) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    LoadingDots()
                                }
                            }
                        } else if (!state.hasMore && posts.isNotEmpty()) {
                            item {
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
                Text(page.thread.author.resolvedName, style = MaterialTheme.typography.titleMedium)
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

@Composable
private fun ThreadControls(
    sort: ThreadReplySort,
    onlyThreadAuthor: Boolean,
    onSort: (ThreadReplySort) -> Unit,
    onOnlyAuthor: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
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
private fun FloorCard(
    post: Post,
    isOp: Boolean,
    interactionsEnabled: Boolean,
    writesEnabled: Boolean,
    liking: Boolean,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onOpenUser: () -> Unit,
    onOpenSubposts: () -> Unit,
    onOpenMedia: (List<ImageContent>, Int) -> Unit,
    onBlockUser: () -> Unit,
    onOpenLink: (String) -> Unit,
    onCopyPostLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(0.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.author, size = 30)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            post.author.resolvedName,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.clickable(onClick = onOpenUser),
                        )
                        if (isOp) {
                            Spacer(Modifier.width(6.dp))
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${post.floor}楼",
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
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = "更多",
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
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

            Spacer(Modifier.height(10.dp))
            if (post.blocks.isEmpty()) {
                Text(
                    "（该楼层没有可显示的内容）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
            } else {
                ContentBlocks(
                    blocks = post.blocks,
                    onImageClick = onOpenMedia,
                    onUserClick = { },
                    onOpenLink = onOpenLink,
                    onVideoClick = onOpenLink,
                )
            }

            if (post.previewSubposts.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .clickable(onClick = onOpenSubposts)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    post.previewSubposts.take(3).forEach { subpost ->
                        Row {
                            Text(
                                "${subpost.author.resolvedName}：",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                            Text(
                                subpost.blocks.joinToString("") {
                                    when (it) {
                                        is com.tiebalite.app.core.model.ContentBlock.Text -> it.text
                                        is com.tiebalite.app.core.model.ContentBlock.Emoticon -> it.code
                                        is com.tiebalite.app.core.model.ContentBlock.Image -> "[图片]"
                                        else -> ""
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (post.likeCount > 0 || interactionsEnabled) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = interactionsEnabled && !liking, onClick = onLike)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (post.isLiked) Icons.Outlined.ThumbUp else Icons.Outlined.ThumbUpOffAlt,
                            contentDescription = "点赞",
                            modifier = Modifier.size(16.dp),
                            tint = if (post.isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        )
                        if (post.likeCount > 0) {
                            Text(
                                formatCount(post.likeCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = post.subpostCount > 0 || writesEnabled) {
                            if (post.subpostCount > 0) onOpenSubposts() else onReply()
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Outlined.ChatBubbleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.outline,
                    )
                    Text(
                        when {
                            post.subpostCount > 0 -> "${post.subpostCount} 条楼中楼"
                            writesEnabled -> "回复"
                            else -> "暂无回复"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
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
