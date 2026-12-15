package com.luc4n3x.levyra.data

import android.content.Context
import androidx.room.withTransaction
import com.luc4n3x.levyra.data.local.FollowedArtistEntity
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.domain.FollowedArtist
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import timber.log.Timber

class FollowedArtistsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val database = LevyraDatabase.get(appContext)
    private val dao = database.followedArtistsDao()

    suspend fun load(): List<FollowedArtist> = loadOrNull().orEmpty()

    suspend fun loadOrNull(): List<FollowedArtist>? = mutationMutex.withLock {
        try {
            if (!migrateLegacyRowsIfNeeded()) null else dao.all().map { it.toDomain() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.e(error, "Followed artists load failed")
            null
        }
    }

    suspend fun contains(artist: FollowedArtist): Boolean = containsOrNull(artist) == true

    suspend fun containsOrNull(artist: FollowedArtist): Boolean? = try {
        dao.contains(artist.storageKey())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Timber.w(error, "Followed artist membership check failed")
        null
    }

    private suspend fun migrateLegacyRowsIfNeeded(): Boolean {
        if (dao.all().isNotEmpty()) {
            clearLegacyPayload()
            return true
        }
        val raw = prefs.getString(KEY_ARTISTS, null).orEmpty()
        if (raw.isBlank()) return true
        val legacy = try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { json ->
                    val name = json.optString("name").trim()
                    val browseId = json.optString("browseId").trim()
                    if (name.isBlank()) return@let null
                    FollowedArtist(
                        browseId = browseId,
                        name = name,
                        thumbnailUrl = json.optString("thumbnailUrl"),
                        followedAt = json.optLong("followedAt", 0L)
                    )
                }
            }
        } catch (error: Exception) {
            Timber.w(error, "Followed artists migration failed; preserving legacy data")
            return false
        }
        val migrated = try {
            database.withTransaction {
                if (dao.all().isEmpty() && legacy.isNotEmpty()) {
                    dao.upsertAll(legacy.map(FollowedArtist::toEntity))
                }
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Followed artists Room migration failed; preserving legacy data")
            false
        }
        if (!migrated) return false
        clearLegacyPayload()
        return true
    }

    suspend fun save(artists: List<FollowedArtist>) = mutationMutex.withLock {
        val rows = artists.map(FollowedArtist::toEntity)
        database.withTransaction {
            dao.clear()
            dao.upsertAll(rows)
        }
        clearLegacyPayload()
    }

    suspend fun saveDurable(artists: List<FollowedArtist>) = save(artists)

    suspend fun setFollowing(
        artist: FollowedArtist,
        following: Boolean,
        sameArtist: (FollowedArtist) -> Boolean
    ): List<FollowedArtist> = mutationMutex.withLock {
        check(migrateLegacyRowsIfNeeded()) { "Followed artists are not readable" }
        database.withTransaction {
            val replacedKeys = dao.all().map { it.toDomain() }.filter(sameArtist).map { it.storageKey() }
            if (replacedKeys.isNotEmpty()) dao.deleteKeys(replacedKeys)
            if (following) dao.upsertAll(listOf(artist.toEntity()))
            dao.all().map { it.toDomain() }
        }
    }

    fun hasReleaseBaseline(artistKey: String): Boolean = prefs.contains(KEY_KNOWN_PREFIX + artistKey)

    fun knownReleases(artistKey: String): Set<String> =
        prefs.getStringSet(KEY_KNOWN_PREFIX + artistKey, emptySet()).orEmpty()

    fun saveKnownReleases(artistKey: String, keys: Set<String>) {
        if (!prefs.edit().putStringSet(KEY_KNOWN_PREFIX + artistKey, keys.take(MAX_KNOWN_RELEASE_KEYS).toSet()).commit()) {
            Timber.w("Followed artist release baseline was not persisted for %s", artistKey)
        }
    }

    fun clearKnownReleases(artistKey: String) {
        prefs.edit().remove(KEY_KNOWN_PREFIX + artistKey).apply()
    }

    fun radarOffset(): Int = prefs.getInt(KEY_RADAR_OFFSET, 0).coerceAtLeast(0)

    fun saveRadarOffset(offset: Int) {
        prefs.edit().putInt(KEY_RADAR_OFFSET, offset.coerceAtLeast(0)).apply()
    }

    private suspend fun clearLegacyPayload() = withContext(Dispatchers.IO) {
        if (prefs.contains(KEY_ARTISTS) && !prefs.edit().remove(KEY_ARTISTS).commit()) {
            Timber.w("Followed artists legacy cleanup was not persisted")
        }
    }

    private companion object {
        const val PREFS_NAME = "levyra_followed_artists"
        const val KEY_ARTISTS = "artists"
        const val KEY_KNOWN_PREFIX = "known_releases_"
        const val KEY_RADAR_OFFSET = "radar_offset"
        const val MAX_KNOWN_RELEASE_KEYS = 400
        val mutationMutex = Mutex()
    }
}

private fun FollowedArtist.storageKey(): String =
    browseId.ifBlank { "legacy:${name.trim().lowercase()}" }

private fun FollowedArtist.toEntity() = FollowedArtistEntity(
    artistKey = storageKey(),
    browseId = browseId,
    name = name,
    thumbnailUrl = thumbnailUrl,
    followedAt = followedAt
)

private fun FollowedArtistEntity.toDomain() = FollowedArtist(
    browseId = browseId,
    name = name,
    thumbnailUrl = thumbnailUrl,
    followedAt = followedAt
)
