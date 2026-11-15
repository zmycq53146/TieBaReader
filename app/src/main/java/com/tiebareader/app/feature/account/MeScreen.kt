package com.tiebareader.app.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.tiebareader.app.core.design.component.CompactTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.design.component.Avatar
import com.tiebareader.app.core.model.UserSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeScreen(
    onLogin: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenBlocks: () -> Unit,
    onOpenProfile: (Long, String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val accounts by app.container.accountStore.accounts.collectAsStateWithLifecycle()
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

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

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("关于贴吧阅读器") },
            text = {
                Text(
                    "非官方客户端，与百度公司无关。贴吧数据与接口归百度所有。\n\n" +
                        "本项目仅用于学习 Android 应用开发与接口/协议交互研究，不提供 APK 分发，请勿用于商业用途或批量自动化操作。\n\n" +
                        "默认关闭发帖与回复，账号互动可在设置中单独关闭。\n\n" +
                        "使用非官方接口存在账号风控风险，请自行评估并遵守相关服务条款及所在地法律法规。",
                )
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("知道了") } },
        )
    }

    Scaffold(
        topBar = {
            CompactTopAppBar(
                title = { Text("我的") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "设置")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                account != null -> {
                    val signedIn = account!!
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable {
                                onOpenProfile(signedIn.uid.toLongOrNull() ?: 0, signedIn.name)
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(
                            UserSummary(
                                id = signedIn.uid.toLongOrNull() ?: 0,
                                displayName = signedIn.name,
                                portraitUrl = signedIn.portraitUrl,
                            ),
                            size = 56,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                signedIn.name.ifBlank { "贴吧用户" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val subtitle = if (accounts.size > 1) {
                                "UID ${signedIn.uid} · 已存 ${accounts.size} 个账号"
                            } else {
                                "UID ${signedIn.uid}"
                            }
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(onClick = { showAccountSwitcher = true }) {
                            Icon(
                                Icons.Outlined.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("切换")
                        }
                    }
                }
                accounts.isNotEmpty() -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("匿名浏览中", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.padding(top = 4.dp))
                        Text(
                            "已保存 ${accounts.size} 个账号，切换后即可继续浏览关注和消息",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.padding(top = 14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { showAccountSwitcher = true }) {
                                Text("切换账号")
                            }
                            OutlinedButton(onClick = onLogin) {
                                Text("添加账号")
                            }
                        }
                    }
                }
                else -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("贴吧阅读器", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.padding(top = 4.dp))
                        Text(
                            "默认只读，匿名也能浏览",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.padding(top = 14.dp))
                        Button(onClick = onLogin) { Text("登录贴吧账号") }
                    }
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                MenuRow(Icons.Outlined.History, "浏览历史", onOpenHistory)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                MenuRow(Icons.Outlined.Bookmarks, "我的收藏", onOpenFavorites)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                MenuRow(Icons.Outlined.Block, "内容屏蔽", onOpenBlocks)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                MenuRow(Icons.Outlined.Settings, "设置", onOpenSettings)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                MenuRow(Icons.Outlined.Info, "关于与免责声明", { showAbout = true })
            }

            Text(
                "非官方客户端 · 仅供学习研究 · 数据来自百度贴吧",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text("›", color = MaterialTheme.colorScheme.outline)
    }
}
