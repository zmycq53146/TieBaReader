package com.tiebalite.app.feature.sign

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.design.component.EmptyState
import com.tiebalite.app.core.design.component.LoadingDots
import com.tiebalite.app.core.design.theme.LocalAnimationLevel
import com.tiebalite.app.core.model.SignPace
import com.tiebalite.app.navigation.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignRunScreen(
    ids: List<Long>,
    randomOrder: Boolean,
    skipSigned: Boolean,
    pace: SignPace,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: SignRunViewModel = appViewModel(key = "sign-run-${ids.hashCode()}-$randomOrder-$skipSigned-${pace.name}") {
        SignRunViewModel(it, ids, randomOrder, skipSigned, pace)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showStopConfirm by remember { mutableStateOf(false) }
    var exitAfterStop by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    BackHandler(enabled = state.isRunning) {
        exitAfterStop = true
        showStopConfirm = true
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("签到") },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.isRunning) {
                                exitAfterStop = true
                                showStopConfirm = true
                            } else {
                                onBack()
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (state.isRunning) {
                        TextButton(
                            onClick = {
                                exitAfterStop = false
                                showStopConfirm = true
                            },
                        ) { Text("停止") }
                    }
                },
            )
        },
        bottomBar = { RunBottomBar(state, vm::pause, vm::resume, vm::retryFailed, onBack) },
    ) { padding ->
        when {
            state.phase == SignPhase.LOADING -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LoadingDots()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "正在准备签到…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            state.items.isEmpty() -> if (state.error != null) {
                EmptyState(
                    title = "加载失败",
                    message = state.error.orEmpty(),
                    modifier = Modifier.fillMaxSize().padding(padding),
                    actionLabel = "重试",
                    onAction = vm::prepare,
                )
            } else {
                EmptyState(
                    title = "无需签到",
                    message = "没有需要签到的贴吧。",
                    modifier = Modifier.fillMaxSize().padding(padding),
                    actionLabel = "返回",
                    onAction = onBack,
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "progress") { ProgressCard(state, pace) }
                item(key = "grid") {
                    SignForumGrid(state.items, minCellSize = 78.dp) { item ->
                        SignRunForumCell(
                            item = item,
                            canRetry = !state.isRunning,
                            onRetry = { vm.retryOne(item.forum.id) },
                        )
                    }
                }
            }
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text("停止签到？") },
            text = {
                Text("已签到 ${state.doneCount}/${state.total} 个，未完成的贴吧可以稍后重试。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.stop()
                        showStopConfirm = false
                        if (exitAfterStop) onBack()
                    },
                ) { Text("停止") }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) { Text("继续签到") }
            },
        )
    }
}

@Composable
private fun ProgressCard(state: SignRunUiState, pace: SignPace) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val brush = Brush.horizontalGradient(
        listOf(container, MaterialTheme.colorScheme.secondaryContainer, container),
    )
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(brush)
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "签到进度",
                        style = MaterialTheme.typography.titleSmall,
                        color = onContainer.copy(alpha = 0.8f),
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${(state.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = onContainer,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${state.doneCount}/${state.total} 个",
                            style = MaterialTheme.typography.titleMedium,
                            color = onContainer.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                }
                if (state.phase == SignPhase.SIGNING) {
                    PulsingDot(onContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "签到中",
                        style = MaterialTheme.typography.labelLarge,
                        color = onContainer,
                    )
                } else if (state.phase == SignPhase.PAUSED) {
                    Text(
                        "已暂停",
                        style = MaterialTheme.typography.labelLarge,
                        color = onContainer,
                    )
                }
            }
            SignProgressBar(state.progress)
            Text(
                text = statusLine(state),
                style = MaterialTheme.typography.bodyMedium,
                color = onContainer.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                StatChip("成功", state.successCount, onContainer, onContainer.copy(alpha = 0.7f))
                StatChip("已签", state.alreadyCount, onContainer, onContainer.copy(alpha = 0.7f))
                StatChip(
                    "失败",
                    state.failedCount,
                    MaterialTheme.colorScheme.error,
                    onContainer.copy(alpha = 0.7f),
                )
            }
            Text(
                text = "节奏：${pace.label}（间隔约 " +
                    "${pace.minDelayMs.formatDelaySeconds()}~${pace.maxDelayMs.formatDelaySeconds()} 秒）",
                style = MaterialTheme.typography.labelSmall,
                color = onContainer.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun SignProgressBar(progress: Float) {
    val level = LocalAnimationLevel.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "signProgress",
    )
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(shape),
        ) {
            if (level == 0) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary),
                )
            } else {
                val stripe = with(LocalDensity.current) { 12.dp.toPx() }
                val span = stripe * 2f
                val transition = rememberInfiniteTransition(label = "signBar")
                val shift by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1200, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "shift",
                )
                val brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary,
                        MaterialTheme.colorScheme.primary,
                    ),
                    start = Offset(-shift * span, 0f),
                    end = Offset(-shift * span + stripe, stripe),
                    tileMode = TileMode.Repeated,
                )
                Box(Modifier.fillMaxSize().background(brush))
            }
        }
    }
}

@Composable
private fun PulsingDot(color: Color) {
    val level = LocalAnimationLevel.current
    val alpha = if (level == 0) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "pulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "alpha",
        ).value
    }
    Box(
        Modifier
            .size(12.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun StatChip(label: String, value: Int, valueColor: Color, labelColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = labelColor)
    }
}

@Composable
private fun SignRunForumCell(
    item: SignForumItem,
    canRetry: Boolean,
    onRetry: () -> Unit,
) {
    val level = LocalAnimationLevel.current
    val isSigning = item.status == SignStatus.SIGNING
    val pulseAlpha = if (level == 0) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "ringPulse")
        transition.animateFloat(
            initialValue = 0.5f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ringAlpha",
        ).value
    }
    val ringColor = when (item.status) {
        SignStatus.PENDING -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        SignStatus.SIGNING -> MaterialTheme.colorScheme.primary
        SignStatus.SUCCESS, SignStatus.ALREADY -> SignSignedGreen.copy(alpha = 0.85f)
        SignStatus.FAILED -> MaterialTheme.colorScheme.error
    }
    val statusColor = when (item.status) {
        SignStatus.SUCCESS, SignStatus.ALREADY -> SignSignedGreen
        SignStatus.SIGNING -> MaterialTheme.colorScheme.primary
        SignStatus.FAILED -> MaterialTheme.colorScheme.error
        SignStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val clickable = item.status == SignStatus.FAILED && canRetry
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(if (clickable) Modifier.clickable(onClick = onRetry) else Modifier)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.alpha(if (item.status == SignStatus.PENDING) 0.9f else 1f)) {
                SignAvatarCircle(item.forum, 56.dp)
            }
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (item.status == SignStatus.PENDING) 1.5.dp else 2.5.dp,
                        color = if (isSigning) ringColor.copy(alpha = pulseAlpha) else ringColor,
                        shape = CircleShape,
                    ),
            )
            when (item.status) {
                SignStatus.SIGNING -> Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
                SignStatus.SUCCESS -> SignAvatarBadge(
                    icon = Icons.Outlined.Check,
                    background = SignSignedGreen,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                SignStatus.ALREADY -> SignSignedBadge(
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
                SignStatus.FAILED -> SignAvatarBadge(
                    icon = Icons.Outlined.Close,
                    background = MaterialTheme.colorScheme.error,
                    tint = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                SignStatus.PENDING -> Unit
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            item.forum.title,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            statusText(item.status),
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RunBottomBar(
    state: SignRunUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetryFailed: () -> Unit,
    onBack: () -> Unit,
) {
    when (state.phase) {
        SignPhase.LOADING -> Unit
        SignPhase.SIGNING, SignPhase.PAUSED -> Surface(shadowElevation = 8.dp) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Button(
                    onClick = if (state.phase == SignPhase.PAUSED) onResume else onPause,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.phase == SignPhase.PAUSED) "继续" else "暂停")
                }
            }
        }
        SignPhase.DONE -> Surface(shadowElevation = 8.dp) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.failedCount > 0) {
                    OutlinedButton(
                        onClick = onRetryFailed,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("重试失败项 (${state.failedCount})")
                    }
                }
                Button(onClick = onBack, modifier = Modifier.weight(1f)) { Text("完成") }
            }
        }
    }
}

private fun statusLine(state: SignRunUiState): String = when (state.phase) {
    SignPhase.LOADING -> "正在准备签到…"
    SignPhase.PAUSED -> "已暂停，点击下方继续"
    SignPhase.SIGNING -> when {
        state.nextDelaySeconds > 0 -> "${state.nextDelaySeconds} 秒后签到下一个"
        state.currentName != null -> "正在签到：${state.currentName}"
        else -> "准备中…"
    }
    SignPhase.DONE -> if (state.failedCount > 0) {
        "已完成，${state.failedCount} 个签到失败"
    } else {
        "全部完成"
    }
}

private fun statusText(status: SignStatus): String = when (status) {
    SignStatus.PENDING -> "等待中"
    SignStatus.SIGNING -> "签到中…"
    SignStatus.SUCCESS -> "签到成功"
    SignStatus.ALREADY -> "今日已签到"
    SignStatus.FAILED -> "签到失败"
}
