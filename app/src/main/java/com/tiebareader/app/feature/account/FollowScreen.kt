package com.tiebareader.app.feature.account

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.FavoriteForumEntity
import com.tiebareader.app.core.data.RecentForumEntity
import com.tiebareader.app.core.design.displayForumName
import com.tiebareader.app.core.design.component.EmptyState
import com.tiebareader.app.core.design.component.LoadingDots
import com.tiebareader.app.core.design.component.SectionHeader
import com.tiebareader.app.core.design.theme.LocalSignColors
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.navigation.appViewModel

private data class ForumIconData(
    val name: String,
    val displayName: String,
    val avatarUrl: String?,
)

private fun Forum.toIconData() = ForumIconData(
    name = name,
    displayName = displayName.ifBlank { name },
    avatarUrl = avatarUrl,
)

private fun RecentForumEntity.toIconData() = ForumIconData(
    name = name,
    displayName = displayName.ifBlank { name },
    avatarUrl = avatarUrl,
)

private fun FavoriteForumEntity.toIconData() = ForumIconData(
    name = name,
    displayName = displayName.ifBlank { name },
    avatarUrl = avatarUrl,
)

private fun ForumIconData.toForum() = Forum(
    name = name,
    displayName = displayName,
    avatarUrl = avatarUrl,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowScreen(
    onLogin: () -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenSign: () -> Unit,
    onOpenSignRun: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: FollowViewModel = appViewModel { FollowViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val accounts by app.container.accountStore.accounts.collectAsStateWithLifecycle()
    val signTaskState by app.container.signTaskController.state.collectAsStateWithLifecycle()
    val recentForums by vm.recentForums.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val favoriteNames = remember(favorites) { favorites.mapTo(HashSet()) { it.name } }
    var managingFavorites by remember { mutableStateOf(false) }
    var showAccountSwitcher by remember { mutableStateOf(false) }

    val followedForums = remember(state.forums, favoriteNames) {
        state.forums.filterNot { it.name in favoriteNames }
    }
    val favoriteIcons = remember(favorites, state.forums, recentForums) {
        val live = HashMap<String, Pair<String?, String>>()
        recentForums.forEach { live[it.name] = it.avatarUrl to it.displayName }
        state.forums.forEach { forum -> live[forum.name] = forum.avatarUrl to forum.displayName }
        favorites.map { entity ->
            val icon = entity.toIconData()
            val fresh = live[icon.name] ?: return@map icon
            icon.copy(
                displayName = fresh.second.trim().ifEmpty { icon.displayName },
                avatarUrl = fresh.first?.takeIf { it.isNotBlank() } ?: icon.avatarUrl,
            )
        }
    }
    val followedIcons = remember(followedForums) { followedForums.map { it.toIconData() } }

    Scaffold(
        topBar = {
            CompactTopAppBar(
                title = { Text("关注") },
                actions = {
                    if (favorites.isNotEmpty()) {
                        IconButton(onClick = { managingFavorites = true }) {
                            Icon(Icons.Outlined.Checklist, contentDescription = "管理收藏")
                        }
                    }
                    if (account != null) {
                        IconButton(onClick = vm::refresh) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                        }
                    }
                    val hasSignActivity = signTaskState.isRunning || signTaskState.hasUnreadResult
                    if (account != null || hasSignActivity) {
                        IconButton(
                            onClick = { if (hasSignActivity) onOpenSignRun() else onOpenSign() },
                            modifier = Modifier.semantics {
                                contentDescription = if (hasSignActivity) "查看签到进度" else "一键签到"
                            },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "签",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (hasSignActivity) {
                                        LocalSignColors.current.glyphStart
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                if (hasSignActivity) {
                                    Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 1.dp, end = 1.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(LocalSignColors.current.ringMid),
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val spacing = 8.dp
            val minCell = 60.dp
            val columns = (((maxWidth + spacing) / (minCell + spacing)).toInt()).coerceIn(3, 8)
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                if (account == null) {
                    item(key = "login", span = { GridItemSpan(maxLineSpan) }) {
                        LoginPromptCard(
                            savedAccountCount = accounts.size,
                            onLogin = onLogin,
                            onSwitchAccount = { showAccountSwitcher = true },
                        )
                    }
                }

                if (recentForums.isNotEmpty()) {
                    item(key = "recent-header", span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader("最近访问")
                    }
                    item(key = "recent", span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                        ) {
                            items(recentForums, key = { "recent-${it.name}" }) { entry ->
                                ForumIconCell(
                                    icon = entry.toIconData(),
                                    favorite = entry.name in favoriteNames,
                                    onClick = { onOpenForum(entry.name) },
                                    onToggleFavorite = { vm.toggleFavorite(entry.toIconData().toForum()) },
                                    modifier = Modifier.width(66.dp),
                                )
                            }
                        }
                    }
                }

                if (favoriteIcons.isNotEmpty()) {
                    item(key = "favorites-header", span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader("收藏的吧 (${favoriteIcons.size})")
                    }
                    gridItems(favoriteIcons, key = { "favorite-${it.name}" }) { icon ->
                        ForumIconCell(
                            icon = icon,
                            favorite = true,
                            onClick = { onOpenForum(icon.name) },
                            onToggleFavorite = { vm.toggleFavorite(icon.toForum()) },
                            onAvatarError = { vm.refreshFavoriteAvatar(icon.name) },
                        )
                    }
                }

                if (account != null) {
                    item(key = "followed-header", span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader("关注的吧 (${followedIcons.size})") {
                            if (state.loading) LoadingDots()
                        }
                    }
                    when {
                        state.loading && state.forums.isEmpty() -> item(
                            key = "loading",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                LoadingDots()
                            }
                        }
                        state.error != null && state.forums.isEmpty() -> item(
                            key = "error",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            EmptyState(
                                "加载失败",
                                state.error.orEmpty(),
                                actionLabel = "重试",
                                onAction = vm::refresh,
                            )
                        }
                        state.forums.isEmpty() -> item(
                            key = "empty",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            EmptyState("还没有关注的吧", "去首页逛逛，找到喜欢的吧后再关注。")
                        }
                        followedIcons.isEmpty() -> item(
                            key = "all-favorited",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            EmptyState("关注的吧都在收藏里", "在上方收藏区长按可以取消收藏。")
                        }
                        else -> gridItems(followedIcons, key = { "followed-${it.name}" }) { icon ->
                            ForumIconCell(
                                icon = icon,
                                favorite = icon.name in favoriteNames,
                                onClick = { onOpenForum(icon.name) },
                                onToggleFavorite = { vm.toggleFavorite(icon.toForum()) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (managingFavorites) {
        FavoritesManageSheet(
            favorites = favorites,
            onDismiss = { managingFavorites = false },
            onRemove = { names ->
                vm.removeFavorites(names)
                if (names.size >= favorites.size) managingFavorites = false
            },
        )
    }

    if (showAccountSwitcher) {
        AccountSwitcherSheet(
            accounts = accounts,
            activeAccount = account,
            onDismiss = { showAccountSwitcher = false },
            onSelectAccount = { uid -> app.container.accountStore.switchAccount(uid) },
            onRemoveAccount = { uid -> app.container.accountStore.removeAccount(uid) },
            onAddAccount = onLogin,
        )
    }
}

@Composable
private fun LoginPromptCard(
    savedAccountCount: Int,
    onLogin: () -> Unit,
    onSwitchAccount: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.Login,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            if (savedAccountCount > 0) "当前为匿名浏览" else "登录后同步关注的吧",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (savedAccountCount > 0) {
                "已保存 $savedAccountCount 个账号，切换后即可查看关注的吧。"
            } else {
                "匿名浏览不受影响，登录仅用于关注、收藏和签到。"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        if (savedAccountCount > 0) {
            Button(onClick = onSwitchAccount) { Text("切换账号") }
        } else {
            Button(onClick = onLogin) { Text("登录贴吧账号") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ForumIconCell(
    icon: ForumIconData,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAvatarError: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(onClick = onClick, onLongClick = { menuExpanded = true })
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ForumAvatarCircle(icon.name, icon.avatarUrl, 52.dp, onError = onAvatarError)
            Spacer(Modifier.height(6.dp))
            Text(
                text = displayForumName(icon.displayName),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(if (favorite) "取消收藏" else "收藏此吧") },
                onClick = {
                    menuExpanded = false
                    onToggleFavorite()
                },
            )
        }
    }
}

@Composable
private fun ForumAvatarCircle(
    name: String,
    avatarUrl: String?,
    size: Dp,
    onError: (() -> Unit)? = null,
) {
    var failed by remember(avatarUrl) { mutableStateOf(false) }
    LaunchedEffect(avatarUrl) {
        if (avatarUrl.isNullOrBlank()) onError?.invoke()
    }
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (!avatarUrl.isNullOrBlank() && !failed) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = {
                    failed = true
                    onError?.invoke()
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = name.trim().take(1).ifBlank { "吧" },
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoritesManageSheet(
    favorites: List<FavoriteForumEntity>,
    onDismiss: () -> Unit,
    onRemove: (List<String>) -> Unit,
) {
    var selected by remember(favorites) { mutableStateOf(emptySet<String>()) }
    val allSelected = favorites.isNotEmpty() && selected.size == favorites.size

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("管理收藏", style = MaterialTheme.typography.titleLarge)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        selected = if (allSelected) emptySet() else favorites.mapTo(HashSet()) { it.name }
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = allSelected, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
                Text("全选", style = MaterialTheme.typography.bodyMedium)
            }
            if (favorites.isEmpty()) {
                Text(
                    "暂无收藏",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    items(favorites, key = { it.name }) { forum ->
                        val checked = forum.name in selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selected = if (checked) selected - forum.name else selected + forum.name
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ForumAvatarCircle(forum.name, forum.avatarUrl, 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                displayForumName(forum.displayName),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Checkbox(checked = checked, onCheckedChange = null)
                        }
                    }
                }
            }
            Button(
                onClick = { onRemove(selected.toList()) },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("移除所选 (${selected.size})")
            }
        }
    }
}
