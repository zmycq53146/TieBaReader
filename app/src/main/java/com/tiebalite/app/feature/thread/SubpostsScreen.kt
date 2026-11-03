package com.tiebalite.app.feature.thread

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
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.data.AppSettings
import com.tiebalite.app.core.design.Adaptive
import com.tiebalite.app.core.design.component.Avatar
import com.tiebalite.app.core.design.component.ContentBlocks
import com.tiebalite.app.core.design.component.ErrorState
import com.tiebalite.app.core.design.component.FloorSeparator
import com.tiebalite.app.core.design.component.LoadingDots
import com.tiebalite.app.core.design.component.ToolRail
import com.tiebalite.app.core.design.component.ToolRailButton
import com.tiebalite.app.core.design.formatTime
import com.tiebalite.app.core.model.Post
import com.tiebalite.app.core.model.Subpost
import com.tiebalite.app.navigation.appViewModel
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
    var dialog by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }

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

    if (dialog) {
        AlertDialog(
            onDismissRequest = { if (!state.replySending) dialog = false },
            title = { Text("回复楼中楼") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    minLines = 4,
                    placeholder = { Text("说点什么…") },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = text.isNotBlank() && !state.replySending,
                    onClick = {
                        scope.launch {
                            vm.reply(text.trim()).onSuccess {
                                dialog = false
                                text = ""
                            }
                        }
                    },
                ) { Text(if (state.replySending) "发送中" else "发送") }
            },
            dismissButton = {
                TextButton(onClick = { dialog = false }, enabled = !state.replySending) { Text("取消") }
            },
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= Adaptive.RailBreakpoint
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                if (!useRail) TopAppBar(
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
                            OutlinedTextField(
                                value = "",
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                placeholder = { Text(if (account == null) "登录后参与回复" else "回复楼中楼…") },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = {
                                if (account == null) onLogin() else dialog = true
                            }) {
                                Icon(Icons.Outlined.Send, contentDescription = "回复")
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
                                icon = Icons.Outlined.Send,
                                label = "回复",
                                onClick = {
                                    if (account == null) onLogin() else dialog = true
                                },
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
                                val openMedia: (List<com.tiebalite.app.core.model.ImageContent>, Int) -> Unit =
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
                                    mediaMaxHeight = mediaMaxHeight,
                                    contentPadding = PaddingValues(
                                        start = side,
                                        end = side,
                                        top = 10.dp,
                                        bottom = 24.dp,
                                    ),
                                    onOpenMedia = openMedia,
                                    onOpenUser = onOpenUser,
                                    onOpenLink = openLink,
                                    modifier = Modifier.fillMaxSize(),
                                    parent = {
                                        ParentPostCard(
                                            post = page.parentPost,
                                            mediaMaxHeight = mediaMaxHeight,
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
    mediaMaxHeight: Dp,
    contentPadding: PaddingValues,
    onOpenMedia: (List<com.tiebalite.app.core.model.ImageContent>, Int) -> Unit,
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
                    mediaMaxHeight = mediaMaxHeight,
                    onOpenMedia = onOpenMedia,
                    onOpenUser = onOpenUser,
                    onOpenLink = onOpenLink,
                )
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
    mediaMaxHeight: Dp,
    onOpenMedia: (List<com.tiebalite.app.core.model.ImageContent>, Int) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.author, size = 30)
                Spacer(Modifier.width(8.dp))
                Text(
                    post.author.resolvedName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.clickable { onOpenUser(post.author.id, post.author.resolvedName) },
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${post.floor}楼",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Spacer(Modifier.padding(top = 8.dp))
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

@Composable
private fun SubpostCard(
    subpost: Subpost,
    mediaMaxHeight: Dp,
    onOpenMedia: (List<com.tiebalite.app.core.model.ImageContent>, Int) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(subpost.author, size = 26)
                Spacer(Modifier.width(7.dp))
                Text(
                    subpost.author.resolvedName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onOpenUser(subpost.author.id, subpost.author.resolvedName) },
                )
                Spacer(Modifier.weight(1f))
                Text(
                    formatTime(subpost.createdAtEpochSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Spacer(Modifier.padding(top = 7.dp))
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
