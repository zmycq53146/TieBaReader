package com.tiebareader.app.feature.messages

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.design.theme.LocalTabVisible
import com.tiebareader.app.core.design.component.Avatar
import com.tiebareader.app.core.design.component.EmptyState
import com.tiebareader.app.core.design.component.ErrorState
import com.tiebareader.app.core.design.component.LoadingDots
import com.tiebareader.app.core.design.component.ScrollToTopFab
import com.tiebareader.app.core.design.component.rememberScrollToTopState
import com.tiebareader.app.core.design.component.tapToScrollToTop
import com.tiebareader.app.core.design.formatTime
import com.tiebareader.app.core.model.MessageItem
import com.tiebareader.app.core.model.UserSummary
import com.tiebareader.app.feature.account.AccountSwitcherSheet
import com.tiebareader.app.navigation.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    onLogin: () -> Unit,
    onOpenThread: (Long, ULong?) -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: MessagesViewModel = appViewModel { MessagesViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val accounts by app.container.accountStore.accounts.collectAsStateWithLifecycle()
    var showAccountSwitcher by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scrollToTopState = rememberScrollToTopState()
    val tabVisible = LocalTabVisible.current

    LaunchedEffect(tabVisible) {
        vm.setVisible(tabVisible)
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

    Scaffold(
        topBar = {
            CompactTopAppBar(
                modifier = Modifier.tapToScrollToTop(listState, scrollToTopState),
                title = { Text("消息") },
                actions = {
                    if (account != null) {
                        IconButton(onClick = vm::refresh) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ScrollToTopFab(listState = listState, state = scrollToTopState)
        },
    ) { padding ->
        if (account == null) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Outlined.Login,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.padding(top = 10.dp))
                Text(
                    if (accounts.isNotEmpty()) "当前为匿名浏览" else "登录后查看回复和 @",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.padding(top = 6.dp))
                Text(
                    if (accounts.isNotEmpty()) {
                        "已保存 ${accounts.size} 个账号，切换后即可查看消息。"
                    } else {
                        "消息页只读，不会在列表里直接回复，减少误触。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 14.dp))
                if (accounts.isNotEmpty()) {
                    Button(onClick = { showAccountSwitcher = true }) { Text("切换账号") }
                } else {
                    Button(onClick = onLogin) { Text("登录") }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                TabRow(selectedTabIndex = if (state.isReply) 0 else 1) {
                    Tab(
                        selected = state.isReply,
                        onClick = { vm.setTab(true) },
                        text = { Text("回复我的") },
                    )
                    Tab(
                        selected = !state.isReply,
                        onClick = { vm.setTab(false) },
                        text = { Text("@我的") },
                    )
                }
                when {
                    state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingDots() }
                    state.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ErrorState(state.error.orEmpty(), onRetry = vm::refresh)
                    }
                    state.messages.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyState(
                            title = "暂无消息",
                            message = if (state.isReply) "还没有人回复你" else "还没有人 @ 你",
                        )
                    }
                    else -> LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.messages, key = { it.id }) { message ->
                            MessageCard(
                                message = message,
                                onClick = {
                                    val threadId = message.threadId ?: return@MessageCard
                                    onOpenThread(threadId, message.postId)
                                },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageCard(message: MessageItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Avatar(
            UserSummary(
                name = message.userName,
                displayName = message.userName,
                portraitUrl = message.userPortrait,
            ),
            size = 36,
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    message.userName.ifBlank { "贴吧用户" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    formatTime(message.time),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (message.title.isNotBlank()) {
                Text(
                    message.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                message.content.ifBlank { "点击查看原帖" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            message.forumName?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
