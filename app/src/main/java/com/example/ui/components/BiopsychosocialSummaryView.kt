package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChecklistRtl
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Print
import com.example.export.ClinicalPrintExporter
import com.example.model.BiopsychosocialAssessment
import com.example.model.BiopsychosocialPromptKeys
import com.example.model.GenogramCase
import com.example.ui.theme.RevisitAmberBg
import com.example.ui.theme.RevisitAmberDarkBg
import com.example.ui.theme.RevisitAmberDarkText
import com.example.ui.theme.RevisitAmberText

private data class SummaryEntry(
    val label: String,
    val value: String,
    val promptKey: String? = null
)

@Composable
fun BiopsychosocialSummaryView(
    genogramCase: GenogramCase,
    exportText: String,
    onResumeGuidedAssessment: () -> Unit,
    onStartNewGuidedAssessment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bps = genogramCase.biopsychosocial
    val isDark = isSystemInDarkTheme()

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("biopsychosocial_summary_view"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onResumeGuidedAssessment,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("summary_resume_guided_button")
                    ) {
                        Icon(Icons.Default.ChecklistRtl, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Resume Interview")
                    }
                    OutlinedButton(
                        onClick = onStartNewGuidedAssessment,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("summary_start_guided_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New")
                    }
                    OutlinedButton(
                        onClick = {
                            ClinicalPrintExporter.printClinicalSummary(context, genogramCase)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("summary_print_pdf_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = "Print or Save PDF", modifier = Modifier.size(17.dp))
                    }
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Biopsychosocial Assessment", exportText))
                            Toast.makeText(context, "Assessment copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("summary_copy_document_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Assessment", modifier = Modifier.size(17.dp))
                    }
                }
            }

            if (!bps.isPopulated()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No Biopsychosocial Assessment Recorded Yet",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Start or resume the guided interview to walk step by step through each biopsychosocial domain, Eco-Map, and Genogram — completely offline.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                return@LazyColumn
            }

            if (bps.revisitPromptKeys.isNotEmpty()) {
                item {
                    Surface(
                        color = if (isDark) RevisitAmberDarkBg else RevisitAmberBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = null,
                                tint = if (isDark) RevisitAmberDarkText else RevisitAmberText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${bps.revisitPromptKeys.size} prompt(s) marked to revisit later",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isDark) RevisitAmberDarkText else RevisitAmberText
                            )
                        }
                    }
                }
            }

            item {
                CalmSectionCard(
                    title = "Identifying Information",
                    bps = bps,
                    entries = listOf(
                        SummaryEntry("Client", bps.clientName),
                        SummaryEntry("Pronouns", bps.pronouns),
                        SummaryEntry("Worker", bps.workerName),
                        SummaryEntry("Date", bps.assessmentDate),
                        SummaryEntry("Birth Date", bps.birthDate),
                        SummaryEntry("Ethnic Background", bps.ethnicBackground),
                        SummaryEntry("Gender", bps.gender?.label ?: "")
                    )
                )
            }
            item {
                CalmSectionCard(
                    title = "Presenting Problem & Mental Health",
                    bps = bps,
                    entries = listOf(
                        SummaryEntry("Presenting problem", bps.presentingProblem, BiopsychosocialPromptKeys.PRESENTING_PROBLEM),
                        SummaryEntry("Daily functioning, coping & stress management", bps.mentalHealthStatusOverview, BiopsychosocialPromptKeys.MENTAL_HEALTH_COPING),
                        SummaryEntry("Mental health history & prior care", bps.mentalHealthHistoryDetails, BiopsychosocialPromptKeys.MENTAL_HEALTH_HISTORY)
                    )
                )
            }
            item {
                CalmSectionCard(
                    title = "Biological Determinants",
                    bps = bps,
                    entries = listOf(
                        SummaryEntry("Current physical health conditions, illnesses, or injuries", bps.physicalHealthConditions, BiopsychosocialPromptKeys.BIO_PHYSICAL_HEALTH),
                        SummaryEntry("Current medications and compliance", bps.medicationsAndCompliance, BiopsychosocialPromptKeys.BIO_MEDICATIONS),
                        SummaryEntry("Exercise, nutrition, and lifestyle habits", bps.exerciseNutritionLifestyle, BiopsychosocialPromptKeys.BIO_LIFESTYLE),
                        SummaryEntry("Family medical history", bps.familyMedicalHistory, BiopsychosocialPromptKeys.BIO_FAMILY_MEDICAL),
                        SummaryEntry("Substance use history (alcohol, prescription, illicit drugs)", bps.substanceUseHistory, BiopsychosocialPromptKeys.BIO_SUBSTANCE_USE)
                    )
                )
            }
            item {
                CalmSectionCard(
                    title = "Psychological Determinants",
                    bps = bps,
                    entries = listOf(
                        SummaryEntry("Current mood, affect, and emotional regulation", bps.moodAffectRegulation, BiopsychosocialPromptKeys.PSYCH_MOOD_AFFECT),
                        SummaryEntry("History of psychiatric diagnoses or treatment", bps.psychiatricHistoryAndTreatment, BiopsychosocialPromptKeys.PSYCH_PSYCHIATRIC_HISTORY),
                        SummaryEntry("Developmental stage and milestone progress", bps.developmentalStageMilestones, BiopsychosocialPromptKeys.PSYCH_DEVELOPMENTAL),
                        SummaryEntry("Coping strategies and stress response mechanisms", bps.copingAndStressResponse, BiopsychosocialPromptKeys.PSYCH_COPING),
                        SummaryEntry("Intellectual functioning, cognitive, perception, or memory", bps.cognitivePerceptionMemory, BiopsychosocialPromptKeys.PSYCH_COGNITIVE)
                    )
                )
            }
            item {
                CalmSectionCard(
                    title = "Social Determinants",
                    bps = bps,
                    entries = listOf(
                        SummaryEntry("Family supports, primary support systems, and family relationships", bps.familySupportsAndRelationships, BiopsychosocialPromptKeys.SOCIAL_FAMILY_SUPPORTS),
                        SummaryEntry("Marital / relationship status and stability", bps.maritalStatusAndStability, BiopsychosocialPromptKeys.SOCIAL_MARITAL_STABILITY),
                        SummaryEntry("Social network, friends, group membership, and community involvement", bps.socialNetworkCommunity, BiopsychosocialPromptKeys.SOCIAL_NETWORK_COMMUNITY),
                        SummaryEntry("Cultural identity, culture, and influence on well-being", bps.culturalIdentityInfluence, BiopsychosocialPromptKeys.SOCIAL_CULTURAL_IDENTITY)
                    )
                )
            }
            item {
                CalmSectionCard(
                    title = "Spiritual Determinants",
                    bps = bps,
                    entries = listOf(
                        SummaryEntry("Religious or spiritual beliefs, higher power, and practices", bps.spiritualBeliefsPractices, BiopsychosocialPromptKeys.SPIRITUAL_BELIEFS),
                        SummaryEntry("Participation with a faith community or spiritual group", bps.faithCommunityParticipation, BiopsychosocialPromptKeys.SPIRITUAL_COMMUNITY),
                        SummaryEntry("Sources of hope, sense of meaning, and personal purpose", bps.hopeMeaningPurpose, BiopsychosocialPromptKeys.SPIRITUAL_HOPE_PURPOSE)
                    )
                )
            }
            item {
                CalmSectionCard(
                    title = "Environmental Determinants",
                    bps = bps,
                    entries = listOf(
                        SummaryEntry("Current housing stability, safety, and immediate community environment", bps.housingSafetyCommunity, BiopsychosocialPromptKeys.ENV_HOUSING_SAFETY),
                        SummaryEntry("School, agency, and workplace environments", bps.schoolAgencyWorkplace, BiopsychosocialPromptKeys.ENV_SCHOOL_WORKPLACE),
                        SummaryEntry("Financial stability and access to basic needs (food, utilities)", bps.financialStabilityBasicNeeds, BiopsychosocialPromptKeys.ENV_FINANCIAL_NEEDS),
                        SummaryEntry("Formal support, transportation access, and community resources", bps.formalSupportTransportation, BiopsychosocialPromptKeys.ENV_FORMAL_RESOURCES),
                        SummaryEntry("Environmental stressors or safety concerns in immediate surroundings", bps.environmentalStressorsSafety, BiopsychosocialPromptKeys.ENV_STRESSORS_SAFETY)
                    )
                )
            }
            item {
                CalmSectionCard(
                    title = "Employment, Strengths & Impressions",
                    bps = bps,
                    entries = listOf(
                        SummaryEntry("Current employment status and work schedule", bps.employmentStatusSchedule, BiopsychosocialPromptKeys.EMP_STATUS_SCHEDULE),
                        SummaryEntry("Work history, career achievements, or major transitions", bps.workHistoryTransitions, BiopsychosocialPromptKeys.EMP_WORK_HISTORY),
                        SummaryEntry("Educational background and vocational training", bps.educationVocationalTraining, BiopsychosocialPromptKeys.EMP_EDUCATION_TRAINING),
                        SummaryEntry("Job-related stressors or workplace satisfaction", bps.jobStressorsSatisfaction, BiopsychosocialPromptKeys.EMP_JOB_STRESSORS),
                        SummaryEntry("Strengths & protective factors", bps.strengthsAndProtectiveFactors, BiopsychosocialPromptKeys.STRENGTHS_PROTECTIVE),
                        SummaryEntry("Impressions", bps.impressions, BiopsychosocialPromptKeys.IMPRESSIONS)
                    )
                )
            }
        }
    }
}

@Composable
private fun CalmSectionCard(
    title: String,
    bps: BiopsychosocialAssessment,
    entries: List<SummaryEntry>
) {
    val isDark = isSystemInDarkTheme()
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            entries.forEachIndexed { idx, entry ->
                val isRevisit = entry.promptKey != null && bps.revisitPromptKeys.contains(entry.promptKey)
                val followUp = entry.promptKey?.let { bps.followUpFor(it) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (isRevisit) {
                            Surface(
                                color = if (isDark) RevisitAmberDarkBg else RevisitAmberBg,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Revisit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDark) RevisitAmberDarkText else RevisitAmberText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = entry.value.ifBlank { "—" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (entry.value.isBlank()) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (followUp != null && followUp.hasContent()) {
                        Text(
                            text = followUp.formattedSummary(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (idx < entries.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
