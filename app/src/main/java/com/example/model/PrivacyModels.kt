package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.OnionViolet
import com.example.ui.theme.RoseContainer

enum class DohProvider(
    val displayName: String,
    val dohUri: String,
    val bootstrapIp: String
) {
    CLOUDFLARE(
        displayName = "Cloudflare DoH",
        dohUri = "https://mozilla.cloudflare-dns.com/dns-query",
        bootstrapIp = "1.1.1.1"
    ),
    QUAD9(
        displayName = "Quad9 DoH",
        dohUri = "https://dns.quad9.net/dns-query",
        bootstrapIp = "9.9.9.9"
    )
}

enum class SearchEngine(
    val displayName: String,
    val homeUrl: String,
    val searchUrlTemplate: String
) {
    DUCKDUCKGO(
        displayName = "DuckDuckGo",
        homeUrl = "https://duckduckgo.com",
        searchUrlTemplate = "https://duckduckgo.com/?q=%s&kae=d&kp=-2"
    ),
    STARTPAGE(
        displayName = "Startpage",
        homeUrl = "https://www.startpage.com",
        searchUrlTemplate = "https://www.startpage.com/sp/search?query=%s"
    )
}

enum class ContainerProfile(
    val contextId: String,
    val label: String,
    val shortCode: String,
    val accentColor: Color
) {
    DEFAULT("veil-container-default", "Stealth Default", "DEF", EmeraldSignal),
    PERSONAL("veil-container-personal", "Personal Vault", "PER", CyanContainer),
    WORK("veil-container-work", "Work Sandbox", "WRK", GoldContainer),
    FINANCE("veil-container-finance", "Finance Isolated", "FIN", RoseContainer),
    ONION_LAB("veil-container-onion", "Onion Lab", "TOR", OnionViolet)
}

enum class PrivacyCategory(val title: String) {
    NETWORK("Network & Routing"),
    SHIELD("Tracker & Ad Shield"),
    FINGERPRINT("Anti-Fingerprinting"),
    ISOLATION("Session & Isolation"),
    ENGINE("Engine & Telemetry")
}

/**
 * Complete state model controlling all 28 anonymity and privacy protections.
 */
data class PrivacyConfig(
    // 1. IP address masking (active via Proxy or Tor)
    val ipMaskingEnabled: Boolean = true,
    // 2. Multi-hop onion routing (tor-android)
    val torOnionRoutingEnabled: Boolean = false,
    // 3. Top bar VPN/Proxy switcher enabled
    val proxySwitcherAvailable: Boolean = true,
    // 4. HTTPS-Only Mode
    val httpsOnlyMode: Boolean = true,
    // 5. Encrypted DNS / DoH (TRR mode 3)
    val dohEnabled: Boolean = true,
    val dohProvider: DohProvider = DohProvider.CLOUDFLARE,
    // 6. WebRTC leak protection
    val webRtcLeakProtection: Boolean = true,
    // 7. .onion service support when Tor active
    val onionServiceSupport: Boolean = true,
    // 8. Third-party tracker blocking (AntiTracking.STRICT)
    val strictTrackerBlocking: Boolean = true,
    // 9. Built-in ad blocking
    val adBlockingEnabled: Boolean = true,
    // 10. First-party cookie isolation (cookieBehavior = 5)
    val firstPartyCookieIsolation: Boolean = true,
    // 11. Automatic session wiping on app exit/background
    val autoWipeOnBackground: Boolean = true,
    // 12. URL tracking parameter stripping
    val urlParamStripping: Boolean = true,
    // 13. Referrer header trimming (XOriginPolicy = 2)
    val referrerTrimming: Boolean = true,
    // 14. CNAME cloaking defense
    val cnameCloakingDefense: Boolean = true,
    // 15. Canvas & WebGL fingerprint blocking
    val canvasWebGlBlocking: Boolean = true,
    // 16. AudioContext fingerprint protection
    val audioContextProtection: Boolean = true,
    // 17. Window size letterboxing
    val windowLetterboxing: Boolean = true,
    // 18. Font enumeration blocking
    val fontEnumerationBlocking: Boolean = true,
    // 19. User-Agent & HTTP header spoofing
    val userAgentHeaderSpoofing: Boolean = true,
    // 20. Hardware concurrency & memory masking
    val hardwareConcurrencyMasking: Boolean = true,
    // 21. Timezone & locale spoofing (UTC)
    val timezoneLocaleSpoofing: Boolean = true,
    // 22. One-click Burn / New Identity
    val burnIdentityReady: Boolean = true,
    // 23. Isolated multi-account container tabs
    val containerIsolationEnabled: Boolean = true,
    // 24. Strict permission blocking (camera/mic/geo/sensors auto-denied)
    val strictPermissionBlocking: Boolean = true,
    // 25. Global JavaScript & WebAssembly execution (true = allowed, false = hardened no-JS/no-Wasm)
    val javaScriptAndWasmEnabled: Boolean = true,
    // 26. Zero-telemetry policy
    val zeroTelemetryPolicy: Boolean = true,
    // 27. Private search engine default
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    // 28. RAM-only execution (usePrivateMode = true on every session)
    val ramOnlyExecution: Boolean = true
) {
    fun activeProtectionCount(isProxyOrTorConnected: Boolean): Int {
        var count = 0
        if (isProxyOrTorConnected || ipMaskingEnabled) count++ // 1
        if (torOnionRoutingEnabled) count++                    // 2
        if (proxySwitcherAvailable) count++                    // 3
        if (httpsOnlyMode) count++                             // 4
        if (dohEnabled) count++                                // 5
        if (webRtcLeakProtection) count++                      // 6
        if (onionServiceSupport) count++                       // 7
        if (strictTrackerBlocking) count++                     // 8
        if (adBlockingEnabled) count++                         // 9
        if (firstPartyCookieIsolation) count++                 // 10
        if (autoWipeOnBackground) count++                      // 11
        if (urlParamStripping) count++                         // 12
        if (referrerTrimming) count++                          // 13
        if (cnameCloakingDefense) count++                      // 14
        if (canvasWebGlBlocking) count++                       // 15
        if (audioContextProtection) count++                    // 16
        if (windowLetterboxing) count++                        // 17
        if (fontEnumerationBlocking) count++                   // 18
        if (userAgentHeaderSpoofing) count++                   // 19
        if (hardwareConcurrencyMasking) count++                // 20
        if (timezoneLocaleSpoofing) count++                    // 21
        if (burnIdentityReady) count++                         // 22
        if (containerIsolationEnabled) count++                 // 23
        if (strictPermissionBlocking) count++                  // 24
        if (!javaScriptAndWasmEnabled) count++                 // 25 (hardened when JS/Wasm disabled)
        if (zeroTelemetryPolicy) count++                       // 26
        count++                                                // 27 (DuckDuckGo / Startpage active)
        if (ramOnlyExecution) count++                          // 28
        return count
    }

    companion object {
        const val SPOOFED_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0"
        const val SPOOFED_ACCEPT_LANGUAGE = "en-US,en;q=0.5"
    }
}
