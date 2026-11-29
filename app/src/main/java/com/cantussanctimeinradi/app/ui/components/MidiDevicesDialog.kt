package com.cantussanctimeinradi.app.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.model.BluetoothMidiCandidate
import com.cantussanctimeinradi.app.model.MidiConnectionStatus
import com.cantussanctimeinradi.app.model.MidiDeviceSummary
import com.cantussanctimeinradi.app.model.MidiTransportType
import com.cantussanctimeinradi.app.model.RecentMidiPitch
import com.cantussanctimeinradi.app.ui.theme.ForestSuccess
import com.cantussanctimeinradi.app.ui.theme.ForestTint
import com.cantussanctimeinradi.app.ui.theme.Hairline
import com.cantussanctimeinradi.app.ui.theme.HairlineStrong
import com.cantussanctimeinradi.app.ui.theme.IbmPlexMonoFontFamily
import com.cantussanctimeinradi.app.ui.theme.InkMuted
import com.cantussanctimeinradi.app.ui.theme.InkPrimary
import com.cantussanctimeinradi.app.ui.theme.InkSecondary
import com.cantussanctimeinradi.app.ui.theme.PaperCanvas
import com.cantussanctimeinradi.app.ui.theme.PaperFolio
import com.cantussanctimeinradi.app.ui.theme.Rubric
import com.cantussanctimeinradi.app.ui.theme.RubricTint

@Composable
fun MidiDevicesDialog(
    midiStatus: MidiConnectionStatus,
    connectedDevices: List<MidiDeviceSummary>,
    bleCandidates: List<BluetoothMidiCandidate>,
    isScanningBle: Boolean,
    midiTranspose: Int,
    lastMidiPitch: RecentMidiPitch?,
    hasBluetoothPermissions: () -> Boolean,
    onRefreshMidi: () -> Unit,
    onStartBleScan: () -> Unit,
    onStopBleScan: () -> Unit,
    onConnectBleDevice: (BluetoothMidiCandidate) -> Unit,
    onDisconnectBleDevice: (String) -> Unit,
    onSetTranspose: (Int) -> Unit,
    onToggleMidiEnabled: () -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    var pendingBleAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it }
        if (granted) {
            pendingBleAction?.invoke()
            pendingBleAction = null
        } else {
            pendingBleAction = null
            onNotify("Bluetooth permissions are needed to scan and connect Bluetooth MIDI keyboards.")
        }
    }

    fun runWithBluetoothPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasBluetoothPermissions()) {
            pendingBleAction = action
            blePermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            )
        } else {
            action()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperFolio,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Usb, contentDescription = null, tint = Rubric)
                Text(
                    text = stringResource(R.string.action_midi_devices),
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status + Live MIDI Monitor
                Surface(
                    color = if (midiStatus == MidiConnectionStatus.CONNECTED) ForestTint else PaperCanvas,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (midiStatus == MidiConnectionStatus.CONNECTED) ForestSuccess else HairlineStrong
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (midiStatus) {
                                    MidiConnectionStatus.CONNECTED ->
                                        "${connectedDevices.size} MIDI input${if (connectedDevices.size == 1) "" else "s"} active"
                                    MidiConnectionStatus.NO_DEVICES -> "Listening for USB & Bluetooth MIDI"
                                    MidiConnectionStatus.UNSUPPORTED -> "Android MIDI service unavailable"
                                    MidiConnectionStatus.IDLE -> "MIDI listener paused"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (midiStatus == MidiConnectionStatus.CONNECTED) ForestSuccess else InkPrimary
                            )
                            TextButton(onClick = onToggleMidiEnabled) {
                                Text(
                                    text = if (midiStatus == MidiConnectionStatus.IDLE) "Enable" else "Pause",
                                    color = Rubric
                                )
                            }
                        }

                        if (lastMidiPitch != null) {
                            Text(
                                text = "Last Note Received: ${lastMidiPitch.pitchName} (MIDI ${lastMidiPitch.midi})",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 11.sp,
                                color = Rubric
                            )
                        }

                        // Transpose control
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "MIDI Transpose",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PaperFolio)
                                    .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                            ) {
                                IconButton(
                                    onClick = { onSetTranspose(midiTranspose - 1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "Transpose down", modifier = Modifier.size(15.dp))
                                }
                                Text(
                                    text = "${if (midiTranspose >= 0) "+" else ""}$midiTranspose st",
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = InkPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                                IconButton(
                                    onClick = { onSetTranspose(midiTranspose + 1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Transpose up", modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }

                // Section 1: USB & Active Connected MIDI Inputs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Connected USB & MIDI Inputs",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    OutlinedButton(
                        onClick = onRefreshMidi,
                        border = BorderStroke(1.dp, HairlineStrong),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("midi_refresh_usb_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp), tint = InkPrimary)
                        Spacer(Modifier.width(4.dp))
                        Text("Refresh USB", style = MaterialTheme.typography.labelMedium, color = InkPrimary)
                    }
                }

                if (connectedDevices.isEmpty()) {
                    Text(
                        text = "No USB MIDI keyboard detected yet. Plug in a class-compliant USB MIDI keyboard (via USB-C / OTG cable) and tap Refresh USB, or connect via Bluetooth below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        connectedDevices.forEach { dev ->
                            Surface(
                                color = PaperCanvas,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, ForestSuccess.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (dev.transport == MidiTransportType.BLUETOOTH) {
                                                Icons.Outlined.Bluetooth
                                            } else {
                                                Icons.Outlined.Usb
                                            },
                                            contentDescription = null,
                                            tint = ForestSuccess,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = dev.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val proto = if (dev.isUmp) "${dev.transport.label} · UMP" else dev.transport.label
                                            val sub = listOf(proto, dev.manufacturer).filter { it.isNotBlank() }.joinToString(" · ")
                                            Text(
                                                text = sub,
                                                fontFamily = IbmPlexMonoFontFamily,
                                                fontSize = 10.sp,
                                                color = InkMuted
                                            )
                                        }
                                    }
                                    if (dev.bluetoothAddress != null) {
                                        TextButton(onClick = { onDisconnectBleDevice(dev.bluetoothAddress) }) {
                                            Text("Disconnect", color = Rubric, fontSize = 12.sp)
                                        }
                                    } else {
                                        Text(
                                            text = "Active",
                                            fontFamily = IbmPlexMonoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ForestSuccess
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Hairline)

                // Section 2: Bluetooth LE MIDI Discovery & Connection
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bluetooth LE MIDI",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Button(
                        onClick = {
                            if (isScanningBle) {
                                onStopBleScan()
                            } else {
                                runWithBluetoothPermission(onStartBleScan)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isScanningBle) InkSecondary else Rubric
                        ),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("midi_scan_bluetooth_button")
                    ) {
                        if (isScanningBle) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = PaperFolio,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Stop Scan", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Icon(Icons.Outlined.BluetoothSearching, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(stringResource(R.string.action_scan_ble_midi), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Text(
                    text = "Bluetooth MIDI keyboards must be opened here via Android's BLE MIDI service (pairing in system Bluetooth settings alone does not route MIDI notes).",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )

                if (bleCandidates.isEmpty()) {
                    Text(
                        text = if (isScanningBle) {
                            "Scanning for nearby Bluetooth LE MIDI keyboards..."
                        } else {
                            "Tap \"Scan Bluetooth MIDI\" with your Bluetooth MIDI keyboard turned on."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        bleCandidates.forEach { cand ->
                            Surface(
                                color = if (cand.isConnected) ForestTint else PaperCanvas,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (cand.isConnected) ForestSuccess else HairlineStrong
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cand.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(cand.address)
                                                if (cand.isPaired) append(" · Paired")
                                            },
                                            fontFamily = IbmPlexMonoFontFamily,
                                            fontSize = 10.sp,
                                            color = InkMuted
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    when {
                                        cand.isConnected -> {
                                            OutlinedButton(
                                                onClick = { onDisconnectBleDevice(cand.address) },
                                                border = BorderStroke(1.dp, Rubric.copy(alpha = 0.5f))
                                            ) {
                                                Text("Disconnect", color = Rubric, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        cand.isConnecting -> {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = Rubric,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        else -> {
                                            Button(
                                                onClick = {
                                                    runWithBluetoothPermission { onConnectBleDevice(cand) }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text("Connect", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("Done")
            }
        }
    )
}
