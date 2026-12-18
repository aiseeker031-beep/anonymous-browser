package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ProxyConnectionState
import com.example.model.ProxyFilter
import com.example.model.ProxyNode
import com.example.model.ProxyProtocol
import com.example.model.ProxyScanState
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberLatency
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxySwitcherSheet(
    scanState: ProxyScanState,
    connectionState: ProxyConnectionState,
    torEnabled: Boolean,
    selectedFilter: ProxyFilter,
    onSelectFilter: (ProxyFilter) -> Unit,
    onRefreshProxies: () -> Unit,
    onSelectProxy: (ProxyNode) -> Unit,
    onDisconnectProxy: () -> Unit,
    onToggleTor: (Boolean) -> Unit,
    onRotateTorCircuit: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filteredNodes = remember(scanState.activeNodes, selectedFilter) {
        when (selectedFilter) {
            ProxyFilter.ALL -> scanState.activeNodes
            ProxyFilter.SOCKS5 -> scanState.activeNodes.filter { it.protocol == ProxyProtocol.SOCKS5 }
            ProxyFilter.HTTP -> scanState.activeNodes.filter { it.protocol == ProxyProtocol.HTTP }
            ProxyFilter.RESIDENTIAL -> scanState.activeNodes.filter { it.isResidential }
        }
    }

    val activeNodeId = (connectionState as? ProxyConnectionState.ConnectedProxy)?.node?.id

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_proxy_switcher),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = scanState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (scanState.errorMessage != null) AmberLatency else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRefreshProxies,
                    enabled = !scanState.isRefreshing,
                    modifier = Modifier.testTag("proxy_refresh_button")
                ) {
                    if (scanState.isRefreshing) {
                        CircularProgressIndicator(
                            color = EmeraldSignal,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_proxies),
                            tint = EmeraldSignal,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (scanState.isRefreshing) {
                Spacer(modifier = Modifier.height(8.dp))
                val progress = if (scanState.totalCandidates > 0) {
                    scanState.scannedCount.toFloat() / scanState.totalCandidates.toFloat()
                } else {
                    0f
                }
                if (progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = EmeraldSignal,
                        trackColor = SlateCard
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = EmeraldSignal,
                        trackColor = SlateCard
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dedicated Multi-Hop Tor Onion Routing Card (Features #2 & #7)
            Surface(
                color = if (torEnabled) OnionVioletDim.copy(alpha = 0.5f) else SlateCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (torEnabled) OnionViolet else HairlineBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(OnionVioletDim),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = OnionViolet,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tor Multi-Hop Onion Routing",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            val torSub = when (connectionState) {
                                is ProxyConnectionState.TorConnected ->
                                    "3-hop SOCKS5 on 127.0.0.1:${connectionState.socksPort} · .onion ready"
                                is ProxyConnectionState.TorBootstrapping ->
                                    connectionState.statusText
                                else ->
                                    "3-relay encrypted circuit + .onion support"
                            }
                            Text(
                                text = torSub,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (connectionState is ProxyConnectionState.TorConnected) EmeraldSignal else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = torEnabled,
                            onCheckedChange = onToggleTor,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = OnionViolet,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = SlateElevated
                            ),
                            modifier = Modifier.testTag("tor_routing_switch")
                        )
                    }

                    if (connectionState is ProxyConnectionState.TorConnected) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(OnionViolet.copy(alpha = 0.2f))
                                    .border(1.dp, OnionViolet.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                    .clickable(onClick = onRotateTorCircuit)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("tor_new_circuit_button")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Autorenew,
                                        contentDescription = null,
                                        tint = OnionViolet,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "NEW CIRCUIT (NEWNYM)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Disconnect Banner when connected to a Proxy
            if (connectionState is ProxyConnectionState.ConnectedProxy) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = EmeraldDim.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${connectionState.node.flagEmoji} Active: ${connectionState.node.locationLabel} (${connectionState.node.pingMs} ms)",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldSignal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onDisconnectProxy)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("disconnect_proxy_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.LinkOff,
                                    contentDescription = "Disconnect proxy",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Direct",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProxyFilter.entries.forEach { filter ->
                    val selected = filter == selectedFilter
                    val count = when (filter) {
                        ProxyFilter.ALL -> scanState.activeNodes.size
                        ProxyFilter.SOCKS5 -> scanState.activeNodes.count { it.protocol == ProxyProtocol.SOCKS5 }
                        ProxyFilter.HTTP -> scanState.activeNodes.count { it.protocol == ProxyProtocol.HTTP }
                        ProxyFilter.RESIDENTIAL -> scanState.activeNodes.count { it.isResidential }
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) EmeraldDim else SlateCard)
                            .border(
                                width = 1.dp,
                                color = if (selected) EmeraldSignal else HairlineBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectFilter(filter) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("proxy_filter_${filter.name.lowercase()}")
                    ) {
                        Text(
                            text = "${filter.label} ($count)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) EmeraldSignal else TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Live Verified Proxy List (Sorted Fastest -> Slowest)
            if (filteredNodes.isEmpty()) {
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (scanState.isRefreshing) {
                                "Benchmarking live public relays..."
                            } else {
                                scanState.errorMessage ?: "No proxies match this filter"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Remote DNS (socks_remote_dns=true) is enforced automatically on SOCKS5 selection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(filteredNodes, key = { _, node -> node.id }) { index, node ->
                        ProxyServerRow(
                            node = node,
                            isConnected = node.id == activeNodeId,
                            onClick = { onSelectProxy(node) },
                            modifier = Modifier.testTag("proxy_node_item_$index")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProxyServerRow(
    node: ProxyNode,
    isConnected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (pingBg, pingFg) = when {
        node.pingMs <= 300 -> EmeraldDim to EmeraldSignal
        node.pingMs <= 900 -> AmberDim to AmberLatency
        else -> CrimsonDim to CrimsonBurn
    }

    Surface(
        color = if (isConnected) SlateElevated else SlateCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isConnected) 1.5.dp else 1.dp,
            color = if (isConnected) EmeraldSignal else HairlineBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Color-Coded Live Ping Speed Badge right in front of each server
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(pingBg)
                    .border(1.dp, pingFg.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(pingFg)
                    )
                    Text(
                        text = "${node.pingMs} ms",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = pingFg
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Country Flag Emoji
            Text(
                text = node.flagEmoji,
                fontSize = 22.sp
            )

            Spacer(modifier = Modifier.width(10.dp))

            // Country / City + ISP & Residential highlight
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = node.locationLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    ProtocolPill(protocol = node.protocol)
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (node.isResidential) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(EmeraldDim)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "RESIDENTIAL",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSignal
                            )
                        }
                    }
                    Text(
                        text = "${node.isp} · ${node.host}:${node.port}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isConnected) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Connected server",
                    tint = EmeraldSignal,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ProtocolPill(protocol: ProxyProtocol) {
    val bg: Color
    val fg: Color
    if (protocol == ProxyProtocol.SOCKS5) {
        bg = OnionVioletDim
        fg = OnionViolet
    } else {
        bg = SlateElevated
        fg = TextSecondary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = protocol.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}
