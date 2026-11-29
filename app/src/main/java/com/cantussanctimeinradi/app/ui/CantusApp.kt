package com.cantussanctimeinradi.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cantussanctimeinradi.app.R
import com.cantussanctimeinradi.app.model.AppSection
import com.cantussanctimeinradi.app.model.DriveSyncStatus
import com.cantussanctimeinradi.app.ui.components.ExportDialog
import com.cantussanctimeinradi.app.ui.components.GoogleDriveDialog
import com.cantussanctimeinradi.app.ui.components.NeumeReferenceDialog
import com.cantussanctimeinradi.app.ui.screens.ArchiveScreen
import com.cantussanctimeinradi.app.ui.screens.EngraverScreen
import com.cantussanctimeinradi.app.ui.screens.GlyphChartScreen
import com.cantussanctimeinradi.app.ui.screens.GuideScreen
import com.cantussanctimeinradi.app.ui.theme.CormorantFontFamily
import com.cantussanctimeinradi.app.ui.theme.ForestSuccess
import com.cantussanctimeinradi.app.ui.theme.Hairline
import com.cantussanctimeinradi.app.ui.theme.HairlineStrong
import com.cantussanctimeinradi.app.ui.theme.InkMuted
import com.cantussanctimeinradi.app.ui.theme.InkPrimary
import com.cantussanctimeinradi.app.ui.theme.InkSecondary
import com.cantussanctimeinradi.app.ui.theme.PaperCanvas
import com.cantussanctimeinradi.app.ui.theme.PaperFolio
import com.cantussanctimeinradi.app.ui.theme.Rubric
import com.cantussanctimeinradi.app.ui.theme.RubricSoft
import com.cantussanctimeinradi.app.viewmodel.ChantUiState
import com.cantussanctimeinradi.app.viewmodel.ChantViewModel

private data class NavDestination(
    val section: AppSection,
    val labelRes: Int,
    val icon: ImageVector
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(AppSection.ENGRAVER, R.string.nav_engraver, Icons.Outlined.EditNote),
    NavDestination(AppSection.ARCHIVE, R.string.nav_archive, Icons.Outlined.FolderCopy),
    NavDestination(AppSection.CHART, R.string.nav_chart, Icons.Outlined.GridView),
    NavDestination(AppSection.GUIDE, R.string.nav_guide, Icons.Outlined.MenuBook)
)

@Composable
fun CantusApp(
    viewModel: ChantViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.handleDriveConsentResult(result.data)
    }

    val driveSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.handleDriveSignInResult(result.resultCode, result.data)
    }

    LaunchedEffect(uiState.pendingDriveConsentIntent) {
        val pending = uiState.pendingDriveConsentIntent ?: return@LaunchedEffect
        viewModel.consumePendingDriveConsentIntent()
        runCatching {
            driveConsentLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
        }.onFailure { err ->
            viewModel.showNotice(err.message ?: "Could not launch Google Drive authorization prompt.")
        }
    }

    LaunchedEffect(uiState.pendingDriveSignInIntent) {
        val intent = uiState.pendingDriveSignInIntent ?: return@LaunchedEffect
        viewModel.consumePendingDriveSignInIntent()
        runCatching {
            driveSignInLauncher.launch(intent)
        }.onFailure { err ->
            viewModel.showNotice(err.message ?: "Could not launch Google Sign-In prompt.")
        }
    }

    BackHandler(enabled = uiState.section != AppSection.ENGRAVER) {
        viewModel.selectSection(AppSection.ENGRAVER)
    }

    val isDriveConnected = uiState.driveStatus == DriveSyncStatus.CONNECTED ||
        (uiState.driveStatus == DriveSyncStatus.SYNCING && uiState.driveAccount != null)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PaperCanvas)
    ) {
        val useNavigationRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = PaperCanvas,
            topBar = {
                EditorialTopBar(
                    isDriveConnected = isDriveConnected,
                    onDriveClick = viewModel::openDriveDialog,
                    onExportClick = { viewModel.setExportOpen(true) }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    Column {
                        HorizontalDivider(color = Hairline)
                        NavigationBar(
                            containerColor = PaperFolio,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NAV_DESTINATIONS.forEach { dest ->
                                val selected = uiState.section == dest.section
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectSection(dest.section) },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Rubric,
                                        selectedTextColor = Rubric,
                                        indicatorColor = RubricSoft,
                                        unselectedIconColor = InkSecondary,
                                        unselectedTextColor = InkSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.section.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = PaperFolio,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = uiState.section == dest.section
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectSection(dest.section) },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Rubric,
                                    selectedTextColor = Rubric,
                                    indicatorColor = RubricSoft,
                                    unselectedIconColor = InkSecondary,
                                    unselectedTextColor = InkSecondary
                                ),
                                modifier = Modifier.testTag("nav_${dest.section.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = Hairline)
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AnimatedVisibility(visible = uiState.noticeMessage != null) {
                        NoticeBanner(
                            message = uiState.noticeMessage.orEmpty(),
                            onDismiss = viewModel::dismissNotice
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        SectionContent(uiState = uiState, viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (uiState.exportOpen) {
        ExportDialog(
            piece = uiState.activePiece,
            allPieces = uiState.pieces,
            isDriveConnected = isDriveConnected,
            driveBusy = uiState.driveBusy,
            onSaveChantToDrive = {
                viewModel.setExportOpen(false)
                viewModel.savePieceToDrive(uiState.activePiece)
            },
            onUploadDocxToDrive = { universal ->
                viewModel.setExportOpen(false)
                viewModel.uploadActiveChantDocxToDrive(universalAndroidSafe = universal)
            },
            onOpenDriveManager = {
                viewModel.setExportOpen(false)
                viewModel.openDriveDialog()
            },
            onClose = { viewModel.setExportOpen(false) }
        )
    }

    if (uiState.driveDialogOpen) {
        GoogleDriveDialog(
            activePiece = uiState.activePiece,
            activeLineIndex = uiState.safeLineIndex,
            driveStatus = uiState.driveStatus,
            driveAccount = uiState.driveAccount,
            driveFiles = uiState.driveFiles,
            driveBusy = uiState.driveBusy,
            driveError = uiState.driveError,
            onConnect = viewModel::signInWithGoogleDrive,
            onSignOut = viewModel::signOutGoogleDrive,
            onRefresh = viewModel::refreshDriveFiles,
            onSaveActiveChant = { customName, existingId ->
                viewModel.savePieceToDrive(
                    piece = uiState.activePiece,
                    customFileName = customName,
                    existingFileId = existingId
                )
            },
            onSaveActiveLineSnippet = { customTitle ->
                viewModel.saveActiveLineAsDriveSnippet(customTitle = customTitle)
            },
            onUploadActiveDocx = {
                viewModel.uploadActiveChantDocxToDrive(universalAndroidSafe = false)
            },
            onLoadChant = viewModel::loadChantFromDrive,
            onLoadSnippet = viewModel::loadSnippetFromDrive,
            onDeleteFile = viewModel::deleteFileFromDrive,
            onClose = viewModel::closeDriveDialog
        )
    }

    if (uiState.refPopupOpen) {
        NeumeReferenceDialog(
            clef = uiState.activeLine.clef,
            bFlatKey = uiState.activeLine.bFlatKey,
            activeLineIndex = uiState.safeLineIndex,
            hasSelectedToken = uiState.selectedToken != null,
            onClose = { viewModel.setRefPopupOpen(false) },
            onInsertToken = viewModel::insertTokenIntoActiveLine,
            onApplyMark = viewModel::applyReferenceMark
        )
    }
}

@Composable
private fun SectionContent(
    uiState: ChantUiState,
    viewModel: ChantViewModel
) {
    when (uiState.section) {
        AppSection.ENGRAVER -> EngraverScreen(uiState = uiState, viewModel = viewModel)
        AppSection.ARCHIVE -> ArchiveScreen(uiState = uiState, viewModel = viewModel)
        AppSection.CHART -> GlyphChartScreen(uiState = uiState, viewModel = viewModel)
        AppSection.GUIDE -> GuideScreen()
    }
}

@Composable
private fun EditorialTopBar(
    isDriveConnected: Boolean,
    onDriveClick: () -> Unit,
    onExportClick: () -> Unit
) {
    Surface(
        color = PaperFolio,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 21.sp,
                        lineHeight = 23.sp,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDriveClick,
                        border = BorderStroke(
                            1.dp,
                            if (isDriveConnected) ForestSuccess else HairlineStrong
                        ),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("top_drive_button")
                    ) {
                        Icon(
                            imageVector = if (isDriveConnected) Icons.Outlined.CloudDone else Icons.Outlined.CloudUpload,
                            contentDescription = stringResource(R.string.cd_google_drive),
                            tint = if (isDriveConnected) ForestSuccess else InkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Drive",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isDriveConnected) ForestSuccess else InkPrimary
                        )
                    }

                    Button(
                        onClick = onExportClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Rubric),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("top_export_button")
                    ) {
                        Icon(
                            Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.action_export),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            HorizontalDivider(color = Hairline)
        }
    }
}

@Composable
private fun NoticeBanner(
    message: String,
    onDismiss: () -> Unit
) {
    Surface(
        color = RubricSoft,
        border = BorderStroke(1.dp, Rubric.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = Rubric,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = Rubric,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
