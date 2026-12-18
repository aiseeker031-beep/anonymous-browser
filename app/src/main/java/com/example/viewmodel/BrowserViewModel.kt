package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.GeckoEngineManager
import com.example.engine.GeckoSessionCallbacks
import com.example.engine.TorController
import com.example.engine.TorDaemonState
import com.example.model.BrowserTab
import com.example.model.BrowserUiState
import com.example.model.ContainerProfile
import com.example.model.DohProvider
import com.example.model.PermissionBlockEvent
import com.example.model.PrivacyConfig
import com.example.model.ProxyConnectionState
import com.example.model.ProxyFilter
import com.example.model.ProxyNode
import com.example.model.SearchEngine
import com.example.model.StealthBookmark
import com.example.network.ProxyRepository
import com.example.privacy.UrlSanitizer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val proxyRepository = ProxyRepository()
    private val torController = TorController(application.applicationContext)

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    // Track per-tab navigation history flags cleanly because GeckoView fires back & forward separately
    private val tabBackState = mutableMapOf<String, Boolean>()
    private val tabForwardState = mutableMapOf<String, Boolean>()

    private var proxyScanJob: Job? = null
    private var bannerClearJob: Job? = null
    private var lastRotatedProxyIndex = -1

    private val engineCallbacks = object : GeckoSessionCallbacks {
        override fun onTitleChanged(tabId: String, title: String) {
            updateTab(tabId) { it.copy(title = title) }
        }

        override fun onLocationChanged(
            tabId: String,
            url: String,
            isSecure: Boolean,
            isOnion: Boolean
        ) {
            updateTab(tabId) {
                it.copy(
                    url = url,
                    isStartPage = false,
                    isSecure = isSecure,
                    isOnion = isOnion
                )
            }
            if (_uiState.value.activeTabId == tabId) {
                _uiState.update { it.copy(addressInput = url) }
            }
        }

        override fun onProgressChanged(tabId: String, progress: Int, isLoading: Boolean) {
            updateTab(tabId) { it.copy(loadProgress = progress, isLoading = isLoading) }
        }

        override fun onHistoryStateChanged(
            tabId: String,
            canGoBack: Boolean,
            canGoForward: Boolean
        ) {
            if (canGoBack) tabBackState[tabId] = true
            if (canGoForward) tabForwardState[tabId] = true
            updateTab(tabId) {
                it.copy(
                    canGoBack = canGoBack || (tabBackState[tabId] == true && !it.isStartPage),
                    canGoForward = canGoForward
                )
            }
        }

        override fun onTrackerBlocked(tabId: String) {
            _uiState.update { state ->
                state.copy(
                    totalTrackersBlocked = state.totalTrackersBlocked + 1,
                    tabs = state.tabs.map { tab ->
                        if (tab.id == tabId) tab.copy(blockedTrackers = tab.blockedTrackers + 1) else tab
                    }
                )
            }
        }

        override fun onAdBlocked(tabId: String) {
            _uiState.update { state ->
                state.copy(
                    totalAdsBlocked = state.totalAdsBlocked + 1,
                    tabs = state.tabs.map { tab ->
                        if (tab.id == tabId) tab.copy(blockedAds = tab.blockedAds + 1) else tab
                    }
                )
            }
        }

        override fun onParamsStripped(tabId: String, count: Int) {
            _uiState.update { state ->
                state.copy(
                    totalParamsStripped = state.totalParamsStripped + count,
                    tabs = state.tabs.map { tab ->
                        if (tab.id == tabId) tab.copy(strippedParams = tab.strippedParams + count) else tab
                    }
                )
            }
        }

        override fun onPermissionBlocked(event: PermissionBlockEvent) {
            _uiState.update { state ->
                state.copy(
                    totalPermissionsDenied = state.totalPermissionsDenied + 1,
                    recentPermissionBlock = event
                )
            }
            showTransientBanner("Blocked ${event.permissionName} request from ${event.origin}")
        }

        override fun onOnionBlockedWithoutTor(url: String) {
            showTransientBanner("Enable Tor Multi-Hop mode in VPN Switcher to open .onion sites")
            _uiState.update { it.copy(showProxySheet = true) }
        }
    }

    val geckoEngine = GeckoEngineManager(
        appContext = application.applicationContext,
        callbacks = engineCallbacks
    )

    val stealthBookmarks: List<StealthBookmark> = listOf(
        StealthBookmark("DuckDuckGo", "Private Search", "https://duckduckgo.com"),
        StealthBookmark("Startpage", "Anonymous Google Proxy", "https://www.startpage.com"),
        StealthBookmark("BrowserLeaks", "WebRTC & Canvas Test", "https://browserleaks.com"),
        StealthBookmark("EFF Tracks", "Fingerprint Audit", "https://coveryourtracks.eff.org"),
        StealthBookmark("Tor Check", "Exit Node Verify", "https://check.torproject.org"),
        StealthBookmark("DDG Onion", "Tor Hidden Service", "https://duckduckgogg42xjoc72x3sjasowoarfbgcmvfimaftt6twagswzczad.onion", requiresTor = true)
    )

    init {
        geckoEngine.setActiveTabForTelemetry(_uiState.value.activeTabId)
        observeTorDaemon()
        // Auto-refresh live SOCKS5 & HTTP proxies automatically on MainActivity startup
        refreshProxies()
    }

    private fun observeTorDaemon() {
        viewModelScope.launch {
            torController.state.collect { daemonState ->
                when (daemonState) {
                    is TorDaemonState.Off -> {
                        if (_uiState.value.privacyConfig.torOnionRoutingEnabled) {
                            _uiState.update {
                                it.copy(
                                    privacyConfig = it.privacyConfig.copy(torOnionRoutingEnabled = false),
                                    proxyConnectionState = ProxyConnectionState.Direct
                                )
                            }
                            geckoEngine.applyProxyState(ProxyConnectionState.Direct)
                            geckoEngine.applyPrivacyConfig(_uiState.value.privacyConfig)
                        }
                    }
                    is TorDaemonState.Starting -> {
                        _uiState.update {
                            it.copy(
                                proxyConnectionState = ProxyConnectionState.TorBootstrapping(
                                    progressPercent = daemonState.progress,
                                    statusText = daemonState.message
                                )
                            )
                        }
                    }
                    is TorDaemonState.Running -> {
                        val torConnected = ProxyConnectionState.TorConnected(daemonState.socksPort)
                        _uiState.update {
                            it.copy(
                                privacyConfig = it.privacyConfig.copy(torOnionRoutingEnabled = true),
                                proxyConnectionState = torConnected
                            )
                        }
                        geckoEngine.applyPrivacyConfig(_uiState.value.privacyConfig)
                        geckoEngine.applyProxyState(torConnected)
                        showTransientBanner("Tor 3-hop circuit active on 127.0.0.1:${daemonState.socksPort}")
                    }
                    is TorDaemonState.Error -> {
                        _uiState.update {
                            it.copy(
                                privacyConfig = it.privacyConfig.copy(torOnionRoutingEnabled = false),
                                proxyConnectionState = ProxyConnectionState.Error(daemonState.message)
                            )
                        }
                        showTransientBanner("Tor error: ${daemonState.message}")
                    }
                }
            }
        }
    }

    fun getOrCreateActiveSession(): GeckoSession {
        val tab = _uiState.value.activeTab
        geckoEngine.setActiveTabForTelemetry(tab.id)
        return geckoEngine.getOrCreateSession(tab.id, tab.container)
    }

    fun onAddressInputChanged(input: String) {
        _uiState.update { it.copy(addressInput = input) }
    }

    fun navigateTo(rawInput: String) {
        val state = _uiState.value
        val cfg = state.privacyConfig
        val resolved = UrlSanitizer.resolveInput(
            rawInput = rawInput,
            searchEngine = cfg.searchEngine,
            httpsOnly = cfg.httpsOnlyMode,
            stripTrackingParams = cfg.urlParamStripping
        )
        if (resolved.url.isBlank()) return

        if (resolved.isOnion && !(cfg.torOnionRoutingEnabled && cfg.onionServiceSupport)) {
            showTransientBanner(".onion requires Tor Multi-Hop routing — opening VPN Switcher")
            _uiState.update { it.copy(showProxySheet = true) }
            return
        }

        val activeTab = state.activeTab
        if (resolved.strippedCount > 0) {
            engineCallbacks.onParamsStripped(activeTab.id, resolved.strippedCount)
            showTransientBanner("Stripped ${resolved.strippedCount} tracking parameter(s) from URL")
        }

        updateTab(activeTab.id) {
            it.copy(
                url = resolved.url,
                title = resolved.url.removePrefix("https://").removePrefix("http://").substringBefore("/"),
                isStartPage = false,
                isLoading = true,
                loadProgress = 12,
                isSecure = resolved.url.startsWith("https://") || resolved.isOnion,
                isOnion = resolved.isOnion
            )
        }
        _uiState.update { it.copy(addressInput = resolved.url) }
        geckoEngine.loadUrl(activeTab.id, activeTab.container, resolved.url)
    }

    fun navigateHome() {
        val tab = _uiState.value.activeTab
        geckoEngine.stopLoading(tab.id)
        updateTab(tab.id) {
            it.copy(
                title = "New Stealth Tab",
                url = "",
                isStartPage = true,
                isLoading = false,
                loadProgress = 0
            )
        }
        _uiState.update { it.copy(addressInput = "") }
    }

    fun goBack(): Boolean {
        val tab = _uiState.value.activeTab
        if (tab.isStartPage) return false
        if (tab.canGoBack) {
            geckoEngine.goBack(tab.id)
            return true
        }
        navigateHome()
        return true
    }

    fun goForward() {
        val tab = _uiState.value.activeTab
        if (!tab.isStartPage) geckoEngine.goForward(tab.id)
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab
        if (tab.isStartPage) return
        if (tab.isLoading) {
            geckoEngine.stopLoading(tab.id)
        } else {
            geckoEngine.reloadTab(tab.id)
        }
    }

    // --- Proxy Switcher & Auto-Refresh ---

    fun refreshProxies() {
        proxyScanJob?.cancel()
        proxyScanJob = viewModelScope.launch {
            proxyRepository.fetchAndBenchmarkProxies { scanState ->
                _uiState.update { it.copy(proxyScanState = scanState) }
            }
        }
    }

    fun setProxyFilter(filter: ProxyFilter) {
        _uiState.update { it.copy(selectedProxyFilter = filter) }
    }

    fun selectProxy(node: ProxyNode) {
        if (_uiState.value.privacyConfig.torOnionRoutingEnabled) {
            torController.stopTor()
        }
        val connected = ProxyConnectionState.ConnectedProxy(node)
        _uiState.update {
            it.copy(
                privacyConfig = it.privacyConfig.copy(
                    torOnionRoutingEnabled = false,
                    ipMaskingEnabled = true
                ),
                proxyConnectionState = connected,
                showProxySheet = false
            )
        }
        geckoEngine.applyPrivacyConfig(_uiState.value.privacyConfig)
        geckoEngine.applyProxyState(connected)
        showTransientBanner(
            "Routed via ${node.flagEmoji} ${node.locationLabel} (${node.protocol.label} · ${node.pingMs} ms)"
        )
    }

    fun disconnectProxy() {
        if (_uiState.value.privacyConfig.torOnionRoutingEnabled) {
            torController.stopTor()
        }
        _uiState.update {
            it.copy(
                privacyConfig = it.privacyConfig.copy(torOnionRoutingEnabled = false),
                proxyConnectionState = ProxyConnectionState.Direct,
                showProxySheet = false
            )
        }
        geckoEngine.applyPrivacyConfig(_uiState.value.privacyConfig)
        geckoEngine.applyProxyState(ProxyConnectionState.Direct)
        showTransientBanner("Switched to direct DoH-encrypted connection")
    }

    fun toggleTorMode(enabled: Boolean) {
        if (enabled) {
            _uiState.update {
                it.copy(
                    privacyConfig = it.privacyConfig.copy(torOnionRoutingEnabled = true),
                    proxyConnectionState = ProxyConnectionState.TorBootstrapping(10, "Launching Tor daemon...")
                )
            }
            geckoEngine.applyPrivacyConfig(_uiState.value.privacyConfig)
            torController.startTor()
        } else {
            torController.stopTor()
            _uiState.update {
                it.copy(
                    privacyConfig = it.privacyConfig.copy(torOnionRoutingEnabled = false),
                    proxyConnectionState = ProxyConnectionState.Direct
                )
            }
            geckoEngine.applyPrivacyConfig(_uiState.value.privacyConfig)
            geckoEngine.applyProxyState(ProxyConnectionState.Direct)
            showTransientBanner("Tor multi-hop routing disabled")
        }
    }

    fun rotateTorCircuit() {
        torController.requestNewCircuit { ok ->
            showTransientBanner(
                if (ok) "New Tor exit circuit established (NEWNYM)"
                else "Tor circuit refresh signaled"
            )
        }
    }

    // --- Feature #22: One-Click Burn / New Identity ---

    fun burnAndNewIdentity() {
        if (_uiState.value.isBurningIdentity) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBurningIdentity = true,
                    showTabsSheet = false,
                    showPrivacyDrawer = false,
                    showProxySheet = false
                )
            }

            // 1. Wipe all Gecko cookies, cache, DOM storage, and close every active tab/session
            geckoEngine.wipeAllSessionData(closeAllTabs = true)

            tabBackState.clear()
            tabForwardState.clear()

            val freshTab = BrowserTab(container = ContainerProfile.DEFAULT)
            geckoEngine.setActiveTabForTelemetry(freshTab.id)

            // 2. Rotate identity: Tor NEWNYM if Tor active, else rotate to next fastest live proxy
            val currentState = _uiState.value
            val nextConnection: ProxyConnectionState
            val bannerText: String

            if (currentState.privacyConfig.torOnionRoutingEnabled) {
                torController.requestNewCircuit()
                nextConnection = currentState.proxyConnectionState
                bannerText = "Identity burned — RAM wiped & Tor circuit rotated"
            } else {
                val nodes = currentState.proxyScanState.activeNodes
                if (nodes.isNotEmpty()) {
                    lastRotatedProxyIndex = (lastRotatedProxyIndex + 1) % nodes.size
                    val nextProxy = nodes[lastRotatedProxyIndex]
                    nextConnection = ProxyConnectionState.ConnectedProxy(nextProxy)
                    geckoEngine.applyProxyState(nextConnection)
                    bannerText = "Identity burned — rotated to ${nextProxy.flagEmoji} ${nextProxy.countryCode.ifBlank { nextProxy.host }} (${nextProxy.pingMs} ms)"
                } else {
                    nextConnection = ProxyConnectionState.Direct
                    geckoEngine.applyProxyState(nextConnection)
                    bannerText = "Identity burned — cookies, cache & tabs wiped from RAM"
                }
            }

            delay(360)

            _uiState.update {
                it.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id,
                    addressInput = "",
                    proxyConnectionState = nextConnection,
                    totalTrackersBlocked = 0,
                    totalAdsBlocked = 0,
                    totalParamsStripped = 0,
                    totalPermissionsDenied = 0,
                    recentPermissionBlock = null,
                    isBurningIdentity = false
                )
            }
            showTransientBanner(bannerText)
        }
    }

    // --- Feature #11: Auto-Wipe on Background / Exit ---

    fun onAppBackgrounded() {
        if (_uiState.value.privacyConfig.autoWipeOnBackground) {
            geckoEngine.wipeAllSessionData(closeAllTabs = false)
        }
    }

    // --- Feature #23: Isolated Multi-Account Container Tabs ---

    fun openNewTab(container: ContainerProfile = ContainerProfile.DEFAULT) {
        val newTab = BrowserTab(container = container)
        geckoEngine.setActiveTabForTelemetry(newTab.id)
        _uiState.update {
            it.copy(
                tabs = it.tabs + newTab,
                activeTabId = newTab.id,
                addressInput = "",
                showTabsSheet = false
            )
        }
    }

    fun switchTab(tabId: String) {
        val target = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        geckoEngine.setActiveTabForTelemetry(target.id)
        _uiState.update {
            it.copy(
                activeTabId = target.id,
                addressInput = target.url,
                showTabsSheet = false
            )
        }
    }

    fun closeTab(tabId: String) {
        geckoEngine.closeSession(tabId)
        tabBackState.remove(tabId)
        tabForwardState.remove(tabId)

        _uiState.update { state ->
            val remaining = state.tabs.filterNot { it.id == tabId }
            if (remaining.isEmpty()) {
                val fresh = BrowserTab()
                geckoEngine.setActiveTabForTelemetry(fresh.id)
                state.copy(tabs = listOf(fresh), activeTabId = fresh.id, addressInput = "")
            } else {
                val newActive = if (state.activeTabId == tabId) remaining.last() else state.activeTab
                geckoEngine.setActiveTabForTelemetry(newActive.id)
                state.copy(
                    tabs = remaining,
                    activeTabId = newActive.id,
                    addressInput = newActive.url
                )
            }
        }
    }

    // --- Privacy Drawer & Sheet Controls (All 28 Features) ---

    fun updatePrivacyConfig(transform: (PrivacyConfig) -> PrivacyConfig) {
        val updated = transform(_uiState.value.privacyConfig)
        _uiState.update { it.copy(privacyConfig = updated) }
        geckoEngine.applyPrivacyConfig(updated)
    }

    fun selectDohProvider(provider: DohProvider) {
        updatePrivacyConfig { it.copy(dohProvider = provider, dohEnabled = true) }
        showTransientBanner("Encrypted DNS set to ${provider.displayName} (TRR Mode 3)")
    }

    fun selectSearchEngine(engine: SearchEngine) {
        updatePrivacyConfig { it.copy(searchEngine = engine) }
        showTransientBanner("Default private search engine: ${engine.displayName}")
    }

    fun setShowProxySheet(show: Boolean) {
        _uiState.update { it.copy(showProxySheet = show) }
    }

    fun setShowPrivacyDrawer(show: Boolean) {
        _uiState.update { it.copy(showPrivacyDrawer = show) }
    }

    fun setShowTabsSheet(show: Boolean) {
        _uiState.update { it.copy(showTabsSheet = show) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun showTransientBanner(message: String) {
        bannerClearJob?.cancel()
        _uiState.update { it.copy(statusBanner = message) }
        bannerClearJob = viewModelScope.launch {
            delay(3600)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) transform(tab) else tab
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (_uiState.value.privacyConfig.autoWipeOnBackground) {
            geckoEngine.wipeAllSessionData(closeAllTabs = true)
        }
        torController.shutdown()
    }
}
