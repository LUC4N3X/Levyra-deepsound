package com.luc4n3x.levyra.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(
    tableName = "pending_scrobbles",
    indices = [Index(value = ["provider", "accountKey", "trackId", "startedAt"], unique = true)]
)
data class PendingScrobbleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val provider: String,
    val accountKey: String,
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val startedAt: Long,
    val listenedMs: Long,
    val queuedAt: Long
)

@Dao
interface PendingScrobblesDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(row: PendingScrobbleEntity): Long

    @Query("SELECT * FROM pending_scrobbles WHERE provider = :provider AND accountKey = :accountKey ORDER BY startedAt ASC, id ASC LIMIT :limit")
    suspend fun oldest(provider: String, accountKey: String, limit: Int): List<PendingScrobbleEntity>

    @Query("DELETE FROM pending_scrobbles WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)

    @Query("DELETE FROM pending_scrobbles WHERE provider = :provider AND accountKey != :accountKey AND queuedAt <= :queuedUpTo")
    suspend fun deleteOtherAccounts(provider: String, accountKey: String, queuedUpTo: Long)

    @Query("DELETE FROM pending_scrobbles WHERE provider = :provider")
    suspend fun deleteProvider(provider: String)

    @Query("DELETE FROM pending_scrobbles WHERE provider = :provider AND accountKey = :accountKey AND startedAt < :before")
    suspend fun deleteStartedBefore(provider: String, accountKey: String, before: Long)

    @Query(
        "DELETE FROM pending_scrobbles WHERE provider = :provider AND accountKey = :accountKey AND id NOT IN " +
            "(SELECT id FROM pending_scrobbles WHERE provider = :provider AND accountKey = :accountKey " +
            "ORDER BY startedAt DESC, id DESC LIMIT :keep)"
    )
    suspend fun keepNewest(provider: String, accountKey: String, keep: Int)

    @Query("SELECT COUNT(*) FROM pending_scrobbles")
    suspend fun count(): Int
}
