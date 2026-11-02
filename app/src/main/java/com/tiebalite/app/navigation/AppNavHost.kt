package com.tiebalite.app.navigation

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tiebalite.app.feature.account.FollowScreen
import com.tiebalite.app.feature.account.LoginScreen
import com.tiebalite.app.feature.account.MeScreen
import com.tiebalite.app.feature.account.UserProfileScreen
import com.tiebalite.app.feature.forum.ComposerScreen
import com.tiebalite.app.feature.forum.ForumScreen
import com.tiebalite.app.feature.history.BlocksScreen
import com.tiebalite.app.feature.history.FavoritesScreen
import com.tiebalite.app.feature.history.HistoryScreen
import com.tiebalite.app.feature.home.HomeScreen
import com.tiebalite.app.feature.media.MediaViewerScreen
import com.tiebalite.app.feature.messages.MessagesScreen
import com.tiebalite.app.feature.search.SearchScreen
import com.tiebalite.app.feature.settings.SettingsScreen
import com.tiebalite.app.feature.thread.SubpostsScreen
import com.tiebalite.app.feature.thread.ThreadScreen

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
}

private data class Tab(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val tabs = listOf(
    Tab(Routes.HOME, "首页", Icons.Outlined.Home),
    Tab(Routes.FOLLOW, "关注", Icons.Outlined.Groups),
    Tab(Routes.MESSAGES, "消息", Icons.Outlined.ChatBubbleOutline),
    Tab(Routes.ME, "我的", Icons.Outlined.PersonOutline),
)

fun threadRoute(id: Long, forumId: Long? = null, postId: ULong? = null): String =
    "thread/$id?forumId=${forumId ?: -1}&postId=${postId?.toString().orEmpty()}"

fun forumRoute(name: String): String = "forum/${Uri.encode(name)}"
fun userRoute(id: Long, name: String): String = "user/$id?name=${Uri.encode(name)}"
fun searchRoute(forum: String? = null): String = "search?forum=${Uri.encode(forum.orEmpty())}"
fun composerRoute(forumId: Long, forumName: String): String =
    "composer/$forumId?forumName=${Uri.encode(forumName)}"

fun subpostsRoute(threadId: Long, postId: ULong, forumId: Long, forumName: String): String =
    "subposts/$threadId/$postId/$forumId?forumName=${Uri.encode(forumName)}"

@Composable
fun AppNavHost(initialDeepLink: String? = null) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val showBottomBar = route in tabs.map { it.route }

    LaunchedEffect(initialDeepLink) {
        initialDeepLink?.let { link ->
            extractThreadId(link)?.let { id ->
                navController.navigate(threadRoute(id)) {
                    launchSingleTop = true
                }
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        val selected = route == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize().padding(padding),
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

private fun extractThreadId(link: String): Long? {
    val match = Regex("tieba\\.baidu\\.com/p/(\\d+)").find(link) ?: return null
    return match.groupValues[1].toLongOrNull()
}
