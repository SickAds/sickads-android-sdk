package com.sickads.ads

import android.content.Context
import androidx.startup.Initializer
import com.sickads.ads.internal.SickAdsActivityResolver

/** Registered via `androidx.startup` — no manual `initialize()` call required in the host app. */
public class SickAdsStartupInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val app = context.applicationContext as android.app.Application
        SickAdsActivityResolver.install(app)
        // Pre-generate the installation ID and warm up the prefs file.
        SickAdsInstallationId.value(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
