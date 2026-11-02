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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.data.AppSettings
import com.tiebalite.app.core.design.Adaptive
import com.tiebalite.app.core.design.component.Avatar
import com.tiebalite.app.core.design.component.ContentBlocks
import com.tiebalite.app.core.design.component.ErrorState
import com.tiebalite.app.core.design.component.LoadingDots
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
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
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val side = Adaptive.sidePadding(maxWidth, Adaptive.ReadingMaxWidth)
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = side, vertical = 8.dp),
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
            }
        },
    ) { padding ->
        val page = state.page
        when {
            state.loading && page == null -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    LoadingDots()
                }
            }
            state.error != null && page == null -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    ErrorState(state.error.orEmpty(), onRetry = vm::retry)
                }
            }
            page != null -> {
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                    val side = Adaptive.sidePadding(maxWidth, Adaptive.ReadingMaxWidth)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = side, end = side, top = 10.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(key = "parent") {
                            ParentPostCard(
                                post = page.parentPost,
                                onOpenMedia = { images, index ->
                                    app.container.mediaViewer.open(images, index)
                                    onOpenMedia()
                                },
                                onOpenUser = onOpenUser,
                                onOpenLink = { url -> uriHandler.openUri(url) },
                            )
                        }
                        items(page.subposts, key = { it.id.toString() }) { subpost ->
                            SubpostCard(
                                subpost = subpost,
                                onOpenMedia = { images, index ->
                                    app.container.mediaViewer.open(images, index)
                                    onOpenMedia()
                                },
                                onOpenUser = onOpenUser,
                                onOpenLink = { url -> uriHandler.openUri(url) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        if (state.loadingMore) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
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

@Composable
private fun ParentPostCard(
    post: Post,
    onOpenMedia: (List<com.tiebalite.app.core.model.ImageContent>, Int) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    Card(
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
            )
        }
    }
}

@Composable
private fun SubpostCard(
    subpost: Subpost,
    onOpenMedia: (List<com.tiebalite.app.core.model.ImageContent>, Int) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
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
            )
        }
    }
}
