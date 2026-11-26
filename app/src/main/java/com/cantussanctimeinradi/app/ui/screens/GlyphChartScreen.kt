package com.cantussanctimeinradi.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.data.GlyphCatalog
import com.cantussanctimeinradi.app.data.GlyphCatalogEntry
import com.cantussanctimeinradi.app.model.AppSection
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
import com.cantussanctimeinradi.app.ui.theme.Rubric
import com.cantussanctimeinradi.app.viewmodel.ChantUiState
import com.cantussanctimeinradi.app.viewmodel.ChantViewModel

@Composable
fun GlyphChartScreen(
    uiState: ChantUiState,
    viewModel: ChantViewModel
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }

    val filtered = remember(selectedCategory, search) {
        val q = search.trim().lowercase()
        GlyphCatalog.ENTRIES.filter { entry ->
            (selectedCategory == "All" || entry.category == selectedCategory) &&
                (q.isEmpty() ||
                    entry.name.lowercase().contains(q) ||
                    entry.description.lowercase().contains(q) ||
                    entry.keyboardKeys.lowercase().contains(q) ||
                    entry.unicodeRange.lowercase().contains(q))
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 960.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Saint Meinrad Glyph Chart",
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 30.sp,
                        color = InkPrimary
                    )
                    Text(
                        text = "Complete Solesmes neume, clef, division, rhythmic mark, and Private Use Area (U+EA00–U+ECCF) catalog. Tap Insert to engrave any glyph into Line ${uiState.safeLineIndex + 1}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.cd_search), modifier = Modifier.size(18.dp))
                        },
                        placeholder = { Text("Search neumes, keystrokes, or Unicode ranges...") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Rubric,
                            unfocusedBorderColor = HairlineStrong,
                            focusedContainerColor = PaperFolio,
                            unfocusedContainerColor = PaperFolio
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("glyph_chart_search")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlyphCatalog.CHART_CATEGORIES.forEach { cat ->
                            val active = selectedCategory == cat
                            Surface(
                                color = if (active) InkPrimary else PaperFolio,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (active) InkPrimary else Hairline),
                                modifier = Modifier.clickable { selectedCategory = cat }
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) PaperFolio else InkSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            items(filtered, key = { it.id }) { entry ->
                GlyphCatalogCard(
                    entry = entry,
                    onInsert = {
                        viewModel.insertTokenIntoActiveLine(entry.buildToken())
                        viewModel.showNotice("Inserted ${entry.name} into Line ${uiState.safeLineIndex + 1}.")
                        viewModel.selectSection(AppSection.ENGRAVER)
                    }
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun GlyphCatalogCard(
    entry: GlyphCatalogEntry,
    onInsert: () -> Unit
) {
    Surface(
        color = PaperFolio,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Hairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("glyph_entry_${entry.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(96.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PaperCanvas)
                    .border(1.dp, Hairline, RoundedCornerShape(6.dp))
            ) {
                Text(
                    text = entry.meinradSample,
                    fontFamily = MeinradFontFamily,
                    fontSize = 42.sp,
                    lineHeight = 44.sp,
                    color = InkPrimary,
                    softWrap = false
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = entry.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = Rubric
                )
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Text(
                    text = entry.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Text(
                    text = "Keys: ${entry.keyboardKeys}  ·  ${entry.unicodeRange}",
                    fontFamily = IbmPlexMonoFontFamily,
                    fontSize = 10.sp,
                    color = InkMuted
                )
            }

            Button(
                onClick = onInsert,
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                shape = RoundedCornerShape(6.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(3.dp))
                Text("Insert", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
