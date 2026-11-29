package com.cantussanctimeinradi.app

import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.engine.Midi1ByteStreamParser
import com.cantussanctimeinradi.app.engine.MidiSequenceEngine
import com.cantussanctimeinradi.app.engine.UmpPacketParser
import com.cantussanctimeinradi.app.model.AccidentalType
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.LiturgicalSignType
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.PorrectusStyle
import com.cantussanctimeinradi.app.model.RomanianCue
import com.cantussanctimeinradi.app.model.SpacerSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MeinradFontAuditTest {

    private fun loadMeinradCmapCodepoints(): Set<Int> {
        val candidates = listOf(
            File("src/main/res/font/meinrad.ttf"),
            File("app/src/main/res/font/meinrad.ttf")
        )
        val file = candidates.firstOrNull { it.isFile } ?: error("meinrad.ttf not found")
        val bytes = file.readBytes()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)

        val numTables = buf.getShort(4).toInt() and 0xFFFF
        var cmapOffset = -1
        var p = 12
        repeat(numTables) {
            val tag = String(bytes, p, 4, Charsets.US_ASCII)
            if (tag == "cmap") {
                cmapOffset = buf.getInt(p + 8)
            }
            p += 16
        }
        assertTrue("cmap table must exist in meinrad.ttf", cmapOffset > 0)

        val numSub = buf.getShort(cmapOffset + 2).toInt() and 0xFFFF
        var subOff = -1
        for (i in 0 until numSub) {
            val rec = cmapOffset + 4 + i * 8
            val plat = buf.getShort(rec).toInt() and 0xFFFF
            val enc = buf.getShort(rec + 2).toInt() and 0xFFFF
            val rel = buf.getInt(rec + 4)
            val fmt = buf.getShort(cmapOffset + rel).toInt() and 0xFFFF
            if (fmt == 4 && ((plat == 3 && enc == 1) || plat == 0)) {
                subOff = cmapOffset + rel
                break
            }
        }
        assertTrue("Format 4 Unicode cmap subtable must exist", subOff > 0)

        val segCountX2 = buf.getShort(subOff + 6).toInt() and 0xFFFF
        val segCount = segCountX2 / 2
        val endBase = subOff + 14
        val startBase = endBase + segCountX2 + 2
        val deltaBase = startBase + segCountX2
        val rangeBase = deltaBase + segCountX2

        val mapped = hashSetOf<Int>()
        for (s in 0 until segCount) {
            val endCode = buf.getShort(endBase + s * 2).toInt() and 0xFFFF
            val startCode = buf.getShort(startBase + s * 2).toInt() and 0xFFFF
            val idDelta = buf.getShort(deltaBase + s * 2).toInt()
            val idRangeOffset = buf.getShort(rangeBase + s * 2).toInt() and 0xFFFF
            if (startCode == 0xFFFF && endCode == 0xFFFF) continue
            for (cp in startCode..endCode) {
                val gid = if (idRangeOffset == 0) {
                    (cp + idDelta) and 0xFFFF
                } else {
                    val addr = rangeBase + s * 2 + idRangeOffset + (cp - startCode) * 2
                    val raw = buf.getShort(addr).toInt() and 0xFFFF
                    if (raw == 0) 0 else (raw + idDelta) and 0xFFFF
                }
                if (gid > 0) mapped.add(cp)
            }
        }
        return mapped
    }

    @Test
    fun allNeumeTypesPitchLevelsAndModifiersEmitOnlyMappedMeinradGlyphs() {
        val cmap = loadMeinradCmapCodepoints()
        val missing = mutableListOf<String>()

        fun verifyText(label: String, text: String) {
            for (ch in text) {
                if (ch.code !in cmap) {
                    missing.add("$label -> U+${ch.code.toString(16).uppercase().padStart(4, '0')}")
                }
            }
        }

        // 1. Clefs, B-flat key signatures, and Custos across all clefs and positions
        for (clef in ClefType.entries) {
            verifyText("clef:$clef", MeinradEngine.clefPrefixForLine(ChantLine("l", clef = clef, bFlatKey = false)))
            verifyText("clef+bflat:$clef", MeinradEngine.clefPrefixForLine(ChantLine("l", clef = clef, bFlatKey = true)))
            verifyText("clefToken:$clef", MeinradEngine.encodeTokenToMeinrad(ChantToken("t", NeumeKind.CLEF, clef = clef)))
        }
        for (pos in 0..11) {
            verifyText("custos:$pos", MeinradEngine.encodeTokenToMeinrad(ChantToken("t", NeumeKind.CUSTOS, pitches = listOf(pos))))
            for (acc in AccidentalType.entries) {
                verifyText(
                    "accToken:$acc@$pos",
                    MeinradEngine.encodeTokenToMeinrad(ChantToken("t", NeumeKind.ACCIDENTAL, pitches = listOf(pos), accidental = acc))
                )
            }
        }

        // 2. Divisions, Liturgical signs, Spacers
        for (div in DivisionType.entries) {
            verifyText(
                "division:$div",
                MeinradEngine.encodeTokenToMeinrad(ChantToken("t", NeumeKind.DIVISION, division = div))
            )
        }
        for (sign in LiturgicalSignType.entries) {
            verifyText(
                "sign:$sign",
                MeinradEngine.encodeTokenToMeinrad(ChantToken("t", NeumeKind.LITURGICAL, liturgical = sign))
            )
        }
        for (sp in SpacerSize.entries) {
            verifyText(
                "spacer:$sp",
                MeinradEngine.encodeTokenToMeinrad(ChantToken("t", NeumeKind.SPACER, spacer = sp))
            )
        }

        // 3. All 18 pitched neumes across all 12 pitch levels (default shapes + all modifiers)
        val pitchedKinds = listOf(
            NeumeKind.PUNCTUM,
            NeumeKind.VIRGA,
            NeumeKind.RHOMBUS,
            NeumeKind.QUILISMA,
            NeumeKind.ORISCUS,
            NeumeKind.APOSTROPHA,
            NeumeKind.RECITING,
            NeumeKind.PODATUS,
            NeumeKind.CLIVIS,
            NeumeKind.EPIPHONUS,
            NeumeKind.CEPHALICUS,
            NeumeKind.BISTROPHA,
            NeumeKind.BIVIRGA,
            NeumeKind.TORCULUS,
            NeumeKind.PORRECTUS,
            NeumeKind.CLIMACUS,
            NeumeKind.SCANDICUS,
            NeumeKind.TRISTROPHA
        )
        for (kind in pitchedKinds) {
            for (pos in 0..11) {
                val basePitches = MeinradEngine.buildDefaultShapePitches(kind, pos)
                val baseTok = ChantToken("t", kind, pitches = basePitches)
                val rendered = MeinradEngine.encodeTokenToMeinrad(baseTok)
                assertTrue("Neume $kind at pos $pos must emit non-empty glyph string", rendered.isNotEmpty())
                verifyText("$kind@$pos", rendered)

                // Test with all modifier combinations (including straight vs curved porrectus)
                val styles = if (kind == NeumeKind.PORRECTUS) PorrectusStyle.entries else listOf(null)
                for (style in styles) {
                    for (acc in listOf(null, AccidentalType.FLAT, AccidentalType.NATURAL, AccidentalType.SHARP)) {
                        for (rom in listOf(null, RomanianCue.TENETE, RomanianCue.CELERITER)) {
                            val modTok = baseTok.copy(
                                mora = true,
                                moraCount = 2,
                                episema = true,
                                ictus = true,
                                accidental = acc,
                                romanian = rom,
                                porrectusStyle = style
                            )
                            verifyText("$kind@$pos+mods($acc,$rom,$style)", MeinradEngine.encodeTokenToMeinrad(modTok))
                        }
                    }
                }
            }
        }

        // 4. Exhaustive 2-note interval pairs (all 12 x 12) for all 2-note neumes
        val twoNoteKinds = pitchedKinds.filter { MeinradEngine.requiredNotesForNeume(it) == 2 }
        for (kind in twoNoteKinds) {
            for (a in 0..11) {
                for (b in 0..11) {
                    val adapted = MeinradEngine.adaptPitchesForNeume(kind, listOf(a, b))
                    verifyText(
                        "$kind($a,$b)->$adapted",
                        MeinradEngine.encodeTokenToMeinrad(ChantToken("t", kind, pitches = adapted))
                    )
                }
            }
        }

        // 5. Exhaustive 3-note interval combinations (including wide leaps & top/bottom edges)
        val threeNoteKinds = pitchedKinds.filter { MeinradEngine.requiredNotesForNeume(it) == 3 }
        val samplePositions = listOf(0, 1, 2, 4, 6, 8, 10, 11)
        for (kind in threeNoteKinds) {
            for (a in samplePositions) {
                for (b in samplePositions) {
                    for (c in samplePositions) {
                        val adapted = MeinradEngine.adaptPitchesForNeume(kind, listOf(a, b, c))
                        verifyText(
                            "$kind($a,$b,$c)->$adapted",
                            MeinradEngine.encodeTokenToMeinrad(ChantToken("t", kind, pitches = adapted))
                        )
                    }
                }
            }
        }

        // 6. Full line render with clef, B-flat key, all 18 neumes, and trailing custos
        val line = ChantLine(
            id = "l1",
            clef = ClefType.C4,
            bFlatKey = true,
            showCustos = true,
            tokens = pitchedKinds.mapIndexed { idx, kind ->
                ChantToken("tok_$idx", kind, pitches = MeinradEngine.buildDefaultShapePitches(kind, idx % 12))
            }
        )
        verifyText("full_line", MeinradEngine.encodeLineToMeinrad(line, nextLineFirstPitch = 5))

        assertEquals("Unmapped Meinrad glyphs found: ${missing.take(20)}", 0, missing.size)
    }

    @Test
    fun neumePitchAdaptationMaintainsValidContoursAtStaffEdges() {
        // Podatus at top edge (pos 11) must still ascend (10 -> 11)
        assertEquals(listOf(10, 11), MeinradEngine.buildDefaultShapePitches(NeumeKind.PODATUS, 11))
        // Clivis at bottom edge (pos 0) must still descend (1 -> 0)
        assertEquals(listOf(1, 0), MeinradEngine.buildDefaultShapePitches(NeumeKind.CLIVIS, 0))
        // Torculus at top edge (pos 11) must peak and descend (10 -> 11 -> 10)
        assertEquals(listOf(10, 11, 10), MeinradEngine.buildDefaultShapePitches(NeumeKind.TORCULUS, 11))
        // Porrectus at bottom edge (pos 0) must dip and ascend (1 -> 0 -> 1)
        assertEquals(listOf(1, 0, 1), MeinradEngine.buildDefaultShapePitches(NeumeKind.PORRECTUS, 0))
        // Climacus at bottom edge (pos 0) must descend cleanly (2 -> 1 -> 0)
        assertEquals(listOf(2, 1, 0), MeinradEngine.buildDefaultShapePitches(NeumeKind.CLIMACUS, 0))
        // Scandicus at top edge (pos 11) must ascend cleanly (9 -> 10 -> 11)
        assertEquals(listOf(9, 10, 11), MeinradEngine.buildDefaultShapePitches(NeumeKind.SCANDICUS, 11))
        // Single-anchor multi-head neumes preserve their anchor cleanly
        assertEquals(listOf(6), MeinradEngine.adaptPitchesForNeume(NeumeKind.BIVIRGA, listOf(6, 8)))
        assertEquals(listOf(4), MeinradEngine.adaptPitchesForNeume(NeumeKind.TRISTROPHA, listOf(4, 5, 6)))
    }

    @Test
    fun midiToStaffPosRespectsBFlatKeySignature() {
        // In C4 clef (C4 = pos 8), staff pos 7 = B3 (MIDI 59 natural, MIDI 58 Bb)
        val bbNoKey = MeinradEngine.midiToStaffPos(58, ClefType.C4, bFlatKey = false)
        assertEquals(7, bbNoKey.pos)
        assertEquals(AccidentalType.FLAT, bbNoKey.accidental)

        val bbWithKey = MeinradEngine.midiToStaffPos(58, ClefType.C4, bFlatKey = true)
        assertEquals(7, bbWithKey.pos)
        assertNull("Bb should not emit redundant flat when B-flat key signature is active", bbWithKey.accidental)

        val bNatWithKey = MeinradEngine.midiToStaffPos(59, ClefType.C4, bFlatKey = true)
        assertEquals(7, bNatWithKey.pos)
        assertEquals(AccidentalType.NATURAL, bNatWithKey.accidental)
    }

    @Test
    fun smartFlowStaffPositionsClassifyWithoutTransposeDrift() {
        val podatus = MidiSequenceEngine.classifyStaffPositionsToToken(listOf(4, 6))
        assertNotNull(podatus)
        assertEquals(NeumeKind.PODATUS, podatus!!.kind)
        assertEquals(listOf(4, 6), podatus.pitches)

        val clivis = MidiSequenceEngine.classifyStaffPositionsToToken(listOf(7, 5))
        assertNotNull(clivis)
        assertEquals(NeumeKind.CLIVIS, clivis!!.kind)
        assertEquals(listOf(7, 5), clivis.pitches)

        val torculus = MidiSequenceEngine.classifyStaffPositionsToToken(listOf(5, 7, 5))
        assertNotNull(torculus)
        assertEquals(NeumeKind.TORCULUS, torculus!!.kind)
        assertEquals(listOf(5, 7, 5), torculus.pitches)

        val porrectus = MidiSequenceEngine.classifyStaffPositionsToToken(listOf(6, 4, 6))
        assertNotNull(porrectus)
        assertEquals(NeumeKind.PORRECTUS, porrectus!!.kind)
        assertEquals(listOf(6, 4, 6), porrectus.pitches)
    }

    @Test
    fun midi1ByteStreamParserHandlesRunningStatusRealtimeSysExAndSplitPackets() {
        val notes = mutableListOf<Pair<Int, Int>>()
        val parser = Midi1ByteStreamParser()

        // Standard Note-On (ch 0, C4=60, vel=100), interleaved Clock (0xF8), Running Status (D4=62, vel=90),
        // Note-On velocity 0 (Note-Off, ignored), Active Sensing (0xFE), Program Change (2-byte 0xC0 0x05),
        // SysEx (0xF0 ... 0xF7), then Note-On split across two packets
        val packet1 = byteArrayOf(
            0x90.toByte(), 60, 100,
            0xF8.toByte(),
            62, 90,
            60, 0,
            0xFE.toByte(),
            0xC0.toByte(), 5,
            0xF0.toByte(), 0x7E, 0x01, 0xF7.toByte(),
            0x91.toByte(), 64 // split before velocity byte!
        )
        val packet2 = byteArrayOf(
            110, // completes 0x91 64 110
            65, 80 // running status on ch 1
        )

        parser.parse(packet1, 0, packet1.size) { n, v -> notes.add(n to v) }
        parser.parse(packet2, 0, packet2.size) { n, v -> notes.add(n to v) }

        assertEquals(
            listOf(60 to 100, 62 to 90, 64 to 110, 65 to 80),
            notes
        )
    }

    @Test
    fun umpPacketParserHandlesMidi1InUmpAndMidi2NoteOnAndSkipsOtherTypes() {
        val notes = mutableListOf<Pair<Int, Int>>()

        // Build big-endian UMP words:
        // 1) MT 0x2 (32-bit MIDI 1.0 Channel Voice): Note-On ch 0, note 60, vel 96 -> 0x20903C60
        // 2) MT 0x2 Note-On vel 0 (Note-Off): 0x20903C00 -> ignored
        // 3) MT 0x3 (64-bit Data/SysEx): 2 words -> skipped
        // 4) MT 0x4 (64-bit MIDI 2.0 Channel Voice): Note-On ch 0, note 67, vel16 = 0x8000 -> 64
        // 5) MT 0x4 MIDI 2.0 Note-Off (0x80): ignored
        // 6) MT 0x5 (128-bit Data): 4 words -> skipped
        // 7) MT 0x2 Note-On ch 2, note 69, vel 120 -> 0x20924578
        val words = intArrayOf(
            0x20903C60,
            0x20903C00,
            0x30000000, 0x11223344,
            0x40904300, 0x80000000.toInt(),
            0x40804300, 0x40000000,
            0x50000000, 0x01020304, 0x05060708, 0x090A0B0C,
            0x20924578
        )
        val bb = ByteBuffer.allocate(words.size * 4).order(ByteOrder.BIG_ENDIAN)
        for (w in words) bb.putInt(w)
        val data = bb.array()

        UmpPacketParser.parse(data, 0, data.size) { n, v -> notes.add(n to v) }

        assertEquals(3, notes.size)
        assertEquals(60 to 96, notes[0])
        assertEquals(67, notes[1].first)
        assertTrue("MIDI 2.0 16-bit velocity should scale into 1..127", notes[1].second in 60..68)
        assertEquals(69 to 120, notes[2])
        assertFalse(notes.any { it.second == 0 })
    }

    @Test
    fun wideMultiPitchIntervalsEmitExactOvertypeConnectors() {
        val cmap = loadMeinradCmapCodepoints()

        // Podatus spanning a 3rd (3 -> 5) and a 6th (2 -> 7) must emit 0xEC9x vertical connectors
        val podatusThird = MeinradEngine.encodeTokenCoreToMeinrad(
            ChantToken("p1", NeumeKind.PODATUS, pitches = listOf(3, 5))
        )
        assertTrue("Podatus 3rd must emit 0xEC94 connector", podatusThird.contains('\uEC94'))

        val podatusSixth = MeinradEngine.encodeTokenCoreToMeinrad(
            ChantToken("p2", NeumeKind.PODATUS, pitches = listOf(2, 7))
        )
        for (step in 3..6) {
            assertTrue("Podatus 6th must emit connector at step $step", podatusSixth.contains((0xEC90 + step).toChar()))
        }

        // Epiphonus spanning a 3rd (4 -> 6) and a 5th (3 -> 7) must emit 0xEC9x connectors with zero gaps
        val epiphonusThird = MeinradEngine.encodeTokenCoreToMeinrad(
            ChantToken("e1", NeumeKind.EPIPHONUS, pitches = listOf(4, 6))
        )
        assertTrue("Epiphonus 3rd must emit 0xEC95 connector", epiphonusThird.contains('\uEC95'))

        val epiphonusFifth = MeinradEngine.encodeTokenCoreToMeinrad(
            ChantToken("e2", NeumeKind.EPIPHONUS, pitches = listOf(3, 7))
        )
        for (step in 4..6) {
            assertTrue("Epiphonus 5th must emit connector at step $step", epiphonusFifth.contains((0xEC90 + step).toChar()))
        }

        // Cephalicus spanning a 3rd (6 -> 4) and 5th (8 -> 4) must use 0xEC9x after 'v', never 3-step 0xEC8x overshoot
        val cephalicusFifth = MeinradEngine.encodeTokenCoreToMeinrad(
            ChantToken("c1", NeumeKind.CEPHALICUS, pitches = listOf(8, 4))
        )
        assertFalse("Cephalicus must not use 3-step 0xEC8x overshoot bar", cephalicusFifth.any { it.code in 0xEC80..0xEC8B })
        assertTrue("Cephalicus must anchor overtype connectors on 'v'", cephalicusFifth.contains('v'))
        for (step in 5..7) {
            assertTrue("Cephalicus 5th must emit connector at step $step", cephalicusFifth.contains((0xEC90 + step).toChar()))
        }

        // Porrectus starting more than 3 steps above the two final adjacent pitches (e.g. 8 -> 3 -> 4 and top 11 -> 5 -> 6)
        val widePorrectus = MeinradEngine.encodeTokenCoreToMeinrad(
            ChantToken("pr1", NeumeKind.PORRECTUS, pitches = listOf(8, 3, 4))
        )
        for (step in 4..7) {
            assertTrue("Wide Porrectus 8->3->4 must emit descent connector at step $step", widePorrectus.contains((0xEC90 + step).toChar()))
        }
        val topPorrectus = MeinradEngine.encodeTokenCoreToMeinrad(
            ChantToken("pr2", NeumeKind.PORRECTUS, pitches = listOf(11, 5, 6))
        )
        assertTrue("Top-edge Porrectus 11->5->6 must emit valid glyphs", topPorrectus.isNotEmpty())
        assertTrue("All wide-interval glyphs must be mapped in meinrad.ttf",
            (podatusThird + podatusSixth + epiphonusThird + epiphonusFifth + cephalicusFifth + widePorrectus + topPorrectus)
                .all { it.code in cmap }
        )
    }

    @Test
    fun orientPitchesForNeumeHandlesSimultaneousChordsAndSequentialEntry() {
        // Simultaneous 2-note MIDI chord regardless of arrival order
        assertEquals(listOf(3, 8), MeinradEngine.orientPitchesForNeume(NeumeKind.PODATUS, listOf(8, 3), isSimultaneousChord = true))
        assertEquals(listOf(3, 7), MeinradEngine.orientPitchesForNeume(NeumeKind.EPIPHONUS, listOf(7, 3), isSimultaneousChord = true))
        assertEquals(listOf(8, 3), MeinradEngine.orientPitchesForNeume(NeumeKind.CEPHALICUS, listOf(3, 8), isSimultaneousChord = true))
        assertEquals(listOf(9, 4), MeinradEngine.orientPitchesForNeume(NeumeKind.CLIVIS, listOf(4, 9), isSimultaneousChord = true))

        // Simultaneous 3-note MIDI chord for Porrectus (wide initial drop + 1-step final rise)
        assertEquals(listOf(8, 3, 4), MeinradEngine.orientPitchesForNeume(NeumeKind.PORRECTUS, listOf(3, 8, 4), isSimultaneousChord = true))
        assertEquals(listOf(5, 9, 3), MeinradEngine.orientPitchesForNeume(NeumeKind.TORCULUS, listOf(3, 5, 9), isSimultaneousChord = true))
        assertEquals(listOf(2, 5, 9), MeinradEngine.orientPitchesForNeume(NeumeKind.SCANDICUS, listOf(9, 2, 5), isSimultaneousChord = true))
        assertEquals(listOf(9, 5, 2), MeinradEngine.orientPitchesForNeume(NeumeKind.CLIMACUS, listOf(2, 9, 5), isSimultaneousChord = true))

        // Sequential entry preserves exact wide intervals entered one pitch at a time
        assertEquals(listOf(8, 3, 4), MeinradEngine.orientPitchesForNeume(NeumeKind.PORRECTUS, listOf(8, 3, 4), isSimultaneousChord = false))
        assertEquals(listOf(2, 8), MeinradEngine.orientPitchesForNeume(NeumeKind.PODATUS, listOf(2, 8), isSimultaneousChord = false))
        assertEquals(listOf(3, 7), MeinradEngine.orientPitchesForNeume(NeumeKind.EPIPHONUS, listOf(3, 7), isSimultaneousChord = false))
        assertEquals(listOf(8, 2), MeinradEngine.orientPitchesForNeume(NeumeKind.CEPHALICUS, listOf(8, 2), isSimultaneousChord = false))
    }
}
