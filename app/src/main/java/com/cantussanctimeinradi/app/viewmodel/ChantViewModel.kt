package com.cantussanctimeinradi.app.viewmodel

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cantussanctimeinradi.app.data.ChantRepository
import com.cantussanctimeinradi.app.data.DriveAuthExpiredException
import com.cantussanctimeinradi.app.data.DriveAuthOutcome
import com.cantussanctimeinradi.app.data.GoogleDriveService
import com.cantussanctimeinradi.app.data.PsalmTones
import com.cantussanctimeinradi.app.data.RefMarkEffect
import com.cantussanctimeinradi.app.engine.AndroidMidiController
import com.cantussanctimeinradi.app.engine.ChantAudioEngine
import com.cantussanctimeinradi.app.engine.ChantExporter
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.engine.MidiSequenceEngine
import com.cantussanctimeinradi.app.engine.TimedMidiNote
import com.cantussanctimeinradi.app.model.AccidentalType
import com.cantussanctimeinradi.app.model.AppSection
import com.cantussanctimeinradi.app.model.BluetoothMidiCandidate
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.DriveAccountInfo
import com.cantussanctimeinradi.app.model.DriveFileSummary
import com.cantussanctimeinradi.app.model.DriveSyncStatus
import com.cantussanctimeinradi.app.model.EditorWorkflowMode
import com.cantussanctimeinradi.app.model.EntryModifiers
import com.cantussanctimeinradi.app.model.EntryStyle
import com.cantussanctimeinradi.app.model.LiturgicalSignType
import com.cantussanctimeinradi.app.model.MidiConnectionStatus
import com.cantussanctimeinradi.app.model.MidiDeviceSummary
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.PsalmToneData
import com.cantussanctimeinradi.app.model.RecentMidiPitch
import com.cantussanctimeinradi.app.model.SavedSnippet
import com.cantussanctimeinradi.app.model.SpacerSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

data class ChantUiState(
    val pieces: List<ChantPiece> = emptyList(),
    val snippets: List<SavedSnippet> = emptyList(),
    val activePieceId: String = "",
    val section: AppSection = AppSection.ENGRAVER,
    val workflowMode: EditorWorkflowMode = EditorWorkflowMode.SCORE,
    val showScoreDetails: Boolean = false,
    val exportOpen: Boolean = false,
    val refPopupOpen: Boolean = false,
    val midiDialogOpen: Boolean = false,
    val driveDialogOpen: Boolean = false,
    val activeLineIndex: Int = 0,
    val cursorIndex: Int = 0,
    val selectedTokenId: String? = null,
    val activeNeume: NeumeKind = NeumeKind.PUNCTUM,
    val entryStyle: EntryStyle = EntryStyle.MULTI,
    val pendingPitches: List<Int> = emptyList(),
    val showRhythmicGuides: Boolean = true,
    val autoSyncLyrics: Boolean = false,
    val autoSyncEmptyOnly: Boolean = false,
    val modifiers: EntryModifiers = EntryModifiers(),
    val zoomScale: Float = 1.0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isPlaying: Boolean = false,
    val isAuditioningTone: Boolean = false,
    val tempoBpm: Int = 108,
    val playingTokenId: String? = null,
    val midiStatus: MidiConnectionStatus = MidiConnectionStatus.IDLE,
    val midiDevices: List<MidiDeviceSummary> = emptyList(),
    val bleMidiCandidates: List<BluetoothMidiCandidate> = emptyList(),
    val isScanningBleMidi: Boolean = false,
    val midiTranspose: Int = 0,
    val lastMidiPitch: RecentMidiPitch? = null,
    val driveStatus: DriveSyncStatus = DriveSyncStatus.SIGNED_OUT,
    val driveAccount: DriveAccountInfo? = null,
    val driveFiles: List<DriveFileSummary> = emptyList(),
    val driveBusy: Boolean = false,
    val driveError: String? = null,
    val pendingDriveConsentIntent: PendingIntent? = null,
    val pendingDriveSignInIntent: Intent? = null,
    val noticeMessage: String? = null
) {
    val activePiece: ChantPiece
        get() = pieces.firstOrNull { it.id == activePieceId } ?: pieces.first()

    val safeLineIndex: Int
        get() = activeLineIndex.coerceIn(0, (activePiece.lines.size - 1).coerceAtLeast(0))

    val activeLine: ChantLine
        get() = activePiece.lines[safeLineIndex]

    val safeCursorIndex: Int
        get() = cursorIndex.coerceIn(0, activeLine.tokens.size)

    val selectedTokenIndex: Int
        get() = activeLine.tokens.indexOfFirst { it.id == selectedTokenId }

    val selectedToken: ChantToken?
        get() = activeLine.tokens.getOrNull(selectedTokenIndex)
}

class ChantViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ChantRepository(application)
    private val audioEngine = ChantAudioEngine()
    private val midiController = AndroidMidiController(application)
    private val driveService = GoogleDriveService()

    private val undoStack = ArrayDeque<ChantPiece>()
    private val redoStack = ArrayDeque<ChantPiece>()

    private val smartMidiCluster = mutableListOf<TimedMidiNote>()
    private val smartScreenPositions = mutableListOf<Int>()
    private val pendingPitchTimestamps = mutableListOf<Long>()
    private var smartFlushJob: Job? = null
    private var lastMidiTimeMs: Long? = null
    private var noticeJob: Job? = null
    private var midiHighlightJob: Job? = null
    private var midiInitialized: Boolean = false
    private var pendingDriveAction: (suspend (String) -> Unit)? = null

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<ChantUiState> = _uiState.asStateFlow()

    init {
        // Automatically listen for plugged-in USB MIDI keyboards at launch
        ensureMidiListening(silent = true)
    }

    private fun createInitialState(): ChantUiState {
        val loaded = repository.loadArchive()
        val snippets = repository.loadSnippets()
        val firstPiece = loaded.first()
        val firstLine = firstPiece.lines.firstOrNull()
        val initialTokens = firstLine?.tokens.orEmpty()
        return ChantUiState(
            pieces = loaded,
            snippets = snippets,
            activePieceId = firstPiece.id,
            activeLineIndex = 0,
            cursorIndex = initialTokens.size,
            selectedTokenId = initialTokens.lastOrNull()?.id
        )
    }

    fun showNotice(message: String) {
        noticeJob?.cancel()
        _uiState.update { it.copy(noticeMessage = message) }
        noticeJob = viewModelScope.launch {
            delay(3600L)
            _uiState.update { curr ->
                if (curr.noticeMessage == message) curr.copy(noticeMessage = null) else curr
            }
        }
    }

    fun dismissNotice() {
        noticeJob?.cancel()
        _uiState.update { it.copy(noticeMessage = null) }
    }

    fun selectSection(section: AppSection) {
        _uiState.update { it.copy(section = section) }
    }

    fun selectWorkflowMode(mode: EditorWorkflowMode) {
        _uiState.update { it.copy(workflowMode = mode) }
        if (mode == EditorWorkflowMode.PSALM_TONE && _uiState.value.activePiece.psalmTone == null) {
            commitPieceUpdate(recordHistory = false) { curr ->
                curr.copy(psalmTone = curr.psalmTone ?: PsalmTones.createDefaultPsalmToneForPiece(curr))
            }
        }
    }

    fun toggleScoreDetails() = _uiState.update { it.copy(showScoreDetails = !it.showScoreDetails) }
    fun setExportOpen(open: Boolean) = _uiState.update { it.copy(exportOpen = open) }
    fun setRefPopupOpen(open: Boolean) = _uiState.update { it.copy(refPopupOpen = open) }
    fun toggleRhythmicGuides() = _uiState.update { it.copy(showRhythmicGuides = !it.showRhythmicGuides) }
    fun setTempoBpm(bpm: Int) = _uiState.update { it.copy(tempoBpm = bpm.coerceIn(50, 180)) }
    fun adjustZoom(delta: Float) = _uiState.update {
        it.copy(zoomScale = (it.zoomScale + delta).coerceIn(0.65f, 1.45f))
    }
    fun setMidiTranspose(semis: Int) = _uiState.update { it.copy(midiTranspose = semis.coerceIn(-12, 12)) }

    fun selectNeume(kind: NeumeKind) {
        clearSmartBuffers()
        _uiState.update { it.copy(activeNeume = kind, pendingPitches = emptyList()) }
    }

    fun changeEntryStyle(style: EntryStyle) {
        clearSmartBuffers()
        _uiState.update { it.copy(entryStyle = style, pendingPitches = emptyList()) }
    }

    fun clearPendingPitches() {
        clearSmartBuffers()
        _uiState.update { it.copy(pendingPitches = emptyList()) }
    }

    private fun clearSmartBuffers() {
        smartFlushJob?.cancel()
        smartFlushJob = null
        smartMidiCluster.clear()
        smartScreenPositions.clear()
        pendingPitchTimestamps.clear()
    }

    fun toggleMoraModifier() = _uiState.update { it.copy(modifiers = it.modifiers.copy(mora = !it.modifiers.mora)) }
    fun toggleEpisemaModifier() = _uiState.update { it.copy(modifiers = it.modifiers.copy(episema = !it.modifiers.episema)) }
    fun toggleIctusModifier() = _uiState.update { it.copy(modifiers = it.modifiers.copy(ictus = !it.modifiers.ictus)) }
    fun toggleAccidentalModifier(acc: AccidentalType?) = _uiState.update {
        val next = if (it.modifiers.accidental == acc) null else acc
        it.copy(modifiers = it.modifiers.copy(accidental = next))
    }

    private fun commitPieceUpdate(
        recordHistory: Boolean = true,
        updater: (ChantPiece) -> ChantPiece
    ) {
        _uiState.update { state ->
            val idx = state.pieces.indexOfFirst { it.id == state.activePiece.id }
            if (idx == -1) return@update state
            val current = state.pieces[idx]
            val updated = updater(current).copy(updatedAt = Instant.now().toString())
            if (recordHistory) {
                if (undoStack.size >= 40) undoStack.removeFirst()
                undoStack.addLast(current)
                redoStack.clear()
            }
            val nextPieces = state.pieces.toMutableList().apply { set(idx, updated) }
            repository.saveArchive(nextPieces)
            val safeLine = state.activeLineIndex.coerceIn(0, (updated.lines.size - 1).coerceAtLeast(0))
            val lineTokens = updated.lines[safeLine].tokens
            val safeCursor = state.cursorIndex.coerceIn(0, lineTokens.size)
            state.copy(
                pieces = nextPieces,
                activeLineIndex = safeLine,
                cursorIndex = safeCursor,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val previous = undoStack.removeLast()
        val current = _uiState.value.activePiece
        redoStack.addLast(current)
        _uiState.update { state ->
            val nextPieces = state.pieces.map { if (it.id == current.id) previous else it }
            repository.saveArchive(nextPieces)
            val safeLine = state.activeLineIndex.coerceIn(0, (previous.lines.size - 1).coerceAtLeast(0))
            val tokens = previous.lines[safeLine].tokens
            val safeCursor = state.cursorIndex.coerceIn(0, tokens.size)
            state.copy(
                pieces = nextPieces,
                activeLineIndex = safeLine,
                cursorIndex = safeCursor,
                selectedTokenId = tokens.getOrNull(safeCursor - 1)?.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val nextPiece = redoStack.removeLast()
        val current = _uiState.value.activePiece
        undoStack.addLast(current)
        _uiState.update { state ->
            val nextPieces = state.pieces.map { if (it.id == current.id) nextPiece else it }
            repository.saveArchive(nextPieces)
            val safeLine = state.activeLineIndex.coerceIn(0, (nextPiece.lines.size - 1).coerceAtLeast(0))
            val tokens = nextPiece.lines[safeLine].tokens
            val safeCursor = state.cursorIndex.coerceIn(0, tokens.size)
            state.copy(
                pieces = nextPieces,
                activeLineIndex = safeLine,
                cursorIndex = safeCursor,
                selectedTokenId = tokens.getOrNull(safeCursor - 1)?.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun updatePieceMetadata(
        title: String? = null,
        liturgicalType: String? = null,
        mode: String? = null,
        sourceRef: String? = null,
        rubricNote: String? = null,
        dropCap: Boolean? = null
    ) {
        commitPieceUpdate(recordHistory = false) { curr ->
            curr.copy(
                title = title ?: curr.title,
                liturgicalType = liturgicalType ?: curr.liturgicalType,
                mode = mode ?: curr.mode,
                sourceRef = sourceRef ?: curr.sourceRef,
                rubricNote = rubricNote ?: curr.rubricNote,
                dropCap = dropCap ?: curr.dropCap
            )
        }
    }

    // --- Cursor Navigation, Selection & Erasure ---

    fun selectLine(lineIndex: Int) {
        _uiState.update { state ->
            val safe = lineIndex.coerceIn(0, (state.activePiece.lines.size - 1).coerceAtLeast(0))
            if (safe == state.safeLineIndex) return@update state
            val tokens = state.activePiece.lines[safe].tokens
            state.copy(
                activeLineIndex = safe,
                cursorIndex = tokens.size,
                selectedTokenId = tokens.lastOrNull()?.id
            )
        }
    }

    fun placeCursor(lineIndex: Int, index: Int) {
        _uiState.update { state ->
            val safeLine = lineIndex.coerceIn(0, (state.activePiece.lines.size - 1).coerceAtLeast(0))
            val tokens = state.activePiece.lines[safeLine].tokens
            val safeCursor = index.coerceIn(0, tokens.size)
            state.copy(
                activeLineIndex = safeLine,
                cursorIndex = safeCursor,
                selectedTokenId = tokens.getOrNull(safeCursor - 1)?.id
            )
        }
    }

    fun selectToken(lineIndex: Int, tokenId: String) {
        _uiState.update { state ->
            val safe = lineIndex.coerceIn(0, (state.activePiece.lines.size - 1).coerceAtLeast(0))
            val tokens = state.activePiece.lines[safe].tokens
            val idx = tokens.indexOfFirst { it.id == tokenId }
            val nextCursor = if (idx >= 0) idx + 1 else tokens.size
            state.copy(
                activeLineIndex = safe,
                cursorIndex = nextCursor,
                selectedTokenId = if (idx >= 0) tokenId else tokens.lastOrNull()?.id
            )
        }
    }

    fun moveCursor(delta: Int) {
        val state = _uiState.value
        val lines = state.activePiece.lines
        if (lines.isEmpty()) return
        val lineIdx = state.safeLineIndex
        val tokens = lines[lineIdx].tokens
        val curr = state.safeCursorIndex

        if (delta < 0) {
            if (curr > 0) {
                placeCursor(lineIdx, curr - 1)
            } else if (lineIdx > 0) {
                val prevLine = lines[lineIdx - 1]
                placeCursor(lineIdx - 1, prevLine.tokens.size)
            }
        } else if (delta > 0) {
            if (curr < tokens.size) {
                placeCursor(lineIdx, curr + 1)
            } else if (lineIdx < lines.lastIndex) {
                placeCursor(lineIdx + 1, 0)
            }
        }
    }

    fun moveCursorToLineStart() {
        placeCursor(_uiState.value.safeLineIndex, 0)
    }

    fun moveCursorToLineEnd() {
        val state = _uiState.value
        placeCursor(state.safeLineIndex, state.activeLine.tokens.size)
    }

    fun stepSelection(delta: Int) {
        moveCursor(delta)
    }

    /**
     * Standard Backspace: erases the last buffered pitch if entering a multi-note neume,
     * otherwise removes the neume immediately to the LEFT of the insertion cursor.
     */
    fun backspaceAtCursor() {
        val state = _uiState.value
        if (state.pendingPitches.isNotEmpty()) {
            smartFlushJob?.cancel()
            if (smartMidiCluster.isNotEmpty()) smartMidiCluster.removeAt(smartMidiCluster.lastIndex)
            if (smartScreenPositions.isNotEmpty()) smartScreenPositions.removeAt(smartScreenPositions.lastIndex)
            if (pendingPitchTimestamps.isNotEmpty()) pendingPitchTimestamps.removeAt(pendingPitchTimestamps.lastIndex)
            _uiState.update { it.copy(pendingPitches = it.pendingPitches.dropLast(1)) }
            return
        }

        val lineIdx = state.safeLineIndex
        val tokens = state.activeLine.tokens
        val curr = state.safeCursorIndex
        if (curr <= 0) {
            // If cursor is at start of a subsequent line, move to end of previous line
            if (lineIdx > 0) {
                val prevTokens = state.activePiece.lines[lineIdx - 1].tokens
                placeCursor(lineIdx - 1, prevTokens.size)
            }
            return
        }

        val removeIdx = curr - 1
        val nextCursor = removeIdx
        val nextSelId = tokens.toMutableList().apply { removeAt(removeIdx) }
            .getOrNull(nextCursor - 1)?.id

        commitPieceUpdate { piece ->
            piece.copy(
                lines = piece.lines.mapIndexed { i, line ->
                    if (i != lineIdx) line
                    else {
                        val updated = line.tokens.toMutableList()
                        if (removeIdx in updated.indices) updated.removeAt(removeIdx)
                        line.copy(tokens = updated)
                    }
                }
            )
        }
        _uiState.update { it.copy(cursorIndex = nextCursor, selectedTokenId = nextSelId) }
    }

    /**
     * Standard Forward Delete: clears buffered pitches if any, otherwise deletes
     * the neume immediately to the RIGHT of the insertion cursor.
     */
    fun deleteForwardAtCursor() {
        val state = _uiState.value
        if (state.pendingPitches.isNotEmpty()) {
            clearPendingPitches()
            return
        }

        val lineIdx = state.safeLineIndex
        val tokens = state.activeLine.tokens
        val curr = state.safeCursorIndex
        if (curr !in tokens.indices) return

        val remaining = tokens.toMutableList().apply { removeAt(curr) }
        val nextSelId = remaining.getOrNull(curr - 1)?.id

        commitPieceUpdate { piece ->
            piece.copy(
                lines = piece.lines.mapIndexed { i, line ->
                    if (i != lineIdx) line
                    else {
                        val updated = line.tokens.toMutableList()
                        if (curr in updated.indices) updated.removeAt(curr)
                        line.copy(tokens = updated)
                    }
                }
            )
        }
        _uiState.update { it.copy(cursorIndex = curr, selectedTokenId = nextSelId) }
    }

    fun insertTokenIntoActiveLine(newToken: ChantToken) {
        val state = _uiState.value
        val lineIdx = state.safeLineIndex
        val insertIdx = state.safeCursorIndex
        commitPieceUpdate { curr ->
            val nextLines = curr.lines.mapIndexed { i, line ->
                if (i != lineIdx) return@mapIndexed line
                val clampedIdx = insertIdx.coerceIn(0, line.tokens.size)
                val nextTokens = line.tokens.toMutableList()
                nextTokens.add(clampedIdx, newToken)
                line.copy(tokens = nextTokens)
            }
            curr.copy(lines = nextLines)
        }
        _uiState.update {
            it.copy(
                cursorIndex = insertIdx + 1,
                selectedTokenId = newToken.id
            )
        }
    }

    fun insertDivision(division: DivisionType) {
        insertTokenIntoActiveLine(
            ChantToken(
                id = MeinradEngine.createTokenId(),
                kind = NeumeKind.DIVISION,
                division = division,
                trailingSpace = if (division == DivisionType.FINALIS) 0.0 else 1.0
            )
        )
    }

    fun insertSpacer(spacer: SpacerSize) {
        insertTokenIntoActiveLine(
            ChantToken(
                id = MeinradEngine.createTokenId(),
                kind = NeumeKind.SPACER,
                spacer = spacer,
                trailingSpace = 0.0
            )
        )
    }

    fun insertLiturgical(sign: LiturgicalSignType) {
        insertTokenIntoActiveLine(
            ChantToken(
                id = MeinradEngine.createTokenId(),
                kind = NeumeKind.LITURGICAL,
                liturgical = sign,
                trailingSpace = 0.0
            )
        )
    }

    fun appendRawToLine(lineIndex: Int, rawChars: String) {
        if (rawChars.isBlank()) return
        val tok = ChantToken(
            id = MeinradEngine.createTokenId(),
            kind = NeumeKind.RAW,
            rawChars = rawChars,
            trailingSpace = 0.0
        )
        var newLen = 0
        commitPieceUpdate { curr ->
            curr.copy(
                lines = curr.lines.mapIndexed { i, line ->
                    if (i == lineIndex) {
                        val updated = line.tokens + tok
                        newLen = updated.size
                        line.copy(tokens = updated)
                    } else line
                }
            )
        }
        _uiState.update {
            it.copy(
                activeLineIndex = lineIndex,
                cursorIndex = newLen,
                selectedTokenId = tok.id
            )
        }
        showNotice("Appended raw Meinrad keystrokes to Line ${lineIndex + 1}.")
    }

    fun applyReferenceMark(effect: RefMarkEffect) {
        val state = _uiState.value
        val selected = state.selectedToken
        if (selected != null && selected.pitches.isNotEmpty()) {
            when (effect) {
                RefMarkEffect.Mora -> updateSelectedToken { it.copy(mora = !(it.mora == true)) }
                RefMarkEffect.Episema -> updateSelectedToken { it.copy(episema = !(it.episema == true)) }
                RefMarkEffect.Ictus -> updateSelectedToken { it.copy(ictus = !(it.ictus == true)) }
                is RefMarkEffect.Accidental -> updateSelectedToken {
                    it.copy(accidental = if (it.accidental == effect.accidental) null else effect.accidental)
                }
                is RefMarkEffect.Romanian -> updateSelectedToken {
                    it.copy(romanian = if (it.romanian == effect.cue) null else effect.cue)
                }
            }
        } else {
            when (effect) {
                RefMarkEffect.Mora -> toggleMoraModifier()
                RefMarkEffect.Episema -> toggleEpisemaModifier()
                RefMarkEffect.Ictus -> toggleIctusModifier()
                is RefMarkEffect.Accidental -> toggleAccidentalModifier(effect.accidental)
                is RefMarkEffect.Romanian -> {
                    showNotice("Select a neume on the folio first to attach a Romanian cue.")
                }
            }
        }
    }

    private fun flushSmartMidiCluster() {
        smartFlushJob?.cancel()
        smartFlushJob = null
        val midiBatch = smartMidiCluster.toList()
        val screenBatch = smartScreenPositions.toList()
        smartMidiCluster.clear()
        smartScreenPositions.clear()
        if (midiBatch.isEmpty() && screenBatch.isEmpty()) return

        val state = _uiState.value
        _uiState.update { it.copy(pendingPitches = emptyList()) }

        val token = if (midiBatch.isNotEmpty()) {
            MidiSequenceEngine.classifyMidiClusterToToken(
                notes = midiBatch,
                clef = state.activeLine.clef,
                transposeSemitones = state.midiTranspose,
                bFlatKey = state.activeLine.bFlatKey
            )
        } else {
            MidiSequenceEngine.classifyStaffPositionsToToken(
                positions = screenBatch,
                firstAccidental = state.modifiers.accidental
            )
        } ?: return

        val mods = state.modifiers
        val decorated = token.copy(
            mora = if (mods.mora) true else null,
            episema = if (mods.episema) true else null,
            ictus = if (mods.ictus) true else null,
            accidental = mods.accidental ?: token.accidental
        )
        insertTokenIntoActiveLine(decorated)
        _uiState.update { it.copy(modifiers = EntryModifiers()) }
    }

    private fun enqueueSmartHardwareMidiNote(midi: Int) {
        val now = System.currentTimeMillis()
        val state = _uiState.value
        smartScreenPositions.clear()

        if (smartMidiCluster.isEmpty() && lastMidiTimeMs != null) {
            val gapMs = now - lastMidiTimeMs!!
            val autoDiv = MidiSequenceEngine.detectBreathDivisionForGap(gapMs)
            val prevTok = state.activeLine.tokens.getOrNull(state.safeCursorIndex - 1)
            if (autoDiv != null && prevTok != null && prevTok.kind != NeumeKind.DIVISION) {
                insertDivision(autoDiv)
            }
        }

        lastMidiTimeMs = now
        smartMidiCluster.add(TimedMidiNote(midi, now))
        val bufferedPositions = smartMidiCluster.map {
            MeinradEngine.midiToStaffPos(
                midiNote = it.midi,
                clef = state.activeLine.clef,
                transposeSemitones = state.midiTranspose,
                bFlatKey = state.activeLine.bFlatKey
            ).pos
        }
        _uiState.update { it.copy(pendingPitches = bufferedPositions) }

        smartFlushJob?.cancel()
        if (smartMidiCluster.size >= 4) {
            flushSmartMidiCluster()
        } else {
            smartFlushJob = viewModelScope.launch {
                delay(MidiSequenceEngine.DEFAULT_MIDI_CONFIG.neumeWindowMs)
                flushSmartMidiCluster()
            }
        }
    }

    private fun enqueueSmartScreenPosition(pos: Int) {
        smartMidiCluster.clear()
        smartScreenPositions.add(MeinradEngine.clampPos(pos))
        _uiState.update { it.copy(pendingPitches = smartScreenPositions.toList()) }

        smartFlushJob?.cancel()
        if (smartScreenPositions.size >= 4) {
            flushSmartMidiCluster()
        } else {
            smartFlushJob = viewModelScope.launch {
                delay(MidiSequenceEngine.DEFAULT_MIDI_CONFIG.neumeWindowMs)
                flushSmartMidiCluster()
            }
        }
    }

    fun handlePitchInput(
        pos: Int,
        explicitAccidental: AccidentalType? = null,
        rawMidiOverride: Int? = null,
        fromHardwareMidi: Boolean = false
    ) {
        val clampedPos = MeinradEngine.clampPos(pos)
        val state = _uiState.value
        val mods = state.modifiers
        val accToUse = explicitAccidental ?: mods.accidental
        val midiNote = rawMidiOverride ?: MeinradEngine.staffPosToMidi(
            pos = clampedPos,
            clef = state.activeLine.clef,
            bFlat = state.activeLine.bFlatKey,
            accidental = accToUse
        )
        audioEngine.playMidiNote(midiNote, 0.34)

        if (state.entryStyle == EntryStyle.SMART_MIDI) {
            if (fromHardwareMidi) {
                enqueueSmartHardwareMidiNote(midiNote)
            } else {
                enqueueSmartScreenPosition(clampedPos)
            }
            return
        }

        val needed = if (state.entryStyle == EntryStyle.MULTI) {
            MeinradEngine.requiredNotesForNeume(state.activeNeume)
        } else {
            1
        }

        if (needed == 1) {
            val pitches = if (state.entryStyle == EntryStyle.AUTO) {
                MeinradEngine.buildDefaultShapePitches(state.activeNeume, clampedPos)
            } else {
                listOf(clampedPos)
            }
            val token = ChantToken(
                id = MeinradEngine.createTokenId(),
                kind = state.activeNeume,
                pitches = pitches,
                mora = if (mods.mora) true else null,
                episema = if (mods.episema) true else null,
                ictus = if (mods.ictus) true else null,
                accidental = accToUse,
                trailingSpace = 1.0
            )
            insertTokenIntoActiveLine(token)
            _uiState.update { it.copy(modifiers = EntryModifiers()) }
            return
        }

        val now = System.currentTimeMillis()
        pendingPitchTimestamps.add(now)
        val nextBuffer = state.pendingPitches + clampedPos
        if (nextBuffer.size < needed) {
            _uiState.update { it.copy(pendingPitches = nextBuffer) }
            return
        }

        val isSimultaneousChord = pendingPitchTimestamps.size >= 2 &&
            (pendingPitchTimestamps.max() - pendingPitchTimestamps.min()) <= 140L
        pendingPitchTimestamps.clear()

        val normalizedPitches = MeinradEngine.orientPitchesForNeume(
            kind = state.activeNeume,
            rawPitches = nextBuffer,
            isSimultaneousChord = isSimultaneousChord
        )
        val token = ChantToken(
            id = MeinradEngine.createTokenId(),
            kind = state.activeNeume,
            pitches = normalizedPitches,
            mora = if (mods.mora) true else null,
            episema = if (mods.episema) true else null,
            ictus = if (mods.ictus) true else null,
            accidental = accToUse,
            trailingSpace = 1.0
        )
        _uiState.update { it.copy(pendingPitches = emptyList(), modifiers = EntryModifiers()) }
        insertTokenIntoActiveLine(token)
    }

    /**
     * Completes an in-progress multi-pitch neume using its default 1-step contour anchored at the
     * first buffered pitch, letting the user finish quickly without switching entry modes.
     */
    fun completePendingAsOneStep() {
        val state = _uiState.value
        val firstPitch = state.pendingPitches.firstOrNull() ?: return
        clearSmartBuffers()
        val mods = state.modifiers
        val token = ChantToken(
            id = MeinradEngine.createTokenId(),
            kind = state.activeNeume,
            pitches = MeinradEngine.buildDefaultShapePitches(state.activeNeume, firstPitch),
            mora = if (mods.mora) true else null,
            episema = if (mods.episema) true else null,
            ictus = if (mods.ictus) true else null,
            accidental = mods.accidental,
            trailingSpace = 1.0
        )
        _uiState.update { it.copy(pendingPitches = emptyList(), modifiers = EntryModifiers()) }
        insertTokenIntoActiveLine(token)
    }

    // --- USB & Bluetooth LE MIDI Management ---

    fun hasBluetoothMidiPermissions(): Boolean = midiController.hasBluetoothPermissions()

    fun openMidiDialog() {
        ensureMidiListening(silent = true)
        midiController.refreshConnectedDevices()
        if (midiController.hasBluetoothPermissions()) {
            midiController.refreshPairedBluetoothDevices { candidates, scanning ->
                _uiState.update { it.copy(bleMidiCandidates = candidates, isScanningBleMidi = scanning) }
            }
        }
        _uiState.update { it.copy(midiDialogOpen = true) }
    }

    fun closeMidiDialog() {
        midiController.stopBluetoothScan(notify = true)
        _uiState.update { it.copy(midiDialogOpen = false, isScanningBleMidi = false) }
    }

    fun refreshMidiDevices() {
        ensureMidiListening(silent = false)
        midiController.refreshConnectedDevices()
        if (midiController.hasBluetoothPermissions()) {
            midiController.refreshPairedBluetoothDevices { candidates, scanning ->
                _uiState.update { it.copy(bleMidiCandidates = candidates, isScanningBleMidi = scanning) }
            }
        }
    }

    fun startBluetoothMidiScan() {
        ensureMidiListening(silent = true)
        midiController.startBluetoothScan(
            onCandidatesUpdated = { candidates, scanning ->
                _uiState.update { it.copy(bleMidiCandidates = candidates, isScanningBleMidi = scanning) }
            },
            onError = { msg -> showNotice(msg) }
        )
    }

    fun stopBluetoothMidiScan() {
        midiController.stopBluetoothScan(notify = true)
    }

    fun connectBluetoothMidiDevice(candidate: BluetoothMidiCandidate) {
        ensureMidiListening(silent = true)
        midiController.connectBluetoothDevice(
            address = candidate.address,
            fallbackName = candidate.name
        ) { _, msg ->
            showNotice(msg)
        }
    }

    fun disconnectBluetoothMidiDevice(address: String) {
        midiController.disconnectBluetoothDevice(address)
        showNotice("Disconnected Bluetooth MIDI device.")
    }

    fun toggleMidiConnection() {
        val status = _uiState.value.midiStatus
        if (status == MidiConnectionStatus.CONNECTED || status == MidiConnectionStatus.NO_DEVICES) {
            midiInitialized = false
            midiController.disconnect()
            _uiState.update {
                it.copy(
                    midiStatus = MidiConnectionStatus.IDLE,
                    midiDevices = emptyList(),
                    isScanningBleMidi = false
                )
            }
            return
        }
        ensureMidiListening(silent = false)
    }

    private fun ensureMidiListening(silent: Boolean) {
        if (midiInitialized &&
            (_uiState.value.midiStatus == MidiConnectionStatus.CONNECTED ||
                _uiState.value.midiStatus == MidiConnectionStatus.NO_DEVICES)
        ) {
            return
        }
        midiInitialized = true
        midiController.connect(
            onNoteOn = { midiNote, _ ->
                val state = _uiState.value
                val mapped = MeinradEngine.midiToStaffPos(
                    midiNote = midiNote,
                    clef = state.activeLine.clef,
                    transposeSemitones = state.midiTranspose,
                    bFlatKey = state.activeLine.bFlatKey
                )
                _uiState.update {
                    it.copy(lastMidiPitch = RecentMidiPitch(mapped.pos, mapped.pitchName, midiNote))
                }
                handlePitchInput(
                    pos = mapped.pos,
                    explicitAccidental = mapped.accidental,
                    rawMidiOverride = midiNote + state.midiTranspose,
                    fromHardwareMidi = true
                )
                midiHighlightJob?.cancel()
                midiHighlightJob = viewModelScope.launch {
                    delay(450L)
                    _uiState.update { curr ->
                        if (curr.lastMidiPitch?.midi == midiNote) curr.copy(lastMidiPitch = null) else curr
                    }
                }
            },
            onStatusChanged = { devices, nextStatus ->
                val prevStatus = _uiState.value.midiStatus
                val prevCount = _uiState.value.midiDevices.size
                _uiState.update { it.copy(midiDevices = devices, midiStatus = nextStatus) }
                if (!silent || (nextStatus == MidiConnectionStatus.CONNECTED && devices.size > prevCount)) {
                    when (nextStatus) {
                        MidiConnectionStatus.CONNECTED ->
                            showNotice("MIDI connected: ${devices.lastOrNull()?.name ?: "Keyboard"}")
                        MidiConnectionStatus.NO_DEVICES ->
                            if (!silent && prevStatus != MidiConnectionStatus.NO_DEVICES) {
                                showNotice("MIDI active — connect a USB cable or scan Bluetooth MIDI.")
                            }
                        MidiConnectionStatus.UNSUPPORTED ->
                            if (!silent) showNotice("This device does not expose Android MIDI hardware.")
                        MidiConnectionStatus.IDLE -> Unit
                    }
                }
            }
        )
    }

    // --- Audio Playback ---

    fun togglePlayPiece() {
        val state = _uiState.value
        if (state.isPlaying || state.isAuditioningTone) {
            audioEngine.stopAll()
            _uiState.update { it.copy(isPlaying = false, isAuditioningTone = false, playingTokenId = null) }
            return
        }
        _uiState.update { it.copy(isPlaying = true, isAuditioningTone = false) }
        audioEngine.playPiece(
            piece = state.activePiece,
            bpm = state.tempoBpm,
            onHighlight = { _, tokId ->
                _uiState.update { it.copy(playingTokenId = tokId) }
            },
            onComplete = {
                _uiState.update { it.copy(isPlaying = false, playingTokenId = null) }
            }
        )
    }

    fun playLine(lineIdx: Int) {
        val state = _uiState.value
        val targetLine = state.activePiece.lines.getOrNull(lineIdx) ?: return
        val isThisLinePlaying = state.isPlaying && state.playingTokenId != null &&
            targetLine.tokens.any { it.id == state.playingTokenId }
        if (isThisLinePlaying) {
            audioEngine.stopAll()
            _uiState.update { it.copy(isPlaying = false, isAuditioningTone = false, playingTokenId = null) }
            return
        }
        _uiState.update {
            it.copy(
                activeLineIndex = lineIdx,
                isPlaying = true,
                isAuditioningTone = false
            )
        }
        audioEngine.playLine(
            piece = state.activePiece,
            lineIndex = lineIdx,
            bpm = state.tempoBpm,
            onHighlight = { _, tokId -> _uiState.update { it.copy(playingTokenId = tokId) } },
            onComplete = { _uiState.update { it.copy(isPlaying = false, playingTokenId = null) } }
        )
    }

    fun auditionPsalmTone() {
        val state = _uiState.value
        if (state.isAuditioningTone) {
            audioEngine.stopAll()
            _uiState.update { it.copy(isAuditioningTone = false, isPlaying = false, playingTokenId = null) }
            return
        }
        audioEngine.stopAll()
        val toneData = state.activePiece.psalmTone ?: PsalmTones.createDefaultPsalmToneForPiece(state.activePiece)
        _uiState.update { it.copy(isPlaying = false, isAuditioningTone = true) }
        audioEngine.playPiece(
            piece = state.activePiece.copy(lines = listOf(toneData.toneLine)),
            bpm = state.tempoBpm,
            onHighlight = { _, tokId -> _uiState.update { it.copy(playingTokenId = tokId) } },
            onComplete = { _uiState.update { it.copy(isAuditioningTone = false, playingTokenId = null) } }
        )
    }

    fun updatePsalmTone(updater: (PsalmToneData) -> PsalmToneData) {
        commitPieceUpdate(recordHistory = false) { curr ->
            val existing = curr.psalmTone ?: PsalmTones.createDefaultPsalmToneForPiece(curr)
            curr.copy(psalmTone = updater(existing))
        }
    }

    fun selectPsalmTonePreset(presetId: String) {
        val preset = PsalmTones.PRESETS.firstOrNull { it.id == presetId } ?: PsalmTones.PRESETS.first()
        commitPieceUpdate { curr ->
            val existing = curr.psalmTone ?: PsalmTones.createDefaultPsalmToneForPiece(curr)
            curr.copy(
                psalmTone = existing.copy(
                    tonePresetId = preset.id,
                    toneLine = preset.buildLine()
                )
            )
        }
    }

    fun updateLineSettings(
        lineIndex: Int,
        clef: ClefType? = null,
        bFlatKey: Boolean? = null,
        showCustos: Boolean? = null
    ) {
        commitPieceUpdate { curr ->
            curr.copy(
                lines = curr.lines.mapIndexed { idx, line ->
                    if (idx != lineIndex) line
                    else line.copy(
                        clef = clef ?: line.clef,
                        bFlatKey = bFlatKey ?: line.bFlatKey,
                        showCustos = showCustos ?: line.showCustos
                    )
                }
            )
        }
    }

    fun addLine() {
        val state = _uiState.value
        val newLine = ChantLine(
            id = MeinradEngine.createLineId(),
            clef = state.activeLine.clef,
            bFlatKey = state.activeLine.bFlatKey,
            showCustos = false,
            tokens = emptyList()
        )
        val nextIdx = state.activePiece.lines.size
        commitPieceUpdate { curr -> curr.copy(lines = curr.lines + newLine) }
        _uiState.update {
            it.copy(
                activeLineIndex = nextIdx,
                cursorIndex = 0,
                selectedTokenId = null
            )
        }
    }

    fun deleteLine(lineIndex: Int) {
        val state = _uiState.value
        if (state.activePiece.lines.size <= 1) return
        val nextActive = (lineIndex - 1).coerceAtLeast(0)
        commitPieceUpdate { curr ->
            curr.copy(lines = curr.lines.filterIndexed { i, _ -> i != lineIndex })
        }
        val remainingLine = _uiState.value.activePiece.lines.getOrNull(nextActive)
        _uiState.update {
            it.copy(
                activeLineIndex = nextActive,
                cursorIndex = remainingLine?.tokens?.size ?: 0,
                selectedTokenId = remainingLine?.tokens?.lastOrNull()?.id
            )
        }
    }

    fun updateSelectedToken(updater: (ChantToken) -> ChantToken) {
        val state = _uiState.value
        val selId = state.selectedTokenId ?: return
        val lineIdx = state.safeLineIndex
        commitPieceUpdate { curr ->
            curr.copy(
                lines = curr.lines.mapIndexed { i, line ->
                    if (i != lineIdx) line
                    else line.copy(tokens = line.tokens.map { tok ->
                        if (tok.id == selId) updater(tok) else tok
                    })
                }
            )
        }
    }

    fun changeSelectedTokenKind(newKind: NeumeKind) {
        val state = _uiState.value
        val selected = state.selectedToken ?: return
        val adapted = MeinradEngine.adaptPitchesForNeume(newKind, selected.pitches)
        updateSelectedToken { it.copy(kind = newKind, pitches = adapted) }
        val midi = MeinradEngine.staffPosToMidi(adapted.first(), state.activeLine.clef, state.activeLine.bFlatKey)
        audioEngine.playMidiNote(midi, 0.25)
    }

    fun nudgeSelectedPitch(delta: Int) {
        val state = _uiState.value
        val selected = state.selectedToken ?: return
        if (selected.pitches.isEmpty()) return
        val nudged = MeinradEngine.adaptPitchesForNeume(
            selected.kind,
            selected.pitches.map { MeinradEngine.clampPos(it + delta) }
        )
        updateSelectedToken { it.copy(pitches = nudged) }
        val midi = MeinradEngine.staffPosToMidi(nudged.first(), state.activeLine.clef, state.activeLine.bFlatKey)
        audioEngine.playMidiNote(midi, 0.25)
    }

    fun nudgeSelectedNotePitch(noteIndex: Int, delta: Int) {
        val state = _uiState.value
        val selected = state.selectedToken ?: return
        if (noteIndex !in selected.pitches.indices) return
        val updated = selected.pitches.toMutableList()
        updated[noteIndex] = MeinradEngine.clampPos(updated[noteIndex] + delta)
        val adapted = MeinradEngine.adaptPitchesForNeume(selected.kind, updated)
        updateSelectedToken { it.copy(pitches = adapted) }
        val targetPos = adapted.getOrElse(noteIndex) { adapted.first() }
        val midi = MeinradEngine.staffPosToMidi(targetPos, state.activeLine.clef, state.activeLine.bFlatKey)
        audioEngine.playMidiNote(midi, 0.25)
    }

    fun deleteSelectedToken() {
        val state = _uiState.value
        val selId = state.selectedTokenId ?: return
        val lineIdx = state.safeLineIndex
        val tokens = state.activeLine.tokens
        val idx = tokens.indexOfFirst { it.id == selId }
        if (idx < 0) return
        val remaining = tokens.filterNot { it.id == selId }
        val nextCursor = idx.coerceIn(0, remaining.size)
        val nextSel = remaining.getOrNull(nextCursor - 1)?.id
        commitPieceUpdate { curr ->
            curr.copy(
                lines = curr.lines.mapIndexed { i, line ->
                    if (i != lineIdx) line
                    else line.copy(tokens = line.tokens.filterNot { it.id == selId })
                }
            )
        }
        _uiState.update { it.copy(cursorIndex = nextCursor, selectedTokenId = nextSel) }
    }

    fun applyBulkLyrics(lineIdx: Int, rawText: String) {
        val syllables = MidiSequenceEngine.parseSyllableUnderlay(rawText)
        commitPieceUpdate { curr ->
            curr.copy(
                lines = curr.lines.mapIndexed { i, line ->
                    if (i != lineIdx) return@mapIndexed line
                    var cursor = 0
                    val updatedTokens = line.tokens.map { tok ->
                        if (!MidiSequenceEngine.tokenAcceptsSyllable(tok)) {
                            tok
                        } else {
                            val nextSyl = syllables.getOrElse(cursor) { "" }
                            cursor += 1
                            tok.copy(syllable = nextSyl)
                        }
                    }
                    line.copy(tokens = updatedTokens)
                }
            )
        }
        showNotice("Applied lyric underlay to Line ${lineIdx + 1}.")
    }

    fun toggleAutoSyncLyrics(enabled: Boolean) {
        _uiState.update { it.copy(autoSyncLyrics = enabled) }
        if (!enabled) return
        val state = _uiState.value
        val currentValid = state.activeLine.tokens.firstOrNull {
            it.id == state.selectedTokenId && MidiSequenceEngine.tokenAcceptsSyllable(it)
        }
        if (currentValid != null && (!state.autoSyncEmptyOnly || currentValid.syllable.isBlank())) {
            return
        }
        val target = MidiSequenceEngine.findFirstAvailableSyllableTarget(
            state.activePiece.lines,
            state.safeLineIndex
        )
        if (target != null) {
            selectToken(target.lineIdx, target.tokenId)
        }
    }

    fun toggleAutoSyncEmptyOnly(emptyOnly: Boolean) {
        _uiState.update { it.copy(autoSyncEmptyOnly = emptyOnly) }
    }

    fun autoSyncStep(direction: Int) {
        val state = _uiState.value
        val next = MidiSequenceEngine.findAdjacentSyllableTarget(
            lines = state.activePiece.lines,
            currentLineIdx = state.safeLineIndex,
            currentTokenId = state.selectedTokenId,
            direction = direction,
            emptyOnly = direction > 0 && state.autoSyncEmptyOnly
        )
        if (next != null) {
            selectToken(next.lineIdx, next.tokenId)
        }
    }

    fun autoSyncType(committed: List<String>, liveDraft: String?) {
        val state = _uiState.value
        var currLineIdx = state.safeLineIndex
        var currTokId = state.selectedTokenId

        val isCurrentValid = currTokId != null &&
            state.activePiece.lines.getOrNull(currLineIdx)?.tokens?.any {
                it.id == currTokId && MidiSequenceEngine.tokenAcceptsSyllable(it)
            } == true

        if (!isCurrentValid) {
            val first = MidiSequenceEngine.findFirstAvailableSyllableTarget(
                state.activePiece.lines,
                state.safeLineIndex
            ) ?: return
            currLineIdx = first.lineIdx
            currTokId = first.tokenId
        }

        if (committed.isEmpty()) {
            val draftVal = liveDraft ?: ""
            val targetLine = currLineIdx
            val targetId = currTokId!!
            commitPieceUpdate(recordHistory = false) { curr ->
                curr.copy(
                    lines = curr.lines.mapIndexed { lIdx, line ->
                        if (lIdx != targetLine) line
                        else line.copy(tokens = line.tokens.map { tok ->
                            if (tok.id == targetId) tok.copy(syllable = draftVal) else tok
                        })
                    }
                )
            }
            selectToken(targetLine, targetId)
            return
        }

        val mutableLines = state.activePiece.lines.map { line ->
            line.copy(tokens = line.tokens.toMutableList())
        }.toMutableList()

        var cursorLine = currLineIdx
        var cursorTokId: String? = currTokId

        for (syl in committed) {
            val id = cursorTokId ?: break
            val line = mutableLines[cursorLine]
            val updatedTokens = line.tokens.map { if (it.id == id) it.copy(syllable = syl) else it }
            mutableLines[cursorLine] = line.copy(tokens = updatedTokens)

            val next = MidiSequenceEngine.findAdjacentSyllableTarget(
                lines = mutableLines,
                currentLineIdx = cursorLine,
                currentTokenId = id,
                direction = 1,
                emptyOnly = state.autoSyncEmptyOnly
            )
            if (next != null) {
                cursorLine = next.lineIdx
                cursorTokId = next.tokenId
            } else {
                break
            }
        }

        if (!liveDraft.isNullOrEmpty() && cursorTokId != null) {
            val line = mutableLines[cursorLine]
            mutableLines[cursorLine] = line.copy(
                tokens = line.tokens.map { if (it.id == cursorTokId) it.copy(syllable = liveDraft) else it }
            )
        }

        commitPieceUpdate(recordHistory = true) { curr -> curr.copy(lines = mutableLines) }
        if (cursorTokId != null) {
            selectToken(cursorLine, cursorTokId)
        }
    }

    // --- Archive & Snippets Operations ---

    fun createBlankChant() {
        audioEngine.stopAll()
        clearSmartBuffers()
        val fresh = repository.createBlankChant()
        undoStack.clear()
        redoStack.clear()
        val initialTokens = fresh.lines.first().tokens
        _uiState.update { state ->
            val nextPieces = listOf(fresh) + state.pieces
            repository.saveArchive(nextPieces)
            state.copy(
                pieces = nextPieces,
                activePieceId = fresh.id,
                activeLineIndex = 0,
                cursorIndex = initialTokens.size,
                selectedTokenId = initialTokens.lastOrNull()?.id,
                pendingPitches = emptyList(),
                section = AppSection.ENGRAVER,
                showScoreDetails = true,
                isPlaying = false,
                playingTokenId = null,
                canUndo = false,
                canRedo = false
            )
        }
    }

    fun openPiece(id: String) {
        audioEngine.stopAll()
        clearSmartBuffers()
        undoStack.clear()
        redoStack.clear()
        _uiState.update { state ->
            val piece = state.pieces.firstOrNull { it.id == id } ?: state.activePiece
            val firstTokens = piece.lines.firstOrNull()?.tokens.orEmpty()
            state.copy(
                activePieceId = id,
                activeLineIndex = 0,
                cursorIndex = firstTokens.size,
                selectedTokenId = firstTokens.lastOrNull()?.id,
                pendingPitches = emptyList(),
                section = AppSection.ENGRAVER,
                isPlaying = false,
                isAuditioningTone = false,
                playingTokenId = null,
                canUndo = false,
                canRedo = false
            )
        }
    }

    fun duplicatePiece(id: String) {
        val src = _uiState.value.pieces.firstOrNull { it.id == id } ?: return
        val copy = repository.duplicateChant(src)
        _uiState.update { state ->
            val nextPieces = listOf(copy) + state.pieces
            repository.saveArchive(nextPieces)
            state.copy(pieces = nextPieces)
        }
        showNotice("Duplicated \"${src.title}\".")
    }

    fun deletePiece(id: String) {
        val state = _uiState.value
        if (state.pieces.size <= 1) return
        val remaining = state.pieces.filterNot { it.id == id }
        repository.saveArchive(remaining)
        _uiState.update { curr ->
            val nextActive = if (curr.activePieceId == id) remaining.first().id else curr.activePieceId
            val nextPiece = remaining.firstOrNull { it.id == nextActive } ?: remaining.first()
            val firstTokens = nextPiece.lines.firstOrNull()?.tokens.orEmpty()
            curr.copy(
                pieces = remaining,
                activePieceId = nextActive,
                activeLineIndex = 0,
                cursorIndex = firstTokens.size,
                selectedTokenId = firstTokens.lastOrNull()?.id
            )
        }
    }

    fun importJsonText(rawText: String): String {
        return runCatching {
            val imported = repository.importJson(rawText)
            if (imported.isEmpty()) {
                "No valid chant pieces found in the selected JSON file."
            } else {
                _uiState.update { state ->
                    val nextPieces = imported + state.pieces
                    repository.saveArchive(nextPieces)
                    state.copy(pieces = nextPieces)
                }
                "Imported ${imported.size} chant${if (imported.size == 1) "" else "s"} into archive."
            }
        }.getOrElse {
            "Could not read JSON file. Select a valid Cantus Sancti Meinradi archive."
        }
    }

    fun saveLineAsSnippet(lineIdx: Int, customTitle: String = "", notes: String = "") {
        val state = _uiState.value
        val line = state.activePiece.lines.getOrNull(lineIdx) ?: return
        if (line.tokens.isEmpty()) {
            showNotice("Add at least one neume to Line ${lineIdx + 1} before saving a snippet.")
            return
        }
        val title = customTitle.trim().ifBlank { "${state.activePiece.title} · Line ${lineIdx + 1}" }
        val snippet = SavedSnippet(
            id = MeinradEngine.createSnippetId(),
            title = title,
            clef = line.clef,
            bFlatKey = line.bFlatKey,
            mode = state.activePiece.mode,
            notes = notes.trim(),
            tokens = line.tokens.map { it.copy(id = MeinradEngine.createTokenId()) },
            updatedAt = Instant.now().toString()
        )
        _uiState.update { curr ->
            val nextSnippets = listOf(snippet) + curr.snippets
            repository.saveSnippets(nextSnippets)
            curr.copy(snippets = nextSnippets)
        }
        showNotice("Saved neume snippet \"$title\" to Snippets Library.")
    }

    fun insertSnippetIntoActiveLine(snippet: SavedSnippet) {
        val freshTokens = snippet.tokens.map { it.copy(id = MeinradEngine.createTokenId()) }
        if (freshTokens.isEmpty()) return
        val state = _uiState.value
        val lineIdx = state.safeLineIndex
        val insertIdx = state.safeCursorIndex
        commitPieceUpdate { curr ->
            curr.copy(
                lines = curr.lines.mapIndexed { i, line ->
                    if (i != lineIdx) return@mapIndexed line
                    val clampedIdx = insertIdx.coerceIn(0, line.tokens.size)
                    val nextTokens = line.tokens.toMutableList()
                    nextTokens.addAll(clampedIdx, freshTokens)
                    line.copy(tokens = nextTokens)
                }
            )
        }
        _uiState.update {
            it.copy(
                cursorIndex = insertIdx + freshTokens.size,
                selectedTokenId = freshTokens.last().id,
                section = AppSection.ENGRAVER
            )
        }
        showNotice("Inserted ${freshTokens.size} neumes from \"${snippet.title}\" into Line ${lineIdx + 1}.")
    }

    fun deleteSnippet(snippetId: String) {
        _uiState.update { state ->
            val next = state.snippets.filterNot { it.id == snippetId }
            repository.saveSnippets(next)
            state.copy(snippets = next)
        }
    }

    // --- Google Drive Cloud Storage Operations ---

    fun openDriveDialog() {
        _uiState.update { it.copy(driveDialogOpen = true, driveError = null) }
        if (driveService.hasActiveToken()) {
            refreshDriveFiles()
        }
    }

    fun closeDriveDialog() {
        _uiState.update { it.copy(driveDialogOpen = false) }
    }

    fun consumePendingDriveConsentIntent() {
        _uiState.update { it.copy(pendingDriveConsentIntent = null) }
    }

    fun consumePendingDriveSignInIntent() {
        _uiState.update { it.copy(pendingDriveSignInIntent = null) }
    }

    fun connectGoogleDrive() {
        runWithDriveAccess(openDialogOnSuccess = false) { token ->
            syncAccountAndFiles(token)
        }
    }

    /**
     * Explicit Google Sign-In button flow using play-services-auth: launches the Google account
     * chooser & Drive OAuth consent prompt when no active token is cached.
     */
    fun signInWithGoogleDrive() {
        val existingToken = driveService.currentAccessToken()
        if (!existingToken.isNullOrBlank()) {
            connectGoogleDrive()
            return
        }
        pendingDriveAction = { token -> syncAccountAndFiles(token) }
        val signInIntent = driveService.createGoogleSignInIntent(getApplication())
        _uiState.update {
            it.copy(
                driveStatus = DriveSyncStatus.AUTHORIZING,
                driveBusy = false,
                driveError = null,
                pendingDriveSignInIntent = signInIntent
            )
        }
    }

    fun handleDriveSignInResult(resultCode: Int, resultData: Intent?) {
        if (resultCode == android.app.Activity.RESULT_CANCELED && resultData == null) {
            pendingDriveAction = null
            _uiState.update {
                it.copy(
                    driveStatus = DriveSyncStatus.SIGNED_OUT,
                    driveBusy = false,
                    driveError = null
                )
            }
            showNotice("Google Sign-In was cancelled.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(driveStatus = DriveSyncStatus.AUTHORIZING, driveBusy = true, driveError = null) }
            when (val outcome = driveService.completeSignInFromIntent(getApplication(), resultData)) {
                is DriveAuthOutcome.Authorized -> {
                    val queued = pendingDriveAction
                    pendingDriveAction = null
                    if (outcome.accountHint != null) {
                        _uiState.update { it.copy(driveAccount = outcome.accountHint) }
                    }
                    executeDriveWork(outcome.accessToken) { token ->
                        syncAccountAndFiles(token)
                        queued?.invoke(token)
                    }
                }
                is DriveAuthOutcome.NeedsSignInIntent -> {
                    _uiState.update {
                        it.copy(
                            driveStatus = DriveSyncStatus.AUTHORIZING,
                            driveBusy = false,
                            pendingDriveSignInIntent = outcome.intent
                        )
                    }
                }
                is DriveAuthOutcome.NeedsConsent -> {
                    _uiState.update {
                        it.copy(
                            driveStatus = DriveSyncStatus.AUTHORIZING,
                            driveBusy = false,
                            pendingDriveConsentIntent = outcome.pendingIntent
                        )
                    }
                }
                is DriveAuthOutcome.Error -> {
                    pendingDriveAction = null
                    _uiState.update {
                        it.copy(
                            driveStatus = DriveSyncStatus.ERROR,
                            driveBusy = false,
                            driveError = outcome.message
                        )
                    }
                    showNotice(outcome.message)
                }
            }
        }
    }

    fun handleDriveConsentResult(resultData: Intent?) {
        val outcome = driveService.completeAuthorizationFromIntent(getApplication(), resultData)
        when (outcome) {
            is DriveAuthOutcome.Authorized -> {
                val queued = pendingDriveAction
                pendingDriveAction = null
                if (outcome.accountHint != null) {
                    _uiState.update { it.copy(driveAccount = outcome.accountHint) }
                }
                viewModelScope.launch {
                    executeDriveWork(outcome.accessToken) { token ->
                        syncAccountAndFiles(token)
                        queued?.invoke(token)
                    }
                }
            }
            is DriveAuthOutcome.NeedsSignInIntent -> {
                _uiState.update {
                    it.copy(
                        driveStatus = DriveSyncStatus.AUTHORIZING,
                        driveBusy = false,
                        pendingDriveSignInIntent = outcome.intent
                    )
                }
            }
            is DriveAuthOutcome.Error -> {
                pendingDriveAction = null
                _uiState.update {
                    it.copy(
                        driveStatus = DriveSyncStatus.ERROR,
                        driveBusy = false,
                        driveError = outcome.message
                    )
                }
                showNotice(outcome.message)
            }
            is DriveAuthOutcome.NeedsConsent -> Unit
        }
    }

    fun signOutGoogleDrive() {
        pendingDriveAction = null
        viewModelScope.launch {
            driveService.signOut(getApplication())
        }
        _uiState.update {
            it.copy(
                driveStatus = DriveSyncStatus.SIGNED_OUT,
                driveAccount = null,
                driveFiles = emptyList(),
                driveBusy = false,
                driveError = null
            )
        }
        showNotice("Signed out of Google Drive.")
    }

    fun refreshDriveFiles() {
        runWithDriveAccess(openDialogOnSuccess = false) { token ->
            syncAccountAndFiles(token)
        }
    }

    fun savePieceToDrive(
        piece: ChantPiece = _uiState.value.activePiece,
        customFileName: String? = null,
        existingFileId: String? = null
    ) {
        runWithDriveAccess(openDialogOnSuccess = false) { token ->
            val saved = driveService.saveChant(
                accessToken = token,
                piece = piece,
                customFileName = customFileName,
                existingFileId = existingFileId
            )
            val files = driveService.listFiles(token)
            _uiState.update { it.copy(driveFiles = files) }
            showNotice("Saved \"${saved.title}\" to Google Drive (${GoogleDriveService.APP_FOLDER_NAME}).")
        }
    }

    fun saveActiveLineAsDriveSnippet(customTitle: String = "", notes: String = "") {
        val state = _uiState.value
        val lineIdx = state.safeLineIndex
        val line = state.activePiece.lines.getOrNull(lineIdx) ?: return
        if (line.tokens.isEmpty()) {
            showNotice("Add at least one neume to Line ${lineIdx + 1} before saving a snippet to Google Drive.")
            return
        }
        val title = customTitle.trim().ifBlank { "${state.activePiece.title} · Line ${lineIdx + 1}" }
        val snippet = SavedSnippet(
            id = MeinradEngine.createSnippetId(),
            title = title,
            clef = line.clef,
            bFlatKey = line.bFlatKey,
            mode = state.activePiece.mode,
            notes = notes.trim(),
            tokens = line.tokens.map { it.copy(id = MeinradEngine.createTokenId()) },
            updatedAt = Instant.now().toString()
        )
        // Also persist locally so it is available offline
        _uiState.update { curr ->
            val nextSnippets = listOf(snippet) + curr.snippets
            repository.saveSnippets(nextSnippets)
            curr.copy(snippets = nextSnippets)
        }
        saveSnippetToDrive(snippet)
    }

    fun saveSnippetToDrive(
        snippet: SavedSnippet,
        customFileName: String? = null,
        existingFileId: String? = null
    ) {
        runWithDriveAccess(openDialogOnSuccess = false) { token ->
            val saved = driveService.saveSnippet(
                accessToken = token,
                snippet = snippet,
                customFileName = customFileName,
                existingFileId = existingFileId
            )
            val files = driveService.listFiles(token)
            _uiState.update { it.copy(driveFiles = files) }
            showNotice("Saved snippet \"${saved.title}\" to Google Drive.")
        }
    }

    fun uploadActiveChantDocxToDrive(universalAndroidSafe: Boolean = false) {
        val piece = _uiState.value.activePiece
        val baseName = ChantExporter.slugify(piece.title)
        runWithDriveAccess(openDialogOnSuccess = false) { token ->
            val bytes = withContext(Dispatchers.Default) {
                if (universalAndroidSafe) {
                    val plate = ChantExporter.renderPieceToPng(getApplication(), piece, 2.5f)
                    ChantExporter.buildMeinradDocx(
                        piece = piece,
                        includeLyrics = true,
                        embedPngPlate = plate.pngBytes,
                        plateWidthPx = plate.width,
                        plateHeightPx = plate.height
                    )
                } else {
                    ChantExporter.buildMeinradDocx(piece, includeLyrics = true)
                }
            }
            val suffix = if (universalAndroidSafe) "-universal.docx" else "-meinrad.docx"
            val saved = driveService.uploadDocument(
                accessToken = token,
                fileName = "$baseName$suffix",
                mimeType = GoogleDriveService.DOCX_MIME_TYPE,
                contentBytes = bytes,
                title = piece.title,
                mode = piece.mode
            )
            val files = driveService.listFiles(token)
            _uiState.update { it.copy(driveFiles = files) }
            showNotice("Uploaded ${saved.name} to Google Drive.")
        }
    }

    fun loadChantFromDrive(file: DriveFileSummary) {
        runWithDriveAccess(openDialogOnSuccess = false) { token ->
            val loadedPiece = driveService.downloadChant(token, file.id)
            val freshPiece = loadedPiece.copy(id = MeinradEngine.createChantId())
            audioEngine.stopAll()
            clearSmartBuffers()
            undoStack.clear()
            redoStack.clear()
            val firstTokens = freshPiece.lines.firstOrNull()?.tokens.orEmpty()
            _uiState.update { state ->
                val nextPieces = listOf(freshPiece) + state.pieces
                repository.saveArchive(nextPieces)
                state.copy(
                    pieces = nextPieces,
                    activePieceId = freshPiece.id,
                    activeLineIndex = 0,
                    cursorIndex = firstTokens.size,
                    selectedTokenId = firstTokens.lastOrNull()?.id,
                    pendingPitches = emptyList(),
                    section = AppSection.ENGRAVER,
                    driveDialogOpen = false,
                    isPlaying = false,
                    isAuditioningTone = false,
                    playingTokenId = null,
                    canUndo = false,
                    canRedo = false
                )
            }
            showNotice("Loaded \"${freshPiece.title}\" from Google Drive.")
        }
    }

    fun loadSnippetFromDrive(file: DriveFileSummary, insertImmediately: Boolean) {
        runWithDriveAccess(openDialogOnSuccess = false) { token ->
            val snippet = driveService.downloadSnippet(
                accessToken = token,
                fileId = file.id,
                fallbackTitle = file.title.ifBlank { file.name }
            )
            _uiState.update { curr ->
                val nextSnippets = listOf(snippet) + curr.snippets
                repository.saveSnippets(nextSnippets)
                curr.copy(snippets = nextSnippets, driveDialogOpen = false)
            }
            if (insertImmediately) {
                insertSnippetIntoActiveLine(snippet)
            } else {
                showNotice("Saved Drive snippet \"${snippet.title}\" to your local Snippets Library.")
            }
        }
    }

    fun deleteFileFromDrive(file: DriveFileSummary) {
        runWithDriveAccess(openDialogOnSuccess = false) { token ->
            driveService.deleteFile(token, file.id)
            val files = driveService.listFiles(token)
            _uiState.update { it.copy(driveFiles = files) }
            showNotice("Deleted \"${file.title.ifBlank { file.name }}\" from Google Drive.")
        }
    }

    private fun runWithDriveAccess(
        openDialogOnSuccess: Boolean,
        action: suspend (String) -> Unit
    ) {
        val existingToken = driveService.currentAccessToken()
        if (!existingToken.isNullOrBlank()) {
            viewModelScope.launch {
                executeDriveWork(existingToken, action)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    driveStatus = DriveSyncStatus.AUTHORIZING,
                    driveBusy = true,
                    driveError = null
                )
            }
            when (val outcome = driveService.requestAuthorization(getApplication())) {
                is DriveAuthOutcome.Authorized -> {
                    if (outcome.accountHint != null) {
                        _uiState.update { it.copy(driveAccount = outcome.accountHint) }
                    }
                    executeDriveWork(outcome.accessToken) { token ->
                        syncAccountAndFiles(token)
                        action(token)
                        if (openDialogOnSuccess) {
                            _uiState.update { it.copy(driveDialogOpen = true) }
                        }
                    }
                }
                is DriveAuthOutcome.NeedsConsent -> {
                    pendingDriveAction = action
                    _uiState.update {
                        it.copy(
                            driveStatus = DriveSyncStatus.AUTHORIZING,
                            driveBusy = false,
                            pendingDriveConsentIntent = outcome.pendingIntent
                        )
                    }
                }
                is DriveAuthOutcome.NeedsSignInIntent -> {
                    pendingDriveAction = action
                    _uiState.update {
                        it.copy(
                            driveStatus = DriveSyncStatus.AUTHORIZING,
                            driveBusy = false,
                            pendingDriveSignInIntent = outcome.intent
                        )
                    }
                }
                is DriveAuthOutcome.Error -> {
                    pendingDriveAction = null
                    _uiState.update {
                        it.copy(
                            driveStatus = DriveSyncStatus.ERROR,
                            driveBusy = false,
                            driveError = outcome.message
                        )
                    }
                    showNotice(outcome.message)
                }
            }
        }
    }

    private suspend fun syncAccountAndFiles(token: String) {
        val account = runCatching { driveService.fetchAccountInfo(token) }.getOrNull()
        val files = driveService.listFiles(token)
        _uiState.update {
            it.copy(
                driveAccount = account ?: it.driveAccount ?: DriveAccountInfo("Google Drive Connected"),
                driveFiles = files,
                driveStatus = DriveSyncStatus.CONNECTED,
                driveError = null
            )
        }
    }

    private suspend fun executeDriveWork(
        token: String,
        work: suspend (String) -> Unit
    ) {
        _uiState.update { it.copy(driveBusy = true, driveStatus = DriveSyncStatus.SYNCING, driveError = null) }
        try {
            work(token)
            _uiState.update {
                it.copy(
                    driveBusy = false,
                    driveStatus = if (driveService.hasActiveToken()) DriveSyncStatus.CONNECTED else DriveSyncStatus.SIGNED_OUT
                )
            }
        } catch (expired: DriveAuthExpiredException) {
            _uiState.update {
                it.copy(
                    driveBusy = false,
                    driveStatus = DriveSyncStatus.SIGNED_OUT,
                    driveAccount = null,
                    driveError = expired.message
                )
            }
            showNotice(expired.message ?: "Google Drive session expired. Please reconnect.")
        } catch (e: Exception) {
            val msg = e.message?.takeIf { it.isNotBlank() } ?: "Google Drive operation failed."
            _uiState.update {
                it.copy(
                    driveBusy = false,
                    driveStatus = if (driveService.hasActiveToken()) DriveSyncStatus.CONNECTED else DriveSyncStatus.ERROR,
                    driveError = msg
                )
            }
            showNotice(msg)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stopAll()
        midiController.disconnect()
        driveService.clearSession()
        smartFlushJob?.cancel()
    }
}
