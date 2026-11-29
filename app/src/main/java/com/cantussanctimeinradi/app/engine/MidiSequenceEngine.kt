package com.cantussanctimeinradi.app.engine

import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.NeumeKind
import kotlin.math.abs

data class TimedMidiNote(
    val midi: Int,
    val timestampMs: Long
)

data class MidiSequenceConfig(
    val neumeWindowMs: Long = 360L,
    val breathPauseMs: Long = 1150L,
    val phrasePauseMs: Long = 2200L
)

data class TokenRhythmicGuide(
    val tokenId: String,
    val pulses: Int,
    val hasIctus: Boolean,
    val groupSize: Int?,
    val groupLabel: String,
    val pitchSummary: String,
    val intervalFromPrev: String
)

data class SyllableTarget(
    val lineIdx: Int,
    val tokenId: String,
    val tokenIndex: Int,
    val syllable: String
)

data class AutoSyncSplitResult(
    val committed: List<String>,
    val draft: String
)

object MidiSequenceEngine {

    val DEFAULT_MIDI_CONFIG = MidiSequenceConfig()

    fun classifyMidiClusterToToken(
        notes: List<TimedMidiNote>,
        clef: ClefType,
        transposeSemitones: Int = 0,
        bFlatKey: Boolean = false
    ): ChantToken? {
        if (notes.isEmpty()) return null
        val mapped = notes.map {
            MeinradEngine.midiToStaffPos(it.midi, clef, transposeSemitones, bFlatKey)
        }
        return classifyStaffPositionsToToken(
            positions = mapped.map { it.pos },
            firstAccidental = mapped.first().accidental
        )
    }

    fun classifyStaffPositionsToToken(
        positions: List<Int>,
        firstAccidental: com.cantussanctimeinradi.app.model.AccidentalType? = null
    ): ChantToken? {
        if (positions.isEmpty()) return null
        val pitches = positions.map(MeinradEngine::clampPos)

        val kind = when (pitches.size) {
            1 -> NeumeKind.PUNCTUM
            2 -> {
                val (p0, p1) = pitches
                when {
                    p1 > p0 -> NeumeKind.PODATUS
                    p1 < p0 -> NeumeKind.CLIVIS
                    else -> NeumeKind.BISTROPHA
                }
            }
            3 -> {
                val (p0, p1, p2) = pitches
                when {
                    p0 == p1 && p1 == p2 -> NeumeKind.TRISTROPHA
                    p1 > p0 && p2 < p1 -> NeumeKind.TORCULUS
                    p1 < p0 && p2 > p1 -> NeumeKind.PORRECTUS
                    p0 < p1 && p1 < p2 -> NeumeKind.SCANDICUS
                    p0 > p1 && p1 > p2 -> NeumeKind.CLIMACUS
                    else -> if (p1 >= p0) NeumeKind.TORCULUS else NeumeKind.PORRECTUS
                }
            }
            else -> {
                val p0 = pitches[0]
                val p1 = pitches[1]
                val p2 = pitches[2]
                val p3 = pitches[3]
                when {
                    p0 > p1 && p1 >= p2 && p2 >= p3 -> NeumeKind.CLIMACUS
                    p0 < p1 && p1 < p2 -> NeumeKind.SCANDICUS
                    else -> NeumeKind.TORCULUS
                }
            }
        }

        val finalPitches = if (kind == NeumeKind.BISTROPHA || kind == NeumeKind.TRISTROPHA) {
            listOf(pitches.first())
        } else {
            pitches.take(4)
        }

        return ChantToken(
            id = MeinradEngine.createTokenId(),
            kind = kind,
            pitches = finalPitches,
            syllable = "",
            accidental = firstAccidental,
            trailingSpace = 1.0
        )
    }

    fun detectBreathDivisionForGap(
        gapMs: Long,
        config: MidiSequenceConfig = DEFAULT_MIDI_CONFIG
    ): DivisionType? = when {
        gapMs >= config.phrasePauseMs -> DivisionType.MINIMA
        gapMs >= config.breathPauseMs -> DivisionType.VIRGULA
        else -> null
    }

    fun parseSyllableUnderlay(text: String): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val syllables = mutableListOf<String>()
        for (word in words) {
            if (!word.contains('-') || word == "-") {
                syllables.add(word)
                continue
            }
            val parts = word.split('-').filter { it.isNotEmpty() }
            parts.forEachIndexed { idx, part ->
                syllables.add(if (idx < parts.lastIndex) "$part-" else part)
            }
        }
        return syllables
    }

    private fun semitoneIntervalName(semis: Int): String {
        if (semis == 0) return "Unison"
        val dir = if (semis > 0) "+" else "−"
        val a = abs(semis)
        val name = when (a) {
            1 -> "m2"
            2 -> "M2"
            3 -> "m3"
            4 -> "M3"
            5 -> "P4"
            6 -> "TT"
            7 -> "P5"
            8 -> "m6"
            9 -> "M6"
            10 -> "m7"
            11 -> "M7"
            12 -> "P8"
            else -> "${a}st"
        }
        return "$dir$name"
    }

    fun computeRhythmicGuides(line: ChantLine): Map<String, TokenRhythmicGuide> {
        val guides = mutableMapOf<String, TokenRhythmicGuide>()
        var pulseCounter = 0
        var lastMidi: Int? = null

        for (token in line.tokens) {
            if (token.kind == NeumeKind.DIVISION) {
                pulseCounter = 0
                guides[token.id] = TokenRhythmicGuide(
                    tokenId = token.id,
                    pulses = 0,
                    hasIctus = false,
                    groupSize = null,
                    groupLabel = when (token.division) {
                        DivisionType.FINALIS -> "End"
                        DivisionType.MAIOR -> "Full"
                        DivisionType.MINOR -> "Half"
                        else -> "Breath"
                    },
                    pitchSummary = "—",
                    intervalFromPrev = "Phrase break"
                )
                continue
            }

            if (token.pitches.isEmpty()) {
                guides[token.id] = TokenRhythmicGuide(
                    tokenId = token.id,
                    pulses = 0,
                    hasIctus = false,
                    groupSize = null,
                    groupLabel = "",
                    pitchSummary = "—",
                    intervalFromPrev = ""
                )
                continue
            }

            val noteCount = when (token.kind) {
                NeumeKind.BISTROPHA, NeumeKind.BIVIRGA -> 2
                NeumeKind.TRISTROPHA -> 3
                else -> token.pitches.size
            }

            val basePulses = noteCount + if (token.mora == true) 1 else 0
            val explicitIctus = token.ictus == true
            val autoIctus = explicitIctus ||
                pulseCounter == 0 ||
                token.mora == true ||
                noteCount >= 2 ||
                pulseCounter % 2 == 0

            val groupSize = if (noteCount == 3 || (noteCount == 2 && token.mora == true)) 3 else 2

            val firstPos = token.pitches.first()
            val firstMidi = MeinradEngine.staffPosToMidi(firstPos, line.clef, line.bFlatKey, token.accidental)
            val lastPos = token.pitches.last()
            val endMidi = MeinradEngine.staffPosToMidi(lastPos, line.clef, line.bFlatKey)

            val pitchNames = token.pitches.map { p ->
                MeinradEngine.getStaffPitchLabel(p, line.clef, line.bFlatKey).pitchName
            }
            val intervalFromPrev = if (lastMidi == null) {
                "Opening"
            } else {
                semitoneIntervalName(firstMidi - lastMidi)
            }

            val pulseLabel = when {
                token.mora == true -> "${basePulses}♩·"
                token.episema == true -> "${basePulses}♩—"
                else -> "${basePulses}♩"
            }

            guides[token.id] = TokenRhythmicGuide(
                tokenId = token.id,
                pulses = basePulses,
                hasIctus = autoIctus,
                groupSize = groupSize,
                groupLabel = pulseLabel,
                pitchSummary = pitchNames.joinToString("→"),
                intervalFromPrev = intervalFromPrev
            )

            pulseCounter += basePulses
            lastMidi = endMidi
        }

        return guides
    }

    fun tokenAcceptsSyllable(token: ChantToken): Boolean {
        return token.kind != NeumeKind.DIVISION &&
            token.kind != NeumeKind.SPACER &&
            token.kind != NeumeKind.LITURGICAL
    }

    private fun listSyllableTargets(lines: List<ChantLine>): List<SyllableTarget> {
        val targets = mutableListOf<SyllableTarget>()
        lines.forEachIndexed { lineIdx, line ->
            line.tokens.forEachIndexed { tokenIndex, tok ->
                if (tokenAcceptsSyllable(tok)) {
                    targets.add(SyllableTarget(lineIdx, tok.id, tokenIndex, tok.syllable))
                }
            }
        }
        return targets
    }

    fun findFirstAvailableSyllableTarget(
        lines: List<ChantLine>,
        preferredLineIdx: Int
    ): SyllableTarget? {
        val all = listSyllableTargets(lines)
        if (all.isEmpty()) return null
        return all.firstOrNull { it.lineIdx == preferredLineIdx && it.syllable.isBlank() }
            ?: all.firstOrNull { it.lineIdx > preferredLineIdx && it.syllable.isBlank() }
            ?: all.firstOrNull { it.syllable.isBlank() }
            ?: all.firstOrNull { it.lineIdx == preferredLineIdx }
            ?: all.first()
    }

    fun findAdjacentSyllableTarget(
        lines: List<ChantLine>,
        currentLineIdx: Int,
        currentTokenId: String?,
        direction: Int = 1,
        emptyOnly: Boolean = false
    ): SyllableTarget? {
        val all = listSyllableTargets(lines)
        if (all.isEmpty()) return null

        val currIdx = if (currentTokenId != null) {
            all.indexOfFirst { it.lineIdx == currentLineIdx && it.tokenId == currentTokenId }
        } else {
            -1
        }

        if (currIdx == -1) {
            return if (direction >= 0) {
                findFirstAvailableSyllableTarget(lines, currentLineIdx)
            } else {
                all.last()
            }
        }

        var i = currIdx + direction
        while (i in all.indices) {
            if (!emptyOnly || all[i].syllable.isBlank()) {
                return all[i]
            }
            i += direction
        }
        return null
    }

    fun splitAutoSyncInput(rawValue: String): AutoSyncSplitResult {
        val committed = mutableListOf<String>()
        val buffer = StringBuilder()

        for (ch in rawValue) {
            when (ch) {
                ' ', '\t', '\n' -> {
                    val trimmed = buffer.toString().trim()
                    if (trimmed.isNotEmpty()) committed.add(trimmed)
                    buffer.clear()
                }
                '-' -> {
                    val trimmed = buffer.toString().trim()
                    if (trimmed.isNotEmpty()) committed.add("$trimmed-")
                    buffer.clear()
                }
                else -> buffer.append(ch)
            }
        }
        return AutoSyncSplitResult(committed, buffer.toString())
    }
}
