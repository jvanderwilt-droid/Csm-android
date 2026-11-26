package com.cantussanctimeinradi.app.data

import android.content.Context
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.SavedSnippet
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.time.Instant

class ChantRepository(context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val archiveFile = File(context.filesDir, "cantus_meinrad_archive_v1.json")
    private val snippetsFile = File(context.filesDir, "cantus_meinrad_snippets_v1.json")

    fun loadArchive(): List<ChantPiece> {
        return runCatching {
            if (!archiveFile.exists()) {
                saveArchive(SeedChants.INITIAL_PIECES)
                return SeedChants.INITIAL_PIECES
            }
            val parsed = json.decodeFromString<List<ChantPiece>>(archiveFile.readText())
            parsed.ifEmpty { SeedChants.INITIAL_PIECES }
        }.getOrElse {
            SeedChants.INITIAL_PIECES
        }
    }

    fun saveArchive(pieces: List<ChantPiece>) {
        runCatching {
            archiveFile.writeText(json.encodeToString(pieces))
        }
    }

    fun loadSnippets(): List<SavedSnippet> {
        return runCatching {
            if (!snippetsFile.exists()) return emptyList()
            json.decodeFromString<List<SavedSnippet>>(snippetsFile.readText())
        }.getOrElse {
            emptyList()
        }
    }

    fun saveSnippets(snippets: List<SavedSnippet>) {
        runCatching {
            snippetsFile.writeText(json.encodeToString(snippets))
        }
    }

    fun createBlankChant(): ChantPiece {
        val now = Instant.now().toString()
        return ChantPiece(
            id = MeinradEngine.createChantId(),
            title = "Untitled Chant",
            liturgicalType = "Antiphon",
            mode = "VIII",
            sourceRef = "",
            rubricNote = "",
            dropCap = true,
            createdAt = now,
            updatedAt = now,
            lines = listOf(
                ChantLine(
                    id = MeinradEngine.createLineId(),
                    clef = ClefType.C4,
                    bFlatKey = false,
                    showCustos = false,
                    tokens = listOf(
                        ChantToken(
                            id = MeinradEngine.createTokenId(),
                            kind = NeumeKind.PUNCTUM,
                            pitches = listOf(5),
                            syllable = "",
                            trailingSpace = 1.0
                        )
                    )
                )
            )
        )
    }

    fun duplicateChant(source: ChantPiece): ChantPiece {
        val now = Instant.now().toString()
        return source.copy(
            id = MeinradEngine.createChantId(),
            title = "${source.title} (Copy)",
            createdAt = now,
            updatedAt = now,
            lines = source.lines.map { line ->
                line.copy(
                    id = MeinradEngine.createLineId(),
                    tokens = line.tokens.map { tok -> tok.copy(id = MeinradEngine.createTokenId()) }
                )
            }
        )
    }

    fun importJson(rawText: String): List<ChantPiece> {
        val elem = json.parseToJsonElement(rawText)
        val rawList: List<ChantPiece> = when (elem) {
            is JsonArray -> json.decodeFromString(rawText)
            is JsonObject -> listOf(json.decodeFromString(rawText))
            else -> emptyList()
        }
        val now = Instant.now().toString()
        return rawList.filter { it.lines.isNotEmpty() }.map { piece ->
            piece.copy(
                id = MeinradEngine.createChantId(),
                updatedAt = now,
                createdAt = piece.createdAt.ifBlank { now }
            )
        }
    }
}
