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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tiebareader.app.core.design.Adaptive
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.design.theme.MotionTokens
import com.tiebareader.app.core.model.SignPace
import com.tiebareader.app.feature.account.FollowScreen
import com.tiebareader.app.feature.account.LoginScreen
import com.tiebareader.app.feature.account.MeScreen
import com.tiebareader.app.feature.account.UserProfileScreen
import com.tiebareader.app.feature.forum.ComposerScreen
import com.tiebareader.app.feature.forum.ForumScreen
import com.tiebareader.app.feature.history.BlocksScreen
import com.tiebareader.app.feature.history.FavoritesScreen
import com.tiebareader.app.feature.history.HistoryScreen
import com.tiebareader.app.feature.home.HomeScreen
import com.tiebareader.app.feature.media.MediaViewerScreen
import com.tiebareader.app.feature.messages.MessagesScreen
import com.tiebareader.app.feature.search.SearchScreen
import com.tiebareader.app.feature.settings.SettingsScreen
import com.tiebareader.app.feature.sign.SignManageScreen
import com.tiebareader.app.feature.sign.SignRunScreen
import com.tiebareader.app.feature.thread.SubpostsScreen
import com.tiebareader.app.feature.thread.ThreadScreen

object Routes {
    const val HOME = "home"
    const val FOLLOW = "follow"
    const val MESSAGES = "messages"
    const val ME = "me"
    const val SEARCH = "search?forum={forum}"
    const val FORUM = "forum/{name}"
    const val THREAD = "thread/{id}?forumId={forumId}&postId={postId}"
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
    const val SIGN_RUN = "sign/run?ids={ids}&random={random}&skip={skip}&pace={pace}&rest={rest}"
}

private enum class TabMotion {
    Fade,
    FromRight,
    FromBottom,
    Grow,
}

private data class Tab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val motion: TabMotion = TabMotion.Fade,
)

private val tabs = listOf(
    Tab(Routes.HOME, "首页", Icons.Outlined.Home),
    Tab(Routes.FOLLOW, "关注", Icons.Outlined.Groups, TabMotion.FromRight),
    Tab(Routes.MESSAGES, "消息", Icons.Outlined.ChatBubbleOutline, TabMotion.FromBottom),
    Tab(Routes.ME, "我的", Icons.Outlined.PersonOutline, TabMotion.Grow),
)

private val tabRoutes = tabs.map { it.route }.toSet()

private val AnimatedContentTransitionScope<NavBackStackEntry>.targetTab: Tab?
    get() = tabs.firstOrNull { it.route == targetState.destination.route }

fun threadRoute(id: Long, forumId: Long? = null, postId: ULong? = null): String =
    "thread/$id?forumId=${forumId ?: -1}&postId=${postId?.toString().orEmpty()}"

fun forumRoute(name: String): String = "forum/${Uri.encode(name)}"
fun userRoute(id: Long, name: String): String = "user/$id?name=${Uri.encode(name)}"
fun searchRoute(forum: String? = null): String = "search?forum=${Uri.encode(forum.orEmpty())}"
fun composerRoute(forumId: Long, forumName: String): String =
    "composer/$forumId?forumName=${Uri.encode(forumName)}"

fun subpostsRoute(threadId: Long, postId: ULong, forumId: Long, forumName: String): String =
    "subposts/$threadId/$postId/$forumId?forumName=${Uri.encode(forumName)}"

fun signRunRoute(
    ids: List<Long>,
    randomOrder: Boolean,
    skipSigned: Boolean,
    pace: SignPace,
    restEnabled: Boolean,
): String =
    "sign/run?ids=${ids.joinToString(",")}&random=$randomOrder&skip=$skipSigned&pace=${pace.name}&rest=$restEnabled"

@Composable
fun AppNavHost(initialDeepLink: String? = null) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val showBottomBar = route in tabRoutes
    val animationLevel = LocalAnimationLevel.current
    val motionEnabled = animationLevel > 0
    val directionalMotion = animationLevel > 1
    val easing = FastOutSlowInEasing
    val fadeInSpec = tween<Float>(200, easing = easing)
    val fadeOutSpec = tween<Float>(200, easing = easing)
    val slideInSpec = tween<IntOffset>(300, easing = easing)
    val slideOutSpec = tween<IntOffset>(300, easing = easing)
    val tabFadeInSpec = tween<Float>(MotionTokens.STANDARD, easing = easing)
    val tabFadeOutSpec = tween<Float>(MotionTokens.FAST, easing = easing)
    val tabSlideSpec = tween<IntOffset>(MotionTokens.SLOW, easing = easing)
    val tabScaleInSpec = tween<Float>(MotionTokens.SLOW, easing = easing)
    val tabScaleOutSpec = tween<Float>(MotionTokens.STANDARD, easing = easing)

    val enterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        val tab = targetTab
        when {
            !motionEnabled -> EnterTransition.None
            !directionalMotion -> fadeIn(fadeInSpec)
            tab != null -> when (tab.motion) {
                TabMotion.FromRight -> fadeIn(tabFadeInSpec) +
                    slideInHorizontally(tabSlideSpec) { it / 3 } +
                    scaleIn(tabScaleInSpec, initialScale = 0.97f)
                TabMotion.FromBottom -> fadeIn(tabFadeInSpec) +
                    slideInVertically(tabSlideSpec) { it / 4 } +
                    scaleIn(tabScaleInSpec, initialScale = 0.98f)
                TabMotion.Grow -> fadeIn(tabFadeInSpec) +
                    slideInVertically(tabSlideSpec) { it / 10 } +
                    scaleIn(tabScaleInSpec, initialScale = 0.94f)
                TabMotion.Fade -> fadeIn(fadeInSpec)
            }
            else -> fadeIn(fadeInSpec) + slideInHorizontally(slideInSpec) { it / 5 }
        }
    }
    val exitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when {
            !motionEnabled -> ExitTransition.None
            !directionalMotion -> fadeOut(fadeOutSpec)
            targetTab != null -> fadeOut(tabFadeOutSpec) +
                scaleOut(tabScaleOutSpec, targetScale = 0.98f)
            else -> fadeOut(fadeOutSpec) + slideOutHorizontally(slideOutSpec) { -it / 10 }
        }
    }
    val popEnterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when {
            !motionEnabled -> EnterTransition.None
            targetTab != null -> fadeIn(fadeInSpec)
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

    val navigateTab: (String) -> Unit = { target ->
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= Adaptive.RailBreakpoint
        Scaffold(
            bottomBar = {
                AnimatedVisibility(
                    visible = !useRail && showBottomBar,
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
                        tabs.forEach { tab ->
                            val selected = route == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = { AnimatedTabIcon(tab, selected) },
                                label = { Text(tab.label) },
                            )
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
                        tabs.forEach { tab ->
                            val selected = route == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = { AnimatedTabIcon(tab, selected) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    enterTransition = enterTransition,
                    exitTransition = exitTransition,
                    popEnterTransition = popEnterTransition,
                    popExitTransition = popExitTransition,
                    sizeTransform = { null },
                ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onOpenSearch = { navController.navigate(searchRoute()) },
                    onOpenThread = { id, forumId -> navController.navigate(threadRoute(id, forumId)) },
                    onOpenForum = { navController.navigate(forumRoute(it)) },
                    onOpenUser = { id, name -> navController.navigate(userRoute(id, name)) },
                    onOpenMedia = { navController.navigate(Routes.MEDIA) },
                )
            }
            composable(Routes.FOLLOW) {
                FollowScreen(
                    onLogin = { navController.navigate(Routes.LOGIN) },
                    onOpenForum = { navController.navigate(forumRoute(it)) },
                    onOpenUser = { id, name -> navController.navigate(userRoute(id, name)) },
                    onOpenSign = { navController.navigate(Routes.SIGN_MANAGE) },
                )
            }
            composable(Routes.MESSAGES) {
                MessagesScreen(
                    onLogin = { navController.navigate(Routes.LOGIN) },
                    onOpenThread = { id, postId -> navController.navigate(threadRoute(id, null, postId)) },
                )
            }
            composable(Routes.ME) {
                MeScreen(
                    onLogin = { navController.navigate(Routes.LOGIN) },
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
                ),
            ) { entry ->
                val threadId = entry.arguments?.getLong("id") ?: 0L
                val forumId = entry.arguments?.getLong("forumId")?.takeIf { it > 0 }
                val postId = entry.arguments?.getString("postId")?.toULongOrNull()
                ThreadScreen(
                    threadId = threadId,
                    forumId = forumId,
                    initialPostId = postId,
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
                    onOpenThread = { navController.navigate(threadRoute(it)) },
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
                    onStart = { ids, randomOrder, skipSigned, pace, restEnabled ->
                        navController.navigate(signRunRoute(ids, randomOrder, skipSigned, pace, restEnabled))
                    },
                )
            }
            composable(
                route = Routes.SIGN_RUN,
                arguments = listOf(
                    navArgument("ids") { type = NavType.StringType; defaultValue = "" },
                    navArgument("random") { type = NavType.BoolType; defaultValue = true },
                    navArgument("skip") { type = NavType.BoolType; defaultValue = true },
                    navArgument("pace") { type = NavType.StringType; defaultValue = "Fast" },
                    navArgument("rest") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { entry ->
                val ids = entry.arguments?.getString("ids")
                    ?.split(',')
                    ?.mapNotNull(String::toLongOrNull)
                    .orEmpty()
                val pace = entry.arguments?.getString("pace")
                    ?.let { name -> runCatching { SignPace.valueOf(name) }.getOrNull() }
                    ?: SignPace.Fast
                SignRunScreen(
                    ids = ids,
                    randomOrder = entry.arguments?.getBoolean("random") ?: true,
                    skipSigned = entry.arguments?.getBoolean("skip") ?: true,
                    pace = pace,
                    restEnabled = entry.arguments?.getBoolean("rest") ?: false,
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
