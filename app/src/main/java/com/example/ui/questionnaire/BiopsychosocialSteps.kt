package com.example.ui.questionnaire

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardVoice
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BiopsychosocialAssessment
import com.example.model.BiopsychosocialPromptKeys
import com.example.model.FollowUpDetail
import com.example.model.Gender
import com.example.model.MedicalTag
import com.example.model.PsychologicalTag
import com.example.ui.theme.RevisitAmberBg
import com.example.ui.theme.RevisitAmberDarkBg
import com.example.ui.theme.RevisitAmberDarkText
import com.example.ui.theme.RevisitAmberText
import com.example.viewmodel.WorkspaceTab

@Composable
internal fun CalmStepHeader(
    meta: InterviewStepMeta,
    stepNumber: Int,
    totalSteps: Int,
    onOpenMapShortcut: (WorkspaceTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = meta.domain.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Text(
                text = "$stepNumber of $totalSteps",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = meta.title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = meta.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (meta.interviewerCues.isNotEmpty()) {
            CollapsibleInterviewerCue(
                stepKey = meta.index,
                cues = meta.interviewerCues
            )
        }

        if (meta.mapShortcut != MapShortcutType.NONE) {
            GentleMapShortcutRow(
                shortcut = meta.mapShortcut,
                onOpenMapShortcut = onOpenMapShortcut
            )
        }
    }
}

@Composable
internal fun CollapsibleInterviewerCue(
    stepKey: Int,
    cues: List<String>,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable(stepKey) { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
            .testTag("interviewer_cue_toggle")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Interviewer conversation cues",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Hide cues" else "Show cues",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cues.forEach { cue ->
                        Text(
                            text = cue,
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun GentleMapShortcutRow(
    shortcut: MapShortcutType,
    onOpenMapShortcut: (WorkspaceTab) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (shortcut == MapShortcutType.GENOGRAM || shortcut == MapShortcutType.BOTH) {
            Surface(
                onClick = { onOpenMapShortcut(WorkspaceTab.GENOGRAM) },
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("shortcut_open_genogram")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountTree,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Update Genogram",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        if (shortcut == MapShortcutType.ECO_MAP || shortcut == MapShortcutType.BOTH) {
            Surface(
                onClick = { onOpenMapShortcut(WorkspaceTab.ECO_MAP) },
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("shortcut_open_ecomap")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Update Eco-Map",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalmInterviewPromptCard(
    promptKey: String,
    question: String,
    value: String,
    onValueChange: (String) -> Unit,
    bps: BiopsychosocialAssessment,
    onUpdateBps: (BiopsychosocialAssessment) -> Unit,
    modifier: Modifier = Modifier,
    helperHint: String? = null,
    minLines: Int = 3,
    allowNa: Boolean = true,
    allowFollowUp: Boolean = true,
    fieldTestTag: String? = null
) {
    val isNa = value.trim().equals("N/A", ignoreCase = true)
    val isRevisit = bps.revisitPromptKeys.contains(promptKey)
    val followUp = bps.followUpFor(promptKey)
    var showFollowUp by rememberSaveable(promptKey) { mutableStateOf(followUp.hasContent()) }
    val isDark = isSystemInDarkTheme()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isRevisit) {
                if (isDark) RevisitAmberDarkText.copy(alpha = 0.45f) else RevisitAmberText.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Active prompt headline
            Text(
                text = question,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (helperHint != null) {
                Text(
                    text = helperHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Quiet status badge if flagged for revisit
            if (isRevisit) {
                Surface(
                    color = if (isDark) RevisitAmberDarkBg else RevisitAmberBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Marked to revisit later",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) RevisitAmberDarkText else RevisitAmberText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Main response input — primary visual focus
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = {
                    Text(
                        text = "Record client response in their own words…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                },
                minLines = minLines,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (fieldTestTag != null) it.testTag(fieldTestTag) else it }
            )

            // Visually quiet secondary actions row (wraps cleanly on compact screens or large fonts)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (allowNa) {
                    FilterChip(
                        selected = isNa,
                        onClick = { onValueChange(if (isNa) "" else "N/A") },
                        label = {
                            Text(
                                text = "N/A",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isNa,
                            borderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("na_toggle_$promptKey")
                    )
                }

                FilterChip(
                    selected = isRevisit,
                    onClick = { onUpdateBps(bps.toggleRevisit(promptKey)) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isRevisit) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "Revisit later",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        selectedContainerColor = if (isDark) RevisitAmberDarkBg else RevisitAmberBg,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedLabelColor = if (isDark) RevisitAmberDarkText else RevisitAmberText
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isRevisit,
                        borderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.testTag("revisit_toggle_$promptKey")
                )

                if (allowFollowUp) {
                    TextButton(
                        onClick = { showFollowUp = !showFollowUp },
                        modifier = Modifier.testTag("followup_toggle_$promptKey")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                showFollowUp -> "Hide details"
                                followUp.hasContent() -> "Follow-up noted"
                                else -> "Add follow-up"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Progressive disclosure optional follow-up notes
            if (allowFollowUp) {
                AnimatedVisibility(
                    visible = showFollowUp,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Optional follow-up details",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                QuietFollowUpField(
                                    label = "Onset",
                                    value = followUp.onset,
                                    onValueChange = {
                                        onUpdateBps(bps.updateFollowUp(promptKey, followUp.copy(onset = it)))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                QuietFollowUpField(
                                    label = "Duration",
                                    value = followUp.duration,
                                    onValueChange = {
                                        onUpdateBps(bps.updateFollowUp(promptKey, followUp.copy(duration = it)))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                QuietFollowUpField(
                                    label = "Frequency",
                                    value = followUp.frequency,
                                    onValueChange = {
                                        onUpdateBps(bps.updateFollowUp(promptKey, followUp.copy(frequency = it)))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                QuietFollowUpField(
                                    label = "Context",
                                    value = followUp.context,
                                    onValueChange = {
                                        onUpdateBps(bps.updateFollowUp(promptKey, followUp.copy(context = it)))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuietFollowUpField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = modifier
    )
}

@Composable
private fun CalmCompactField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowNa: Boolean = true,
    placeholder: String? = null,
    fieldTestTag: String? = null
) {
    val isNa = value.trim().equals("N/A", ignoreCase = true)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (allowNa) {
                Text(
                    text = if (isNa) "Clear N/A" else "Mark N/A",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onValueChange(if (isNa) "" else "N/A") }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder != null) {
                {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                unfocusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.4f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .let { if (fieldTestTag != null) it.testTag(fieldTestTag) else it }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.identifyingInfoStep(
    bps: BiopsychosocialAssessment,
    onUpdate: (BiopsychosocialAssessment) -> Unit
) {
    item {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dictation_tip_banner")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardVoice,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Voice-to-text ready: Tap the microphone on your keyboard inside any field to dictate notes hands-free.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    item {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CalmCompactField(
                    label = "Client Name / Identifier *",
                    value = bps.clientName,
                    onValueChange = { onUpdate(bps.copy(clientName = it)) },
                    allowNa = false,
                    fieldTestTag = "input_bps_client_name"
                )
                CalmCompactField(
                    label = "Pronouns",
                    value = bps.pronouns,
                    onValueChange = { onUpdate(bps.copy(pronouns = it)) },
                    placeholder = "e.g., she/her, they/them, he/him",
                    fieldTestTag = "input_bps_pronouns"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CalmCompactField(
                        label = "Worker Name",
                        value = bps.workerName,
                        onValueChange = { onUpdate(bps.copy(workerName = it)) },
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_bps_worker_name"
                    )
                    CalmCompactField(
                        label = "Date",
                        value = bps.assessmentDate,
                        onValueChange = { onUpdate(bps.copy(assessmentDate = it)) },
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_bps_date"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CalmCompactField(
                        label = "Birth Date",
                        value = bps.birthDate,
                        onValueChange = { onUpdate(bps.copy(birthDate = it)) },
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_bps_birth_date"
                    )
                    CalmCompactField(
                        label = "Ethnic Background",
                        value = bps.ethnicBackground,
                        onValueChange = { onUpdate(bps.copy(ethnicBackground = it)) },
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_bps_ethnic_background"
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Gender (Genogram Symbol Shape)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Gender.values().forEach { g ->
                            FilterChip(
                                selected = bps.gender == g,
                                onClick = { onUpdate(bps.copy(gender = g)) },
                                label = { Text(g.label) },
                                modifier = Modifier.testTag("gender_chip_${g.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.renderBiopsychosocialStep(
    stepIndex: Int,
    bps: BiopsychosocialAssessment,
    onUpdate: (BiopsychosocialAssessment) -> Unit,
    selectedMedTags: List<MedicalTag>,
    onToggleMedTag: (MedicalTag) -> Unit,
    selectedPsychTags: List<PsychologicalTag>,
    onTogglePsychTag: (PsychologicalTag) -> Unit
) {
    when (stepIndex) {
        0 -> identifyingInfoStep(bps = bps, onUpdate = onUpdate)

        1 -> item {
            CalmInterviewPromptCard(
                promptKey = BiopsychosocialPromptKeys.PRESENTING_PROBLEM,
                question = "Presenting problem",
                helperHint = "Note why the client is participating today, or mark N/A if no acute concern is present.",
                value = bps.presentingProblem,
                onValueChange = { onUpdate(bps.copy(presentingProblem = it)) },
                bps = bps,
                onUpdateBps = onUpdate,
                minLines = 4,
                fieldTestTag = "input_bps_presenting_problem"
            )
        }

        2 -> item {
            CalmInterviewPromptCard(
                promptKey = BiopsychosocialPromptKeys.MENTAL_HEALTH_COPING,
                question = "Mental health status: daily functioning, general coping, resilience, and daily stress management",
                value = bps.mentalHealthStatusOverview,
                onValueChange = { onUpdate(bps.copy(mentalHealthStatusOverview = it)) },
                bps = bps,
                onUpdateBps = onUpdate,
                minLines = 4,
                fieldTestTag = "input_bps_mental_health_overview"
            )
        }

        3 -> item {
            CalmInterviewPromptCard(
                promptKey = BiopsychosocialPromptKeys.MENTAL_HEALTH_HISTORY,
                question = "Mental health history: past or current mental health concerns, symptoms, or prior care",
                value = bps.mentalHealthHistoryDetails,
                onValueChange = { onUpdate(bps.copy(mentalHealthHistoryDetails = it)) },
                bps = bps,
                onUpdateBps = onUpdate,
                minLines = 4,
                fieldTestTag = "input_bps_mental_health_history"
            )
        }

        4 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.BIO_PHYSICAL_HEALTH,
                    question = "Current physical health conditions, physical illnesses and disease, or injuries?",
                    value = bps.physicalHealthConditions,
                    onValueChange = { onUpdate(bps.copy(physicalHealthConditions = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_physical_health"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.BIO_MEDICATIONS,
                    question = "Current medications, use of pharmaceuticals, and compliance?",
                    value = bps.medicationsAndCompliance,
                    onValueChange = { onUpdate(bps.copy(medicationsAndCompliance = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_medications"
                )
            }
            item {
                CollapsibleClinicalTagDrawer(
                    title = "Optional Genogram medical tags",
                    selectedCount = selectedMedTags.size
                ) {
                    MedicalTagSelector(selectedTags = selectedMedTags, onTagToggled = onToggleMedTag)
                }
            }
        }

        5 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.BIO_LIFESTYLE,
                    question = "Exercise, nutrition, and lifestyle habits?",
                    value = bps.exerciseNutritionLifestyle,
                    onValueChange = { onUpdate(bps.copy(exerciseNutritionLifestyle = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_lifestyle"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.BIO_FAMILY_MEDICAL,
                    question = "Family medical history?",
                    value = bps.familyMedicalHistory,
                    onValueChange = { onUpdate(bps.copy(familyMedicalHistory = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_family_medical"
                )
            }
        }

        6 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.BIO_SUBSTANCE_USE,
                    question = "Substance use history (alcohol, prescription, illicit drugs)?",
                    value = bps.substanceUseHistory,
                    onValueChange = { onUpdate(bps.copy(substanceUseHistory = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    minLines = 4,
                    fieldTestTag = "input_bps_substance_use"
                )
            }
            item {
                val hasSub = selectedPsychTags.contains(PsychologicalTag.SUBSTANCE_ABUSE)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Optional Genogram notation",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilterChip(
                            selected = hasSub,
                            onClick = { onTogglePsychTag(PsychologicalTag.SUBSTANCE_ABUSE) },
                            label = { Text("Shade substance use", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        7 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.PSYCH_MOOD_AFFECT,
                    question = "Current mood, affect, and emotional regulation?",
                    value = bps.moodAffectRegulation,
                    onValueChange = { onUpdate(bps.copy(moodAffectRegulation = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_mood_affect"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.PSYCH_PSYCHIATRIC_HISTORY,
                    question = "History of psychiatric diagnoses or treatment?",
                    value = bps.psychiatricHistoryAndTreatment,
                    onValueChange = { onUpdate(bps.copy(psychiatricHistoryAndTreatment = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_psychiatric_history"
                )
            }
        }

        8 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.PSYCH_DEVELOPMENTAL,
                    question = "Developmental stage and milestone progress?",
                    value = bps.developmentalStageMilestones,
                    onValueChange = { onUpdate(bps.copy(developmentalStageMilestones = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_developmental"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.PSYCH_COPING,
                    question = "Coping strategies and stress response mechanisms?",
                    value = bps.copingAndStressResponse,
                    onValueChange = { onUpdate(bps.copy(copingAndStressResponse = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_coping"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.PSYCH_COGNITIVE,
                    question = "Intellectual functioning, cognitive abilities, perception, or memory concerns?",
                    value = bps.cognitivePerceptionMemory,
                    onValueChange = { onUpdate(bps.copy(cognitivePerceptionMemory = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_cognitive"
                )
            }
            item {
                CollapsibleClinicalTagDrawer(
                    title = "Optional Genogram psychological tags",
                    selectedCount = selectedPsychTags.size
                ) {
                    PsychologicalTagSelector(selectedTags = selectedPsychTags, onTagToggled = onTogglePsychTag)
                }
            }
        }

        9 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.SOCIAL_FAMILY_SUPPORTS,
                    question = "Family supports, primary support systems, and family relationships?",
                    value = bps.familySupportsAndRelationships,
                    onValueChange = { onUpdate(bps.copy(familySupportsAndRelationships = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_family_supports"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.SOCIAL_MARITAL_STABILITY,
                    question = "Marital / relationship status and stability?",
                    value = bps.maritalStatusAndStability,
                    onValueChange = { onUpdate(bps.copy(maritalStatusAndStability = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_marital_stability"
                )
            }
        }

        10 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.SOCIAL_NETWORK_COMMUNITY,
                    question = "Social network, friends, group membership, and community involvement?",
                    value = bps.socialNetworkCommunity,
                    onValueChange = { onUpdate(bps.copy(socialNetworkCommunity = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_social_network"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.SOCIAL_CULTURAL_IDENTITY,
                    question = "Cultural identity, culture, and influence on well-being?",
                    value = bps.culturalIdentityInfluence,
                    onValueChange = { onUpdate(bps.copy(culturalIdentityInfluence = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_cultural_identity"
                )
            }
        }

        11 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.SPIRITUAL_BELIEFS,
                    question = "Religious or spiritual beliefs, connection to a higher power, and practices?",
                    value = bps.spiritualBeliefsPractices,
                    onValueChange = { onUpdate(bps.copy(spiritualBeliefsPractices = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_spiritual_beliefs"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.SPIRITUAL_COMMUNITY,
                    question = "Participation with a faith community or spiritual group?",
                    value = bps.faithCommunityParticipation,
                    onValueChange = { onUpdate(bps.copy(faithCommunityParticipation = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_faith_community"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.SPIRITUAL_HOPE_PURPOSE,
                    question = "Sources of hope, sense of meaning, and personal purpose?",
                    value = bps.hopeMeaningPurpose,
                    onValueChange = { onUpdate(bps.copy(hopeMeaningPurpose = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_hope_meaning"
                )
            }
        }

        12 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.ENV_HOUSING_SAFETY,
                    question = "Current housing stability, safety, and immediate community environment?",
                    value = bps.housingSafetyCommunity,
                    onValueChange = { onUpdate(bps.copy(housingSafetyCommunity = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_housing"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.ENV_SCHOOL_WORKPLACE,
                    question = "School, agency, and workplace environments?",
                    value = bps.schoolAgencyWorkplace,
                    onValueChange = { onUpdate(bps.copy(schoolAgencyWorkplace = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_workplace_env"
                )
            }
        }

        13 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.ENV_FINANCIAL_NEEDS,
                    question = "Financial stability and access to basic needs (food, utilities)?",
                    value = bps.financialStabilityBasicNeeds,
                    onValueChange = { onUpdate(bps.copy(financialStabilityBasicNeeds = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_financial"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.ENV_FORMAL_RESOURCES,
                    question = "Formal support, transportation access, and community resources?",
                    value = bps.formalSupportTransportation,
                    onValueChange = { onUpdate(bps.copy(formalSupportTransportation = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_formal_support"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.ENV_STRESSORS_SAFETY,
                    question = "Environmental stressors or safety concerns in immediate surroundings?",
                    value = bps.environmentalStressorsSafety,
                    onValueChange = { onUpdate(bps.copy(environmentalStressorsSafety = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_env_stressors"
                )
            }
        }

        14 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.EMP_STATUS_SCHEDULE,
                    question = "Current employment status and work schedule?",
                    value = bps.employmentStatusSchedule,
                    onValueChange = { onUpdate(bps.copy(employmentStatusSchedule = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_employment_status"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.EMP_WORK_HISTORY,
                    question = "Work history, career achievements, or major transitions?",
                    value = bps.workHistoryTransitions,
                    onValueChange = { onUpdate(bps.copy(workHistoryTransitions = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_work_history"
                )
            }
        }

        15 -> {
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.EMP_EDUCATION_TRAINING,
                    question = "Educational background and vocational training?",
                    value = bps.educationVocationalTraining,
                    onValueChange = { onUpdate(bps.copy(educationVocationalTraining = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_education"
                )
            }
            item {
                CalmInterviewPromptCard(
                    promptKey = BiopsychosocialPromptKeys.EMP_JOB_STRESSORS,
                    question = "Job-related stressors or workplace satisfaction?",
                    value = bps.jobStressorsSatisfaction,
                    onValueChange = { onUpdate(bps.copy(jobStressorsSatisfaction = it)) },
                    bps = bps,
                    onUpdateBps = onUpdate,
                    fieldTestTag = "input_bps_job_stressors"
                )
            }
        }

        16 -> item {
            CalmInterviewPromptCard(
                promptKey = BiopsychosocialPromptKeys.STRENGTHS_PROTECTIVE,
                question = "Strengths, protective factors, and personal resources",
                helperHint = "Note personal strengths, coping wins, supportive relationships, talents, or community factors that promote resilience.",
                value = bps.strengthsAndProtectiveFactors,
                onValueChange = { onUpdate(bps.copy(strengthsAndProtectiveFactors = it)) },
                bps = bps,
                onUpdateBps = onUpdate,
                minLines = 4,
                fieldTestTag = "input_bps_strengths"
            )
        }

        17 -> item {
            CalmInterviewPromptCard(
                promptKey = BiopsychosocialPromptKeys.IMPRESSIONS,
                question = "Impressions",
                helperHint = "Private clinician synthesis of themes, resilience, and areas for ongoing support (never shown on client tablet).",
                value = bps.impressions,
                onValueChange = { onUpdate(bps.copy(impressions = it)) },
                bps = bps,
                onUpdateBps = onUpdate,
                minLines = 5,
                allowFollowUp = false,
                fieldTestTag = "input_bps_impressions"
            )
        }
    }
}

@Composable
private fun CollapsibleClinicalTagDrawer(
    title: String,
    selectedCount: Int,
    content: @Composable () -> Unit
) {
    var expanded by rememberSaveable(title) { mutableStateOf(selectedCount > 0) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedCount > 0) "$title ($selectedCount selected)" else title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    content()
                }
            }
        }
    }
}
