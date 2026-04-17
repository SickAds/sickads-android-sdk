package com.sickads.ads.internal

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sickads.ads.SickAdsTrackResponse
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.max

internal enum class SickAdsAdStep {
    Loading,
    YellowBlocks,
    SearchResults,
    AdSite,
}

internal class SickAdsAdViewModel(
    application: Application,
    trackResponse: SickAdsTrackResponse,
) : AndroidViewModel(application) {

    /** Duration of the step-3 countdown in seconds (mirrors iOS `mediationCountdownSeconds`). */
    val mediationCountdownSeconds: Int =
        max(1, trackResponse.timerSeconds ?: trackResponse.timeoutSec)

    /** URL to load in the WebView — from the server, not hardcoded. */
    val startUri: Uri = Uri.parse(trackResponse.adLink.trim().ifBlank { "about:blank" })

    /**
     * Fired **once** when the user reaches step 3 (timer starts).
     * This is the "mediation completed" event that counts as an impression.
     */
    var onMediationCompleted: (() -> Unit)? = null

    var mainFrameRedirectCount by mutableIntStateOf(0)
        private set

    var isLoading by mutableStateOf(true)
        private set

    var showReward by mutableStateOf(false)
        private set

    val currentStep: SickAdsAdStep
        get() = when {
            isLoading -> SickAdsAdStep.Loading
            mainFrameRedirectCount <= 1 -> SickAdsAdStep.YellowBlocks
            mainFrameRedirectCount <= 2 -> SickAdsAdStep.SearchResults
            else -> SickAdsAdStep.AdSite
        }

    var remainingSeconds by mutableIntStateOf(mediationCountdownSeconds)
        private set

    var reloadKey by mutableStateOf(UUID.randomUUID())
        private set

    private var lastMainFrameNormalizedURL: String? = null
    private var adCountdownStarted = false
    private var didFireMediationCompleted = false
    private var countdownJob: Job? = null
    private var countdownDeadlineMs: Long? = null

    fun resetFromWebReload() {
        mainFrameRedirectCount = 0
        lastMainFrameNormalizedURL = null
        adCountdownStarted = false
        didFireMediationCompleted = false
        showReward = false
        countdownJob?.cancel()
        countdownJob = null
        countdownDeadlineMs = null
        remainingSeconds = mediationCountdownSeconds
    }

    fun setWebLoading(loading: Boolean) {
        isLoading = loading
    }

    fun handleCollectTap() {
        countdownJob?.cancel()
        countdownJob = null
    }

    fun handleMainFrameNavigation(uri: Uri?) {
        if (uri == null) return
        val normalized = normalizedUri(uri)
        if (normalized == lastMainFrameNormalizedURL) return
        lastMainFrameNormalizedURL = normalized
        mainFrameRedirectCount += 1

        if (mainFrameRedirectCount >= 3 && !adCountdownStarted && !showReward) {
            adCountdownStarted = true
            startCountdown()
        }
    }

    fun refreshCountdownIfNeeded() {
        if (countdownDeadlineMs == null || showReward) return
        syncRemainingSecondsWithDeadline()
        if (countdownDeadlineMs != null && (countdownJob == null || !countdownJob!!.isActive)) {
            startCountdownLoop()
        }
    }

    private fun startCountdown() {
        // Fire the "mediation completed" event exactly once when the timer begins.
        if (!didFireMediationCompleted) {
            didFireMediationCompleted = true
            onMediationCompleted?.invoke()
        }

        countdownJob?.cancel()
        remainingSeconds = mediationCountdownSeconds
        countdownDeadlineMs = System.currentTimeMillis() + remainingSeconds * 1000L
        startCountdownLoop()
    }

    private fun startCountdownLoop() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                syncRemainingSecondsWithDeadline()
            }
        }
    }

    private fun syncRemainingSecondsWithDeadline() {
        val deadline = countdownDeadlineMs ?: return
        val secondsLeft = max(
            0,
            ceil((deadline - System.currentTimeMillis()) / 1000.0).toInt()
        )
        if (secondsLeft > 0) {
            remainingSeconds = secondsLeft
        } else {
            countdownJob?.cancel()
            countdownJob = null
            countdownDeadlineMs = null
            remainingSeconds = 0
            showReward = true
        }
    }

    private fun normalizedUri(uri: Uri): String =
        uri.buildUpon().fragment(null).build().toString()

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }
}
