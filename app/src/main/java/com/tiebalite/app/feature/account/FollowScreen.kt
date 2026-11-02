package com.tiebalite.app.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.design.displayForumName
import com.tiebalite.app.core.design.formatCount
import com.tiebalite.app.core.design.component.Avatar
import com.tiebalite.app.core.design.component.EmptyState
import com.tiebalite.app.core.design.component.LoadingDots
import com.tiebalite.app.core.design.component.SectionHeader
import com.tiebalite.app.core.model.Forum
import com.tiebalite.app.navigation.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowScreen(
    onLogin: () -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenUser: (Long, String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: FollowViewModel = appViewModel { FollowViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val recentForums = history.mapNotNull { entry -> entry.forumName?.let { it to entry } }
        .distinctBy { it.first }
        .take(8)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("关注") },
                actions = {
                    if (account != null) {
                        IconButton(onClick = vm::refresh) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (account == null) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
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
                    Spacer(Modifier.size(10.dp))
                    Text("登录后同步关注的吧", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "匿名浏览不受影响，登录仅用于关注、收藏和签到。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(14.dp))
                    Button(onClick = onLogin) { Text("登录贴吧账号") }
                }
                if (recentForums.isNotEmpty()) {
                    SectionHeader("最近访问")
                    recentForums.forEach { (forumName) ->
                        RecentForumRow(forumName, onClick = { onOpenForum(forumName) })
                    }
                }
            }
        } else {
            val signedIn = account!!
            LazyColumn(
                contentPadding = PaddingValues(12.dp, 10.dp, 12.dp, 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                item(key = "account") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(
                            com.tiebalite.app.core.model.UserSummary(
                                id = signedIn.uid.toLongOrNull() ?: 0,
                                displayName = signedIn.name,
                                portraitUrl = signedIn.portraitUrl,
                            ),
                            size = 44,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(signedIn.name.ifBlank { "贴吧用户" }, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "已登录 · 只读浏览优先",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                item {
                    SectionHeader("关注的吧 (${state.forums.size})") {
                        if (state.loading) LoadingDots()
                    }
                }
                when {
                    state.loading && state.forums.isEmpty() -> item {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            LoadingDots()
                        }
                    }
                    state.error != null && state.forums.isEmpty() -> item {
                        EmptyState(
                            "加载失败",
                            state.error.orEmpty(),
                            actionLabel = "重试",
                            onAction = vm::refresh,
                        )
                    }
                    state.forums.isEmpty() -> item {
                        EmptyState("还没有关注的吧", "去首页逛逛，找到喜欢的吧后再关注。")
                    }
                    else -> items(state.forums, key = { it.id }) { forum ->
                        FollowedForumRow(forum, onClick = { onOpenForum(forum.name) })
                    }
                }
                if (recentForums.isNotEmpty()) {
                    item { SectionHeader("最近访问") }
                    items(recentForums, key = { "recent-${it.first}" }) { (forumName) ->
                        RecentForumRow(forumName, onClick = { onOpenForum(forumName) })
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowedForumRow(forum: Forum, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ForumAvatar(forum, 42.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(forum.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(
                "${formatCount(forum.memberCount)} 关注 · ${formatCount(forum.threadCount)} 帖子",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("进入", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun RecentForumRow(name: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name.take(1),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(8.dp),
        )
        Spacer(Modifier.width(9.dp))
        Text(displayForumName(name), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ForumAvatar(forum: Forum, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (!forum.avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = forum.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                forum.title.take(1),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
