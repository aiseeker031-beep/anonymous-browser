package com.example.privacy

import android.net.Uri
import java.util.Locale

/**
 * Built-in Ad, Third-Party Tracker, and CNAME-Cloaking Blocklist (Features #8, #9, #14).
 * Enforced both in Kotlin NavigationDelegate and synchronized to the built-in GeckoView WebExtension.
 */
object AdAndTrackerBlocklist {

    val adDomains: List<String> = listOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "pagead2.googlesyndication.com", "ads.google.com",
        "adnxs.com", "adsrvr.org", "amazon-adsystem.com", "criteo.com", "criteo.net",
        "outbrain.com", "taboola.com", "pubmatic.com", "rubiconproject.com",
        "openx.net", "casalemedia.com", "moatads.com", "adsafeprotected.com",
        "media.net", "yieldmo.com", "sharethrough.com", "teads.tv", "popads.net",
        "propellerads.com", "revcontent.com", "mgid.com", "smartadserver.com",
        "adcolony.com", "applovin.com", "unityads.unity3d.com", "vungle.com",
        "inmobi.com", "33across.com", "indexww.com", "lijit.com", "bidswitch.net"
    )

    val trackerDomains: List<String> = listOf(
        "google-analytics.com", "googletagmanager.com", "analytics.google.com",
        "stats.g.doubleclick.net", "connect.facebook.net", "pixel.facebook.com",
        "tr.snapchat.com", "analytics.tiktok.com", "bat.bing.com", "clarity.ms",
        "hotjar.com", "fullstory.com", "mixpanel.com", "segment.io", "segment.com",
        "amplitude.com", "heap.io", "heapanalytics.com", "newrelic.com", "nr-data.net",
        "sentry.io", "bugsnag.com", "scorecardresearch.com", "quantserve.com",
        "chartbeat.com", "chartbeat.net", "omtrdc.net", "demdex.net",
        "everesttech.net", "krxd.net", "bluekai.com", "rlcdn.com", "tapad.com",
        "branch.io", "appsflyer.com", "adjust.com", "kochava.com", "singular.net",
        "mouseflow.com", "crazyegg.com", "kissmetrics.com", "pardot.com"
    )

    private val cnameCloakedPrefixes = listOf(
        "smetrics.", "metrics.", "om.", "omniture.", "trk.", "track.",
        "tracking.", "pixel.", "telemetry.", "beacon.", "collect.", "eulerian."
    )

    private val adSet = adDomains.toHashSet()
    private val trackerSet = trackerDomains.toHashSet()

    fun isBlockedAdUrl(url: String): Boolean {
        val host = extractHost(url) ?: return false
        return matchesSet(host, adSet)
    }

    fun isBlockedTrackerOrCname(url: String, checkCname: Boolean): Boolean {
        val host = extractHost(url) ?: return false
        if (matchesSet(host, trackerSet)) return true
        if (checkCname && cnameCloakedPrefixes.any { host.startsWith(it) || host.contains(".$it") }) {
            return true
        }
        return false
    }

    private fun extractHost(url: String): String? =
        runCatching { Uri.parse(url).host?.lowercase(Locale.ROOT) }.getOrNull()

    private fun matchesSet(host: String, domainSet: Set<String>): Boolean {
        if (host in domainSet) return true
        val parts = host.split('.')
        for (i in 1 until parts.size - 1) {
            val candidate = parts.subList(i, parts.size).joinToString(".")
            if (candidate in domainSet) return true
        }
        return false
    }
}
