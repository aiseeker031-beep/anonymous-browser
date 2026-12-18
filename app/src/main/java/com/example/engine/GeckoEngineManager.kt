package com.example.engine

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.example.model.ContainerProfile
import com.example.model.PermissionBlockEvent
import com.example.model.PrivacyConfig
import com.example.model.ProxyConnectionState
import com.example.model.ProxyProtocol
import com.example.privacy.AdAndTrackerBlocklist
import com.example.privacy.GeckoPrivacyConfigWriter
import com.example.privacy.UrlSanitizer
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import java.util.concurrent.ConcurrentHashMap

interface GeckoSessionCallbacks {
    fun onTitleChanged(tabId: String, title: String)
    fun onLocationChanged(tabId: String, url: String, isSecure: Boolean, isOnion: Boolean)
    fun onProgressChanged(tabId: String, progress: Int, isLoading: Boolean)
    fun onHistoryStateChanged(tabId: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onTrackerBlocked(tabId: String)
    fun onAdBlocked(tabId: String)
    fun onParamsStripped(tabId: String, count: Int)
    fun onPermissionBlocked(event: PermissionBlockEvent)
    fun onOnionBlockedWithoutTor(url: String)
}

/**
 * Owns the Mozilla GeckoRuntime, built-in privacy/proxy WebExtension bridge,
 * RAM-only isolated GeckoSessions per container tab, and strict PermissionDelegate.
 */
class GeckoEngineManager(
    private val appContext: Context,
    private val callbacks: GeckoSessionCallbacks
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessions = ConcurrentHashMap<String, GeckoSession>()

    @Volatile
    private var currentConfig: PrivacyConfig = PrivacyConfig()

    @Volatile
    private var currentProxyState: ProxyConnectionState = ProxyConnectionState.Direct

    @Volatile
    private var activeTabIdForTelemetry: String = ""

    private var bridgePort: WebExtension.Port? = null

    val runtime: GeckoRuntime by lazy {
        createRuntime()
    }

    private fun createRuntime(): GeckoRuntime {
        val configFile = GeckoPrivacyConfigWriter.writeConfigFile(
            context = appContext,
            config = currentConfig,
            proxyState = currentProxyState
        )

        val contentBlockingSettings = buildContentBlockingSettings(currentConfig)

        val runtimeSettings = GeckoRuntimeSettings.Builder()
            .configFilePath(configFile.absolutePath)
            .contentBlocking(contentBlockingSettings)
            .javaScriptEnabled(currentConfig.javaScriptAndWasmEnabled)
            .consoleOutput(false)
            .aboutConfigEnabled(true)
            .build()

        val createdRuntime = GeckoRuntime.create(appContext, runtimeSettings)
        installBuiltInPrivacyExtension(createdRuntime)
        return createdRuntime
    }

    private fun buildContentBlockingSettings(config: PrivacyConfig): ContentBlocking.Settings {
        val antiTrackingFlags = if (config.strictTrackerBlocking) {
            ContentBlocking.AntiTracking.STRICT
        } else {
            ContentBlocking.AntiTracking.NONE
        }

        val cookieBehavior = if (config.firstPartyCookieIsolation) {
            ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        } else {
            ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
        }

        val etpLevel = if (config.strictTrackerBlocking) {
            ContentBlocking.EtpLevel.STRICT
        } else {
            ContentBlocking.EtpLevel.NONE
        }

        return ContentBlocking.Settings.Builder()
            .antiTracking(antiTrackingFlags)
            .cookieBehavior(cookieBehavior)
            .enhancedTrackingProtectionLevel(etpLevel)
            .strictSocialTrackingProtection(config.strictTrackerBlocking)
            .cookiePurging(true)
            .safeBrowsing(ContentBlocking.SafeBrowsing.NONE) // Zero telemetry
            .build()
    }

    private fun installBuiltInPrivacyExtension(geckoRuntime: GeckoRuntime) {
        val messageDelegate = object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                bridgePort = port
                port.setDelegate(object : WebExtension.PortDelegate {
                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                        val json = message as? JSONObject ?: return
                        val type = json.optString("type")
                        val tabId = activeTabIdForTelemetry
                        when (type) {
                            "blocked" -> {
                                when (json.optString("kind")) {
                                    "ad" -> callbacks.onAdBlocked(tabId)
                                    "tracker" -> callbacks.onTrackerBlocked(tabId)
                                }
                            }
                            "stripped" -> {
                                val count = json.optInt("count", 0)
                                if (count > 0) callbacks.onParamsStripped(tabId, count)
                            }
                        }
                    }

                    override fun onDisconnect(port: WebExtension.Port) {
                        if (bridgePort === port) bridgePort = null
                    }
                })
                pushBlocklistsToExtension()
                pushPrivacyToExtension()
                pushProxyToExtension()
            }
        }

        geckoRuntime.webExtensionController
            .ensureBuiltIn(EXTENSION_URI, EXTENSION_ID)
            .accept(
                { extension ->
                    extension?.setMessageDelegate(messageDelegate, NATIVE_APP_NAME)
                },
                { /* Keep running with GeckoRuntimeSettings & NavigationDelegate even if ext fails */ }
            )
    }

    fun setActiveTabForTelemetry(tabId: String) {
        activeTabIdForTelemetry = tabId
    }

    fun getOrCreateSession(
        tabId: String,
        container: ContainerProfile
    ): GeckoSession {
        sessions[tabId]?.let { existing ->
            if (!existing.isOpen) {
                existing.open(runtime)
            }
            return existing
        }

        val sessionSettings = GeckoSessionSettings.Builder()
            .usePrivateMode(currentConfig.ramOnlyExecution)
            .contextId(
                if (currentConfig.containerIsolationEnabled) container.contextId
                else ContainerProfile.DEFAULT.contextId
            )
            .useTrackingProtection(currentConfig.strictTrackerBlocking)
            .apply {
                if (currentConfig.userAgentHeaderSpoofing) {
                    userAgentOverride(PrivacyConfig.SPOOFED_USER_AGENT)
                }
            }
            .build()

        val session = GeckoSession(sessionSettings)
        attachDelegates(tabId, session)
        session.open(runtime)
        sessions[tabId] = session
        return session
    }

    fun getExistingSession(tabId: String): GeckoSession? = sessions[tabId]

    fun loadUrl(tabId: String, container: ContainerProfile, url: String) {
        mainHandler.post {
            val session = getOrCreateSession(tabId, container)
            session.loadUri(url)
        }
    }

    fun reloadTab(tabId: String) {
        mainHandler.post {
            sessions[tabId]?.reload()
        }
    }

    fun stopLoading(tabId: String) {
        mainHandler.post {
            sessions[tabId]?.stop()
        }
    }

    fun goBack(tabId: String) {
        mainHandler.post {
            sessions[tabId]?.goBack()
        }
    }

    fun goForward(tabId: String) {
        mainHandler.post {
            sessions[tabId]?.goForward()
        }
    }

    fun closeSession(tabId: String) {
        mainHandler.post {
            sessions.remove(tabId)?.let { session ->
                runCatching { session.close() }
            }
        }
    }

    /**
     * Immediately applies proxy routing (SOCKS5 / HTTP / Tor 127.0.0.1:port / Direct)
     * in GeckoView without restarting the application via the built-in proxy WebExtension
     * and persists synced YAML prefs.
     */
    fun applyProxyState(proxyState: ProxyConnectionState) {
        currentProxyState = proxyState
        GeckoPrivacyConfigWriter.writeConfigFile(appContext, currentConfig, currentProxyState)
        pushProxyToExtension()
    }

    /**
     * Immediately applies live privacy controls across GeckoRuntimeSettings, ContentBlocking,
     * active GeckoSessionSettings, YAML runtime prefs, and the built-in WebExtension bridge.
     */
    fun applyPrivacyConfig(config: PrivacyConfig) {
        currentConfig = config
        GeckoPrivacyConfigWriter.writeConfigFile(appContext, currentConfig, currentProxyState)

        mainHandler.post {
            runCatching {
                val settings = runtime.settings
                settings.javaScriptEnabled = config.javaScriptAndWasmEnabled
                val cb = settings.contentBlocking
                cb.setAntiTracking(
                    if (config.strictTrackerBlocking) ContentBlocking.AntiTracking.STRICT
                    else ContentBlocking.AntiTracking.NONE
                )
                cb.setCookieBehavior(
                    if (config.firstPartyCookieIsolation) ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
                    else ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
                )
                cb.setEnhancedTrackingProtectionLevel(
                    if (config.strictTrackerBlocking) ContentBlocking.EtpLevel.STRICT
                    else ContentBlocking.EtpLevel.NONE
                )
                cb.setStrictSocialTrackingProtection(config.strictTrackerBlocking)
                cb.setCookiePurging(true)
            }

            // Update active sessions live
            sessions.values.forEach { session ->
                runCatching {
                    session.settings.useTrackingProtection = config.strictTrackerBlocking
                    session.settings.userAgentOverride =
                        if (config.userAgentHeaderSpoofing) PrivacyConfig.SPOOFED_USER_AGENT
                        else null
                }
            }
        }

        pushPrivacyToExtension()
    }

    /**
     * Features #11 & #22: Wipes all cookies, cache, storage, site permissions, and closes
     * every GeckoSession so zero trace survives in RAM or temporary storage.
     */
    fun wipeAllSessionData(closeAllTabs: Boolean, onComplete: () -> Unit = {}) {
        mainHandler.post {
            if (closeAllTabs) {
                val allIds = sessions.keys.toList()
                allIds.forEach { id ->
                    sessions.remove(id)?.let { s -> runCatching { s.close() } }
                }
            }
            runCatching {
                runtime.storageController
                    .clearData(StorageController.ClearFlags.ALL)
                    .accept(
                        { onComplete() },
                        { onComplete() }
                    )
            }.onFailure {
                onComplete()
            }
        }
    }

    private fun pushProxyToExtension() {
        val port = bridgePort ?: return
        val payload = JSONObject().apply {
            put("type", "updateProxy")
            when (val state = currentProxyState) {
                is ProxyConnectionState.TorConnected -> {
                    put("mode", "socks")
                    put("host", "127.0.0.1")
                    put("port", state.socksPort)
                    put("proxyDNS", true)
                }
                is ProxyConnectionState.ConnectedProxy -> {
                    val node = state.node
                    put(
                        "mode",
                        if (node.protocol == ProxyProtocol.SOCKS5) "socks" else "http"
                    )
                    put("host", node.host)
                    put("port", node.port)
                    put("proxyDNS", true)
                }
                else -> {
                    put("mode", "direct")
                    put("host", "")
                    put("port", 0)
                    put("proxyDNS", true)
                }
            }
        }
        mainHandler.post { runCatching { port.postMessage(payload) } }
    }

    private fun pushPrivacyToExtension() {
        val port = bridgePort ?: return
        val cfg = currentConfig
        val configJson = JSONObject().apply {
            put("httpsOnly", cfg.httpsOnlyMode)
            put("adBlocking", cfg.adBlockingEnabled)
            put("trackerBlocking", cfg.strictTrackerBlocking)
            put("cnameDefense", cfg.cnameCloakingDefense)
            put("urlParamStripping", cfg.urlParamStripping)
            put("referrerTrimming", cfg.referrerTrimming)
            put("headerSpoofing", cfg.userAgentHeaderSpoofing)
            put("torEnabled", cfg.torOnionRoutingEnabled && cfg.onionServiceSupport)
            put("userAgent", PrivacyConfig.SPOOFED_USER_AGENT)
            put("acceptLanguage", PrivacyConfig.SPOOFED_ACCEPT_LANGUAGE)
        }
        val payload = JSONObject().apply {
            put("type", "updatePrivacy")
            put("config", configJson)
        }
        mainHandler.post { runCatching { port.postMessage(payload) } }
    }

    private fun pushBlocklistsToExtension() {
        val port = bridgePort ?: return
        val payload = JSONObject().apply {
            put("type", "updateBlocklists")
            put("ads", JSONArray(AdAndTrackerBlocklist.adDomains))
            put("trackers", JSONArray(AdAndTrackerBlocklist.trackerDomains))
        }
        mainHandler.post { runCatching { port.postMessage(payload) } }
    }

    private fun attachDelegates(tabId: String, session: GeckoSession) {
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onTitleChanged(tabId, title)
                }
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                callbacks.onProgressChanged(tabId, 10, true)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                callbacks.onProgressChanged(tabId, progress, progress < 100)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                callbacks.onProgressChanged(tabId, 100, false)
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                val origin = securityInfo.origin.orEmpty()
                if (origin.isNotBlank()) {
                    callbacks.onLocationChanged(
                        tabId = tabId,
                        url = origin,
                        isSecure = securityInfo.isSecure,
                        isOnion = UrlSanitizer.isOnionUrl(origin)
                    )
                }
            }
        }

        session.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(
                session: GeckoSession,
                event: ContentBlocking.BlockEvent
            ) {
                callbacks.onTrackerBlocked(tabId)
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (url.isNullOrBlank() || url == "about:blank") return
                val isOnion = UrlSanitizer.isOnionUrl(url)
                val isSecure = url.startsWith("https://", ignoreCase = true) || isOnion
                callbacks.onLocationChanged(tabId, url, isSecure, isOnion)
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                callbacks.onHistoryStateChanged(tabId, canGoBack = canGoBack, canGoForward = false)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                callbacks.onHistoryStateChanged(tabId, canGoBack = false, canGoForward = canGoForward)
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val uri = request.uri
                val cfg = currentConfig

                // Block .onion unless Tor mode & .onion support are active
                if (UrlSanitizer.isOnionUrl(uri) && !(cfg.torOnionRoutingEnabled && cfg.onionServiceSupport)) {
                    callbacks.onOnionBlockedWithoutTor(uri)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                // Ad & Tracker top-level redirect guard
                if (cfg.adBlockingEnabled && AdAndTrackerBlocklist.isBlockedAdUrl(uri)) {
                    callbacks.onAdBlocked(tabId)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                if (cfg.strictTrackerBlocking &&
                    AdAndTrackerBlocklist.isBlockedTrackerOrCname(uri, cfg.cnameCloakingDefense)
                ) {
                    callbacks.onTrackerBlocked(tabId)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                // Strip tracking query params / upgrade HTTP -> HTTPS before navigation
                val sanitized = UrlSanitizer.sanitizeUrl(
                    url = uri,
                    httpsOnly = cfg.httpsOnlyMode,
                    stripTrackingParams = cfg.urlParamStripping
                )
                if (sanitized.url != uri && sanitized.url.isNotBlank()) {
                    if (sanitized.strippedCount > 0) {
                        callbacks.onParamsStripped(tabId, sanitized.strippedCount)
                    }
                    session.loadUri(sanitized.url)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }
        }

        // Feature #24: Strict PermissionDelegate auto-denying camera, mic, geolocation, sensors, etc.
        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onAndroidPermissionsRequest(
                session: GeckoSession,
                permissions: Array<out String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                if (currentConfig.strictPermissionBlocking) {
                    callback.reject()
                    val names = permissions?.joinToString(", ") { it.substringAfterLast('.') } ?: "Android Hardware"
                    callbacks.onPermissionBlocked(
                        PermissionBlockEvent(origin = "Active Page", permissionName = names)
                    )
                } else {
                    callback.reject()
                }
            }

            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                val originHost = runCatching { Uri.parse(perm.uri).host ?: perm.uri }.getOrDefault(perm.uri)
                val label = mapContentPermissionLabel(perm.permission)
                if (currentConfig.strictPermissionBlocking) {
                    callbacks.onPermissionBlocked(
                        PermissionBlockEvent(origin = originHost, permissionName = label)
                    )
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                }
                return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                callback.reject()
                val originHost = runCatching { Uri.parse(uri).host ?: uri }.getOrDefault(uri)
                val requested = buildList {
                    if (!video.isNullOrEmpty()) add("Camera")
                    if (!audio.isNullOrEmpty()) add("Microphone")
                }.joinToString(" & ").ifBlank { "Media Device" }
                callbacks.onPermissionBlocked(
                    PermissionBlockEvent(origin = originHost, permissionName = requested)
                )
            }
        }
    }

    private fun mapContentPermissionLabel(permission: Int): String = when (permission) {
        GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "Geolocation"
        GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "Notifications"
        GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> "Persistent Storage"
        GeckoSession.PermissionDelegate.PERMISSION_XR -> "XR / Sensors"
        GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE,
        GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE -> "Autoplay"
        GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> "DRM / EME"
        else -> "Site Permission #$permission"
    }

    companion object {
        private const val EXTENSION_URI = "resource://android/assets/extensions/veil_privacy_bridge/"
        private const val EXTENSION_ID = "veil-privacy@veil.browser"
        private const val NATIVE_APP_NAME = "veil_bridge"
    }
}
