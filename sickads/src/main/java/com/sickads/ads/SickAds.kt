package com.sickads.ads

import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import com.sickads.ads.internal.SickAdsActivityResolver
import com.sickads.ads.internal.SickAdsAdActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Public entry point — mirrors the iOS `SickAds` enum API exactly:
 *   - [configure]       → `SickAds.configure(apiDomain:apiKey:)`
 *   - [isLimitReached]  → `SickAds.isLimitReached(adUnitHash:)`
 *   - [showAd]          → `SickAds.showAd(adUnitHash:completion:)`
 */
public object SickAds {

    @Volatile private var pendingResult: ((Result<Unit>) -> Unit)? = null
    private val scope = CoroutineScope(Dispatchers.Main.immediate)

    // ---- Public API ----

    /**
     * Configures the SDK. Call once, e.g. in your Application or before the first ad.
     *
     * @param apiDomain  Host name or full origin of the API server (scheme optional).
     * @param apiKey     Your account API key (sent as `Authorization: ApiToken <key>`).
     */
    public fun configure(apiDomain: String, apiKey: String) {
        val trimmedKey = apiKey.trim()
        SickAdsConfiguration.apiKey = trimmedKey
        SickAdsConfiguration.apiBaseUrl = SickAdsConfiguration.normalizedApiBaseUrl(apiDomain)
    }

    /**
     * Returns `true` if the locally-cached frequency cap for [adUnitHash] has been reached.
     * The SDK also enforces this automatically inside [showAd]; call this if you want to react
     * beforehand (show a different ad provider, hide the reward button, etc.).
     */
    public fun isLimitReached(adUnitHash: String): Boolean {
        val ctx = appContext() ?: return false
        return SickAdsImpressionsStore.isLimitReached(ctx, adUnitHash.trim().lowercase())
    }

    /**
     * Fetches a campaign link from the server and presents the full-screen ad UI.
     *
     * @param adUnitHash  The unit hash from your dashboard.
     * @param onResult    Called on the main thread with [Result.success] after the user collects
     *                    the reward, or [Result.failure] on error / user dismissal.
     */
    public fun showAd(adUnitHash: String, onResult: (Result<Unit>) -> Unit) {
        val ctx = appContext()
        if (ctx == null) {
            onResult(Result.failure(SickAdsPresentationException(SickAdsPresentationError.NoPresenter)))
            return
        }

        if (!SickAdsConfiguration.isConfigured) {
            onResult(Result.failure(SickAdsConfigurationError.NotConfigured()))
            return
        }

        val hash = adUnitHash.trim()
        if (hash.isEmpty()) {
            onResult(Result.failure(SickAdsConfigurationError.EmptyAdUnitHash()))
            return
        }

        if (SickAdsImpressionsStore.isLimitReached(ctx, hash)) {
            onResult(Result.failure(SickAdsLimitReachedException(hash, 0, 0)))
            return
        }

        val activity = SickAdsActivityResolver.currentResumedActivity() as? ComponentActivity
        if (activity == null) {
            onResult(Result.failure(SickAdsPresentationException(SickAdsPresentationError.NoPresenter)))
            return
        }

        if (pendingResult != null) {
            onResult(Result.failure(IllegalStateException("Another ad is already being shown.")))
            return
        }

        scope.launch {
            val track = try {
                SickAdsTrackClient.fetchTrack(ctx, hash)
            } catch (e: Exception) {
                onResult(Result.failure(e))
                return@launch
            }

            SickAdsImpressionsStore.cacheLimits(ctx, hash, track.limitCount, track.limitHours)

            if (SickAdsImpressionsStore.isLimitReached(ctx, hash, track.limitCount, track.limitHours)) {
                val count = track.limitCount ?: 0
                val hours = track.limitHours ?: 0
                onResult(Result.failure(SickAdsLimitReachedException(hash, count, hours)))
                return@launch
            }

            pendingResult = onResult

            val intent = Intent(activity, SickAdsAdActivity::class.java).apply {
                putExtra(SickAdsAdActivity.EXTRA_AD_UNIT_HASH, hash)
                putExtra(SickAdsAdActivity.EXTRA_TRACK_RESPONSE, track)
            }
            activity.startActivity(intent)
        }
    }

    // ---- Internal ----

    internal fun deliverResult(result: Result<Unit>) {
        val cb = pendingResult
        pendingResult = null
        cb?.invoke(result)
    }

    private fun appContext(): Context? =
        SickAdsActivityResolver.currentResumedActivity()?.applicationContext
}
