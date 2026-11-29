package com.cantussanctimeinradi.app.engine

/**
 * Stateful MIDI 1.0 byte-stream parser compliant with the MIDI 1.0 specification.
 * Properly handles:
 * - Running Status (omitted repeated status byte for consecutive channel voice messages)
 * - Interleaved 1-byte System Real-Time messages (0xF8..0xFF, e.g. Clock / Active Sensing)
 * - 2-byte channel messages (0xC0 Program Change, 0xD0 Channel Pressure)
 * - 3-byte channel messages (0x80 Note Off, 0x90 Note On, 0xA0 Poly Pressure, 0xB0 CC, 0xE0 Pitch Bend)
 * - System Common (0xF1..0xF6) and System Exclusive (0xF0..0xF7) without corrupting framing
 * - Messages split across multiple Android MidiReceiver.onSend() callbacks
 */
class Midi1ByteStreamParser {
    private var runningStatus: Int = 0
    private var activeStatus: Int = 0
    private var expectedDataBytes: Int = 0
    private var dataIndex: Int = 0
    private val dataBuffer = IntArray(2)
    private var inSysEx: Boolean = false

    fun reset() {
        runningStatus = 0
        activeStatus = 0
        expectedDataBytes = 0
        dataIndex = 0
        inSysEx = false
    }

    fun parse(
        bytes: ByteArray,
        offset: Int,
        count: Int,
        onNoteOn: (note: Int, velocity: Int) -> Unit
    ) {
        val end = (offset + count).coerceAtMost(bytes.size)
        var i = offset.coerceAtLeast(0)
        while (i < end) {
            val b = bytes[i].toInt() and 0xFF
            i++

            // System Real-Time (0xF8..0xFF): 1 byte, can appear anywhere without changing state
            if (b >= 0xF8) {
                continue
            }

            if ((b and 0x80) != 0) {
                // Status byte
                if (b == 0xF0) {
                    inSysEx = true
                    runningStatus = 0
                    activeStatus = 0
                    expectedDataBytes = 0
                    dataIndex = 0
                    continue
                }
                if (b == 0xF7) {
                    inSysEx = false
                    runningStatus = 0
                    activeStatus = 0
                    expectedDataBytes = 0
                    dataIndex = 0
                    continue
                }

                // Any non-realtime status byte terminates SysEx
                inSysEx = false

                if (b in 0x80..0xEF) {
                    runningStatus = b
                    activeStatus = b
                    expectedDataBytes = expectedChannelDataBytes(b)
                    dataIndex = 0
                } else {
                    // System Common (0xF1..0xF6) cancels running status
                    runningStatus = 0
                    activeStatus = b
                    expectedDataBytes = expectedSystemCommonDataBytes(b)
                    dataIndex = 0
                }
            } else {
                // Data byte (0x00..0x7F)
                if (inSysEx) continue

                if (expectedDataBytes == 0 && runningStatus != 0) {
                    // Running status continuation
                    activeStatus = runningStatus
                    expectedDataBytes = expectedChannelDataBytes(runningStatus)
                    dataIndex = 0
                }

                if (expectedDataBytes > 0) {
                    dataBuffer[dataIndex] = b and 0x7F
                    dataIndex++
                    if (dataIndex >= expectedDataBytes) {
                        val statusHigh = activeStatus and 0xF0
                        if (statusHigh == 0x90 && expectedDataBytes == 2) {
                            val note = dataBuffer[0]
                            val velocity = dataBuffer[1]
                            if (velocity > 0) {
                                onNoteOn(note, velocity)
                            }
                        }
                        // Ready for next running-status pair if channel voice message
                        dataIndex = 0
                        if (activeStatus >= 0xF0) {
                            activeStatus = 0
                            expectedDataBytes = 0
                        }
                    }
                }
            }
        }
    }

    private fun expectedChannelDataBytes(status: Int): Int = when (status and 0xF0) {
        0xC0, 0xD0 -> 1
        0x80, 0x90, 0xA0, 0xB0, 0xE0 -> 2
        else -> 0
    }

    private fun expectedSystemCommonDataBytes(status: Int): Int = when (status) {
        0xF1, 0xF3 -> 1
        0xF2 -> 2
        else -> 0
    }
}

/**
 * Universal MIDI Packet (UMP) parser for Android 13+ (API 33+)
 * MidiManager.TRANSPORT_UNIVERSAL_MIDI_PACKETS devices (USB MIDI 2.0 & modern USB MIDI drivers).
 *
 * Parses:
 * - Message Type 0x2: MIDI 1.0 Channel Voice Messages (1 x 32-bit word)
 * - Message Type 0x4: MIDI 2.0 Channel Voice Messages (2 x 32-bit words)
 * Correctly skips all other UMP message types according to their 32/64/96/128-bit packet size.
 */
object UmpPacketParser {

    fun parse(
        bytes: ByteArray,
        offset: Int,
        count: Int,
        onNoteOn: (note: Int, velocity: Int) -> Unit
    ) {
        val end = (offset + count).coerceAtMost(bytes.size)
        var i = offset.coerceAtLeast(0)
        while (i + 4 <= end) {
            val word0 = readInt32BigEndian(bytes, i)
            val messageType = (word0 ushr 28) and 0x0F
            val wordCount = wordsForMessageType(messageType)
            val packetBytes = wordCount * 4
            if (i + packetBytes > end) break

            when (messageType) {
                0x2 -> {
                    // MIDI 1.0 Channel Voice in UMP: [MT:4][Group:4][Status:8][Data1:8][Data2:8]
                    val statusHigh = (word0 ushr 16) and 0xF0
                    val note = (word0 ushr 8) and 0x7F
                    val velocity = word0 and 0x7F
                    if (statusHigh == 0x90 && velocity > 0) {
                        onNoteOn(note, velocity)
                    }
                }
                0x4 -> {
                    // MIDI 2.0 Channel Voice in UMP (64-bit):
                    // word0: [MT:4][Group:4][Status:8][Note:8][AttrType:8]
                    // word1: [Velocity:16][AttrData:16]
                    val word1 = readInt32BigEndian(bytes, i + 4)
                    val statusHigh = (word0 ushr 16) and 0xF0
                    val note = (word0 ushr 8) and 0x7F
                    val velocity16 = (word1 ushr 16) and 0xFFFF
                    if (statusHigh == 0x90) {
                        val vel7 = if (velocity16 == 0) 1 else (velocity16 ushr 9).coerceIn(1, 127)
                        onNoteOn(note, vel7)
                    }
                }
            }

            i += packetBytes
        }
    }

    private fun wordsForMessageType(mt: Int): Int = when (mt) {
        0x0, 0x1, 0x2, 0x6, 0x7 -> 1
        0x3, 0x4, 0x8, 0x9, 0xA -> 2
        0xB, 0xC -> 3
        else -> 4
    }

    private fun readInt32BigEndian(bytes: ByteArray, index: Int): Int {
        return ((bytes[index].toInt() and 0xFF) shl 24) or
            ((bytes[index + 1].toInt() and 0xFF) shl 16) or
            ((bytes[index + 2].toInt() and 0xFF) shl 8) or
            (bytes[index + 3].toInt() and 0xFF)
    }
}
