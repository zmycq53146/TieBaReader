package com.tiebareader.app

import android.content.Context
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

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    private val httpClient by lazy { buildOkHttpClient() }

    val requestBuilder by lazy { TiebaRequestBuilder(createDeviceProfile(appContext)) }
    val client by lazy { TiebaClient(requestBuilder, httpClient) }
    val settings by lazy { SettingsStore(appContext) }
    val accountStore by lazy { AccountStore(appContext) }
    val searchHistory by lazy { SearchHistoryStore(appContext) }
    val signStore by lazy { SignStore(appContext) }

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
