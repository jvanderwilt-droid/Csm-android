package com.cantussanctimeinradi.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.LastPage
import androidx.compose.material.icons.outlined.Remove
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.AccidentalType
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.EntryModifiers
import com.cantussanctimeinradi.app.model.EntryStyle
import com.cantussanctimeinradi.app.model.LiturgicalSignType
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.RecentMidiPitch
import com.cantussanctimeinradi.app.model.SpacerSize
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
import com.cantussanctimeinradi.app.ui.theme.Hairline
import com.cantussanctimeinradi.app.ui.theme.HairlineDeep
import com.cantussanctimeinradi.app.ui.theme.HairlineStrong
import com.cantussanctimeinradi.app.ui.theme.IbmPlexMonoFontFamily
import com.cantussanctimeinradi.app.ui.theme.InkMuted
import com.cantussanctimeinradi.app.ui.theme.InkPrimary
import com.cantussanctimeinradi.app.ui.theme.InkSecondary
import com.cantussanctimeinradi.app.ui.theme.MeinradFontFamily
import com.cantussanctimeinradi.app.ui.theme.PaperCanvas
import com.cantussanctimeinradi.app.ui.theme.PaperFolio
import com.cantussanctimeinradi.app.ui.theme.PaperSurface
import com.cantussanctimeinradi.app.ui.theme.Rubric
import com.cantussanctimeinradi.app.ui.theme.RubricTint

private data class NeumeButtonDef(val kind: NeumeKind, val label: String, val preview: String)

private val NEUME_BUTTONS = listOf(
    NeumeButtonDef(NeumeKind.PUNCTUM, "Punctum", "vgv"),
    NeumeButtonDef(NeumeKind.PODATUS, "Podatus", "vFTv"),
    NeumeButtonDef(NeumeKind.CLIVIS, "Clivis", "vygv"),
    NeumeButtonDef(NeumeKind.TORCULUS, "Torculus", "vfygv"),
    NeumeButtonDef(NeumeKind.PORRECTUS, "Porrectus", "v\uEC76\uEAD6Yv"),
    NeumeButtonDef(NeumeKind.CLIMACUS, "Climacus", "v6z%b\$v"),
    NeumeButtonDef(NeumeKind.SCANDICUS, "Scandicus", "vfGYv"),
    NeumeButtonDef(NeumeKind.VIRGA, "Virga", "v6v"),
    NeumeButtonDef(NeumeKind.RHOMBUS, "Rhombus", "v%v"),
    NeumeButtonDef(NeumeKind.QUILISMA, "Quilisma", "v\uEA95vhv"),
    NeumeButtonDef(NeumeKind.ORISCUS, "Oriscus", "v\uEB85v"),
    NeumeButtonDef(NeumeKind.APOSTROPHA, "Apostropha", "v\uEB95v"),
    NeumeButtonDef(NeumeKind.BISTROPHA, "Bistropha", "v\uEB96b\uEB96v"),
    NeumeButtonDef(NeumeKind.EPIPHONUS, "Epiphonus", "v\uEB54\uEB45v"),
    NeumeButtonDef(NeumeKind.CEPHALICUS, "Cephalicus", "v\uEB65\uEB72vv"),
    NeumeButtonDef(NeumeKind.RECITING, "Tenor", "v\uEAB6v")
)

private val SWITCHABLE_NEUME_KINDS = listOf(
    NeumeKind.PUNCTUM,
    NeumeKind.PODATUS,
    NeumeKind.CLIVIS,
    NeumeKind.TORCULUS,
    NeumeKind.PORRECTUS,
    NeumeKind.CLIMACUS,
    NeumeKind.SCANDICUS,
    NeumeKind.VIRGA,
    NeumeKind.RHOMBUS,
    NeumeKind.QUILISMA,
    NeumeKind.ORISCUS,
    NeumeKind.APOSTROPHA,
    NeumeKind.BISTROPHA,
    NeumeKind.TRISTROPHA,
    NeumeKind.BIVIRGA,
    NeumeKind.EPIPHONUS,
    NeumeKind.CEPHALICUS,
    NeumeKind.RECITING
)

private data class DivisionButtonDef(val type: DivisionType, val label: String, val sample: String)

private val DIVISIONS = listOf(
    DivisionButtonDef(DivisionType.VIRGULA, "Breath", "v\\v"),
    DivisionButtonDef(DivisionType.MINIMA, "Quarter", "v[v"),
    DivisionButtonDef(DivisionType.MINOR, "Half", "v{v"),
    DivisionButtonDef(DivisionType.MAIOR, "Full", "v]v"),
    DivisionButtonDef(DivisionType.FINALIS, "Double", "v}v"),
    DivisionButtonDef(DivisionType.COMMA, "Comma", "v\uEBF5v")
)

private val GAP_OPTIONS = listOf(
    0.0 to "0",
    0.25 to "¼",
    0.5 to "½",
    1.0 to "1",
    1.5 to "1½",
    2.0 to "2",
    3.0 to "3"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChantInputDeck(
    activeLine: ChantLine,
    activeNeume: NeumeKind,
    entryStyle: EntryStyle,
    modifiers: EntryModifiers,
    pendingPitches: List<Int>,
    lastMidiPitch: RecentMidiPitch?,
    cursorIndex: Int,
    selectedToken: ChantToken?,
    selectedTokenIndex: Int,
    totalTokensInLine: Int,
    onSelectNeume: (NeumeKind) -> Unit,
    onChangeEntryStyle: (EntryStyle) -> Unit,
    onToggleMora: () -> Unit,
    onToggleEpisema: () -> Unit,
    onToggleIctus: () -> Unit,
    onToggleAccidental: (AccidentalType?) -> Unit,
    onPitchInput: (Int) -> Unit,
    onClearPending: () -> Unit,
    onCompletePendingAsOneStep: () -> Unit,
    onInsertDivision: (DivisionType) -> Unit,
    onInsertSpacer: (SpacerSize) -> Unit,
    onInsertLiturgical: (LiturgicalSignType) -> Unit,
    onMoveCursor: (Int) -> Unit,
    onMoveCursorToStart: () -> Unit,
    onMoveCursorToEnd: () -> Unit,
    onBackspace: () -> Unit,
    onDeleteForward: () -> Unit,
    onUpdateSelectedToken: ((ChantToken) -> ChantToken) -> Unit,
    onChangeSelectedTokenKind: (NeumeKind) -> Unit,
    onNudgeSelectedPitch: (Int) -> Unit,
    onNudgeSelectedNotePitch: (Int, Int) -> Unit,
    onDeleteSelectedToken: () -> Unit
) {
    val needed = if (entryStyle == EntryStyle.MULTI) {
        MeinradEngine.requiredNotesForNeume(activeNeume)
    } else {
        1
    }

    val safeCursor = cursorIndex.coerceIn(0, totalTokensInLine)
    val canBackspace = pendingPitches.isNotEmpty() || safeCursor > 0
    val canDeleteForward = pendingPitches.isNotEmpty() || safeCursor < totalTokensInLine

    Surface(
        color = PaperSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Hairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chant_input_deck")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section 0: Cursor Movement, Backspace & Delete Strip (also mirrors Left/Right/Backspace/Delete keys)
            Surface(
                color = PaperFolio,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, HairlineStrong),
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onMoveCursorToStart,
                            enabled = safeCursor > 0,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("cursor_start_button")
                        ) {
                            Icon(
                                Icons.Outlined.FirstPage,
                                contentDescription = stringResource(R.string.cd_cursor_start),
                                tint = if (safeCursor > 0) InkPrimary else InkMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMoveCursor(-1) },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("cursor_left_button")
                        ) {
                            Icon(
                                Icons.Outlined.ChevronLeft,
                                contentDescription = stringResource(R.string.cd_cursor_left),
                                tint = InkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = if (safeCursor == 0) "Start/$totalTokensInLine" else "Pos $safeCursor/$totalTokensInLine",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Rubric,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = { onMoveCursor(1) },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("cursor_right_button")
                        ) {
                            Icon(
                                Icons.Outlined.ChevronRight,
                                contentDescription = stringResource(R.string.cd_cursor_right),
                                tint = InkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onMoveCursorToEnd,
                            enabled = safeCursor < totalTokensInLine,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("cursor_end_button")
                        ) {
                            Icon(
                                Icons.Outlined.LastPage,
                                contentDescription = stringResource(R.string.cd_cursor_end),
                                tint = if (safeCursor < totalTokensInLine) InkPrimary else InkMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onBackspace,
                            enabled = canBackspace,
                            border = BorderStroke(
                                1.dp,
                                if (canBackspace) Rubric.copy(alpha = 0.65f) else Hairline
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("cursor_backspace_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Backspace,
                                contentDescription = stringResource(R.string.cd_backspace),
                                tint = if (canBackspace) Rubric else InkMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Backspace",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (canBackspace) Rubric else InkMuted.copy(alpha = 0.4f)
                            )
                        }

                        OutlinedButton(
                            onClick = onDeleteForward,
                            enabled = canDeleteForward,
                            border = BorderStroke(
                                1.dp,
                                if (canDeleteForward) HairlineDeep else Hairline
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("cursor_delete_button")
                        ) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.cd_delete_forward),
                                tint = if (canDeleteForward) InkPrimary else InkMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Del",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (canDeleteForward) InkPrimary else InkMuted.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }

            // Section 1: Solesmes Neumes + Entry Style Switch
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Solesmes Neumes",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(PaperCanvas)
                        .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                        .padding(2.dp)
                ) {
                    EntryStyle.entries.forEach { style ->
                        val active = entryStyle == style
                        val bg = when {
                            active && style == EntryStyle.SMART_MIDI -> Rubric
                            active -> InkPrimary
                            else -> PaperCanvas
                        }
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) PaperFolio else InkSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(bg)
                                .clickable { onChangeEntryStyle(style) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("entry_style_${style.name.lowercase()}")
                        )
                    }
                }
            }

            // 16 Neume Grid (4 columns)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NEUME_BUTTONS.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { btn ->
                            val isActive = activeNeume == btn.kind
                            Surface(
                                color = if (isActive) PaperFolio else PaperCanvas,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (isActive) Rubric else Hairline),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectNeume(btn.kind) }
                                    .testTag("neume_btn_${btn.kind.name.lowercase()}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = btn.preview,
                                        fontFamily = MeinradFontFamily,
                                        fontSize = 34.sp,
                                        lineHeight = 36.sp,
                                        color = if (isActive) Rubric else InkPrimary,
                                        softWrap = false
                                    )
                                    Text(
                                        text = btn.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 11.sp,
                                        color = if (isActive) Rubric else InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Hairline)

            // Section 2: Breathing Marks, Divisions, Spacers & Liturgical Signs
            Text(
                text = "Breathing Marks & Divisions",
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DIVISIONS.forEach { div ->
                    Surface(
                        color = PaperCanvas,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, Hairline),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onInsertDivision(div.type) }
                            .testTag("division_btn_${div.type.name.lowercase()}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp)
                        ) {
                            Text(
                                text = div.sample,
                                fontFamily = MeinradFontFamily,
                                fontSize = 30.sp,
                                lineHeight = 32.sp,
                                color = InkPrimary,
                                softWrap = false
                            )
                            Text(
                                text = div.label,
                                fontSize = 10.sp,
                                color = InkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Staff:", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                    listOf(SpacerSize.QUARTER, SpacerSize.ONE, SpacerSize.THREE).forEach { sp ->
                        Surface(
                            color = PaperCanvas,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, HairlineStrong),
                            modifier = Modifier.clickable { onInsertSpacer(sp) }
                        ) {
                            Text(
                                text = "+${sp.label}",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 11.sp,
                                color = InkPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LiturgicalSignType.entries.forEach { sign ->
                        Surface(
                            color = PaperCanvas,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, HairlineStrong),
                            modifier = Modifier.clickable { onInsertLiturgical(sign) }
                        ) {
                            Text(
                                text = sign.glyph,
                                fontFamily = CormorantFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Rubric,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Hairline)

            // Section 3: Staff Pitch Input Rail & Modifiers
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Staff Pitch Input (${activeLine.clef.label} Clef)",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
                Text(
                    text = when {
                        entryStyle == EntryStyle.SMART_MIDI ->
                            "Play connected notes (<360ms) to auto-form Podatus, Clivis, Torculus, or Porrectus; pause (>1.1s on MIDI) for breath marks."
                        entryStyle == EntryStyle.MULTI && needed > 1 ->
                            "Exact / Chord (${pendingPitches.size}/$needed): play $needed MIDI keys together or tap $needed pitches in sequence to define ${MeinradEngine.getNeumeDisplayName(activeNeume)} (any interval up to 11th)."
                        else ->
                            "Tap a staff step or play MIDI to insert ${MeinradEngine.getNeumeDisplayName(activeNeume)} at cursor · ←/→ arrows & Backspace/Delete supported"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )

                if (pendingPitches.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val buffered = pendingPitches.joinToString(" → ") { p ->
                            MeinradEngine.getStaffPitchLabel(p, activeLine.clef, activeLine.bFlatKey).pitchName
                        }
                        Text(
                            text = "Buffered (${pendingPitches.size}/$needed): $buffered",
                            style = MaterialTheme.typography.labelMedium,
                            color = Rubric,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        if (entryStyle == EntryStyle.MULTI && needed > 1) {
                            OutlinedButton(
                                onClick = onCompletePendingAsOneStep,
                                border = BorderStroke(1.dp, HairlineStrong),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("complete_pending_one_step_button")
                            ) {
                                Text("1-Step", style = MaterialTheme.typography.labelMedium, color = InkPrimary)
                            }
                        }
                        TextButton(
                            onClick = onClearPending,
                            modifier = Modifier.testTag("clear_pending_pitches_button")
                        ) {
                            Text("Clear", color = Rubric)
                        }
                    }
                }

                // Pre-entry Solesmes Modifiers
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Next:", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                    ModifierToggleChip("Mora Dot", modifiers.mora, onToggleMora)
                    ModifierToggleChip("Episema", modifiers.episema, onToggleEpisema)
                    ModifierToggleChip("Ictus", modifiers.ictus, onToggleIctus)
                    ModifierToggleChip("Flat ♭", modifiers.accidental == AccidentalType.FLAT) {
                        onToggleAccidental(AccidentalType.FLAT)
                    }
                    ModifierToggleChip("Natural ♮", modifiers.accidental == AccidentalType.NATURAL) {
                        onToggleAccidental(AccidentalType.NATURAL)
                    }
                }

                // 12-Step Interactive Staff Pitch Rail (2 rows of 6)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..11).chunked(6).forEach { rowPositions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowPositions.forEach { pos ->
                                val info = MeinradEngine.getStaffPitchLabel(pos, activeLine.clef, activeLine.bFlatKey)
                                val isRecentMidi = lastMidiPitch?.pos == pos
                                val isBuffered = pendingPitches.contains(pos)
                                val isStaffLine = pos in 2..8 && info.isLine
                                val isLedger = pos == 0 || pos >= 10

                                val bg = when {
                                    isRecentMidi -> Rubric
                                    isBuffered -> RubricTint
                                    isStaffLine -> PaperFolio
                                    else -> PaperCanvas
                                }
                                val border = when {
                                    isRecentMidi || isBuffered -> Rubric
                                    isStaffLine -> HairlineDeep
                                    else -> Hairline
                                }
                                val fg = if (isRecentMidi) PaperFolio else InkPrimary
                                val subFg = if (isRecentMidi) PaperFolio.copy(alpha = 0.85f) else InkMuted

                                Surface(
                                    color = bg,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onPitchInput(pos) }
                                        .testTag("pitch_step_$pos")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp)
                                    ) {
                                        Text(
                                            text = if (isLedger) "Ledg" else if (isStaffLine) "L${pos / 2}" else "Sp",
                                            fontFamily = IbmPlexMonoFontFamily,
                                            fontSize = 9.sp,
                                            color = subFg
                                        )
                                        Text(
                                            text = info.pitchName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = fg
                                        )
                                        Text(
                                            text = info.solfege,
                                            fontSize = 10.sp,
                                            color = subFg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Hairline)

            // Section 4: Selected Token & Lyric Underlay Inspector
            if (selectedToken != null) {
                var gapMenuOpen by remember { mutableStateOf(false) }
                var kindMenuOpen by remember { mutableStateOf(false) }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = selectedToken.syllable,
                            onValueChange = { syl -> onUpdateSelectedToken { it.copy(syllable = syl) } },
                            label = { Text("Syllable (#${selectedTokenIndex + 1}/$totalTokensInLine)") },
                            placeholder = { Text("e.g. le- or vi") },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = CormorantFontFamily, fontSize = 17.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Rubric,
                                unfocusedBorderColor = HairlineStrong,
                                focusedContainerColor = PaperFolio,
                                unfocusedContainerColor = PaperFolio
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("token_syllable_input")
                        )
                    }

                    Text(
                        text = "${MeinradEngine.getNeumeDisplayName(selectedToken.kind)} · " +
                            MeinradEngine.formatCodepoints(MeinradEngine.encodeTokenToMeinrad(selectedToken)).take(36),
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 11.sp,
                        color = InkMuted
                    )

                    // Individual note pitch adjusters for multi-note neumes (edit any interval combination directly)
                    if (selectedToken.pitches.size >= 2) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            selectedToken.pitches.forEachIndexed { noteIdx, pitchPos ->
                                val label = MeinradEngine.getStaffPitchLabel(
                                    pitchPos,
                                    activeLine.clef,
                                    activeLine.bFlatKey
                                ).pitchName
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(PaperFolio)
                                        .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = "N${noteIdx + 1}: $label",
                                        fontFamily = IbmPlexMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = InkPrimary,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    IconButton(
                                        onClick = { onNudgeSelectedNotePitch(noteIdx, -1) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Outlined.Remove, contentDescription = "Lower note ${noteIdx + 1}", modifier = Modifier.size(14.dp))
                                    }
                                    IconButton(
                                        onClick = { onNudgeSelectedNotePitch(noteIdx, 1) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Raise note ${noteIdx + 1}", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (selectedToken.pitches.isNotEmpty()) {
                            // Neume Kind Switcher
                            Box {
                                OutlinedButton(
                                    onClick = { kindMenuOpen = true },
                                    border = BorderStroke(1.dp, HairlineStrong),
                                    modifier = Modifier.testTag("change_selected_kind_button")
                                ) {
                                    Text(
                                        text = "${MeinradEngine.getNeumeDisplayName(selectedToken.kind).substringBefore(" (")} ▾",
                                        color = InkPrimary,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                DropdownMenu(expanded = kindMenuOpen, onDismissRequest = { kindMenuOpen = false }) {
                                    SWITCHABLE_NEUME_KINDS.forEach { k ->
                                        DropdownMenuItem(
                                            text = { Text(MeinradEngine.getNeumeDisplayName(k)) },
                                            onClick = {
                                                kindMenuOpen = false
                                                onChangeSelectedTokenKind(k)
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { onNudgeSelectedPitch(1) },
                                border = BorderStroke(1.dp, HairlineStrong)
                            ) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = stringResource(R.string.cd_pitch_up), modifier = Modifier.size(15.dp), tint = InkPrimary)
                                Spacer(Modifier.width(3.dp))
                                Text("Pitch", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onNudgeSelectedPitch(-1) },
                                border = BorderStroke(1.dp, HairlineStrong)
                            ) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = stringResource(R.string.cd_pitch_down), modifier = Modifier.size(15.dp), tint = InkPrimary)
                                Spacer(Modifier.width(3.dp))
                                Text("Pitch", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                            }

                            ModifierToggleChip("Mora", selectedToken.mora == true) {
                                onUpdateSelectedToken { it.copy(mora = !(it.mora == true)) }
                            }
                            ModifierToggleChip("Episema", selectedToken.episema == true) {
                                onUpdateSelectedToken { it.copy(episema = !(it.episema == true)) }
                            }
                            ModifierToggleChip("Ictus", selectedToken.ictus == true) {
                                onUpdateSelectedToken { it.copy(ictus = !(it.ictus == true)) }
                            }
                        }

                        Box {
                            val currentGapLabel = GAP_OPTIONS.firstOrNull {
                                it.first == (selectedToken.trailingSpace ?: 1.0)
                            }?.second ?: "1"
                            OutlinedButton(
                                onClick = { gapMenuOpen = true },
                                border = BorderStroke(1.dp, HairlineStrong)
                            ) {
                                Text("Gap $currentGapLabel ▾", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                            }
                            DropdownMenu(expanded = gapMenuOpen, onDismissRequest = { gapMenuOpen = false }) {
                                GAP_OPTIONS.forEach { (value, label) ->
                                    DropdownMenuItem(
                                        text = { Text("Gap $label") },
                                        onClick = {
                                            gapMenuOpen = false
                                            onUpdateSelectedToken { it.copy(trailingSpace = value) }
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onDeleteSelectedToken,
                            border = BorderStroke(1.dp, Rubric.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("delete_selected_token_button")
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.cd_delete_token), tint = Rubric, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = Rubric, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            } else {
                Text(
                    text = if (totalTokensInLine == 0) {
                        "Tap a pitch above or play MIDI to engrave your first neume."
                    } else {
                        "Cursor at start of line. Insert a neume here, press → to move right, or press Del to erase the first neume."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )
            }
        }
    }
}

@Composable
private fun ModifierToggleChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) Rubric else PaperCanvas,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (active) Rubric else HairlineStrong),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) PaperFolio else InkPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
