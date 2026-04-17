package com.sickads.ads.internal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import com.sickads.ads.SickAds
import com.sickads.ads.SickAdsImpressionsStore
import com.sickads.ads.SickAdsTrackResponse

internal class SickAdsAdActivity : ComponentActivity() {

    companion object {
        const val EXTRA_AD_UNIT_HASH = "sickads_ad_unit_hash"
        const val EXTRA_TRACK_RESPONSE = "sickads_track_response"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val adUnitHash = intent.getStringExtra(EXTRA_AD_UNIT_HASH) ?: run {
            SickAds.deliverResult(Result.failure(IllegalStateException("Missing adUnitHash.")))
            finish()
            return
        }

        @Suppress("DEPRECATION")
        val track: SickAdsTrackResponse = intent.getParcelableExtra(EXTRA_TRACK_RESPONSE) ?: run {
            SickAds.deliverResult(Result.failure(IllegalStateException("Missing track response.")))
            finish()
            return
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                SickAds.deliverResult(Result.failure(Exception("Dismissed by user.")))
                finish()
            }
        })

        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(color = Color.Transparent) {
                    SickAdsAdRoot(
                        trackResponse = track,
                        onMediationCompleted = {
                            SickAdsImpressionsStore.recordCompletion(applicationContext, adUnitHash)
                        },
                        onComplete = { result ->
                            SickAds.deliverResult(result)
                            finish()
                        },
                    )
                }
            }
        }
    }
}
