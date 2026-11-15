package com.tiebareader.app.feature.sign

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.tiebareader.app.core.design.component.CompactTopAppBar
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebareader.app.core.design.component.EmptyState
import com.tiebareader.app.core.design.component.LoadingDots
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.design.theme.LocalSignColors
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.navigation.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignManageScreen(
    onBack: () -> Unit,
    onOpenRun: () -> Unit,
) {
    val context = LocalContext.current
    val vm: SignManageViewModel = appViewModel { SignManageViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val taskState by vm.taskState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val startAndOpen = {
        vm.startSign()
        onOpenRun()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        startAndOpen()
    }

    val onStartClicked = {
        if (taskState.isRunning) {
            onOpenRun()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startAndOpen()
        }
    }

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
            CompactTopAppBar(
                title = { Text("一键签到") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Tune, contentDescription = "签到设置")
                    }
                },
            )
        },
        bottomBar = {
            if (state.forums.isNotEmpty()) {
                Surface(shadowElevation = 8.dp) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Button(
                            onClick = onStartClicked,
                            enabled = taskState.isRunning || state.targetIds.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val label = when {
                                taskState.isRunning -> "查看当前签到进度 (${taskState.doneCount}/${taskState.total})"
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
                if (taskState.isRunning) {
                    item(key = "running-banner") {
                        RunningTaskBanner(taskState, onOpenRun = onOpenRun)
                    }
                }
                item(key = "summary") { SelectionSummaryCard(state) }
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

    if (showSettings) {
        SignSettingsSheet(
            state = state,
            onDismiss = { showSettings = false },
            onRandomOrderChange = vm::setRandomOrder,
            onSkipSignedChange = vm::setSkipSigned,
            onPaceChange = vm::setPace,
            onRestEnabledChange = vm::setRestEnabled,
        )
    }
}

@Composable
private fun RunningTaskBanner(
    taskState: SignRunUiState,
    onOpenRun: () -> Unit,
) {
    val colors = LocalSignColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.glyphStart.copy(alpha = 0.10f))
            .border(1.dp, colors.glyphStart.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenRun)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.NotificationsActive,
            contentDescription = null,
            tint = colors.glyphStart,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = if (taskState.phase == SignPhase.PAUSED) {
                    "后台签到已暂停 (${taskState.doneCount}/${taskState.total})"
                } else {
                    "后台签到进行中 (${taskState.doneCount}/${taskState.total})"
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            val subtitle = buildString {
                taskState.accountName?.takeIf { it.isNotBlank() }?.let { append("账号：$it · ") }
                append("点击查看实时进度")
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = "查看 ›",
            style = MaterialTheme.typography.labelMedium,
            color = colors.glyphStart,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SelectionSummaryCard(state: SignManageUiState) {
    val colors = LocalSignColors.current
    val shape = RoundedCornerShape(20.dp)
    val total = state.forums.size
    val selected = state.selectedIds.size
    val progress = if (total == 0) 0f else selected.toFloat() / total

    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.cardTop, colors.cardBottom)))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f), shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(160.dp)
                .background(Brush.radialGradient(listOf(colors.orbGlow, Color.Transparent))),
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "已选贴吧",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                EstimatePill(state)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    selected.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.glyphStart,
                )
                Text(
                    " / $total",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "个贴吧",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            SelectionProgressBar(progress)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    settingsSummary(state),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EstimatePill(state: SignManageUiState) {
    val colors = LocalSignColors.current
    val (label, tint) = when {
        state.selectedIds.isEmpty() -> "请选择贴吧" to MaterialTheme.colorScheme.onSurfaceVariant
        state.targetIds.isEmpty() -> "所选均已签到" to colors.success
        else -> "预计 ${formatEstimate(state.estimatedSeconds)}" to colors.glyphStart
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (state.selectedIds.isNotEmpty() && state.targetIds.isNotEmpty()) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

@Composable
private fun SelectionProgressBar(progress: Float) {
    val colors = LocalSignColors.current
    val level = LocalAnimationLevel.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (level == 0) {
            tween(0)
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "selectionProgress",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(colors.ringTrack),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(colors.glyphStart, colors.glyphEnd))),
        )
    }
}

private fun settingsSummary(state: SignManageUiState): String = buildString {
    append("本次签到 ${state.targetIds.size} 个")
    append(" · ")
    append(if (state.randomOrder) "随机顺序" else "固定顺序")
    append(" · ")
    append(state.pace.label)
    append(" · ")
    append(
        "${state.pace.minDelayMs.formatDelaySeconds()}~" +
            "${state.pace.maxDelayMs.formatDelaySeconds()} 秒",
    )
    if (state.restEnabled) append(" · 含休息")
    if (state.skipSigned) append(" · 跳过已签")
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
            if (signed) {
                SignSignedBadge(modifier = Modifier.align(Alignment.BottomEnd))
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
