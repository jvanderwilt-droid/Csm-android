package com.cantussanctimeinradi.app.engine

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import com.cantussanctimeinradi.app.model.BluetoothMidiCandidate
import com.cantussanctimeinradi.app.model.MidiConnectionStatus
import com.cantussanctimeinradi.app.model.MidiDeviceSummary
import com.cantussanctimeinradi.app.model.MidiTransportType
import java.util.UUID

/**
 * Native Android MidiManager controller supporting:
 * 1. USB wired MIDI 1.0 byte-stream keyboards AND Android 13+ (API 33+) UMP / MIDI 2.0 devices.
 * 2. Bluetooth LE MIDI (BLE-MIDI service 03B80E5A-EDE8-4B33-A751-6CE34EC4C700) discovery,
 *    paired Bluetooth device listing, and direct MidiManager.openBluetoothDevice() connection.
 * 3. Per-device port & running-status lifecycle tracking so hot-plugging never duplicates or leaks ports.
 */
class AndroidMidiController(private val context: Context) {

    companion object {
        val BLE_MIDI_SERVICE_UUID: UUID = UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")
        private const val BLE_SCAN_TIMEOUT_MS = 12_000L
    }

    private data class OpenDeviceHandle(
        val summary: MidiDeviceSummary,
        val device: MidiDevice,
        val ports: List<MidiOutputPort>
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private var midiManager: MidiManager? = null
    private var isStarted: Boolean = false

    private var noteOnCallback: ((midiNote: Int, velocity: Int) -> Unit)? = null
    private var statusCallback: ((List<MidiDeviceSummary>, MidiConnectionStatus) -> Unit)? = null

    private val openHandlesById = linkedMapOf<Int, OpenDeviceHandle>()
    private val openingDeviceIds = mutableSetOf<Int>()
    private val openBluetoothByAddress = linkedMapOf<String, OpenDeviceHandle>()
    private val connectingBluetoothAddresses = mutableSetOf<String>()

    private var legacyDeviceCallback: MidiManager.DeviceCallback? = null
    private var byteStreamCallback: MidiManager.DeviceCallback? = null
    private var umpCallback: MidiManager.DeviceCallback? = null

    private var leScanner: BluetoothLeScanner? = null
    private var leScanCallback: ScanCallback? = null
    private var stopScanRunnable: Runnable? = null
    private var isScanningBle: Boolean = false
    private val discoveredBleDevices = linkedMapOf<String, BluetoothMidiCandidate>()
    private var bleCandidatesCallback: ((List<BluetoothMidiCandidate>, Boolean) -> Unit)? = null

    fun hasMidiSupport(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_MIDI) &&
            context.getSystemService(Context.MIDI_SERVICE) != null
    }

    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothEnabled(): Boolean {
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return btManager?.adapter?.isEnabled == true
    }

    fun connect(
        onNoteOn: (midiNote: Int, velocity: Int) -> Unit,
        onStatusChanged: (List<MidiDeviceSummary>, MidiConnectionStatus) -> Unit
    ) {
        disconnect()

        noteOnCallback = onNoteOn
        statusCallback = onStatusChanged

        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_MIDI)) {
            onStatusChanged(emptyList(), MidiConnectionStatus.UNSUPPORTED)
            return
        }

        val manager = context.getSystemService(Context.MIDI_SERVICE) as? MidiManager
        if (manager == null) {
            onStatusChanged(emptyList(), MidiConnectionStatus.UNSUPPORTED)
            return
        }
        midiManager = manager
        isStarted = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val executor = ContextCompat.getMainExecutor(context)

            val bsCb = object : MidiManager.DeviceCallback() {
                override fun onDeviceAdded(device: MidiDeviceInfo) {
                    openStandardDeviceIfNeeded(device, isUmp = false)
                }

                override fun onDeviceRemoved(device: MidiDeviceInfo) {
                    closeDeviceById(device.id)
                    publishStatus()
                }
            }
            val uCb = object : MidiManager.DeviceCallback() {
                override fun onDeviceAdded(device: MidiDeviceInfo) {
                    openStandardDeviceIfNeeded(device, isUmp = true)
                }

                override fun onDeviceRemoved(device: MidiDeviceInfo) {
                    closeDeviceById(device.id)
                    publishStatus()
                }
            }

            byteStreamCallback = bsCb
            umpCallback = uCb
            manager.registerDeviceCallback(MidiManager.TRANSPORT_MIDI_BYTE_STREAM, executor, bsCb)
            manager.registerDeviceCallback(MidiManager.TRANSPORT_UNIVERSAL_MIDI_PACKETS, executor, uCb)
        } else {
            val cb = object : MidiManager.DeviceCallback() {
                override fun onDeviceAdded(device: MidiDeviceInfo) {
                    openStandardDeviceIfNeeded(device, isUmp = false)
                }

                override fun onDeviceRemoved(device: MidiDeviceInfo) {
                    closeDeviceById(device.id)
                    publishStatus()
                }
            }
            legacyDeviceCallback = cb
            @Suppress("DEPRECATION")
            manager.registerDeviceCallback(cb, mainHandler)
        }

        refreshConnectedDevices()
    }

    fun refreshConnectedDevices() {
        val manager = midiManager ?: return
        if (!isStarted) return

        val discovered = linkedMapOf<Int, Pair<MidiDeviceInfo, Boolean>>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Query UMP first so devices exposing both transports prefer their native UMP protocol,
            // while MIDI 1.0 byte-stream USB devices are always captured too.
            manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)
                .filter { it.outputPortCount > 0 }
                .forEach { info -> discovered[info.id] = info to false }

            manager.getDevicesForTransport(MidiManager.TRANSPORT_UNIVERSAL_MIDI_PACKETS)
                .filter { it.outputPortCount > 0 }
                .forEach { info -> discovered.putIfAbsent(info.id, info to true) }
        } else {
            @Suppress("DEPRECATION")
            manager.devices
                .filter { it.outputPortCount > 0 }
                .forEach { info -> discovered[info.id] = info to false }
        }

        // Close any non-BLE devices that are no longer present
        val staleIds = openHandlesById.keys.filter { it !in discovered.keys }
        staleIds.forEach { closeDeviceById(it) }

        discovered.values.forEach { (info, isUmp) ->
            openStandardDeviceIfNeeded(info, isUmp = isUmp)
        }

        publishStatus()
    }

    private fun openStandardDeviceIfNeeded(info: MidiDeviceInfo, isUmp: Boolean) {
        val manager = midiManager ?: return
        if (!isStarted || info.outputPortCount <= 0) return
        if (openHandlesById.containsKey(info.id) || openingDeviceIds.contains(info.id)) return

        openingDeviceIds.add(info.id)
        manager.openDevice(
            info,
            { device ->
                openingDeviceIds.remove(info.id)
                if (!isStarted || device == null) {
                    runCatching { device?.close() }
                    publishStatus()
                    return@openDevice
                }
                val summary = buildSummary(info, isUmp = isUmp, btAddress = null)
                val ports = attachOutputPorts(device, info.outputPortCount, isUmp = isUmp)
                if (ports.isEmpty()) {
                    runCatching { device.close() }
                } else {
                    openHandlesById[info.id] = OpenDeviceHandle(summary, device, ports)
                }
                publishStatus()
            },
            mainHandler
        )
    }

    @SuppressLint("MissingPermission")
    fun startBluetoothScan(
        onCandidatesUpdated: (List<BluetoothMidiCandidate>, Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        bleCandidatesCallback = onCandidatesUpdated

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null) {
            onError("Bluetooth hardware is not available on this device.")
            onCandidatesUpdated(emptyList(), false)
            return
        }
        if (!adapter.isEnabled) {
            onError("Turn on Bluetooth in system settings to scan for Bluetooth MIDI keyboards.")
            onCandidatesUpdated(emptyList(), false)
            return
        }
        if (!hasBluetoothPermissions()) {
            onError("Grant Bluetooth permission to scan and connect Bluetooth MIDI devices.")
            onCandidatesUpdated(emptyList(), false)
            return
        }

        // Always populate currently paired/bonded devices first (works on API 26–36)
        populatePairedBluetoothDevices(adapter)
        publishBleCandidates()

        // On Android 12+ (API 31+), perform active BLE-MIDI service UUID scan (uses neverForLocation)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            stopBluetoothScan(notify = false)
            val scanner = adapter.bluetoothLeScanner
            if (scanner == null) {
                onError("Bluetooth LE scanner unavailable. Pair your keyboard in Android Bluetooth settings first.")
                return
            }
            leScanner = scanner
            val filter = ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(BLE_MIDI_SERVICE_UUID))
                .build()
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()

            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    recordScanResult(result)
                }

                override fun onBatchScanResults(results: MutableList<ScanResult>) {
                    results.forEach { recordScanResult(it) }
                }

                override fun onScanFailed(errorCode: Int) {
                    mainHandler.post {
                        isScanningBle = false
                        publishBleCandidates()
                        onError("Bluetooth MIDI scan failed (code $errorCode). Ensure Bluetooth is enabled.")
                    }
                }
            }
            leScanCallback = cb
            runCatching {
                scanner.startScan(listOf(filter), settings, cb)
                isScanningBle = true
                publishBleCandidates()
                val stopTask = Runnable { stopBluetoothScan(notify = true) }
                stopScanRunnable = stopTask
                mainHandler.postDelayed(stopTask, BLE_SCAN_TIMEOUT_MS)
            }.onFailure { err ->
                isScanningBle = false
                publishBleCandidates()
                onError("Could not start Bluetooth MIDI scan: ${err.message ?: "check permissions"}.")
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBluetoothScan(notify: Boolean = true) {
        stopScanRunnable?.let { mainHandler.removeCallbacks(it) }
        stopScanRunnable = null
        val cb = leScanCallback
        val scanner = leScanner
        leScanCallback = null
        if (cb != null && scanner != null && hasBluetoothPermissions()) {
            runCatching { scanner.stopScan(cb) }
        }
        isScanningBle = false
        if (notify) publishBleCandidates()
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedBluetoothDevices(
        onCandidatesUpdated: (List<BluetoothMidiCandidate>, Boolean) -> Unit
    ) {
        bleCandidatesCallback = onCandidatesUpdated
        if (!hasBluetoothPermissions()) {
            onCandidatesUpdated(emptyList(), false)
            return
        }
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter != null && adapter.isEnabled) {
            populatePairedBluetoothDevices(adapter)
        }
        publishBleCandidates()
    }

    @SuppressLint("MissingPermission")
    fun connectBluetoothDevice(
        address: String,
        fallbackName: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val manager = midiManager
        if (manager == null || !isStarted) {
            onResult(false, "Enable MIDI first before connecting a Bluetooth keyboard.")
            return
        }
        if (!hasBluetoothPermissions()) {
            onResult(false, "Bluetooth permission is required to connect.")
            return
        }
        if (openBluetoothByAddress.containsKey(address)) {
            onResult(true, "$fallbackName is already connected.")
            return
        }
        if (connectingBluetoothAddresses.contains(address)) return

        // Stopping BLE scan before opening a BLE-MIDI GATT connection dramatically improves reliability
        stopBluetoothScan(notify = false)

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        val btDevice: BluetoothDevice? = runCatching { adapter?.getRemoteDevice(address) }.getOrNull()
        if (btDevice == null) {
            onResult(false, "Could not resolve Bluetooth device $fallbackName.")
            return
        }

        connectingBluetoothAddresses.add(address)
        publishBleCandidates()

        runCatching {
            manager.openBluetoothDevice(
                btDevice,
                { device ->
                    connectingBluetoothAddresses.remove(address)
                    if (!isStarted || device == null) {
                        runCatching { device?.close() }
                        publishBleCandidates()
                        publishStatus()
                        onResult(
                            false,
                            "Could not connect to $fallbackName. Ensure it is powered on and supports BLE MIDI."
                        )
                        return@openBluetoothDevice
                    }

                    val info = device.info
                    val portCount = info.outputPortCount.coerceAtLeast(1)
                    val ports = attachOutputPorts(device, portCount, isUmp = false)
                    if (ports.isEmpty()) {
                        runCatching { device.close() }
                        publishBleCandidates()
                        publishStatus()
                        onResult(
                            false,
                            "Connected to $fallbackName, but it exposed no MIDI output ports."
                        )
                        return@openBluetoothDevice
                    }

                    val deviceName = runCatching { btDevice.name }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)
                        ?: fallbackName

                    val summary = MidiDeviceSummary(
                        id = info.id,
                        name = deviceName,
                        manufacturer = info.properties.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER) ?: "Bluetooth MIDI",
                        transport = MidiTransportType.BLUETOOTH,
                        isUmp = false,
                        bluetoothAddress = address
                    )
                    openBluetoothByAddress[address] = OpenDeviceHandle(summary, device, ports)
                    publishBleCandidates()
                    publishStatus()
                    onResult(true, "Bluetooth MIDI connected: $deviceName")
                },
                mainHandler
            )
        }.onFailure { err ->
            connectingBluetoothAddresses.remove(address)
            publishBleCandidates()
            onResult(false, "Bluetooth MIDI connection error: ${err.message ?: "unknown error"}")
        }
    }

    fun disconnectBluetoothDevice(address: String) {
        val handle = openBluetoothByAddress.remove(address)
        if (handle != null) {
            handle.ports.forEach { runCatching { it.close() } }
            runCatching { handle.device.close() }
        }
        connectingBluetoothAddresses.remove(address)
        publishBleCandidates()
        publishStatus()
    }

    private fun attachOutputPorts(
        device: MidiDevice,
        outputPortCount: Int,
        isUmp: Boolean
    ): List<MidiOutputPort> {
        val opened = mutableListOf<MidiOutputPort>()
        for (portIdx in 0 until outputPortCount) {
            val port = device.openOutputPort(portIdx) ?: continue
            val receiver = if (isUmp) {
                object : MidiReceiver() {
                    override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                        UmpPacketParser.parse(msg, offset, count) { note, vel ->
                            mainHandler.post { noteOnCallback?.invoke(note, vel) }
                        }
                    }
                }
            } else {
                val parser = Midi1ByteStreamParser()
                object : MidiReceiver() {
                    override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                        parser.parse(msg, offset, count) { note, vel ->
                            mainHandler.post { noteOnCallback?.invoke(note, vel) }
                        }
                    }
                }
            }
            port.connect(receiver)
            opened.add(port)
        }
        return opened
    }

    @SuppressLint("MissingPermission")
    private fun populatePairedBluetoothDevices(adapter: BluetoothAdapter) {
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        for (dev in bonded) {
            val addr = dev.address ?: continue
            val name = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Bluetooth Device ($addr)"
            val existing = discoveredBleDevices[addr]
            if (existing == null) {
                discoveredBleDevices[addr] = BluetoothMidiCandidate(
                    address = addr,
                    name = name,
                    isPaired = true
                )
            } else {
                discoveredBleDevices[addr] = existing.copy(name = name, isPaired = true)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun recordScanResult(result: ScanResult) {
        val dev = result.device ?: return
        val addr = dev.address ?: return
        val name = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
            ?: runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "BLE MIDI ($addr)"
        val isPaired = runCatching { dev.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
        mainHandler.post {
            discoveredBleDevices[addr] = BluetoothMidiCandidate(
                address = addr,
                name = name,
                isPaired = isPaired
            )
            publishBleCandidates()
        }
    }

    private fun publishBleCandidates() {
        val list = discoveredBleDevices.values
            .map { cand ->
                cand.copy(
                    isConnected = openBluetoothByAddress.containsKey(cand.address),
                    isConnecting = connectingBluetoothAddresses.contains(cand.address)
                )
            }
            .sortedWith(
                compareByDescending<BluetoothMidiCandidate> { it.isConnected }
                    .thenByDescending { it.isConnecting }
                    .thenBy { it.name.lowercase() }
            )
        bleCandidatesCallback?.invoke(list, isScanningBle)
    }

    private fun buildSummary(
        info: MidiDeviceInfo,
        isUmp: Boolean,
        btAddress: String?
    ): MidiDeviceSummary {
        val props = info.properties
        val product = props.getString(MidiDeviceInfo.PROPERTY_PRODUCT)?.takeIf { it.isNotBlank() }
        val name = props.getString(MidiDeviceInfo.PROPERTY_NAME)?.takeIf { it.isNotBlank() }
            ?: product
            ?: "MIDI Keyboard"
        val manufacturer = props.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER).orEmpty()
        val transport = when (info.type) {
            MidiDeviceInfo.TYPE_USB -> MidiTransportType.USB
            MidiDeviceInfo.TYPE_BLUETOOTH -> MidiTransportType.BLUETOOTH
            MidiDeviceInfo.TYPE_VIRTUAL -> MidiTransportType.VIRTUAL
            else -> MidiTransportType.OTHER
        }
        return MidiDeviceSummary(
            id = info.id,
            name = name,
            manufacturer = manufacturer,
            transport = transport,
            isUmp = isUmp,
            bluetoothAddress = btAddress
        )
    }

    private fun closeDeviceById(deviceId: Int) {
        openingDeviceIds.remove(deviceId)
        val handle = openHandlesById.remove(deviceId)
        if (handle != null) {
            handle.ports.forEach { runCatching { it.close() } }
            runCatching { handle.device.close() }
        }
    }

    private fun publishStatus() {
        if (!isStarted) return
        val combined = linkedMapOf<Int, MidiDeviceSummary>()
        openHandlesById.values.forEach { combined[it.summary.id] = it.summary }
        openBluetoothByAddress.values.forEach { combined[it.summary.id] = it.summary }
        val summaries = combined.values.toList()
        val nextStatus = if (summaries.isEmpty()) {
            MidiConnectionStatus.NO_DEVICES
        } else {
            MidiConnectionStatus.CONNECTED
        }
        statusCallback?.invoke(summaries, nextStatus)
    }

    fun disconnect() {
        isStarted = false
        stopBluetoothScan(notify = false)

        legacyDeviceCallback?.let { cb ->
            runCatching { midiManager?.unregisterDeviceCallback(cb) }
        }
        legacyDeviceCallback = null

        byteStreamCallback?.let { cb ->
            runCatching { midiManager?.unregisterDeviceCallback(cb) }
        }
        byteStreamCallback = null

        umpCallback?.let { cb ->
            runCatching { midiManager?.unregisterDeviceCallback(cb) }
        }
        umpCallback = null

        openHandlesById.values.forEach { handle ->
            handle.ports.forEach { runCatching { it.close() } }
            runCatching { handle.device.close() }
        }
        openHandlesById.clear()
        openingDeviceIds.clear()

        openBluetoothByAddress.values.forEach { handle ->
            handle.ports.forEach { runCatching { it.close() } }
            runCatching { handle.device.close() }
        }
        openBluetoothByAddress.clear()
        connectingBluetoothAddresses.clear()
    }
}
