package com.tiebareader.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.design.theme.MotionTokens
import com.tiebareader.app.feature.account.FollowScreen
import com.tiebareader.app.feature.account.MeScreen
import com.tiebareader.app.feature.home.HomeScreen
import com.tiebareader.app.feature.messages.MessagesScreen
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private const val MinPageScale = 0.98f
private const val MinPageAlpha = 0.94f
private const val HomeReturnDuration = 160

internal val TabSwitchAnimationSpec = tween<Float>(
    durationMillis = MotionTokens.SLOW,
    easing = FastOutSlowInEasing,
)

@Composable
fun MainTabsScreen(
    pagerState: PagerState,
    onOpenSearch: () -> Unit,
    onOpenThread: (Long, Long?) -> Unit,
    onOpenMessageThread: (Long, ULong?) -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenUser: (Long, String) -> Unit,
    onOpenMedia: () -> Unit,
    onLogin: () -> Unit,
    onOpenSign: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenBlocks: () -> Unit,
    onOpenProfile: (Long, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animationLevel = LocalAnimationLevel.current
    val motionEnabled = animationLevel > 0
    val cardMotion = animationLevel > 1
    val homeReturnShift = with(LocalDensity.current) { 16.dp.toPx() }
    val homeReturnProgress = remember { Animatable(1f) }

    BackHandler(enabled = pagerState.currentPage != 0) {
        scope.launch {
            pagerState.scrollToPage(0)
            if (motionEnabled) {
                homeReturnProgress.snapTo(0f)
                homeReturnProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = HomeReturnDuration,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = homeReturnProgress.value
                translationX = -homeReturnShift * (1f - homeReturnProgress.value)
            },
        beyondViewportPageCount = 1,
    ) { page ->
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (cardMotion) {
                        Modifier.graphicsLayer {
                            val offset = (
                                pagerState.currentPage - page + pagerState.currentPageOffsetFraction
                                ).absoluteValue.coerceIn(0f, 1f)
                            val scale = 1f - (1f - MinPageScale) * offset
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - (1f - MinPageAlpha) * offset
                            transformOrigin = TransformOrigin(0.5f, 0.35f)
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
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
