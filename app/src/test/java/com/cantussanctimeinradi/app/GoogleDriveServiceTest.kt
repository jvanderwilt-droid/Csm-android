package com.cantussanctimeinradi.app

import com.cantussanctimeinradi.app.data.DriveChantPayload
import com.cantussanctimeinradi.app.data.DriveSnippetPayload
import com.cantussanctimeinradi.app.data.GoogleDriveService
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.SavedSnippet
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleDriveServiceTest {

    @Test
    fun driveQueryValueEscapesQuotesAndBackslashes() {
        val raw = "St. Meinrad's \\ 'Cantus' Folder"
        val escaped = GoogleDriveService.escapeDriveQueryValue(raw)
        assertEquals("St. Meinrad\\'s \\\\ \\'Cantus\\' Folder", escaped)
    }

    @Test
    fun validateDriveFileIdAcceptsValidIdsAndBlocksTraversal() {
        assertEquals("1AbC_dEf-9087654321", GoogleDriveService.validateDriveFileId(" 1AbC_dEf-9087654321 "))

        val invalidIds = listOf("", "../etc/passwd", "abc/def", "id?alt=media", "id with space", "abc&fields=*")
        for (bad in invalidIds) {
            val failed = runCatching { GoogleDriveService.validateDriveFileId(bad) }.isFailure
            assertTrue("Expected Drive ID validation failure for '$bad'", failed)
        }
    }

    @Test
    fun sanitizeFileNameStripsPathSeparatorsAndAppendsExtension() {
        assertEquals(
            "Salve Regina.chant.json",
            GoogleDriveService.sanitizeFileName("Salve/Regina", "untitled", ".chant.json")
        )
        assertEquals(
            "Salve Regina.chant.json",
            GoogleDriveService.sanitizeFileName("Salve Regina.chant.json", "untitled", ".chant.json")
        )
        assertEquals(
            "untitled.snippet.json",
            GoogleDriveService.sanitizeFileName("   ", "untitled", ".snippet.json")
        )
    }

    @Test
    fun clampAppPropertyRespectsUtf8ByteLimit() {
        val multiByte = "Á".repeat(80) // 160 bytes in UTF-8
        val clamped = GoogleDriveService.clampAppProperty(multiByte, maxBytes = 96)
        assertTrue(clamped.toByteArray(Charsets.UTF_8).size <= 96)
        assertEquals(48, clamped.length)
    }

    @Test
    fun multipartRelatedBodyEncodesMetadataAndPayloadCleanly() {
        val meta = """{"name":"kyrie.chant.json"}"""
        val payload = """{"kind":"chant"}""".toByteArray(Charsets.UTF_8)
        val (contentType, body) = GoogleDriveService.buildMultipartRelatedBody(
            metadataJson = meta,
            contentMimeType = GoogleDriveService.JSON_MIME_TYPE,
            contentBytes = payload,
            boundary = "test_boundary_123"
        )
        assertEquals("multipart/related; boundary=test_boundary_123", contentType)
        val bodyStr = String(body, Charsets.UTF_8)
        assertTrue(bodyStr.contains("--test_boundary_123\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta"))
        assertTrue(bodyStr.contains("\r\n--test_boundary_123\r\nContent-Type: application/json\r\n\r\n{\"kind\":\"chant\"}\r\n--test_boundary_123--\r\n"))
    }

    @Test
    fun chantEnvelopeAndBarePieceParseRoundTrip() {
        val samplePiece = ChantPiece(
            id = "chant_1",
            title = "Veni Creator Spiritus",
            liturgicalType = "Hymn",
            mode = "VIII",
            lines = listOf(
                ChantLine(
                    id = "line_1",
                    clef = ClefType.C4,
                    bFlatKey = false,
                    tokens = listOf(
                        ChantToken(id = "t1", kind = NeumeKind.PUNCTUM, pitches = listOf(5), syllable = "Ve-"),
                        ChantToken(id = "t2", kind = NeumeKind.PODATUS, pitches = listOf(6, 7), syllable = "ni")
                    )
                )
            )
        )
        val envelopeJson = GoogleDriveService.json.encodeToString(DriveChantPayload(piece = samplePiece))
        val parsedEnvelope = GoogleDriveService.parseChantJson(envelopeJson)
        assertEquals("Veni Creator Spiritus", parsedEnvelope.title)
        assertEquals(2, parsedEnvelope.lines.first().tokens.size)
        assertEquals(listOf(6, 7), parsedEnvelope.lines.first().tokens[1].pitches)

        // Bare ChantPiece JSON compatibility
        val bareJson = GoogleDriveService.json.encodeToString(samplePiece)
        val parsedBare = GoogleDriveService.parseChantJson(bareJson)
        assertEquals("Veni Creator Spiritus", parsedBare.title)
        assertEquals("VIII", parsedBare.mode)
    }

    @Test
    fun snippetEnvelopeParsesAndRegeneratesTokenIds() {
        val snippet = SavedSnippet(
            id = "snip_orig",
            title = "Mode VIII Cadence",
            clef = ClefType.C4,
            bFlatKey = false,
            mode = "VIII",
            notes = "Final cadence",
            tokens = listOf(
                ChantToken(id = "old_1", kind = NeumeKind.CLIVIS, pitches = listOf(7, 6), syllable = "A-"),
                ChantToken(id = "old_2", kind = NeumeKind.PUNCTUM, pitches = listOf(5), syllable = "men.")
            )
        )
        val payloadJson = GoogleDriveService.json.encodeToString(DriveSnippetPayload(snippet = snippet))
        val parsed = GoogleDriveService.parseSnippetJson(payloadJson)

        assertEquals("Mode VIII Cadence", parsed.title)
        assertEquals(ClefType.C4, parsed.clef)
        assertEquals(2, parsed.tokens.size)
        assertNotEquals("old_1", parsed.tokens[0].id)
        assertNotEquals("old_2", parsed.tokens[1].id)
    }
}
