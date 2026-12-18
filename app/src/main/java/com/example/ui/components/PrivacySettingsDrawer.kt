package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BrowserUiState
import com.example.model.DohProvider
import com.example.model.PrivacyCategory
import com.example.model.PrivacyConfig
import com.example.model.ProxyConnectionState
import com.example.model.SearchEngine
import com.example.ui.theme.CrimsonBurn
import com.example.ui.theme.CrimsonDim
import com.example.ui.theme.EmeraldDim
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OnionViolet
import com.example.ui.theme.OnionVioletDim
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

/**
 * Exposes all 28 anonymity & privacy features with live toggles, Gecko preference telemetry,
 * DoH provider picker, private search engine picker, and direct security actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsDrawer(
    uiState: BrowserUiState,
    onUpdateConfig: ((PrivacyConfig) -> PrivacyConfig) -> Unit,
    onToggleTor: (Boolean) -> Unit,
    onSelectDohProvider: (DohProvider) -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onOpenProxySwitcher: () -> Unit,
    onOpenContainerTabs: () -> Unit,
    onBurnIdentity: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cfg = uiState.privacyConfig
    val isRouted = uiState.proxyConnectionState is ProxyConnectionState.ConnectedProxy ||
        uiState.proxyConnectionState is ProxyConnectionState.TorConnected
    val activeCount = cfg.activeProtectionCount(isRouted)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Drawer Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_privacy_vault),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "$activeCount / 28 shields active · GeckoView Hardened Engine",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldSignal
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(EmeraldDim)
                        .border(1.dp, EmeraldSignal.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "$activeCount/28",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldSignal
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Session Defense Telemetry Counters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CounterChip("Trackers", uiState.totalTrackersBlocked, Modifier.weight(1f))
                CounterChip("Ads", uiState.totalAdsBlocked, Modifier.weight(1f))
                CounterChip("Params", uiState.totalParamsStripped, Modifier.weight(1f))
                CounterChip("Perms", uiState.totalPermissionsDenied, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // CATEGORY 1: NETWORK & ROUTING (#01 - #07)
                item { SectionHeader(PrivacyCategory.NETWORK.title, "Features #01 – #07") }

                item {
                    PrivacyActionRow(
                        number = "01",
                        title = "IP Address Masking",
                        subtitle = when (val s = uiState.proxyConnectionState) {
                            is ProxyConnectionState.ConnectedProxy -> "Active via ${s.node.flagEmoji} ${s.node.host}:${s.node.port}"
                            is ProxyConnectionState.TorConnected -> "Masked via Tor 3-hop (127.0.0.1:${s.socksPort})"
                            else -> "Select a SOCKS5/HTTP relay or Tor to mask your IP"
                        },
                        prefTag = "network.proxy.type / socks_remote_dns = true",
                        actionLabel = "Switch",
                        accent = EmeraldSignal,
                        onAction = {
                            onDismiss()
                            onOpenProxySwitcher()
                        }
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "02",
                        title = "Multi-Hop Onion Routing (Tor)",
                        subtitle = "Routes traffic across 3 Tor relays via embedded tor-android",
                        prefTag = "info.guardianproject:tor-android · SOCKS5",
                        checked = cfg.torOnionRoutingEnabled,
                        accent = OnionViolet,
                        onCheckedChange = onToggleTor,
                        testTag = "privacy_toggle_02"
                    )
                }

                item {
                    PrivacyActionRow(
                        number = "03",
                        title = "Top Bar VPN / Proxy Switcher",
                        subtitle = "${uiState.proxyScanState.activeNodes.size} live relays scanned on startup",
                        prefTag = "Auto-refresh + TCP ping + ip-api geolocation",
                        actionLabel = "Open",
                        accent = EmeraldSignal,
                        onAction = {
                            onDismiss()
                            onOpenProxySwitcher()
                        }
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "04",
                        title = "HTTPS-Only Mode",
                        subtitle = "Force TLS upgrades for all clearnet connections",
                        prefTag = "dom.security.https_only_mode = ${cfg.httpsOnlyMode}",
                        checked = cfg.httpsOnlyMode,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(httpsOnlyMode = v) } },
                        testTag = "privacy_toggle_04"
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PrivacyToggleRow(
                            number = "05",
                            title = "Encrypted DNS / DoH (Strict TRR)",
                            subtitle = "Prevent ISP DNS snooping with DNS-over-HTTPS",
                            prefTag = "network.trr.mode = ${if (cfg.dohEnabled) 3 else 5} · ${cfg.dohProvider.displayName}",
                            checked = cfg.dohEnabled,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(dohEnabled = v) } },
                            testTag = "privacy_toggle_05"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DohProvider.entries.forEach { provider ->
                                SelectorPill(
                                    label = provider.displayName,
                                    selected = cfg.dohProvider == provider && cfg.dohEnabled,
                                    onClick = { onSelectDohProvider(provider) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item {
                    PrivacyToggleRow(
                        number = "06",
                        title = "WebRTC Leak Protection",
                        subtitle = "Blocks local/public IP discovery via RTCPeerConnection",
                        prefTag = "media.peerconnection.enabled = ${!cfg.webRtcLeakProtection}",
                        checked = cfg.webRtcLeakProtection,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(webRtcLeakProtection = v) } },
                        testTag = "privacy_toggle_06"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "07",
                        title = ".onion Hidden Service Support",
                        subtitle = "Enables v3 .onion resolution when Tor multi-hop is active",
                        prefTag = "network.dns.blockDotOnion = ${!(cfg.torOnionRoutingEnabled && cfg.onionServiceSupport)}",
                        checked = cfg.onionServiceSupport,
                        accent = OnionViolet,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(onionServiceSupport = v) } },
                        testTag = "privacy_toggle_07"
                    )
                }

                // CATEGORY 2: TRACKER & AD SHIELD (#08 - #14)
                item { SectionHeader(PrivacyCategory.SHIELD.title, "Features #08 – #14") }

                item {
                    PrivacyToggleRow(
                        number = "08",
                        title = "Third-Party Tracker Blocking",
                        subtitle = "Strict Enhanced Tracking Protection & cryptominer defense",
                        prefTag = "ContentBlocking.AntiTracking.STRICT",
                        checked = cfg.strictTrackerBlocking,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(strictTrackerBlocking = v) } },
                        testTag = "privacy_toggle_08"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "09",
                        title = "Built-In Ad Blocking",
                        subtitle = "Cancels ad domains & ad scripts at network request layer",
                        prefTag = "webRequest.onBeforeRequest + NavigationDelegate",
                        checked = cfg.adBlockingEnabled,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(adBlockingEnabled = v) } },
                        testTag = "privacy_toggle_09"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "10",
                        title = "First-Party Cookie Isolation",
                        subtitle = "Total Cookie Protection partitions jars per top-level site",
                        prefTag = "network.cookie.cookieBehavior = ${if (cfg.firstPartyCookieIsolation) 5 else 4}",
                        checked = cfg.firstPartyCookieIsolation,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(firstPartyCookieIsolation = v) } },
                        testTag = "privacy_toggle_10"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "11",
                        title = "Auto-Wipe on Exit / Background",
                        subtitle = "Clears cookies, cache & DOM storage when leaving Veil",
                        prefTag = "StorageController.clearData(ALL) on onStop",
                        checked = cfg.autoWipeOnBackground,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(autoWipeOnBackground = v) } },
                        testTag = "privacy_toggle_11"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "12",
                        title = "URL Tracking Parameter Stripping",
                        subtitle = "Removes utm_*, fbclid, gclid, mc_eid, igshid before load",
                        prefTag = "UrlSanitizer + WebExtension Redirect",
                        checked = cfg.urlParamStripping,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(urlParamStripping = v) } },
                        testTag = "privacy_toggle_12"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "13",
                        title = "Referrer Header Trimming",
                        subtitle = "Strips cross-origin Referer headers on outbound clicks",
                        prefTag = "network.http.referer.XOriginPolicy = ${if (cfg.referrerTrimming) 2 else 0}",
                        checked = cfg.referrerTrimming,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(referrerTrimming = v) } },
                        testTag = "privacy_toggle_13"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "14",
                        title = "CNAME Cloaking Defense",
                        subtitle = "Blocks disguised first-party analytics subdomains & beacons",
                        prefTag = "Strict DNS + CNAME Subdomain Filter",
                        checked = cfg.cnameCloakingDefense,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(cnameCloakingDefense = v) } },
                        testTag = "privacy_toggle_14"
                    )
                }

                // CATEGORY 3: ANTI-FINGERPRINTING (#15 - #21)
                item { SectionHeader(PrivacyCategory.FINGERPRINT.title, "Features #15 – #21") }

                item {
                    PrivacyToggleRow(
                        number = "15",
                        title = "Canvas & WebGL Fingerprint Blocking",
                        subtitle = "Enables resistFingerprinting and disables WebGL GPU readouts",
                        prefTag = "privacy.resistFingerprinting = true · webgl.disabled = ${cfg.canvasWebGlBlocking}",
                        checked = cfg.canvasWebGlBlocking,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(canvasWebGlBlocking = v) } },
                        testTag = "privacy_toggle_15"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "16",
                        title = "AudioContext Fingerprint Protection",
                        subtitle = "Neutralizes WebAudio oscillator & hardware sampling probes",
                        prefTag = "privacy.resistFingerprinting (AudioContext)",
                        checked = cfg.audioContextProtection,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(audioContextProtection = v) } },
                        testTag = "privacy_toggle_16"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "17",
                        title = "Window Size Letterboxing",
                        subtitle = "Quantizes viewport dimensions to resist screen-size tracking",
                        prefTag = "privacy.resistFingerprinting.letterboxing = ${cfg.windowLetterboxing}",
                        checked = cfg.windowLetterboxing,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(windowLetterboxing = v) } },
                        testTag = "privacy_toggle_17"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "18",
                        title = "Font Enumeration Blocking",
                        subtitle = "Disables remote/system font probing via document font prefs",
                        prefTag = "browser.display.use_document_fonts = ${if (cfg.fontEnumerationBlocking) 0 else 1}",
                        checked = cfg.fontEnumerationBlocking,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(fontEnumerationBlocking = v) } },
                        testTag = "privacy_toggle_18"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "19",
                        title = "User-Agent & HTTP Header Spoofing",
                        subtitle = "Masks identity as generic Firefox ESR 128 + en-US,en;q=0.5",
                        prefTag = "general.useragent.override + Accept-Language",
                        checked = cfg.userAgentHeaderSpoofing,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(userAgentHeaderSpoofing = v) } },
                        testTag = "privacy_toggle_19"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "20",
                        title = "Hardware Concurrency & Memory Masking",
                        subtitle = "Clamps navigator.hardwareConcurrency to 2 logical cores",
                        prefTag = "dom.maxHardwareConcurrency = ${if (cfg.hardwareConcurrencyMasking) 2 else 8}",
                        checked = cfg.hardwareConcurrencyMasking,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(hardwareConcurrencyMasking = v) } },
                        testTag = "privacy_toggle_20"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "21",
                        title = "Timezone & Locale Spoofing (UTC)",
                        subtitle = "Forces UTC timezone & uniform en-US locale via RFP",
                        prefTag = "privacy.resistFingerprinting (UTC / en-US)",
                        checked = cfg.timezoneLocaleSpoofing,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(timezoneLocaleSpoofing = v) } },
                        testTag = "privacy_toggle_21"
                    )
                }

                // CATEGORY 4: SESSION & ISOLATION (#22 - #24)
                item { SectionHeader(PrivacyCategory.ISOLATION.title, "Features #22 – #24") }

                item {
                    PrivacyActionRow(
                        number = "22",
                        title = "One-Click Burn / New Identity",
                        subtitle = "Wipes cookies/cache/history, closes tabs & rotates proxy",
                        prefTag = "StorageController.clearData + Next Fastest Relay",
                        actionLabel = "Burn Now",
                        accent = CrimsonBurn,
                        onAction = onBurnIdentity
                    )
                }

                item {
                    PrivacyActionRow(
                        number = "23",
                        title = "Isolated Multi-Account Container Tabs",
                        subtitle = "Separate cookie/storage jars per container profile",
                        prefTag = "GeckoSessionSettings.Builder().contextId(...)",
                        actionLabel = "Containers",
                        accent = EmeraldSignal,
                        onAction = {
                            onDismiss()
                            onOpenContainerTabs()
                        }
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "24",
                        title = "Strict Permission Blocking",
                        subtitle = "Auto-denies camera, mic, geolocation, sensors & notifications",
                        prefTag = "PermissionDelegate -> VALUE_DENY / reject()",
                        checked = cfg.strictPermissionBlocking,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(strictPermissionBlocking = v) } },
                        testTag = "privacy_toggle_24"
                    )
                }

                // CATEGORY 5: ENGINE & TELEMETRY (#25 - #28)
                item { SectionHeader(PrivacyCategory.ENGINE.title, "Features #25 – #28") }

                item {
                    PrivacyToggleRow(
                        number = "25",
                        title = "Global JavaScript & WebAssembly",
                        subtitle = if (cfg.javaScriptAndWasmEnabled) "Enabled (toggle OFF for maximum zero-script hardening)" else "HARDENED: JavaScript & WebAssembly blocked globally",
                        prefTag = "javascript.enabled = ${cfg.javaScriptAndWasmEnabled} · wasm = ${cfg.javaScriptAndWasmEnabled}",
                        checked = cfg.javaScriptAndWasmEnabled,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(javaScriptAndWasmEnabled = v) } },
                        testTag = "privacy_toggle_25"
                    )
                }

                item {
                    PrivacyToggleRow(
                        number = "26",
                        title = "Zero-Telemetry Policy",
                        subtitle = "Disables Mozilla telemetry, crash uploads, studies & pings",
                        prefTag = "toolkit.telemetry.enabled = false · SafeBrowsing.NONE",
                        checked = cfg.zeroTelemetryPolicy,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(zeroTelemetryPolicy = v) } },
                        testTag = "privacy_toggle_26"
                    )
                }

                item {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NumberBadge("27", EmeraldSignal)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Private Search Engine Default",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Zero search-history profiling",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SearchEngine.entries.forEach { engine ->
                                    SelectorPill(
                                        label = engine.displayName,
                                        selected = cfg.searchEngine == engine,
                                        onClick = { onSelectSearchEngine(engine) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    PrivacyToggleRow(
                        number = "28",
                        title = "RAM-Only Execution",
                        subtitle = "Forces Private Browsing Mode & disables disk cache on all tabs",
                        prefTag = "GeckoSessionSettings.usePrivateMode(true)",
                        checked = cfg.ramOnlyExecution,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(ramOnlyExecution = v) } },
                        testTag = "privacy_toggle_28"
                    )
                }

                item { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }
}

@Composable
private fun CounterChip(
    label: String,
    value: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = if (value > 0) EmeraldSignal else TextPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, rangeLabel: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = EmeraldSignal
        )
        Text(
            text = rangeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }
}

@Composable
private fun NumberBadge(number: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}

@Composable
private fun PrivacyToggleRow(
    number: String,
    title: String,
    subtitle: String,
    prefTag: String,
    checked: Boolean,
    accent: Color = EmeraldSignal,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NumberBadge(number = number, accent = if (checked) accent else TextMuted)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = prefTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = VoidBlack,
                    checkedTrackColor = accent,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SlateElevated
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun PrivacyActionRow(
    number: String,
    title: String,
    subtitle: String,
    prefTag: String,
    actionLabel: String,
    accent: Color,
    onAction: () -> Unit
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NumberBadge(number = number, accent = accent)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = prefTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun SelectorPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) EmeraldDim else SlateElevated)
            .border(
                width = 1.dp,
                color = if (selected) EmeraldSignal else HairlineBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) EmeraldSignal else TextSecondary
        )
    }
}
