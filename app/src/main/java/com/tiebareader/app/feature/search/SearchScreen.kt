package com.tiebareader.app.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.tiebareader.app.core.design.component.CompactTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.component.Avatar
import com.tiebareader.app.core.design.component.ErrorState
import com.tiebareader.app.core.design.component.LoadingDots
import com.tiebareader.app.core.design.component.ThreadCard
import com.tiebareader.app.core.design.displayForumName
import com.tiebareader.app.core.design.formatCount
import com.tiebareader.app.core.model.SearchForumResult
import com.tiebareader.app.core.model.SearchUserResult
import com.tiebareader.app.core.model.UserSummary
import com.tiebareader.app.navigation.appViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    initialForum: String?,
    onBack: () -> Unit,
    onOpenThread: (Long, Long?) -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenMedia: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: SearchViewModel = appViewModel(key = "search-${initialForum.orEmpty()}") {
        SearchViewModel(it, initialForum)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyStaggeredGridState()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val history by app.container.searchHistory.history.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    fun submitSearch() {
        vm.submit()
        if (state.query.isNotBlank()) {
            app.container.searchHistory.add(state.query)
        }
        keyboard?.hide()
    }

    Scaffold(
        topBar = {
            CompactTopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    CompactSearchField(
                        value = state.query,
                        onValueChange = vm::updateQuery,
                        placeholder = if (initialForum != null) "在 ${displayForumName(initialForum)} 内搜索" else "搜索帖子、吧或用户",
                        focusRequester = focusRequester,
                        onSearch = { submitSearch() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                actions = {
                    IconButton(onClick = { submitSearch() }) {
                        Icon(Icons.Outlined.Search, contentDescription = "搜索")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = state.tab.ordinal) {
                SearchTab.entries.forEach { tab ->
                    Tab(
                        selected = state.tab == tab,
                        onClick = { vm.setTab(tab) },
                        text = { Text(tab.label) },
                    )
                }
            }
            if (state.submittedQuery.isBlank()) {
                SearchLanding(
                    history = history,
                    onSearch = { keyword ->
                        vm.updateQuery(keyword)
                        vm.submit(keyword)
                        app.container.searchHistory.add(keyword)
                        keyboard?.hide()
                    },
                    onRemove = { keyword ->
                        app.container.searchHistory.remove(keyword)
                    },
                    onClear = {
                        app.container.searchHistory.clear()
                    },
                )
            } else {
                when {
                    state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingDots() }
                    state.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ErrorState(state.error.orEmpty(), onRetry = vm::retry)
                    }
                    state.resultsEmpty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "没有找到相关内容",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    state.tab == SearchTab.Threads -> {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val side = Adaptive.sidePadding(maxWidth, Adaptive.FeedMaxWidth)
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Adaptive(Adaptive.FeedMinColumnWidth),
                                state = listState,
                                contentPadding = PaddingValues(side, 10.dp, side, 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalItemSpacing = 10.dp,
                            ) {
                                staggeredItems(state.threads, key = { it.thread.id }) { item ->
                                    ThreadCard(
                                        thread = item.thread,
                                        onClick = { onOpenThread(item.thread.id, item.thread.forumId) },
                                        onForumClick = onOpenForum,
                                        onUserClick = { onOpenUser(it, item.thread.author.resolvedName) },
                                        onImageClick = { images, index ->
                                            app.container.mediaViewer.open(images, index)
                                            onOpenMedia()
                                        },
                                    )
                                }
                                if (state.loadingMore) {
                                    item(span = StaggeredGridItemSpan.FullLine) {
                                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                            LoadingDots()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    state.tab == SearchTab.Forums -> {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val side = Adaptive.sidePadding(maxWidth, Adaptive.ReadingMaxWidth)
                            LazyColumn(
                                contentPadding = PaddingValues(side, 10.dp, side, 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(state.forums, key = { it.forum.id }) { item ->
                                    ForumResultCard(item, onClick = { onOpenForum(item.forum.name) })
                                }
                            }
                        }
                    }
                    else -> {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val side = Adaptive.sidePadding(maxWidth, Adaptive.ReadingMaxWidth)
                            LazyColumn(
                                contentPadding = PaddingValues(side, 10.dp, side, 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(state.users, key = { it.user.id }) { item ->
                                    UserResultCard(item, onClick = {
                                        onOpenUser(item.user.id, item.user.resolvedName)
                                    })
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
private fun SearchLanding(
    history: List<String>,
    onSearch: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    var showClearConfirm by remember { mutableStateOf(false) }
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空搜索历史？") },
            text = { Text("将删除本机保存的全部搜索记录（共 ${history.size} 条），删除后无法恢复。") },
            confirmButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showClearConfirm = false
                        onClear()
                    },
                ) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("取消") } },
        )
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.width(8.dp))
            Text("搜索历史", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            if (history.isNotEmpty()) {
                TextButton(onClick = { showClearConfirm = true }) { Text("清空") }
            }
        }
        if (history.isEmpty()) {
            Text(
                "输入关键词开始搜索。匿名也能搜索帖子、吧和用户。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                history.forEach { keyword ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onSearch(keyword) }
                            .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(keyword, style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { onRemove(keyword) }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = "删除", modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumResultCard(item: SearchForumResult, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (!item.forum.avatarUrl.isNullOrBlank()) {
                AsyncImage(item.forum.avatarUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
            } else {
                Text(item.forum.title.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.forum.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(
                "${formatCount(item.forum.memberCount)} 关注 · ${formatCount(item.forum.threadCount)} 帖子",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UserResultCard(item: SearchUserResult, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(item.user, size = 44)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.user.resolvedName, style = MaterialTheme.typography.titleMedium)
            Text(
                if (item.user.name.isNotBlank() && item.user.name != item.user.displayName) "@${item.user.name}" else "贴吧用户",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    focusRequester: FocusRequester,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.focusRequester(focusRequester),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        decorationBox = { innerTextField ->
            Surface(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isBlank()) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                    if (value.isNotBlank()) {
                        IconButton(
                            onClick = { onValueChange("") },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "清空",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
    )
}
