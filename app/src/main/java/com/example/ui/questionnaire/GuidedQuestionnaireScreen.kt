package com.example.ui.questionnaire

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.adaptive.WindowWidthTier
import com.example.model.BiopsychosocialAssessment
import com.example.model.BiopsychosocialHelper
import com.example.model.EcoMapConnectionStrength
import com.example.model.EcoMapEnergyFlow
import com.example.model.EcoMapNode
import com.example.model.EcoMapSystemCategory
import com.example.model.EmotionalRelationship
import com.example.model.EmotionalRelationshipType
import com.example.model.FamilyUnion
import com.example.model.Gender
import com.example.model.GenogramCase
import com.example.model.MedicalTag
import com.example.model.Person
import com.example.model.PromptStatus
import com.example.model.PsychologicalTag
import com.example.model.UnionType
import com.example.sync.ClientPointerState
import com.example.sync.ClientViewMode
import com.example.ui.sync.ClientPointerOverlay
import com.example.ui.theme.RevisitAmberBg
import com.example.ui.theme.RevisitAmberDarkBg
import com.example.ui.theme.RevisitAmberDarkText
import com.example.ui.theme.RevisitAmberText
import com.example.viewmodel.WorkspaceTab
import java.util.UUID

data class QuestionnaireChildItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val gender: Gender = Gender.UNKNOWN,
    val age: String = "",
    val conditions: List<PsychologicalTag> = emptyList(),
    val notes: String = ""
)

data class QuestionnaireSiblingItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val gender: Gender = Gender.UNKNOWN,
    val age: String = "",
    val conditions: List<PsychologicalTag> = emptyList(),
    val relationshipWithClient: EmotionalRelationshipType = EmotionalRelationshipType.HARMONIOUS,
    val notes: String = ""
)

data class QuestionnaireStepParentItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val gender: Gender = Gender.UNKNOWN,
    val age: String = "",
    val partnerOfParent: String = "MOTHER", // "MOTHER" or "FATHER"
    val isDeceased: Boolean = false,
    val relationshipWithClient: EmotionalRelationshipType = EmotionalRelationshipType.HARMONIOUS
)

enum class ExtendedRelativeRole(
    val displayName: String,
    val defaultGender: Gender,
    val generation: Int,
    val side: String
) {
    MATERNAL_GRANDMOTHER("Maternal Grandmother", Gender.FEMALE, 0, "MATERNAL"),
    MATERNAL_GRANDFATHER("Maternal Grandfather", Gender.MALE, 0, "MATERNAL"),
    PATERNAL_GRANDMOTHER("Paternal Grandmother", Gender.FEMALE, 0, "PATERNAL"),
    PATERNAL_GRANDFATHER("Paternal Grandfather", Gender.MALE, 0, "PATERNAL"),
    MATERNAL_AUNT("Maternal Aunt", Gender.FEMALE, 1, "MATERNAL"),
    MATERNAL_UNCLE("Maternal Uncle", Gender.MALE, 1, "MATERNAL"),
    PATERNAL_AUNT("Paternal Aunt", Gender.FEMALE, 1, "PATERNAL"),
    PATERNAL_UNCLE("Paternal Uncle", Gender.MALE, 1, "PATERNAL")
}

data class QuestionnaireExtendedRelativeItem(
    val id: String = UUID.randomUUID().toString(),
    val role: ExtendedRelativeRole = ExtendedRelativeRole.MATERNAL_GRANDMOTHER,
    val name: String = "",
    val gender: Gender = Gender.FEMALE,
    val age: String = "",
    val isDeceased: Boolean = false,
    val relationshipWithClient: EmotionalRelationshipType = EmotionalRelationshipType.HARMONIOUS
)

/**
 * Complete immutable draft for the guided interview so clinicians can hop to the Genogram
 * or Eco-Map mid-interview and return to the exact step without losing any notes.
 */
data class InterviewDraftState(
    val draftCaseId: String = UUID.randomUUID().toString(),
    val currentStep: Int = 0,
    val bps: BiopsychosocialAssessment = BiopsychosocialAssessment(),
    val ipPsychTags: List<PsychologicalTag> = emptyList(),
    val ipMedTags: List<MedicalTag> = emptyList(),
    val ecoMapNodes: List<EcoMapNode> = emptyList(),
    val hasAutoSeededEcoMap: Boolean = false,
    val hasPartner: Boolean = false,
    val partnerName: String = "",
    val partnerGender: Gender = Gender.UNKNOWN,
    val partnerAge: String = "",
    val partnerUnionType: UnionType = UnionType.MARRIED,
    val marriageYear: String = "",
    val partnerRelationshipType: EmotionalRelationshipType = EmotionalRelationshipType.HARMONIOUS,
    val partnerPsychTags: List<PsychologicalTag> = emptyList(),
    val hasChildren: Boolean = false,
    val childrenList: List<QuestionnaireChildItem> = emptyList(),
    val hasSiblings: Boolean = false,
    val siblingsList: List<QuestionnaireSiblingItem> = emptyList(),
    val includeParents: Boolean = false,
    val motherName: String = "",
    val motherAge: String = "",
    val motherIsDeceased: Boolean = false,
    val motherPsychTags: List<PsychologicalTag> = emptyList(),
    val fatherName: String = "",
    val fatherAge: String = "",
    val fatherIsDeceased: Boolean = false,
    val fatherPsychTags: List<PsychologicalTag> = emptyList(),
    val parentsUnionType: UnionType = UnionType.MARRIED,
    val clientMotherBond: EmotionalRelationshipType = EmotionalRelationshipType.HARMONIOUS,
    val clientFatherBond: EmotionalRelationshipType = EmotionalRelationshipType.HARMONIOUS,
    val parentsBond: EmotionalRelationshipType = EmotionalRelationshipType.HARMONIOUS,
    val hasStepParents: Boolean = false,
    val stepParentsList: List<QuestionnaireStepParentItem> = emptyList(),
    val hasExtendedFamily: Boolean = false,
    val extendedFamilyList: List<QuestionnaireExtendedRelativeItem> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GuidedQuestionnaireScreen(
    draft: InterviewDraftState,
    onDraftChange: (InterviewDraftState) -> Unit,
    onOpenMapShortcut: (WorkspaceTab, GenogramCase?) -> Unit,
    onComplete: (GenogramCase) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    liveSessionCode: String? = null,
    isClientConnected: Boolean = false,
    onOpenLiveSessionSheet: (() -> Unit)? = null,
    onOpenClientViewMode: (() -> Unit)? = null,
    clientPointer: ClientPointerState? = null
) {
    val steps = InterviewCatalog.steps
    val totalSteps = steps.size
    val safeStep = draft.currentStep.coerceIn(0, totalSteps - 1)
    val activeMeta = steps[safeStep]

    var showOverviewSheet by remember { mutableStateOf(false) }
    val stepStripState = rememberLazyListState()

    BackHandler {
        if (safeStep > 0) {
            onDraftChange(draft.copy(currentStep = safeStep - 1))
        } else {
            onCancel()
        }
    }

    // Keep the active step chip smoothly visible and seed Eco-Map suggestions once
    LaunchedEffect(safeStep) {
        stepStripState.animateScrollToItem(index = (safeStep - 1).coerceAtLeast(0))
        if (safeStep == 18 && !draft.hasAutoSeededEcoMap) {
            val derived = BiopsychosocialHelper.deriveDefaultEcoMapNodes(draft.bps)
            onDraftChange(
                draft.copy(
                    ecoMapNodes = if (draft.ecoMapNodes.isEmpty()) derived else draft.ecoMapNodes,
                    hasAutoSeededEcoMap = true
                )
            )
        }
    }

    val familyMemberCount = 1 +
            (if (draft.hasPartner && draft.partnerName.isNotBlank()) 1 else 0) +
            (if (draft.hasChildren) draft.childrenList.count { it.name.isNotBlank() } else 0) +
            (if (draft.hasSiblings) draft.siblingsList.count { it.name.isNotBlank() } else 0) +
            (if (draft.includeParents) 2 else 0) +
            (if (draft.hasStepParents) draft.stepParentsList.count { it.name.isNotBlank() } else 0) +
            (if (draft.hasExtendedFamily) draft.extendedFamilyList.count { it.name.isNotBlank() } else 0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    (keyEvent.isAltPressed && keyEvent.key == Key.DirectionRight) ||
                        (keyEvent.isCtrlPressed && keyEvent.key == Key.PageDown) -> {
                        if (safeStep < totalSteps - 1) {
                            onDraftChange(draft.copy(currentStep = safeStep + 1))
                            true
                        } else false
                    }
                    (keyEvent.isAltPressed && keyEvent.key == Key.DirectionLeft) ||
                        (keyEvent.isCtrlPressed && keyEvent.key == Key.PageUp) -> {
                        if (safeStep > 0) {
                            onDraftChange(draft.copy(currentStep = safeStep - 1))
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        val widthTier = WindowWidthTier.fromWidth(maxWidth)
        val showDesktopSidebar = widthTier.supportsSideBySidePane

        Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Guided Assessment",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activeMeta.domain,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (safeStep > 0) {
                                    onDraftChange(draft.copy(currentStep = safeStep - 1))
                                } else {
                                    onCancel()
                                }
                            },
                            modifier = Modifier.testTag("questionnaire_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (onOpenLiveSessionSheet != null) {
                            Surface(
                                onClick = onOpenLiveSessionSheet,
                                shape = RoundedCornerShape(999.dp),
                                color = if (!liveSessionCode.isNullOrBlank()) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("questionnaire_live_sync_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (!liveSessionCode.isNullOrBlank()) Icons.Default.CastConnected else Icons.Default.QrCode2,
                                        contentDescription = "Share Client View",
                                        tint = if (!liveSessionCode.isNullOrBlank()) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = when {
                                            !liveSessionCode.isNullOrBlank() && isClientConnected -> liveSessionCode
                                            !liveSessionCode.isNullOrBlank() -> "Live"
                                            else -> "Share"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (!liveSessionCode.isNullOrBlank()) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                        if (onOpenClientViewMode != null) {
                            IconButton(
                                onClick = onOpenClientViewMode,
                                modifier = Modifier.testTag("questionnaire_client_view_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = "Client View Mode",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        TextButton(
                            onClick = { showOverviewSheet = true },
                            modifier = Modifier.testTag("questionnaire_overview_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.List,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Steps", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(
                            onClick = {
                                val snapshot = if (draft.bps.isPopulated()) compileGuidedCase(draft) else null
                                onOpenMapShortcut(WorkspaceTab.GENOGRAM, snapshot)
                            },
                            modifier = Modifier.testTag("questionnaire_open_canvas_button")
                        ) {
                            Icon(
                                Icons.Default.AccountTree,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Maps", style = MaterialTheme.typography.labelMedium)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )

                // Quiet slim progress bar
                LinearProgressIndicator(
                    progress = { (safeStep + 1).toFloat() / totalSteps.toFloat() },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )

                // Subtle scrollable quick-jump strip on compact/medium screens (expanded screens use left sidebar)
                if (!showDesktopSidebar) {
                    LazyRow(
                        state = stepStripState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(steps) { idx, meta ->
                            val status = InterviewCatalog.stepStatus(
                                meta = meta,
                                bps = draft.bps,
                                ecoMapCount = draft.ecoMapNodes.count { it.label.isNotBlank() },
                                familyCount = familyMemberCount - 1
                            )
                            val prefix = when (status) {
                                PromptStatus.REVISIT -> "⚑ "
                                PromptStatus.ANSWERED -> "✓ "
                                PromptStatus.NA -> "— "
                                PromptStatus.UNANSWERED -> ""
                            }
                            FilterChip(
                                selected = safeStep == idx,
                                onClick = { onDraftChange(draft.copy(currentStep = idx)) },
                                label = {
                                    Text(
                                        text = "$prefix${idx + 1}. ${meta.shortLabel}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (safeStep > 0) {
                        OutlinedButton(
                            onClick = { onDraftChange(draft.copy(currentStep = safeStep - 1)) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("step_prev_button")
                        ) {
                            Text("Previous")
                        }
                    } else {
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("step_cancel_bottom_button")
                        ) {
                            Text("Open Editor")
                        }
                    }

                    if (safeStep < totalSteps - 1) {
                        Button(
                            onClick = { onDraftChange(draft.copy(currentStep = safeStep + 1)) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("step_next_button")
                        ) {
                            Text("Next Step")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = { onComplete(compileGuidedCase(draft)) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("step_generate_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save & Open Maps")
                        }
                    }
                }
            }
        },
        modifier = Modifier.testTag("guided_questionnaire_screen")
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            if (showDesktopSidebar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .width(264.dp)
                        .fillMaxHeight()
                        .testTag("guided_expanded_step_sidebar")
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(
                                text = "Interview Outline (${safeStep + 1}/$totalSteps)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                        itemsIndexed(steps) { idx, meta ->
                            val status = InterviewCatalog.stepStatus(
                                meta = meta,
                                bps = draft.bps,
                                ecoMapCount = draft.ecoMapNodes.count { it.label.isNotBlank() },
                                familyCount = familyMemberCount - 1
                            )
                            val isSelected = idx == safeStep
                            val statusMark = when (status) {
                                PromptStatus.REVISIT -> "⚑"
                                PromptStatus.ANSWERED -> "✓"
                                PromptStatus.NA -> "—"
                                PromptStatus.UNANSWERED -> ""
                            }
                            Surface(
                                onClick = { onDraftChange(draft.copy(currentStep = idx)) },
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${meta.shortLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (statusMark.isNotEmpty()) {
                                        Text(
                                            text = statusMark,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = safeStep,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "CalmInterviewStepTransition",
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 740.dp)
                ) { stepIdx ->
                val stepMeta = steps[stepIdx]
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        CalmStepHeader(
                            meta = stepMeta,
                            stepNumber = stepIdx + 1,
                            totalSteps = totalSteps,
                            onOpenMapShortcut = { targetTab ->
                                val snapshot = if (draft.bps.isPopulated()) compileGuidedCase(draft) else null
                                onOpenMapShortcut(targetTab, snapshot)
                            }
                        )
                    }

                    if (stepIdx <= 17) {
                        renderBiopsychosocialStep(
                            stepIndex = stepIdx,
                            bps = draft.bps,
                            onUpdate = { updatedBps -> onDraftChange(draft.copy(bps = updatedBps)) },
                            selectedMedTags = draft.ipMedTags,
                            onToggleMedTag = { tag ->
                                val updated = if (draft.ipMedTags.contains(tag)) {
                                    draft.ipMedTags - tag
                                } else {
                                    draft.ipMedTags + tag
                                }
                                onDraftChange(draft.copy(ipMedTags = updated))
                            },
                            selectedPsychTags = draft.ipPsychTags,
                            onTogglePsychTag = { tag ->
                                val updated = if (draft.ipPsychTags.contains(tag)) {
                                    draft.ipPsychTags - tag
                                } else {
                                    draft.ipPsychTags + tag
                                }
                                onDraftChange(draft.copy(ipPsychTags = updated))
                            }
                        )
                    } else if (stepIdx == 18) {
                        // Step 19: Eco-Map External Systems
                        if (draft.ecoMapNodes.isEmpty()) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No external systems have been added yet. Add community, work, faith, healthcare, or housing supports below as relevant.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        }
                        itemsIndexed(draft.ecoMapNodes, key = { _, n -> n.id }) { index, node ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = node.category.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        IconButton(
                                            onClick = {
                                                val updated = draft.ecoMapNodes.toMutableList().apply { removeAt(index) }
                                                onDraftChange(draft.copy(ecoMapNodes = updated))
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Remove System",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = node.label,
                                        onValueChange = { value ->
                                            val updated = draft.ecoMapNodes.toMutableList().apply {
                                                set(index, node.copy(label = value))
                                            }
                                            onDraftChange(draft.copy(ecoMapNodes = updated))
                                        },
                                        label = { Text("System Name") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Connection strength", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        EcoMapConnectionStrength.values().forEach { s ->
                                            FilterChip(
                                                selected = node.strength == s,
                                                onClick = {
                                                    val updated = draft.ecoMapNodes.toMutableList().apply {
                                                        set(index, node.copy(strength = s))
                                                    }
                                                    onDraftChange(draft.copy(ecoMapNodes = updated))
                                                },
                                                label = { Text(s.displayName, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                    Text("Energy flow", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        EcoMapEnergyFlow.values().forEach { flow ->
                                            FilterChip(
                                                selected = node.energyFlow == flow,
                                                onClick = {
                                                    val updated = draft.ecoMapNodes.toMutableList().apply {
                                                        set(index, node.copy(energyFlow = flow))
                                                    }
                                                    onDraftChange(draft.copy(ecoMapNodes = updated))
                                                },
                                                label = { Text(flow.displayName, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = node.notes,
                                        onValueChange = { value ->
                                            val updated = draft.ecoMapNodes.toMutableList().apply {
                                                set(index, node.copy(notes = value))
                                            }
                                            onDraftChange(draft.copy(ecoMapNodes = updated))
                                        },
                                        label = { Text("Context notes") },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = {
                                    onDraftChange(
                                        draft.copy(
                                            ecoMapNodes = draft.ecoMapNodes + EcoMapNode(
                                                label = "",
                                                category = EcoMapSystemCategory.FRIENDS_SOCIAL
                                            )
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_ecomap_node_wizard_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Eco-Map System")
                            }
                        }
                    } else if (stepIdx == 19) {
                        // Step 20: Family Members Walkthrough (Partner, Children, Siblings, Parents, Step-Parents, Grandparents, Aunts/Uncles)
                        item {
                            CalmToggleSectionCard(
                                title = "Partner / Spouse",
                                checked = draft.hasPartner,
                                onCheckedChange = { onDraftChange(draft.copy(hasPartner = it)) },
                                switchTestTag = "switch_has_partner"
                            ) {
                                OutlinedTextField(
                                    value = draft.partnerName,
                                    onValueChange = { onDraftChange(draft.copy(partnerName = it)) },
                                    label = { Text("Partner Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_partner_name")
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Gender.values().forEach { g ->
                                        FilterChip(
                                            selected = draft.partnerGender == g,
                                            onClick = { onDraftChange(draft.copy(partnerGender = g)) },
                                            label = { Text(g.label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = draft.partnerAge,
                                        onValueChange = { onDraftChange(draft.copy(partnerAge = it)) },
                                        label = { Text("Age") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = draft.marriageYear,
                                        onValueChange = { onDraftChange(draft.copy(marriageYear = it)) },
                                        label = { Text("Union Year") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1.3f)
                                    )
                                }
                                Text("Union status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    UnionType.values().forEach { u ->
                                        FilterChip(
                                            selected = draft.partnerUnionType == u,
                                            onClick = { onDraftChange(draft.copy(partnerUnionType = u)) },
                                            label = { Text(u.displayName, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                Text("Relationship dynamic", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                RelationshipTypePicker(
                                    selected = draft.partnerRelationshipType,
                                    onSelected = { onDraftChange(draft.copy(partnerRelationshipType = it)) }
                                )
                            }
                        }

                        item {
                            CalmToggleSectionCard(
                                title = "Children",
                                checked = draft.hasChildren,
                                onCheckedChange = { enabled ->
                                    val updatedChildren = if (enabled && draft.childrenList.isEmpty()) {
                                        listOf(QuestionnaireChildItem())
                                    } else {
                                        draft.childrenList
                                    }
                                    onDraftChange(draft.copy(hasChildren = enabled, childrenList = updatedChildren))
                                },
                                switchTestTag = "switch_has_children"
                            ) {
                                draft.childrenList.forEachIndexed { index, child ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(12.dp),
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
                                                Text("Child #${index + 1}", style = MaterialTheme.typography.titleSmall)
                                                IconButton(onClick = {
                                                    val updated = draft.childrenList.toMutableList().apply { removeAt(index) }
                                                    onDraftChange(draft.copy(childrenList = updated))
                                                }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = child.name,
                                                    onValueChange = { v ->
                                                        val updated = draft.childrenList.toMutableList().apply {
                                                            set(index, child.copy(name = v))
                                                        }
                                                        onDraftChange(draft.copy(childrenList = updated))
                                                    },
                                                    label = { Text("Name") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1.5f)
                                                )
                                                OutlinedTextField(
                                                    value = child.age,
                                                    onValueChange = { v ->
                                                        val updated = draft.childrenList.toMutableList().apply {
                                                            set(index, child.copy(age = v))
                                                        }
                                                        onDraftChange(draft.copy(childrenList = updated))
                                                    },
                                                    label = { Text("Age") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Gender.values().forEach { g ->
                                                    FilterChip(
                                                        selected = child.gender == g,
                                                        onClick = {
                                                            val updated = draft.childrenList.toMutableList().apply {
                                                                set(index, child.copy(gender = g))
                                                            }
                                                            onDraftChange(draft.copy(childrenList = updated))
                                                        },
                                                        label = { Text(g.label, style = MaterialTheme.typography.labelSmall) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDraftChange(draft.copy(childrenList = draft.childrenList + QuestionnaireChildItem()))
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Child")
                                }
                            }
                        }

                        item {
                            CalmToggleSectionCard(
                                title = "Siblings",
                                checked = draft.hasSiblings,
                                onCheckedChange = { enabled ->
                                    val updatedSibs = if (enabled && draft.siblingsList.isEmpty()) {
                                        listOf(QuestionnaireSiblingItem())
                                    } else {
                                        draft.siblingsList
                                    }
                                    onDraftChange(draft.copy(hasSiblings = enabled, siblingsList = updatedSibs))
                                },
                                switchTestTag = "switch_has_siblings"
                            ) {
                                draft.siblingsList.forEachIndexed { index, sib ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(12.dp),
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
                                                Text("Sibling #${index + 1}", style = MaterialTheme.typography.titleSmall)
                                                IconButton(onClick = {
                                                    val updated = draft.siblingsList.toMutableList().apply { removeAt(index) }
                                                    onDraftChange(draft.copy(siblingsList = updated))
                                                }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = sib.name,
                                                    onValueChange = { v ->
                                                        val updated = draft.siblingsList.toMutableList().apply {
                                                            set(index, sib.copy(name = v))
                                                        }
                                                        onDraftChange(draft.copy(siblingsList = updated))
                                                    },
                                                    label = { Text("Name") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1.5f)
                                                )
                                                OutlinedTextField(
                                                    value = sib.age,
                                                    onValueChange = { v ->
                                                        val updated = draft.siblingsList.toMutableList().apply {
                                                            set(index, sib.copy(age = v))
                                                        }
                                                        onDraftChange(draft.copy(siblingsList = updated))
                                                    },
                                                    label = { Text("Age") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Gender.values().forEach { g ->
                                                    FilterChip(
                                                        selected = sib.gender == g,
                                                        onClick = {
                                                            val updated = draft.siblingsList.toMutableList().apply {
                                                                set(index, sib.copy(gender = g))
                                                            }
                                                            onDraftChange(draft.copy(siblingsList = updated))
                                                        },
                                                        label = { Text(g.label, style = MaterialTheme.typography.labelSmall) }
                                                    )
                                                }
                                            }
                                            Text("Bond with client", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            RelationshipTypePicker(
                                                selected = sib.relationshipWithClient,
                                                onSelected = { rel ->
                                                    val updated = draft.siblingsList.toMutableList().apply {
                                                        set(index, sib.copy(relationshipWithClient = rel))
                                                    }
                                                    onDraftChange(draft.copy(siblingsList = updated))
                                                }
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDraftChange(draft.copy(siblingsList = draft.siblingsList + QuestionnaireSiblingItem()))
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Sibling")
                                }
                            }
                        }

                        item {
                            CalmToggleSectionCard(
                                title = "Parents Generation",
                                checked = draft.includeParents,
                                onCheckedChange = { onDraftChange(draft.copy(includeParents = it)) },
                                switchTestTag = "switch_include_parents"
                            ) {
                                Text("Mother", style = MaterialTheme.typography.titleSmall)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = draft.motherName,
                                        onValueChange = { onDraftChange(draft.copy(motherName = it)) },
                                        label = { Text("Mother Name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.5f)
                                    )
                                    OutlinedTextField(
                                        value = draft.motherAge,
                                        onValueChange = { onDraftChange(draft.copy(motherAge = it)) },
                                        label = { Text("Age") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                FilterChip(
                                    selected = draft.motherIsDeceased,
                                    onClick = { onDraftChange(draft.copy(motherIsDeceased = !draft.motherIsDeceased)) },
                                    label = { Text(if (draft.motherIsDeceased) "Deceased (X)" else "Living") }
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Text("Father", style = MaterialTheme.typography.titleSmall)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = draft.fatherName,
                                        onValueChange = { onDraftChange(draft.copy(fatherName = it)) },
                                        label = { Text("Father Name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.5f)
                                    )
                                    OutlinedTextField(
                                        value = draft.fatherAge,
                                        onValueChange = { onDraftChange(draft.copy(fatherAge = it)) },
                                        label = { Text("Age") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                FilterChip(
                                    selected = draft.fatherIsDeceased,
                                    onClick = { onDraftChange(draft.copy(fatherIsDeceased = !draft.fatherIsDeceased)) },
                                    label = { Text(if (draft.fatherIsDeceased) "Deceased (X)" else "Living") }
                                )

                                Text("Parents' union status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    UnionType.values().forEach { u ->
                                        FilterChip(
                                            selected = draft.parentsUnionType == u,
                                            onClick = { onDraftChange(draft.copy(parentsUnionType = u)) },
                                            label = { Text(u.displayName, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            CalmToggleSectionCard(
                                title = "Step-Parents",
                                checked = draft.hasStepParents,
                                onCheckedChange = { enabled ->
                                    val updated = if (enabled && draft.stepParentsList.isEmpty()) {
                                        listOf(QuestionnaireStepParentItem())
                                    } else {
                                        draft.stepParentsList
                                    }
                                    onDraftChange(
                                        draft.copy(
                                            hasStepParents = enabled,
                                            includeParents = if (enabled) true else draft.includeParents,
                                            stepParentsList = updated
                                        )
                                    )
                                },
                                switchTestTag = "switch_has_step_parents"
                            ) {
                                draft.stepParentsList.forEachIndexed { index, stepParent ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(12.dp),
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
                                                Text("Step-Parent #${index + 1}", style = MaterialTheme.typography.titleSmall)
                                                IconButton(onClick = {
                                                    val updated = draft.stepParentsList.toMutableList().apply { removeAt(index) }
                                                    onDraftChange(draft.copy(stepParentsList = updated))
                                                }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete Step-Parent", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = stepParent.name,
                                                    onValueChange = { v ->
                                                        val updated = draft.stepParentsList.toMutableList().apply {
                                                            set(index, stepParent.copy(name = v))
                                                        }
                                                        onDraftChange(draft.copy(stepParentsList = updated))
                                                    },
                                                    label = { Text("Name") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1.5f)
                                                )
                                                OutlinedTextField(
                                                    value = stepParent.age,
                                                    onValueChange = { v ->
                                                        val updated = draft.stepParentsList.toMutableList().apply {
                                                            set(index, stepParent.copy(age = v))
                                                        }
                                                        onDraftChange(draft.copy(stepParentsList = updated))
                                                    },
                                                    label = { Text("Age") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Text("Partner of", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf("MOTHER" to "Mother's Partner", "FATHER" to "Father's Partner").forEach { (key, label) ->
                                                    FilterChip(
                                                        selected = stepParent.partnerOfParent == key,
                                                        onClick = {
                                                            val updated = draft.stepParentsList.toMutableList().apply {
                                                                set(index, stepParent.copy(partnerOfParent = key))
                                                            }
                                                            onDraftChange(draft.copy(stepParentsList = updated))
                                                        },
                                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                                    )
                                                }
                                                FilterChip(
                                                    selected = stepParent.isDeceased,
                                                    onClick = {
                                                        val updated = draft.stepParentsList.toMutableList().apply {
                                                            set(index, stepParent.copy(isDeceased = !stepParent.isDeceased))
                                                        }
                                                        onDraftChange(draft.copy(stepParentsList = updated))
                                                    },
                                                    label = { Text(if (stepParent.isDeceased) "Deceased (X)" else "Living", style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Gender.values().forEach { g ->
                                                    FilterChip(
                                                        selected = stepParent.gender == g,
                                                        onClick = {
                                                            val updated = draft.stepParentsList.toMutableList().apply {
                                                                set(index, stepParent.copy(gender = g))
                                                            }
                                                            onDraftChange(draft.copy(stepParentsList = updated))
                                                        },
                                                        label = { Text(g.label, style = MaterialTheme.typography.labelSmall) }
                                                    )
                                                }
                                            }
                                            Text("Bond with client", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            RelationshipTypePicker(
                                                selected = stepParent.relationshipWithClient,
                                                onSelected = { rel ->
                                                    val updated = draft.stepParentsList.toMutableList().apply {
                                                        set(index, stepParent.copy(relationshipWithClient = rel))
                                                    }
                                                    onDraftChange(draft.copy(stepParentsList = updated))
                                                }
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDraftChange(draft.copy(stepParentsList = draft.stepParentsList + QuestionnaireStepParentItem()))
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("add_step_parent_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Step-Parent")
                                }
                            }
                        }

                        item {
                            CalmToggleSectionCard(
                                title = "Grandparents, Aunts & Uncles",
                                checked = draft.hasExtendedFamily,
                                onCheckedChange = { enabled ->
                                    val updated = if (enabled && draft.extendedFamilyList.isEmpty()) {
                                        listOf(QuestionnaireExtendedRelativeItem())
                                    } else {
                                        draft.extendedFamilyList
                                    }
                                    onDraftChange(
                                        draft.copy(
                                            hasExtendedFamily = enabled,
                                            includeParents = if (enabled) true else draft.includeParents,
                                            extendedFamilyList = updated
                                        )
                                    )
                                },
                                switchTestTag = "switch_has_extended_family"
                            ) {
                                draft.extendedFamilyList.forEachIndexed { index, relItem ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(12.dp),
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
                                                Text(relItem.role.displayName, style = MaterialTheme.typography.titleSmall)
                                                IconButton(onClick = {
                                                    val updated = draft.extendedFamilyList.toMutableList().apply { removeAt(index) }
                                                    onDraftChange(draft.copy(extendedFamilyList = updated))
                                                }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete Extended Relative", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                            Text("Family role", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                ExtendedRelativeRole.entries.forEach { role ->
                                                    FilterChip(
                                                        selected = relItem.role == role,
                                                        onClick = {
                                                            val updated = draft.extendedFamilyList.toMutableList().apply {
                                                                set(index, relItem.copy(role = role, gender = role.defaultGender))
                                                            }
                                                            onDraftChange(draft.copy(extendedFamilyList = updated))
                                                        },
                                                        label = { Text(role.displayName, style = MaterialTheme.typography.labelSmall) }
                                                    )
                                                }
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = relItem.name,
                                                    onValueChange = { v ->
                                                        val updated = draft.extendedFamilyList.toMutableList().apply {
                                                            set(index, relItem.copy(name = v))
                                                        }
                                                        onDraftChange(draft.copy(extendedFamilyList = updated))
                                                    },
                                                    label = { Text("Name") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1.5f)
                                                )
                                                OutlinedTextField(
                                                    value = relItem.age,
                                                    onValueChange = { v ->
                                                        val updated = draft.extendedFamilyList.toMutableList().apply {
                                                            set(index, relItem.copy(age = v))
                                                        }
                                                        onDraftChange(draft.copy(extendedFamilyList = updated))
                                                    },
                                                    label = { Text("Age") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            FilterChip(
                                                selected = relItem.isDeceased,
                                                onClick = {
                                                    val updated = draft.extendedFamilyList.toMutableList().apply {
                                                        set(index, relItem.copy(isDeceased = !relItem.isDeceased))
                                                    }
                                                    onDraftChange(draft.copy(extendedFamilyList = updated))
                                                },
                                                label = { Text(if (relItem.isDeceased) "Deceased (X)" else "Living") }
                                            )
                                            Text("Bond with client", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            RelationshipTypePicker(
                                                selected = relItem.relationshipWithClient,
                                                onSelected = { rel ->
                                                    val updated = draft.extendedFamilyList.toMutableList().apply {
                                                        set(index, relItem.copy(relationshipWithClient = rel))
                                                    }
                                                    onDraftChange(draft.copy(extendedFamilyList = updated))
                                                }
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDraftChange(draft.copy(extendedFamilyList = draft.extendedFamilyList + QuestionnaireExtendedRelativeItem()))
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("add_extended_relative_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Grandparent / Aunt / Uncle")
                                }
                            }
                        }
                    } else if (stepIdx == 20) {
                        // Step 21: Emotional Dynamics & Review
                        if (draft.includeParents) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "Client <---> ${draft.motherName.ifBlank { "Mother" }}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        RelationshipTypePicker(
                                            selected = draft.clientMotherBond,
                                            onSelected = { onDraftChange(draft.copy(clientMotherBond = it)) }
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Text(
                                            text = "Client <---> ${draft.fatherName.ifBlank { "Father" }}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        RelationshipTypePicker(
                                            selected = draft.clientFatherBond,
                                            onSelected = { onDraftChange(draft.copy(clientFatherBond = it)) }
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Text(
                                            text = "${draft.motherName.ifBlank { "Mother" }} <---> ${draft.fatherName.ifBlank { "Father" }}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        RelationshipTypePicker(
                                            selected = draft.parentsBond,
                                            onSelected = { onDraftChange(draft.copy(parentsBond = it)) }
                                        )
                                    }
                                }
                            }
                        }

                        // Highlight any items flagged "Revisit later" so clinician can jump straight back
                        val revisitSteps = steps.filter { meta ->
                            meta.promptKeys.any { draft.bps.revisitPromptKeys.contains(it) }
                        }
                        if (revisitSteps.isNotEmpty()) {
                            item {
                                val isDark = isSystemInDarkTheme()
                                Surface(
                                    color = if (isDark) RevisitAmberDarkBg else RevisitAmberBg,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.Bookmark,
                                                contentDescription = null,
                                                tint = if (isDark) RevisitAmberDarkText else RevisitAmberText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Flagged to revisit (${revisitSteps.size})",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isDark) RevisitAmberDarkText else RevisitAmberText
                                            )
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            revisitSteps.forEach { rStep ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = { onDraftChange(draft.copy(currentStep = rStep.index)) },
                                                    label = { Text("${rStep.index + 1}. ${rStep.shortLabel}") }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Calm Readiness Summary Card
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = draft.bps.clientName.ifBlank { "New Client Assessment" },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    if (draft.bps.workerName.isNotBlank()) {
                                        Text(
                                            text = "Worker: ${draft.bps.workerName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = "Eco-Map systems ready: ${draft.ecoMapNodes.count { it.label.isNotBlank() }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Genogram members ready for automatic layout: $familyMemberCount",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live glowing Client Pointer overlay synced from the locked Client Viewer tablet
            ClientPointerOverlay(
                pointer = clientPointer,
                expectedViewMode = ClientViewMode.GUIDED_STEP
            )
            }
        }
    }
    }

    // Step Jump / Overview Sheet
    if (showOverviewSheet) {
        InterviewOverviewSheet(
            steps = steps,
            currentStep = safeStep,
            bps = draft.bps,
            ecoMapCount = draft.ecoMapNodes.count { it.label.isNotBlank() },
            familyCount = familyMemberCount - 1,
            onStepSelected = { idx ->
                onDraftChange(draft.copy(currentStep = idx))
                showOverviewSheet = false
            },
            onDismiss = { showOverviewSheet = false }
        )
    }
}

@Composable
private fun CalmToggleSectionCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier.testTag(switchTestTag)
                )
            }
            if (checked) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InterviewOverviewSheet(
    steps: List<InterviewStepMeta>,
    currentStep: Int,
    bps: BiopsychosocialAssessment,
    ecoMapCount: Int,
    familyCount: Int,
    onStepSelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("interview_overview_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Interview Overview",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Jump to any section or return to prompts marked to revisit later.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
            ) {
                itemsIndexed(steps) { idx, meta ->
                    val status = InterviewCatalog.stepStatus(meta, bps, ecoMapCount, familyCount)
                    val isSelected = idx == currentStep
                    Surface(
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.background
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onStepSelected(idx) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = meta.domain,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${idx + 1}. ${meta.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val (pillBg, pillText) = when (status) {
                                PromptStatus.ANSWERED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                PromptStatus.REVISIT -> (if (isDark) RevisitAmberDarkBg else RevisitAmberBg) to (if (isDark) RevisitAmberDarkText else RevisitAmberText)
                                PromptStatus.NA -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                PromptStatus.UNANSWERED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(color = pillBg, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pillText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PsychologicalTagSelector(
    selectedTags: List<PsychologicalTag>,
    onTagToggled: (PsychologicalTag) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        PsychologicalTag.values().forEach { tag ->
            val isSelected = selectedTags.contains(tag)
            FilterChip(
                selected = isSelected,
                onClick = { onTagToggled(tag) },
                label = { Text(tag.displayName, style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MedicalTagSelector(
    selectedTags: List<MedicalTag>,
    onTagToggled: (MedicalTag) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        MedicalTag.values().forEach { tag ->
            val isSelected = selectedTags.contains(tag)
            FilterChip(
                selected = isSelected,
                onClick = { onTagToggled(tag) },
                label = { Text(tag.displayName, style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RelationshipTypePicker(
    selected: EmotionalRelationshipType,
    onSelected: (EmotionalRelationshipType) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        listOf(
            EmotionalRelationshipType.HARMONIOUS,
            EmotionalRelationshipType.CLOSE,
            EmotionalRelationshipType.VERY_CLOSE_FUSED,
            EmotionalRelationshipType.CONFLICTUAL,
            EmotionalRelationshipType.DISTANT,
            EmotionalRelationshipType.CUT_OFF
        ).forEach { type ->
            FilterChip(
                selected = selected == type,
                onClick = { onSelected(type) },
                label = { Text(type.displayName, style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
}

fun compileGuidedCase(draft: InterviewDraftState): GenogramCase {
    val bps = draft.bps
    val caseId = draft.draftCaseId
    val members = mutableListOf<Person>()
    val unions = mutableListOf<FamilyUnion>()
    val emotionalRels = mutableListOf<EmotionalRelationship>()
    val currentYear = BiopsychosocialHelper.currentYear()

    val cleanClientName = bps.clientName.trim().ifBlank { "Client" }
    val nameParts = cleanClientName.split(" ", limit = 2)
    val ipFirstName = nameParts.first()
    val ipLastName = nameParts.getOrNull(1) ?: ""

    val ip = Person(
        id = "$caseId-ip",
        caseId = caseId,
        firstName = ipFirstName,
        lastName = ipLastName,
        gender = bps.gender ?: Gender.UNKNOWN,
        birthYear = bps.parsedBirthYear(),
        isIndexPerson = true,
        generation = 2,
        birthOrder = 1,
        psychologicalTags = draft.ipPsychTags.toList(),
        medicalTags = draft.ipMedTags.toList(),
        occupation = if (BiopsychosocialHelper.isMeaningfulAnswer(bps.employmentStatusSchedule)) {
            bps.employmentStatusSchedule
        } else "",
        notes = listOf(bps.presentingProblem, bps.impressions)
            .filter { BiopsychosocialHelper.isMeaningfulAnswer(it) }
            .joinToString("\n")
    )
    members.add(ip)

    var partnerPerson: Person? = null
    if (draft.hasPartner && draft.partnerName.isNotBlank()) {
        val partner = Person(
            id = "$caseId-partner",
            caseId = caseId,
            firstName = draft.partnerName.trim(),
            gender = draft.partnerGender,
            birthYear = draft.partnerAge.toIntOrNull()?.let { currentYear - it },
            generation = 2,
            birthOrder = 1,
            psychologicalTags = draft.partnerPsychTags.toList()
        )
        members.add(partner)
        partnerPerson = partner
        emotionalRels.add(
            EmotionalRelationship(
                caseId = caseId,
                person1Id = ip.id,
                person2Id = partner.id,
                type = draft.partnerRelationshipType
            )
        )
    }

    val childIds = mutableListOf<String>()
    if (draft.hasChildren) {
        draft.childrenList.forEachIndexed { index, childItem ->
            if (childItem.name.isNotBlank()) {
                val childPerson = Person(
                    id = childItem.id,
                    caseId = caseId,
                    firstName = childItem.name.trim(),
                    gender = childItem.gender,
                    birthYear = childItem.age.toIntOrNull()?.let { currentYear - it },
                    generation = 3,
                    birthOrder = index + 1,
                    psychologicalTags = childItem.conditions
                )
                members.add(childPerson)
                childIds.add(childPerson.id)
                emotionalRels.add(
                    EmotionalRelationship(
                        caseId = caseId,
                        person1Id = ip.id,
                        person2Id = childPerson.id,
                        type = EmotionalRelationshipType.HARMONIOUS
                    )
                )
            }
        }
    }

    if (partnerPerson != null) {
        unions.add(
            FamilyUnion(
                caseId = caseId,
                partner1Id = if (ip.gender == Gender.MALE) ip.id else partnerPerson.id,
                partner2Id = if (ip.gender == Gender.MALE) partnerPerson.id else ip.id,
                unionType = draft.partnerUnionType,
                marriageYear = draft.marriageYear.toIntOrNull(),
                childrenIds = childIds
            )
        )
    }

    val siblingIds = mutableListOf<String>()
    if (draft.hasSiblings) {
        draft.siblingsList.forEachIndexed { index, sibItem ->
            if (sibItem.name.isNotBlank()) {
                val sibPerson = Person(
                    id = sibItem.id,
                    caseId = caseId,
                    firstName = sibItem.name.trim(),
                    gender = sibItem.gender,
                    birthYear = sibItem.age.toIntOrNull()?.let { currentYear - it },
                    generation = 2,
                    birthOrder = index + 2,
                    psychologicalTags = sibItem.conditions
                )
                members.add(sibPerson)
                siblingIds.add(sibPerson.id)
                emotionalRels.add(
                    EmotionalRelationship(
                        caseId = caseId,
                        person1Id = ip.id,
                        person2Id = sibPerson.id,
                        type = sibItem.relationshipWithClient
                    )
                )
            }
        }
    }

    var motherPerson: Person? = null
    var fatherPerson: Person? = null
    if (draft.includeParents || draft.hasStepParents || draft.hasExtendedFamily) {
        val mother = Person(
            id = "$caseId-mother",
            caseId = caseId,
            firstName = draft.motherName.trim().ifBlank { "Mother" },
            gender = Gender.FEMALE,
            birthYear = draft.motherAge.toIntOrNull()?.let { currentYear - it },
            isDeceased = draft.motherIsDeceased,
            generation = 1,
            birthOrder = 2,
            psychologicalTags = draft.motherPsychTags.toList()
        )
        val father = Person(
            id = "$caseId-father",
            caseId = caseId,
            firstName = draft.fatherName.trim().ifBlank { "Father" },
            gender = Gender.MALE,
            birthYear = draft.fatherAge.toIntOrNull()?.let { currentYear - it },
            isDeceased = draft.fatherIsDeceased,
            generation = 1,
            birthOrder = 1,
            psychologicalTags = draft.fatherPsychTags.toList()
        )
        motherPerson = mother
        fatherPerson = father
        members.add(mother)
        members.add(father)

        unions.add(
            FamilyUnion(
                caseId = caseId,
                partner1Id = father.id,
                partner2Id = mother.id,
                unionType = draft.parentsUnionType,
                childrenIds = listOf(ip.id) + siblingIds
            )
        )

        emotionalRels.add(
            EmotionalRelationship(caseId = caseId, person1Id = ip.id, person2Id = mother.id, type = draft.clientMotherBond)
        )
        emotionalRels.add(
            EmotionalRelationship(caseId = caseId, person1Id = ip.id, person2Id = father.id, type = draft.clientFatherBond)
        )
        emotionalRels.add(
            EmotionalRelationship(caseId = caseId, person1Id = father.id, person2Id = mother.id, type = draft.parentsBond)
        )
    }

    // Step-parents (Generation 1, paired with Mother or Father)
    if (draft.hasStepParents && motherPerson != null && fatherPerson != null) {
        draft.stepParentsList.forEachIndexed { idx, sp ->
            if (sp.name.isNotBlank()) {
                val stepPerson = Person(
                    id = sp.id,
                    caseId = caseId,
                    firstName = sp.name.trim(),
                    gender = sp.gender,
                    birthYear = sp.age.toIntOrNull()?.let { currentYear - it },
                    isDeceased = sp.isDeceased,
                    generation = 1,
                    birthOrder = 10 + idx,
                    notes = if (sp.partnerOfParent == "FATHER") "Step-parent (Father's partner)" else "Step-parent (Mother's partner)"
                )
                members.add(stepPerson)
                val anchorParent = if (sp.partnerOfParent == "FATHER") fatherPerson else motherPerson
                unions.add(
                    FamilyUnion(
                        caseId = caseId,
                        partner1Id = anchorParent.id,
                        partner2Id = stepPerson.id,
                        unionType = UnionType.MARRIED
                    )
                )
                emotionalRels.add(
                    EmotionalRelationship(
                        caseId = caseId,
                        person1Id = ip.id,
                        person2Id = stepPerson.id,
                        type = sp.relationshipWithClient
                    )
                )
            }
        }
    }

    // Extended Family: Grandparents (Gen 0) and Aunts / Uncles (Gen 1)
    if (draft.hasExtendedFamily) {
        val maternalGpIds = mutableListOf<String>()
        val paternalGpIds = mutableListOf<String>()
        val maternalAuntUncleIds = mutableListOf<String>()
        val paternalAuntUncleIds = mutableListOf<String>()

        draft.extendedFamilyList.forEachIndexed { idx, relItem ->
            if (relItem.name.isNotBlank()) {
                val person = Person(
                    id = relItem.id,
                    caseId = caseId,
                    firstName = relItem.name.trim(),
                    gender = relItem.gender,
                    birthYear = relItem.age.toIntOrNull()?.let { currentYear - it },
                    isDeceased = relItem.isDeceased,
                    generation = relItem.role.generation,
                    birthOrder = idx + 1,
                    notes = relItem.role.displayName
                )
                members.add(person)
                when (relItem.role) {
                    ExtendedRelativeRole.MATERNAL_GRANDMOTHER,
                    ExtendedRelativeRole.MATERNAL_GRANDFATHER -> maternalGpIds.add(person.id)
                    ExtendedRelativeRole.PATERNAL_GRANDMOTHER,
                    ExtendedRelativeRole.PATERNAL_GRANDFATHER -> paternalGpIds.add(person.id)
                    ExtendedRelativeRole.MATERNAL_AUNT,
                    ExtendedRelativeRole.MATERNAL_UNCLE -> maternalAuntUncleIds.add(person.id)
                    ExtendedRelativeRole.PATERNAL_AUNT,
                    ExtendedRelativeRole.PATERNAL_UNCLE -> paternalAuntUncleIds.add(person.id)
                }
                emotionalRels.add(
                    EmotionalRelationship(
                        caseId = caseId,
                        person1Id = ip.id,
                        person2Id = person.id,
                        type = relItem.relationshipWithClient
                    )
                )
            }
        }

        if (maternalGpIds.size >= 2) {
            unions.add(
                FamilyUnion(
                    caseId = caseId,
                    partner1Id = maternalGpIds[0],
                    partner2Id = maternalGpIds[1],
                    unionType = UnionType.MARRIED,
                    childrenIds = listOfNotNull(motherPerson?.id) + maternalAuntUncleIds
                )
            )
        }
        if (paternalGpIds.size >= 2) {
            unions.add(
                FamilyUnion(
                    caseId = caseId,
                    partner1Id = paternalGpIds[0],
                    partner2Id = paternalGpIds[1],
                    unionType = UnionType.MARRIED,
                    childrenIds = listOfNotNull(fatherPerson?.id) + paternalAuntUncleIds
                )
            )
        }
    }

    val effectiveEcoNodes = if (draft.ecoMapNodes.any { it.label.isNotBlank() }) {
        draft.ecoMapNodes.filter { it.label.isNotBlank() }
    } else {
        BiopsychosocialHelper.deriveDefaultEcoMapNodes(bps)
    }

    return GenogramCase(
        id = caseId,
        title = "$cleanClientName Assessment",
        clientCode = "BPS-${(caseId.hashCode().and(0xFFFF) % 9000 + 1000)}",
        createdDate = bps.assessmentDate.ifBlank { "Current Session" },
        therapistNotes = bps.impressions.ifBlank { bps.presentingProblem },
        indexPersonId = ip.id,
        members = members,
        unions = unions,
        emotionalRelationships = emotionalRels,
        biopsychosocial = bps,
        ecoMapNodes = effectiveEcoNodes
    )
}
