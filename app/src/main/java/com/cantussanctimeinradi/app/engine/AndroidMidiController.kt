package com.cantussanctimeinradi.app.engine

import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.Looper
import com.cantussanctimeinradi.app.model.MidiConnectionStatus
import com.cantussanctimeinradi.app.model.MidiDeviceSummary

/**
 * Native Android MidiManager wrapper supporting USB and Bluetooth MIDI keyboards
 * for live Gregorian chant engraving.
 */
class AndroidMidiController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val openDevices = mutableListOf<MidiDevice>()
    private val openPorts = mutableListOf<MidiOutputPort>()
    private var deviceCallback: MidiManager.DeviceCallback? = null
    private var midiManager: MidiManager? = null

    fun connect(
        onNoteOn: (midiNote: Int, velocity: Int) -> Unit,
        onStatusChanged: (List<MidiDeviceSummary>, MidiConnectionStatus) -> Unit
    ) {
        disconnect()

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

        val receiver = object : MidiReceiver() {
            override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                var idx = offset
                val end = offset + count
                while (idx + 2 < end) {
                    val status = msg[idx].toInt() and 0xF0
                    val note = msg[idx + 1].toInt() and 0x7F
                    val velocity = msg[idx + 2].toInt() and 0x7F
                    if (status == 0x90 && velocity > 0) {
                        mainHandler.post { onNoteOn(note, velocity) }
                        idx += 3
                    } else if (status == 0x80 || status == 0x90 || status == 0xB0 || status == 0xE0) {
                        idx += 3
                    } else {
                        idx += 1
                    }
                }
            }
        }

        fun refreshDevices() {
            @Suppress("DEPRECATION")
            val infos = manager.devices.filter { it.outputPortCount > 0 }
            val summaries = infos.map { info ->
                val props = info.properties
                MidiDeviceSummary(
                    id = info.id,
                    name = props.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "MIDI Keyboard",
                    manufacturer = props.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER) ?: ""
                )
            }
            if (infos.isEmpty()) {
                onStatusChanged(emptyList(), MidiConnectionStatus.NO_DEVICES)
            } else {
                onStatusChanged(summaries, MidiConnectionStatus.CONNECTED)
                infos.forEach { info ->
                    manager.openDevice(
                        info,
                        { device ->
                            if (device != null) {
                                openDevices.add(device)
                                for (portIdx in 0 until info.outputPortCount) {
                                    device.openOutputPort(portIdx)?.let { port ->
                                        port.connect(receiver)
                                        openPorts.add(port)
                                    }
                                }
                            }
                        },
                        mainHandler
                    )
                }
            }
        }

        val callback = object : MidiManager.DeviceCallback() {
            override fun onDeviceAdded(device: MidiDeviceInfo) {
                refreshDevices()
            }

            override fun onDeviceRemoved(device: MidiDeviceInfo) {
                refreshDevices()
            }
        }
        deviceCallback = callback
        @Suppress("DEPRECATION")
        manager.registerDeviceCallback(callback, mainHandler)
        refreshDevices()
    }

    fun disconnect() {
        deviceCallback?.let { cb ->
            runCatching { midiManager?.unregisterDeviceCallback(cb) }
        }
        deviceCallback = null
        openPorts.forEach { runCatching { it.close() } }
        openPorts.clear()
        openDevices.forEach { runCatching { it.close() } }
        openDevices.clear()
    }
}
