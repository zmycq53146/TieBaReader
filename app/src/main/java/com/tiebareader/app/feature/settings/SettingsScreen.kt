package com.tiebareader.app.feature.settings

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebareader.app.BuildConfig
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.design.component.SectionHeader
import com.tiebareader.app.core.design.formatBytes
import com.tiebareader.app.core.design.theme.LocalHapticsEnabled
import com.tiebareader.app.core.model.GifPolicy
import com.tiebareader.app.core.model.ImageQuality
import com.tiebareader.app.core.model.ThemeMode
import com.tiebareader.app.navigation.appViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLogin: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as TiebaApplication
    val vm: SettingsViewModel = appViewModel { SettingsViewModel(it) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    val clearingImages by vm.clearingImages.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var showLoggedOut by remember { mutableStateOf(false) }
    var pendingCleanup by remember { mutableStateOf<CleanupTarget?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current

    LaunchedEffect(Unit) { vm.refreshStorage() }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    fun confirmCleanup(target: CleanupTarget) {
        pendingCleanup = null
        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        when (target) {
            CleanupTarget.SearchHistory -> vm.clearSearchHistory()
            CleanupTarget.ImageCache -> vm.clearImageCache()
        }
    }

    if (showLoggedOut) {
        AlertDialog(
            onDismissRequest = { showLoggedOut = false },
            title = { Text("需要登录") },
            text = { Text("内容发布需要登录贴吧账号。登录后即可手动开启。") },
            confirmButton = {
                TextButton(onClick = {
                    showLoggedOut = false
                    onLogin()
                }) { Text("去登录") }
            },
            dismissButton = { TextButton(onClick = { showLoggedOut = false }) { Text("取消") } },
        )
    }

    when (pendingCleanup) {
        CleanupTarget.SearchHistory -> AlertDialog(
            onDismissRequest = { pendingCleanup = null },
            title = { Text("清空搜索历史？") },
            text = {
                Text("将删除本机保存的全部搜索记录（共 ${storage.searchCount} 条），删除后无法恢复。")
            },
            confirmButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = { confirmCleanup(CleanupTarget.SearchHistory) },
                ) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { pendingCleanup = null }) { Text("取消") } },
        )
        CleanupTarget.ImageCache -> AlertDialog(
            onDismissRequest = { pendingCleanup = null },
            title = { Text("清除图片缓存？") },
            text = {
                Text(
                    "将清除已下载的图片和动图缓存（约 ${formatBytes(storage.imageCacheBytes)}）。" +
                        "清除后重新浏览需要重新下载，可能消耗流量。",
                )
            },
            confirmButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = { confirmCleanup(CleanupTarget.ImageCache) },
                ) { Text("清除") }
            },
            dismissButton = { TextButton(onClick = { pendingCleanup = null }) { Text("取消") } },
        )
        null -> Unit
    }

    Scaffold(
        topBar = {
            CompactTopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("设置") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsGroup("外观") {
                Text("主题", style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { vm.setTheme(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Spacer(Modifier.padding(top = 4.dp))
                Text("动画效果", style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("关闭", "精简", "完整").forEachIndexed { index, label ->
                        FilterChip(
                            selected = settings.animationLevel == index,
                            onClick = { vm.setAnimationLevel(index) },
                            label = { Text(label) },
                        )
                    }
                }
                SettingSwitch(
                    title = "触觉反馈",
                    subtitle = "点赞、开关和保存成功时轻微振动",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = vm::setHaptics,
                )
                SettingSwitch(
                    title = "折叠置顶帖",
                    subtitle = "进吧时将置顶帖收纳为一行，点击展开；关闭后保持完整卡片",
                    checked = settings.collapsePinnedThreads,
                    onCheckedChange = vm::setCollapsePinnedThreads,
                )
            }

            SettingsGroup("图片与流量") {
                Text("GIF 自动播放", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "信息流和帖子中的 GIF 将按此设置自动播放；已加载过的 GIF 会复用缓存直接播放。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GifPolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = settings.gifPolicy == policy,
                            onClick = { vm.setGifPolicy(policy) },
                            label = { Text(policy.label) },
                        )
                    }
                }
                Spacer(Modifier.padding(top = 4.dp))
                Text("图片质量", style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageQuality.entries.forEach { quality ->
                        FilterChip(
                            selected = settings.imageQuality == quality,
                            onClick = { vm.setImageQuality(quality) },
                            label = { Text(quality.label) },
                        )
                    }
                }
                SettingSwitch(
                    title = "省流量模式",
                    subtitle = "信息流优先加载缩略图，查看器再加载原图",
                    checked = settings.dataSaver,
                    onCheckedChange = vm::setDataSaver,
                )
                SettingSwitch(
                    title = "移动网络也自动加载原图",
                    subtitle = "默认仅在 Wi-Fi 下进入大图页自动加载原图；开启后移动网络下也会自动加载，关闭时移动网络先显示缩略图，点右上角「原」再加载",
                    checked = settings.autoLoadOriginal,
                    onCheckedChange = vm::setAutoLoadOriginal,
                )
            }

            SettingsGroup("账号互动（默认开启）") {
                SettingSwitch(
                    title = "允许点赞、收藏、关注和签到",
                    subtitle = "关闭后相关按钮隐藏，网络层也会拒绝请求。所有操作都需要你主动点击，不进行后台自动操作。",
                    checked = settings.interactionsEnabled,
                    onCheckedChange = vm::setInteractions,
                )
            }

            SettingsGroup("实验功能") {
                SettingSwitch(
                    title = "发帖与回复",
                    subtitle = if (settings.writesEnabled) {
                        "已开启。发布失败不会自动重试，避免重复提交。"
                    } else {
                        "默认关闭。关闭时发布入口隐藏，且网络层禁止发帖、回复和编辑资料。"
                    },
                    checked = settings.writesEnabled,
                    onCheckedChange = { enabled ->
                        when {
                            !enabled -> vm.setWrites(false)
                            account == null -> showLoggedOut = true
                            else -> vm.setWrites(true)
                        }
                    },
                )
                SettingSwitch(
                    title = "发帖图片带吧名水印",
                    subtitle = "默认关闭。开启后上传的图片会请求贴吧服务端添加吧名水印。",
                    checked = settings.imageWatermarkEnabled,
                    onCheckedChange = vm::setImageWatermark,
                )
            }

            SettingsGroup("本地数据") {
                SettingsActionRow(
                    title = "清空搜索历史",
                    subtitle = when {
                        storage.loading -> "正在统计…"
                        storage.searchCount == 0 -> "暂无搜索记录"
                        else -> "共 ${storage.searchCount} 条记录，仅保存在本机"
                    },
                    enabled = !storage.loading && storage.searchCount > 0,
                    busy = false,
                    onClick = { pendingCleanup = CleanupTarget.SearchHistory },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                SettingsActionRow(
                    title = "清除图片缓存",
                    subtitle = when {
                        clearingImages -> "正在清理…"
                        storage.loading -> "正在统计…"
                        storage.imageCacheBytes <= 0L -> "暂无缓存"
                        else -> "当前约 ${formatBytes(storage.imageCacheBytes)}，清理后需重新下载"
                    },
                    enabled = !storage.loading && !clearingImages && storage.imageCacheBytes > 0L,
                    busy = clearingImages,
                    onClick = { pendingCleanup = CleanupTarget.ImageCache },
                )
            }

            Text(
                "贴吧阅读器 ${BuildConfig.VERSION_NAME} · 非官方客户端\n仅用于学习与协议研究，默认只读。使用非官方接口存在账号风控风险。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.fillMaxWidth().padding(8.dp),
            )
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .alpha(if (enabled || busy) 1f else 0.5f)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(6.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

private enum class CleanupTarget { SearchHistory, ImageCache }
