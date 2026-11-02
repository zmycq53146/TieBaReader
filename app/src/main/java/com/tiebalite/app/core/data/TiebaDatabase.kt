package com.tiebalite.app.core.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val threadId: Long,
    val title: String,
    val forumName: String?,
    val authorName: String,
    val lastPage: Int,
    val lastFloor: Int,
    val updatedAt: Long,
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

@Dao
interface HistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HistoryEntity)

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

@Database(
    entities = [HistoryEntity::class, FavoriteEntity::class, BlockEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TiebaDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun blockDao(): BlockDao
}

class HistoryRepository(private val dao: HistoryDao) {
    val history: Flow<List<HistoryEntity>> = dao.observeAll()

    suspend fun record(threadId: Long, title: String, forumName: String?, authorName: String, page: Int, floor: Int) {
        dao.upsert(
            HistoryEntity(
                threadId = threadId,
                title = title,
                forumName = forumName,
                authorName = authorName,
                lastPage = page,
                lastFloor = floor,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun delete(threadId: Long) = dao.delete(threadId)
    suspend fun clear() = dao.clear()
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

class BlockRepository(private val dao: BlockDao) {
    val blocks: Flow<List<BlockEntity>> = dao.observeAll()

    suspend fun current(): List<BlockEntity> = dao.all()

    suspend fun add(type: String, value: String) {
        val clean = value.trim()
        if (clean.isNotEmpty()) dao.insert(BlockEntity(type, clean, System.currentTimeMillis()))
    }

    suspend fun remove(type: String, value: String) = dao.delete(type, value)
}
