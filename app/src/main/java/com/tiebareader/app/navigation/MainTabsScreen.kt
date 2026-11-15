package com.tiebareader.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.design.theme.LocalTabVisible
import com.tiebareader.app.core.design.theme.MotionTokens
import com.tiebareader.app.feature.account.FollowScreen
import com.tiebareader.app.feature.account.MeScreen
import com.tiebareader.app.feature.home.HomeScreen
import com.tiebareader.app.feature.messages.MessagesScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private const val MinPageScale = 0.98f
private const val MinPageAlpha = 0.94f

internal val TabSwitchAnimationSpec = tween<Float>(
    durationMillis = MotionTokens.SLOW,
    easing = FastOutSlowInEasing,
)

@Stable
class MainTabsState(
    val pagerState: PagerState,
    private val scope: CoroutineScope,
) {
    val jumpProgress = Animatable(1f)
    var jumpDirection by mutableFloatStateOf(-1f)
        private set
    var jumpTargetPage by mutableIntStateOf(-1)
        private set

    private var switchJob: Job? = null

    fun select(targetPage: Int, animationLevel: Int) {
        val current = pagerState.currentPage
        if (targetPage == current && jumpProgress.value >= 1f) return
        switchJob?.cancel()
        switchJob = scope.launch {
            val motionEnabled = animationLevel > 0
            when {
                !motionEnabled -> {
                    jumpTargetPage = -1
                    jumpProgress.snapTo(1f)
                    pagerState.scrollToPage(targetPage)
                }
                (targetPage - current).absoluteValue == 1 && jumpProgress.value >= 1f -> {
                    jumpTargetPage = -1
                    pagerState.animateScrollToPage(targetPage, animationSpec = TabSwitchAnimationSpec)
                }
                else -> {
                    jumpDirection = if (targetPage < current) -1f else 1f
                    jumpTargetPage = targetPage
                    jumpProgress.snapTo(0f)
                    pagerState.scrollToPage(targetPage)
                    try {
                        jumpProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = MotionTokens.STANDARD,
                                easing = FastOutSlowInEasing,
                            ),
                        )
                    } finally {
                        if (jumpTargetPage == targetPage) {
                            jumpTargetPage = -1
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun rememberMainTabsState(pageCount: Int): MainTabsState {
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    return remember(pagerState, scope) { MainTabsState(pagerState, scope) }
}

@Composable
fun MainTabsScreen(
    tabsState: MainTabsState,
    onOpenSearch: () -> Unit,
    onOpenThread: (Long, Long?) -> Unit,
    onOpenMessageThread: (Long, ULong?) -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenMedia: () -> Unit,
    onLogin: () -> Unit,
    onOpenSign: () -> Unit,
    onOpenSignRun: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenBlocks: () -> Unit,
    onOpenProfile: (Long, String) -> Unit,
) {
    val pagerState = tabsState.pagerState
    val animationLevel = LocalAnimationLevel.current
    val directionalMotion = animationLevel > 1
    val cardMotion = animationLevel > 1
    val jumpShiftPx = with(LocalDensity.current) { 20.dp.toPx() }

    BackHandler(enabled = pagerState.currentPage != 0) {
        tabsState.select(0, animationLevel)
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = (pagerState.pageCount - 1).coerceAtLeast(1),
    ) { page ->
        val pageVisible by remember(pagerState, page) {
            derivedStateOf {
                pagerState.currentPage == page ||
                    pagerState.targetPage == page ||
                    (pagerState.isScrollInProgress &&
                        (pagerState.currentPage - page + pagerState.currentPageOffsetFraction).absoluteValue < 1f)
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = tabsState.jumpProgress.value
                    if (tabsState.jumpTargetPage == page && p < 1f) {
                        alpha = p
                        translationX = if (directionalMotion) {
                            tabsState.jumpDirection * jumpShiftPx * (1f - p)
                        } else {
                            0f
                        }
                        scaleX = 1f
                        scaleY = 1f
                    } else if (cardMotion) {
                        val offset = (
                            pagerState.currentPage - page + pagerState.currentPageOffsetFraction
                            ).absoluteValue.coerceIn(0f, 1f)
                        if (offset > 0.001f) {
                            val scale = 1f - (1f - MinPageScale) * offset
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - (1f - MinPageAlpha) * offset
                            transformOrigin = TransformOrigin(0.5f, 0.35f)
                        } else {
                            scaleX = 1f
                            scaleY = 1f
                            alpha = 1f
                        }
                        translationX = 0f
                    } else {
                        scaleX = 1f
                        scaleY = 1f
                        alpha = 1f
                        translationX = 0f
                    }
                },
        ) {
            CompositionLocalProvider(LocalTabVisible provides pageVisible) {
                when (page) {
                    0 -> HomeScreen(
                        onOpenSearch = onOpenSearch,
                        onOpenThread = onOpenThread,
                        onOpenForum = onOpenForum,
                        onOpenUser = onOpenUser,
                        onOpenMedia = onOpenMedia,
                    )
                    1 -> FollowScreen(
                        onLogin = onLogin,
                        onOpenForum = onOpenForum,
                        onOpenUser = onOpenUser,
                        onOpenSign = onOpenSign,
                        onOpenSignRun = onOpenSignRun,
                    )
                    2 -> MessagesScreen(
                        onLogin = onLogin,
                        onOpenThread = onOpenMessageThread,
                    )
                    3 -> MeScreen(
                        onLogin = onLogin,
                        onOpenSettings = onOpenSettings,
                        onOpenHistory = onOpenHistory,
                        onOpenFavorites = onOpenFavorites,
                        onOpenBlocks = onOpenBlocks,
                        onOpenProfile = onOpenProfile,
                    )
                }
            }
        }
    }
}
