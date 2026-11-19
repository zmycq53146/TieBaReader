package com.tiebareader.app

import android.content.Context
import android.os.SystemClock
import androidx.room.Room
import com.tiebareader.app.core.data.AccountStore
import com.tiebareader.app.core.data.BlockRepository
import com.tiebareader.app.core.data.FavoriteRepository
import com.tiebareader.app.core.data.ForumLocalRepository
import com.tiebareader.app.core.data.HistoryRepository
import com.tiebareader.app.core.data.MIGRATION_1_2
import com.tiebareader.app.core.data.MIGRATION_2_3
import com.tiebareader.app.core.data.SearchHistoryStore
import com.tiebareader.app.core.data.SettingsStore
import com.tiebareader.app.core.data.SignStore
import com.tiebareader.app.core.data.TiebaDatabase
import com.tiebareader.app.core.network.TiebaClient
import com.tiebareader.app.core.network.TiebaRequestBuilder
import com.tiebareader.app.core.network.buildOkHttpClient
import com.tiebareader.app.core.network.createDeviceProfile
import com.tiebareader.app.feature.media.MediaViewerController
import com.tiebareader.app.feature.sign.SignForegroundService
import com.tiebareader.app.feature.sign.SignTaskController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val httpClient by lazy { buildOkHttpClient() }

    /**
     * 图片 CDN 和头像地址经常通过 302 跳转。API 客户端为了手动处理跳转关闭了 followRedirects，
     * 图片请求必须使用允许跳转的客户端，否则被缓存掩盖的跳转地址会一直加载失败。
     */
    val imageHttpClient by lazy {
        httpClient.newBuilder()
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val requestBuilder by lazy { TiebaRequestBuilder(createDeviceProfile(appContext)) }
    val client by lazy { TiebaClient(requestBuilder, httpClient) }
    val settings by lazy { SettingsStore(appContext) }
    val accountStore by lazy { AccountStore(appContext) }
    val searchHistory by lazy { SearchHistoryStore(appContext) }
    val signStore by lazy { SignStore(appContext) }

    val signTaskController by lazy {
        SignTaskController(
            scope = appScope,
            fetchFollowedForums = { account -> client.followedForums(account) },
            signForum = { account, forumId, forumName -> client.signForum(account, forumId, forumName) },
            fetchTbs = { account -> client.fetchTbs(account) },
            onAccountTbsRefreshed = { account, tbs -> accountStore.updateTbs(account.uid, tbs) },
            signedToday = { uid -> signStore.signedToday(uid) },
            markSigned = { uid, forumId -> signStore.markSigned(uid, forumId) },
            interactionsEnabled = { settings.current().interactionsEnabled },
            currentAccount = { accountStore.account.value },
            onTaskActiveChanged = { active ->
                if (active) {
                    SignForegroundService.start(appContext)
                }
            },
            elapsedRealtimeMs = { SystemClock.elapsedRealtime() },
        )
    }

    private val database by lazy {
        Room.databaseBuilder(appContext, TiebaDatabase::class.java, "tieba-lite.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
    }

    val historyRepository by lazy { HistoryRepository(database.historyDao()) }
    val favoriteRepository by lazy { FavoriteRepository(database.favoriteDao()) }
    val blockRepository by lazy { BlockRepository(database.blockDao()) }
    val forumLocalRepository by lazy {
        ForumLocalRepository(database.recentForumDao(), database.favoriteForumDao())
    }
    val mediaViewer by lazy { MediaViewerController() }
}
