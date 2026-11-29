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
 * Verified directly against meinrad.ttf cmap, hmtx, and glyf bounding boxes across
 * all 12 diatonic staff levels (0..11) and all neume interval combinations.
 */
object MeinradEngine {

    val CLEF_CHARS: Map<ClefType, String> = mapOf(
        ClefType.C4 to "B",       // Do on 4th (top) line
        ClefType.C3 to "V",       // Do on 3rd line
        ClefType.C2 to "C",       // Do on 2nd line
        ClefType.C1 to "\uEA04",  // Do on 1st (bottom) line
        ClefType.F3 to "X",       // Fa on 3rd line
        ClefType.F2 to "Z"        // Fa on 2nd line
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

    // Zero-width ledger lines (x=0..94; y=672..682 above L4, y=-168..-158 below L1).
    // Note: Standard Meinrad glyphs at pos 0 and pos 10 already include built-in ledger lines,
    // while pos 11 sits above the top ledger and requires LEDGER_ABOVE.
    const val LEDGER_ABOVE = "\uEA15"
    const val LEDGER_BELOW = "\uEA16"

    // 12 staff levels (0..11), all w=84
    private val PUNCTUM_MAP = listOf(
        "=", "a", "s", "d", "f", "g", "h", "j", "k", "l", ";", "\uEA3B"
    )

    // Podatus / Scandicus lower notehead (0..10 ONLY; all zero-width w=0 overlays onto TOP_MAP)
    private val BOTTOM_MAP = listOf(
        "+", "A", "S", "D", "F", "G", "H", "J", "K", "L", ":"
    )

    // Podatus / Porrectus / Scandicus upper notehead (0..11, all w=84)
    private val TOP_MAP = listOf(
        "\uEA50", "Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P", "\uEA5B"
    )

    // Clivis / Torculus upper-left notehead with descending left stem (0..11, all w=84)
    private val CLIVIS_LEFT_MAP = listOf(
        "\uEA60", "q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "\uEA6B"
    )

    // Virga (1..11 exist natively; pos 0 is synthesized cleanly with right stem 0xEC80 + '=')
    private val VIRGA_MAP = listOf(
        "", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "\uEA7B"
    )

    // Punctum inclinatum / Rhombus (0..11, all w=84)
    private val RHOMBUS_MAP = listOf(
        "\uEA80", "!", "@", "#", "$", "%", "^", "&", "*", "(", ")", "\uEA8B"
    )

    // Zero-width Mora dots (0..10 exist; '~' at pos 10 sits at y=721..762, cleanly serving pos 10 and 11)
    private val DOT_BY_PITCH = listOf(
        "n", "N", "m", "M", ",", "<", ".", ">", "/", "?", "~"
    )

    val MEINRAD_KEYS = listOf("=", "a", "s", "d", "f", "g", "h", "j", "k", "l", ";", "B")

    fun clampPos(n: Int): Int = max(0, min(11, n))

    fun pua(prefixHex: Int, pos: Int): String {
        val clamped = max(0, min(15, pos))
        return ((prefixHex shl 4) or clamped).toChar().toString()
    }

    fun accidentalChar(acc: AccidentalType, pos: Int): String {
        val p = clampPos(pos)
        return when (acc) {
            // Flat glyphs in meinrad.ttf exist at 0xEC00..0xEC09 (0xEC0A is unmapped)
            AccidentalType.FLAT -> pua(0xEC0, min(p, 9))
            AccidentalType.NATURAL -> pua(0xEC1, min(p, 10))
            AccidentalType.SHARP -> pua(0xEC2, min(p, 10))
        }
    }

    /**
     * Horizontal episema placed cleanly in the space above [pos] without colliding with staff lines
     * or emitting unmapped codepoint 0xEC5C.
     */
    fun episemaChar(pos: Int, wide: Boolean = false): String {
        val p = clampPos(pos)
        val idx = if (p >= 11) 11 else ((p + 1) and -2).coerceIn(0, 10)
        return if (wide) pua(0xEC6, idx) else pua(0xEC5, idx)
    }

    /**
     * Vertical episema (ictus) placed cleanly underneath [pos] across all 12 pitch levels (0..11).
     * In meinrad.ttf, 0xEC4E/0xEC4F sit below pos 0/1, and 0xEC4[pos - 2] sits below pos 2..11.
     */
    fun ictusChar(pos: Int): String {
        return when (val p = clampPos(pos)) {
            0 -> pua(0xEC4, 0xE)
            1 -> pua(0xEC4, 0xF)
            else -> pua(0xEC4, (p - 2).coerceIn(0, 9))
        }
    }

    fun dotChar(pos: Int): String {
        return DOT_BY_PITCH[min(clampPos(pos), 10)]
    }

    fun ledgerForPos(pos: Int): String = when {
        pos >= 11 -> LEDGER_ABOVE
        else -> ""
    }

    private fun virgaGlyph(pos: Int): String {
        val p = clampPos(pos)
        return if (p == 0) {
            // 0xEA70 does not exist in meinrad.ttf; 0xEC80 is a zero-width right-edge downward stem
            // matching a Virga at pos 0 when overlaid on PUNCTUM_MAP[0] ('=').
            pua(0xEC8, 0) + PUNCTUM_MAP[0]
        } else {
            ledgerForPos(p) + VIRGA_MAP[p]
        }
    }

    private fun apostrophaGlyph(pos: Int): String {
        val p = clampPos(pos)
        return if (p <= 10) pua(0xEB9, p) else LEDGER_ABOVE + PUNCTUM_MAP[11]
    }

    /**
     * Emits zero-width 1-step vertical connector bars (0xEC9x at x=-5..4) spanning
     * strictly between [low] and [high] along the boundary between two noteheads.
     */
    private fun verticalConnector(low: Int, high: Int): String {
        if (high - low < 2) return ""
        val sb = StringBuilder()
        for (step in (low + 1) until high) {
            sb.append(pua(0xEC9, clampPos(step)))
        }
        return sb.toString()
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

    fun encodeTokenCoreToMeinrad(token: ChantToken): String {
        return encodeTokenInternal(token, includeTrailingSpace = false)
    }

    fun encodeTokenToMeinrad(token: ChantToken): String {
        return encodeTokenInternal(token, includeTrailingSpace = true)
    }

    private fun encodeTokenInternal(token: ChantToken, includeTrailingSpace: Boolean): String {
        val effectiveTrailing = if (token.mora == true) {
            max(token.trailingSpace ?: 1.0, 1.0)
        } else {
            token.trailingSpace ?: 1.0
        }
        val trail = if (includeTrailingSpace) encodeSpacing(effectiveTrailing) else ""

        when (token.kind) {
            NeumeKind.RAW -> return (token.rawChars ?: "") +
                if (includeTrailingSpace) encodeSpacing(token.trailingSpace ?: 0.0) else ""
            NeumeKind.SPACER -> return SPACER_CHARS[token.spacer ?: SpacerSize.ONE] ?: "v"
            NeumeKind.CLEF -> return (CLEF_CHARS[token.clef ?: ClefType.C4] ?: "B") + trail
            NeumeKind.DIVISION -> {
                val divChar = DIVISION_CHARS[token.division ?: DivisionType.MINIMA] ?: "["
                val lead = if (token.division == DivisionType.FINALIS) "v" else ""
                return lead + divChar + trail
            }
            NeumeKind.LITURGICAL -> {
                val ch = LITURGICAL_CHARS[token.liturgical ?: LiturgicalSignType.VERSICLE] ?: "\uEBF0"
                return ch + if (includeTrailingSpace && (token.trailingSpace ?: 0.0) > 0.0) trail else ""
            }
            NeumeKind.ACCIDENTAL -> {
                val p = clampPos(token.pitches.firstOrNull() ?: 7)
                return accidentalChar(token.accidental ?: AccidentalType.FLAT, p) +
                    if (includeTrailingSpace) encodeSpacing(token.trailingSpace ?: 0.25) else ""
            }
            NeumeKind.CUSTOS -> {
                val p = clampPos(token.pitches.firstOrNull() ?: 5)
                return ledgerForPos(p) + pua(0xEAA, p) +
                    if (includeTrailingSpace) encodeSpacing(token.trailingSpace ?: 0.0) else ""
            }
            else -> Unit
        }

        val pitches = if (token.pitches.isNotEmpty()) token.pitches.map(::clampPos) else listOf(5)
        val p0 = pitches[0]
        val p1 = pitches.getOrNull(1) ?: clampPos(p0 + 1)
        val p2 = pitches.getOrNull(2) ?: p0

        val prefix = StringBuilder()
        if (token.accidental != null) {
            prefix.append(accidentalChar(token.accidental, p0)).append('b')
        }
        val maxPitch = pitches.max()
        val minPitch = pitches.min()

        when (token.romanian) {
            RomanianCue.TENETE -> prefix.append(pua(0xECA, min(maxPitch + 1, 10)))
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
            NeumeKind.VIRGA -> virgaGlyph(p0)
            NeumeKind.RHOMBUS -> ledgerForPos(p0) + RHOMBUS_MAP[p0]
            NeumeKind.QUILISMA -> {
                // 0xEA90..0xEA9A are zero-width (w=0, x=-2..88) and MUST sit on a full 'v' (w=84) spacer
                if (token.pitches.size >= 2) {
                    val lowRaw = min(p0, p1)
                    val highRaw = max(p0, p1)
                    val qPos = min(lowRaw, 10)
                    val upper = if (highRaw > qPos) highRaw else min(11, qPos + 1)
                    pua(0xEA9, qPos) + "v" + verticalConnector(qPos, upper) +
                        ledgerForPos(upper) + PUNCTUM_MAP[upper]
                } else {
                    val qPos = min(p0, 10)
                    pua(0xEA9, qPos) + "v"
                }
            }
            NeumeKind.ORISCUS -> {
                if (p0 <= 10) pua(0xEB8, p0) else LEDGER_ABOVE + PUNCTUM_MAP[11]
            }
            NeumeKind.APOSTROPHA -> apostrophaGlyph(p0)
            NeumeKind.RECITING -> {
                if (p0 <= 10) pua(0xEAB, p0) else LEDGER_ABOVE + PUNCTUM_MAP[11]
            }
            NeumeKind.PODATUS -> {
                val (low, high) = normalizeAscendingPair(p0, p1)
                // Emit 0xEC9x vertical bars for ALL intervals >= 2 steps (3rd through 11th)
                val stem = verticalConnector(low, high)
                ledgerForPos(high) + BOTTOM_MAP[low] + TOP_MAP[high] + stem
            }
            NeumeKind.CLIVIS -> {
                val (high, low) = normalizeDescendingPair(p0, p1)
                val stem = verticalConnector(low, high)
                ledgerForPos(high) + CLIVIS_LEFT_MAP[high] + stem + PUNCTUM_MAP[low]
            }
            NeumeKind.EPIPHONUS -> {
                val (low, high) = normalizeAscendingPair(p0, p1)
                // 0xEB5x stops at +1 step above low; verticalConnector bridges any interval >= 2 steps seamlessly
                val stem = verticalConnector(low, high)
                ledgerForPos(high) + pua(0xEB5, low) + pua(0xEB4, high) + stem
            }
            NeumeKind.CEPHALICUS -> {
                val (high, low) = normalizeDescendingPair(p0, p1)
                // 0xEB6x (w=0) and 0xEB7x (w=0) sit on x=0..88; after 'v' (w=84), verticalConnector (0xEC9x)
                // aligns exactly on x=79..88 for every intermediate step strictly between low and high
                ledgerForPos(high) + pua(0xEB6, high) + pua(0xEB7, low) + "v" + verticalConnector(low, high)
            }
            NeumeKind.BISTROPHA -> {
                val a = apostrophaGlyph(p0)
                a + "b" + a
            }
            NeumeKind.TRISTROPHA -> {
                val a = apostrophaGlyph(p0)
                a + "b" + a + "b" + a
            }
            NeumeKind.BIVIRGA -> {
                val v = virgaGlyph(p0)
                v + "z" + v
            }
            NeumeKind.TORCULUS -> {
                val start = min(p0, 10)
                val peak = max(p1, start + 1).coerceIn(1, 11)
                val end = min(p2, peak - 1).coerceIn(0, 10)
                val ascStem = verticalConnector(start, peak)
                val descStem = verticalConnector(end, peak)
                PUNCTUM_MAP[start] + ascStem +
                    ledgerForPos(peak) + CLIVIS_LEFT_MAP[peak] + descStem +
                    PUNCTUM_MAP[end]
            }
            NeumeKind.PORRECTUS -> {
                val start = p0.coerceIn(1, 11)
                val dip = min(p1, start - 1).coerceIn(0, start - 1)
                val end = max(p2, dip + 1).coerceIn(dip + 1, 11)
                val drop = start - dip
                val rise = end - dip

                if (drop in 1..3 && start <= 10) {
                    // Native Saint Meinrad oblique Porrectus swash for drops of 1..3 steps (2nd, 3rd, 4th)
                    val isStraight = token.porrectusStyle == PorrectusStyle.STRAIGHT || rise >= 2
                    val block = when (drop) {
                        1 -> if (isStraight) 0xEAE else 0xEAD
                        2 -> if (isStraight) 0xEB0 else 0xEAF
                        else -> if (isStraight) 0xEB2 else 0xEB1
                    }
                    val leftBar = pua(0xEC7, start)
                    val finalTop = if (rise >= 2) {
                        pua(0xEB3, end.coerceIn(1, 11))
                    } else {
                        TOP_MAP[end]
                    }
                    // Bridge any rise >= 2 steps with exact 0xEC9x vertical bars
                    val rightStem = verticalConnector(dip, end)
                    leftBar + pua(block, start) + ledgerForPos(end) + finalTop + rightStem
                } else {
                    // Wide Porrectus (drop >= 4 steps, e.g. 5th/6th/octave down to final ascending pair, or start == 11):
                    // Engraved using overtyped Clivis-left + vertical descent stem + Podatus bottom/top + rise stem
                    ledgerForPos(start) + CLIVIS_LEFT_MAP[start] +
                        verticalConnector(dip, start) +
                        BOTTOM_MAP[dip] +
                        ledgerForPos(end) + TOP_MAP[end] +
                        verticalConnector(dip, end)
                }
            }
            NeumeKind.CLIMACUS -> {
                val start = p0
                val second = if (p1 < start) p1 else max(0, start - 1)
                val third = if (p2 < second) p2 else max(0, second - 1)
                val sb = StringBuilder()
                    .append(virgaGlyph(start))
                    .append('z')
                    .append(ledgerForPos(second))
                    .append(RHOMBUS_MAP[second])
                    .append('b')
                    .append(ledgerForPos(third))
                    .append(RHOMBUS_MAP[third])
                for (extraIdx in 3 until pitches.size) {
                    val extra = pitches[extraIdx]
                    sb.append('b').append(ledgerForPos(extra)).append(RHOMBUS_MAP[extra])
                }
                sb.toString()
            }
            NeumeKind.SCANDICUS -> {
                val n1 = min(p0, 9)
                val n2 = max(n1 + 1, p1).coerceIn(1, 10)
                val n3 = max(n2 + 1, p2).coerceIn(2, 11)
                val stem = verticalConnector(n2, n3)
                PUNCTUM_MAP[n1] + "b" + ledgerForPos(n3) +
                    BOTTOM_MAP[n2] + TOP_MAP[n3] + stem
            }
            else -> ledgerForPos(p0) + PUNCTUM_MAP[p0]
        }

        val suffix = StringBuilder()
        if (token.mora == true) {
            val lastPitch = pitches.last()
            suffix.append(dotChar(lastPitch))
            if (token.moraCount == 2 && pitches.size >= 2) {
                suffix.append(dotChar(pitches[pitches.size - 2]))
            }
            if (!includeTrailingSpace) {
                // Keep a 1-unit staff spacer in core measurement when mora dot sits after the note
                suffix.append('v')
            }
        }

        return prefix.toString() + body + suffix.toString() + trail
    }

    private fun normalizeAscendingPair(p0: Int, p1: Int): Pair<Int, Int> {
        val lo = min(p0, p1)
        val hi = max(p0, p1)
        return if (lo == hi) {
            if (lo < 11) lo to (lo + 1) else 10 to 11
        } else {
            min(lo, 10) to max(min(lo, 10) + 1, min(hi, 11))
        }
    }

    private fun normalizeDescendingPair(p0: Int, p1: Int): Pair<Int, Int> {
        val hi = max(p0, p1)
        val lo = min(p0, p1)
        return if (hi == lo) {
            if (hi > 0) hi to (hi - 1) else 1 to 0
        } else {
            max(hi, 1) to min(max(hi, 1) - 1, max(lo, 0))
        }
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
            val clamped = clampPos(nextLineFirstPitch)
            sb.append('v').append(ledgerForPos(clamped)).append(pua(0xEAA, clamped))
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
        transposeSemitones: Int = 0,
        bFlatKey: Boolean = false
    ): MidiMappedPitch {
        val adjusted = midiNote + transposeSemitones
        val (anchorPos, anchorDiatonic) = getClefAnchorDiatonicIndex(clef)
        val semisFromC4 = adjusted - 60
        val octaveOffset = floor(semisFromC4 / 12.0).toInt()
        val pc = ((semisFromC4 % 12) + 12) % 12

        val (deg, rawAcc) = when (pc) {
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

        // Respect line's B-flat key signature: B-flat needs no explicit accidental, B-natural needs a natural sign
        val acc = when {
            bFlatKey && deg == 6 && rawAcc == AccidentalType.FLAT -> null
            bFlatKey && deg == 6 && rawAcc == null -> AccidentalType.NATURAL
            else -> rawAcc
        }

        val targetDiatonic = octaveOffset * 7 + deg
        val rawPos = anchorPos + (targetDiatonic - anchorDiatonic)
        val pos = clampPos(rawPos)
        val showFlatLabel = (deg == 6) && (rawAcc == AccidentalType.FLAT)
        val info = getStaffPitchLabel(pos, clef, showFlatLabel)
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

    /**
     * Builds canonical, boundary-safe pitches for 1-click engraving across all 12 pitch levels (0..11),
     * guaranteeing distinct noteheads even at the top (pos 11) and bottom (pos 0) ledger extremes.
     */
    fun buildDefaultShapePitches(kind: NeumeKind, anchor: Int): List<Int> {
        val p = clampPos(anchor)
        return when (kind) {
            NeumeKind.PODATUS,
            NeumeKind.EPIPHONUS,
            NeumeKind.QUILISMA -> {
                val lo = min(p, 10)
                listOf(lo, lo + 1)
            }
            NeumeKind.CLIVIS,
            NeumeKind.CEPHALICUS -> {
                val hi = max(p, 1)
                listOf(hi, hi - 1)
            }
            NeumeKind.TORCULUS -> {
                val start = min(p, 10)
                listOf(start, start + 1, start)
            }
            NeumeKind.PORRECTUS -> {
                val start = p.coerceIn(1, 10)
                listOf(start, start - 1, start)
            }
            NeumeKind.CLIMACUS -> {
                val start = max(p, 2)
                listOf(start, start - 1, start - 2)
            }
            NeumeKind.SCANDICUS -> {
                val start = min(p, 9)
                listOf(start, start + 1, start + 2)
            }
            else -> listOf(p)
        }
    }

    /**
     * Adapts an existing token's pitches when the user switches its [NeumeKind] in the inspector.
     */
    fun adaptPitchesForNeume(kind: NeumeKind, existing: List<Int>): List<Int> {
        val anchor = clampPos(existing.firstOrNull() ?: 5)
        val needed = requiredNotesForNeume(kind)
        if (needed == 1) return listOf(anchor)
        if (existing.size >= needed) {
            val slice = existing.take(needed).map(::clampPos)
            return when (kind) {
                NeumeKind.PODATUS, NeumeKind.EPIPHONUS, NeumeKind.QUILISMA -> {
                    val (lo, hi) = normalizeAscendingPair(slice[0], slice[1])
                    listOf(lo, hi)
                }
                NeumeKind.CLIVIS, NeumeKind.CEPHALICUS -> {
                    val (hi, lo) = normalizeDescendingPair(slice[0], slice[1])
                    listOf(hi, lo)
                }
                NeumeKind.TORCULUS -> {
                    val start = min(slice[0], 10)
                    val peak = max(slice[1], start + 1).coerceIn(1, 11)
                    val end = min(slice[2], peak - 1).coerceIn(0, 10)
                    listOf(start, peak, end)
                }
                NeumeKind.PORRECTUS -> {
                    val start = slice[0].coerceIn(1, 11)
                    val dip = min(slice[1], start - 1).coerceIn(0, start - 1)
                    val end = max(slice[2], dip + 1).coerceIn(dip + 1, 11)
                    listOf(start, dip, end)
                }
                NeumeKind.CLIMACUS -> {
                    val start = max(slice[0], 2)
                    val second = min(slice[1], start - 1).coerceAtLeast(1)
                    val third = min(slice[2], second - 1).coerceAtLeast(0)
                    listOf(start, second, third)
                }
                NeumeKind.SCANDICUS -> {
                    val n1 = min(slice[0], 9)
                    val n2 = max(slice[1], n1 + 1).coerceAtMost(10)
                    val n3 = max(slice[2], n2 + 1).coerceAtMost(11)
                    listOf(n1, n2, n3)
                }
                else -> slice
            }
        }
        return buildDefaultShapePitches(kind, anchor)
    }

    /**
     * Orients pitches entered either simultaneously as a MIDI chord or sequentially into the exact
     * contour required by [kind], preserving arbitrary multi-step intervals across 0..11.
     */
    fun orientPitchesForNeume(
        kind: NeumeKind,
        rawPitches: List<Int>,
        isSimultaneousChord: Boolean
    ): List<Int> {
        val clamped = rawPitches.map(::clampPos)
        if (!isSimultaneousChord) {
            return adaptPitchesForNeume(kind, clamped)
        }
        val sortedAsc = clamped.sorted()
        val reordered = when (kind) {
            NeumeKind.PODATUS, NeumeKind.EPIPHONUS, NeumeKind.QUILISMA ->
                listOf(sortedAsc.first(), sortedAsc.last())
            NeumeKind.CLIVIS, NeumeKind.CEPHALICUS ->
                listOf(sortedAsc.last(), sortedAsc.first())
            NeumeKind.SCANDICUS -> sortedAsc
            NeumeKind.CLIMACUS -> sortedAsc.reversed()
            NeumeKind.PORRECTUS -> if (sortedAsc.size >= 3) {
                // High start -> drop to lowest -> step up to middle pitch
                listOf(sortedAsc[2], sortedAsc[0], sortedAsc[1])
            } else {
                clamped
            }
            NeumeKind.TORCULUS -> if (sortedAsc.size >= 3) {
                // Middle start -> peak at highest -> drop to lowest
                listOf(sortedAsc[1], sortedAsc[2], sortedAsc[0])
            } else {
                clamped
            }
            else -> clamped
        }
        return adaptPitchesForNeume(kind, reordered)
    }

    fun createTokenId(): String = "tok_${UUID.randomUUID().toString().take(8)}"

    fun createLineId(): String = "line_${UUID.randomUUID().toString().take(8)}"

    fun createChantId(): String = "chant_${UUID.randomUUID().toString().take(8)}"

    fun createSnippetId(): String = "snip_${UUID.randomUUID().toString().take(8)}"
}
