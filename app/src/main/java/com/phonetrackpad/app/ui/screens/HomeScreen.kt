package com.phonetrackpad.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phonetrackpad.app.bluetooth.BondedDevice
import com.phonetrackpad.app.bluetooth.HidCapability
import com.phonetrackpad.app.bluetooth.HidUiState
import com.phonetrackpad.app.bluetooth.LinkState

@Composable
fun HomeScreen(
    state: HidUiState,
    onConnect: (String) -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onOpenTrackpad: () -> Unit,
    onOpenKeyboard: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val statusColor by animateColorAsState(
        targetValue = when (state.link) {
            LinkState.CONNECTED -> MaterialTheme.colorScheme.primary
            LinkState.CONNECTING, LinkState.REGISTERING -> MaterialTheme.colorScheme.tertiary
            LinkState.ERROR -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "status"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Phone Trackpad", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onOpenAbout) {
                    Icon(Icons.Outlined.Info, contentDescription = "About")
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                }
            }
        }

        item {
            ConnectionPanel(
                state = state,
                statusColor = statusColor,
                onDisconnect = onDisconnect,
                onRefresh = onRefresh,
                onOpenTrackpad = onOpenTrackpad,
                onRequestPermissions = onRequestPermissions
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeTile(
                    title = "Trackpad",
                    subtitle = "Pointer and gestures",
                    icon = { Icon(Icons.Outlined.TouchApp, null) },
                    onClick = onOpenTrackpad,
                    enabled = state.link == LinkState.CONNECTED,
                    modifier = Modifier.weight(1f)
                )
                ModeTile(
                    title = "Keyboard",
                    subtitle = "Keys and media",
                    icon = { Icon(Icons.Outlined.Keyboard, null) },
                    onClick = onOpenKeyboard,
                    enabled = state.link == LinkState.CONNECTED,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Column(Modifier.padding(top = 4.dp)) {
                Text("Paired hosts", style = MaterialTheme.typography.titleLarge)
            }
        }

        if (state.bondedDevices.isEmpty()) {
            item {
                EmptyDevicePanel(onRefresh)
            }
        }

        items(state.bondedDevices, key = { it.address }) { device ->
            DeviceRow(
                device = device,
                selected = device.address == state.hostAddress,
                enabled = state.link == LinkState.READY || state.link == LinkState.CONNECTED ||
                    state.link == LinkState.ERROR || state.link == LinkState.IDLE,
                onClick = { onConnect(device.address) }
            )
        }
    }
}

@Composable
private fun ConnectionPanel(
    state: HidUiState,
    statusColor: Color,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onOpenTrackpad: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(state.link.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelLarge, color = statusColor, modifier = Modifier.padding(start = 10.dp))
                Spacer(Modifier.weight(1f))
                Icon(Icons.Outlined.Bluetooth, contentDescription = null, tint = statusColor)
            }

            Column {
                Text(text = state.hostName ?: "No host connected", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.link == LinkState.CONNECTED) {
                    Button(onClick = onOpenTrackpad, shape = RoundedCornerShape(8.dp)) {
                        Icon(Icons.Outlined.TouchApp, null, Modifier.size(18.dp))
                        Text("Trackpad", Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(onClick = onDisconnect, shape = RoundedCornerShape(8.dp)) {
                        Text("Disconnect")
                    }
                } else {
                    FilledTonalButton(onClick = onRefresh, shape = RoundedCornerShape(8.dp)) {
                        Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp))
                        Text("Refresh", Modifier.padding(start = 8.dp))
                    }
                    if (state.capability == HidCapability.PERMISSION_DENIED) {
                        Button(onClick = onRequestPermissions, shape = RoundedCornerShape(8.dp)) {
                            Text("Permissions")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeTile(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .then(if (enabled) Modifier else Modifier.alpha(0.48f))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) { icon() }
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 10.dp))
        }
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyDevicePanel(onRefresh: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(16.dp)
    ) {
        Text("No paired devices found.", style = MaterialTheme.typography.titleMedium)
        Text(
            "Pair in system Bluetooth settings, then refresh here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
        )
        OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(8.dp)) {
            Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp))
            Text("Refresh", Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun DeviceRow(
    device: BondedDevice,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                else MaterialTheme.colorScheme.surface
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(8.dp)
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
        )
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(device.name, style = MaterialTheme.typography.titleMedium)
            Text(
                device.address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Text(
                "ACTIVE",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Black
            )
        }
    }
}
