package com.tiebalite.app.feature.sign

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.design.component.EmptyState
import com.tiebalite.app.core.design.component.HorizontalDivider
import com.tiebalite.app.core.design.component.LoadingDots
import com.tiebalite.app.core.model.Forum
import com.tiebalite.app.core.model.SignPace
import com.tiebalite.app.navigation.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignManageScreen(
    onBack: () -> Unit,
    onStart: (ids: List<Long>, randomOrder: Boolean, skipSigned: Boolean, pace: SignPace) -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: SignManageViewModel = appViewModel { SignManageViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleResumeEffect(Unit) {
        vm.refreshSignedToday()
        onPauseOrDispose { }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("一键签到") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        bottomBar = {
            if (state.forums.isNotEmpty()) {
                Surface(shadowElevation = 8.dp) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Button(
                            onClick = {
                                vm.persistSelection()
                                onStart(state.targetIds.sorted(), state.randomOrder, state.skipSigned, state.pace)
                            },
                            enabled = state.targetIds.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val label = when {
                                state.targetIds.isNotEmpty() -> "开始签到 (${state.targetIds.size})"
                                state.skipSigned && state.selectedIds.isNotEmpty() &&
                                    state.selectedIds.all { it in state.signedToday } -> "所选贴吧均已签到"
                                else -> "请选择贴吧"
                            }
                            Text(label)
                        }
                    }
                }
            }
        },
    ) { padding ->
        when {
            state.loading && state.forums.isEmpty() -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                LoadingDots()
            }
            state.error != null && state.forums.isEmpty() -> EmptyState(
                title = "加载失败",
                message = state.error.orEmpty(),
                modifier = Modifier.fillMaxSize().padding(padding),
                actionLabel = "重试",
                onAction = vm::reload,
            )
            state.forums.isEmpty() -> EmptyState(
                title = "还没有关注的贴吧",
                message = "去关注一些贴吧后再来一键签到。",
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "summary") { SummaryCard(state, vm) }
                item(key = "filters") {
                    FilterRow(
                        filter = state.filter,
                        onFilter = vm::setFilter,
                        onSelectAll = vm::selectAll,
                        onInvert = vm::invertSelection,
                    )
                }
                if (state.visibleForums.isEmpty()) {
                    item(key = "filter-empty") {
                        Text(
                            "没有符合条件的贴吧",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    item(key = "grid") {
                        SignForumGrid(state.visibleForums) { forum ->
                            SignManageForumCell(
                                forum = forum,
                                selected = forum.id in state.selectedIds,
                                signed = forum.id in state.signedToday,
                                onToggle = { vm.toggle(forum.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(state: SignManageUiState, vm: SignManageViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "已选 ${state.selectedIds.size}/${state.forums.size} 个贴吧",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "预计耗时 ${formatEstimate(state.estimatedSeconds)}（含随机间隔）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider()
            CollapsibleSignSettings(state, vm)
        }
    }
}

@Composable
private fun CollapsibleSignSettings(state: SignManageUiState, vm: SignManageViewModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("签到设置", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "节奏 ${state.pace.label} · 间隔 " +
                        "${state.pace.minDelayMs.formatDelaySeconds()}~${state.pace.maxDelayMs.formatDelaySeconds()} 秒 · " +
                        if (state.randomOrder) "随机顺序" else "固定顺序",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "收起设置" else "展开设置",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchRow(
                    title = "随机顺序",
                    subtitle = "打乱签到顺序，降低风控风险",
                    checked = state.randomOrder,
                    onCheckedChange = vm::setRandomOrder,
                )
                SwitchRow(
                    title = "跳过已签到",
                    subtitle = "今日已签到的贴吧不再重复签到",
                    checked = state.skipSigned,
                    onCheckedChange = vm::setSkipSigned,
                )
                HorizontalDivider()
                PaceRow(state.pace, vm::setPace)
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PaceRow(selected: SignPace, onSelect: (SignPace) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("签到节奏", style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SignPace.entries.forEach { pace ->
                FilterChip(
                    selected = pace == selected,
                    onClick = { onSelect(pace) },
                    label = { Text(pace.label) },
                )
            }
        }
        Text(
            "间隔约 ${selected.minDelayMs.formatDelaySeconds()}~${selected.maxDelayMs.formatDelaySeconds()} 秒，" +
                "每 ${selected.restEvery} 个休息 " +
                "${selected.restMinMs.formatDelaySeconds()}~${selected.restMaxMs.formatDelaySeconds()} 秒",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FilterRow(
    filter: SignFilter,
    onFilter: (SignFilter) -> Unit,
    onSelectAll: () -> Unit,
    onInvert: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SignFilter.entries.forEach { item ->
            FilterChip(
                selected = filter == item,
                onClick = { onFilter(item) },
                label = { Text(item.label) },
            )
        }
        Spacer(Modifier.weight(1f))
        TextButton(
            onClick = onSelectAll,
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) { Text("全选") }
        TextButton(
            onClick = onInvert,
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) { Text("反选") }
    }
}

@Composable
private fun SignManageForumCell(
    forum: Forum,
    selected: Boolean,
    signed: Boolean,
    onToggle: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
            SignAvatarCircle(forum, 56.dp)
            if (signed) {
                SignSignedBadge(modifier = Modifier.align(Alignment.BottomEnd))
            }
            if (selected) {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                )
                SignAvatarBadge(
                    icon = Icons.Outlined.Check,
                    background = MaterialTheme.colorScheme.primary,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            forum.title,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatEstimate(seconds: Int): String = when {
    seconds <= 0 -> "0 秒"
    seconds < 60 -> "约 $seconds 秒"
    else -> "约 ${seconds / 60} 分 ${seconds % 60} 秒"
}
