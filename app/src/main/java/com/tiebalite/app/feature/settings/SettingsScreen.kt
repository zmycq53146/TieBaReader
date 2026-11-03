package com.tiebalite.app.feature.settings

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.design.component.SectionHeader
import com.tiebalite.app.core.model.GifPolicy
import com.tiebalite.app.core.model.ImageQuality
import com.tiebalite.app.core.model.ThemeMode
import com.tiebalite.app.core.share.MediaShare
import com.tiebalite.app.navigation.appViewModel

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
    var showWriteRisk by remember { mutableStateOf(false) }
    var showLoggedOut by remember { mutableStateOf(false) }

    if (showWriteRisk) {
        AlertDialog(
            onDismissRequest = { showWriteRisk = false },
            title = { Text("开启内容发布？") },
            text = {
                Text(
                    "发帖、回复和编辑资料通过非官方接口完成，可能触发百度风控，造成删帖、账号限制甚至封禁。\n\n" +
                        "建议只在必要时开启；关闭后发布入口会立即隐藏，网络层也会拒绝相关请求。",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (account == null) {
                        showWriteRisk = false
                        showLoggedOut = true
                    } else {
                        vm.setWrites(true)
                        showWriteRisk = false
                    }
                }) { Text(if (account == null) "去登录" else "确认开启") }
            },
            dismissButton = { TextButton(onClick = { showWriteRisk = false }) { Text("取消") } },
        )
    }
    if (showLoggedOut) {
        AlertDialog(
            onDismissRequest = { showLoggedOut = false },
            title = { Text("需要登录") },
            text = { Text("内容发布需要登录贴吧账号。登录后仍需阅读风险提示并手动开启。") },
            confirmButton = {
                TextButton(onClick = {
                    showLoggedOut = false
                    onLogin()
                }) { Text("去登录") }
            },
            dismissButton = { TextButton(onClick = { showLoggedOut = false }) { Text("取消") } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("设置") },
            )
        },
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
            }

            SettingsGroup("图片与流量") {
                Text("GIF 自动播放", style = MaterialTheme.typography.bodyLarge)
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

            SettingsGroup("实验功能（高风险）") {
                SettingSwitch(
                    title = "发帖与回复",
                    subtitle = if (settings.writesEnabled) {
                        "已开启。发布失败不会自动重试，避免重复提交。"
                    } else {
                        "默认关闭。关闭时发布入口隐藏，且网络层禁止发帖、回复和编辑资料。"
                    },
                    checked = settings.writesEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) showWriteRisk = true else vm.setWrites(false)
                    },
                )
                Text(
                    "非官方接口可能触发删帖或封号，建议保持关闭。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            SettingsGroup("本地数据") {
                Row(
                    Modifier.fillMaxWidth().clickable {
                        app.container.searchHistory.clear()
                    }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("清空搜索历史", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                Row(
                    Modifier.fillMaxWidth().clickable {
                        SingletonImageLoader.get(context).diskCache?.clear()
                        SingletonImageLoader.get(context).memoryCache?.clear()
                        MediaShare.clearSharedCache(context)
                    }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("清除图片缓存", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
            }

            Text(
                "贴吧 Lite 0.1.0 · 非官方客户端\n默认只读，无广告。使用非官方接口存在账号风控风险。",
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
