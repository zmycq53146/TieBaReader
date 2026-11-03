package com.tiebalite.app.feature.sign

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.design.component.EmptyState
import com.tiebalite.app.core.design.component.LoadingDots
import com.tiebalite.app.core.design.theme.LocalAnimationLevel
import com.tiebalite.app.core.design.theme.LocalSignColors
import com.tiebalite.app.core.model.SignPace
import com.tiebalite.app.navigation.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignRunScreen(
    ids: List<Long>,
    randomOrder: Boolean,
    skipSigned: Boolean,
    pace: SignPace,
    restEnabled: Boolean,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val vm: SignRunViewModel = appViewModel(
        key = "sign-run-${ids.hashCode()}-$randomOrder-$skipSigned-${pace.name}-$restEnabled",
    ) {
        SignRunViewModel(it, ids, randomOrder, skipSigned, pace, restEnabled)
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
                item(key = "progress") { ProgressCard(state, pace, restEnabled) }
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
private fun ProgressCard(state: SignRunUiState, pace: SignPace, restEnabled: Boolean) {
    val colors = LocalSignColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.cardTop, colors.cardBottom)))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f), shape)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(210.dp)
                .background(Brush.radialGradient(listOf(colors.orbGlow, Color.Transparent))),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "签到进度",
                    style = MaterialTheme.typography.titleSmall,
                    color = onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                StatusBadge(state.phase)
            }

            Spacer(Modifier.height(2.dp))
            SignCooldownOrb(
                phase = state.phase,
                cooldownProgress = state.cooldownProgress,
                forum = state.activeForum,
                isCoolingDown = state.nextDelayTotalMs > 0L,
            )
            Spacer(Modifier.height(2.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${(state.progress * 100).toInt()}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                )
                Text(
                    "%",
                    style = MaterialTheme.typography.titleMedium,
                    color = onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "${state.doneCount}/${state.total} 个",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            SignProgressBar(state.progress, sheenActive = state.phase == SignPhase.SIGNING)
            StatusLine(state)

            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                StatChip("成功", state.successCount, colors.success, onSurfaceVariant)
                StatChip("已签", state.alreadyCount, colors.successSoft, onSurfaceVariant)
                StatChip("失败", state.failedCount, MaterialTheme.colorScheme.error, onSurfaceVariant)
            }

            Text(
                text = "节奏：${pace.label}（间隔约 " +
                    "${pace.minDelayMs.formatDelaySeconds()}~${pace.maxDelayMs.formatDelaySeconds()} 秒" +
                    (if (restEnabled) "，每 ${pace.restEvery} 个休息" else "") + "）",
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun StatusBadge(phase: SignPhase) {
    val colors = LocalSignColors.current
    val (label, color) = when (phase) {
        SignPhase.SIGNING -> "签到中" to colors.ringMid
        SignPhase.PAUSED -> "已暂停" to MaterialTheme.colorScheme.onSurfaceVariant
        SignPhase.DONE -> "已完成" to colors.success
        SignPhase.LOADING -> "准备中" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (phase == SignPhase.SIGNING) {
            PulsingDot(color, size = 7.dp)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun StatusLine(state: SignRunUiState) {
    val text = statusLine(state)
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val level = LocalAnimationLevel.current
    if (level == 0) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    } else {
        AnimatedContent(
            targetState = statusKey(state),
            transitionSpec = {
                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 3 }) togetherWith
                    fadeOut(tween(140))
            },
            label = "statusLine",
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SignProgressBar(progress: Float, sheenActive: Boolean) {
    val level = LocalAnimationLevel.current
    val colors = LocalSignColors.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "signProgress",
    )
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .fillMaxWidth()
            .height(18.dp)
            .clip(shape)
            .background(colors.progressTrack),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(shape),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(listOf(colors.progressStart, colors.progressEnd)),
                    ),
            )
            if (level > 0 && sheenActive) {
                val shift = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    while (true) {
                        shift.snapTo(0f)
                        shift.animateTo(1f, tween(2000, easing = LinearEasing))
                    }
                }
                Canvas(Modifier.matchParentSize()) {
                    val band = size.width * 0.5f
                    val startX = -band + (size.width + band) * shift.value
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                colors.progressHighlight.copy(alpha = 0.45f),
                                Color.Transparent,
                            ),
                            startX = startX,
                            endX = startX + band,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PulsingDot(color: Color, size: Dp = 12.dp) {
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
            .size(size)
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
    val colors = LocalSignColors.current
    val isSigning = item.status == SignStatus.SIGNING
    val pulseAlpha = if (level == 0) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "ringPulse")
        transition.animateFloat(
            initialValue = 0.5f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ringAlpha",
        ).value
    }
    val ringColor = when (item.status) {
        SignStatus.PENDING -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        SignStatus.SIGNING -> colors.ringMid
        SignStatus.SUCCESS, SignStatus.ALREADY -> colors.success.copy(alpha = 0.85f)
        SignStatus.FAILED -> MaterialTheme.colorScheme.error
    }
    val statusColor = when (item.status) {
        SignStatus.SUCCESS, SignStatus.ALREADY -> colors.success
        SignStatus.SIGNING -> colors.ringMid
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
                        .background(colors.ringMid),
                )
                SignStatus.SUCCESS -> SignAvatarBadge(
                    icon = Icons.Outlined.Check,
                    background = colors.success,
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

private fun statusKey(state: SignRunUiState): String = when (state.phase) {
    SignPhase.LOADING -> "loading"
    SignPhase.PAUSED -> "paused"
    SignPhase.SIGNING -> when {
        state.nextDelaySeconds > 0 -> "cooldown"
        state.currentName != null -> "signing"
        else -> "preparing"
    }
    SignPhase.DONE -> if (state.failedCount > 0) "done-failed" else "done-ok"
}

private fun statusLine(state: SignRunUiState): String = when (state.phase) {
    SignPhase.LOADING -> "正在准备签到…"
    SignPhase.PAUSED -> "已暂停，点击下方继续"
    SignPhase.SIGNING -> when {
        state.nextDelaySeconds > 0 -> state.items
            .firstOrNull { it.status == SignStatus.PENDING }
            ?.let { "${state.nextDelaySeconds} 秒后签到：${it.forum.title}" }
            ?: "${state.nextDelaySeconds} 秒后签到下一个"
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
