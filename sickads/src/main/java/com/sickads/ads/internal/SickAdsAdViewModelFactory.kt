package com.sickads.ads.internal

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sickads.ads.SickAdsTrackResponse

internal class SickAdsAdViewModelFactory(
    private val trackResponse: SickAdsTrackResponse,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SickAdsAdViewModel::class.java)) {
            // Application context is needed by AndroidViewModel; we access it via a static ref here.
            // The Activity's application is the reliable source at creation time.
            val app = SickAdsActivityResolver.currentResumedActivity()?.application
                ?: throw IllegalStateException("No resumed activity to provide Application.")
            return SickAdsAdViewModel(app as Application, trackResponse) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
