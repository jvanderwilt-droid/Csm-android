package com.cantussanctimeinradi.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.DriveSyncStatus
import com.cantussanctimeinradi.app.model.SavedSnippet
import com.cantussanctimeinradi.app.ui.components.DriveFileRowCard
import com.cantussanctimeinradi.app.ui.components.GoogleAccountBadge
import com.cantussanctimeinradi.app.ui.components.GoogleSignInButton
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
import com.cantussanctimeinradi.app.ui.theme.ForestSuccess
import com.cantussanctimeinradi.app.ui.theme.ForestTint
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
import com.cantussanctimeinradi.app.ui.theme.RubricTint
import com.cantussanctimeinradi.app.viewmodel.ChantUiState
import com.cantussanctimeinradi.app.viewmodel.ChantViewModel

private val ARCHIVE_CATEGORIES = listOf("All", "Introit", "Antiphon", "Kyriale", "Hymn", "Other")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchiveScreen(
    uiState: ChantUiState,
    viewModel: ChantViewModel
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf("local") }
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text != null) {
                viewModel.showNotice(viewModel.importJsonText(text))
            } else {
                viewModel.showNotice("Could not read selected file.")
            }
        }
    }

    val filteredPieces = remember(uiState.pieces, search, category) {
        val q = search.trim().lowercase()
        uiState.pieces.filter { piece ->
            val catMatch = when (category) {
                "All" -> true
                "Other" -> piece.liturgicalType !in listOf("Introit", "Antiphon", "Kyriale", "Hymn")
                else -> piece.liturgicalType.equals(category, ignoreCase = true)
            }
            val searchMatch = q.isEmpty() ||
                piece.title.lowercase().contains(q) ||
                piece.sourceRef.lowercase().contains(q) ||
                piece.mode.lowercase().contains(q) ||
                piece.lines.any { l -> l.tokens.any { it.syllable.lowercase().contains(q) } }
            catMatch && searchMatch
        }
    }

    val filteredSnippets = remember(uiState.snippets, search) {
        val q = search.trim().lowercase()
        uiState.snippets.filter { s ->
            q.isEmpty() ||
                s.title.lowercase().contains(q) ||
                s.notes.lowercase().contains(q) ||
                s.mode.lowercase().contains(q)
        }
    }

    val filteredDriveFiles = remember(uiState.driveFiles, search) {
        val q = search.trim().lowercase()
        uiState.driveFiles.filter { f ->
            q.isEmpty() ||
                f.title.lowercase().contains(q) ||
                f.name.lowercase().contains(q) ||
                f.mode.lowercase().contains(q) ||
                f.notes.lowercase().contains(q)
        }
    }

    val isDriveConnected = uiState.driveStatus == DriveSyncStatus.CONNECTED ||
        (uiState.driveStatus == DriveSyncStatus.SYNCING && uiState.driveAccount != null)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 960.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Scriptorium Archive",
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 30.sp,
                        color = InkPrimary
                    )
                    Text(
                        text = "Manage engraved chants on this device, sync directly with Google Drive, or insert reusable neume phrases into your active score.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )

                    // Local Chants / Neume Snippets / Google Drive Tabs
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(8.dp))
                            .background(PaperSurface)
                            .border(1.dp, HairlineStrong, RoundedCornerShape(8.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ArchiveTabButton(
                            label = "Local (${uiState.pieces.size})",
                            active = activeTab == "local",
                            onClick = { activeTab = "local" },
                            modifier = Modifier.testTag("archive_tab_local")
                        )
                        ArchiveTabButton(
                            label = "Snippets (${uiState.snippets.size})",
                            active = activeTab == "snippets",
                            onClick = { activeTab = "snippets" },
                            modifier = Modifier.testTag("archive_tab_snippets")
                        )
                        ArchiveTabButton(
                            label = if (isDriveConnected) "Google Drive (${uiState.driveFiles.size})" else "Google Drive",
                            active = activeTab == "drive",
                            onClick = { activeTab = "drive" },
                            modifier = Modifier.testTag("archive_tab_drive")
                        )
                    }

                    // Search + Action Bar
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.cd_search), modifier = Modifier.size(18.dp))
                        },
                        placeholder = {
                            Text(
                                when (activeTab) {
                                    "local" -> "Search chants, modes, lyrics..."
                                    "snippets" -> "Search saved neume snippets..."
                                    else -> "Search Google Drive chants and snippets..."
                                }
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Rubric,
                            unfocusedBorderColor = HairlineStrong,
                            focusedContainerColor = PaperFolio,
                            unfocusedContainerColor = PaperFolio
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("archive_search_input")
                    )

                    if (activeTab == "local") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.createBlankChant() },
                                colors = ButtonDefaults.buttonColors(containerColor = Rubric),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("archive_new_chant_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(stringResource(R.string.action_new_chant))
                            }

                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                border = BorderStroke(1.dp, HairlineStrong),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("archive_import_json_button")
                            ) {
                                Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Import JSON", color = InkPrimary)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ARCHIVE_CATEGORIES.forEach { cat ->
                                val selected = category == cat
                                Surface(
                                    color = if (selected) InkPrimary else PaperFolio,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, if (selected) InkPrimary else Hairline),
                                    modifier = Modifier.clickable { category = cat }
                                ) {
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) PaperFolio else InkSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    } else if (activeTab == "snippets") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.saveLineAsSnippet(uiState.safeLineIndex) },
                                border = BorderStroke(1.dp, Rubric),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("save_active_line_snippet_button")
                            ) {
                                Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, tint = Rubric, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Save Active Line ${uiState.safeLineIndex + 1} Locally",
                                    color = Rubric
                                )
                            }
                            Button(
                                onClick = { viewModel.saveActiveLineAsDriveSnippet() },
                                enabled = !uiState.driveBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = Rubric),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("save_active_line_drive_snippet_button")
                            ) {
                                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Line ${uiState.safeLineIndex + 1} to Drive")
                            }
                        }
                    } else {
                        Surface(
                            color = if (isDriveConnected) ForestTint else PaperFolio,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isDriveConnected) ForestSuccess else HairlineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isDriveConnected && uiState.driveAccount != null) {
                                        GoogleAccountBadge(
                                            account = uiState.driveAccount,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = if (isDriveConnected) Icons.Outlined.CloudDone else Icons.Outlined.CloudUpload,
                                                contentDescription = null,
                                                tint = if (isDriveConnected) ForestSuccess else Rubric,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Google Drive Cloud Storage",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = InkPrimary
                                                )
                                                Text(
                                                    text = "Sign in with Google to save, load, and manage chants and neume snippets in Google Drive.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = InkSecondary
                                                )
                                            }
                                        }
                                    }
                                    if (uiState.driveBusy && isDriveConnected) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = Rubric,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!isDriveConnected) {
                                        GoogleSignInButton(
                                            onClick = viewModel::signInWithGoogleDrive,
                                            loading = uiState.driveBusy || uiState.driveStatus == DriveSyncStatus.AUTHORIZING,
                                            label = "Sign in with Google"
                                        )
                                    } else {
                                        Button(
                                            onClick = { viewModel.savePieceToDrive(uiState.activePiece) },
                                            enabled = !uiState.driveBusy,
                                            colors = ButtonDefaults.buttonColors(containerColor = Rubric),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Save Active Chant")
                                        }
                                        OutlinedButton(
                                            onClick = viewModel::refreshDriveFiles,
                                            enabled = !uiState.driveBusy,
                                            border = BorderStroke(1.dp, ForestSuccess.copy(alpha = 0.5f)),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.cd_refresh_drive), tint = ForestSuccess, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Refresh", color = ForestSuccess)
                                        }
                                        OutlinedButton(
                                            onClick = viewModel::openDriveDialog,
                                            border = BorderStroke(1.dp, HairlineStrong),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text("Manage Drive", color = InkPrimary)
                                        }
                                    }
                                }
                                if (!uiState.driveError.isNullOrBlank()) {
                                    Text(
                                        text = uiState.driveError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Rubric
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (activeTab) {
                "local" -> {
                    if (filteredPieces.isEmpty()) {
                        item {
                            EmptyArchiveCard("No chants match your search filter.")
                        }
                    } else {
                        items(filteredPieces, key = { it.id }) { piece ->
                            ChantArchiveCard(
                                piece = piece,
                                isActive = piece.id == uiState.activePieceId,
                                canDelete = uiState.pieces.size > 1,
                                onOpen = { viewModel.openPiece(piece.id) },
                                onUploadToDrive = { viewModel.savePieceToDrive(piece) },
                                onDuplicate = { viewModel.duplicatePiece(piece.id) },
                                onDelete = { viewModel.deletePiece(piece.id) }
                            )
                        }
                    }
                }
                "snippets" -> {
                    if (filteredSnippets.isEmpty()) {
                        item {
                            EmptyArchiveCard("No saved neume snippets yet. Tap the bookmark icon on any staff line in the Engraver to store a reusable melodic formula.")
                        }
                    } else {
                        items(filteredSnippets, key = { it.id }) { snippet ->
                            SnippetArchiveCard(
                                snippet = snippet,
                                activeLineIndex = uiState.safeLineIndex,
                                onInsert = { viewModel.insertSnippetIntoActiveLine(snippet) },
                                onUploadToDrive = { viewModel.saveSnippetToDrive(snippet) },
                                onDelete = { viewModel.deleteSnippet(snippet.id) }
                            )
                        }
                    }
                }
                else -> {
                    if (!isDriveConnected) {
                        item {
                            EmptyArchiveCard("Connect your Google account above to view and load your saved chants and neume snippets from Google Drive.")
                        }
                    } else if (filteredDriveFiles.isEmpty()) {
                        item {
                            EmptyArchiveCard("Your 'Cantus Sancti Meinradi' Google Drive folder is currently empty. Tap the cloud icon on any local chant or snippet to upload it.")
                        }
                    } else {
                        items(filteredDriveFiles, key = { it.id }) { file ->
                            DriveFileRowCard(
                                file = file,
                                activeLineIndex = uiState.safeLineIndex,
                                busy = uiState.driveBusy,
                                onLoadChant = { viewModel.loadChantFromDrive(file) },
                                onInsertSnippet = { viewModel.loadSnippetFromDrive(file, insertImmediately = true) },
                                onSaveSnippetLocally = { viewModel.loadSnippetFromDrive(file, insertImmediately = false) },
                                onDelete = { viewModel.deleteFileFromDrive(file) }
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ArchiveTabButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (active) PaperFolio else InkSecondary,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) InkPrimary else PaperSurface)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun ChantArchiveCard(
    piece: ChantPiece,
    isActive: Boolean,
    canDelete: Boolean,
    onOpen: () -> Unit,
    onUploadToDrive: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val incipit = remember(piece.lines) {
        val firstLine = piece.lines.firstOrNull()
        if (firstLine != null) {
            MeinradEngine.encodeLineToMeinrad(firstLine.copy(tokens = firstLine.tokens.take(10)))
        } else {
            "Bvv"
        }
    }
    val tokenCount = remember(piece.lines) { piece.lines.sumOf { it.tokens.size } }

    Surface(
        color = PaperFolio,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (isActive) Rubric else Hairline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .testTag("archive_piece_${piece.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = piece.liturgicalType,
                            style = MaterialTheme.typography.labelMedium,
                            color = Rubric
                        )
                        if (piece.mode.isNotBlank()) {
                            Text("· Mode ${piece.mode}", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                        }
                        if (isActive) {
                            Text(
                                text = "ACTIVE",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 10.sp,
                                color = Rubric,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(RubricTint)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = piece.title.ifBlank { "Untitled Chant" },
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 24.sp,
                        color = InkPrimary
                    )
                    if (piece.sourceRef.isNotBlank()) {
                        Text(
                            text = piece.sourceRef,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    }
                }
            }

            // Live Saint Meinrad Engraved Incipit Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(PaperCanvas)
                    .border(1.dp, Hairline, RoundedCornerShape(6.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = incipit,
                    fontFamily = MeinradFontFamily,
                    fontSize = 44.sp,
                    lineHeight = 46.sp,
                    color = InkPrimary,
                    softWrap = false
                )
            }

            HorizontalDivider(color = Hairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${piece.lines.size} ${if (piece.lines.size == 1) "line" else "lines"} · $tokenCount tokens",
                    fontFamily = IbmPlexMonoFontFamily,
                    fontSize = 11.sp,
                    color = InkMuted
                )

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onOpen,
                        border = BorderStroke(1.dp, HairlineStrong)
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = onUploadToDrive) {
                        Icon(
                            Icons.Outlined.CloudUpload,
                            contentDescription = stringResource(R.string.cd_upload_to_drive),
                            tint = Rubric,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate chant", tint = InkSecondary, modifier = Modifier.size(18.dp))
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete chant", tint = Rubric, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnippetArchiveCard(
    snippet: SavedSnippet,
    activeLineIndex: Int,
    onInsert: () -> Unit,
    onUploadToDrive: () -> Unit,
    onDelete: () -> Unit
) {
    val preview = remember(snippet) {
        MeinradEngine.encodeLineToMeinrad(
            ChantLine(
                id = snippet.id,
                clef = snippet.clef,
                bFlatKey = snippet.bFlatKey,
                tokens = snippet.tokens
            )
        )
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${snippet.clef.label} Clef${if (snippet.mode.isNotBlank()) " · Mode ${snippet.mode}" else ""} · ${snippet.tokens.size} neumes",
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 11.sp,
                        color = Rubric
                    )
                    Text(
                        text = snippet.title,
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 21.sp,
                        color = InkPrimary
                    )
                    if (snippet.notes.isNotBlank()) {
                        Text(snippet.notes, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(PaperCanvas)
                    .border(1.dp, Hairline, RoundedCornerShape(6.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = preview,
                    fontFamily = MeinradFontFamily,
                    fontSize = 42.sp,
                    lineHeight = 44.sp,
                    color = InkPrimary,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onInsert,
                    colors = ButtonDefaults.buttonColors(containerColor = Rubric),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("Insert into Line ${activeLineIndex + 1}")
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onUploadToDrive) {
                    Icon(
                        Icons.Outlined.CloudUpload,
                        contentDescription = stringResource(R.string.cd_upload_to_drive),
                        tint = Rubric,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete snippet", tint = Rubric, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun EmptyArchiveCard(message: String) {
    Surface(
        color = PaperFolio,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = InkMuted,
            modifier = Modifier.padding(20.dp)
        )
    }
}
