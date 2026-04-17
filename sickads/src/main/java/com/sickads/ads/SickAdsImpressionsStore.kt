package com.sickads.ads

import android.content.Context
import org.json.JSONArray

/**
 * Local history of completed mediations (reached the timer) and last-known frequency caps.
 *
 * Algorithm mirrors iOS `SickAdsImpressionsStore` exactly, including the SharedPreferences key
 * prefixes so that future cross-platform analysis stays consistent.
 */
internal object SickAdsImpressionsStore {

    private const val PREFS_NAME = "sickads"

    // Same hex prefixes as iOS UserDefaults keys.
    private const val TS_PREFIX    = "7c2f0e9a4d183b56a1c8f503e2d7946b"
    private const val COUNT_PREFIX = "91e3d7b2c5f04a8e9d106b3c7a2f8e41"
    private const val HOURS_PREFIX = "b304e9c2a7f15d4382b06e9c5a1f7d30"

    private val lock = Any()

    // ---- Public API ----

    fun recordCompletion(context: Context, adUnitHash: String) {
        val key = normalize(adUnitHash)
        if (key.isEmpty()) return
        synchronized(lock) {
            val ts = loadTimestamps(context, key).toMutableList()
            ts.add(System.currentTimeMillis() / 1000.0)
            // Trim to last 30 days before saving.
            val cutoff = System.currentTimeMillis() / 1000.0 - 30 * 24 * 3600.0
            val trimmed = ts.filter { it >= cutoff }
            saveTimestamps(context, key, trimmed)
        }
    }

    fun cacheLimits(context: Context, adUnitHash: String, limitCount: Int?, limitHours: Int?) {
        val key = normalize(adUnitHash)
        if (key.isEmpty()) return
        synchronized(lock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val edit = prefs.edit()
            if ((limitCount ?: 0) > 0) edit.putInt(COUNT_PREFIX + key, limitCount!!)
            if ((limitHours ?: 0) > 0) edit.putInt(HOURS_PREFIX + key, limitHours!!)
            edit.apply()
        }
    }

    fun isLimitReached(
        context: Context,
        adUnitHash: String,
        limitCount: Int? = null,
        limitHours: Int? = null,
    ): Boolean {
        val key = normalize(adUnitHash)
        if (key.isEmpty()) return false

        return synchronized(lock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cachedCount = prefs.getInt(COUNT_PREFIX + key, 0)
            val cachedHours = prefs.getInt(HOURS_PREFIX + key, 0)

            val effectiveCount = if ((limitCount ?: 0) > 0) limitCount!! else cachedCount
            val effectiveHours = if ((limitHours ?: 0) > 0) limitHours!! else cachedHours

            if (effectiveCount <= 0 || effectiveHours <= 0) return@synchronized false

            val history = loadTimestamps(context, key)
            val cutoff = System.currentTimeMillis() / 1000.0 - effectiveHours * 3600.0
            val recent = history.filter { it >= cutoff }
            recent.size >= effectiveCount
        }
    }

    // ---- Private helpers ----

    private fun normalize(s: String): String = s.trim().lowercase()

    private fun loadTimestamps(context: Context, normalizedKey: String): List<Double> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(TS_PREFIX + normalizedKey, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getDouble(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveTimestamps(context: Context, normalizedKey: String, timestamps: List<Double>) {
        val arr = JSONArray()
        timestamps.forEach { arr.put(it) }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(TS_PREFIX + normalizedKey, arr.toString()).apply()
    }
}
