package com.sickads.ads

/** Thrown when the SDK is called before [SickAds.configure] or with an invalid configuration. */
public sealed class SickAdsConfigurationError(message: String) : RuntimeException(message) {
    public class NotConfigured : SickAdsConfigurationError(
        "Call SickAds.configure(apiDomain, apiKey) before showing an ad."
    )
    public class EmptyAdUnitHash : SickAdsConfigurationError(
        "adUnitHash must not be blank."
    )
}

/** Thrown when the /api/v1/track request fails. */
public sealed class SickAdsTrackError(message: String) : RuntimeException(message) {
    public class NotConfigured : SickAdsTrackError(
        "Set apiDomain and apiKey via SickAds.configure, and pass a non-empty adUnitHash to showAd."
    )
    public class InvalidBaseUrl : SickAdsTrackError("Invalid apiDomain.")
    public class InvalidResponse : SickAdsTrackError(
        "Could not parse the track endpoint response."
    )
    public class HttpStatus(public val code: Int, public val bodyText: String?) : SickAdsTrackError(
        if (!bodyText.isNullOrBlank()) "Track endpoint returned $code: $bodyText"
        else "Track endpoint returned status code $code."
    )
}

/** Thrown when the frequency cap for the given ad unit has been reached. */
public class SickAdsLimitReachedException(
    public val adUnitHash: String,
    public val limitCount: Int,
    public val limitHours: Int,
) : RuntimeException(
    "Frequency cap reached for \"$adUnitHash\": $limitCount impression(s) per $limitHours h."
)

public enum class SickAdsPresentationError {
    NoPresenter;

    public val errorMessage: String
        get() = when (this) {
            NoPresenter -> "Could not find an Activity to present from. " +
                "Call SickAds.configure before showing an ad."
        }
}

/** Thrown when a foreground Activity cannot be found at show time. */
public class SickAdsPresentationException(
    public val presentationError: SickAdsPresentationError,
) : RuntimeException(presentationError.errorMessage)
