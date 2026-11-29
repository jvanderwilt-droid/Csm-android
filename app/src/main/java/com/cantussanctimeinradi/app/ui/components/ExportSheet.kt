package com.cantussanctimeinradi.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.engine.ChantExporter
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
import com.cantussanctimeinradi.app.ui.theme.ForestSuccess
import com.cantussanctimeinradi.app.ui.theme.Hairline
import com.cantussanctimeinradi.app.ui.theme.HairlineStrong
import com.cantussanctimeinradi.app.ui.theme.InkMuted
import com.cantussanctimeinradi.app.ui.theme.InkPrimary
import com.cantussanctimeinradi.app.ui.theme.InkSecondary
import com.cantussanctimeinradi.app.ui.theme.PaperCanvas
import com.cantussanctimeinradi.app.ui.theme.PaperFolio
import com.cantussanctimeinradi.app.ui.theme.Rubric
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExportDialog(
    piece: ChantPiece,
    allPieces: List<ChantPiece>,
    isDriveConnected: Boolean = false,
    driveBusy: Boolean = false,
    onSaveChantToDrive: () -> Unit = {},
    onUploadDocxToDrive: (Boolean) -> Unit = {},
    onOpenDriveManager: () -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val baseName = remember(piece.title) { ChantExporter.slugify(piece.title) }

    fun runExport(
        action: suspend () -> String
    ) {
        if (busy) return
        busy = true
        scope.launch {
            statusMsg = runCatching { withContext(Dispatchers.Default) { action() } }
                .getOrElse { it.message ?: "Export failed." }
            busy = false
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = PaperCanvas,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, HairlineStrong),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .testTag("export_dialog")
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PaperFolio)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Publication & Cross-Platform Output",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted
                        )
                        Text(
                            text = "Export “${piece.title.ifBlank { "Untitled Chant" }}”",
                            fontFamily = CormorantFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 24.sp,
                            color = InkPrimary
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close))
                    }
                }

                HorizontalDivider(color = Hairline)

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExportFormatCard(
                        title = if (isDriveConnected) {
                            "Save to Google Drive (Connected)"
                        } else {
                            "Save to Google Drive"
                        },
                        subtitle = "Upload this chant (.chant.json) directly to your 'Cantus Sancti Meinradi' Google Drive folder for cloud backup and cross-device loading.",
                        icon = if (isDriveConnected) Icons.Outlined.CloudDone else Icons.Outlined.CloudUpload,
                        accent = true,
                        enabled = !busy && !driveBusy,
                        onClick = onSaveChantToDrive
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onUploadDocxToDrive(false) },
                            enabled = !busy && !driveBusy,
                            border = BorderStroke(1.dp, HairlineStrong),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp), tint = Rubric)
                            Spacer(Modifier.width(4.dp))
                            Text("Drive .docx", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onOpenDriveManager,
                            enabled = !busy && !driveBusy,
                            border = BorderStroke(1.dp, HairlineStrong),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Browse Drive", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 2.dp))

                    ExportFormatCard(
                        title = "Word .docx (Meinrad Font)",
                        subtitle = "Editable Word document with native Meinrad runs and lyric underlay paragraphs for Word & LibreOffice.",
                        icon = Icons.Outlined.Description,
                        accent = true,
                        enabled = !busy,
                        onClick = {
                            runExport {
                                val bytes = ChantExporter.buildMeinradDocx(piece, includeLyrics = true)
                                ChantExporter.shareExportFile(
                                    context,
                                    "$baseName-meinrad.docx",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    bytes,
                                    "Share Editable Meinrad Word Document"
                                )
                                "Generated editable Word (.docx) configured for the Meinrad font."
                            }
                        }
                    )

                    ExportFormatCard(
                        title = "Universal .docx (Android Safe)",
                        subtitle = "Embeds a crisp 300-DPI engraved chant plate inside the Word file so it displays anywhere without Meinrad.ttf.",
                        icon = Icons.Outlined.Download,
                        accent = true,
                        enabled = !busy,
                        onClick = {
                            runExport {
                                val plate = ChantExporter.renderPieceToPng(context, piece, 2.5f)
                                val bytes = ChantExporter.buildMeinradDocx(
                                    piece = piece,
                                    includeLyrics = true,
                                    embedPngPlate = plate.pngBytes,
                                    plateWidthPx = plate.width,
                                    plateHeightPx = plate.height
                                )
                                ChantExporter.shareExportFile(
                                    context,
                                    "$baseName-universal.docx",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    bytes,
                                    "Share Universal Word Document"
                                )
                                "Generated Universal Word (.docx) with embedded ${plate.width}×${plate.height} plate."
                            }
                        }
                    )

                    ExportFormatCard(
                        title = "High-Res PNG Plate (300 DPI)",
                        subtitle = "Publication-ready raster figure rendered directly with Saint Meinrad font for leaflets, journals, and sharing.",
                        icon = Icons.Outlined.Image,
                        accent = false,
                        enabled = !busy,
                        onClick = {
                            runExport {
                                val plate = ChantExporter.renderPieceToPng(context, piece, 2.5f)
                                ChantExporter.shareExportFile(
                                    context,
                                    "$baseName-300dpi.png",
                                    "image/png",
                                    plate.pngBytes,
                                    "Share Engraved Chant PNG Plate"
                                )
                                "Rendered high-resolution PNG plate (${plate.width}×${plate.height} px)."
                            }
                        }
                    )

                    ExportFormatCard(
                        title = "Vector SVG Figure",
                        subtitle = "Scalable XML vector plate for InDesign, Affinity Publisher, and academic LaTeX workflows.",
                        icon = Icons.Outlined.Code,
                        accent = false,
                        enabled = !busy,
                        onClick = {
                            runExport {
                                val svg = ChantExporter.buildPieceSvg(piece)
                                ChantExporter.shareExportFile(
                                    context,
                                    "$baseName.svg",
                                    "image/svg+xml",
                                    svg.toByteArray(Charsets.UTF_8),
                                    "Share Vector SVG Chant"
                                )
                                "Generated scalable SVG figure."
                            }
                        }
                    )

                    HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val txt = MeinradEngine.encodePieceToPlainText(piece, includeLyrics = true)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Meinrad Chant", txt))
                                statusMsg = "Copied Meinrad Unicode chant text to clipboard."
                            },
                            border = BorderStroke(1.dp, HairlineStrong),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkPrimary)
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Text", color = InkPrimary)
                        }

                        OutlinedButton(
                            onClick = {
                                runExport {
                                    val bytes = ChantExporter.exportSingleJson(piece)
                                    ChantExporter.shareExportFile(
                                        context,
                                        "$baseName.chant.json",
                                        "application/json",
                                        bytes,
                                        "Share Chant JSON"
                                    )
                                    "Exported single chant JSON backup."
                                }
                            },
                            border = BorderStroke(1.dp, HairlineStrong),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.DataObject, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkPrimary)
                            Spacer(Modifier.width(4.dp))
                            Text("Chant .json", color = InkPrimary)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            runExport {
                                val bytes = ChantExporter.exportArchiveJson(allPieces)
                                ChantExporter.shareExportFile(
                                    context,
                                    "cantus-sancti-meinradi-archive-${allPieces.size}.json",
                                    "application/json",
                                    bytes,
                                    "Share Full Chant Archive JSON"
                                )
                                "Exported full archive backup (${allPieces.size} chants)."
                            }
                        },
                        border = BorderStroke(1.dp, HairlineStrong),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.DataObject, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("Export Full Archive Backup (${allPieces.size} Chants)", color = InkPrimary)
                    }

                    if (statusMsg != null) {
                        Text(
                            text = statusMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = ForestSuccess
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportFormatCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = PaperFolio,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, HairlineStrong),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accent) Rubric else InkSecondary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                Spacer(Modifier.height(2.dp))
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
        }
    }
}
