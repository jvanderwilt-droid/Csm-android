package com.cantussanctimeinradi.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.model.EditorWorkflowMode
import com.cantussanctimeinradi.app.model.MidiConnectionStatus
import com.cantussanctimeinradi.app.ui.components.ChantInputDeck
import com.cantussanctimeinradi.app.ui.components.FolioCanvas
import com.cantussanctimeinradi.app.ui.components.MidiDevicesDialog
import com.cantussanctimeinradi.app.ui.theme.ForestSuccess
import com.cantussanctimeinradi.app.ui.theme.ForestTint
import com.cantussanctimeinradi.app.ui.theme.Hairline
import com.cantussanctimeinradi.app.ui.theme.HairlineStrong
import com.cantussanctimeinradi.app.ui.theme.IbmPlexMonoFontFamily
import com.cantussanctimeinradi.app.ui.theme.InkMuted
import com.cantussanctimeinradi.app.ui.theme.InkPrimary
import com.cantussanctimeinradi.app.ui.theme.InkSecondary
import com.cantussanctimeinradi.app.ui.theme.PaperCanvas
import com.cantussanctimeinradi.app.ui.theme.PaperFolio
import com.cantussanctimeinradi.app.ui.theme.PaperSurface
import com.cantussanctimeinradi.app.ui.theme.Rubric
import com.cantussanctimeinradi.app.ui.theme.RubricTint
import com.cantussanctimeinradi.app.viewmodel.ChantUiState
import com.cantussanctimeinradi.app.viewmodel.ChantViewModel

private val LITURGICAL_TYPES = listOf(
    "Introit",
    "Antiphon",
    "Kyriale",
    "Hymn",
    "Responsory",
    "Psalm Tone",
    "Sequence",
    "Excerpt"
)

private val MODES = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "Tonus Peregrinus", "Free")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngraverScreen(
    uiState: ChantUiState,
    viewModel: ChantViewModel
) {
    var snippetDialogLineIdx by remember { mutableStateOf<Int?>(null) }
    var snippetTitleDraft by remember { mutableStateOf("") }
    var snippetNotesDraft by remember { mutableStateOf("") }

    val focusManager = LocalFocusManager.current
    val canvasFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { canvasFocusRequester.requestFocus() }
    }

    fun focusEngraverCanvas() {
        focusManager.clearFocus()
        runCatching { canvasFocusRequester.requestFocus() }
    }

    val piece = uiState.activePiece

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(canvasFocusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        viewModel.moveCursor(-1)
                        true
                    }
                    Key.DirectionRight -> {
                        viewModel.moveCursor(1)
                        true
                    }
                    Key.MoveHome -> {
                        viewModel.moveCursorToLineStart()
                        true
                    }
                    Key.MoveEnd -> {
                        viewModel.moveCursorToLineEnd()
                        true
                    }
                    Key.Backspace -> {
                        viewModel.backspaceAtCursor()
                        true
                    }
                    Key.Delete -> {
                        viewModel.deleteForwardAtCursor()
                        true
                    }
                    Key.Escape -> {
                        viewModel.clearPendingPitches()
                        true
                    }
                    Key.DirectionUp -> {
                        if (uiState.selectedToken?.pitches?.isNotEmpty() == true) {
                            viewModel.nudgeSelectedPitch(1)
                            true
                        } else false
                    }
                    Key.DirectionDown -> {
                        if (uiState.selectedToken?.pitches?.isNotEmpty() == true) {
                            viewModel.nudgeSelectedPitch(-1)
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 980.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Workspace Control Ribbon
            Surface(
                color = PaperFolio,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Row 1: Workflow Mode Switch + Quick Actions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Workflow mode segmented switch
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(PaperSurface)
                                .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                                .padding(2.dp)
                        ) {
                            EditorWorkflowMode.entries.forEach { mode ->
                                val active = uiState.workflowMode == mode
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) PaperFolio else InkSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (active) InkPrimary else PaperSurface)
                                        .clickable { viewModel.selectWorkflowMode(mode) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                        .testTag("workflow_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        // Score Details toggle
                        Surface(
                            color = if (uiState.showScoreDetails) RubricTint else PaperCanvas,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (uiState.showScoreDetails) Rubric else HairlineStrong),
                            modifier = Modifier
                                .clickable { viewModel.toggleScoreDetails() }
                                .testTag("score_details_toggle")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Tune,
                                    contentDescription = null,
                                    tint = if (uiState.showScoreDetails) Rubric else InkSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.action_score_details),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (uiState.showScoreDetails) Rubric else InkPrimary
                                )
                            }
                        }

                        // New Chant button
                        Surface(
                            color = PaperCanvas,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, HairlineStrong),
                            modifier = Modifier
                                .clickable { viewModel.createBlankChant() }
                                .testTag("new_chant_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_new_chant),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkPrimary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Hairline)

                    // Row 2: Transport, Tempo, Undo/Redo, MIDI, Guides, Reference, Zoom
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Play / Stop Chant
                        Button(
                            onClick = { viewModel.togglePlayPiece() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isPlaying) Rubric else InkPrimary
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("play_piece_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.isPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (uiState.isPlaying) stringResource(R.string.action_stop_chant) else stringResource(R.string.action_play_chant),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        // Tempo BPM stepper
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(PaperCanvas)
                                .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                        ) {
                            IconButton(
                                onClick = { viewModel.setTempoBpm(uiState.tempoBpm - 6) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Decrease tempo", modifier = Modifier.size(15.dp))
                            }
                            Text(
                                text = "${uiState.tempoBpm} BPM",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 11.sp,
                                color = InkPrimary
                            )
                            IconButton(
                                onClick = { viewModel.setTempoBpm(uiState.tempoBpm + 6) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Increase tempo", modifier = Modifier.size(15.dp))
                            }
                        }

                        // Undo / Redo
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(PaperCanvas)
                                .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                        ) {
                            IconButton(
                                onClick = { viewModel.undo() },
                                enabled = uiState.canUndo,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("undo_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Undo,
                                    contentDescription = stringResource(R.string.cd_undo),
                                    tint = if (uiState.canUndo) InkPrimary else InkMuted.copy(alpha = 0.4f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.redo() },
                                enabled = uiState.canRedo,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("redo_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Redo,
                                    contentDescription = stringResource(R.string.cd_redo),
                                    tint = if (uiState.canRedo) InkPrimary else InkMuted.copy(alpha = 0.4f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        // MIDI Connect + Transpose
                        val midiConnected = uiState.midiStatus == MidiConnectionStatus.CONNECTED
                        val midiListening = uiState.midiStatus == MidiConnectionStatus.NO_DEVICES
                        Surface(
                            color = when {
                                midiConnected -> ForestTint
                                midiListening -> RubricTint
                                else -> PaperCanvas
                            },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    midiConnected -> ForestSuccess
                                    midiListening -> Rubric
                                    else -> HairlineStrong
                                }
                            ),
                            modifier = Modifier
                                .clickable { viewModel.openMidiDialog() }
                                .testTag("midi_connect_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Usb,
                                    contentDescription = null,
                                    tint = if (midiConnected) ForestSuccess else if (midiListening) Rubric else InkSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = when (uiState.midiStatus) {
                                        MidiConnectionStatus.CONNECTED ->
                                            "MIDI: ${uiState.midiDevices.firstOrNull()?.name?.take(14) ?: "Connected"}"
                                        MidiConnectionStatus.NO_DEVICES -> "MIDI Setup"
                                        MidiConnectionStatus.UNSUPPORTED -> "No MIDI"
                                        MidiConnectionStatus.IDLE -> stringResource(R.string.action_connect_midi)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (midiConnected) ForestSuccess else if (midiListening) Rubric else InkPrimary
                                )
                            }
                        }

                        if (midiConnected || midiListening) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PaperCanvas)
                                    .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                            ) {
                                IconButton(
                                    onClick = { viewModel.setMidiTranspose(uiState.midiTranspose - 1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "Transpose down", modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = "Tr ${if (uiState.midiTranspose >= 0) "+" else ""}${uiState.midiTranspose}",
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = InkPrimary
                                )
                                IconButton(
                                    onClick = { viewModel.setMidiTranspose(uiState.midiTranspose + 1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Transpose up", modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        // Rhythmic Guides Toggle
                        Surface(
                            color = if (uiState.showRhythmicGuides) RubricTint else PaperCanvas,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (uiState.showRhythmicGuides) Rubric else HairlineStrong),
                            modifier = Modifier
                                .clickable { viewModel.toggleRhythmicGuides() }
                                .testTag("rhythmic_guides_toggle")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.GraphicEq,
                                    contentDescription = null,
                                    tint = if (uiState.showRhythmicGuides) Rubric else InkSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Pulse",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (uiState.showRhythmicGuides) Rubric else InkPrimary
                                )
                            }
                        }

                        // Neume Reference Sheet Trigger
                        Surface(
                            color = PaperCanvas,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, HairlineStrong),
                            modifier = Modifier
                                .clickable { viewModel.setRefPopupOpen(true) }
                                .testTag("open_neume_reference_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                            ) {
                                Icon(Icons.Outlined.AutoStories, contentDescription = null, tint = Rubric, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_neume_reference),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkPrimary
                                )
                            }
                        }

                        // Zoom - / +
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(PaperCanvas)
                                .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                        ) {
                            IconButton(
                                onClick = { viewModel.adjustZoom(-0.1f) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Outlined.ZoomOut, contentDescription = stringResource(R.string.cd_zoom_out), modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "${(uiState.zoomScale * 100).toInt()}%",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 11.sp,
                                color = InkSecondary
                            )
                            IconButton(
                                onClick = { viewModel.adjustZoom(0.1f) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Outlined.ZoomIn, contentDescription = stringResource(R.string.cd_zoom_in), modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Expandable Score Details Metadata Panel
                    AnimatedVisibility(visible = uiState.showScoreDetails) {
                        ScoreDetailsPanel(
                            title = piece.title,
                            liturgicalType = piece.liturgicalType,
                            mode = piece.mode,
                            sourceRef = piece.sourceRef,
                            rubricNote = piece.rubricNote,
                            dropCap = piece.dropCap,
                            onUpdate = { title, type, mode, src, rubric, dropCap ->
                                viewModel.updatePieceMetadata(title, type, mode, src, rubric, dropCap)
                            }
                        )
                    }
                }
            }

            // Engraved Chant Folio Canvas
            FolioCanvas(
                piece = piece,
                workflowMode = uiState.workflowMode,
                activeLineIndex = uiState.safeLineIndex,
                cursorIndex = uiState.safeCursorIndex,
                selectedTokenId = uiState.selectedTokenId,
                playingTokenId = uiState.playingTokenId,
                isPlaying = uiState.isPlaying,
                showRhythmicGuides = uiState.showRhythmicGuides,
                autoSyncLyrics = uiState.autoSyncLyrics,
                autoSyncEmptyOnly = uiState.autoSyncEmptyOnly,
                zoomScale = uiState.zoomScale,
                isAuditioningTone = uiState.isAuditioningTone,
                onSelectLine = { lineIdx ->
                    focusEngraverCanvas()
                    viewModel.selectLine(lineIdx)
                },
                onPlaceCursor = { lineIdx, idx ->
                    focusEngraverCanvas()
                    viewModel.placeCursor(lineIdx, idx)
                },
                onSelectToken = { lineIdx, tokId ->
                    focusEngraverCanvas()
                    viewModel.selectToken(lineIdx, tokId)
                },
                onUpdateLineSettings = viewModel::updateLineSettings,
                onAddLine = viewModel::addLine,
                onDeleteLine = viewModel::deleteLine,
                onPlayLine = viewModel::playLine,
                onSaveLineSnippet = { lineIdx ->
                    snippetDialogLineIdx = lineIdx
                    snippetTitleDraft = "${piece.title.ifBlank { "Chant" }} · Line ${lineIdx + 1}"
                    snippetNotesDraft = ""
                },
                onApplyBulkLyrics = viewModel::applyBulkLyrics,
                onToggleAutoSyncLyrics = viewModel::toggleAutoSyncLyrics,
                onToggleAutoSyncEmptyOnly = viewModel::toggleAutoSyncEmptyOnly,
                onAutoSyncType = viewModel::autoSyncType,
                onAutoSyncStep = viewModel::autoSyncStep,
                onAppendRawToLine = viewModel::appendRawToLine,
                onUpdatePsalmTone = viewModel::updatePsalmTone,
                onSelectPsalmTonePreset = viewModel::selectPsalmTonePreset,
                onAuditionPsalmTone = viewModel::auditionPsalmTone,
                onNotify = viewModel::showNotice
            )

            // Engraving Input Deck (Score & Psalm Tone modes)
            if (uiState.workflowMode != EditorWorkflowMode.PASTEBOARD) {
                ChantInputDeck(
                    activeLine = uiState.activeLine,
                    activeNeume = uiState.activeNeume,
                    entryStyle = uiState.entryStyle,
                    modifiers = uiState.modifiers,
                    pendingPitches = uiState.pendingPitches,
                    lastMidiPitch = uiState.lastMidiPitch,
                    cursorIndex = uiState.safeCursorIndex,
                    selectedToken = uiState.selectedToken,
                    selectedTokenIndex = uiState.selectedTokenIndex,
                    totalTokensInLine = uiState.activeLine.tokens.size,
                    onSelectNeume = { kind ->
                        focusEngraverCanvas()
                        viewModel.selectNeume(kind)
                    },
                    onChangeEntryStyle = { style ->
                        focusEngraverCanvas()
                        viewModel.changeEntryStyle(style)
                    },
                    onToggleMora = viewModel::toggleMoraModifier,
                    onToggleEpisema = viewModel::toggleEpisemaModifier,
                    onToggleIctus = viewModel::toggleIctusModifier,
                    onToggleAccidental = viewModel::toggleAccidentalModifier,
                    onPitchInput = { pos ->
                        focusEngraverCanvas()
                        viewModel.handlePitchInput(pos)
                    },
                    onClearPending = viewModel::clearPendingPitches,
                    onCompletePendingAsOneStep = {
                        focusEngraverCanvas()
                        viewModel.completePendingAsOneStep()
                    },
                    onInsertDivision = { div ->
                        focusEngraverCanvas()
                        viewModel.insertDivision(div)
                    },
                    onInsertSpacer = { sp ->
                        focusEngraverCanvas()
                        viewModel.insertSpacer(sp)
                    },
                    onInsertLiturgical = { sign ->
                        focusEngraverCanvas()
                        viewModel.insertLiturgical(sign)
                    },
                    onMoveCursor = { delta ->
                        focusEngraverCanvas()
                        viewModel.moveCursor(delta)
                    },
                    onMoveCursorToStart = {
                        focusEngraverCanvas()
                        viewModel.moveCursorToLineStart()
                    },
                    onMoveCursorToEnd = {
                        focusEngraverCanvas()
                        viewModel.moveCursorToLineEnd()
                    },
                    onBackspace = {
                        focusEngraverCanvas()
                        viewModel.backspaceAtCursor()
                    },
                    onDeleteForward = {
                        focusEngraverCanvas()
                        viewModel.deleteForwardAtCursor()
                    },
                    onUpdateSelectedToken = viewModel::updateSelectedToken,
                    onChangeSelectedTokenKind = { kind ->
                        focusEngraverCanvas()
                        viewModel.changeSelectedTokenKind(kind)
                    },
                    onNudgeSelectedPitch = { delta ->
                        focusEngraverCanvas()
                        viewModel.nudgeSelectedPitch(delta)
                    },
                    onNudgeSelectedNotePitch = { idx, delta ->
                        focusEngraverCanvas()
                        viewModel.nudgeSelectedNotePitch(idx, delta)
                    },
                    onDeleteSelectedToken = {
                        focusEngraverCanvas()
                        viewModel.deleteSelectedToken()
                    }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // Save Line as Reusable Snippet Dialog
    val pendingLine = snippetDialogLineIdx
    if (pendingLine != null) {
        AlertDialog(
            onDismissRequest = { snippetDialogLineIdx = null },
            containerColor = PaperFolio,
            title = {
                Text(
                    text = "Save Line ${pendingLine + 1} as Neume Snippet",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Store this engraved melodic phrase in your Archive Snippets library for quick reuse in any chant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    OutlinedTextField(
                        value = snippetTitleDraft,
                        onValueChange = { snippetTitleDraft = it },
                        label = { Text("Snippet Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Rubric,
                            unfocusedBorderColor = HairlineStrong
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = snippetNotesDraft,
                        onValueChange = { snippetNotesDraft = it },
                        label = { Text("Notes (optional)") },
                        placeholder = { Text("e.g. Mode VIII cadence formula") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Rubric,
                            unfocusedBorderColor = HairlineStrong
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveLineAsSnippet(pendingLine, snippetTitleDraft, snippetNotesDraft)
                            snippetDialogLineIdx = null
                        },
                        border = BorderStroke(1.dp, HairlineStrong)
                    ) {
                        Text("Save Local", color = InkPrimary)
                    }
                    Button(
                        onClick = {
                            viewModel.selectLine(pendingLine)
                            viewModel.saveActiveLineAsDriveSnippet(snippetTitleDraft, snippetNotesDraft)
                            snippetDialogLineIdx = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Rubric)
                    ) {
                        Text("Save + Drive")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { snippetDialogLineIdx = null }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }

    if (uiState.midiDialogOpen) {
        MidiDevicesDialog(
            midiStatus = uiState.midiStatus,
            connectedDevices = uiState.midiDevices,
            bleCandidates = uiState.bleMidiCandidates,
            isScanningBle = uiState.isScanningBleMidi,
            midiTranspose = uiState.midiTranspose,
            lastMidiPitch = uiState.lastMidiPitch,
            hasBluetoothPermissions = viewModel::hasBluetoothMidiPermissions,
            onRefreshMidi = viewModel::refreshMidiDevices,
            onStartBleScan = viewModel::startBluetoothMidiScan,
            onStopBleScan = viewModel::stopBluetoothMidiScan,
            onConnectBleDevice = viewModel::connectBluetoothMidiDevice,
            onDisconnectBleDevice = viewModel::disconnectBluetoothMidiDevice,
            onSetTranspose = viewModel::setMidiTranspose,
            onToggleMidiEnabled = viewModel::toggleMidiConnection,
            onDismiss = viewModel::closeMidiDialog,
            onNotify = viewModel::showNotice
        )
    }
}

@Composable
private fun ScoreDetailsPanel(
    title: String,
    liturgicalType: String,
    mode: String,
    sourceRef: String,
    rubricNote: String,
    dropCap: Boolean,
    onUpdate: (
        title: String?,
        liturgicalType: String?,
        mode: String?,
        sourceRef: String?,
        rubricNote: String?,
        dropCap: Boolean?
    ) -> Unit
) {
    var typeMenuOpen by remember { mutableStateOf(false) }
    var modeMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(PaperCanvas)
            .border(1.dp, Hairline, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { onUpdate(it, null, null, null, null, null) },
            label = { Text("Chant Title") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Rubric,
                unfocusedBorderColor = HairlineStrong,
                focusedContainerColor = PaperFolio,
                unfocusedContainerColor = PaperFolio
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("score_title_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { typeMenuOpen = true },
                    border = BorderStroke(1.dp, HairlineStrong),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Type: $liturgicalType ▾", color = InkPrimary, maxLines = 1)
                }
                DropdownMenu(expanded = typeMenuOpen, onDismissRequest = { typeMenuOpen = false }) {
                    LITURGICAL_TYPES.forEach { t ->
                        DropdownMenuItem(
                            text = { Text(t) },
                            onClick = {
                                typeMenuOpen = false
                                onUpdate(null, t, null, null, null, null)
                            }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { modeMenuOpen = true },
                    border = BorderStroke(1.dp, HairlineStrong),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Mode: $mode ▾", color = InkPrimary, maxLines = 1)
                }
                DropdownMenu(expanded = modeMenuOpen, onDismissRequest = { modeMenuOpen = false }) {
                    MODES.forEach { m ->
                        DropdownMenuItem(
                            text = { Text("Mode $m") },
                            onClick = {
                                modeMenuOpen = false
                                onUpdate(null, null, m, null, null, null)
                            }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = sourceRef,
                onValueChange = { onUpdate(null, null, null, it, null, null) },
                label = { Text("Source Ref") },
                placeholder = { Text("e.g. Liber Usualis, p. 276") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Rubric,
                    unfocusedBorderColor = HairlineStrong,
                    focusedContainerColor = PaperFolio,
                    unfocusedContainerColor = PaperFolio
                ),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = rubricNote,
                onValueChange = { onUpdate(null, null, null, null, it, null) },
                label = { Text("Rubric Note") },
                placeholder = { Text("e.g. Sung solemnly") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Rubric,
                    unfocusedBorderColor = HairlineStrong,
                    focusedContainerColor = PaperFolio,
                    unfocusedContainerColor = PaperFolio
                ),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { onUpdate(null, null, null, null, null, !dropCap) }
        ) {
            Checkbox(
                checked = dropCap,
                onCheckedChange = { onUpdate(null, null, null, null, null, it) },
                colors = CheckboxDefaults.colors(checkedColor = Rubric)
            )
            Text(
                text = "Illuminated Rubric Initial (Drop Cap on first syllable)",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = InkPrimary
            )
        }
    }
}
