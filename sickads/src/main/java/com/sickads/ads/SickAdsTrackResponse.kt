package com.sickads.ads

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** Response from `POST /api/v1/track`. Parcelable so it can be passed in an Intent extra. */
@Parcelize
public data class SickAdsTrackResponse(
    val adLink: String,
    val timeoutSec: Int,
    val limitCount: Int?,
    val limitHours: Int?,
    val timerSeconds: Int?,
) : Parcelable
