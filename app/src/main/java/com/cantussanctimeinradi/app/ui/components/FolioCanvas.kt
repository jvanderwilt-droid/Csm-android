package com.cantussanctimeinradi.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.data.PsalmTones
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.engine.MidiSequenceEngine
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.EditorWorkflowMode
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.PsalmToneData
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
import com.cantussanctimeinradi.app.ui.theme.Hairline
import com.cantussanctimeinradi.app.ui.theme.HairlineStrong
import com.cantussanctimeinradi.app.ui.theme.IbmPlexMonoFontFamily
import com.cantussanctimeinradi.app.ui.theme.InkMuted
import com.cantussanctimeinradi.app.ui.theme.InkPrimary
import com.cantussanctimeinradi.app.ui.theme.InkSecondary
import com.cantussanctimeinradi.app.ui.theme.InkSubtle
import com.cantussanctimeinradi.app.ui.theme.MeinradFontFamily
import com.cantussanctimeinradi.app.ui.theme.PaperCanvas
import com.cantussanctimeinradi.app.ui.theme.PaperFolio
import com.cantussanctimeinradi.app.ui.theme.PaperSurface
import com.cantussanctimeinradi.app.ui.theme.Rubric
import com.cantussanctimeinradi.app.ui.theme.RubricTint

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolioCanvas(
    piece: ChantPiece,
    workflowMode: EditorWorkflowMode,
    activeLineIndex: Int,
    selectedTokenId: String?,
    playingTokenId: String?,
    isPlaying: Boolean,
    showRhythmicGuides: Boolean,
    autoSyncLyrics: Boolean,
    autoSyncEmptyOnly: Boolean,
    zoomScale: Float,
    isAuditioningTone: Boolean,
    onSelectLine: (Int) -> Unit,
    onSelectToken: (Int, String) -> Unit,
    onUpdateLineSettings: (Int, ClefType?, Boolean?, Boolean?) -> Unit,
    onAddLine: () -> Unit,
    onDeleteLine: (Int) -> Unit,
    onPlayLine: (Int) -> Unit,
    onSaveLineSnippet: (Int) -> Unit,
    onApplyBulkLyrics: (Int, String) -> Unit,
    onToggleAutoSyncLyrics: (Boolean) -> Unit,
    onToggleAutoSyncEmptyOnly: (Boolean) -> Unit,
    onAutoSyncType: (List<String>, String?) -> Unit,
    onAutoSyncStep: (Int) -> Unit,
    onAppendRawToLine: (Int, String) -> Unit,
    onUpdatePsalmTone: ((PsalmToneData) -> PsalmToneData) -> Unit,
    onSelectPsalmTonePreset: (String) -> Unit,
    onAuditionPsalmTone: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var pasteInput by remember { mutableStateOf("") }
    var bulkLyrics by remember { mutableStateOf("") }
    var autoSyncDraft by remember { mutableStateOf("") }

    LaunchedEffect(piece.id, activeLineIndex) {
        val line = piece.lines.getOrNull(activeLineIndex)
        bulkLyrics = if (line == null) {
            ""
        } else {
            line.tokens
                .filter { MidiSequenceEngine.tokenAcceptsSyllable(it) }
                .map { it.syllable.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(" ")
                .replace(Regex("-\\s+"), "-")
        }
        autoSyncDraft = ""
    }

    fun copyToClipboard(label: String, text: String, feedback: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        onNotify(feedback)
    }

    val meinradSp = (58f * zoomScale).sp
    val lyricSp = (17f * zoomScale.coerceAtLeast(0.85f)).sp

    Surface(
        color = PaperFolio,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Hairline),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("folio_canvas")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Editorial Liturgical Header
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = piece.liturgicalType.ifBlank { "Chant" },
                    style = MaterialTheme.typography.labelMedium,
                    color = Rubric
                )
                if (piece.mode.isNotBlank()) {
                    Text("· Mode ${piece.mode}", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                }
                if (piece.sourceRef.isNotBlank()) {
                    Text("· ${piece.sourceRef}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                }
            }

            Text(
                text = piece.title.ifBlank { "Untitled Chant" },
                fontFamily = CormorantFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                lineHeight = 34.sp,
                color = InkPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )

            if (piece.rubricNote.isNotBlank()) {
                Text(
                    text = piece.rubricNote,
                    fontFamily = CormorantFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 16.sp,
                    color = Rubric,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            HorizontalDivider(
                color = Hairline,
                modifier = Modifier.padding(vertical = 14.dp)
            )

            if (workflowMode == EditorWorkflowMode.SCORE || workflowMode == EditorWorkflowMode.PSALM_TONE) {
                if (workflowMode == EditorWorkflowMode.PSALM_TONE) {
                    Text(
                        text = "Antiphon${if (piece.mode.isNotBlank()) " · Mode ${piece.mode}" else ""}",
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = Rubric,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    piece.lines.forEachIndexed { lineIdx, line ->
                        ChantStaffLineCard(
                            piece = piece,
                            line = line,
                            lineIdx = lineIdx,
                            isActiveLine = lineIdx == activeLineIndex,
                            selectedTokenId = selectedTokenId,
                            playingTokenId = playingTokenId,
                            isPlaying = isPlaying,
                            showRhythmicGuides = showRhythmicGuides,
                            autoSyncLyrics = autoSyncLyrics,
                            autoSyncEmptyOnly = autoSyncEmptyOnly,
                            autoSyncDraft = autoSyncDraft,
                            bulkLyrics = bulkLyrics,
                            meinradSp = meinradSp,
                            lyricSp = lyricSp,
                            onSelectLine = { onSelectLine(lineIdx) },
                            onSelectToken = { tokId ->
                                onSelectToken(lineIdx, tokId)
                                autoSyncDraft = ""
                            },
                            onUpdateLineSettings = { clef, bFlat, custos ->
                                onUpdateLineSettings(lineIdx, clef, bFlat, custos)
                            },
                            onPlayLine = { onPlayLine(lineIdx) },
                            onSaveSnippet = { onSaveLineSnippet(lineIdx) },
                            onCopyLine = {
                                val nextPitch = if (lineIdx < piece.lines.lastIndex) {
                                    MeinradEngine.getFirstPitchOfLine(piece.lines[lineIdx + 1])
                                } else null
                                copyToClipboard(
                                    "Meinrad Line",
                                    MeinradEngine.encodeLineToMeinrad(line, nextPitch),
                                    "Copied Line ${lineIdx + 1} Meinrad glyphs."
                                )
                            },
                            onDeleteLine = { onDeleteLine(lineIdx) },
                            onToggleAutoSync = {
                                autoSyncDraft = ""
                                onToggleAutoSyncLyrics(it)
                            },
                            onToggleAutoSyncEmptyOnly = onToggleAutoSyncEmptyOnly,
                            onAutoSyncDraftChanged = { raw ->
                                val split = MidiSequenceEngine.splitAutoSyncInput(raw)
                                if (split.committed.isNotEmpty()) {
                                    autoSyncDraft = split.draft
                                    onAutoSyncType(split.committed, split.draft.ifEmpty { null })
                                } else {
                                    autoSyncDraft = split.draft
                                    onAutoSyncType(emptyList(), split.draft)
                                }
                            },
                            onAutoSyncCommitNext = {
                                val trimmed = autoSyncDraft.trim()
                                autoSyncDraft = ""
                                if (trimmed.isNotEmpty()) {
                                    onAutoSyncType(listOf(trimmed), null)
                                } else {
                                    onAutoSyncStep(1)
                                }
                            },
                            onAutoSyncStepBack = {
                                autoSyncDraft = ""
                                onAutoSyncStep(-1)
                            },
                            onBulkLyricsChanged = { bulkLyrics = it },
                            onApplyBulkLyrics = { onApplyBulkLyrics(lineIdx, bulkLyrics) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                OutlinedButton(
                    onClick = onAddLine,
                    border = BorderStroke(1.dp, HairlineStrong),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("add_staff_line_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_add_staff_line), color = InkPrimary)
                }

                if (workflowMode == EditorWorkflowMode.PSALM_TONE) {
                    PsalmToneSection(
                        psalmTone = piece.psalmTone ?: PsalmTones.createDefaultPsalmToneForPiece(piece),
                        antiphonTitle = piece.title,
                        playingTokenId = playingTokenId,
                        isAuditioningTone = isAuditioningTone,
                        zoomScale = zoomScale,
                        onUpdatePsalmTone = onUpdatePsalmTone,
                        onSelectPreset = onSelectPsalmTonePreset,
                        onAuditionTone = onAuditionPsalmTone,
                        onNotify = onNotify
                    )
                }
            } else {
                // Doc Pasteboard Mode
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Word Processor Pasteboard (Saint Meinrad Font)",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Copy pure Meinrad glyph lines to paste into Microsoft Word, LibreOffice, or InDesign with the Meinrad font selected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                copyToClipboard(
                                    "Meinrad Music",
                                    MeinradEngine.encodePieceToPlainText(piece, includeLyrics = false),
                                    "Copied Meinrad music lines to clipboard."
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Rubric),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("copy_meinrad_music_only_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Meinrad Music Only")
                        }

                        OutlinedButton(
                            onClick = {
                                copyToClipboard(
                                    "Meinrad Music & Lyrics",
                                    MeinradEngine.encodePieceToPlainText(piece, includeLyrics = true),
                                    "Copied music and lyrics to clipboard."
                                )
                            },
                            border = BorderStroke(1.dp, HairlineStrong),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Music + Lyrics", color = InkPrimary)
                        }
                    }

                    piece.lines.forEachIndexed { idx, line ->
                        val nextPitch = if (idx < piece.lines.lastIndex) MeinradEngine.getFirstPitchOfLine(piece.lines[idx + 1]) else null
                        val encoded = MeinradEngine.encodeLineToMeinrad(line, nextPitch)
                        val lyrics = line.tokens.map { it.syllable.trim() }.filter { it.isNotEmpty() }.joinToString("  ")

                        Surface(
                            color = PaperCanvas,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Line ${idx + 1} · ${line.clef.label} Clef · ${encoded.length} glyphs",
                                        fontFamily = IbmPlexMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = InkSecondary
                                    )
                                    OutlinedButton(
                                        onClick = { copyToClipboard("Line ${idx + 1}", encoded, "Copied Line ${idx + 1}.") },
                                        border = BorderStroke(1.dp, HairlineStrong)
                                    ) {
                                        Text("Copy Line ${idx + 1}", style = MaterialTheme.typography.labelMedium, color = Rubric)
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(PaperFolio)
                                        .border(1.dp, Hairline, RoundedCornerShape(6.dp))
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = encoded,
                                            fontFamily = MeinradFontFamily,
                                            fontSize = meinradSp,
                                            lineHeight = meinradSp,
                                            color = InkPrimary,
                                            softWrap = false
                                        )
                                        if (lyrics.isNotEmpty()) {
                                            Text(
                                                text = lyrics,
                                                fontFamily = CormorantFontFamily,
                                                fontSize = 16.sp,
                                                color = InkSecondary,
                                                modifier = Modifier.padding(top = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "Raw: $encoded",
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = InkPrimary,
                                    maxLines = 2
                                )
                                Text(
                                    text = "Unicode: ${MeinradEngine.formatCodepoints(encoded).take(120)}",
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = InkMuted,
                                    maxLines = 2
                                )
                            }
                        }
                    }

                    // Raw Meinrad Keystroke Appender
                    Surface(
                        color = PaperSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Append Raw Meinrad Keystrokes to Line ${activeLineIndex + 1}",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = pasteInput,
                                    onValueChange = { pasteInput = it },
                                    placeholder = { Text("e.g. fvgvFTvyg<v]") },
                                    singleLine = true,
                                    textStyle = TextStyle(fontFamily = IbmPlexMonoFontFamily, fontSize = 13.sp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Rubric,
                                        unfocusedBorderColor = HairlineStrong,
                                        focusedContainerColor = PaperFolio,
                                        unfocusedContainerColor = PaperFolio
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        if (pasteInput.isNotBlank()) {
                                            onAppendRawToLine(activeLineIndex, pasteInput)
                                            pasteInput = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text("Append")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChantStaffLineCard(
    piece: ChantPiece,
    line: ChantLine,
    lineIdx: Int,
    isActiveLine: Boolean,
    selectedTokenId: String?,
    playingTokenId: String?,
    isPlaying: Boolean,
    showRhythmicGuides: Boolean,
    autoSyncLyrics: Boolean,
    autoSyncEmptyOnly: Boolean,
    autoSyncDraft: String,
    bulkLyrics: String,
    meinradSp: androidx.compose.ui.unit.TextUnit,
    lyricSp: androidx.compose.ui.unit.TextUnit,
    onSelectLine: () -> Unit,
    onSelectToken: (String) -> Unit,
    onUpdateLineSettings: (ClefType?, Boolean?, Boolean?) -> Unit,
    onPlayLine: () -> Unit,
    onSaveSnippet: () -> Unit,
    onCopyLine: () -> Unit,
    onDeleteLine: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onToggleAutoSyncEmptyOnly: (Boolean) -> Unit,
    onAutoSyncDraftChanged: (String) -> Unit,
    onAutoSyncCommitNext: () -> Unit,
    onAutoSyncStepBack: () -> Unit,
    onBulkLyricsChanged: (String) -> Unit,
    onApplyBulkLyrics: () -> Unit
) {
    var clefMenuOpen by remember { mutableStateOf(false) }

    val nextPitch = if (lineIdx < piece.lines.lastIndex) {
        MeinradEngine.getFirstPitchOfLine(piece.lines[lineIdx + 1])
    } else null

    val guides = remember(line) { MidiSequenceEngine.computeRhythmicGuides(line) }
    val inspectedId = line.tokens.firstOrNull { it.id == playingTokenId }?.id
        ?: if (isActiveLine) line.tokens.firstOrNull { it.id == selectedTokenId }?.id else null
    val inspectedGuide = inspectedId?.let { guides[it] }
    val isLinePlaying = isPlaying && playingTokenId != null && line.tokens.any { it.id == playingTokenId }
    val clefPrefix = remember(line.clef, line.bFlatKey) { MeinradEngine.clefPrefixForLine(line) }

    Surface(
        color = if (isActiveLine) PaperCanvas else PaperFolio,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (isActiveLine) HairlineStrong else Hairline.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectLine() }
            .testTag("chant_line_$lineIdx")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Line Controls Ribbon
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Line ${lineIdx + 1}",
                    fontFamily = IbmPlexMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = InkSecondary
                )

                Box {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, HairlineStrong),
                        color = PaperFolio,
                        modifier = Modifier.clickable { clefMenuOpen = true }
                    ) {
                        Text(
                            text = "Clef ${line.clef.label} ▾",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    DropdownMenu(expanded = clefMenuOpen, onDismissRequest = { clefMenuOpen = false }) {
                        ClefType.entries.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.label) },
                                onClick = {
                                    clefMenuOpen = false
                                    onUpdateLineSettings(c, null, null)
                                }
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onUpdateLineSettings(null, !line.bFlatKey, null) }
                ) {
                    Checkbox(
                        checked = line.bFlatKey,
                        onCheckedChange = { onUpdateLineSettings(null, it, null) },
                        colors = CheckboxDefaults.colors(checkedColor = Rubric),
                        modifier = Modifier.size(28.dp)
                    )
                    Text("B♭", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                }

                if (lineIdx < piece.lines.lastIndex) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onUpdateLineSettings(null, null, !line.showCustos) }
                    ) {
                        Checkbox(
                            checked = line.showCustos,
                            onCheckedChange = { onUpdateLineSettings(null, null, it) },
                            colors = CheckboxDefaults.colors(checkedColor = Rubric),
                            modifier = Modifier.size(28.dp)
                        )
                        Text("Custos", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    }
                }

                if (inspectedGuide != null && inspectedGuide.pitchSummary != "—") {
                    Text(
                        text = "${inspectedGuide.pitchSummary} · ${inspectedGuide.intervalFromPrev} · ${inspectedGuide.groupLabel}",
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 11.sp,
                        color = Rubric
                    )
                }

                Spacer(Modifier.weight(1f, fill = false))

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPlayLine, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (isLinePlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            contentDescription = if (isLinePlaying) stringResource(R.string.action_stop_line) else stringResource(R.string.action_check_line),
                            tint = if (isLinePlaying) Rubric else InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onSaveSnippet, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdd,
                            contentDescription = stringResource(R.string.action_save_snippet),
                            tint = InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onCopyLine, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.action_copy_line),
                            tint = InkSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    if (piece.lines.size > 1) {
                        IconButton(onClick = onDeleteLine, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.cd_delete_line),
                                tint = Rubric,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Scrollable Engraved Gregorian 4-Line Staff + Rhythmic Guides + Lyrics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Clef & Key Signature Column
                Column {
                    if (showRhythmicGuides) {
                        Text(
                            text = "Pulse",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 10.sp,
                            color = InkSubtle,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Text(
                        text = clefPrefix,
                        fontFamily = MeinradFontFamily,
                        fontSize = meinradSp,
                        lineHeight = meinradSp,
                        color = InkPrimary,
                        softWrap = false
                    )
                    Text(
                        text = " ",
                        fontFamily = CormorantFontFamily,
                        fontSize = lyricSp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                // Neume Tokens
                line.tokens.forEachIndexed { tokIdx, token ->
                    val encoded = remember(token) { MeinradEngine.encodeTokenToMeinrad(token) }
                    val isSelected = token.id == selectedTokenId
                    val isAutoSyncTarget = autoSyncLyrics && isSelected && MidiSequenceEngine.tokenAcceptsSyllable(token)
                    val isTokenPlaying = token.id == playingTokenId
                    val syl = token.syllable
                    val isDropCap = lineIdx == 0 && tokIdx == 0 && piece.dropCap && syl.trim().isNotEmpty()
                    val guide = guides[token.id]

                    val cellBg = when {
                        isTokenPlaying -> RubricTint
                        isAutoSyncTarget -> RubricTint
                        isSelected -> Rubric.copy(alpha = 0.08f)
                        else -> androidx.compose.ui.graphics.Color.Transparent
                    }

                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(cellBg)
                            .then(
                                if (isAutoSyncTarget) Modifier.border(1.5.dp, Rubric, RoundedCornerShape(4.dp))
                                else Modifier
                            )
                            .clickable { onSelectToken(token.id) }
                            .padding(bottom = 2.dp)
                    ) {
                        if (showRhythmicGuides) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(bottom = 2.dp, end = 4.dp)
                            ) {
                                if (guide?.hasIctus == true) {
                                    Text(
                                        text = "│",
                                        fontFamily = IbmPlexMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Rubric
                                    )
                                }
                                Text(
                                    text = guide?.groupLabel?.ifEmpty { " " } ?: " ",
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = if (isTokenPlaying) Rubric else InkMuted
                                )
                            }
                        }

                        Text(
                            text = encoded,
                            fontFamily = MeinradFontFamily,
                            fontSize = meinradSp,
                            lineHeight = meinradSp,
                            color = if (isTokenPlaying) Rubric else InkPrimary,
                            softWrap = false
                        )

                        val lyricAnnotated = if (isDropCap) {
                            val trimmed = syl.trim()
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = Rubric, fontWeight = FontWeight.Bold)) {
                                    append(trimmed.first())
                                }
                                append(trimmed.drop(1))
                            }
                        } else {
                            buildAnnotatedString { append(syl.ifEmpty { " " }) }
                        }

                        Text(
                            text = lyricAnnotated,
                            fontFamily = CormorantFontFamily,
                            fontSize = lyricSp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) Rubric else InkPrimary,
                            modifier = Modifier.padding(top = 6.dp, end = 8.dp)
                        )

                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(Rubric)
                            )
                        }
                    }
                }

                // Automatic Custos
                if (line.showCustos && nextPitch != null) {
                    Column {
                        if (showRhythmicGuides) {
                            Text(" ", fontSize = 10.sp, modifier = Modifier.padding(bottom = 2.dp))
                        }
                        Text(
                            text = "v" + MeinradEngine.pua(0xEAA, nextPitch.coerceAtMost(10)),
                            fontFamily = MeinradFontFamily,
                            fontSize = meinradSp,
                            lineHeight = meinradSp,
                            color = InkPrimary,
                            softWrap = false
                        )
                    }
                }

                if (line.tokens.isEmpty()) {
                    Text(
                        text = "Tap a pitch below or play MIDI to engrave neumes",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = InkMuted,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .padding(start = 12.dp)
                    )
                }
            }

            // Lyric Underlay Bar (active line only)
            if (isActiveLine) {
                HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 8.dp))

                val syllableSlots = line.tokens.filter { MidiSequenceEngine.tokenAcceptsSyllable(it) }
                val targetToken = syllableSlots.firstOrNull { it.id == selectedTokenId }
                val targetNum = if (targetToken != null) syllableSlots.indexOf(targetToken) + 1 else 0

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PaperSurface)
                            .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                            .padding(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (autoSyncLyrics) Rubric else PaperSurface)
                                .clickable { onToggleAutoSync(true) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("underlay_autosync_tab")
                        ) {
                            Icon(
                                Icons.Outlined.Bolt,
                                contentDescription = null,
                                tint = if (autoSyncLyrics) PaperFolio else InkSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Auto-Sync",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (autoSyncLyrics) PaperFolio else InkSecondary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (!autoSyncLyrics) PaperFolio else PaperSurface)
                                .clickable { onToggleAutoSync(false) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.TextFields,
                                contentDescription = null,
                                tint = InkPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Bulk Line",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkPrimary
                            )
                        }
                    }

                    if (autoSyncLyrics) {
                        Text(
                            text = if (targetToken != null) {
                                "Neume $targetNum/${syllableSlots.size}"
                            } else {
                                "Add neumes above"
                            },
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onToggleAutoSyncEmptyOnly(!autoSyncEmptyOnly) }
                        ) {
                            Checkbox(
                                checked = autoSyncEmptyOnly,
                                onCheckedChange = onToggleAutoSyncEmptyOnly,
                                colors = CheckboxDefaults.colors(checkedColor = Rubric),
                                modifier = Modifier.size(28.dp)
                            )
                            Text("Empty only", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (autoSyncLyrics) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = autoSyncDraft,
                            onValueChange = onAutoSyncDraftChanged,
                            enabled = syllableSlots.isNotEmpty(),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = if (!targetToken?.syllable.isNullOrBlank()) {
                                        "Current: \"${targetToken?.syllable}\" — type + space or -"
                                    } else {
                                        "Type syllables (e.g. Ad te le-va-vi)..."
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            textStyle = TextStyle(fontFamily = CormorantFontFamily, fontSize = 17.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Rubric,
                                unfocusedBorderColor = Rubric.copy(alpha = 0.5f),
                                focusedContainerColor = PaperFolio,
                                unfocusedContainerColor = PaperFolio
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auto_sync_syllable_input")
                        )
                        IconButton(onClick = onAutoSyncStepBack) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = stringResource(R.string.cd_prev_token))
                        }
                        Button(
                            onClick = onAutoSyncCommitNext,
                            colors = ButtonDefaults.buttonColors(containerColor = Rubric),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text("Next")
                            Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = bulkLyrics,
                            onValueChange = onBulkLyricsChanged,
                            singleLine = true,
                            placeholder = { Text("Ad te le-va-vi a-ni-mam me-am", style = MaterialTheme.typography.bodySmall) },
                            textStyle = TextStyle(fontFamily = CormorantFontFamily, fontSize = 16.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Rubric,
                                unfocusedBorderColor = HairlineStrong,
                                focusedContainerColor = PaperFolio,
                                unfocusedContainerColor = PaperFolio
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bulk_lyric_input")
                        )
                        OutlinedButton(
                            onClick = onApplyBulkLyrics,
                            border = BorderStroke(1.dp, HairlineStrong),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("apply_underlay_button")
                        ) {
                            Text("Apply", color = InkPrimary)
                        }
                    }
                }
            }
        }
    }
}
