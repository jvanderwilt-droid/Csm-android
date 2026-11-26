package com.cantussanctimeinradi.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.data.GlyphCatalog
import com.cantussanctimeinradi.app.data.RefMarkEffect
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
import com.cantussanctimeinradi.app.ui.theme.Hairline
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

private val PITCH_STEPS = listOf(2, 3, 4, 5, 6, 7, 8, 9)

@Composable
fun NeumeReferenceDialog(
    clef: ClefType,
    bFlatKey: Boolean,
    activeLineIndex: Int,
    hasSelectedToken: Boolean,
    onClose: () -> Unit,
    onInsertToken: (ChantToken) -> Unit,
    onApplyMark: (RefMarkEffect) -> Unit
) {
    var activeTab by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }
    var anchorPos by remember { mutableIntStateOf(5) }

    val filtered = remember(activeTab, search) {
        val q = search.trim().lowercase()
        GlyphCatalog.REFERENCE_ITEMS.filter { item ->
            (activeTab == "All" || item.tab == activeTab) &&
                (q.isEmpty() ||
                    item.name.lowercase().contains(q) ||
                    item.latinSubtitle.lowercase().contains(q) ||
                    item.hint.lowercase().contains(q))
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
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .testTag("neume_reference_dialog")
        ) {
            Column {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PaperFolio)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Interactive Reference · Line ${activeLineIndex + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Rubric
                        )
                        Text(
                            text = "Neumes, Quilismas & Special Marks",
                            fontFamily = CormorantFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 22.sp,
                            color = InkPrimary
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close))
                    }
                }

                HorizontalDivider(color = Hairline)

                // Anchor Pitch + Search + Tabs
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PaperSurface)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Anchor (${clef.label}):",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        PITCH_STEPS.forEach { pos ->
                            val lbl = MeinradEngine.getStaffPitchLabel(pos, clef, bFlatKey)
                            val active = anchorPos == pos
                            Surface(
                                color = if (active) Rubric else PaperFolio,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, if (active) Rubric else HairlineStrong),
                                modifier = Modifier.clickable { anchorPos = pos }
                            ) {
                                Text(
                                    text = lbl.pitchName,
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = if (active) PaperFolio else InkPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        placeholder = { Text("Search quilisma, mora, podatus...") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Rubric,
                            unfocusedBorderColor = HairlineStrong,
                            focusedContainerColor = PaperFolio,
                            unfocusedContainerColor = PaperFolio
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlyphCatalog.REF_TABS.forEach { tab ->
                            val active = activeTab == tab
                            Surface(
                                color = if (active) InkPrimary else PaperFolio,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (active) InkPrimary else Hairline),
                                modifier = Modifier.clickable { activeTab = tab }
                            ) {
                                Text(
                                    text = tab,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) PaperFolio else InkSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = Hairline)

                // Grid of clickable reference cards
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 148.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(12.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Surface(
                            color = PaperFolio,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Hairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    item.buildToken?.invoke(anchorPos)?.let(onInsertToken)
                                    item.markEffect?.let(onApplyMark)
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.hint,
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = InkMuted
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(PaperCanvas)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = item.sample,
                                        fontFamily = MeinradFontFamily,
                                        fontSize = 38.sp,
                                        lineHeight = 40.sp,
                                        color = InkPrimary,
                                        softWrap = false
                                    )
                                }
                                Text(
                                    text = item.latinSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = Hairline)
                Text(
                    text = if (hasSelectedToken) {
                        "Tap any neume to insert into Line ${activeLineIndex + 1}; Special Marks apply to selected neume."
                    } else {
                        "Tap any neume to insert into Line ${activeLineIndex + 1}; Special Marks arm for your next note."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PaperFolio)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}
