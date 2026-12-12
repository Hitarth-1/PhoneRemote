package com.example.phoneremote.ui

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.phoneremote.ConnectionState
import com.example.phoneremote.Hid

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("MissingPermission")
@Composable
fun ConnectScreen(
    hid: Hid,
    onRequestPermissions: () -> Unit,
    onRequestDiscoverable: () -> Unit,
    onRequestEnableBluetooth: () -> Unit
) {
    val context = LocalContext.current
    var renameTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showHidden by remember { mutableStateOf(false) }

    val activeBonded = remember(hid.bondedDevices, hid.removedAddresses, hid.favouriteAddress, hid.customNames) {
        hid.bondedDevices
            .filter { it.address !in hid.removedAddresses }
            .sortedByDescending { it.address == hid.favouriteAddress }
    }
    val hiddenBonded = remember(hid.bondedDevices, hid.removedAddresses) {
        hid.bondedDevices.filter { it.address in hid.removedAddresses }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Readiness / Error banner
        if (!hid.hasConnectPermission() || !hid.isBluetoothEnabled || hid.lastError != null) {
            NothingCard(highlighted = true) {
                SectionLabel(
                    when {
                        !hid.hasConnectPermission() -> "PERMISSION REQUIRED"
                        !hid.isBluetoothEnabled -> "BLUETOOTH OFF"
                        else -> "CONNECTION NOTE"
                    }
                )
                Text(
                    text = when {
                        !hid.hasConnectPermission() -> "Allow Nearby devices so Phone Remote can discover, pair, and connect over Bluetooth HID."
                        !hid.isBluetoothEnabled -> "Turn on Bluetooth to register this phone as a wireless mouse and keyboard."
                        else -> hid.lastError ?: ""
                    },
                    fontSize = 13.sp,
                    color = NothingColors.OffWhite,
                    lineHeight = 18.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!hid.hasConnectPermission()) {
                        NothingPillButton("Allow Permission", onClick = onRequestPermissions, inverted = true)
                        NothingPillButton("App Settings", onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            )
                        })
                    } else if (!hid.isBluetoothEnabled) {
                        NothingPillButton("Turn On Bluetooth", onClick = onRequestEnableBluetooth, inverted = true)
                    } else {
                        NothingPillButton("BT Settings", onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                        })
                        NothingPillButton("Retry HID", onClick = { hid.start() })
                    }
                }
            }
        }

        // Actions & Latency Card
        NothingCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("PAIR & LINK")
                Text(
                    text = if (hid.isRegistered) "HID ACTIVE" else "HID IDLE",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    color = if (hid.isRegistered) NothingColors.White else NothingColors.Dim
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NothingPillButton(
                    label = if (hid.isScanning) "Stop Scan" else "Scan Nearby",
                    onClick = {
                        hid.vibrateClick()
                        if (!hid.hasScanPermission() || !hid.hasConnectPermission()) {
                            onRequestPermissions()
                        } else if (hid.isScanning) {
                            hid.stopScan()
                        } else {
                            hid.startScan()
                        }
                    },
                    inverted = !hid.isScanning
                )
                NothingPillButton(
                    label = "Make Discoverable",
                    onClick = {
                        hid.vibrateClick()
                        if (!hid.hasAdvertisePermission()) onRequestPermissions() else onRequestDiscoverable()
                    }
                )
                NothingPillButton(
                    label = "Refresh",
                    onClick = {
                        hid.vibrateClick()
                        hid.refreshBonded()
                        if (!hid.isRegistered) hid.start()
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    SectionLabel("LATENCY")
                    Text(
                        text = hid.latency,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NothingColors.White
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hid.connectionState == ConnectionState.CONNECTED) {
                        NothingPillButton(
                            label = "Disconnect",
                            onClick = { hid.vibrateClick(); hid.disconnect() }
                        )
                    }
                    NothingPillButton(
                        label = "Ping",
                        onClick = { hid.vibrateClick(); hid.ping() },
                        enabled = hid.connectionState == ConnectionState.CONNECTED
                    )
                }
            }
        }

        // Nearby Discovered Devices
        if (hid.isScanning || hid.nearbyDevices.isNotEmpty()) {
            SectionLabel(if (hid.isScanning) "SCANNING NEARBY..." else "NEARBY DEVICES")
            if (hid.nearbyDevices.isEmpty()) {
                NothingCard {
                    Text(
                        text = "Searching for laptops and PCs nearby. Keep Bluetooth open on your PC.",
                        fontSize = 13.sp,
                        color = NothingColors.Secondary
                    )
                }
            } else {
                hid.nearbyDevices.forEach { item ->
                    NothingCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NothingColors.White
                                )
                                Text(
                                    text = "${if (item.isComputer) "PC · " else ""}${item.address}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = NothingColors.Secondary
                                )
                            }
                            NothingPillButton(
                                label = "Pair",
                                inverted = true,
                                onClick = {
                                    hid.vibrateClick()
                                    hid.pairAndConnect(item.device)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Saved / Paired Devices
        SectionLabel("SAVED DEVICES (${activeBonded.size})")
        if (activeBonded.isEmpty()) {
            NothingCard {
                Text(
                    text = "No paired devices yet. Tap SCAN NEARBY to pair from your phone, or tap MAKE DISCOVERABLE and add this phone in your PC's Bluetooth settings.",
                    fontSize = 13.sp,
                    color = NothingColors.Secondary,
                    lineHeight = 19.sp
                )
            }
        } else {
            activeBonded.forEach { device ->
                val isConnected = hid.connectedAddress == device.address
                val isFav = hid.favouriteAddress == device.address
                val name = hid.displayName(device)

                NothingCard(highlighted = isConnected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NothingColors.White
                                )
                                if (isFav) {
                                    Text(
                                        text = "★ FAV",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = NothingColors.White
                                    )
                                }
                            }
                            Text(
                                text = device.address + if (isConnected) " · CONNECTED" else "",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = if (isConnected) NothingColors.White else NothingColors.Secondary
                            )
                        }

                        NothingPillButton(
                            label = if (isConnected) "Disconnect" else "Connect",
                            inverted = !isConnected,
                            onClick = {
                                hid.vibrateClick()
                                if (isConnected) hid.disconnect() else hid.connect(device)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = if (isFav) "UNFAVOURITE" else "SET FAVOURITE",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            color = NothingColors.Secondary,
                            modifier = Modifier.clickable {
                                hid.vibrateClick()
                                hid.toggleFavourite(device.address)
                            }
                        )
                        Text(
                            text = "RENAME",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            color = NothingColors.Secondary,
                            modifier = Modifier.clickable {
                                renameTarget = device.address to name
                            }
                        )
                        Text(
                            text = "REMOVE",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            color = NothingColors.Dim,
                            modifier = Modifier.clickable {
                                hid.vibrateClick()
                                hid.removeDevice(device.address)
                            }
                        )
                    }
                }
            }
        }

        if (hiddenBonded.isNotEmpty()) {
            Text(
                text = if (showHidden) "HIDE REMOVED (${hiddenBonded.size})" else "SHOW REMOVED (${hiddenBonded.size})",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                color = NothingColors.Secondary,
                modifier = Modifier
                    .clickable { showHidden = !showHidden }
                    .padding(vertical = 4.dp)
            )
            if (showHidden) {
                hiddenBonded.forEach { device ->
                    NothingCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(hid.displayName(device), color = NothingColors.OffWhite, fontSize = 14.sp)
                                Text(device.address, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = NothingColors.Dim)
                            }
                            NothingPillButton("Add Back", onClick = { hid.restoreDevice(device.address) })
                        }
                    }
                }
            }
        }

        // Settings Card
        NothingCard {
            SectionLabel("BEHAVIOUR")
            NothingToggleRow(
                title = "Auto-connect",
                subtitle = "Reconnect to favourite or last PC on launch",
                checked = hid.autoConnectEnabled,
                onCheckedChange = { hid.setAutoConnect(it) }
            )
            NothingToggleRow(
                title = "Haptic feedback",
                subtitle = "Subtle vibration on remote presses",
                checked = hid.hapticsEnabled,
                onCheckedChange = { hid.setHaptics(it) }
            )
        }

        // Pairing Guide Card
        NothingCard {
            SectionLabel("PAIRING GUIDE")
            Text(
                text = "1. Keep Phone Remote open so the Bluetooth HID profile is active.\n" +
                    "2. Tap SCAN NEARBY and select your PC, or tap MAKE DISCOVERABLE and pair from your PC.\n" +
                    "3. If your PC was paired before installing Phone Remote, forget it in both Phone & PC Bluetooth settings and pair again.",
                fontSize = 12.sp,
                color = NothingColors.Secondary,
                lineHeight = 18.sp
            )
            NothingPillButton(
                label = "Open Android BT Settings",
                onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } }
            )
        }

        Spacer(Modifier.height(6.dp))
    }

    renameTarget?.let { (address, current) ->
        var text by remember(address) { mutableStateOf(current) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = NothingColors.Surface,
            titleContentColor = NothingColors.White,
            textContentColor = NothingColors.OffWhite,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("RENAME DEVICE", fontFamily = FontFamily.Monospace, fontSize = 14.sp, letterSpacing = 1.4.sp)
            },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NothingColors.White,
                        unfocusedBorderColor = NothingColors.BorderStrong,
                        focusedTextColor = NothingColors.White,
                        unfocusedTextColor = NothingColors.White,
                        cursorColor = NothingColors.White
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    hid.renameDevice(address, text)
                    renameTarget = null
                }) {
                    Text("SAVE", fontFamily = FontFamily.Monospace, color = NothingColors.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("CANCEL", fontFamily = FontFamily.Monospace, color = NothingColors.Secondary)
                }
            }
        )
    }
}
