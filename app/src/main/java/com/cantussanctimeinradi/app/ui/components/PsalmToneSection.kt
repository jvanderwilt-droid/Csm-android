package com.cantussanctimeinradi.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cantussanctimeinradi.app.data.PsalmTones
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.PsalmToneData
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
import com.cantussanctimeinradi.app.ui.theme.ForestSuccess
import com.cantussanctimeinradi.app.ui.theme.Hairline
import com.cantussanctimeinradi.app.ui.theme.HairlineStrong
import com.cantussanctimeinradi.app.ui.theme.IbmPlexMonoFontFamily
import com.cantussanctimeinradi.app.ui.theme.InkPrimary
import com.cantussanctimeinradi.app.ui.theme.InkSecondary
import com.cantussanctimeinradi.app.ui.theme.InkMuted
import com.cantussanctimeinradi.app.ui.theme.MeinradFontFamily
import com.cantussanctimeinradi.app.ui.theme.PaperCanvas
import com.cantussanctimeinradi.app.ui.theme.PaperFolio
import com.cantussanctimeinradi.app.ui.theme.PaperSurface
import com.cantussanctimeinradi.app.ui.theme.Rubric
import com.cantussanctimeinradi.app.ui.theme.RubricTint

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PsalmToneSection(
    psalmTone: PsalmToneData,
    antiphonTitle: String,
    playingTokenId: String?,
    isAuditioningTone: Boolean,
    zoomScale: Float,
    onUpdatePsalmTone: ((PsalmToneData) -> PsalmToneData) -> Unit,
    onSelectPreset: (String) -> Unit,
    onAuditionTone: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var viewMode by remember { mutableStateOf("edit") }
    var presetMenuOpen by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    val activePreset = PsalmTones.PRESETS.firstOrNull { it.id == psalmTone.tonePresetId }
        ?: PsalmTones.PRESETS.first()
    val toneLine = psalmTone.toneLine
    val meinradSp = (54f * zoomScale).sp
    val labelSp = (13f * zoomScale.coerceAtLeast(0.85f)).sp
    val clefPrefix = MeinradEngine.clefPrefixForLine(toneLine)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .testTag("psalm_tone_section"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HorizontalDivider(color = Hairline)

        // 1. Psalm Tone Formula Staff Card
        Surface(
            color = PaperCanvas,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Hairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Psalm Tone",
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = Rubric
                    )

                    Box {
                        OutlinedButton(
                            onClick = { presetMenuOpen = true },
                            border = BorderStroke(1.dp, HairlineStrong),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("psalm_tone_preset_button")
                        ) {
                            Text(
                                text = activePreset.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = InkPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = presetMenuOpen,
                            onDismissRequest = { presetMenuOpen = false }
                        ) {
                            PsalmTones.PRESETS.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.label) },
                                    onClick = {
                                        presetMenuOpen = false
                                        onSelectPreset(preset.id)
                                    }
                                )
                            }
                        }
                    }

                    Text(
                        text = "Clef ${toneLine.clef.label} · Tenor ${activePreset.tenorLabel}",
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 11.sp,
                        color = InkMuted
                    )

                    OutlinedButton(
                        onClick = onAuditionTone,
                        border = BorderStroke(1.dp, if (isAuditioningTone) Rubric else HairlineStrong),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("audition_psalm_tone_button")
                    ) {
                        Icon(
                            imageVector = if (isAuditioningTone) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            contentDescription = "Audition psalm tone",
                            tint = if (isAuditioningTone) Rubric else InkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isAuditioningTone) "Stop Tone" else "Audition Tone",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isAuditioningTone) Rubric else InkPrimary
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val raw = MeinradEngine.encodeLineToMeinrad(toneLine)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Psalm Tone", raw))
                            copied = true
                            onNotify("Copied Psalm Tone Meinrad string to clipboard.")
                        },
                        border = BorderStroke(1.dp, HairlineStrong),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = "Copy psalm tone",
                            tint = if (copied) ForestSuccess else InkSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (copied) "Copied" else "Copy Tone",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Engraved 4-line Meinrad Psalm Tone Staff
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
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
                            fontSize = labelSp
                        )
                    }

                    toneLine.tokens.forEach { token ->
                        val encoded = MeinradEngine.encodeTokenToMeinrad(token)
                        val isPlayingTok = token.id == playingTokenId
                        val isAsterisk = token.syllable == "*"
                        val hasStaff = !(token.kind == NeumeKind.DIVISION && token.division == DivisionType.FINALIS)

                        Column(
                            modifier = Modifier
                                .background(if (isPlayingTok) RubricTint else PaperCanvas)
                        ) {
                            Box {
                                if (hasStaff) {
                                    Text(
                                        text = "ccc",
                                        fontFamily = MeinradFontFamily,
                                        fontSize = meinradSp,
                                        lineHeight = meinradSp,
                                        color = InkPrimary.copy(alpha = 0.01f),
                                        softWrap = false
                                    )
                                }
                                Text(
                                    text = encoded,
                                    fontFamily = MeinradFontFamily,
                                    fontSize = meinradSp,
                                    lineHeight = meinradSp,
                                    color = if (isPlayingTok) Rubric else InkPrimary,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = token.syllable.ifEmpty { " " },
                                fontFamily = CormorantFontFamily,
                                fontSize = labelSp,
                                fontStyle = if (isAsterisk) FontStyle.Normal else FontStyle.Italic,
                                fontWeight = if (isAsterisk || isPlayingTok) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isAsterisk || isPlayingTok) Rubric else InkSecondary,
                                modifier = Modifier.padding(top = 4.dp, end = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Indented, Single-Spaced Lyric-Only Psalm Text Entry Mode
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = psalmTone.psalmTitle,
                onValueChange = { title -> onUpdatePsalmTone { it.copy(psalmTitle = title) } },
                label = { Text("Psalm Heading") },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = CormorantFontFamily,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Rubric,
                    unfocusedBorderColor = Hairline,
                    focusedContainerColor = PaperFolio,
                    unfocusedContainerColor = PaperCanvas
                ),
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(PaperSurface)
                        .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                        .padding(2.dp)
                ) {
                    TextButton(
                        onClick = { viewMode = "edit" },
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (viewMode == "edit") PaperFolio else PaperSurface)
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = InkPrimary)
                        Spacer(Modifier.width(4.dp))
                        Text("Lyric Entry", style = MaterialTheme.typography.labelMedium, color = InkPrimary)
                    }
                    TextButton(
                        onClick = { viewMode = "preview" },
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (viewMode == "preview") PaperFolio else PaperSurface)
                            .testTag("psalm_liturgical_view_tab")
                    ) {
                        Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(14.dp), tint = InkPrimary)
                        Spacer(Modifier.width(4.dp))
                        Text("Liturgical View", style = MaterialTheme.typography.labelMedium, color = InkPrimary)
                    }
                }

                if (viewMode == "edit") {
                    OutlinedButton(
                        onClick = { onUpdatePsalmTone { it.copy(psalmText = it.psalmText + " * ") } },
                        border = BorderStroke(1.dp, HairlineStrong)
                    ) {
                        Text("Insert *", fontFamily = CormorantFontFamily, fontWeight = FontWeight.Bold, color = Rubric)
                    }
                    OutlinedButton(
                        onClick = { onUpdatePsalmTone { it.copy(psalmText = it.psalmText + " † ") } },
                        border = BorderStroke(1.dp, HairlineStrong)
                    ) {
                        Text("Insert †", fontFamily = CormorantFontFamily, fontWeight = FontWeight.Bold, color = Rubric)
                    }
                    OutlinedButton(
                        onClick = {
                            val trimmed = psalmTone.psalmText.trimEnd()
                            val count = trimmed.lines().count { it.isNotBlank() }
                            val doxology = "${count + 1}. Gloria Patri, et Filio, * et Spiritui Sancto.\n" +
                                "${count + 2}. Sicut erat in principio, et nunc, et semper, * et in sæcula sæculorum. Amen."
                            onUpdatePsalmTone {
                                it.copy(psalmText = if (trimmed.isNotEmpty()) "$trimmed\n$doxology" else doxology)
                            }
                        },
                        border = BorderStroke(1.dp, HairlineStrong)
                    ) {
                        Text("+ Gloria Patri", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = psalmTone.repeatAntiphonRubric,
                        onCheckedChange = { checked ->
                            onUpdatePsalmTone { it.copy(repeatAntiphonRubric = checked) }
                        },
                        colors = CheckboxDefaults.colors(checkedColor = Rubric)
                    )
                    Text("Repeat Ant. cue", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                }
            }

            if (viewMode == "edit") {
                OutlinedTextField(
                    value = psalmTone.psalmText,
                    onValueChange = { txt -> onUpdatePsalmTone { it.copy(psalmText = txt) } },
                    minLines = 6,
                    textStyle = TextStyle(
                        fontFamily = CormorantFontFamily,
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                        color = InkPrimary
                    ),
                    placeholder = {
                        Text("1. Enter psalm verse first half, * and second half.")
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Rubric,
                        unfocusedBorderColor = Hairline,
                        focusedContainerColor = PaperFolio,
                        unfocusedContainerColor = PaperCanvas
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("psalm_lyric_textarea")
                )
            } else {
                val parsed = remember(psalmTone.psalmText) { PsalmTones.parsePsalmVerses(psalmTone.psalmText) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    parsed.forEach { verse ->
                        if (verse.isBlank) {
                            Spacer(Modifier.height(6.dp))
                        } else {
                            val annotated = buildAnnotatedString {
                                if (verse.verseNumber != null) {
                                    withStyle(SpanStyle(color = Rubric, fontWeight = FontWeight.SemiBold)) {
                                        append("${verse.verseNumber} ")
                                    }
                                }
                                verse.text.forEach { ch ->
                                    if (ch == '*' || ch == '†') {
                                        withStyle(SpanStyle(color = Rubric, fontWeight = FontWeight.SemiBold)) {
                                            append(ch)
                                        }
                                    } else {
                                        append(ch)
                                    }
                                }
                            }
                            Text(
                                text = annotated,
                                fontFamily = CormorantFontFamily,
                                fontSize = 18.sp,
                                lineHeight = 24.sp,
                                color = InkPrimary
                            )
                        }
                    }
                }
            }

            if (psalmTone.repeatAntiphonRubric) {
                Text(
                    text = "Ant. ${antiphonTitle.ifBlank { "Repeat Antiphon" }}",
                    fontFamily = CormorantFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 15.sp,
                    color = Rubric,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
    }
}
