package com.tiebareader.app.core.design.component

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.design.theme.LocalHapticsEnabled
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ANIMATED_SCROLL_MAX_ITEMS = 30

private interface ScrollTopListState {
    val firstVisibleItemIndex: Int
    val firstVisibleItemScrollOffset: Int
    val isScrollInProgress: Boolean
    suspend fun scrollToItem(index: Int)
    suspend fun animateScrollToItem(index: Int)
}

private class LazyListScrollTopState(
    private val state: LazyListState,
) : ScrollTopListState {
    override val firstVisibleItemIndex: Int get() = state.firstVisibleItemIndex
    override val firstVisibleItemScrollOffset: Int get() = state.firstVisibleItemScrollOffset
    override val isScrollInProgress: Boolean get() = state.isScrollInProgress
    override suspend fun scrollToItem(index: Int) = state.scrollToItem(index)
    override suspend fun animateScrollToItem(index: Int) = state.animateScrollToItem(index)
}

private class LazyStaggeredScrollTopState(
    private val state: LazyStaggeredGridState,
) : ScrollTopListState {
    override val firstVisibleItemIndex: Int get() = state.firstVisibleItemIndex
    override val firstVisibleItemScrollOffset: Int get() = state.firstVisibleItemScrollOffset
    override val isScrollInProgress: Boolean get() = state.isScrollInProgress
    override suspend fun scrollToItem(index: Int) = state.scrollToItem(index)
    override suspend fun animateScrollToItem(index: Int) = state.animateScrollToItem(index)
}

private suspend fun ScrollTopListState.smartScrollToTop() {
    if (firstVisibleItemIndex >= ANIMATED_SCROLL_MAX_ITEMS) {
        scrollToItem(0)
    } else {
        animateScrollToItem(0)
    }
}

suspend fun LazyListState.smartScrollToTop() = LazyListScrollTopState(this).smartScrollToTop()

suspend fun LazyStaggeredGridState.smartScrollToTop() =
    LazyStaggeredScrollTopState(this).smartScrollToTop()

@Stable
class ScrollToTopState internal constructor() {
    internal var returningToTop by mutableStateOf(false)
        private set
    internal var suppressShow by mutableStateOf(false)
        private set

    internal fun onReturnStarted() {
        returningToTop = true
        suppressShow = true
    }

    internal fun onReturnFinished() {
        returningToTop = false
    }

    internal fun onScrollIdle() {
        suppressShow = false
    }
}

@Composable
fun rememberScrollToTopState(): ScrollToTopState = remember { ScrollToTopState() }

@Composable
private fun rememberLightHaptic(): () -> Unit {
    val enabled = LocalHapticsEnabled.current
    val view = LocalView.current
    return remember(enabled, view) {
        {
            if (enabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
    }
}

private fun kotlinx.coroutines.CoroutineScope.returnToTop(
    scrollState: ScrollTopListState,
    state: ScrollToTopState,
    haptic: () -> Unit,
) {
    if (state.returningToTop) return
    haptic()
    state.onReturnStarted()
    launch {
        try {
            scrollState.smartScrollToTop()
        } finally {
            state.onReturnFinished()
        }
    }
}

@Composable
fun Modifier.tapToScrollToTop(
    listState: LazyListState,
    state: ScrollToTopState,
    enabled: Boolean = true,
): Modifier {
    val scrollState = remember(listState) { LazyListScrollTopState(listState) }
    return tapToScrollToTop(scrollState, state, enabled)
}

@Composable
fun Modifier.tapToScrollToTop(
    listState: LazyStaggeredGridState,
    state: ScrollToTopState,
    enabled: Boolean = true,
): Modifier {
    val scrollState = remember(listState) { LazyStaggeredScrollTopState(listState) }
    return tapToScrollToTop(scrollState, state, enabled)
}

@Composable
private fun Modifier.tapToScrollToTop(
    scrollState: ScrollTopListState,
    state: ScrollToTopState,
    enabled: Boolean,
): Modifier {
    val scope = rememberCoroutineScope()
    val haptic = rememberLightHaptic()
    return this.pointerInput(scrollState, state, enabled) {
        if (!enabled) return@pointerInput
        detectTapGestures {
            if (state.returningToTop) return@detectTapGestures
            if (scrollState.firstVisibleItemIndex > 0 || scrollState.firstVisibleItemScrollOffset > 0) {
                scope.returnToTop(scrollState, state, haptic)
            }
        }
    }
}

private data class ScrollSample(
    val index: Int,
    val offset: Int,
    val scrolling: Boolean,
)

@Composable
fun ScrollToTopFab(
    listState: LazyListState,
    state: ScrollToTopState,
    modifier: Modifier = Modifier,
    awayFromTopThreshold: Dp = 200.dp,
    hideDelayMillis: Long = 1000L,
) {
    val scrollState = remember(listState) { LazyListScrollTopState(listState) }
    ScrollToTopFab(scrollState, state, modifier, awayFromTopThreshold, hideDelayMillis)
}

@Composable
fun ScrollToTopFab(
    listState: LazyStaggeredGridState,
    state: ScrollToTopState,
    modifier: Modifier = Modifier,
    awayFromTopThreshold: Dp = 200.dp,
    hideDelayMillis: Long = 1000L,
) {
    val scrollState = remember(listState) { LazyStaggeredScrollTopState(listState) }
    ScrollToTopFab(scrollState, state, modifier, awayFromTopThreshold, hideDelayMillis)
}

@Composable
private fun ScrollToTopFab(
    scrollState: ScrollTopListState,
    state: ScrollToTopState,
    modifier: Modifier = Modifier,
    awayFromTopThreshold: Dp = 200.dp,
    hideDelayMillis: Long = 1000L,
) {
    val scope = rememberCoroutineScope()
    val haptic = rememberLightHaptic()
    val animationLevel = LocalAnimationLevel.current
    val density = LocalDensity.current
    val thresholdPx = with(density) { awayFromTopThreshold.toPx() }
    val hysteresisPx = with(density) { 16.dp.toPx() }
    var visible by remember(scrollState) { mutableStateOf(false) }

    LaunchedEffect(state) {
        snapshotFlow { state.returningToTop }.collect { returning ->
            if (returning) visible = false
        }
    }

    LaunchedEffect(scrollState, state, thresholdPx, hysteresisPx, hideDelayMillis) {
        coroutineScope {
            var lastIndex = scrollState.firstVisibleItemIndex
            var lastOffset = scrollState.firstVisibleItemScrollOffset
            var accumulated = 0f
            var hideJob: Job? = null
            val indexStep = hysteresisPx * 4f
            snapshotFlow {
                ScrollSample(
                    index = scrollState.firstVisibleItemIndex,
                    offset = scrollState.firstVisibleItemScrollOffset,
                    scrolling = scrollState.isScrollInProgress,
                )
            }.collect { sample ->
                if (!sample.scrolling) state.onScrollIdle()
                val moved = sample.index != lastIndex || sample.offset != lastOffset
                if (moved) {
                    val delta = when {
                        sample.index > lastIndex -> indexStep
                        sample.index < lastIndex -> -indexStep
                        else -> (sample.offset - lastOffset).toFloat()
                    }
                    lastIndex = sample.index
                    lastOffset = sample.offset
                    if (state.returningToTop || state.suppressShow) {
                        accumulated = 0f
                    } else {
                        accumulated = (accumulated + delta)
                            .coerceIn(-indexStep, indexStep)
                        val awayFromTop = sample.index > 0 || sample.offset > thresholdPx
                        when {
                            !awayFromTop -> {
                                accumulated = 0f
                                hideJob?.cancel()
                                hideJob = null
                                visible = false
                            }
                            sample.scrolling && accumulated <= -hysteresisPx -> {
                                accumulated = 0f
                                hideJob?.cancel()
                                hideJob = null
                                visible = true
                            }
                            accumulated >= hysteresisPx -> {
                                accumulated = 0f
                                hideJob?.cancel()
                                hideJob = null
                                visible = false
                            }
                        }
                    }
                }
                if (!sample.scrolling && visible) {
                    hideJob?.cancel()
                    hideJob = launch {
                        delay(hideDelayMillis)
                        visible = false
                    }
                }
            }
        }
    }

    val enterMs = if (animationLevel == 0) 0 else 200
    val exitMs = if (animationLevel == 0) 0 else 250

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(enterMs)) +
            scaleIn(animationSpec = tween(enterMs), initialScale = 0.85f) +
            slideInVertically(animationSpec = tween(enterMs)) { it / 2 },
        exit = fadeOut(tween(exitMs)) +
            scaleOut(animationSpec = tween(exitMs), targetScale = 0.85f) +
            slideOutVertically(animationSpec = tween(exitMs)) { it / 2 },
    ) {
        FloatingActionButton(
            onClick = {
                visible = false
                scope.returnToTop(scrollState, state, haptic)
            },
            modifier = Modifier.size(48.dp),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = "回到顶部",
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
