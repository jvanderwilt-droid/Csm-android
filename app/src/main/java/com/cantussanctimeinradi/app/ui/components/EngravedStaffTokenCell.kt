package com.cantussanctimeinradi.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
import com.cantussanctimeinradi.app.ui.theme.IbmPlexMonoFontFamily
import com.cantussanctimeinradi.app.ui.theme.InkMuted
import com.cantussanctimeinradi.app.ui.theme.InkPrimary
import com.cantussanctimeinradi.app.ui.theme.MeinradFontFamily
import com.cantussanctimeinradi.app.ui.theme.Rubric
import kotlin.math.max
import kotlin.math.roundToInt

private const val CONTINUOUS_STAFF_FILL = "cccccccccccccccccccccccc"

/**
 * Shared Meinrad text style with includeFontPadding disabled so Clef, Tokens,
 * Staff Extensions, and Custos lock onto the exact same pixel baseline with zero seams.
 */
fun meinradStaffTextStyle(
    fontSize: TextUnit,
    color: Color = InkPrimary
): TextStyle = TextStyle(
    fontFamily = MeinradFontFamily,
    fontSize = fontSize,
    lineHeight = fontSize,
    color = color,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

fun chantLyricTextStyle(
    fontSize: TextUnit,
    color: Color = InkPrimary,
    fontWeight: FontWeight = FontWeight.Normal,
    fontStyle: FontStyle = FontStyle.Normal
): TextStyle = TextStyle(
    fontFamily = CormorantFontFamily,
    fontSize = fontSize,
    lineHeight = (fontSize.value * 1.22f).sp,
    color = color,
    fontWeight = fontWeight,
    fontStyle = fontStyle,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

/**
 * Pixel-accurate Gregorian chant token cell that guarantees:
 * 1. Continuous, unbroken 4-line Saint Meinrad staff lines across every token (zero white gaps).
 * 2. Predictable Solesmes lyric alignment centered cleanly under the neume's notehead core.
 * 3. Rhythmic pulse guides that never artificially widen or break the 4-line staff.
 */
@Composable
fun EngravedStaffTokenCell(
    token: ChantToken,
    lyricAnnotated: AnnotatedString,
    meinradSp: TextUnit,
    lyricSp: TextUnit,
    isSelected: Boolean,
    isPlaying: Boolean,
    isAutoSyncTarget: Boolean,
    cellBackground: Color,
    lyricColor: Color,
    lyricFontWeight: FontWeight = FontWeight.Normal,
    lyricFontStyle: FontStyle = FontStyle.Normal,
    showRhythmicGuides: Boolean = false,
    guideHasIctus: Boolean = false,
    guideCompactLabel: String = "",
    onClick: (() -> Unit)? = null
) {
    val encodedFull = remember(token) { MeinradEngine.encodeTokenToMeinrad(token) }
    val encodedCore = remember(token) { MeinradEngine.encodeTokenCoreToMeinrad(token) }

    val hasStaff = token.kind != NeumeKind.LITURGICAL &&
        !(token.kind == NeumeKind.DIVISION && token.division == DivisionType.FINALIS)

    val trimmedSyl = token.syllable.trim()
    val hasLyric = trimmedSyl.isNotEmpty()
    val isHyphenated = trimmedSyl.endsWith("-")

    val neumeStyle = meinradStaffTextStyle(
        fontSize = meinradSp,
        color = if (isPlaying) Rubric else InkPrimary
    )
    val staffFillStyle = meinradStaffTextStyle(
        fontSize = meinradSp,
        color = InkPrimary
    )
    val lyricStyle = chantLyricTextStyle(
        fontSize = lyricSp,
        color = lyricColor,
        fontWeight = lyricFontWeight,
        fontStyle = lyricFontStyle
    )

    val textMeasurer = rememberTextMeasurer()
    val coreWidthPx = remember(encodedCore, meinradSp) {
        textMeasurer.measure(
            text = encodedCore,
            style = neumeStyle,
            softWrap = false,
            maxLines = 1
        ).size.width
    }

    val clickableMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    val borderMod = if (isAutoSyncTarget) {
        Modifier.border(1.5.dp, Rubric, RoundedCornerShape(4.dp))
    } else {
        Modifier
    }

    Layout(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(cellBackground)
            .then(borderMod)
            .then(clickableMod),
        content = {
            // 0: Optional Rhythmic Pulse Guide (fixed compact height; never expands staff width)
            if (showRhythmicGuides) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.layoutId("guide")
                ) {
                    if (guideHasIctus) {
                        Text(
                            text = "│",
                            style = TextStyle(
                                fontFamily = IbmPlexMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                lineHeight = 12.sp,
                                color = Rubric,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            softWrap = false,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = guideCompactLabel.ifEmpty { " " },
                        style = TextStyle(
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 9.sp,
                            lineHeight = 12.sp,
                            color = if (isPlaying) Rubric else InkMuted,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        softWrap = false,
                        maxLines = 1
                    )
                }
            }

            // 1: Left staff extension fill (used only when syllable centers neume to the right of x=0)
            if (hasStaff) {
                Text(
                    text = CONTINUOUS_STAFF_FILL,
                    style = staffFillStyle,
                    softWrap = false,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .layoutId("staff_left")
                        .clipToBounds()
                )
            }

            // 2: Right staff extension fill (used only when syllable extends past neume right edge)
            if (hasStaff) {
                Text(
                    text = CONTINUOUS_STAFF_FILL,
                    style = staffFillStyle,
                    softWrap = false,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .layoutId("staff_right")
                        .clipToBounds()
                )
            }

            // 3: Main Meinrad Neume Glyph
            Text(
                text = encodedFull,
                style = neumeStyle,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.layoutId("neume")
            )

            // 4: Lyric Syllable Underlay
            Text(
                text = if (hasLyric) lyricAnnotated else AnnotatedString(" "),
                style = lyricStyle,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.layoutId("lyric")
            )

            // 5: Selection Underline
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .layoutId("selection_bar")
                        .height(2.dp)
                        .background(Rubric)
                )
            }
        }
    ) { measurables, _ ->
        val unconstrained = Constraints()

        val neumePlaceable = measurables.first { it.layoutId == "neume" }.measure(unconstrained)
        val lyricPlaceable = measurables.first { it.layoutId == "lyric" }.measure(unconstrained)
        val guidePlaceable = measurables.firstOrNull { it.layoutId == "guide" }?.measure(unconstrained)

        val guideSlotH = if (showRhythmicGuides) max(14.dp.roundToPx(), guidePlaceable?.height ?: 0) else 0
        val lyricGapPx = 4.dp.roundToPx()
        val bottomPadPx = 3.dp.roundToPx()

        val lyricWidth = if (hasLyric) lyricPlaceable.width else 0
        val lyricSidePadPx = when {
            !hasLyric -> 0
            isHyphenated -> 2.dp.roundToPx()
            else -> 6.dp.roundToPx()
        }
        val desiredLyricSlotW = if (hasLyric) lyricWidth + lyricSidePadPx else 0

        val neumeW = neumePlaceable.width
        val effectiveCoreW = coreWidthPx.coerceIn(1, neumeW.coerceAtLeast(1))
        val cellWidth = max(neumeW, desiredLyricSlotW).coerceAtLeast(1)

        // Compute horizontal placement:
        // - If neume is wide enough, neume stays at x=0 and lyric centers under the notehead core.
        // - If lyric is wider than neume, center neume core directly over the syllable center
        //   and seamlessly fill continuous 4-line Meinrad staff on both left and right edges.
        val neumeX: Int
        val lyricX: Int
        if (cellWidth > neumeW && hasLyric) {
            lyricX = if (isHyphenated) 1.dp.roundToPx() else 2.dp.roundToPx()
            val sylCenter = lyricX + lyricWidth / 2
            neumeX = (sylCenter - effectiveCoreW / 2).coerceIn(0, cellWidth - neumeW)
        } else {
            neumeX = 0
            lyricX = if (hasLyric) {
                ((effectiveCoreW - lyricWidth) / 2f).roundToInt()
                    .coerceIn(0, (cellWidth - lyricWidth).coerceAtLeast(0))
            } else {
                0
            }
        }

        val overlapPx = 1
        val leftFillW = if (hasStaff && neumeX > 0) (neumeX + overlapPx).coerceAtMost(cellWidth) else 0
        val rightFillStart = (neumeX + neumeW - overlapPx).coerceAtLeast(0)
        val rightFillW = if (hasStaff && neumeX + neumeW < cellWidth) {
            (cellWidth - rightFillStart).coerceAtLeast(0)
        } else {
            0
        }

        val staffLeftPlaceable = if (leftFillW > 0) {
            measurables.firstOrNull { it.layoutId == "staff_left" }
                ?.measure(Constraints.fixed(leftFillW, neumePlaceable.height))
        } else {
            null
        }
        val staffRightPlaceable = if (rightFillW > 0) {
            measurables.firstOrNull { it.layoutId == "staff_right" }
                ?.measure(Constraints.fixed(rightFillW, neumePlaceable.height))
        } else {
            null
        }
        val selectionBarPlaceable = measurables.firstOrNull { it.layoutId == "selection_bar" }
            ?.measure(Constraints.fixedWidth(cellWidth))

        val totalHeight = guideSlotH + neumePlaceable.height + lyricGapPx + lyricPlaceable.height + bottomPadPx

        layout(cellWidth, totalHeight) {
            // Draw staff extensions underneath the neume so the 4-line staff is 100% seamless
            staffLeftPlaceable?.place(x = 0, y = guideSlotH)
            staffRightPlaceable?.place(x = rightFillStart, y = guideSlotH)

            // Draw the neume glyph itself
            neumePlaceable.place(x = neumeX, y = guideSlotH)

            // Draw optional rhythmic guide centered above the notehead core
            if (guidePlaceable != null) {
                val guideX = (neumeX + (effectiveCoreW - guidePlaceable.width) / 2)
                    .coerceIn(0, (cellWidth - guidePlaceable.width).coerceAtLeast(0))
                guidePlaceable.place(x = guideX, y = 0)
            }

            // Draw lyric syllable directly underneath the neume
            lyricPlaceable.place(x = lyricX, y = guideSlotH + neumePlaceable.height + lyricGapPx)

            // Draw selection indicator bar at the bottom of the cell
            selectionBarPlaceable?.place(x = 0, y = totalHeight - selectionBarPlaceable.height)
        }
    }
}

/**
 * Helper composable for Clef prefix or Custos suffix so they match the exact
 * vertical baseline and top guide slot height of EngravedStaffTokenCell.
 */
@Composable
fun EngravedStaffBookend(
    meinradText: String,
    meinradSp: TextUnit,
    lyricSp: TextUnit,
    showRhythmicGuides: Boolean,
    guideLabel: String = "",
    onClick: (() -> Unit)? = null
) {
    val staffStyle = meinradStaffTextStyle(fontSize = meinradSp, color = InkPrimary)
    val lyricPlaceholderStyle = chantLyricTextStyle(fontSize = lyricSp, color = Color.Transparent)
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Layout(
        modifier = clickMod,
        content = {
            if (showRhythmicGuides) {
                Text(
                    text = guideLabel.ifEmpty { " " },
                    style = TextStyle(
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        color = Color(0xFFA8A29E),
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    softWrap = false,
                    maxLines = 1,
                    modifier = Modifier.layoutId("guide")
                )
            }
            Text(
                text = meinradText,
                style = staffStyle,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier
                    .layoutId("staff")
                    .drawWithContent {
                        clipRect { this@drawWithContent.drawContent() }
                    }
            )
            Text(
                text = " ",
                style = lyricPlaceholderStyle,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.layoutId("lyric")
            )
        }
    ) { measurables, _ ->
        val unconstrained = Constraints()
        val staffPlaceable = measurables.first { it.layoutId == "staff" }.measure(unconstrained)
        val lyricPlaceable = measurables.first { it.layoutId == "lyric" }.measure(unconstrained)
        val guidePlaceable = measurables.firstOrNull { it.layoutId == "guide" }?.measure(unconstrained)

        val guideSlotH = if (showRhythmicGuides) max(14.dp.roundToPx(), guidePlaceable?.height ?: 0) else 0
        val lyricGapPx = 4.dp.roundToPx()
        val bottomPadPx = 3.dp.roundToPx()
        val width = staffPlaceable.width
        val height = guideSlotH + staffPlaceable.height + lyricGapPx + lyricPlaceable.height + bottomPadPx

        layout(width, height) {
            guidePlaceable?.place(x = 0, y = 0)
            staffPlaceable.place(x = 0, y = guideSlotH)
            lyricPlaceable.place(x = 0, y = guideSlotH + staffPlaceable.height + lyricGapPx)
        }
    }
}

/**
 * Crisp vertical rubric insertion caret aligned to the exact 4-line staff baseline,
 * showing precisely where the next neume will be inserted and where Backspace/Delete act.
 */
@Composable
fun StaffInsertionCaret(
    meinradSp: TextUnit,
    lyricSp: TextUnit,
    showRhythmicGuides: Boolean
) {
    val staffStyle = meinradStaffTextStyle(fontSize = meinradSp, color = InkPrimary)
    val lyricPlaceholderStyle = chantLyricTextStyle(fontSize = lyricSp, color = Color.Transparent)

    Layout(
        content = {
            if (showRhythmicGuides) {
                Text(
                    text = " ",
                    style = TextStyle(
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        color = Color.Transparent,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    softWrap = false,
                    maxLines = 1,
                    modifier = Modifier.layoutId("guide")
                )
            }
            Text(
                text = "b",
                style = staffStyle,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.layoutId("staff_bridge")
            )
            Box(
                modifier = Modifier
                    .layoutId("caret_bar")
                    .background(Rubric, RoundedCornerShape(1.5.dp))
            )
            Text(
                text = " ",
                style = lyricPlaceholderStyle,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.layoutId("lyric")
            )
        }
    ) { measurables, _ ->
        val unconstrained = Constraints()
        val staffPlaceable = measurables.first { it.layoutId == "staff_bridge" }.measure(unconstrained)
        val lyricPlaceable = measurables.first { it.layoutId == "lyric" }.measure(unconstrained)
        val guidePlaceable = measurables.firstOrNull { it.layoutId == "guide" }?.measure(unconstrained)

        val guideSlotH = if (showRhythmicGuides) max(14.dp.roundToPx(), guidePlaceable?.height ?: 0) else 0
        val lyricGapPx = 4.dp.roundToPx()
        val bottomPadPx = 3.dp.roundToPx()
        val caretW = 3.dp.roundToPx().coerceAtLeast(2)
        val caretH = (staffPlaceable.height - 4.dp.roundToPx()).coerceAtLeast(16)
        val caretPlaceable = measurables.first { it.layoutId == "caret_bar" }
            .measure(Constraints.fixed(caretW, caretH))

        val width = max(staffPlaceable.width, caretW + 2.dp.roundToPx())
        val height = guideSlotH + staffPlaceable.height + lyricGapPx + lyricPlaceable.height + bottomPadPx

        layout(width, height) {
            staffPlaceable.place(x = 0, y = guideSlotH)
            caretPlaceable.place(
                x = (width - caretW) / 2,
                y = guideSlotH + (staffPlaceable.height - caretH) / 2
            )
            lyricPlaceable.place(x = 0, y = guideSlotH + staffPlaceable.height + lyricGapPx)
        }
    }
}
