package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BottomNavBar
import com.example.ui.components.GeckoViewContainer
import com.example.ui.components.PrivacySettingsDrawer
import com.example.ui.components.ProxySwitcherSheet
import com.example.ui.components.StartPage
import com.example.ui.components.TabsContainerSheet
import com.example.ui.components.TopBrowserBar
import com.example.ui.theme.CrimsonBurn
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.BrowserViewModel

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTab = uiState.activeTab

    // Intercept system back button for sheets or GeckoView page back-stack
    BackHandler(
        enabled = uiState.showProxySheet ||
            uiState.showPrivacyDrawer ||
            uiState.showTabsSheet ||
            !activeTab.isStartPage
    ) {
        when {
            uiState.showProxySheet -> viewModel.setShowProxySheet(false)
            uiState.showPrivacyDrawer -> viewModel.setShowPrivacyDrawer(false)
            uiState.showTabsSheet -> viewModel.setShowTabsSheet(false)
            else -> viewModel.goBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        TopBrowserBar(
            activeTab = activeTab,
            addressInput = uiState.addressInput,
            proxyConnectionState = uiState.proxyConnectionState,
            proxyScanState = uiState.proxyScanState,
            isBurning = uiState.isBurningIdentity,
            onAddressInputChange = viewModel::onAddressInputChanged,
            onSubmitAddress = viewModel::navigateTo,
            onReloadOrStop = viewModel::reloadOrStop,
            onOpenProxySwitcher = { viewModel.setShowProxySheet(true) },
            onBurnIdentity = viewModel::burnAndNewIdentity,
            onOpenPrivacyDrawer = { viewModel.setShowPrivacyDrawer(true) }
        )

        // Main Browser Viewport: StartPage OR Live Mozilla GeckoView Session
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (activeTab.isStartPage) {
                StartPage(
                    uiState = uiState,
                    bookmarks = viewModel.stealthBookmarks,
                    onBookmarkClick = viewModel::navigateTo,
                    onOpenProxySwitcher = { viewModel.setShowProxySheet(true) },
                    onOpenPrivacyDrawer = { viewModel.setShowPrivacyDrawer(true) },
                    onOpenContainerTab = viewModel::openNewTab,
                    onQuickSearchFocus = {
                        viewModel.navigateTo(uiState.privacyConfig.searchEngine.homeUrl)
                    }
                )
            } else {
                val activeSession = remember(activeTab.id) {
                    viewModel.getOrCreateActiveSession()
                }
                GeckoViewContainer(
                    session = activeSession,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Transient Security & Routing Status Toast Banner
            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.statusBanner != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                uiState.statusBanner?.let { banner ->
                    Surface(
                        color = SlateElevated.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.65f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = viewModel::dismissBanner)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = EmeraldSignal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // Crimson Burn-Identity Wipe Overlay
            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.isBurningIdentity,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(VoidBlack.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = SlateElevated,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, CrimsonBurn)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = CrimsonBurn,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.size(10.dp))
                            Text(
                                text = "BURNING IDENTITY",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrimsonBurn
                            )
                            Text(
                                text = "Wiping RAM, cookies & rotating relay...",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        BottomNavBar(
            activeTab = activeTab,
            tabCount = uiState.tabs.size,
            onBack = { viewModel.goBack() },
            onForward = viewModel::goForward,
            onHome = viewModel::navigateHome,
            onNewTab = { viewModel.openNewTab(activeTab.container) },
            onOpenTabs = { viewModel.setShowTabsSheet(true) }
        )
    }

    // Built-In Free VPN / Proxy Switcher ModalBottomSheet
    if (uiState.showProxySheet) {
        ProxySwitcherSheet(
            scanState = uiState.proxyScanState,
            connectionState = uiState.proxyConnectionState,
            torEnabled = uiState.privacyConfig.torOnionRoutingEnabled,
            selectedFilter = uiState.selectedProxyFilter,
            onSelectFilter = viewModel::setProxyFilter,
            onRefreshProxies = viewModel::refreshProxies,
            onSelectProxy = viewModel::selectProxy,
            onDisconnectProxy = viewModel::disconnectProxy,
            onToggleTor = viewModel::toggleTorMode,
            onRotateTorCircuit = viewModel::rotateTorCircuit,
            onDismiss = { viewModel.setShowProxySheet(false) }
        )
    }

    // All 28 Anonymity & Privacy Controls Drawer
    if (uiState.showPrivacyDrawer) {
        PrivacySettingsDrawer(
            uiState = uiState,
            onUpdateConfig = viewModel::updatePrivacyConfig,
            onToggleTor = viewModel::toggleTorMode,
            onSelectDohProvider = viewModel::selectDohProvider,
            onSelectSearchEngine = viewModel::selectSearchEngine,
            onOpenProxySwitcher = { viewModel.setShowProxySheet(true) },
            onOpenContainerTabs = { viewModel.setShowTabsSheet(true) },
            onBurnIdentity = viewModel::burnAndNewIdentity,
            onDismiss = { viewModel.setShowPrivacyDrawer(false) }
        )
    }

    // Isolated Container Tabs Switcher Sheet
    if (uiState.showTabsSheet) {
        TabsContainerSheet(
            tabs = uiState.tabs,
            activeTabId = uiState.activeTabId,
            onSelectTab = viewModel::switchTab,
            onCloseTab = viewModel::closeTab,
            onNewTabInContainer = viewModel::openNewTab,
            onBurnAll = viewModel::burnAndNewIdentity,
            onDismiss = { viewModel.setShowTabsSheet(false) }
        )
    }
}
