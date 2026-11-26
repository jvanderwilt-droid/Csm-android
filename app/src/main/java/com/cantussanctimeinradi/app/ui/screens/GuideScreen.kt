package com.cantussanctimeinradi.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
import com.cantussanctimeinradi.app.ui.theme.Hairline
import com.cantussanctimeinradi.app.ui.theme.IbmPlexMonoFontFamily
import com.cantussanctimeinradi.app.ui.theme.InkMuted
import com.cantussanctimeinradi.app.ui.theme.InkPrimary
import com.cantussanctimeinradi.app.ui.theme.InkSecondary
import com.cantussanctimeinradi.app.ui.theme.MeinradFontFamily
import com.cantussanctimeinradi.app.ui.theme.PaperCanvas
import com.cantussanctimeinradi.app.ui.theme.PaperFolio
import com.cantussanctimeinradi.app.ui.theme.Rubric

@Composable
fun GuideScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 860.dp)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "PRACTICAL REFERENCE MANUAL",
                    fontFamily = IbmPlexMonoFontFamily,
                    fontSize = 11.sp,
                    color = Rubric
                )
                Text(
                    text = "Engraving with the Saint Meinrad Font",
                    fontFamily = CormorantFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    color = InkPrimary
                )
                Text(
                    text = "Cantus Sancti Meinradi uses the authentic monastic Saint Meinrad font (v2021-05-09) developed by Saint Meinrad Archabbey. Every four-line staff, clef, compound neume, and rhythmic marking is composed from standard ASCII keystrokes and Unicode Private Use Area codepoints (U+EA00–U+ECCF).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            }

            // Live 12-Step Staff Scale Demonstration
            Surface(
                color = PaperFolio,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "The 12-Step Diatonic Staff Scale (C4 Clef)",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(PaperCanvas)
                            .border(1.dp, Hairline, RoundedCornerShape(6.dp))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Bvv=vasvdvfvgvhvjvkvlv;v]",
                            fontFamily = MeinradFontFamily,
                            fontSize = 54.sp,
                            lineHeight = 56.sp,
                            color = InkPrimary,
                            softWrap = false
                        )
                    }
                    Text(
                        text = "Meinrad sequence: Bvv=vasvdvfvgvhvjvkvlv;v]  (C3 ledger up to G4 above the 4th line)",
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 11.sp,
                        color = InkMuted
                    )
                }
            }

            GuideSectionCard(
                number = "01",
                title = "Fast Engraving & Solesmes Neumes",
                paragraphs = listOf(
                    "Choose one of 16 authentic Solesmes neumes in the Input Deck—from Punctum, Virga, and Podatus to Torculus, Porrectus, Quilisma, and Liquescents—then tap any of the 12 diatonic staff steps to engrave it immediately.",
                    "Switch between 1-Click Shape (builds canonical contours around your tapped pitch), Exact Pitches (collects each exact notehead for multi-note neumes), and Smart MIDI Flow (automatically detects Podatus, Clivis, Torculus, Porrectus, Climacus, Scandicus, and breath pauses from real-time MIDI playing)."
                )
            )

            GuideSectionCard(
                number = "02",
                title = "USB / Bluetooth MIDI & Solesmes Rhythmic Pulse",
                paragraphs = listOf(
                    "Tap Connect MIDI in the Engraver toolbar to bind any Android-compatible USB-C or Bluetooth MIDI keyboard. Use the Transpose stepper (-12 to +12 semitones) to align your keyboard register comfortably with C4, C3, C2, C1, F3, or F2 clefs.",
                    "Toggle Pulse Guides to display Solesmes binary/ternary compound rhythm groupings and ictus markers directly above every neume, and tap Play or Check Line to audition your chant with a warm portative-organ tone."
                )
            )

            GuideSectionCard(
                number = "03",
                title = "Auto-Sync Lyrics & Psalm Tone Typesetting",
                paragraphs = listOf(
                    "Under any active staff line, choose Auto-Sync to type Latin or English syllables continuously—spaces and hyphens commit the current syllable and advance automatically to the next neume—or use Bulk Line to paste a full hyphenated line at once.",
                    "Switch to Psalm Tone mode to pair your Antiphon with any of the 9 monastic psalm tone presets (Modes I–VIII and Tonus Peregrinus), audition the tone formula, and format hanging-indent liturgical verses with flex (†) and mediant (*) cues."
                )
            )

            GuideSectionCard(
                number = "04",
                title = "Publication Export & Word Processor Pasteboard",
                paragraphs = listOf(
                    "Tap Export in the top bar to generate editable Word (.docx) documents using the Saint Meinrad font, Universal Android-Safe (.docx) files with embedded 300-DPI engraved chant plates, standalone 300-DPI PNG plates, scalable Vector SVGs, or JSON archive backups.",
                    "Need raw keystrokes for Microsoft Word, LibreOffice, or InDesign? Switch to Doc Pasteboard to copy exact Meinrad strings, inspect Unicode codepoints, or append raw Meinrad characters directly onto any staff line."
                )
            )

            HorizontalDivider(color = Hairline)
            Text(
                text = "“Cantare amantis est.” — Saint Augustine",
                fontFamily = CormorantFontFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 18.sp,
                color = InkMuted,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GuideSectionCard(
    number: String,
    title: String,
    paragraphs: List<String>
) {
    Surface(
        color = PaperFolio,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = number,
                fontFamily = IbmPlexMonoFontFamily,
                fontSize = 11.sp,
                color = Rubric
            )
            Text(
                text = title,
                fontFamily = CormorantFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 23.sp,
                color = InkPrimary
            )
            paragraphs.forEach { para ->
                Text(
                    text = para,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            }
        }
    }
}
