package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BrowserUiState
import com.example.model.ContainerProfile
import com.example.model.ProxyConnectionState
import com.example.model.StealthBookmark
import com.example.ui.theme.AmberLatency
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

@Composable
fun StartPage(
    uiState: BrowserUiState,
    bookmarks: List<StealthBookmark>,
    onBookmarkClick: (String) -> Unit,
    onOpenProxySwitcher: () -> Unit,
    onOpenPrivacyDrawer: () -> Unit,
    onOpenContainerTab: (ContainerProfile) -> Unit,
    onQuickSearchFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTab = uiState.activeTab
    val isRouted = uiState.proxyConnectionState is ProxyConnectionState.ConnectedProxy ||
        uiState.proxyConnectionState is ProxyConnectionState.TorConnected
    val activeCount = uiState.privacyConfig.activeProtectionCount(isRouted)
    val totalBlocked = uiState.totalTrackersBlocked + uiState.totalAdsBlocked + uiState.totalParamsStripped

    val routeSummary = when (val conn = uiState.proxyConnectionState) {
        is ProxyConnectionState.ConnectedProxy ->
            "${conn.node.flagEmoji} ${conn.node.countryCode.ifBlank { conn.node.protocol.label }} · ${conn.node.pingMs} ms"
        is ProxyConnectionState.TorConnected -> "Tor 3-Hop · :${conn.socksPort}"
        is ProxyConnectionState.TorBootstrapping -> "Tor ${conn.progressPercent}%"
        is ProxyConnectionState.Connecting -> conn.label
        is ProxyConnectionState.Error -> "Route Error"
        ProxyConnectionState.Direct -> {
            val liveCount = uiState.proxyScanState.activeNodes.size
            if (uiState.proxyScanState.isRefreshing) "Scanning proxies..."
            else if (liveCount > 0) "Direct ($liveCount ready)"
            else "Direct + DoH"
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(VoidBlack, ObsidianSurface, VoidBlack)
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero Stealth Emblem
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.sweepGradient(
                            colors = listOf(EmeraldSignal, OnionViolet, EmeraldSignal)
                        ),
                        shape = CircleShape
                    )
                    .padding(4.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_veil_emblem_1797609012909),
                    contentDescription = stringResource(R.string.cd_veil_emblem),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "VEIL",
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary,
                letterSpacing = MaterialTheme.typography.displaySmall.letterSpacing
            )

            Text(
                text = "RAM-Only GeckoView · ${uiState.privacyConfig.searchEngine.displayName} · ${uiState.privacyConfig.dohProvider.displayName}",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Interactive Search Launcher Pill
            Surface(
                color = SlateCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onQuickSearchFocus)
                    .testTag("start_page_search_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = EmeraldSignal,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Search via ${uiState.privacyConfig.searchEngine.displayName} or enter .onion...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 2x2 Telemetry Cockpit Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryTile(
                    icon = Icons.Filled.Public,
                    label = "ACTIVE ROUTE",
                    value = routeSummary,
                    accent = when (uiState.proxyConnectionState) {
                        is ProxyConnectionState.ConnectedProxy -> EmeraldSignal
                        is ProxyConnectionState.TorConnected -> OnionViolet
                        is ProxyConnectionState.TorBootstrapping -> AmberLatency
                        else -> TextPrimary
                    },
                    onClick = onOpenProxySwitcher,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("telemetry_route_tile")
                )
                TelemetryTile(
                    icon = Icons.Filled.VerifiedUser,
                    label = "HARDENING",
                    value = "$activeCount / 28 Active",
                    accent = EmeraldSignal,
                    onClick = onOpenPrivacyDrawer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("telemetry_hardening_tile")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryTile(
                    icon = Icons.Filled.Shield,
                    label = "BLOCKED & STRIPPED",
                    value = "$totalBlocked threats",
                    accent = if (totalBlocked > 0) EmeraldSignal else TextSecondary,
                    onClick = onOpenPrivacyDrawer,
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    icon = Icons.Filled.Memory,
                    label = "CONTAINER",
                    value = activeTab.container.label,
                    accent = activeTab.container.accentColor,
                    onClick = { onOpenContainerTab(activeTab.container) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Isolated Container Launcher Strip (Feature #23)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Layers,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ISOLATED CONTAINER TABS",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                Text(
                    text = "contextId",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ContainerProfile.entries.forEach { profile ->
                    val isCurrent = activeTab.container == profile
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isCurrent) profile.accentColor.copy(alpha = 0.16f) else SlateCard)
                            .border(
                                width = 1.dp,
                                color = if (isCurrent) profile.accentColor else HairlineBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onOpenContainerTab(profile) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("container_chip_${profile.name.lowercase()}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(profile.accentColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = profile.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCurrent) profile.accentColor else TextPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Privacy Audit & Stealth Bookmarks Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = EmeraldSignal,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "PRIVACY AUDIT & STEALTH LINKS",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            bookmarks.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { item ->
                        BookmarkCard(
                            bookmark = item,
                            onClick = { onBookmarkClick(item.url) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Zero-trace footnote pill
            Surface(
                color = EmeraldDim.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = null,
                        tint = EmeraldSignal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Every session executes strictly in RAM (usePrivateMode=true) and auto-wipes on exit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BookmarkCard(
    bookmark: StealthBookmark,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (bookmark.requiresTor) OnionViolet.copy(alpha = 0.55f) else HairlineBorder
    val bgColor = if (bookmark.requiresTor) OnionVioletDim.copy(alpha = 0.35f) else SlateElevated.copy(alpha = 0.7f)

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("bookmark_${bookmark.title.lowercase().replace(" ", "_")}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (bookmark.requiresTor) {
                    Text(
                        text = ".onion",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnionViolet
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = bookmark.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
