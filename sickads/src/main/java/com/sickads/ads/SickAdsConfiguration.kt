package com.sickads.ads

import java.net.URL

internal object SickAdsConfiguration {

    @Volatile var apiBaseUrl: String? = null
    @Volatile var apiKey: String? = null

    val isConfigured: Boolean
        get() = apiBaseUrl != null && !apiKey.isNullOrEmpty()

    /**
     * Mirrors iOS `SickAdsConfiguration.normalizedAPIBaseURL(from:)`:
     *  1. Trim whitespace; empty → null.
     *  2. If no "://" present, prepend "https://".
     *  3. Parse; require non-empty host.
     *  4. Return origin only: scheme.lowercase + host + optional port, no path/query/fragment.
     */
    fun normalizedApiBaseUrl(domain: String): String? {
        var s = domain.trim()
        if (s.isEmpty()) return null
        if (!s.contains("://")) {
            s = "https://$s"
        }
        return try {
            val url = URL(s)
            val host = url.host?.takeIf { it.isNotEmpty() } ?: return null
            val scheme = url.protocol?.lowercase() ?: "https"
            val port = url.port
            if (port > 0 && port != url.defaultPort) {
                "$scheme://$host:$port"
            } else {
                "$scheme://$host"
            }
        } catch (_: Exception) {
            null
        }
    }
}
