package com.cantussanctimeinradi.app.data

import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.PsalmToneData

data class PsalmTonePreset(
    val id: String,
    val label: String,
    val mode: String,
    val clef: ClefType,
    val bFlatKey: Boolean = false,
    val tenorLabel: String,
    val buildLine: () -> ChantLine
)

data class ParsedPsalmLine(
    val verseNumber: String?,
    val text: String,
    val isBlank: Boolean
)

object PsalmTones {

    private fun makeToneLine(
        clef: ClefType,
        bFlatKey: Boolean,
        intonation: List<Int>,
        tenor1: Int,
        mediant: List<Int>,
        tenor2: Int,
        termination: List<Int>
    ): ChantLine {
        val tokens = mutableListOf<ChantToken>()

        intonation.forEachIndexed { idx, p ->
            tokens.add(
                ChantToken(
                    id = MeinradEngine.createTokenId(),
                    kind = NeumeKind.PUNCTUM,
                    pitches = listOf(p),
                    syllable = if (idx == 0) "Int." else "",
                    trailingSpace = 1.0
                )
            )
        }

        tokens.add(
            ChantToken(
                id = MeinradEngine.createTokenId(),
                kind = NeumeKind.RECITING,
                pitches = listOf(tenor1),
                syllable = "Tenor",
                trailingSpace = 1.5
            )
        )

        mediant.forEachIndexed { idx, p ->
            tokens.add(
                ChantToken(
                    id = MeinradEngine.createTokenId(),
                    kind = NeumeKind.PUNCTUM,
                    pitches = listOf(p),
                    syllable = if (idx == 0) "Med." else "",
                    mora = if (idx == mediant.lastIndex) true else null,
                    trailingSpace = 1.0
                )
            )
        }

        tokens.add(
            ChantToken(
                id = MeinradEngine.createTokenId(),
                kind = NeumeKind.DIVISION,
                division = DivisionType.MINOR,
                syllable = "*",
                trailingSpace = 1.5
            )
        )

        tokens.add(
            ChantToken(
                id = MeinradEngine.createTokenId(),
                kind = NeumeKind.RECITING,
                pitches = listOf(tenor2),
                syllable = "Tenor",
                trailingSpace = 1.5
            )
        )

        termination.forEachIndexed { idx, p ->
            tokens.add(
                ChantToken(
                    id = MeinradEngine.createTokenId(),
                    kind = NeumeKind.PUNCTUM,
                    pitches = listOf(p),
                    syllable = if (idx == 0) "Term." else "",
                    mora = if (idx == termination.lastIndex) true else null,
                    trailingSpace = 1.0
                )
            )
        }

        tokens.add(
            ChantToken(
                id = MeinradEngine.createTokenId(),
                kind = NeumeKind.DIVISION,
                division = DivisionType.FINALIS,
                trailingSpace = 0.0
            )
        )

        return ChantLine(
            id = MeinradEngine.createLineId(),
            clef = clef,
            bFlatKey = bFlatKey,
            showCustos = false,
            tokens = tokens
        )
    }

    val PRESETS: List<PsalmTonePreset> = listOf(
        PsalmTonePreset(
            id = "tone-8g",
            label = "Tone VIII G (Mode VIII)",
            mode = "VIII",
            clef = ClefType.C4,
            tenorLabel = "C4",
            buildLine = { makeToneLine(ClefType.C4, false, listOf(5, 6), 8, listOf(9, 8), 8, listOf(7, 8, 6, 5)) }
        ),
        PsalmTonePreset(
            id = "tone-1g",
            label = "Tone I g (Mode I)",
            mode = "I",
            clef = ClefType.C4,
            bFlatKey = true,
            tenorLabel = "A3",
            buildLine = { makeToneLine(ClefType.C4, true, listOf(4, 5), 6, listOf(7, 6, 5, 6), 6, listOf(5, 4, 5, 6, 5)) }
        ),
        PsalmTonePreset(
            id = "tone-1d",
            label = "Tone I D (Mode I)",
            mode = "I",
            clef = ClefType.C4,
            bFlatKey = true,
            tenorLabel = "A3",
            buildLine = { makeToneLine(ClefType.C4, true, listOf(4, 5), 6, listOf(7, 6, 5, 6), 6, listOf(5, 4, 5, 3, 2)) }
        ),
        PsalmTonePreset(
            id = "tone-2d",
            label = "Tone II D (Mode II)",
            mode = "II",
            clef = ClefType.F3,
            tenorLabel = "F3",
            buildLine = { makeToneLine(ClefType.F3, false, listOf(3, 4), 6, listOf(7, 6), 6, listOf(5, 3, 4)) }
        ),
        PsalmTonePreset(
            id = "tone-4e",
            label = "Tone IV E (Mode IV)",
            mode = "IV",
            clef = ClefType.C4,
            tenorLabel = "A3",
            buildLine = { makeToneLine(ClefType.C4, false, listOf(6, 5), 6, listOf(5, 6, 7, 6), 6, listOf(5, 6, 7, 5, 4, 3)) }
        ),
        PsalmTonePreset(
            id = "tone-5a",
            label = "Tone V a (Mode V)",
            mode = "V",
            clef = ClefType.C3,
            tenorLabel = "C4",
            buildLine = { makeToneLine(ClefType.C3, false, listOf(2, 4), 6, listOf(7, 6), 6, listOf(7, 5, 6, 4)) }
        ),
        PsalmTonePreset(
            id = "tone-6f",
            label = "Tone VI F (Mode VI)",
            mode = "VI",
            clef = ClefType.C4,
            bFlatKey = true,
            tenorLabel = "A3",
            buildLine = { makeToneLine(ClefType.C4, true, listOf(4, 5), 6, listOf(5, 6, 7, 6), 6, listOf(4, 5, 6, 5, 4)) }
        ),
        PsalmTonePreset(
            id = "tone-7a",
            label = "Tone VII a (Mode VII)",
            mode = "VII",
            clef = ClefType.C3,
            tenorLabel = "D4",
            buildLine = { makeToneLine(ClefType.C3, false, listOf(5, 6), 7, listOf(8, 7, 6, 7), 7, listOf(8, 7, 6, 7, 5)) }
        ),
        PsalmTonePreset(
            id = "tone-peregrinus",
            label = "Tonus Peregrinus",
            mode = "Tonus Peregrinus",
            clef = ClefType.C4,
            bFlatKey = true,
            tenorLabel = "A3 → G3",
            buildLine = { makeToneLine(ClefType.C4, true, listOf(6, 7), 6, listOf(5, 7, 6, 5), 5, listOf(2, 4, 5, 4, 2)) }
        )
    )

    const val DEFAULT_PSALM_TEXT =
        "1. Vias tuas, Domine, demonstra mihi: * et semitas tuas edoce me.\n" +
        "2. Dirige me in veritate tua, et doce me: † quia tu es Deus Salvator meus, * et te sustinui tota die.\n" +
        "3. Reminiscere miserationum tuarum, Domine, * et misericordiarum tuarum quæ a sæculo sunt.\n" +
        "4. Gloria Patri, et Filio, * et Spiritui Sancto.\n" +
        "5. Sicut erat in principio, et nunc, et semper, * et in sæcula sæculorum. Amen."

    fun findPresetForMode(mode: String): PsalmTonePreset {
        val normalized = mode.trim().lowercase()
        return PRESETS.firstOrNull { it.mode.lowercase() == normalized } ?: PRESETS.first()
    }

    fun createDefaultPsalmToneForPiece(piece: ChantPiece): PsalmToneData {
        val preset = findPresetForMode(piece.mode)
        return PsalmToneData(
            tonePresetId = preset.id,
            toneLine = preset.buildLine(),
            psalmTitle = if (piece.sourceRef.isNotBlank()) {
                "Psalmody · ${piece.sourceRef}"
            } else {
                "Psalm 24 (25) · Ad te, Domine, levavi"
            },
            psalmText = DEFAULT_PSALM_TEXT,
            repeatAntiphonRubric = true
        )
    }

    private val verseRegex = Regex("^(\\d+[a-z]?\\.?)\\s+(.*)$")

    fun parsePsalmVerses(rawText: String): List<ParsedPsalmLine> {
        return rawText.split(Regex("\\r?\\n")).map { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                ParsedPsalmLine(null, "", true)
            } else {
                val match = verseRegex.find(trimmed)
                if (match != null) {
                    val numRaw = match.groupValues[1]
                    val num = if (numRaw.endsWith(".")) numRaw else "$numRaw."
                    ParsedPsalmLine(num, match.groupValues[2], false)
                } else {
                    ParsedPsalmLine(null, trimmed, false)
                }
            }
        }
    }
}
