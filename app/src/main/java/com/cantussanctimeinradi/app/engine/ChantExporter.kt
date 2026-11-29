package com.cantussanctimeinradi.app.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.NeumeKind
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Native Android publication exporter supporting:
 * - High-Resolution 300-DPI PNG plates rendered with the bundled Saint Meinrad TTF
 * - Editable Word .docx configured for Saint Meinrad font
 * - Universal Android-Safe .docx embedding the 300-DPI PNG plate
 * - Vector SVG figures
 * - Single Chant and Full Archive JSON backups
 */
object ChantExporter {

    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun slugify(title: String): String {
        return (title.ifBlank { "gregorian-chant" })
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "gregorian-chant" }
    }

    data class RenderedPlate(
        val pngBytes: ByteArray,
        val width: Int,
        val height: Int
    )

    fun renderPieceToPng(context: Context, piece: ChantPiece, scale: Float = 2.5f): RenderedPlate {
        val meinradTypeface = ResourcesCompat.getFont(context, R.font.meinrad) ?: Typeface.SERIF
        val serifTypeface = ResourcesCompat.getFont(context, R.font.cormorant_garamond) ?: Typeface.SERIF
        val sansTypeface = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF

        val musicSize = 72f * scale
        val lyricSize = 20f * scale
        val titleSize = 34f * scale
        val metaSize = 14f * scale
        val rubricSize = 18f * scale
        val padX = 56f * scale
        val padY = 48f * scale

        val musicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = meinradTypeface
            textSize = musicSize
            color = 0xFF1C1917.toInt()
        }
        val lyricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = serifTypeface
            textSize = lyricSize
            color = 0xFF292524.toInt()
        }
        val dropCapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(serifTypeface, Typeface.BOLD)
            textSize = lyricSize * 1.15f
            color = 0xFF9B2226.toInt()
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(serifTypeface, Typeface.BOLD)
            textSize = titleSize
            color = 0xFF1C1917.toInt()
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sansTypeface
            textSize = metaSize
            color = 0xFF78716C.toInt()
        }
        val rubricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(serifTypeface, Typeface.ITALIC)
            textSize = rubricSize
            color = 0xFF9B2226.toInt()
        }
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2DBD0.toInt()
            strokeWidth = 1.5f * scale
        }

        // Measure line widths
        var maxLineW = 760f * scale
        val measuredLines = piece.lines.mapIndexed { lineIdx, line ->
            val clefStr = MeinradEngine.clefPrefixForLine(line)
            var lineW = musicPaint.measureText(clefStr)
            for (tok in line.tokens) {
                val enc = MeinradEngine.encodeTokenToMeinrad(tok)
                val mw = musicPaint.measureText(enc)
                val lw = if (tok.syllable.isNotBlank()) lyricPaint.measureText(tok.syllable) + 12f * scale else 0f
                lineW += max(mw, lw)
            }
            val nextPitch = if (lineIdx < piece.lines.lastIndex) {
                MeinradEngine.getFirstPitchOfLine(piece.lines[lineIdx + 1])
            } else {
                null
            }
            if (line.showCustos && nextPitch != null) {
                lineW += musicPaint.measureText("v" + MeinradEngine.pua(0xEAA, min(nextPitch, 10)))
            }
            maxLineW = max(maxLineW, lineW)
            clefStr to nextPitch
        }

        val width = (maxLineW + padX * 2).roundToInt().coerceIn(800, 4200)
        val headerH = (118f + if (piece.rubricNote.isNotBlank()) 32f else 0f) * scale
        val rowStride = 152f * scale
        val height = (padY * 2 + headerH + max(1, piece.lines.size) * rowStride + 24f * scale)
            .roundToInt()
            .coerceIn(500, 5000)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFFFFFFFF.toInt())

        var y = padY
        val metaText = listOfNotNull(
            piece.liturgicalType.ifBlank { "Chant" },
            piece.mode.takeIf { it.isNotBlank() }?.let { "Mode $it" },
            piece.sourceRef.takeIf { it.isNotBlank() }
        ).joinToString(" · ")

        canvas.drawText(metaText, padX, y + metaSize, metaPaint)
        y += metaSize + 10f * scale

        canvas.drawText(piece.title.ifBlank { "Untitled Chant" }, padX, y + titleSize, titlePaint)
        y += titleSize + 12f * scale

        if (piece.rubricNote.isNotBlank()) {
            canvas.drawText(piece.rubricNote, padX, y + rubricSize, rubricPaint)
            y += rubricSize + 12f * scale
        }

        canvas.drawLine(padX, y, width - padX, y, rulePaint)
        y += 30f * scale

        val staffFillStr = "cccccccccccccccc"

        piece.lines.forEachIndexed { lineIdx, line ->
            val (clefStr, nextPitch) = measuredLines[lineIdx]
            val musicBaseline = y + musicSize * 0.88f
            val lyricBaseline = musicBaseline + 32f * scale
            var x = padX

            canvas.drawText(clefStr, x, musicBaseline, musicPaint)
            x += musicPaint.measureText(clefStr)

            line.tokens.forEachIndexed { tokIdx, tok ->
                val enc = MeinradEngine.encodeTokenToMeinrad(tok)
                val encCore = MeinradEngine.encodeTokenCoreToMeinrad(tok)
                val mw = musicPaint.measureText(enc)
                val coreW = musicPaint.measureText(encCore).coerceIn(1f, mw.coerceAtLeast(1f))
                val syl = tok.syllable.trim()
                val rawLw = if (syl.isNotEmpty()) lyricPaint.measureText(syl) else 0f
                val sidePad = when {
                    syl.isEmpty() -> 0f
                    syl.endsWith("-") -> 4f * scale
                    else -> 12f * scale
                }
                val slotW = max(mw, rawLw + sidePad)

                val neumeX: Float
                val lyricX: Float
                if (slotW > mw && syl.isNotEmpty()) {
                    lyricX = x + (sidePad * 0.35f)
                    val sylCenter = lyricX + rawLw / 2f
                    neumeX = (sylCenter - coreW / 2f).coerceIn(x, x + slotW - mw)
                } else {
                    neumeX = x
                    lyricX = if (syl.isNotEmpty()) {
                        (x + (coreW - rawLw) / 2f).coerceIn(x, (x + slotW - rawLw).coerceAtLeast(x))
                    } else {
                        x
                    }
                }

                val needsStaffFill = tok.kind != NeumeKind.LITURGICAL &&
                    !(tok.kind == NeumeKind.DIVISION && tok.division == DivisionType.FINALIS)
                if (needsStaffFill) {
                    if (neumeX > x + 0.5f) {
                        canvas.save()
                        canvas.clipRect(x, y, neumeX + 1.5f, musicBaseline + 20f * scale)
                        canvas.drawText(staffFillStr, x, musicBaseline, musicPaint)
                        canvas.restore()
                    }
                    if (neumeX + mw < x + slotW - 0.5f) {
                        canvas.save()
                        canvas.clipRect(neumeX + mw - 1.5f, y, x + slotW, musicBaseline + 20f * scale)
                        canvas.drawText(staffFillStr, neumeX + mw - 1.5f, musicBaseline, musicPaint)
                        canvas.restore()
                    }
                }

                canvas.drawText(enc, neumeX, musicBaseline, musicPaint)

                if (syl.isNotEmpty()) {
                    val isDropCap = lineIdx == 0 && tokIdx == 0 && piece.dropCap
                    if (isDropCap) {
                        val first = syl.substring(0, 1)
                        val rest = syl.substring(1)
                        canvas.drawText(first, lyricX, lyricBaseline, dropCapPaint)
                        val firstW = dropCapPaint.measureText(first)
                        if (rest.isNotEmpty()) {
                            canvas.drawText(rest, lyricX + firstW, lyricBaseline, lyricPaint)
                        }
                    } else {
                        canvas.drawText(syl, lyricX, lyricBaseline, lyricPaint)
                    }
                }

                x += slotW
            }

            if (line.showCustos && nextPitch != null) {
                val custos = "v" + MeinradEngine.pua(0xEAA, min(nextPitch, 10))
                canvas.drawText(custos, x, musicBaseline, musicPaint)
            }

            y += rowStride
        }

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return RenderedPlate(out.toByteArray(), width, height)
    }

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun buildPieceSvg(piece: ChantPiece): String {
        val width = 1040
        val lineHeight = 148
        val headerHeight = if (piece.rubricNote.isNotBlank()) 136 else 108
        val height = headerHeight + max(1, piece.lines.size) * lineHeight + 48

        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $width $height" width="$width" height="$height">"""
        ).append('\n')
        sb.append("""  <rect width="100%" height="100%" fill="#FFFFFF" />""").append('\n')

        val meta = listOfNotNull(
            piece.liturgicalType.ifBlank { "Chant" },
            piece.mode.takeIf { it.isNotBlank() }?.let { "Mode $it" },
            piece.sourceRef.takeIf { it.isNotBlank() }
        ).joinToString(" · ")

        sb.append(
            """  <text x="48" y="42" font-family="sans-serif" font-size="13" fill="#78716C">${xmlEscape(meta)}</text>"""
        ).append('\n')
        sb.append(
            """  <text x="48" y="80" font-family="Georgia, serif" font-size="32" font-weight="600" fill="#1C1917">${xmlEscape(piece.title.ifBlank { "Untitled Chant" })}</text>"""
        ).append('\n')
        if (piece.rubricNote.isNotBlank()) {
            sb.append(
                """  <text x="48" y="108" font-family="Georgia, serif" font-style="italic" font-size="16" fill="#9B2226">${xmlEscape(piece.rubricNote)}</text>"""
            ).append('\n')
        }
        sb.append("""  <line x1="48" y1="${headerHeight - 12}" x2="${width - 48}" y2="${headerHeight - 12}" stroke="#E2DBD0" stroke-width="1" />""").append('\n')

        piece.lines.forEachIndexed { idx, line ->
            val nextPitch = if (idx < piece.lines.lastIndex) MeinradEngine.getFirstPitchOfLine(piece.lines[idx + 1]) else null
            val music = MeinradEngine.encodeLineToMeinrad(line, nextPitch)
            val lyrics = line.tokens.map { it.syllable.trim() }.filter { it.isNotEmpty() }.joinToString("   ")
            val yBase = headerHeight + 76 + idx * lineHeight
            sb.append(
                """  <text x="48" y="$yBase" font-family="Meinrad, serif" font-size="68" fill="#1C1917">${xmlEscape(music)}</text>"""
            ).append('\n')
            if (lyrics.isNotEmpty()) {
                sb.append(
                    """  <text x="72" y="${yBase + 34}" font-family="Georgia, serif" font-size="18" fill="#292524">${xmlEscape(lyrics)}</text>"""
                ).append('\n')
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }

    fun buildMeinradDocx(
        piece: ChantPiece,
        includeLyrics: Boolean = true,
        embedPngPlate: ByteArray? = null,
        plateWidthPx: Int = 1200,
        plateHeightPx: Int = 600
    ): ByteArray {
        val bodyXml = StringBuilder()

        val meta = listOfNotNull(
            piece.liturgicalType.ifBlank { "Chant" },
            piece.mode.takeIf { it.isNotBlank() }?.let { "Mode $it" },
            piece.sourceRef.takeIf { it.isNotBlank() }
        ).joinToString(" · ")

        bodyXml.append(
            """<w:p><w:r><w:rPr><w:color w:val="9B2226"/><w:sz w:val="20"/></w:rPr><w:t>${xmlEscape(meta)}</w:t></w:r></w:p>"""
        )
        bodyXml.append(
            """<w:p><w:r><w:rPr><w:rFonts w:ascii="Georgia" w:hAnsi="Georgia"/><w:b/><w:sz w:val="44"/></w:rPr><w:t>${xmlEscape(piece.title.ifBlank { "Untitled Chant" })}</w:t></w:r></w:p>"""
        )
        if (piece.rubricNote.isNotBlank()) {
            bodyXml.append(
                """<w:p><w:r><w:rPr><w:rFonts w:ascii="Georgia" w:hAnsi="Georgia"/><w:i/><w:color w:val="9B2226"/><w:sz w:val="24"/></w:rPr><w:t>${xmlEscape(piece.rubricNote)}</w:t></w:r></w:p>"""
            )
        }

        if (embedPngPlate != null) {
            val maxWidthEmu = 5_760_000L // 6.3 inches
            val aspect = plateHeightPx.toDouble() / max(1, plateWidthPx).toDouble()
            val cx = maxWidthEmu
            val cy = (cx * aspect).roundToLong().coerceAtLeast(1_000_000L)

            bodyXml.append(
                """
                <w:p><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"
                  xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">
                  <wp:extent cx="$cx" cy="$cy"/>
                  <wp:docPr id="1" name="ChantPlate"/>
                  <a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                    <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
                      <pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
                        <pic:nvPicPr><pic:cNvPr id="0" name="plate.png"/><pic:cNvPicPr/></pic:nvPicPr>
                        <pic:blipFill>
                          <a:blip r:embed="rId1" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/>
                          <a:stretch><a:fillRect/></a:stretch>
                        </pic:blipFill>
                        <pic:spPr>
                          <a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm>
                          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
                        </pic:spPr>
                      </pic:pic>
                    </a:graphicData>
                  </a:graphic>
                </wp:inline></w:drawing></w:r></w:p>
                """.trimIndent()
            )
        } else {
            piece.lines.forEachIndexed { idx, line ->
                val nextPitch = if (idx < piece.lines.lastIndex) MeinradEngine.getFirstPitchOfLine(piece.lines[idx + 1]) else null
                val music = MeinradEngine.encodeLineToMeinrad(line, nextPitch)
                bodyXml.append(
                    """<w:p><w:pPr><w:spacing w:before="200" w:after="60"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii="Meinrad" w:hAnsi="Meinrad" w:cs="Meinrad"/><w:sz w:val="80"/></w:rPr><w:t xml:space="preserve">${xmlEscape(music)}</w:t></w:r></w:p>"""
                )
                if (includeLyrics) {
                    val lyrics = line.tokens.map { it.syllable.trim() }.filter { it.isNotEmpty() }.joinToString("   ")
                    if (lyrics.isNotEmpty()) {
                        bodyXml.append(
                            """<w:p><w:pPr><w:spacing w:before="0" w:after="160"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii="Georgia" w:hAnsi="Georgia"/><w:sz w:val="26"/></w:rPr><w:t xml:space="preserve">${xmlEscape(lyrics)}</w:t></w:r></w:p>"""
                        )
                    }
                }
            }
        }

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <w:body>
    $bodyXml
    <w:sectPr><w:pgSz w:w="12240" w:h="15840"/><w:pgMar w:top="1080" w:right="1080" w:bottom="1080" w:left="1080"/></w:sectPr>
  </w:body>
</w:document>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  ${if (embedPngPlate != null) """<Default Extension="png" ContentType="image/png"/>""" else ""}
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRels = if (embedPngPlate != null) {
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/plate.png"/>
</Relationships>"""
        } else {
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>"""
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun put(name: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes.toByteArray(Charsets.UTF_8))
            put("_rels/.rels", rootRels.toByteArray(Charsets.UTF_8))
            put("word/document.xml", documentXml.toByteArray(Charsets.UTF_8))
            put("word/_rels/document.xml.rels", docRels.toByteArray(Charsets.UTF_8))
            if (embedPngPlate != null) {
                put("word/media/plate.png", embedPngPlate)
            }
        }
        return baos.toByteArray()
    }

    fun exportSingleJson(piece: ChantPiece): ByteArray =
        prettyJson.encodeToString(piece).toByteArray(Charsets.UTF_8)

    fun exportArchiveJson(pieces: List<ChantPiece>): ByteArray =
        prettyJson.encodeToString(pieces).toByteArray(Charsets.UTF_8)

    fun shareExportFile(
        context: Context,
        filename: String,
        mimeType: String,
        bytes: ByteArray,
        chooserTitle: String
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, filename)
        file.writeBytes(bytes)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, filename)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
        return file
    }
}
