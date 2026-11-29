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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.data.GoogleDriveService
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.DriveAccountInfo
import com.cantussanctimeinradi.app.model.DriveFileSummary
import com.cantussanctimeinradi.app.model.DriveItemKind
import com.cantussanctimeinradi.app.model.DriveSyncStatus
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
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
import com.cantussanctimeinradi.app.ui.theme.Rubric
import com.cantussanctimeinradi.app.ui.theme.RubricSoft
import com.cantussanctimeinradi.app.ui.theme.RubricTint

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoogleDriveDialog(
    activePiece: ChantPiece,
    activeLineIndex: Int,
    driveStatus: DriveSyncStatus,
    driveAccount: DriveAccountInfo?,
    driveFiles: List<DriveFileSummary>,
    driveBusy: Boolean,
    driveError: String?,
    onConnect: () -> Unit,
    onSignOut: () -> Unit,
    onRefresh: () -> Unit,
    onSaveActiveChant: (customName: String?, existingFileId: String?) -> Unit,
    onSaveActiveLineSnippet: (customTitle: String) -> Unit,
    onUploadActiveDocx: () -> Unit,
    onLoadChant: (DriveFileSummary) -> Unit,
    onLoadSnippet: (DriveFileSummary, Boolean) -> Unit,
    onDeleteFile: (DriveFileSummary) -> Unit,
    onClose: () -> Unit
) {
    val isConnected = driveStatus == DriveSyncStatus.CONNECTED ||
        (driveStatus == DriveSyncStatus.SYNCING && driveAccount != null)

    var fileNameDraft by remember(activePiece.id) {
        mutableStateOf(activePiece.title.ifBlank { "Untitled Chant" })
    }
    var kindFilter by remember { mutableStateOf<DriveItemKind?>(null) }
    var pendingDelete by remember { mutableStateOf<DriveFileSummary?>(null) }

    val matchingExistingFile = remember(driveFiles, fileNameDraft) {
        val target = GoogleDriveService.sanitizeFileName(fileNameDraft, "untitled-chant", ".chant.json")
        driveFiles.firstOrNull {
            it.kind == DriveItemKind.CHANT && it.name.equals(target, ignoreCase = true)
        }
    }
    var overwriteExisting by remember(matchingExistingFile?.id) {
        mutableStateOf(matchingExistingFile != null)
    }

    val filteredFiles = remember(driveFiles, kindFilter) {
        if (kindFilter == null) driveFiles else driveFiles.filter { it.kind == kindFilter }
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
                .heightIn(max = 680.dp)
                .testTag("google_drive_dialog")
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isConnected) Icons.Outlined.CloudDone else Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            tint = if (isConnected) ForestSuccess else Rubric,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.action_google_drive),
                                fontFamily = CormorantFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 24.sp,
                                color = InkPrimary
                            )
                            Text(
                                text = "Folder: ${GoogleDriveService.APP_FOLDER_NAME}",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 11.sp,
                                color = InkMuted
                            )
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("drive_dialog_close")) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close))
                    }
                }

                HorizontalDivider(color = Hairline)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Connection Status Card
                    Surface(
                        color = if (isConnected) ForestTint else PaperFolio,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isConnected) ForestSuccess else HairlineStrong),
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
                                if (isConnected && driveAccount != null) {
                                    GoogleAccountBadge(
                                        account = driveAccount,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                } else {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when (driveStatus) {
                                                DriveSyncStatus.AUTHORIZING -> "Authorizing Google Drive…"
                                                else -> "Google Account & Cloud Sync"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary
                                        )
                                        Text(
                                            text = "Sign in with Google to save and load chants, neume snippets, and Word scores directly in your Google Drive.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkSecondary
                                        )
                                    }
                                }

                                if (driveBusy && isConnected) {
                                    Spacer(Modifier.width(8.dp))
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = Rubric,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isConnected) {
                                    GoogleSignInButton(
                                        onClick = onConnect,
                                        loading = driveBusy || driveStatus == DriveSyncStatus.AUTHORIZING,
                                        label = "Sign in with Google"
                                    )
                                } else {
                                    OutlinedButton(
                                        onClick = onRefresh,
                                        enabled = !driveBusy,
                                        border = BorderStroke(1.dp, ForestSuccess.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.testTag("drive_refresh_button")
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, tint = ForestSuccess, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Refresh", color = ForestSuccess)
                                    }
                                    TextButton(
                                        onClick = onSignOut,
                                        enabled = !driveBusy,
                                        modifier = Modifier.testTag("drive_signout_button")
                                    ) {
                                        Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sign out", color = InkSecondary)
                                    }
                                }
                            }

                            if (!driveError.isNullOrBlank()) {
                                Surface(
                                    color = RubricSoft,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Rubric.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = driveError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Rubric,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Quick Save Section
                    Surface(
                        color = PaperFolio,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, HairlineStrong),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Save Active Workspace to Drive",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            OutlinedTextField(
                                value = fileNameDraft,
                                onValueChange = { fileNameDraft = it },
                                label = { Text("Cloud File Name") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Rubric,
                                    unfocusedBorderColor = HairlineStrong,
                                    focusedContainerColor = PaperCanvas,
                                    unfocusedContainerColor = PaperCanvas
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("drive_filename_input")
                            )

                            if (matchingExistingFile != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { overwriteExisting = !overwriteExisting }
                                ) {
                                    Checkbox(
                                        checked = overwriteExisting,
                                        onCheckedChange = { overwriteExisting = it },
                                        colors = CheckboxDefaults.colors(checkedColor = Rubric)
                                    )
                                    Text(
                                        text = "Update existing \"${matchingExistingFile.name}\" in Drive",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val updateId = if (overwriteExisting) matchingExistingFile?.id else null
                                        onSaveActiveChant(fileNameDraft, updateId)
                                    },
                                    enabled = !driveBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = Rubric),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.testTag("drive_save_chant_button")
                                ) {
                                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Save Chant")
                                }

                                OutlinedButton(
                                    onClick = {
                                        onSaveActiveLineSnippet("$fileNameDraft · Line ${activeLineIndex + 1}")
                                    },
                                    enabled = !driveBusy,
                                    border = BorderStroke(1.dp, HairlineStrong),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.testTag("drive_save_snippet_button")
                                ) {
                                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Save Line ${activeLineIndex + 1} Snippet", color = InkPrimary)
                                }

                                OutlinedButton(
                                    onClick = onUploadActiveDocx,
                                    enabled = !driveBusy,
                                    border = BorderStroke(1.dp, HairlineStrong),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.testTag("drive_upload_docx_button")
                                ) {
                                    Icon(Icons.Outlined.Description, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Upload .docx", color = InkPrimary)
                                }
                            }
                        }
                    }

                    // Cloud Library List
                    if (isConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Google Drive Library (${filteredFiles.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DriveFilterChip(
                                label = "All (${driveFiles.size})",
                                selected = kindFilter == null,
                                onClick = { kindFilter = null }
                            )
                            DriveFilterChip(
                                label = "Chants (${driveFiles.count { it.kind == DriveItemKind.CHANT }})",
                                selected = kindFilter == DriveItemKind.CHANT,
                                onClick = { kindFilter = DriveItemKind.CHANT }
                            )
                            DriveFilterChip(
                                label = "Snippets (${driveFiles.count { it.kind == DriveItemKind.SNIPPET }})",
                                selected = kindFilter == DriveItemKind.SNIPPET,
                                onClick = { kindFilter = DriveItemKind.SNIPPET }
                            )
                            DriveFilterChip(
                                label = "Docs (${driveFiles.count { it.kind == DriveItemKind.DOCUMENT }})",
                                selected = kindFilter == DriveItemKind.DOCUMENT,
                                onClick = { kindFilter = DriveItemKind.DOCUMENT }
                            )
                        }

                        if (filteredFiles.isEmpty()) {
                            Surface(
                                color = PaperFolio,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Hairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No chant files or snippets in your Google Drive folder yet. Tap \"Save Chant\" or \"Save Line Snippet\" above to upload your first file.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkMuted,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                filteredFiles.forEach { file ->
                                    DriveFileRowCard(
                                        file = file,
                                        activeLineIndex = activeLineIndex,
                                        busy = driveBusy,
                                        onLoadChant = { onLoadChant(file) },
                                        onInsertSnippet = { onLoadSnippet(file, true) },
                                        onSaveSnippetLocally = { onLoadSnippet(file, false) },
                                        onDelete = { pendingDelete = file }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = PaperFolio,
            title = { Text("Delete from Google Drive?", color = InkPrimary) },
            text = {
                Text(
                    text = "Remove \"${toDelete.title.ifBlank { toDelete.name }}\" from your Google Drive folder? Your local copy on this device will remain untouched.",
                    color = InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFile(toDelete)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Rubric)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun DriveFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) InkPrimary else PaperFolio,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (selected) InkPrimary else HairlineStrong),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PaperFolio else InkSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriveFileRowCard(
    file: DriveFileSummary,
    activeLineIndex: Int,
    busy: Boolean,
    onLoadChant: () -> Unit,
    onInsertSnippet: () -> Unit,
    onSaveSnippetLocally: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = PaperFolio,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Hairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drive_file_${file.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (file.kind == DriveItemKind.SNIPPET) RubricTint else PaperCanvas)
                            .border(1.dp, Hairline, RoundedCornerShape(6.dp))
                    ) {
                        Icon(
                            imageVector = when (file.kind) {
                                DriveItemKind.CHANT -> Icons.Outlined.LibraryMusic
                                DriveItemKind.SNIPPET -> Icons.Outlined.MusicNote
                                DriveItemKind.DOCUMENT -> Icons.Outlined.Description
                            },
                            contentDescription = null,
                            tint = if (file.kind == DriveItemKind.SNIPPET) Rubric else InkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.title.ifBlank { file.name },
                            fontFamily = CormorantFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 19.sp,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildList {
                            add(file.kind.label)
                            if (file.liturgicalType.isNotBlank()) add(file.liturgicalType)
                            if (file.clefLabel.isNotBlank()) add("${file.clefLabel} Clef")
                            if (file.mode.isNotBlank()) add("Mode ${file.mode}")
                            if (file.tokenCount > 0) add("${file.tokenCount} neumes")
                            if (file.modifiedTime.length >= 10) add(file.modifiedTime.substring(0, 10))
                        }.joinToString(" · ")
                        Text(
                            text = meta,
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 10.sp,
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    enabled = !busy,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cd_delete_drive_file),
                        tint = Rubric,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (file.notes.isNotBlank()) {
                Text(
                    text = file.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (file.kind) {
                    DriveItemKind.CHANT -> {
                        Button(
                            onClick = onLoadChant,
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Load into Engraver", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    DriveItemKind.SNIPPET -> {
                        Button(
                            onClick = onInsertSnippet,
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = Rubric),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Insert into Line ${activeLineIndex + 1}", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onSaveSnippetLocally,
                            enabled = !busy,
                            border = BorderStroke(1.dp, HairlineStrong),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text("Save to Local Library", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    DriveItemKind.DOCUMENT -> {
                        Text(
                            text = "Stored in Drive (${file.name})",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 11.sp,
                            color = InkMuted
                        )
                    }
                }
            }
        }
    }
}
