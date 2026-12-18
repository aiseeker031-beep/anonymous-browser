package com.example.model

import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Stealth Tab",
    val url: String = "",
    val isStartPage: Boolean = true,
    val isLoading: Boolean = false,
    val loadProgress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val isOnion: Boolean = false,
    val container: ContainerProfile = ContainerProfile.DEFAULT,
    val blockedTrackers: Int = 0,
    val blockedAds: Int = 0,
    val strippedParams: Int = 0
)

data class PermissionBlockEvent(
    val origin: String,
    val permissionName: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class StealthBookmark(
    val title: String,
    val subtitle: String,
    val url: String,
    val requiresTor: Boolean = false
)

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = tabs.first().id,
    val addressInput: String = "",
    val privacyConfig: PrivacyConfig = PrivacyConfig(),
    val proxyScanState: ProxyScanState = ProxyScanState(),
    val proxyConnectionState: ProxyConnectionState = ProxyConnectionState.Direct,
    val selectedProxyFilter: ProxyFilter = ProxyFilter.ALL,
    val totalTrackersBlocked: Int = 0,
    val totalAdsBlocked: Int = 0,
    val totalParamsStripped: Int = 0,
    val totalPermissionsDenied: Int = 0,
    val recentPermissionBlock: PermissionBlockEvent? = null,
    val showProxySheet: Boolean = false,
    val showPrivacyDrawer: Boolean = false,
    val showTabsSheet: Boolean = false,
    val isBurningIdentity: Boolean = false,
    val statusBanner: String? = null,
    val activeRuntimeRestartPending: Boolean = false
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
}
