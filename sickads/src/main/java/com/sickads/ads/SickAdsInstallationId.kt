package com.sickads.ads

import android.content.Context
import java.util.UUID

/**
 * Stable per-install device identifier (UUID v4), persisted in SharedPreferences.
 * Same storage key as the iOS counterpart so behaviour is consistent.
 */
internal object SickAdsInstallationId {

    private const val PREFS_NAME = "sickads"
    private const val KEY = "f8a31c2e9d045b67e4a108f3c6d2b951"

    @Volatile private var cached: String? = null
    private val lock = Any()

    fun value(context: Context): String {
        cached?.let { return it }
        return synchronized(lock) {
            cached?.let { return it }
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val stored = prefs.getString(KEY, null)
            if (stored != null && isValidUuid(stored)) {
                cached = stored
                stored
            } else {
                val fresh = UUID.randomUUID().toString().lowercase()
                prefs.edit().putString(KEY, fresh).apply()
                cached = fresh
                fresh
            }
        }
    }

    private fun isValidUuid(s: String): Boolean {
        return try {
            UUID.fromString(s)
            true
        } catch (_: IllegalArgumentException) {
            false
        }
    }
}
