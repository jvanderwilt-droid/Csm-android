package com.cantussanctimeinradi.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cantussanctimeinradi.app.data.ChantRepository
import com.cantussanctimeinradi.app.data.PsalmTones
import com.cantussanctimeinradi.app.data.RefMarkEffect
import com.cantussanctimeinradi.app.engine.AndroidMidiController
import com.cantussanctimeinradi.app.engine.ChantAudioEngine
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.engine.MidiSequenceEngine
import com.cantussanctimeinradi.app.engine.TimedMidiNote
import com.cantussanctimeinradi.app.model.AccidentalType
import com.cantussanctimeinradi.app.model.AppSection
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DivisionType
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    val activeLineIndex: Int = 0,
    val selectedTokenId: String? = null,
    val activeNeume: NeumeKind = NeumeKind.PUNCTUM,
    val entryStyle: EntryStyle = EntryStyle.AUTO,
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
    val midiTranspose: Int = 0,
    val lastMidiPitch: RecentMidiPitch? = null,
    val noticeMessage: String? = null
) {
    val activePiece: ChantPiece
        get() = pieces.firstOrNull { it.id == activePieceId } ?: pieces.first()

    val safeLineIndex: Int
        get() = activeLineIndex.coerceIn(0, (activePiece.lines.size - 1).coerceAtLeast(0))

    val activeLine: ChantLine
        get() = activePiece.lines[safeLineIndex]

    val selectedTokenIndex: Int
        get() = activeLine.tokens.indexOfFirst { it.id == selectedTokenId }

    val selectedToken: ChantToken?
        get() = activeLine.tokens.getOrNull(selectedTokenIndex)
}

class ChantViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ChantRepository(application)
    private val audioEngine = ChantAudioEngine()
    private val midiController = AndroidMidiController(application)

    private val undoStack = ArrayDeque<ChantPiece>()
    private val redoStack = ArrayDeque<ChantPiece>()

    private val smartCluster = mutableListOf<TimedMidiNote>()
    private var smartFlushJob: Job? = null
    private var lastMidiTimeMs: Long? = null
    private var noticeJob: Job? = null
    private var midiHighlightJob: Job? = null

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<ChantUiState> = _uiState.asStateFlow()

    private fun createInitialState(): ChantUiState {
        val loaded = repository.loadArchive()
        val snippets = repository.loadSnippets()
        return ChantUiState(
            pieces = loaded,
            snippets = snippets,
            activePieceId = loaded.first().id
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
        _uiState.update { it.copy(activeNeume = kind, pendingPitches = emptyList()) }
    }

    fun changeEntryStyle(style: EntryStyle) {
        smartFlushJob?.cancel()
        smartCluster.clear()
        _uiState.update { it.copy(entryStyle = style, pendingPitches = emptyList()) }
    }

    fun clearPendingPitches() {
        smartFlushJob?.cancel()
        smartCluster.clear()
        _uiState.update { it.copy(pendingPitches = emptyList()) }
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
            state.copy(
                pieces = nextPieces,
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
            state.copy(
                pieces = nextPieces,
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
            state.copy(
                pieces = nextPieces,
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

    fun selectLine(lineIndex: Int) {
        _uiState.update { state ->
            val safe = lineIndex.coerceIn(0, (state.activePiece.lines.size - 1).coerceAtLeast(0))
            state.copy(activeLineIndex = safe)
        }
    }

    fun selectToken(lineIndex: Int, tokenId: String) {
        _uiState.update { state ->
            val safe = lineIndex.coerceIn(0, (state.activePiece.lines.size - 1).coerceAtLeast(0))
            state.copy(activeLineIndex = safe, selectedTokenId = tokenId)
        }
    }

    fun stepSelection(delta: Int) {
        val state = _uiState.value
        val tokens = state.activeLine.tokens
        if (tokens.isEmpty()) return
        val currIdx = if (state.selectedTokenIndex >= 0) state.selectedTokenIndex else 0
        val nextIdx = (currIdx + delta).coerceIn(0, tokens.lastIndex)
        _uiState.update { it.copy(selectedTokenId = tokens[nextIdx].id) }
    }

    fun insertTokenIntoActiveLine(newToken: ChantToken) {
        val state = _uiState.value
        val lineIdx = state.safeLineIndex
        val selId = state.selectedTokenId
        commitPieceUpdate { curr ->
            val nextLines = curr.lines.mapIndexed { i, line ->
                if (i != lineIdx) return@mapIndexed line
                val selIdx = line.tokens.indexOfFirst { it.id == selId }
                val nextTokens = line.tokens.toMutableList()
                if (selIdx >= 0) {
                    nextTokens.add(selIdx + 1, newToken)
                } else {
                    nextTokens.add(newToken)
                }
                line.copy(tokens = nextTokens)
            }
            curr.copy(lines = nextLines)
        }
        _uiState.update { it.copy(selectedTokenId = newToken.id) }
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
        commitPieceUpdate { curr ->
            curr.copy(
                lines = curr.lines.mapIndexed { i, line ->
                    if (i == lineIndex) line.copy(tokens = line.tokens + tok) else line
                }
            )
        }
        _uiState.update { it.copy(activeLineIndex = lineIndex, selectedTokenId = tok.id) }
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
        val batch = smartCluster.toList()
        if (batch.isEmpty()) return
        smartCluster.clear()
        val state = _uiState.value
        _uiState.update { it.copy(pendingPitches = emptyList()) }

        val token = MidiSequenceEngine.classifyMidiClusterToToken(
            notes = batch,
            clef = state.activeLine.clef,
            transposeSemitones = state.midiTranspose
        ) ?: return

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

    private fun enqueueSmartMidiNote(midi: Int) {
        val now = System.currentTimeMillis()
        val state = _uiState.value

        if (smartCluster.isEmpty() && lastMidiTimeMs != null) {
            val gapMs = now - lastMidiTimeMs!!
            val autoDiv = MidiSequenceEngine.detectBreathDivisionForGap(gapMs)
            val lastTok = state.activeLine.tokens.lastOrNull()
            if (autoDiv != null && lastTok != null && lastTok.kind != NeumeKind.DIVISION) {
                insertDivision(autoDiv)
            }
        }

        lastMidiTimeMs = now
        smartCluster.add(TimedMidiNote(midi, now))
        val bufferedPositions = smartCluster.map {
            MeinradEngine.midiToStaffPos(it.midi, state.activeLine.clef, state.midiTranspose).pos
        }
        _uiState.update { it.copy(pendingPitches = bufferedPositions) }

        smartFlushJob?.cancel()
        if (smartCluster.size >= 4) {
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
        rawMidiOverride: Int? = null
    ) {
        val state = _uiState.value
        val mods = state.modifiers
        val accToUse = explicitAccidental ?: mods.accidental
        val midiNote = rawMidiOverride ?: MeinradEngine.staffPosToMidi(
            pos = pos,
            clef = state.activeLine.clef,
            bFlat = state.activeLine.bFlatKey,
            accidental = accToUse
        )
        audioEngine.playMidiNote(midiNote, 0.34)

        if (state.entryStyle == EntryStyle.SMART_MIDI) {
            enqueueSmartMidiNote(midiNote)
            return
        }

        val needed = if (state.entryStyle == EntryStyle.MULTI) {
            MeinradEngine.requiredNotesForNeume(state.activeNeume)
        } else {
            1
        }

        if (needed == 1) {
            val pitches = if (state.entryStyle == EntryStyle.AUTO) {
                MeinradEngine.buildDefaultShapePitches(state.activeNeume, pos)
            } else {
                listOf(pos)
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

        val nextBuffer = state.pendingPitches + pos
        if (nextBuffer.size < needed) {
            _uiState.update { it.copy(pendingPitches = nextBuffer) }
            return
        }

        val token = ChantToken(
            id = MeinradEngine.createTokenId(),
            kind = state.activeNeume,
            pitches = nextBuffer,
            mora = if (mods.mora) true else null,
            episema = if (mods.episema) true else null,
            ictus = if (mods.ictus) true else null,
            accidental = accToUse,
            trailingSpace = 1.0
        )
        _uiState.update { it.copy(pendingPitches = emptyList(), modifiers = EntryModifiers()) }
        insertTokenIntoActiveLine(token)
    }

    fun toggleMidiConnection() {
        val status = _uiState.value.midiStatus
        if (status == MidiConnectionStatus.CONNECTED || status == MidiConnectionStatus.NO_DEVICES) {
            midiController.disconnect()
            _uiState.update {
                it.copy(midiStatus = MidiConnectionStatus.IDLE, midiDevices = emptyList())
            }
            return
        }
        midiController.connect(
            onNoteOn = { midiNote, _ ->
                val state = _uiState.value
                val mapped = MeinradEngine.midiToStaffPos(
                    midiNote,
                    state.activeLine.clef,
                    state.midiTranspose
                )
                _uiState.update {
                    it.copy(lastMidiPitch = RecentMidiPitch(mapped.pos, mapped.pitchName, midiNote))
                }
                handlePitchInput(mapped.pos, mapped.accidental, midiNote)
                midiHighlightJob?.cancel()
                midiHighlightJob = viewModelScope.launch {
                    delay(450L)
                    _uiState.update { curr ->
                        if (curr.lastMidiPitch?.midi == midiNote) curr.copy(lastMidiPitch = null) else curr
                    }
                }
            },
            onStatusChanged = { devices, nextStatus ->
                _uiState.update { it.copy(midiDevices = devices, midiStatus = nextStatus) }
                when (nextStatus) {
                    MidiConnectionStatus.CONNECTED ->
                        showNotice("MIDI connected: ${devices.firstOrNull()?.name ?: "Keyboard"}")
                    MidiConnectionStatus.NO_DEVICES ->
                        showNotice("MIDI active — connect a USB or Bluetooth MIDI keyboard to play.")
                    MidiConnectionStatus.UNSUPPORTED ->
                        showNotice("This device does not expose Android MIDI hardware.")
                    MidiConnectionStatus.IDLE -> Unit
                }
            }
        )
    }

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
        _uiState.update { it.copy(activeLineIndex = nextIdx, selectedTokenId = null) }
    }

    fun deleteLine(lineIndex: Int) {
        val state = _uiState.value
        if (state.activePiece.lines.size <= 1) return
        commitPieceUpdate { curr ->
            curr.copy(lines = curr.lines.filterIndexed { i, _ -> i != lineIndex })
        }
        _uiState.update {
            it.copy(
                activeLineIndex = (lineIndex - 1).coerceAtLeast(0),
                selectedTokenId = null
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

    fun nudgeSelectedPitch(delta: Int) {
        val state = _uiState.value
        val selected = state.selectedToken ?: return
        if (selected.pitches.isEmpty()) return
        val nudged = selected.pitches.map { MeinradEngine.clampPos(it + delta) }
        updateSelectedToken { it.copy(pitches = nudged) }
        val midi = MeinradEngine.staffPosToMidi(nudged.first(), state.activeLine.clef, state.activeLine.bFlatKey)
        audioEngine.playMidiNote(midi, 0.25)
    }

    fun deleteSelectedToken() {
        val state = _uiState.value
        val selId = state.selectedTokenId ?: return
        val lineIdx = state.safeLineIndex
        val tokens = state.activeLine.tokens
        val idx = tokens.indexOfFirst { it.id == selId }
        val nextSel = tokens.getOrNull(idx - 1)?.id ?: tokens.getOrNull(idx + 1)?.id
        commitPieceUpdate { curr ->
            curr.copy(
                lines = curr.lines.mapIndexed { i, line ->
                    if (i != lineIdx) line
                    else line.copy(tokens = line.tokens.filterNot { it.id == selId })
                }
            )
        }
        _uiState.update { it.copy(selectedTokenId = nextSel) }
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
            _uiState.update {
                it.copy(activeLineIndex = target.lineIdx, selectedTokenId = target.tokenId)
            }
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
            _uiState.update {
                it.copy(activeLineIndex = next.lineIdx, selectedTokenId = next.tokenId)
            }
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
            _uiState.update { it.copy(activeLineIndex = targetLine, selectedTokenId = targetId) }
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
        _uiState.update { it.copy(activeLineIndex = cursorLine, selectedTokenId = cursorTokId) }
    }

    // --- Archive & Snippets Operations ---

    fun createBlankChant() {
        audioEngine.stopAll()
        val fresh = repository.createBlankChant()
        undoStack.clear()
        redoStack.clear()
        _uiState.update { state ->
            val nextPieces = listOf(fresh) + state.pieces
            repository.saveArchive(nextPieces)
            state.copy(
                pieces = nextPieces,
                activePieceId = fresh.id,
                activeLineIndex = 0,
                selectedTokenId = fresh.lines.first().tokens.firstOrNull()?.id,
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
        undoStack.clear()
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                activePieceId = id,
                activeLineIndex = 0,
                selectedTokenId = null,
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
            curr.copy(
                pieces = remaining,
                activePieceId = nextActive,
                activeLineIndex = 0,
                selectedTokenId = null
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
        val selId = state.selectedTokenId
        commitPieceUpdate { curr ->
            curr.copy(
                lines = curr.lines.mapIndexed { i, line ->
                    if (i != lineIdx) return@mapIndexed line
                    val selIdx = line.tokens.indexOfFirst { it.id == selId }
                    val nextTokens = line.tokens.toMutableList()
                    if (selIdx >= 0) {
                        nextTokens.addAll(selIdx + 1, freshTokens)
                    } else {
                        nextTokens.addAll(freshTokens)
                    }
                    line.copy(tokens = nextTokens)
                }
            )
        }
        _uiState.update {
            it.copy(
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

    override fun onCleared() {
        super.onCleared()
        audioEngine.stopAll()
        midiController.disconnect()
        smartFlushJob?.cancel()
    }
}
