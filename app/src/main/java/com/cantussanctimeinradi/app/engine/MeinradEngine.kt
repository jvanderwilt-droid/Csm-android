package com.cantussanctimeinradi.app.engine

import com.cantussanctimeinradi.app.model.AccidentalType
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.LiturgicalSignType
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.PorrectusStyle
import com.cantussanctimeinradi.app.model.RomanianCue
import com.cantussanctimeinradi.app.model.SpacerSize
import java.util.UUID
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Authentic Saint Meinrad (2021-05-09) TTF character mappings.
 * Verified directly against meinrad-2021-05-09.ttf cmap/glyf tables and
 * Saint Meinrad Archabbey documentation.
 */
object MeinradEngine {

    val CLEF_CHARS: Map<ClefType, String> = mapOf(
        ClefType.C4 to "B",       // U+0042 / U+EA00 — Do on 4th (top) line
        ClefType.C3 to "V",       // U+0056 / U+EA01 — Do on 3rd line
        ClefType.C2 to "C",       // U+0043 / U+EA02 — Do on 2nd line
        ClefType.C1 to "\uEA04",  // U+EA04 — Do on 1st (bottom) line
        ClefType.F3 to "X",       // U+0058 / U+EA03 — Fa on 3rd line
        ClefType.F2 to "Z"        // U+005A / U+EA05 — Fa on 2nd line
    )

    val SPACER_CHARS: Map<SpacerSize, String> = mapOf(
        SpacerSize.THREE to "c",
        SpacerSize.ONE to "v",
        SpacerSize.THREE_EIGHTHS to "z",
        SpacerSize.QUARTER to "b",
        SpacerSize.EIGHTH to "x"
    )

    val DIVISION_CHARS: Map<DivisionType, String> = mapOf(
        DivisionType.MINIMA to "[",
        DivisionType.MINOR to "{",
        DivisionType.MAIOR to "]",
        DivisionType.FINALIS to "}",
        DivisionType.VIRGULA to "\\",
        DivisionType.COMMA to "\uEBF5"
    )

    val LITURGICAL_CHARS: Map<LiturgicalSignType, String> = mapOf(
        LiturgicalSignType.VERSICLE to "\uEBF0",
        LiturgicalSignType.RESPONSE to "\uEBF1",
        LiturgicalSignType.CROSS to "\uEBF2"
    )

    const val LEDGER_ABOVE = "\uEA15"
    const val LEDGER_BELOW = "\uEA16"

    private val PUNCTUM_MAP = listOf(
        "=", "a", "s", "d", "f", "g", "h", "j", "k", "l", ";", "\uEA3B"
    )

    private val BOTTOM_MAP = listOf(
        "+", "A", "S", "D", "F", "G", "H", "J", "K", "L", ":", "\uEA4B"
    )

    private val TOP_MAP = listOf(
        "\uEA50", "Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P", "\uEA5B"
    )

    private val CLIVIS_LEFT_MAP = listOf(
        "\uEA60", "q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "\uEA6B"
    )

    private val VIRGA_MAP = listOf(
        "\uEA70", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "\uEA7B"
    )

    private val RHOMBUS_MAP = listOf(
        "\uEA80", "!", "@", "#", "$", "%", "^", "&", "*", "(", ")", "\uEA8B"
    )

    private val DOT_BY_PITCH = listOf(
        "n", "N", "m", "M", ",", "<", ".", ">", "/", "?", "~", "\uEC3B"
    )

    val MEINRAD_KEYS = listOf("=", "a", "s", "d", "f", "g", "h", "j", "k", "l", ";", "B")

    fun clampPos(n: Int): Int = max(0, min(11, n))

    fun pua(prefixHex: Int, pos: Int): String {
        val clamped = max(0, min(15, pos))
        return ((prefixHex shl 4) or clamped).toChar().toString()
    }

    fun accidentalChar(acc: AccidentalType, pos: Int): String {
        val p = min(clampPos(pos), 10)
        return when (acc) {
            AccidentalType.FLAT -> pua(0xEC0, p)
            AccidentalType.NATURAL -> pua(0xEC1, p)
            AccidentalType.SHARP -> pua(0xEC2, p)
        }
    }

    fun episemaChar(pos: Int, wide: Boolean = false): String {
        return if (wide) {
            pua(0xEC6, min(pos + 1, 11))
        } else {
            pua(0xEC5, min(pos + 1, 13))
        }
    }

    fun ictusChar(pos: Int): String {
        return pua(0xEC4, max(0, min(pos, 12)))
    }

    fun dotChar(pos: Int): String {
        return DOT_BY_PITCH.getOrElse(clampPos(pos)) { "\uEC34" }
    }

    fun ledgerForPos(pos: Int): String = when {
        pos == 0 -> LEDGER_BELOW
        pos >= 10 -> LEDGER_ABOVE
        else -> ""
    }

    private fun encodeSpacing(units: Double?): String {
        if (units == null || units <= 0.0) return ""
        var remainingQuarters = (units * 4.0).roundToInt()
        val sb = StringBuilder()
        while (remainingQuarters >= 12) {
            sb.append('c')
            remainingQuarters -= 12
        }
        while (remainingQuarters >= 4) {
            sb.append('v')
            remainingQuarters -= 4
        }
        while (remainingQuarters >= 1) {
            sb.append('b')
            remainingQuarters -= 1
        }
        return sb.toString()
    }

    fun encodeTokenToMeinrad(token: ChantToken): String {
        val trail = encodeSpacing(token.trailingSpace ?: 1.0)

        when (token.kind) {
            NeumeKind.RAW -> return (token.rawChars ?: "") + encodeSpacing(token.trailingSpace ?: 0.0)
            NeumeKind.SPACER -> return SPACER_CHARS[token.spacer ?: SpacerSize.ONE] ?: "v"
            NeumeKind.CLEF -> return (CLEF_CHARS[token.clef ?: ClefType.C4] ?: "B") + trail
            NeumeKind.DIVISION -> {
                val divChar = DIVISION_CHARS[token.division ?: DivisionType.MINIMA] ?: "["
                val lead = if (token.division == DivisionType.FINALIS) "v" else ""
                return lead + divChar + trail
            }
            NeumeKind.LITURGICAL -> {
                val ch = LITURGICAL_CHARS[token.liturgical ?: LiturgicalSignType.VERSICLE] ?: "\uEBF0"
                return ch + if ((token.trailingSpace ?: 0.0) > 0.0) trail else ""
            }
            NeumeKind.ACCIDENTAL -> {
                val p = clampPos(token.pitches.firstOrNull() ?: 7)
                return accidentalChar(token.accidental ?: AccidentalType.FLAT, p) +
                    encodeSpacing(token.trailingSpace ?: 0.25)
            }
            NeumeKind.CUSTOS -> {
                val p = clampPos(token.pitches.firstOrNull() ?: 5)
                return pua(0xEAA, min(p, 10)) + encodeSpacing(token.trailingSpace ?: 0.0)
            }
            else -> Unit
        }

        val pitches = if (token.pitches.isNotEmpty()) token.pitches.map(::clampPos) else listOf(5)
        val p0 = pitches[0]
        val p1 = pitches.getOrNull(1) ?: clampPos(p0 + 1)
        val p2 = pitches.getOrNull(2) ?: clampPos(p0)

        val prefix = StringBuilder()
        if (token.accidental != null) {
            prefix.append(accidentalChar(token.accidental, p0)).append('b')
        }
        val maxPitch = pitches.max()
        val minPitch = pitches.min()

        when (token.romanian) {
            RomanianCue.TENETE -> prefix.append(pua(0xECA, min(maxPitch + 1, 11)))
            RomanianCue.CELERITER -> prefix.append(pua(0xECB, min(maxPitch + 1, 6)))
            null -> Unit
        }

        val isWideNeume = pitches.size >= 3 ||
            token.kind == NeumeKind.PORRECTUS ||
            token.kind == NeumeKind.TORCULUS

        if (token.episema == true) {
            prefix.append(episemaChar(maxPitch, isWideNeume))
        }
        if (token.ictus == true) {
            prefix.append(ictusChar(minPitch))
        }

        val body = when (token.kind) {
            NeumeKind.PUNCTUM -> ledgerForPos(p0) + PUNCTUM_MAP[p0]
            NeumeKind.VIRGA -> ledgerForPos(p0) + VIRGA_MAP[p0]
            NeumeKind.RHOMBUS -> ledgerForPos(p0) + RHOMBUS_MAP[p0]
            NeumeKind.QUILISMA -> {
                val qPos = min(p0, 10)
                if (token.pitches.size >= 2 && p1 > p0) {
                    pua(0xEA9, qPos) + "b" + ledgerForPos(p1) + PUNCTUM_MAP[p1]
                } else {
                    pua(0xEA9, qPos) + "v"
                }
            }
            NeumeKind.ORISCUS -> ledgerForPos(p0) + pua(0xEB8, p0)
            NeumeKind.APOSTROPHA -> ledgerForPos(p0) + pua(0xEB9, p0)
            NeumeKind.RECITING -> ledgerForPos(p0) + pua(0xEAB, min(p0, 10))
            NeumeKind.PODATUS -> {
                val low = min(p0, p1)
                val clampedHigh = clampPos(max(low + 1, max(p0, p1)))
                val interval = clampedHigh - low
                val sidebar = StringBuilder()
                if (interval >= 3) {
                    for (step in (low + 1) until clampedHigh) {
                        sidebar.append(pua(0xEC9, min(step, 11)))
                    }
                }
                ledgerForPos(low) + ledgerForPos(clampedHigh) +
                    BOTTOM_MAP[low] + TOP_MAP[clampedHigh] + sidebar.toString()
            }
            NeumeKind.CLIVIS -> {
                val high = max(p0, p1)
                val low = clampPos(min(high - 1, min(p0, p1)))
                val interval = high - low
                val sidebar = if (interval >= 2) pua(0xEC7, min(low + 2, 11)) else ""
                ledgerForPos(high) + CLIVIS_LEFT_MAP[high] + sidebar +
                    ledgerForPos(low) + PUNCTUM_MAP[low]
            }
            NeumeKind.EPIPHONUS -> {
                val low = min(p0, p1)
                val high = clampPos(max(low + 1, max(p0, p1)))
                pua(0xEB5, low) + pua(0xEB4, max(1, min(high, 11)))
            }
            NeumeKind.CEPHALICUS -> {
                val high = max(p0, p1)
                val low = clampPos(min(high - 1, min(p0, p1)))
                pua(0xEB6, high) + pua(0xEB7, low) + "v"
            }
            NeumeKind.BISTROPHA -> {
                val a = pua(0xEB9, p0)
                ledgerForPos(p0) + a + "b" + a
            }
            NeumeKind.TRISTROPHA -> {
                val a = pua(0xEB9, p0)
                ledgerForPos(p0) + a + "b" + a + "b" + a
            }
            NeumeKind.BIVIRGA -> {
                val v = VIRGA_MAP[p0]
                ledgerForPos(p0) + v + "z" + v
            }
            NeumeKind.TORCULUS -> {
                val start = p0
                val peak = clampPos(max(p1, start + 1))
                val end = p2
                val drop = peak - end
                val sidebar = if (drop >= 2) pua(0xEC7, min(end + 2, 11)) else ""
                ledgerForPos(start) + PUNCTUM_MAP[start] +
                    ledgerForPos(peak) + CLIVIS_LEFT_MAP[peak] + sidebar +
                    ledgerForPos(end) + PUNCTUM_MAP[end]
            }
            NeumeKind.PORRECTUS -> {
                val start = p0
                val dip = clampPos(min(p1, max(0, start - 1)))
                val end = clampPos(max(p2, dip + 1))
                val drop = max(1, min(3, start - dip))
                val rise = end - dip
                val isStraight = token.porrectusStyle == PorrectusStyle.STRAIGHT || rise >= 2

                val block = when (drop) {
                    1 -> if (isStraight) 0xEAE else 0xEAD
                    2 -> if (isStraight) 0xEB0 else 0xEAF
                    else -> if (isStraight) 0xEB2 else 0xEB1
                }
                val leftBar = pua(0xEC7, min(start, 11))
                val porrPos = max(drop - 1, min(10, start))
                val finalTop = if (rise >= 2) {
                    pua(0xEB3, max(1, min(end, 11)))
                } else {
                    TOP_MAP[end]
                }
                leftBar + pua(block, porrPos) + finalTop
            }
            NeumeKind.CLIMACUS -> {
                val start = p0
                val second = clampPos(if (p1 < start) p1 else max(0, start - 1))
                val third = clampPos(if (p2 < second) p2 else max(0, second - 1))
                val sb = StringBuilder()
                    .append(ledgerForPos(start))
                    .append(VIRGA_MAP[start])
                    .append('z')
                    .append(RHOMBUS_MAP[second])
                    .append('b')
                    .append(RHOMBUS_MAP[third])
                if (pitches.size >= 4) {
                    sb.append('b').append(RHOMBUS_MAP[pitches[3]])
                }
                sb.toString()
            }
            NeumeKind.SCANDICUS -> {
                val n1 = p0
                val n2 = clampPos(max(n1 + 1, p1))
                val n3 = clampPos(max(n2 + 1, p2))
                val interval = n3 - n2
                val sidebar = StringBuilder()
                if (interval >= 3) {
                    for (step in (n2 + 1) until n3) {
                        sidebar.append(pua(0xEC9, min(step, 11)))
                    }
                }
                ledgerForPos(n1) + PUNCTUM_MAP[n1] + "b" +
                    BOTTOM_MAP[n2] + TOP_MAP[n3] + sidebar.toString()
            }
            else -> PUNCTUM_MAP[p0]
        }

        val suffix = StringBuilder()
        if (token.mora == true) {
            val lastPitch = pitches.last()
            suffix.append(dotChar(lastPitch))
            if (token.moraCount == 2 && pitches.size >= 2) {
                suffix.append(dotChar(pitches[pitches.size - 2]))
            }
        }

        return prefix.toString() + body + suffix.toString() + trail
    }

    fun clefPrefixForLine(line: ChantLine): String {
        val sb = StringBuilder()
        sb.append(CLEF_CHARS[line.clef] ?: "B").append('v')
        if (line.bFlatKey) {
            val bPos = getBFlatStaffPos(line.clef)
            if (bPos != null) {
                sb.append(accidentalChar(AccidentalType.FLAT, bPos)).append('v')
            }
        } else {
            sb.append('v')
        }
        return sb.toString()
    }

    fun encodeLineToMeinrad(line: ChantLine, nextLineFirstPitch: Int? = null): String {
        val sb = StringBuilder(clefPrefixForLine(line))
        for (token in line.tokens) {
            sb.append(encodeTokenToMeinrad(token))
        }
        if (line.showCustos && nextLineFirstPitch != null) {
            sb.append('v').append(pua(0xEAA, min(nextLineFirstPitch, 10)))
        }
        return sb.toString()
    }

    fun getFirstPitchOfLine(line: ChantLine): Int? {
        for (t in line.tokens) {
            if (t.pitches.isNotEmpty() &&
                t.kind != NeumeKind.ACCIDENTAL &&
                t.kind != NeumeKind.CUSTOS
            ) {
                return t.pitches.first()
            }
        }
        return null
    }

    fun encodePieceToPlainText(piece: ChantPiece, includeLyrics: Boolean = true): String {
        return piece.lines.mapIndexed { idx, line ->
            val nextPitch = if (idx < piece.lines.lastIndex) {
                getFirstPitchOfLine(piece.lines[idx + 1])
            } else {
                null
            }
            val music = encodeLineToMeinrad(line, nextPitch)
            if (!includeLyrics) {
                music
            } else {
                val lyrics = line.tokens.map { it.syllable.trim() }.filter { it.isNotEmpty() }.joinToString(" ")
                if (lyrics.isNotEmpty()) "$music\n$lyrics" else music
            }
        }.joinToString("\n\n")
    }

    // --- Diatonic Pitch & MIDI Conversion Math ---

    private val DIATONIC_OFFSETS = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val NOTE_NAMES = arrayOf("C", "D", "E", "F", "G", "A", "B")
    private val SOLFEGE_NAMES = arrayOf("Do", "Re", "Mi", "Fa", "Sol", "La", "Ti")

    private data class ClefAnchor(val anchorPos: Int, val anchorDiatonic: Int)

    private fun getClefAnchorDiatonicIndex(clef: ClefType): ClefAnchor = when (clef) {
        ClefType.C4 -> ClefAnchor(8, 0)
        ClefType.C3 -> ClefAnchor(6, 0)
        ClefType.C2 -> ClefAnchor(4, 0)
        ClefType.C1 -> ClefAnchor(2, 0)
        ClefType.F3 -> ClefAnchor(6, -4)
        ClefType.F2 -> ClefAnchor(4, -4)
    }

    fun getBFlatStaffPos(clef: ClefType): Int? {
        val (anchorPos, anchorDiatonic) = getClefAnchorDiatonicIndex(clef)
        for (p in 2..9) {
            val d = anchorDiatonic + (p - anchorPos)
            val letterIdx = ((d % 7) + 7) % 7
            if (letterIdx == 6) return p
        }
        return null
    }

    fun staffPosToMidi(
        pos: Int,
        clef: ClefType,
        bFlat: Boolean = false,
        accidental: AccidentalType? = null
    ): Int {
        val (anchorPos, anchorDiatonic) = getClefAnchorDiatonicIndex(clef)
        val d = anchorDiatonic + (pos - anchorPos)
        val octaveOffset = floor(d / 7.0).toInt()
        val letterIdx = ((d % 7) + 7) % 7
        var midi = 60 + octaveOffset * 12 + DIATONIC_OFFSETS[letterIdx]

        when {
            accidental == AccidentalType.FLAT -> midi -= 1
            accidental == AccidentalType.SHARP -> midi += 1
            accidental != AccidentalType.NATURAL && bFlat && letterIdx == 6 -> midi -= 1
        }
        return midi
    }

    data class StaffPitchLabel(
        val pitchName: String,
        val solfege: String,
        val isLine: Boolean,
        val isFlatByKey: Boolean
    )

    fun getStaffPitchLabel(pos: Int, clef: ClefType, bFlat: Boolean = false): StaffPitchLabel {
        val (anchorPos, anchorDiatonic) = getClefAnchorDiatonicIndex(clef)
        val d = anchorDiatonic + (pos - anchorPos)
        val octave = 4 + floor(d / 7.0).toInt()
        val letterIdx = ((d % 7) + 7) % 7
        val isFlatByKey = bFlat && letterIdx == 6
        val pitchName = "${NOTE_NAMES[letterIdx]}${if (isFlatByKey) "♭" else ""}$octave"
        val solfege = if (isFlatByKey) "Te" else SOLFEGE_NAMES[letterIdx]
        val isLine = pos % 2 == 0
        return StaffPitchLabel(pitchName, solfege, isLine, isFlatByKey)
    }

    data class MidiMappedPitch(
        val pos: Int,
        val accidental: AccidentalType?,
        val pitchName: String,
        val solfege: String
    )

    fun midiToStaffPos(
        midiNote: Int,
        clef: ClefType,
        transposeSemitones: Int = 0
    ): MidiMappedPitch {
        val adjusted = midiNote + transposeSemitones
        val (anchorPos, anchorDiatonic) = getClefAnchorDiatonicIndex(clef)
        val semisFromC4 = adjusted - 60
        val octaveOffset = floor(semisFromC4 / 12.0).toInt()
        val pc = ((semisFromC4 % 12) + 12) % 12

        val (deg, acc) = when (pc) {
            0 -> 0 to null
            1 -> 0 to AccidentalType.SHARP
            2 -> 1 to null
            3 -> 2 to AccidentalType.FLAT
            4 -> 2 to null
            5 -> 3 to null
            6 -> 3 to AccidentalType.SHARP
            7 -> 4 to null
            8 -> 5 to AccidentalType.FLAT
            9 -> 5 to null
            10 -> 6 to AccidentalType.FLAT
            else -> 6 to null
        }

        val targetDiatonic = octaveOffset * 7 + deg
        val rawPos = anchorPos + (targetDiatonic - anchorDiatonic)
        val pos = clampPos(rawPos)
        val info = getStaffPitchLabel(pos, clef, acc == AccidentalType.FLAT && deg == 6)
        return MidiMappedPitch(pos, acc, info.pitchName, info.solfege)
    }

    fun formatCodepoints(str: String): String {
        return str.map { ch ->
            "U+" + ch.code.toString(16).uppercase().padStart(4, '0')
        }.joinToString(" ")
    }

    fun getNeumeDisplayName(kind: NeumeKind): String = when (kind) {
        NeumeKind.PUNCTUM -> "Punctum"
        NeumeKind.VIRGA -> "Virga"
        NeumeKind.RHOMBUS -> "Punctum Inclinatum"
        NeumeKind.QUILISMA -> "Quilisma"
        NeumeKind.ORISCUS -> "Oriscus"
        NeumeKind.APOSTROPHA -> "Apostropha"
        NeumeKind.RECITING -> "Reciting Tone"
        NeumeKind.PODATUS -> "Podatus (Pes)"
        NeumeKind.CLIVIS -> "Clivis"
        NeumeKind.EPIPHONUS -> "Epiphonus (Liquescent)"
        NeumeKind.CEPHALICUS -> "Cephalicus (Liquescent)"
        NeumeKind.BISTROPHA -> "Bistropha"
        NeumeKind.BIVIRGA -> "Bivirga"
        NeumeKind.TORCULUS -> "Torculus"
        NeumeKind.PORRECTUS -> "Porrectus"
        NeumeKind.CLIMACUS -> "Climacus"
        NeumeKind.SCANDICUS -> "Scandicus"
        NeumeKind.TRISTROPHA -> "Tristropha"
        NeumeKind.DIVISION -> "Division / Breath"
        NeumeKind.CLEF -> "Clef Change"
        NeumeKind.ACCIDENTAL -> "Accidental"
        NeumeKind.CUSTOS -> "Custos"
        NeumeKind.SPACER -> "Staff Spacer"
        NeumeKind.LITURGICAL -> "Liturgical Sign"
        NeumeKind.RAW -> "Raw Meinrad"
    }

    fun requiredNotesForNeume(kind: NeumeKind): Int = when (kind) {
        NeumeKind.PODATUS,
        NeumeKind.CLIVIS,
        NeumeKind.QUILISMA,
        NeumeKind.EPIPHONUS,
        NeumeKind.CEPHALICUS -> 2
        NeumeKind.TORCULUS,
        NeumeKind.PORRECTUS,
        NeumeKind.CLIMACUS,
        NeumeKind.SCANDICUS -> 3
        else -> 1
    }

    fun buildDefaultShapePitches(kind: NeumeKind, anchor: Int): List<Int> = when (kind) {
        NeumeKind.PODATUS,
        NeumeKind.EPIPHONUS,
        NeumeKind.QUILISMA -> listOf(anchor, clampPos(anchor + 1))
        NeumeKind.CLIVIS,
        NeumeKind.CEPHALICUS -> listOf(anchor, clampPos(anchor - 1))
        NeumeKind.TORCULUS -> listOf(anchor, clampPos(anchor + 1), anchor)
        NeumeKind.PORRECTUS -> listOf(anchor, clampPos(anchor - 1), anchor)
        NeumeKind.CLIMACUS -> listOf(anchor, clampPos(anchor - 1), clampPos(anchor - 2))
        NeumeKind.SCANDICUS -> listOf(anchor, clampPos(anchor + 1), clampPos(anchor + 2))
        else -> listOf(anchor)
    }

    fun createTokenId(): String = "tok_${UUID.randomUUID().toString().take(8)}"

    fun createLineId(): String = "line_${UUID.randomUUID().toString().take(8)}"

    fun createChantId(): String = "chant_${UUID.randomUUID().toString().take(8)}"

    fun createSnippetId(): String = "snip_${UUID.randomUUID().toString().take(8)}"
}
