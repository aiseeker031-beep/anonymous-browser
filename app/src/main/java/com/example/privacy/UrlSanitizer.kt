package com.example.privacy

import android.net.Uri
import com.example.model.SearchEngine
import java.net.URLEncoder
import java.util.Locale

data class SanitizedUrlResult(
    val url: String,
    val strippedCount: Int,
    val upgradedToHttps: Boolean,
    val isOnion: Boolean
)

/**
 * Enforces:
 * - Feature #4: HTTPS-Only Mode upgrade for clearnet URLs
 * - Feature #7: .onion domain detection & safe formatting
 * - Feature #12: URL tracking parameter stripping (utm_*, fbclid, gclid, mc_eid, etc.)
 * - Feature #27: Private search engine default (DuckDuckGo / Startpage)
 */
object UrlSanitizer {

    private val exactTrackingParams = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid",
        "mc_eid", "mc_cid", "igshid", "msclkid", "yclid",
        "_hsenc", "_hsmi", "mkt_tok", "spm", "ref_src", "ref_url",
        "oly_anon_id", "oly_enc_id", "vero_id", "wickedid", "si",
        "ttclid", "twclid", "sclid", "epik", "scid"
    )

    private val domainPattern = Regex(
        """^(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\.)+[a-zA-Z]{2,63}(?::\d{1,5})?(?:/.*)?$"""
    )

    fun resolveInput(
        rawInput: String,
        searchEngine: SearchEngine,
        httpsOnly: Boolean,
        stripTrackingParams: Boolean
    ): SanitizedUrlResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return SanitizedUrlResult("", 0, upgradedToHttps = false, isOnion = false)
        }

        val lower = trimmed.lowercase(Locale.ROOT)
        val hasScheme = lower.startsWith("https://") || lower.startsWith("http://")
        val looksLikeOnion = lower.contains(".onion") && !trimmed.contains(" ")
        val looksLikeUrl = hasScheme || looksLikeOnion ||
            (!trimmed.contains(" ") && (domainPattern.matches(trimmed) || lower.startsWith("localhost")))

        val initialUrl = when {
            hasScheme -> trimmed
            looksLikeOnion -> "http://$trimmed"
            looksLikeUrl -> if (httpsOnly) "https://$trimmed" else "http://$trimmed"
            else -> {
                val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
                String.format(Locale.ROOT, searchEngine.searchUrlTemplate, encoded)
            }
        }

        return sanitizeUrl(
            url = initialUrl,
            httpsOnly = httpsOnly,
            stripTrackingParams = stripTrackingParams
        )
    }

    fun sanitizeUrl(
        url: String,
        httpsOnly: Boolean,
        stripTrackingParams: Boolean
    ): SanitizedUrlResult {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("data:")) {
            return SanitizedUrlResult(url, 0, upgradedToHttps = false, isOnion = false)
        }

        val parsed = runCatching { Uri.parse(url) }.getOrNull()
            ?: return SanitizedUrlResult(url, 0, upgradedToHttps = false, isOnion = false)

        val host = parsed.host?.lowercase(Locale.ROOT).orEmpty()
        val isOnion = host.endsWith(".onion")
        val isLocal = host == "127.0.0.1" || host == "localhost"

        var scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: if (isOnion) "http" else "https"
        var upgraded = false
        if (httpsOnly && !isOnion && !isLocal && scheme == "http") {
            scheme = "https"
            upgraded = true
        }

        var strippedCount = 0
        val builder = parsed.buildUpon().scheme(scheme)

        if (stripTrackingParams && !parsed.encodedQuery.isNullOrEmpty()) {
            builder.clearQuery()
            val queryNames = runCatching { parsed.queryParameterNames }.getOrDefault(emptySet())
            for (name in queryNames) {
                val lowerName = name.lowercase(Locale.ROOT)
                if (lowerName.startsWith("utm_") || lowerName in exactTrackingParams) {
                    strippedCount++
                } else {
                    val values = runCatching { parsed.getQueryParameters(name) }.getOrDefault(emptyList())
                    for (value in values) {
                        builder.appendQueryParameter(name, value)
                    }
                }
            }
        }

        return SanitizedUrlResult(
            url = builder.build().toString(),
            strippedCount = strippedCount,
            upgradedToHttps = upgraded,
            isOnion = isOnion
        )
    }

    fun isOnionUrl(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        return host.endsWith(".onion")
    }
}
