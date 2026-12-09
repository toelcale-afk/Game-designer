package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.ChecklistRtl
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sync.AppDeviceRole
import com.example.sync.ClientViewMode
import com.example.sync.LiveSessionViewModel
import com.example.ui.adaptive.WindowWidthTier
import com.example.ui.canvas.EcoMapCanvas
import com.example.ui.canvas.GenogramCanvas
import com.example.ui.components.BiopsychosocialSummaryView
import com.example.ui.components.CaseListSheet
import com.example.ui.components.ClinicalReportDialog
import com.example.ui.components.EcoMapEditDialog
import com.example.ui.components.GenogramLegendSheet
import com.example.ui.components.PersonDetailSheet
import com.example.ui.components.PersonEditDialog
import com.example.ui.components.RelationshipEditDialog
import com.example.ui.questionnaire.GuidedQuestionnaireScreen
import com.example.ui.questionnaire.compileGuidedCase
import com.example.ui.sync.ClientPointerOverlay
import com.example.ui.sync.HostDragBoxSelectionOverlay
import com.example.ui.sync.HostLiveSessionSheet
import com.example.ui.sync.SimulatedClientTabletPreview
import com.example.viewmodel.GenogramViewModel
import com.example.viewmodel.WorkspaceTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenogramMainScreen(
    viewModel: GenogramViewModel,
    liveViewModel: LiveSessionViewModel,
    isSignedIn: Boolean = true,
    onRequestSignIn: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentCase by viewModel.currentCase.collectAsStateWithLifecycle()
    val cases by viewModel.cases.collectAsStateWithLifecycle()
    val layoutResult by viewModel.layoutResult.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val selectedPersonId by viewModel.selectedPersonId.collectAsStateWithLifecycle()
    val selectedRelationshipId by viewModel.selectedRelationshipId.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeWorkspaceTab.collectAsStateWithLifecycle()
    val lastSavedLabel by viewModel.lastSavedLabel.collectAsStateWithLifecycle()

    val showWalkthrough by viewModel.showWalkthrough.collectAsStateWithLifecycle()
    val interviewDraft by viewModel.interviewDraft.collectAsStateWithLifecycle()
    val showPersonEditor by viewModel.showPersonEditor.collectAsStateWithLifecycle()
    val editingPerson by viewModel.editingPerson.collectAsStateWithLifecycle()
    val showRelationshipEditor by viewModel.showRelationshipEditor.collectAsStateWithLifecycle()
    val editingRelationship by viewModel.editingRelationship.collectAsStateWithLifecycle()
    val prefillPerson1Id by viewModel.prefillPerson1Id.collectAsStateWithLifecycle()

    val showEcoMapEditor by viewModel.showEcoMapEditor.collectAsStateWithLifecycle()
    val editingEcoMapNode by viewModel.editingEcoMapNode.collectAsStateWithLifecycle()

    val showLegend by viewModel.showLegend.collectAsStateWithLifecycle()
    val showReport by viewModel.showReport.collectAsStateWithLifecycle()
    val showCaseList by viewModel.showCaseList.collectAsStateWithLifecycle()

    val showEmotionalBonds by viewModel.showEmotionalBonds.collectAsStateWithLifecycle()
    val showClinicalBadges by viewModel.showClinicalBadges.collectAsStateWithLifecycle()

    val hostState by liveViewModel.hostState.collectAsStateWithLifecycle()
    val clientPointer by liveViewModel.clientPointer.collectAsStateWithLifecycle()
    val incomingClientSpelling by liveViewModel.incomingClientSpelling.collectAsStateWithLifecycle()

    var showMenu by remember { mutableStateOf(false) }
    var showLiveSessionSheet by remember { mutableStateOf(false) }

    // Compute the current active ClientViewMode & snapshot case for filtered real-time sync
    val activeClientViewMode = remember(showWalkthrough, activeTab) {
        if (showWalkthrough) {
            ClientViewMode.GUIDED_STEP
        } else {
            when (activeTab) {
                WorkspaceTab.GENOGRAM -> ClientViewMode.GENOGRAM
                WorkspaceTab.ECO_MAP -> ClientViewMode.ECO_MAP
                WorkspaceTab.ASSESSMENT -> ClientViewMode.GUIDED_STEP
            }
        }
    }

    val effectiveCaseForSync = remember(showWalkthrough, interviewDraft, currentCase) {
        if (showWalkthrough && (interviewDraft.bps.isPopulated() ||
                interviewDraft.ecoMapNodes.isNotEmpty() ||
                interviewDraft.hasPartner ||
                interviewDraft.includeParents ||
                interviewDraft.hasStepParents ||
                interviewDraft.hasExtendedFamily ||
                interviewDraft.childrenList.isNotEmpty() ||
                interviewDraft.siblingsList.isNotEmpty())
        ) {
            compileGuidedCase(interviewDraft)
        } else {
            currentCase
        }
    }

    // Push filtered client-safe updates automatically whenever the practitioner navigates or edits while live
    LaunchedEffect(
        hostState.isLive,
        activeClientViewMode,
        interviewDraft.currentStep,
        effectiveCaseForSync
    ) {
        if (hostState.isLive) {
            liveViewModel.syncHostStateIfLive(
                activeViewMode = activeClientViewMode,
                stepIndex = interviewDraft.currentStep,
                activeCase = effectiveCaseForSync
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    keyEvent.key == Key.Escape && hostState.isDrawingUnlockBox -> {
                        liveViewModel.setDrawingUnlockBox(false)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.One && !showWalkthrough -> {
                        viewModel.setWorkspaceTab(WorkspaceTab.GENOGRAM)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Two && !showWalkthrough -> {
                        viewModel.setWorkspaceTab(WorkspaceTab.ECO_MAP)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Three && !showWalkthrough -> {
                        viewModel.setWorkspaceTab(WorkspaceTab.ASSESSMENT)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.G && !showWalkthrough -> {
                        viewModel.openWalkthrough()
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.isShiftPressed && keyEvent.key == Key.S -> {
                        showLiveSessionSheet = true
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.isShiftPressed && keyEvent.key == Key.B && hostState.isLive -> {
                        liveViewModel.setDrawingUnlockBox(!hostState.isDrawingUnlockBox)
                        true
                    }
                    else -> false
                }
            }
    ) {
        val widthTier = WindowWidthTier.fromWidth(maxWidth)
        val useRail = widthTier.useNavigationRail
        val useSideBySideSimulatedTablet = widthTier.supportsSideBySidePane

        // Guided Biopsychosocial Assessment + Eco-Map + Genogram Walkthrough
        if (showWalkthrough) {
            GuidedQuestionnaireScreen(
                draft = interviewDraft,
                onDraftChange = { viewModel.updateInterviewDraft(it) },
                onOpenMapShortcut = { targetTab, snapshot ->
                    viewModel.openMapFromInterview(targetTab, snapshot)
                },
                onComplete = { generatedCase ->
                    viewModel.repository.saveCase(generatedCase)
                    viewModel.switchCase(generatedCase.id)
                    viewModel.setWorkspaceTab(WorkspaceTab.GENOGRAM)
                    viewModel.closeWalkthrough()
                },
                onCancel = {
                    viewModel.closeWalkthrough()
                },
                liveSessionCode = hostState.sessionCode.takeIf { hostState.isLive },
                isClientConnected = hostState.clientConnected,
                onOpenLiveSessionSheet = { showLiveSessionSheet = true },
                onOpenClientViewMode = { liveViewModel.openClientViewScanner() },
                clientPointer = clientPointer
            )
        } else {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = currentCase.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = currentCase.clientCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (hostState.isLive) {
                                        "Live • ${hostState.sessionCode}" + if (hostState.paused) " (Paused)" else if (hostState.clientConnected) " • Tablet Linked" else " • Waiting"
                                    } else if (lastSavedLabel.isNotBlank()) {
                                        "${currentCase.members.size} members • $lastSavedLabel"
                                    } else {
                                        "${currentCase.members.size} members • ${currentCase.ecoMapNodes.size} systems"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hostState.isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        actions = {
                            // Host Share Client View (QR + Nearby Advertising)
                            Surface(
                                onClick = { showLiveSessionSheet = true },
                                shape = RoundedCornerShape(999.dp),
                                color = if (hostState.isLive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("workspace_live_sync_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (hostState.isLive) Icons.Default.CastConnected else Icons.Default.QrCode2,
                                        contentDescription = "Share Client View",
                                        tint = if (hostState.isLive) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (hostState.isLive) hostState.sessionCode else "Share View",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hostState.isLive) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }

                            // Prominent Tablet "Client View Mode" QR Scanner button
                            Surface(
                                onClick = { liveViewModel.openClientViewScanner() },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("workspace_client_view_mode_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = "Client View Mode",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Client View",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }

                            Button(
                                onClick = { viewModel.openWalkthrough() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .testTag("start_walkthrough_button")
                            ) {
                                Icon(Icons.Default.ChecklistRtl, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (interviewDraft.currentStep > 0 || interviewDraft.bps.isPopulated()) "Resume" else "Guided",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            IconButton(
                                onClick = { viewModel.toggleReport() },
                                modifier = Modifier.testTag("clinical_report_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (insights.isNotEmpty()) {
                                            Badge { Text(insights.size.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Assessment, contentDescription = "Clinical Insights & Report")
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { showMenu = !showMenu },
                                    modifier = Modifier.testTag("workspace_more_menu_button")
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More Options")
                                }
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Case Files") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.toggleCaseList()
                                        },
                                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Genogram Legend") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.toggleLegend()
                                        },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Add Family Member") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.openPersonEditor()
                                        },
                                        leadingIcon = { Icon(Icons.Default.PersonAdd, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Tag Relationship") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.openRelationshipEditor()
                                        },
                                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add Eco-Map System") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.openEcoMapEditor()
                                        },
                                        leadingIcon = { Icon(Icons.Default.Hub, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (showEmotionalBonds) "Hide Emotional Lines" else "Show Emotional Lines") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.toggleEmotionalBonds()
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (showEmotionalBonds) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = null
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (showClinicalBadges) "Hide Symptom Badges" else "Show Symptom Badges") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.toggleClinicalBadges()
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (showClinicalBadges) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = null
                                            )
                                        }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Switch to Client Viewer Mode") },
                                        onClick = {
                                            showMenu = false
                                            liveViewModel.selectRole(AppDeviceRole.CLIENT_VIEWER)
                                        },
                                        leadingIcon = { Icon(Icons.Default.TabletMac, contentDescription = null) }
                                    )
                                    if (isSignedIn) {
                                        DropdownMenuItem(
                                            text = { Text("Sign Out") },
                                            onClick = {
                                                showMenu = false
                                                onSignOut()
                                            },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text("Sign In for Cloud Sync") },
                                            onClick = {
                                                showMenu = false
                                                onRequestSignIn()
                                            },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null) }
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = activeTab == WorkspaceTab.GENOGRAM,
                                onClick = { viewModel.setWorkspaceTab(WorkspaceTab.GENOGRAM) },
                                icon = { Icon(Icons.Default.AccountTree, contentDescription = "Genogram") },
                                label = { Text(WorkspaceTab.GENOGRAM.label) },
                                modifier = Modifier.testTag("tab_genogram")
                            )
                            NavigationBarItem(
                                selected = activeTab == WorkspaceTab.ECO_MAP,
                                onClick = { viewModel.setWorkspaceTab(WorkspaceTab.ECO_MAP) },
                                icon = { Icon(Icons.Default.Hub, contentDescription = "Eco-Map") },
                                label = { Text(WorkspaceTab.ECO_MAP.label) },
                                modifier = Modifier.testTag("tab_ecomap")
                            )
                            NavigationBarItem(
                                selected = activeTab == WorkspaceTab.ASSESSMENT,
                                onClick = { viewModel.setWorkspaceTab(WorkspaceTab.ASSESSMENT) },
                                icon = { Icon(Icons.Default.Description, contentDescription = "Assessment") },
                                label = { Text(WorkspaceTab.ASSESSMENT.label) },
                                modifier = Modifier.testTag("tab_assessment")
                            )
                        }
                    }
                },
                floatingActionButton = {
                    when (activeTab) {
                        WorkspaceTab.GENOGRAM -> {
                            ExtendedFloatingActionButton(
                                onClick = { viewModel.openPersonEditor() },
                                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                text = { Text("Add Person") },
                                modifier = Modifier.testTag("add_person_fab")
                            )
                        }
                        WorkspaceTab.ECO_MAP -> {
                            ExtendedFloatingActionButton(
                                onClick = { viewModel.openEcoMapEditor() },
                                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                text = { Text("Add System") },
                                modifier = Modifier.testTag("add_ecomap_fab")
                            )
                        }
                        WorkspaceTab.ASSESSMENT -> Unit
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .testTag("workspace_navigation_rail")
                        ) {
                            Spacer(modifier = Modifier.padding(top = 8.dp))
                            NavigationRailItem(
                                selected = activeTab == WorkspaceTab.GENOGRAM,
                                onClick = { viewModel.setWorkspaceTab(WorkspaceTab.GENOGRAM) },
                                icon = { Icon(Icons.Default.AccountTree, contentDescription = "Genogram") },
                                label = { Text(WorkspaceTab.GENOGRAM.label) },
                                modifier = Modifier.testTag("tab_genogram")
                            )
                            NavigationRailItem(
                                selected = activeTab == WorkspaceTab.ECO_MAP,
                                onClick = { viewModel.setWorkspaceTab(WorkspaceTab.ECO_MAP) },
                                icon = { Icon(Icons.Default.Hub, contentDescription = "Eco-Map") },
                                label = { Text(WorkspaceTab.ECO_MAP.label) },
                                modifier = Modifier.testTag("tab_ecomap")
                            )
                            NavigationRailItem(
                                selected = activeTab == WorkspaceTab.ASSESSMENT,
                                onClick = { viewModel.setWorkspaceTab(WorkspaceTab.ASSESSMENT) },
                                icon = { Icon(Icons.Default.Description, contentDescription = "Assessment") },
                                label = { Text(WorkspaceTab.ASSESSMENT.label) },
                                modifier = Modifier.testTag("tab_assessment")
                            )
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        when (activeTab) {
                            WorkspaceTab.GENOGRAM -> {
                                GenogramCanvas(
                                    layoutResult = layoutResult,
                                    emotionalRelationships = currentCase.emotionalRelationships,
                                    selectedPersonId = selectedPersonId,
                                    selectedRelationshipId = selectedRelationshipId,
                                    showEmotionalBonds = showEmotionalBonds,
                                    showClinicalBadges = showClinicalBadges,
                                    onPersonSelected = { id -> viewModel.selectPerson(id) },
                                    onRelationshipSelected = { id ->
                                        val rel = currentCase.emotionalRelationships.find { it.id == id }
                                        if (rel != null) {
                                            viewModel.openRelationshipEditor(rel)
                                        }
                                    },
                                    onNodeDragged = { personId, newX, newY ->
                                        viewModel.updateNodeDragPosition(personId, newX, newY)
                                    },
                                    onNodeDragCommitted = { personId, finalX, finalY ->
                                        viewModel.commitNodeDragPosition(personId, finalX, finalY)
                                    },
                                    onResetLayout = {
                                        viewModel.resetToAutoLayout()
                                    }
                                )

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                                    tonalElevation = 4.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Drag nodes • Click or tap to inspect • Scroll or pinch to zoom",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Live Client Pointer from the locked tablet over the Genogram
                                ClientPointerOverlay(
                                    pointer = clientPointer,
                                    expectedViewMode = ClientViewMode.GENOGRAM
                                )
                            }

                            WorkspaceTab.ECO_MAP -> {
                                val clientName = currentCase.biopsychosocial.clientName.ifBlank {
                                    currentCase.members.find { it.isIndexPerson }?.firstName ?: currentCase.title
                                }
                                EcoMapCanvas(
                                    clientLabel = clientName,
                                    nodes = currentCase.ecoMapNodes,
                                    onNodeTapped = { node -> viewModel.openEcoMapEditor(node) },
                                    onAddNodeClick = { viewModel.openEcoMapEditor() }
                                )

                                // Live Client Pointer from the locked tablet over the Eco-Map
                                ClientPointerOverlay(
                                    pointer = clientPointer,
                                    expectedViewMode = ClientViewMode.ECO_MAP
                                )
                            }

                            WorkspaceTab.ASSESSMENT -> {
                                BiopsychosocialSummaryView(
                                    genogramCase = currentCase,
                                    exportText = viewModel.getExportText(),
                                    onResumeGuidedAssessment = { viewModel.openWalkthrough() },
                                    onStartNewGuidedAssessment = { viewModel.startNewWalkthrough() }
                                )

                                // Live Client Pointer from the locked tablet over the Assessment summary
                                ClientPointerOverlay(
                                    pointer = clientPointer,
                                    expectedViewMode = ClientViewMode.GUIDED_STEP
                                )
                            }
                        }
                    }

                    // On wide Chromebook / tablet screens, dock Simulated Client Tablet cleanly side-by-side
                    val sideSimulatedView = hostState.lastSyncedView
                    if (useSideBySideSimulatedTablet &&
                        hostState.isLive &&
                        hostState.showSimulatedSecondScreen &&
                        !hostState.isDrawingUnlockBox &&
                        sideSimulatedView != null
                    ) {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SimulatedClientTabletPreview(
                            view = sideSimulatedView,
                            pointer = clientPointer,
                            onClose = { liveViewModel.toggleSimulatedSecondScreen(false) },
                            onSendPointer = { code, x, y, active, mode, force ->
                                liveViewModel.sendClientPointer(code, x, y, active, mode, force)
                            },
                            onSendSpelling = { code, text ->
                                liveViewModel.sendClientSpelling(code, text)
                            },
                            onStartDrawUnlockBox = { liveViewModel.setDrawingUnlockBox(true) },
                            onClearUnlockedRegion = { liveViewModel.clearUnlockedRegion() },
                            isSidePane = true,
                            modifier = Modifier
                                .width(380.dp)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        // Calm floating banner when the paired client submits a name spelling
        val spellingSubmission = incomingClientSpelling
        if (spellingSubmission != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .testTag("incoming_client_spelling_banner")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Client spelled:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = spellingSubmission.text,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { liveViewModel.dismissIncomingSpelling() },
                            modifier = Modifier.testTag("dismiss_client_spelling_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss spelling")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.applyClientSpellingToClientName(spellingSubmission.text)
                                liveViewModel.dismissIncomingSpelling()
                                Toast.makeText(
                                    context,
                                    "Applied \"${spellingSubmission.text}\" to Client Name",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("apply_client_spelling_button")
                        ) {
                            Text("Apply to Client Name")
                        }
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Client Name Spelling", spellingSubmission.text))
                                Toast.makeText(context, "Spelling copied", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy")
                        }
                    }
                }
            }
        }

        // Subtle non-blocking Host region indicator when an unlocked box is active (stays below simulated tablet)
        if (hostState.isLive && !hostState.isDrawingUnlockBox && hostState.unlockedRegion.active) {
            HostDragBoxSelectionOverlay(
                activeRegion = hostState.unlockedRegion,
                isDrawing = false,
                onRegionSelected = { region -> liveViewModel.setUnlockedRegion(region) },
                onStartRedraw = { liveViewModel.setDrawingUnlockBox(true) },
                onClearRegion = { liveViewModel.clearUnlockedRegion() },
                onCancelDrawing = { liveViewModel.setDrawingUnlockBox(false) }
            )
        }

        // Interactive same-device Simulated Client Tablet preview:
        // Dock at bottom on compact/medium screens (or during guided walkthrough); wide workspace uses side pane above
        val simulatedView = hostState.lastSyncedView
        if ((!useSideBySideSimulatedTablet || showWalkthrough) &&
            hostState.isLive &&
            hostState.showSimulatedSecondScreen &&
            !hostState.isDrawingUnlockBox &&
            simulatedView != null
        ) {
            SimulatedClientTabletPreview(
                view = simulatedView,
                pointer = clientPointer,
                onClose = { liveViewModel.toggleSimulatedSecondScreen(false) },
                onSendPointer = { code, x, y, active, mode, force ->
                    liveViewModel.sendClientPointer(code, x, y, active, mode, force)
                },
                onSendSpelling = { code, text ->
                    liveViewModel.sendClientSpelling(code, text)
                },
                onStartDrawUnlockBox = { liveViewModel.setDrawingUnlockBox(true) },
                onClearUnlockedRegion = { liveViewModel.clearUnlockedRegion() },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Active full-screen Drag-Box capture surface when practitioner is dragging a region to unlock
        if (hostState.isLive && hostState.isDrawingUnlockBox) {
            HostDragBoxSelectionOverlay(
                activeRegion = hostState.unlockedRegion,
                isDrawing = true,
                onRegionSelected = { region -> liveViewModel.setUnlockedRegion(region) },
                onStartRedraw = { liveViewModel.setDrawingUnlockBox(true) },
                onClearRegion = { liveViewModel.clearUnlockedRegion() },
                onCancelDrawing = { liveViewModel.setDrawingUnlockBox(false) }
            )
        }
    }

    // Live Session Pairing & Controls Bottom Sheet
    if (showLiveSessionSheet) {
        HostLiveSessionSheet(
            hostState = hostState,
            isSignedIn = isSignedIn,
            onRequestSignIn = onRequestSignIn,
            onDismiss = {
                liveViewModel.clearHostError()
                showLiveSessionSheet = false
            },
            onStartLiveSession = { pin4 ->
                liveViewModel.startHostSession(
                    lockPasscode = pin4,
                    activeViewMode = activeClientViewMode,
                    stepIndex = interviewDraft.currentStep,
                    activeCase = effectiveCaseForSync
                )
            },
            onStartSimulatedDualScreen = {
                liveViewModel.startSimulatedDualScreenSession(
                    activeViewMode = activeClientViewMode,
                    stepIndex = interviewDraft.currentStep,
                    activeCase = effectiveCaseForSync
                )
            },
            onTogglePause = { liveViewModel.toggleHostPause() },
            onToggleClientSpelling = { enabled ->
                liveViewModel.toggleClientSpelling(enabled)
            },
            onStartDrawUnlockBox = {
                liveViewModel.setDrawingUnlockBox(true)
            },
            onClearUnlockedRegion = {
                liveViewModel.clearUnlockedRegion()
            },
            onToggleSimulateSecondScreen = { enabled ->
                liveViewModel.toggleSimulatedSecondScreen(enabled)
                if (enabled) showLiveSessionSheet = false
            },
            onEndSession = { liveViewModel.endHostSession() },
            onSwitchToClientViewer = {
                liveViewModel.selectRole(AppDeviceRole.CLIENT_VIEWER)
            }
        )
    }

    // Modal / Sheet Overlays
    val selectedPerson = currentCase.members.find { it.id == selectedPersonId }
    if (selectedPerson != null) {
        PersonDetailSheet(
            person = selectedPerson,
            allMembers = currentCase.members,
            relationships = currentCase.emotionalRelationships,
            onDismiss = { viewModel.selectPerson(null) },
            onEditPerson = { p ->
                viewModel.selectPerson(null)
                viewModel.openPersonEditor(p)
            },
            onDeletePerson = { id ->
                viewModel.deletePerson(id)
            },
            onAddBond = { pId ->
                viewModel.openRelationshipEditor(prefillPerson1 = pId)
            },
            onEditBond = { rel ->
                viewModel.openRelationshipEditor(rel)
            }
        )
    }

    if (showPersonEditor) {
        PersonEditDialog(
            person = editingPerson,
            caseId = currentCase.id,
            onDismiss = { viewModel.closePersonEditor() },
            onSave = { personToSave ->
                viewModel.savePerson(personToSave)
            }
        )
    }

    if (showRelationshipEditor) {
        RelationshipEditDialog(
            relationship = editingRelationship,
            allMembers = currentCase.members,
            prefillPerson1Id = prefillPerson1Id,
            onDismiss = { viewModel.closeRelationshipEditor() },
            onSave = { relToSave ->
                viewModel.saveRelationship(relToSave)
            },
            onDelete = { relId ->
                viewModel.deleteRelationship(relId)
            }
        )
    }

    if (showEcoMapEditor) {
        EcoMapEditDialog(
            node = editingEcoMapNode,
            onDismiss = { viewModel.closeEcoMapEditor() },
            onSave = { node -> viewModel.saveEcoMapNode(node) },
            onDelete = { nodeId -> viewModel.deleteEcoMapNode(nodeId) }
        )
    }

    if (showLegend) {
        GenogramLegendSheet(onDismiss = { viewModel.toggleLegend() })
    }

    if (showReport) {
        ClinicalReportDialog(
            genogramCase = currentCase,
            insights = insights,
            exportText = viewModel.getExportText(),
            onDismiss = { viewModel.toggleReport() }
        )
    }

    if (showCaseList) {
        CaseListSheet(
            cases = cases,
            activeCaseId = currentCase.id,
            onCaseSelected = { caseId -> viewModel.switchCase(caseId) },
            onCreateNewCase = { title, code, notes ->
                viewModel.createNewCase(title, code, notes)
            },
            onDismiss = { viewModel.toggleCaseList() }
        )
    }
}
