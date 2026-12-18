package com.example.privacy

import android.content.Context
import com.example.model.PrivacyConfig
import com.example.model.ProxyConnectionState
import com.example.model.ProxyProtocol
import java.io.File

/**
 * Generates the GeckoView YAML runtime configuration file (passed to GeckoRuntimeSettings.Builder.configFilePath)
 * enforcing all Gecko about:config privacy, proxy, DoH, anti-fingerprinting, and zero-telemetry preferences.
 */
object GeckoPrivacyConfigWriter {

    private const val CONFIG_FILE_NAME = "veil-geckoview-config.yaml"

    fun writeConfigFile(
        context: Context,
        config: PrivacyConfig,
        proxyState: ProxyConnectionState
    ): File {
        val file = File(context.filesDir, CONFIG_FILE_NAME)
        val yaml = buildYaml(config, proxyState)
        file.writeText(yaml, Charsets.UTF_8)
        return file
    }

    fun buildYaml(
        config: PrivacyConfig,
        proxyState: ProxyConnectionState
    ): String {
        val prefs = linkedMapOf<String, Any>()

        // 1 & 2 & 7: IP Masking, SOCKS5/HTTP Proxy, Tor Multi-Hop & .onion support
        when (proxyState) {
            is ProxyConnectionState.TorConnected -> {
                prefs["network.proxy.type"] = 1
                prefs["network.proxy.socks"] = "127.0.0.1"
                prefs["network.proxy.socks_port"] = proxyState.socksPort
                prefs["network.proxy.socks_version"] = 5
                prefs["network.proxy.socks_remote_dns"] = true
                prefs["network.proxy.http"] = ""
                prefs["network.proxy.http_port"] = 0
                prefs["network.proxy.ssl"] = ""
                prefs["network.proxy.ssl_port"] = 0
                prefs["network.dns.blockDotOnion"] = !config.onionServiceSupport
            }
            is ProxyConnectionState.ConnectedProxy -> {
                val node = proxyState.node
                prefs["network.proxy.type"] = 1
                if (node.protocol == ProxyProtocol.SOCKS5) {
                    prefs["network.proxy.socks"] = node.host
                    prefs["network.proxy.socks_port"] = node.port
                    prefs["network.proxy.socks_version"] = 5
                    prefs["network.proxy.socks_remote_dns"] = true
                    prefs["network.proxy.http"] = ""
                    prefs["network.proxy.http_port"] = 0
                    prefs["network.proxy.ssl"] = ""
                    prefs["network.proxy.ssl_port"] = 0
                } else {
                    prefs["network.proxy.http"] = node.host
                    prefs["network.proxy.http_port"] = node.port
                    prefs["network.proxy.ssl"] = node.host
                    prefs["network.proxy.ssl_port"] = node.port
                    prefs["network.proxy.socks"] = ""
                    prefs["network.proxy.socks_port"] = 0
                    prefs["network.proxy.socks_remote_dns"] = true
                }
                prefs["network.dns.blockDotOnion"] = true
            }
            else -> {
                prefs["network.proxy.type"] = 0
                prefs["network.proxy.socks_remote_dns"] = true
                prefs["network.dns.blockDotOnion"] = !config.torOnionRoutingEnabled
            }
        }

        // 4: HTTPS-Only Mode
        prefs["dom.security.https_only_mode"] = config.httpsOnlyMode
        prefs["dom.security.https_only_mode_pbm"] = config.httpsOnlyMode
        prefs["dom.security.https_only_mode_ever_enabled"] = config.httpsOnlyMode

        // 5: Encrypted DNS / DoH (TRR mode 3 = Strict DoH, fallback disabled)
        prefs["network.trr.mode"] = if (config.dohEnabled && !config.torOnionRoutingEnabled) 3 else 5
        prefs["network.trr.uri"] = config.dohProvider.dohUri
        prefs["network.trr.custom_uri"] = config.dohProvider.dohUri
        prefs["network.trr.bootstrapAddress"] = config.dohProvider.bootstrapIp

        // 6: WebRTC Leak Protection
        prefs["media.peerconnection.enabled"] = !config.webRtcLeakProtection
        prefs["media.peerconnection.ice.default_address_only"] = config.webRtcLeakProtection
        prefs["media.peerconnection.ice.no_host"] = config.webRtcLeakProtection
        prefs["media.peerconnection.ice.proxy_only_if_behind_proxy"] = config.webRtcLeakProtection
        prefs["media.navigator.enabled"] = !config.webRtcLeakProtection

        // 8 & 14: Third-party tracker blocking & CNAME cloaking defense
        prefs["privacy.trackingprotection.enabled"] = config.strictTrackerBlocking
        prefs["privacy.trackingprotection.pbmode.enabled"] = config.strictTrackerBlocking
        prefs["privacy.trackingprotection.socialtracking.enabled"] = config.strictTrackerBlocking
        prefs["privacy.trackingprotection.cryptomining.enabled"] = config.strictTrackerBlocking
        prefs["privacy.trackingprotection.fingerprinting.enabled"] = config.strictTrackerBlocking
        prefs["network.dns.disablePrefetch"] = true
        prefs["network.prefetch-next"] = false
        prefs["network.predictor.enabled"] = false

        // 10: First-party cookie isolation (Total Cookie Protection)
        prefs["network.cookie.cookieBehavior"] = if (config.firstPartyCookieIsolation) 5 else 4
        prefs["privacy.partition.network_state"] = config.firstPartyCookieIsolation

        // 13: Referrer header trimming (Cross-origin strict policy)
        prefs["network.http.referer.XOriginPolicy"] = if (config.referrerTrimming) 2 else 0
        prefs["network.http.referer.XOriginTrimmingPolicy"] = if (config.referrerTrimming) 2 else 0

        // 15, 16, 21: Resist Fingerprinting (Canvas, WebGL, AudioContext, UTC Timezone & Locale)
        val rfp = config.canvasWebGlBlocking || config.audioContextProtection || config.timezoneLocaleSpoofing
        prefs["privacy.resistFingerprinting"] = rfp
        prefs["webgl.disabled"] = config.canvasWebGlBlocking
        prefs["webgl.enable-webgl2"] = !config.canvasWebGlBlocking
        prefs["dom.webaudio.enabled"] = true // Protected via resistFingerprinting noise/clamping

        // 17: Window size letterboxing
        prefs["privacy.resistFingerprinting.letterboxing"] = config.windowLetterboxing

        // 18: Font enumeration blocking
        prefs["browser.display.use_document_fonts"] = if (config.fontEnumerationBlocking) 0 else 1

        // 19: User-Agent & HTTP header spoofing
        if (config.userAgentHeaderSpoofing) {
            prefs["general.useragent.override"] = PrivacyConfig.SPOOFED_USER_AGENT
            prefs["intl.accept_languages"] = "en-US, en"
        }

        // 20: Hardware concurrency & memory masking
        prefs["dom.maxHardwareConcurrency"] = if (config.hardwareConcurrencyMasking) 2 else 8

        // 25: Global JavaScript & WebAssembly toggle
        prefs["javascript.enabled"] = config.javaScriptAndWasmEnabled
        prefs["javascript.options.wasm"] = config.javaScriptAndWasmEnabled

        // 26: Zero-Telemetry Policy
        if (config.zeroTelemetryPolicy) {
            prefs["toolkit.telemetry.enabled"] = false
            prefs["toolkit.telemetry.unified"] = false
            prefs["toolkit.telemetry.archive.enabled"] = false
            prefs["toolkit.telemetry.server"] = ""
            prefs["datareporting.healthreport.uploadEnabled"] = false
            prefs["datareporting.policy.dataSubmissionEnabled"] = false
            prefs["app.shield.optoutstudies.enabled"] = false
            prefs["browser.discovery.enabled"] = false
            prefs["breakpad.reportURL"] = ""
            prefs["browser.tabs.crashReporting.sendReport"] = false
            prefs["network.captive-portal-service.enabled"] = false
            prefs["network.connectivity-service.enabled"] = false
            prefs["geo.enabled"] = false
            prefs["beacon.enabled"] = false
            prefs["browser.send_pings"] = false
        }

        // 28: RAM-only disk cache disabled
        if (config.ramOnlyExecution) {
            prefs["browser.cache.disk.enable"] = false
            prefs["browser.cache.memory.enable"] = true
            prefs["browser.sessionstore.privacy_level"] = 2
            prefs["browser.privatebrowsing.autostart"] = true
        }

        val sb = StringBuilder()
        sb.appendLine("prefs:")
        for ((key, value) in prefs) {
            when (value) {
                is Boolean -> sb.appendLine("  $key: $value")
                is Int -> sb.appendLine("  $key: $value")
                is String -> sb.appendLine("  $key: \"${value.replace("\"", "\\\"")}\"")
            }
        }
        return sb.toString()
    }
}
