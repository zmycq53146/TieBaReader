package com.tiebareader.app.core.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tiebareader.app.core.model.Forum
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val threadId: Long,
    val title: String,
    val forumName: String?,
    val authorName: String,
    val lastPage: Int,
    val lastFloor: Int,
    val updatedAt: Long,
    val lastVisiblePostId: Long? = null,
    val lastVisibleFloor: Int? = null,
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val threadId: Long,
    val title: String,
    val forumName: String?,
    val authorName: String,
    val savedAt: Long,
)

@Entity(tableName = "blocks", primaryKeys = ["type", "value"])
data class BlockEntity(
    val type: String,
    val value: String,
    val createdAt: Long,
)

@Entity(tableName = "recent_forums")
data class RecentForumEntity(
    @PrimaryKey val name: String,
    val displayName: String,
    val avatarUrl: String?,
    val visitedAt: Long,
)

@Entity(tableName = "favorite_forums")
data class FavoriteForumEntity(
    @PrimaryKey val name: String,
    val displayName: String,
    val avatarUrl: String?,
    val savedAt: Long,
)

@Dao
interface HistoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: HistoryEntity)

    @Query(
        "UPDATE history SET title = :title, forumName = :forumName, authorName = :authorName, " +
            "lastPage = :page, lastFloor = :floor, updatedAt = :updatedAt WHERE threadId = :threadId",
    )
    suspend fun updateMeta(
        threadId: Long,
        title: String,
        forumName: String?,
        authorName: String,
        page: Int,
        floor: Int,
        updatedAt: Long,
    ): Int

    @Query("SELECT * FROM history WHERE threadId = :threadId LIMIT 1")
    suspend fun find(threadId: Long): HistoryEntity?

    @Query("UPDATE history SET lastVisiblePostId = :postId, lastVisibleFloor = :floor WHERE threadId = :threadId")
    suspend fun savePosition(threadId: Long, postId: Long, floor: Int)

    @Query(
        "SELECT COUNT(*) FROM history " +
            "WHERE updatedAt > (SELECT updatedAt FROM history WHERE threadId = :threadId)",
    )
    suspend fun countNewer(threadId: Long): Int

    @Query("SELECT * FROM history ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("DELETE FROM history WHERE threadId = :threadId")
    suspend fun delete(threadId: Long)

    @Query("DELETE FROM history")
    suspend fun clear()
}

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE threadId = :threadId")
    suspend fun delete(threadId: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE threadId = :threadId)")
    fun observeExists(threadId: Long): Flow<Boolean>

    @Query("SELECT COUNT(*) FROM favorites WHERE threadId = :threadId")
    suspend fun count(threadId: Long): Int

    @Query("SELECT * FROM favorites ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>
}

@Dao
interface BlockDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BlockEntity)

    @Query("DELETE FROM blocks WHERE type = :type AND value = :value")
    suspend fun delete(type: String, value: String)

    @Query("SELECT * FROM blocks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BlockEntity>>

    @Query("SELECT * FROM blocks")
    suspend fun all(): List<BlockEntity>
}

@Dao
interface RecentForumDao {
    @Query("SELECT * FROM recent_forums WHERE name = :name LIMIT 1")
    suspend fun find(name: String): RecentForumEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentForumEntity)

    @Query("SELECT * FROM recent_forums ORDER BY visitedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<RecentForumEntity>>

    @Query("DELETE FROM recent_forums WHERE name NOT IN (SELECT name FROM recent_forums ORDER BY visitedAt DESC LIMIT :keep)")
    suspend fun trim(keep: Int)
}

@Dao
interface FavoriteForumDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteForumEntity)

    @Query("SELECT * FROM favorite_forums WHERE name = :name")
    suspend fun find(name: String): FavoriteForumEntity?

    @Query("UPDATE favorite_forums SET displayName = :displayName, avatarUrl = :avatarUrl WHERE name = :name")
    suspend fun updateMeta(name: String, displayName: String, avatarUrl: String?)

    @Query("DELETE FROM favorite_forums WHERE name = :name")
    suspend fun delete(name: String)

    @Query("DELETE FROM favorite_forums WHERE name IN (:names)")
    suspend fun deleteAll(names: List<String>)

    @Query("SELECT COUNT(*) FROM favorite_forums WHERE name = :name")
    suspend fun count(name: String): Int

    @Query("SELECT * FROM favorite_forums ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<FavoriteForumEntity>>
}

@Database(
    entities = [
        HistoryEntity::class,
        FavoriteEntity::class,
        BlockEntity::class,
        RecentForumEntity::class,
        FavoriteForumEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class TiebaDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun blockDao(): BlockDao
    abstract fun recentForumDao(): RecentForumDao
    abstract fun favoriteForumDao(): FavoriteForumDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recent_forums` (" +
                "`name` TEXT NOT NULL, " +
                "`displayName` TEXT NOT NULL, " +
                "`avatarUrl` TEXT, " +
                "`visitedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`name`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `favorite_forums` (" +
                "`name` TEXT NOT NULL, " +
                "`displayName` TEXT NOT NULL, " +
                "`avatarUrl` TEXT, " +
                "`savedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`name`))",
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `history` ADD COLUMN `lastVisiblePostId` INTEGER")
        db.execSQL("ALTER TABLE `history` ADD COLUMN `lastVisibleFloor` INTEGER")
    }
}

class HistoryRepository(private val dao: HistoryDao) {
    val history: Flow<List<HistoryEntity>> = dao.observeAll()
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()

    suspend fun find(threadId: Long): HistoryEntity? = dao.find(threadId)

    suspend fun countNewer(threadId: Long): Int = dao.countNewer(threadId)

    suspend fun record(threadId: Long, title: String, forumName: String?, authorName: String, page: Int, floor: Int) {
        val updatedAt = System.currentTimeMillis()
        val updated = dao.updateMeta(threadId, title, forumName, authorName, page, floor, updatedAt)
        if (updated == 0) {
            dao.insertIgnore(
                HistoryEntity(
                    threadId = threadId,
                    title = title,
                    forumName = forumName,
                    authorName = authorName,
                    lastPage = page,
                    lastFloor = floor,
                    updatedAt = updatedAt,
                ),
            )
        }
    }

    fun saveReadingPosition(threadId: Long, postId: Long, floor: Int) {
        saveScope.launch {
            saveMutex.withLock {
                dao.savePosition(threadId, postId, floor)
            }
        }
    }

    suspend fun delete(threadId: Long) = dao.delete(threadId)
    suspend fun clear() = dao.clear()

    companion object {
        const val RECENT_POSITION_KEEP = 10
    }
}

class FavoriteRepository(private val dao: FavoriteDao) {
    val favorites: Flow<List<FavoriteEntity>> = dao.observeAll()
    fun observeExists(threadId: Long): Flow<Boolean> = dao.observeExists(threadId)

    suspend fun toggle(threadId: Long, title: String, forumName: String?, authorName: String): Boolean {
        val current = dao.count(threadId) > 0
        return if (current) {
            dao.delete(threadId)
            false
        } else {
            dao.insert(FavoriteEntity(threadId, title, forumName, authorName, System.currentTimeMillis()))
            true
        }
    }
}

class ForumLocalRepository(
    private val recentDao: RecentForumDao,
    private val favoriteDao: FavoriteForumDao,
) {
    val recent: Flow<List<RecentForumEntity>> = recentDao.observeRecent(RECENT_LIMIT)
    val favorites: Flow<List<FavoriteForumEntity>> = favoriteDao.observeAll()

    suspend fun recordVisit(name: String?, displayName: String? = null, avatarUrl: String? = null) {
        val cleanName = cleanForumName(name)
        if (cleanName.isEmpty()) return
        val existing = recentDao.find(cleanName)
        recentDao.upsert(
            RecentForumEntity(
                name = cleanName,
                displayName = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.displayName ?: cleanName,
                avatarUrl = avatarUrl?.takeIf { it.isNotBlank() } ?: existing?.avatarUrl,
                visitedAt = System.currentTimeMillis(),
            ),
        )
        recentDao.trim(RECENT_KEEP)
        updateFavoriteMeta(cleanName, displayName, avatarUrl)
    }

    /** 用最新拉取到的吧信息修正收藏里的名称与头像，避免收藏长期停留在过期链接上。 */
    suspend fun syncFavoriteMeta(forums: List<Forum>) {
        forums.forEach { forum ->
            updateFavoriteMeta(cleanForumName(forum.name), forum.displayName, forum.avatarUrl)
        }
    }

    suspend fun syncFavoriteMeta(forum: Forum) {
        updateFavoriteMeta(cleanForumName(forum.name), forum.displayName, forum.avatarUrl)
    }

    private suspend fun updateFavoriteMeta(name: String, displayName: String?, avatarUrl: String?) {
        if (name.isEmpty()) return
        val existing = favoriteDao.find(name) ?: return
        val nextDisplay = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: existing.displayName
        val nextAvatar = avatarUrl?.takeIf { it.isNotBlank() } ?: existing.avatarUrl
        if (nextDisplay != existing.displayName || nextAvatar != existing.avatarUrl) {
            favoriteDao.updateMeta(name, nextDisplay, nextAvatar)
        }
    }

    suspend fun toggleFavorite(forum: Forum) {
        val cleanName = cleanForumName(forum.name)
        if (cleanName.isEmpty()) return
        if (favoriteDao.count(cleanName) > 0) {
            favoriteDao.delete(cleanName)
        } else {
            favoriteDao.insert(
                FavoriteForumEntity(
                    name = cleanName,
                    displayName = forum.displayName.trim().ifEmpty { cleanName },
                    avatarUrl = forum.avatarUrl?.takeIf { it.isNotBlank() },
                    savedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun removeFavorites(names: Collection<String>) {
        val cleanNames = names.map { cleanForumName(it) }.filter { it.isNotEmpty() }.distinct()
        if (cleanNames.isNotEmpty()) favoriteDao.deleteAll(cleanNames)
    }

    private fun cleanForumName(name: String?): String = name.orEmpty().trim()

    companion object {
        const val RECENT_LIMIT = 10
        private const val RECENT_KEEP = 50
    }
}

class BlockRepository(private val dao: BlockDao) {
    val blocks: Flow<List<BlockEntity>> = dao.observeAll()

    suspend fun current(): List<BlockEntity> = dao.all()

    suspend fun add(type: String, value: String) {
        val clean = value.trim()
        if (clean.isNotEmpty()) dao.insert(BlockEntity(type, clean, System.currentTimeMillis()))
    }

    suspend fun remove(type: String, value: String) = dao.delete(type, value)
}
