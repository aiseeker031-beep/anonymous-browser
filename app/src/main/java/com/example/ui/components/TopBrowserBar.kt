package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BrowserTab
import com.example.model.ProxyConnectionState
import com.example.model.ProxyScanState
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

@Composable
fun TopBrowserBar(
    activeTab: BrowserTab,
    addressInput: String,
    proxyConnectionState: ProxyConnectionState,
    proxyScanState: ProxyScanState,
    isBurning: Boolean,
    onAddressInputChange: (String) -> Unit,
    onSubmitAddress: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenProxySwitcher: () -> Unit,
    onBurnIdentity: () -> Unit,
    onOpenPrivacyDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    Surface(
        color = ObsidianSurface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            // Row 1: Prominent VPN/Proxy Shield Switcher + Burn Identity + Privacy Vault
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VpnStatusPill(
                    connectionState = proxyConnectionState,
                    scanState = proxyScanState,
                    onClick = onOpenProxySwitcher
                )

                // Address / Search Field
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateCard)
                        .border(
                            width = 1.dp,
                            color = when {
                                activeTab.isOnion -> OnionViolet.copy(alpha = 0.7f)
                                activeTab.isSecure -> HairlineBorder
                                else -> AmberLatency.copy(alpha = 0.7f)
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(start = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when {
                            activeTab.isOnion -> Icons.Filled.Security
                            activeTab.isSecure -> Icons.Filled.Lock
                            else -> Icons.Filled.LockOpen
                        },
                        contentDescription = if (activeTab.isSecure) "Encrypted connection" else "Unencrypted connection",
                        tint = when {
                            activeTab.isOnion -> OnionViolet
                            activeTab.isSecure -> EmeraldSignal
                            else -> AmberLatency
                        },
                        modifier = Modifier.size(15.dp)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (addressInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.hint_address_bar),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = addressInput,
                            onValueChange = onAddressInputChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelLarge.copy(color = TextPrimary),
                            cursorBrush = SolidColor(EmeraldSignal),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    focusManager.clearFocus()
                                    onSubmitAddress(addressInput)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("address_bar_input")
                        )
                    }

                    if (!activeTab.isStartPage) {
                        IconButton(
                            onClick = onReloadOrStop,
                            modifier = Modifier.testTag("reload_stop_button")
                        ) {
                            Icon(
                                imageVector = if (activeTab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                                contentDescription = stringResource(
                                    if (activeTab.isLoading) R.string.cd_nav_stop else R.string.cd_nav_reload
                                ),
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Feature #22: One-Click Burn / New Identity Button right in the top toolbar
                IconButton(
                    onClick = onBurnIdentity,
                    modifier = Modifier.testTag("burn_identity_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isBurning) CrimsonBurn else CrimsonDim)
                            .border(1.dp, CrimsonBurn.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBurning) {
                            CircularProgressIndicator(
                                color = TextPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = stringResource(R.string.cd_burn_identity),
                                tint = CrimsonBurn,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Privacy 28-Controls Drawer Trigger
                IconButton(
                    onClick = onOpenPrivacyDrawer,
                    modifier = Modifier.testTag("privacy_drawer_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SlateElevated)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = stringResource(R.string.cd_privacy_drawer),
                            tint = EmeraldSignal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Loading progress line
            AnimatedVisibility(
                visible = activeTab.isLoading && !activeTab.isStartPage,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LinearProgressIndicator(
                    progress = { (activeTab.loadProgress.coerceIn(5, 100)) / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = if (activeTab.isOnion) OnionViolet else EmeraldSignal,
                    trackColor = SlateCard
                )
            }

            if (!activeTab.isLoading || activeTab.isStartPage) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(HairlineBorder.copy(alpha = 0.6f))
                )
            }
        }
    }
}

@Composable
private fun VpnStatusPill(
    connectionState: ProxyConnectionState,
    scanState: ProxyScanState,
    onClick: () -> Unit
) {
    val (bgColor, borderColor, accentColor, labelText) = when (connectionState) {
        is ProxyConnectionState.ConnectedProxy -> {
            val node = connectionState.node
            val code = node.countryCode.ifBlank { node.protocol.label }
            Quad(
                EmeraldDim,
                EmeraldSignal,
                EmeraldSignal,
                "${node.flagEmoji} $code · ${node.pingMs}ms"
            )
        }
        is ProxyConnectionState.TorConnected -> Quad(
            OnionVioletDim,
            OnionViolet,
            OnionViolet,
            "\uD83E\uDDC5 TOR"
        )
        is ProxyConnectionState.TorBootstrapping -> Quad(
            OnionVioletDim,
            AmberLatency,
            AmberLatency,
            "TOR ${connectionState.progressPercent}%"
        )
        is ProxyConnectionState.Connecting -> Quad(
            SlateElevated,
            AmberLatency,
            AmberLatency,
            "SYNC"
        )
        is ProxyConnectionState.Error -> Quad(
            CrimsonDim,
            CrimsonBurn,
            CrimsonBurn,
            "VPN !"
        )
        ProxyConnectionState.Direct -> {
            val count = scanState.activeNodes.size
            val text = when {
                scanState.isRefreshing -> "SCAN"
                count > 0 -> "VPN ($count)"
                else -> "VPN"
            }
            Quad(SlateElevated, HairlineBorder, EmeraldSignal, text)
        }
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor.copy(alpha = 0.8f)), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("vpn_shield_button"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (scanState.isRefreshing && connectionState is ProxyConnectionState.Direct) {
                CircularProgressIndicator(
                    color = EmeraldSignal,
                    strokeWidth = 1.8.dp,
                    modifier = Modifier.size(13.dp)
                )
            } else if (connectionState is ProxyConnectionState.ConnectedProxy ||
                connectionState is ProxyConnectionState.TorConnected
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = stringResource(R.string.cd_vpn_shield),
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }

            Text(
                text = labelText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
