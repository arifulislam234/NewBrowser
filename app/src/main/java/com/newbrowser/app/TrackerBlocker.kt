package com.newbrowser.app

import android.net.Uri

object TrackerBlocker {

    private val blockedDomains = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "analytics.google.com",
        "adservice.google.com",
        "scorecardresearch.com",
        "hotjar.com",
        "clarity.ms",
        "bat.bing.com",
        "analytics.tiktok.com",
        "pixel.facebook.com"
    )

    fun isBlocked(url: String): Boolean {
        val host = try {
            Uri.parse(url).host?.lowercase() ?: return false
        } catch (_: Exception) {
            return false
        }

        return blockedDomains.any { domain ->
            host == domain || host.endsWith(".$domain")
        }
    }
}
