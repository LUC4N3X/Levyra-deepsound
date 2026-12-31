package com.luc4n3x.levyra.data.donation

import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneOffset
import java.util.Currency
import java.util.Locale
import kotlin.math.floor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject

const val DONATION_GOAL_URL = "https://levyra-donation-goal.quelladiprova96.workers.dev/v1/goal"

data class DonationGoal(
    val date: String,
    val goalUsd: Double,
    val raisedUsd: Double,
    val supporters: Int
) {
    val progress: Float get() = (raisedUsd / goalUsd).toFloat().coerceIn(0f, 1f)
    val reached: Boolean get() = raisedUsd >= goalUsd
}

object DonationGoalParser {
    private const val SCHEMA_VERSION = 1
    private const val MAX_GOAL_USD = 100_000.0
    private const val MAX_RAISED_USD = 10_000_000.0
    private const val MAX_SUPPORTERS = 1_000_000
    private val datePattern = Regex("\\d{4}-\\d{2}-\\d{2}")

    fun parse(raw: String, todayUtc: String): DonationGoal? {
        val root = try {
            JSONObject(raw)
        } catch (_: JSONException) {
            return null
        }
        if (root.optInt("schemaVersion", -1) != SCHEMA_VERSION) return null
        if (root.optString("currency") != "USD") return null
        val date = root.optString("date")
        if (!datePattern.matches(date)) return null
        val goal = root.optDouble("goal", Double.NaN)
        if (!goal.isFinite() || goal <= 0.0 || goal > MAX_GOAL_USD) return null
        val raised = root.optDouble("raised", Double.NaN)
        if (!raised.isFinite() || raised < 0.0 || raised > MAX_RAISED_USD) return null
        val supporters = root.optInt("supporters", -1)
        if (supporters !in 0..MAX_SUPPORTERS) return null
        if (date != todayUtc) return DonationGoal(todayUtc, goal, 0.0, 0)
        return DonationGoal(date, goal, raised, supporters)
    }
}

fun donationGoalUtcDate(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneOffset.UTC).toLocalDate().toString()

fun formatDonationPercent(goal: DonationGoal, languageTag: String): String {
    val format = NumberFormat.getPercentInstance(Locale.forLanguageTag(languageTag))
    format.maximumFractionDigits = 0
    return format.format(floor(goal.raisedUsd / goal.goalUsd * 100.0) / 100.0)
}

enum class DonationPrompt { NONE, SUPPORT, NEW_YEAR }

object DonationUpdatePrompt {
    private const val NEW_YEAR_LAST_DAY = "2027-01-31"

    fun choose(
        seenVersion: String,
        currentVersion: String,
        existingUser: Boolean,
        newYearSeen: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): DonationPrompt {
        val updated = currentVersion.isNotBlank() && seenVersion != currentVersion &&
            (seenVersion.isNotBlank() || existingUser)
        return when {
            !updated -> DonationPrompt.NONE
            !newYearSeen && donationGoalUtcDate(nowMs) <= NEW_YEAR_LAST_DAY -> DonationPrompt.NEW_YEAR
            else -> DonationPrompt.SUPPORT
        }
    }
}

fun formatDonationUsd(amount: Double, languageTag: String): String {
    val format = NumberFormat.getCurrencyInstance(Locale.forLanguageTag(languageTag))
    format.currency = Currency.getInstance("USD")
    val digits = if (amount % 1.0 == 0.0) 0 else 2
    format.minimumFractionDigits = digits
    format.maximumFractionDigits = digits
    return format.format(amount)
}

class DonationGoalRepository(
    private val client: OkHttpClient,
    private val url: String,
    private val userAgent: String,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val lock = Any()
    private val state = MutableStateFlow<DonationGoal?>(null)
    private var loading = false
    private var nextRefreshAtMs = Long.MIN_VALUE

    val enabled: Boolean = url.isNotBlank()
    val goal: StateFlow<DonationGoal?> = state.asStateFlow()

    fun requestRefresh() {
        if (!enabled) return
        val now = clock()
        val today = donationGoalUtcDate(now)
        synchronized(lock) {
            val stale = state.value?.takeIf { it.date != today }
            if (stale != null) state.value = stale.copy(date = today, raisedUsd = 0.0, supporters = 0)
            val newDay = stale != null
            if (loading || (!newDay && now < nextRefreshAtMs)) return
            loading = true
            scope.launch { load() }
        }
    }

    suspend fun keepFresh() {
        if (!enabled) return
        while (true) {
            requestRefresh()
            delay(CHECK_INTERVAL_MS)
        }
    }

    private suspend fun load() {
        val raw = try {
            withContext(Dispatchers.IO) { fetch() }
        } catch (cancelled: CancellationException) {
            synchronized(lock) { loading = false }
            throw cancelled
        } catch (_: Exception) {
            null
        }
        val now = clock()
        val today = donationGoalUtcDate(now)
        val parsed = raw?.let { DonationGoalParser.parse(it, today) }
        synchronized(lock) {
            nextRefreshAtMs = now + if (parsed != null) REFRESH_INTERVAL_MS else RETRY_INTERVAL_MS
            loading = false
        }
        when {
            parsed != null -> state.value = parsed
            state.value?.date != today -> state.value = null
        }
    }

    private fun fetch(): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.peekBody(MAX_PAYLOAD_BYTES + 1L)
            if (body.contentLength() > MAX_PAYLOAD_BYTES) null else body.string()
        }
    }

    private companion object {
        const val REFRESH_INTERVAL_MS = 10L * 60L * 1_000L
        const val RETRY_INTERVAL_MS = 2L * 60L * 1_000L
        const val CHECK_INTERVAL_MS = 30L * 1_000L
        const val MAX_PAYLOAD_BYTES = 4_096L
    }
}
