package com.luc4n3x.levyra.data.local

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import com.luc4n3x.levyra.domain.DownloadOwnership

@Entity(
    tableName = "offline_download_tasks",
    indices = [Index(value = ["batchKey"])]
)
data class OfflineDownloadTaskEntity(
    @PrimaryKey val taskKey: String,
    val trackId: String,
    val payload: String,
    val title: String,
    val artist: String,
    val state: String,
    val progress: Int,
    val workId: String,
    val error: String,
    val createdAt: Long,
    val updatedAt: Long,
    val batchKey: String = "",
    val batchTitle: String = "",
    val batchKind: String = "",
    val batchArtworkUrl: String = "",
    val batchPosition: Int = 0,
    @ColumnInfo(defaultValue = "'MANUAL'") val ownership: String = DownloadOwnership.MANUAL.name
)

data class OfflineDownloadTaskSummaryRow(
    val taskKey: String,
    val trackId: String,
    val title: String,
    val artist: String,
    val state: String,
    val progress: Int,
    val error: String,
    val ownership: String = DownloadOwnership.MANUAL.name
)

data class OfflineDownloadLaneRow(
    val ownership: String,
    val total: Int,
    val completed: Int,
    val progressSum: Int
)

data class OfflineDownloadBatchRow(
    val batchKey: String,
    val batchTitle: String,
    val batchKind: String,
    val batchArtworkUrl: String,
    val total: Int,
    val completed: Int,
    val failed: Int,
    val active: Int,
    val progressSum: Int,
    val updatedAt: Long
)

data class OfflineDownloadBatchCounts(
    val total: Int,
    val completed: Int
)

@Dao
interface OfflineDownloadTasksDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: OfflineDownloadTaskEntity)

    @Query(
        """
        SELECT taskKey, trackId, title, artist, state, progress, error, ownership
        FROM offline_download_tasks
        WHERE state IN ('QUEUED','RUNNING','PAUSED','RETRYING','FAILED')
        ORDER BY createdAt ASC
        """
    )
    fun observeActive(): Flow<List<OfflineDownloadTaskSummaryRow>>

    @Query(
        """
        SELECT t.ownership AS ownership,
               COUNT(*) AS total,
               SUM(CASE WHEN t.state = 'SUCCEEDED' THEN 1 ELSE 0 END) AS completed,
               SUM(CASE WHEN t.state = 'SUCCEEDED' THEN 100 ELSE t.progress END) AS progressSum
        FROM offline_download_tasks AS t
        WHERE t.state IN ('QUEUED','RUNNING','PAUSED','RETRYING')
           OR (
             t.state = 'SUCCEEDED'
             AND t.updatedAt >= (
               SELECT MIN(a.createdAt) FROM offline_download_tasks AS a
               WHERE a.ownership = t.ownership AND a.state IN ('QUEUED','RUNNING','PAUSED','RETRYING')
             )
           )
        GROUP BY t.ownership
        """
    )
    fun observeLanes(): Flow<List<OfflineDownloadLaneRow>>

    @Query("SELECT * FROM offline_download_tasks WHERE taskKey = :taskKey LIMIT 1")
    suspend fun byKey(taskKey: String): OfflineDownloadTaskEntity?

    @Query("SELECT * FROM offline_download_tasks WHERE state IN ('QUEUED','RUNNING','PAUSED','RETRYING')")
    suspend fun active(): List<OfflineDownloadTaskEntity>

    @Query("UPDATE offline_download_tasks SET state = :state, progress = :progress, error = :error, updatedAt = :updatedAt WHERE taskKey = :taskKey")
    suspend fun updateState(taskKey: String, state: String, progress: Int, error: String, updatedAt: Long)

    @Query("UPDATE offline_download_tasks SET state = :state, progress = :progress, error = :error, updatedAt = :updatedAt WHERE taskKey = :taskKey AND workId = :workId")
    suspend fun updateStateForWork(taskKey: String, workId: String, state: String, progress: Int, error: String, updatedAt: Long): Int

    @Query("UPDATE offline_download_tasks SET state = 'RUNNING', progress = :progress, error = '', updatedAt = :updatedAt WHERE taskKey = :taskKey AND workId = :workId AND state != 'CANCELLED'")
    suspend fun markRunningUnlessCancelled(taskKey: String, workId: String, progress: Int, updatedAt: Long): Int

    @Query("UPDATE offline_download_tasks SET state = 'RETRYING', progress = :progress, error = :error, updatedAt = :updatedAt WHERE taskKey = :taskKey AND workId = :workId AND state = 'RUNNING'")
    suspend fun markRetryingIfRunning(taskKey: String, workId: String, progress: Int, error: String, updatedAt: Long): Int

    @Query("UPDATE offline_download_tasks SET progress = :progress, updatedAt = :updatedAt WHERE taskKey = :taskKey AND workId = :workId AND state = 'RUNNING'")
    suspend fun updateRunningProgress(taskKey: String, workId: String, progress: Int, updatedAt: Long): Int

    @Query("DELETE FROM offline_download_tasks WHERE taskKey = :taskKey")
    suspend fun delete(taskKey: String)

    @Query(
        """
        SELECT batchKey,
               MAX(batchTitle) AS batchTitle,
               MAX(batchKind) AS batchKind,
               MAX(batchArtworkUrl) AS batchArtworkUrl,
               COUNT(*) AS total,
               SUM(CASE WHEN state = 'SUCCEEDED' THEN 1 ELSE 0 END) AS completed,
               SUM(CASE WHEN state = 'FAILED' THEN 1 ELSE 0 END) AS failed,
               SUM(CASE WHEN state IN ('QUEUED','RUNNING','PAUSED','RETRYING') THEN 1 ELSE 0 END) AS active,
               SUM(CASE WHEN state = 'SUCCEEDED' THEN 100 ELSE progress END) AS progressSum,
               MAX(updatedAt) AS updatedAt
        FROM offline_download_tasks
        WHERE batchKey <> ''
        GROUP BY batchKey
        ORDER BY MIN(createdAt) ASC
        """
    )
    fun observeBatches(): Flow<List<OfflineDownloadBatchRow>>

    @Query("SELECT * FROM offline_download_tasks WHERE batchKey = :batchKey ORDER BY batchPosition ASC")
    suspend fun batchTasks(batchKey: String): List<OfflineDownloadTaskEntity>

    @Query(
        """
        SELECT COUNT(*) AS total,
               COALESCE(SUM(CASE WHEN state = 'SUCCEEDED' THEN 1 ELSE 0 END), 0) AS completed
        FROM offline_download_tasks
        WHERE batchKey = :batchKey
        """
    )
    suspend fun batchCounts(batchKey: String): OfflineDownloadBatchCounts

    @Query("DELETE FROM offline_download_tasks WHERE batchKey = :batchKey")
    suspend fun deleteBatch(batchKey: String)

    @Query(
        """
        DELETE FROM offline_download_tasks
        WHERE state IN ('SUCCEEDED','CANCELLED')
          AND updatedAt < :before
          AND (
            batchKey = ''
            OR batchKey NOT IN (
              SELECT batchKey FROM offline_download_tasks
              WHERE batchKey <> '' AND state IN ('QUEUED','RUNNING','PAUSED','RETRYING','FAILED')
            )
          )
        """
    )
    suspend fun prune(before: Long)
}
