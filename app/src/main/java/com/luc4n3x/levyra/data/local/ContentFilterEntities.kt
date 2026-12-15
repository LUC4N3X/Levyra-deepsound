package com.luc4n3x.levyra.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction

@Entity(tableName = "blocked_tracks")
data class BlockedTrackEntity(
    @PrimaryKey val trackKey: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val blockedAt: Long
)

@Dao
interface BlockedTracksDao {
    @Query("SELECT * FROM blocked_tracks ORDER BY blockedAt DESC")
    suspend fun all(): List<BlockedTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: BlockedTrackEntity)

    @Query("DELETE FROM blocked_tracks WHERE trackKey IN (:trackKeys)")
    suspend fun delete(trackKeys: List<String>)
}

@Entity(tableName = "ai_track_labels")
data class AiTrackLabelEntity(
    @PrimaryKey val trackKey: String,
    val label: String,
    val primaryArtistId: String,
    val title: String,
    val artist: String,
    val updatedAt: Long
)

@Dao
interface AiTrackLabelsDao {
    @Query("SELECT * FROM ai_track_labels ORDER BY updatedAt DESC")
    suspend fun all(): List<AiTrackLabelEntity>

    @Query("SELECT * FROM ai_track_labels WHERE trackKey = :trackKey LIMIT 1")
    suspend fun find(trackKey: String): AiTrackLabelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: AiTrackLabelEntity)

    @Query("DELETE FROM ai_track_labels WHERE trackKey IN (:trackKeys)")
    suspend fun delete(trackKeys: List<String>)

    @Query(
        "DELETE FROM ai_track_labels WHERE label IN (:platformLabels) AND trackKey NOT IN " +
            "(SELECT trackKey FROM ai_track_labels WHERE label IN (:platformLabels) ORDER BY updatedAt DESC LIMIT :keep)"
    )
    suspend fun trimPlatformLabels(platformLabels: List<String>, keep: Int)

    @Transaction
    suspend fun upsertPlatformLabel(
        row: AiTrackLabelEntity,
        protectedLabels: List<String>,
        platformLabels: List<String>,
        keep: Int
    ): Boolean {
        val existing = find(row.trackKey)
        if (existing != null && existing.label in protectedLabels) return false
        if (existing != null && existing.label == row.label) return false
        upsert(row)
        trimPlatformLabels(platformLabels, keep)
        return true
    }
}
