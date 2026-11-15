package com.tiebareader.app.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.design.theme.LocalSignColors
import com.tiebareader.app.core.design.theme.MotionTokens
import com.tiebareader.app.feature.account.LoginScreen
import com.tiebareader.app.feature.account.UserProfileScreen
import com.tiebareader.app.feature.forum.ComposerScreen
import com.tiebareader.app.feature.forum.ForumScreen
import com.tiebareader.app.feature.history.BlocksScreen
import com.tiebareader.app.feature.history.FavoritesScreen
import com.tiebareader.app.feature.history.HistoryScreen
import com.tiebareader.app.feature.media.MediaViewerScreen
import com.tiebareader.app.feature.search.SearchScreen
import com.tiebareader.app.feature.settings.SettingsScreen
import com.tiebareader.app.feature.sign.SignManageScreen
import com.tiebareader.app.feature.sign.SignPhase
import com.tiebareader.app.feature.sign.SignRunScreen
import com.tiebareader.app.feature.sign.SignRunUiState
import com.tiebareader.app.feature.thread.SubpostsScreen
import com.tiebareader.app.feature.thread.ThreadScreen

object Routes {
    const val MAIN = "main"
    const val SEARCH = "search?forum={forum}"
    const val FORUM = "forum/{name}"
    const val THREAD = "thread/{id}?forumId={forumId}&postId={postId}&page={page}&floor={floor}"
    const val SUBPOSTS = "subposts/{threadId}/{postId}/{forumId}?forumName={forumName}"
    const val USER = "user/{id}?name={name}"
    const val MEDIA = "media"
    const val LOGIN = "login"
    const val HISTORY = "history"
    const val FAVORITES = "favorites"
    const val BLOCKS = "blocks"
    const val SETTINGS = "settings"
    const val COMPOSER = "composer/{forumId}?forumName={forumName}"
    const val SIGN_MANAGE = "sign/manage"
    const val SIGN_RUN = "sign/run"
}

private val hiddenBannerRoutes = setOf(
    Routes.SIGN_RUN,
    Routes.SIGN_MANAGE,
    Routes.MEDIA,
    Routes.LOGIN,
)

private data class Tab(
    val label: String,
    val icon: ImageVector,
)

private val tabs = listOf(
    Tab("首页", Icons.Outlined.Home),
    Tab("关注", Icons.Outlined.Groups),
    Tab("消息", Icons.Outlined.ChatBubbleOutline),
    Tab("我的", Icons.Outlined.PersonOutline),
)

fun threadRoute(
    id: Long,
    forumId: Long? = null,
    postId: ULong? = null,
    page: Int? = null,
    floor: Int? = null,
): String =
    "thread/$id?forumId=${forumId ?: -1}&postId=${postId?.toString().orEmpty()}&page=${page ?: 0}&floor=${floor ?: 0}"

fun forumRoute(name: String): String = "forum/${Uri.encode(name)}"
fun userRoute(id: Long, name: String): String = "user/$id?name=${Uri.encode(name)}"
fun searchRoute(forum: String? = null): String = "search?forum=${Uri.encode(forum.orEmpty())}"
fun composerRoute(forumId: Long, forumName: String): String =
    "composer/$forumId?forumName=${Uri.encode(forumName)}"

fun subpostsRoute(threadId: Long, postId: ULong, forumId: Long, forumName: String): String =
    "subposts/$threadId/$postId/$forumId?forumName=${Uri.encode(forumName)}"

@Composable
fun AppNavHost(
    initialDeepLink: String? = null,
    openSignRunSeq: Int = 0,
) {
    val app = LocalContext.current.applicationContext as TiebaApplication
    val signController = app.container.signTaskController
    val signTaskState by signController.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val showBottomBar = route == Routes.MAIN
    val showSignBanner = (signTaskState.isRunning || signTaskState.hasUnreadResult) && route !in hiddenBannerRoutes
    val animationLevel = LocalAnimationLevel.current
    val motionEnabled = animationLevel > 0
    val directionalMotion = animationLevel > 1
    val easing = FastOutSlowInEasing
    val fadeInSpec = tween<Float>(200, easing = easing)
    val fadeOutSpec = tween<Float>(200, easing = easing)
    val slideInSpec = tween<IntOffset>(300, easing = easing)
    val slideOutSpec = tween<IntOffset>(300, easing = easing)
    val tabsState = rememberMainTabsState(pageCount = tabs.size)
    val selectTab: (Int) -> Unit = { index ->
        tabsState.select(index, animationLevel)
    }

    val enterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when {
            !motionEnabled -> EnterTransition.None
            !directionalMotion -> fadeIn(fadeInSpec)
            else -> fadeIn(fadeInSpec) + slideInHorizontally(slideInSpec) { it / 5 }
        }
    }
    val exitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when {
            !motionEnabled -> ExitTransition.None
            !directionalMotion -> fadeOut(fadeOutSpec)
            else -> fadeOut(fadeOutSpec) + slideOutHorizontally(slideOutSpec) { -it / 10 }
        }
    }
    val popEnterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when {
            !motionEnabled -> EnterTransition.None
            directionalMotion -> fadeIn(fadeInSpec) + slideInHorizontally(slideInSpec) { -it / 10 }
            else -> fadeIn(fadeInSpec)
        }
    }
    val popExitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when {
            !motionEnabled -> ExitTransition.None
            directionalMotion -> fadeOut(fadeOutSpec) + slideOutHorizontally(slideOutSpec) { it / 5 }
            else -> fadeOut(fadeOutSpec)
        }
    }
    val barEnterTransition = if (!motionEnabled) EnterTransition.None else
        expandVertically(
            expandFrom = Alignment.Bottom,
            animationSpec = tween(MotionTokens.STANDARD, easing = easing),
        ) + fadeIn(fadeInSpec)
    val barExitTransition = if (!motionEnabled) ExitTransition.None else
        shrinkVertically(
            shrinkTowards = Alignment.Bottom,
            animationSpec = tween(MotionTokens.FAST, easing = easing),
        ) + fadeOut(fadeOutSpec)
    val railEnterTransition = if (!motionEnabled) EnterTransition.None else
        expandHorizontally(
            expandFrom = Alignment.Start,
            animationSpec = tween(MotionTokens.STANDARD, easing = easing),
        ) + fadeIn(fadeInSpec)
    val railExitTransition = if (!motionEnabled) ExitTransition.None else
        shrinkHorizontally(
            shrinkTowards = Alignment.Start,
            animationSpec = tween(MotionTokens.FAST, easing = easing),
        ) + fadeOut(fadeOutSpec)

    LaunchedEffect(initialDeepLink) {
        initialDeepLink?.let { link ->
            extractThreadId(link)?.let { id ->
                navController.navigate(threadRoute(id)) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(openSignRunSeq) {
        if (openSignRunSeq > 0) {
            navController.navigate(Routes.SIGN_RUN) {
                launchSingleTop = true
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= Adaptive.RailBreakpoint
        Scaffold(
            bottomBar = {
                val willShowNavBar = !useRail && showBottomBar
                Column(Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = showSignBanner,
                        enter = barEnterTransition,
                        exit = barExitTransition,
                    ) {
                        SignStatusBanner(
                            state = signTaskState,
                            applyNavigationBarPadding = !willShowNavBar,
                            onOpen = {
                                navController.navigate(Routes.SIGN_RUN) {
                                    launchSingleTop = true
                                }
                            },
                            onPause = signController::pause,
                            onResume = signController::resume,
                            onDismissResult = signController::dismissUnreadResult,
                        )
                    }
                    AnimatedVisibility(
                        visible = willShowNavBar,
                        enter = barEnterTransition,
                        exit = barExitTransition,
                    ) {
                        val bottomInset = with(LocalDensity.current) {
                            WindowInsets.navigationBars.getBottom(this).toDp()
                        }
                        NavigationBar(
                            modifier = Modifier.height(Adaptive.BottomBarHeight + bottomInset),
                            windowInsets = WindowInsets(0, 0, 0, 0),
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                val selected = tabsState.pagerState.targetPage == index
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectTab(index) },
                                    icon = { AnimatedTabIcon(tab, selected) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding),
            ) {
                AnimatedVisibility(
                    visible = useRail && showBottomBar,
                    enter = railEnterTransition,
                    exit = railExitTransition,
                ) {
                    NavigationRail {
                        tabs.forEachIndexed { index, tab ->
                            val selected = tabsState.pagerState.targetPage == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(index) },
                                icon = { AnimatedTabIcon(tab, selected) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
                NavHost(
                    navController = navController,
                    startDestination = Routes.MAIN,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    enterTransition = enterTransition,
                    exitTransition = exitTransition,
                    popEnterTransition = popEnterTransition,
                    popExitTransition = popExitTransition,
                    sizeTransform = { null },
                ) {
            composable(Routes.MAIN) {
                MainTabsScreen(
                    tabsState = tabsState,
                    onOpenSearch = { navController.navigate(searchRoute()) },
                    onOpenThread = { id, forumId -> navController.navigate(threadRoute(id, forumId)) },
                    onOpenMessageThread = { id, postId ->
                        navController.navigate(threadRoute(id, null, postId))
                    },
                    onOpenForum = { navController.navigate(forumRoute(it)) },
                    onOpenUser = { id, name -> navController.navigate(userRoute(id, name)) },
                    onOpenMedia = { navController.navigate(Routes.MEDIA) },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                    onOpenSign = { navController.navigate(Routes.SIGN_MANAGE) },
                    onOpenSignRun = {
                        navController.navigate(Routes.SIGN_RUN) {
                            launchSingleTop = true
                        }
                    },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenHistory = { navController.navigate(Routes.HISTORY) },
                    onOpenFavorites = { navController.navigate(Routes.FAVORITES) },
                    onOpenBlocks = { navController.navigate(Routes.BLOCKS) },
                    onOpenProfile = { id, name -> navController.navigate(userRoute(id, name)) },
                )
            }
            composable(
                route = Routes.SEARCH,
                arguments = listOf(navArgument("forum") { type = NavType.StringType; defaultValue = "" }),
            ) { entry ->
                SearchScreen(
                    initialForum = entry.arguments?.getString("forum")?.takeIf { it.isNotBlank() },
                    onBack = { navController.popBackStack() },
                    onOpenThread = { id, forumId -> navController.navigate(threadRoute(id, forumId)) },
                    onOpenForum = { navController.navigate(forumRoute(it)) },
                    onOpenUser = { id, name -> navController.navigate(userRoute(id, name)) },
                    onOpenMedia = { navController.navigate(Routes.MEDIA) },
                )
            }
            composable(
                route = Routes.FORUM,
                arguments = listOf(navArgument("name") { type = NavType.StringType }),
            ) { entry ->
                val name = entry.arguments?.getString("name").orEmpty()
                ForumScreen(
                    forumName = name,
                    onBack = { navController.popBackStack() },
                    onOpenSearch = { navController.navigate(searchRoute(it)) },
                    onOpenThread = { id, forumId, postId ->
                        navController.navigate(threadRoute(id, forumId, postId))
                    },
                    onOpenUser = { id, userName -> navController.navigate(userRoute(id, userName)) },
                    onOpenMedia = { navController.navigate(Routes.MEDIA) },
                    onOpenComposer = { id, forumName ->
                        navController.navigate(composerRoute(id, forumName))
                    },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                )
            }
            composable(
                route = Routes.THREAD,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("forumId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("postId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("page") { type = NavType.IntType; defaultValue = 0 },
                    navArgument("floor") { type = NavType.IntType; defaultValue = 0 },
                ),
            ) { entry ->
                val threadId = entry.arguments?.getLong("id") ?: 0L
                val forumId = entry.arguments?.getLong("forumId")?.takeIf { it > 0 }
                val postId = entry.arguments?.getString("postId")?.toULongOrNull()
                val page = entry.arguments?.getInt("page")?.takeIf { it > 0 }
                val floor = entry.arguments?.getInt("floor")?.takeIf { it > 0 }
                ThreadScreen(
                    threadId = threadId,
                    forumId = forumId,
                    initialPostId = postId,
                    initialPage = page,
                    initialFloor = floor,
                    onBack = { navController.popBackStack() },
                    onOpenUser = { id, name -> navController.navigate(userRoute(id, name)) },
                    onOpenForum = { navController.navigate(forumRoute(it)) },
                    onOpenSubposts = { tid, pid, fid, fname ->
                        navController.navigate(subpostsRoute(tid, pid, fid, fname))
                    },
                    onOpenMedia = { navController.navigate(Routes.MEDIA) },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                )
            }
            composable(
                route = Routes.SUBPOSTS,
                arguments = listOf(
                    navArgument("threadId") { type = NavType.LongType },
                    navArgument("postId") { type = NavType.StringType },
                    navArgument("forumId") { type = NavType.LongType },
                    navArgument("forumName") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                val threadId = entry.arguments?.getLong("threadId") ?: 0L
                val postId = entry.arguments?.getString("postId")?.toULongOrNull() ?: 0uL
                val forumId = entry.arguments?.getLong("forumId") ?: 0L
                val forumName = entry.arguments?.getString("forumName").orEmpty()
                SubpostsScreen(
                    threadId = threadId,
                    postId = postId,
                    forumId = forumId,
                    forumName = forumName,
                    onBack = { navController.popBackStack() },
                    onOpenMedia = { navController.navigate(Routes.MEDIA) },
                    onOpenUser = { id, name -> navController.navigate(userRoute(id, name)) },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                )
            }
            composable(
                route = Routes.USER,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("name") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                UserProfileScreen(
                    userId = entry.arguments?.getLong("id") ?: 0L,
                    fallbackName = entry.arguments?.getString("name").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onOpenThread = { id, fid -> navController.navigate(threadRoute(id, fid)) },
                    onOpenForum = { navController.navigate(forumRoute(it)) },
                    onOpenUser = { id, name -> navController.navigate(userRoute(id, name)) },
                    onOpenMedia = { navController.navigate(Routes.MEDIA) },
                )
            }
            composable(Routes.MEDIA) {
                MediaViewerScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.LOGIN) {
                LoginScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.HISTORY) {
                HistoryScreen(
                    onBack = { navController.popBackStack() },
                    onOpenThread = { id, postId, page, floor ->
                        navController.navigate(threadRoute(id, postId = postId, page = page, floor = floor))
                    },
                )
            }
            composable(Routes.FAVORITES) {
                FavoritesScreen(
                    onBack = { navController.popBackStack() },
                    onOpenThread = { navController.navigate(threadRoute(it)) },
                )
            }
            composable(Routes.BLOCKS) {
                BlocksScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                )
            }
            composable(Routes.SIGN_MANAGE) {
                SignManageScreen(
                    onBack = { navController.popBackStack() },
                    onOpenRun = {
                        navController.navigate(Routes.SIGN_RUN) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.SIGN_RUN) {
                SignRunScreen(
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.COMPOSER,
                arguments = listOf(
                    navArgument("forumId") { type = NavType.LongType },
                    navArgument("forumName") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                ComposerScreen(
                    forumId = entry.arguments?.getLong("forumId") ?: 0L,
                    forumName = entry.arguments?.getString("forumName").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                )
            }
                }
            }
        }
    }
}

@Composable
private fun SignStatusBanner(
    state: SignRunUiState,
    applyNavigationBarPadding: Boolean,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDismissResult: () -> Unit,
) {
    val signColors = LocalSignColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (applyNavigationBarPadding) Modifier.navigationBarsPadding() else Modifier),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state.phase) {
                    SignPhase.LOADING, SignPhase.SIGNING -> {
                        if (state.total > 0) {
                            CircularProgressIndicator(
                                progress = { state.progress.coerceIn(0.05f, 1f) },
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.2.dp,
                                color = signColors.ringMid,
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.2.dp,
                                color = signColors.ringMid,
                            )
                        }
                    }
                    SignPhase.PAUSED -> Icon(
                        imageVector = Icons.Outlined.PauseCircleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    SignPhase.DONE -> Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (state.error != null || state.failedCount > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            signColors.success
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(Modifier.weight(1f)) {
                    val title = when (state.phase) {
                        SignPhase.LOADING -> "正在准备后台签到…"
                        SignPhase.PAUSED -> "后台签到已暂停 (${state.doneCount}/${state.total})"
                        SignPhase.SIGNING -> "后台签到中 ${state.doneCount}/${state.total}"
                        SignPhase.DONE -> when {
                            state.error != null -> "后台签到失败"
                            state.failedCount > 0 -> "签到完成：成功 ${state.successCount + state.alreadyCount}，失败 ${state.failedCount}"
                            else -> "后台签到完成 (${state.doneCount}/${state.total})"
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = when (state.phase) {
                        SignPhase.LOADING -> state.accountName?.takeIf { it.isNotBlank() }?.let { "账号：$it" }
                        SignPhase.PAUSED -> "点击查看或继续"
                        SignPhase.SIGNING -> when {
                            state.nextDelaySeconds > 0 -> "${state.nextDelaySeconds}秒后签下一个"
                            state.currentName != null -> "正在签到：${state.currentName}"
                            else -> null
                        }
                        SignPhase.DONE -> state.error ?: state.message ?: "点击查看详情"
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                when (state.phase) {
                    SignPhase.SIGNING -> TextButton(
                        onClick = onPause,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) { Text("暂停") }
                    SignPhase.PAUSED -> TextButton(
                        onClick = onResume,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) { Text("继续") }
                    SignPhase.DONE -> {
                        TextButton(
                            onClick = onOpen,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) { Text("查看") }
                        IconButton(
                            onClick = onDismissResult,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "关闭提示",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    SignPhase.LOADING -> Unit
                }
            }
        }
    }
}

@Composable
private fun AnimatedTabIcon(tab: Tab, selected: Boolean) {
    val level = LocalAnimationLevel.current
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = if (level > 1) {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        } else {
            snap()
        },
        label = "tabIconScale",
    )
    Icon(
        imageVector = tab.icon,
        contentDescription = tab.label,
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    )
}

private fun extractThreadId(link: String): Long? {
    val match = Regex("tieba\\.baidu\\.com/p/(\\d+)").find(link) ?: return null
    return match.groupValues[1].toLongOrNull()
}
