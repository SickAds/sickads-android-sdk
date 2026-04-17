package com.sickads.ads

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

internal object SickAdsTrackClient {

    suspend fun fetchTrack(context: Context, adUnitHash: String): SickAdsTrackResponse =
        withContext(Dispatchers.IO) {
            val baseUrl = SickAdsConfiguration.apiBaseUrl
                ?: throw SickAdsTrackError.NotConfigured()
            val apiKey = SickAdsConfiguration.apiKey?.takeIf { it.isNotEmpty() }
                ?: throw SickAdsTrackError.NotConfigured()

            val url = URL("$baseUrl/api/v1/track")
            val conn = url.openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Authorization", "ApiToken $apiKey")
                conn.doOutput = true
                conn.connectTimeout = 15_000
                conn.readTimeout = 15_000

                val body = JSONObject().apply {
                    put("unit_hash", adUnitHash)
                    put("device_id", SickAdsInstallationId.value(context))
                    val bundleId = context.packageName.takeIf { it.isNotEmpty() }
                    if (!bundleId.isNullOrEmpty()) put("bundle_id", bundleId)
                }

                OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { w ->
                    w.write(body.toString())
                    w.flush()
                }

                val code = conn.responseCode
                val responseBody = try {
                    (if (code in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader(StandardCharsets.UTF_8)
                        ?.readText()
                } catch (_: Exception) {
                    null
                }

                if (code !in 200..299) {
                    throw SickAdsTrackError.HttpStatus(code, responseBody)
                }

                if (responseBody.isNullOrBlank()) throw SickAdsTrackError.InvalidResponse()

                try {
                    val json = JSONObject(responseBody)
                    SickAdsTrackResponse(
                        adLink = json.getString("ad_link"),
                        timeoutSec = json.getInt("timeout_sec"),
                        limitCount = json.optInt("limit_count", 0).takeIf { it > 0 },
                        limitHours = json.optInt("limit_hours", 0).takeIf { it > 0 },
                        timerSeconds = json.optInt("timer_seconds", 0).takeIf { it > 0 },
                    )
                } catch (_: Exception) {
                    throw SickAdsTrackError.InvalidResponse()
                }
            } finally {
                conn.disconnect()
            }
        }
}
