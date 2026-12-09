package com.example.export

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import com.example.model.BiopsychosocialAssessment
import com.example.model.BiopsychosocialPromptKeys
import com.example.model.GenogramCase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Offline printable clinical summary / Save-to-PDF exporter using Android's built-in
 * [PrintManager] and offscreen [WebView] HTML rendering (zero external PDF libraries).
 */
object ClinicalPrintExporter {

    private var pendingPrintWebView: WebView? = null

    fun printClinicalSummary(context: Context, genogramCase: GenogramCase) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, "Printing is unavailable on this device.", Toast.LENGTH_SHORT).show()
            return
        }

        val html = buildPrintableClinicalHtml(genogramCase)
        val safeTitle = genogramCase.title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "Clinical_Summary" }
        val jobName = "TheraGeno_${safeTitle}_${genogramCase.clientCode}"

        try {
            val webView = WebView(context)
            webView.settings.javaScriptEnabled = false
            webView.settings.allowFileAccess = false
            webView.settings.allowContentAccess = false
            pendingPrintWebView = webView

            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (view != null) {
                        val adapter = view.createPrintDocumentAdapter(jobName)
                        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
                    }
                    pendingPrintWebView = null
                }
            }

            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        } catch (e: Exception) {
            pendingPrintWebView = null
            Toast.makeText(
                context,
                "Could not open Print / Save PDF dialog: ${e.message ?: "unknown error"}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Pure Kotlin HTML generator (JVM-testable) producing a calm, high-contrast printable
     * Biopsychosocial Assessment, Eco-Map, and Genogram clinical summary.
     */
    fun buildPrintableClinicalHtml(genogramCase: GenogramCase): String {
        val bps = genogramCase.biopsychosocial
        val dateStamp = bps.assessmentDate.ifBlank {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }

        val sb = StringBuilder()
        sb.append(
            """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <title>TheraGeno Clinical Summary</title>
              <style>
                @page { margin: 16mm; }
                body {
                  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
                  color: #1F2927;
                  background: #FFFFFF;
                  line-height: 1.48;
                  font-size: 11pt;
                  margin: 0;
                  padding: 0;
                }
                .header {
                  border-bottom: 2px solid #4A736E;
                  padding-bottom: 10px;
                  margin-bottom: 18px;
                }
                .header h1 {
                  margin: 0 0 4px 0;
                  font-size: 18pt;
                  color: #2E524E;
                }
                .meta {
                  font-size: 9.5pt;
                  color: #52615E;
                }
                .section {
                  margin-bottom: 16px;
                  page-break-inside: avoid;
                  border: 1px solid #D7DDD9;
                  border-radius: 8px;
                  padding: 12px 14px;
                }
                .section h2 {
                  margin: 0 0 8px 0;
                  font-size: 12pt;
                  color: #2E524E;
                  border-bottom: 1px solid #E5EAE7;
                  padding-bottom: 4px;
                }
                .grid {
                  width: 100%;
                  border-collapse: collapse;
                }
                .grid td, .grid th {
                  text-align: left;
                  padding: 5px 8px;
                  border-bottom: 1px solid #EDF1EE;
                  vertical-align: top;
                  font-size: 10pt;
                }
                .grid th {
                  color: #465754;
                  font-weight: 600;
                  background: #F4F7F5;
                }
                .qa {
                  margin-bottom: 8px;
                }
                .qa:last-child {
                  margin-bottom: 0;
                }
                .q {
                  font-weight: 600;
                  font-size: 9.5pt;
                  color: #465754;
                }
                .a {
                  margin-top: 2px;
                  white-space: pre-wrap;
                }
                .followup {
                  margin-top: 3px;
                  font-size: 9pt;
                  color: #2E524E;
                  font-style: italic;
                }
                .revisit {
                  display: inline-block;
                  font-size: 8pt;
                  font-weight: 600;
                  color: #8A5A12;
                  background: #FDF4E1;
                  border: 1px solid #EBD3A3;
                  border-radius: 4px;
                  padding: 1px 5px;
                  margin-left: 6px;
                }
                .empty {
                  color: #7A8784;
                  font-style: italic;
                }
                .footer {
                  margin-top: 20px;
                  padding-top: 8px;
                  border-top: 1px solid #D7DDD9;
                  font-size: 8.5pt;
                  color: #6B7875;
                  text-align: center;
                }
              </style>
            </head>
            <body>
            """.trimIndent()
        )

        sb.append("<div class=\"header\">")
        sb.append("<h1>TheraGeno Clinical Summary</h1>")
        sb.append("<div class=\"meta\">")
        sb.append("Case: <strong>").append(escapeHtml(genogramCase.title)).append("</strong>")
        sb.append(" &nbsp;&bull;&nbsp; Code: <strong>").append(escapeHtml(genogramCase.clientCode)).append("</strong>")
        sb.append(" &nbsp;&bull;&nbsp; Date: ").append(escapeHtml(dateStamp))
        sb.append("</div></div>")

        // Identifying Information
        sb.append("<div class=\"section\"><h2>Identifying Information</h2><table class=\"grid\">")
        appendKeyValueRow(sb, "Client Name / Identifier", bps.clientName)
        appendKeyValueRow(sb, "Pronouns", bps.pronouns)
        appendKeyValueRow(sb, "Worker Name", bps.workerName)
        appendKeyValueRow(sb, "Assessment Date", bps.assessmentDate)
        appendKeyValueRow(sb, "Birth Date", bps.birthDate)
        appendKeyValueRow(sb, "Ethnic Background", bps.ethnicBackground)
        appendKeyValueRow(sb, "Gender", bps.gender?.label ?: "")
        sb.append("</table></div>")

        // Biopsychosocial sections
        appendPromptSection(
            sb = sb,
            title = "Presenting Problem &amp; Mental Health",
            bps = bps,
            items = listOf(
                Triple("Presenting problem", bps.presentingProblem, BiopsychosocialPromptKeys.PRESENTING_PROBLEM),
                Triple("Daily functioning, coping & stress management", bps.mentalHealthStatusOverview, BiopsychosocialPromptKeys.MENTAL_HEALTH_COPING),
                Triple("Mental health history & prior care", bps.mentalHealthHistoryDetails, BiopsychosocialPromptKeys.MENTAL_HEALTH_HISTORY)
            )
        )

        appendPromptSection(
            sb = sb,
            title = "Biological Determinants",
            bps = bps,
            items = listOf(
                Triple("Physical health conditions, illnesses, or injuries", bps.physicalHealthConditions, BiopsychosocialPromptKeys.BIO_PHYSICAL_HEALTH),
                Triple("Current medications & compliance", bps.medicationsAndCompliance, BiopsychosocialPromptKeys.BIO_MEDICATIONS),
                Triple("Exercise, nutrition, and lifestyle habits", bps.exerciseNutritionLifestyle, BiopsychosocialPromptKeys.BIO_LIFESTYLE),
                Triple("Family medical history", bps.familyMedicalHistory, BiopsychosocialPromptKeys.BIO_FAMILY_MEDICAL),
                Triple("Substance use history", bps.substanceUseHistory, BiopsychosocialPromptKeys.BIO_SUBSTANCE_USE)
            )
        )

        appendPromptSection(
            sb = sb,
            title = "Psychological Determinants",
            bps = bps,
            items = listOf(
                Triple("Current mood, affect, and emotional regulation", bps.moodAffectRegulation, BiopsychosocialPromptKeys.PSYCH_MOOD_AFFECT),
                Triple("Psychiatric diagnoses or treatment history", bps.psychiatricHistoryAndTreatment, BiopsychosocialPromptKeys.PSYCH_PSYCHIATRIC_HISTORY),
                Triple("Developmental stage and milestone progress", bps.developmentalStageMilestones, BiopsychosocialPromptKeys.PSYCH_DEVELOPMENTAL),
                Triple("Coping strategies and stress response", bps.copingAndStressResponse, BiopsychosocialPromptKeys.PSYCH_COPING),
                Triple("Cognitive, perception, or memory functioning", bps.cognitivePerceptionMemory, BiopsychosocialPromptKeys.PSYCH_COGNITIVE)
            )
        )

        appendPromptSection(
            sb = sb,
            title = "Social &amp; Cultural Determinants",
            bps = bps,
            items = listOf(
                Triple("Family supports and primary relationships", bps.familySupportsAndRelationships, BiopsychosocialPromptKeys.SOCIAL_FAMILY_SUPPORTS),
                Triple("Marital / relationship status and stability", bps.maritalStatusAndStability, BiopsychosocialPromptKeys.SOCIAL_MARITAL_STABILITY),
                Triple("Social network, friends, and community involvement", bps.socialNetworkCommunity, BiopsychosocialPromptKeys.SOCIAL_NETWORK_COMMUNITY),
                Triple("Cultural identity and influence on well-being", bps.culturalIdentityInfluence, BiopsychosocialPromptKeys.SOCIAL_CULTURAL_IDENTITY)
            )
        )

        appendPromptSection(
            sb = sb,
            title = "Spiritual Determinants",
            bps = bps,
            items = listOf(
                Triple("Religious or spiritual beliefs and practices", bps.spiritualBeliefsPractices, BiopsychosocialPromptKeys.SPIRITUAL_BELIEFS),
                Triple("Participation with a faith community or spiritual group", bps.faithCommunityParticipation, BiopsychosocialPromptKeys.SPIRITUAL_COMMUNITY),
                Triple("Sources of hope, meaning, and purpose", bps.hopeMeaningPurpose, BiopsychosocialPromptKeys.SPIRITUAL_HOPE_PURPOSE)
            )
        )

        appendPromptSection(
            sb = sb,
            title = "Environmental Determinants",
            bps = bps,
            items = listOf(
                Triple("Housing stability, safety, and immediate community", bps.housingSafetyCommunity, BiopsychosocialPromptKeys.ENV_HOUSING_SAFETY),
                Triple("School, agency, and workplace environments", bps.schoolAgencyWorkplace, BiopsychosocialPromptKeys.ENV_SCHOOL_WORKPLACE),
                Triple("Financial stability and basic needs", bps.financialStabilityBasicNeeds, BiopsychosocialPromptKeys.ENV_FINANCIAL_NEEDS),
                Triple("Formal support, transportation, and resources", bps.formalSupportTransportation, BiopsychosocialPromptKeys.ENV_FORMAL_RESOURCES),
                Triple("Environmental stressors or safety concerns", bps.environmentalStressorsSafety, BiopsychosocialPromptKeys.ENV_STRESSORS_SAFETY)
            )
        )

        appendPromptSection(
            sb = sb,
            title = "Employment, Strengths &amp; Clinical Impressions",
            bps = bps,
            items = listOf(
                Triple("Current employment status and schedule", bps.employmentStatusSchedule, BiopsychosocialPromptKeys.EMP_STATUS_SCHEDULE),
                Triple("Work history, achievements, or transitions", bps.workHistoryTransitions, BiopsychosocialPromptKeys.EMP_WORK_HISTORY),
                Triple("Education and vocational training", bps.educationVocationalTraining, BiopsychosocialPromptKeys.EMP_EDUCATION_TRAINING),
                Triple("Job stressors or workplace satisfaction", bps.jobStressorsSatisfaction, BiopsychosocialPromptKeys.EMP_JOB_STRESSORS),
                Triple("Strengths & Protective Factors", bps.strengthsAndProtectiveFactors, BiopsychosocialPromptKeys.STRENGTHS_PROTECTIVE),
                Triple("Clinician Impressions", bps.impressions, BiopsychosocialPromptKeys.IMPRESSIONS)
            )
        )

        // Eco-Map Table
        sb.append("<div class=\"section\"><h2>Eco-Map External Systems (").append(genogramCase.ecoMapNodes.size).append(")</h2>")
        if (genogramCase.ecoMapNodes.isEmpty()) {
            sb.append("<p class=\"empty\">No external Eco-Map systems recorded.</p>")
        } else {
            sb.append("<table class=\"grid\"><tr><th>System</th><th>Category</th><th>Strength</th><th>Energy Flow</th><th>Notes</th></tr>")
            genogramCase.ecoMapNodes.forEach { node ->
                sb.append("<tr>")
                sb.append("<td>").append(escapeHtml(node.label)).append("</td>")
                sb.append("<td>").append(escapeHtml(node.category.displayName)).append("</td>")
                sb.append("<td>").append(escapeHtml(node.strength.displayName)).append("</td>")
                sb.append("<td>").append(escapeHtml(node.energyFlow.displayName)).append("</td>")
                sb.append("<td>").append(escapeHtml(node.notes.ifBlank { "—" })).append("</td>")
                sb.append("</tr>")
            }
            sb.append("</table>")
        }
        sb.append("</div>")

        // Genogram Roster
        sb.append("<div class=\"section\"><h2>Family Genogram Composition (").append(genogramCase.members.size).append(" Members)</h2>")
        if (genogramCase.members.isEmpty()) {
            sb.append("<p class=\"empty\">No family members recorded.</p>")
        } else {
            sb.append("<table class=\"grid\"><tr><th>Name</th><th>Generation</th><th>Gender</th><th>Age / Status</th><th>Clinical Tags</th></tr>")
            genogramCase.members.sortedWith(compareBy({ it.generation }, { it.birthOrder })).forEach { m ->
                val fullName = buildString {
                    append(m.firstName)
                    if (m.lastName.isNotBlank()) append(" ").append(m.lastName)
                    if (m.isIndexPerson) append(" [Index Client]")
                }
                val genLabel = when (m.generation) {
                    0 -> "Gen 0 (Grandparents)"
                    1 -> "Gen 1 (Parents / Aunts & Uncles)"
                    2 -> "Gen 2 (Client / Siblings / Partner)"
                    3 -> "Gen 3 (Children)"
                    else -> "Gen ${m.generation}"
                }
                val ageStatus = buildString {
                    if (m.age != null) append("Age ${m.age}") else append("—")
                    if (m.isDeceased) append(" (Deceased)")
                }
                val tags = (m.medicalTags.map { it.displayName } + m.psychologicalTags.map { it.displayName })
                    .joinToString(", ")
                    .ifBlank { "—" }

                sb.append("<tr>")
                sb.append("<td>").append(escapeHtml(fullName)).append("</td>")
                sb.append("<td>").append(escapeHtml(genLabel)).append("</td>")
                sb.append("<td>").append(escapeHtml(m.gender.label)).append("</td>")
                sb.append("<td>").append(escapeHtml(ageStatus)).append("</td>")
                sb.append("<td>").append(escapeHtml(tags)).append("</td>")
                sb.append("</tr>")
            }
            sb.append("</table>")
        }

        if (genogramCase.emotionalRelationships.isNotEmpty()) {
            sb.append("<h2 style=\"margin-top:12px;\">Emotional Dynamics</h2><table class=\"grid\">")
            sb.append("<tr><th>Between</th><th>Dynamic</th><th>Notes</th></tr>")
            genogramCase.emotionalRelationships.forEach { rel ->
                val p1 = genogramCase.members.find { it.id == rel.person1Id }?.firstName ?: "Unknown"
                val p2 = genogramCase.members.find { it.id == rel.person2Id }?.firstName ?: "Unknown"
                sb.append("<tr>")
                sb.append("<td>").append(escapeHtml("$p1 ↔ $p2")).append("</td>")
                sb.append("<td>").append(escapeHtml(rel.type.displayName)).append("</td>")
                sb.append("<td>").append(escapeHtml(rel.notes.ifBlank { "—" })).append("</td>")
                sb.append("</tr>")
            }
            sb.append("</table>")
        }
        sb.append("</div>")

        sb.append("<div class=\"footer\">Generated offline by TheraGeno &bull; Confidential Clinical Intake Summary</div>")
        sb.append("</body></html>")
        return sb.toString()
    }

    private fun appendKeyValueRow(sb: StringBuilder, label: String, value: String) {
        sb.append("<tr><th style=\"width:32%;\">").append(escapeHtml(label)).append("</th><td>")
        if (value.isBlank()) {
            sb.append("<span class=\"empty\">—</span>")
        } else {
            sb.append(escapeHtml(value))
        }
        sb.append("</td></tr>")
    }

    private fun appendPromptSection(
        sb: StringBuilder,
        title: String,
        bps: BiopsychosocialAssessment,
        items: List<Triple<String, String, String>>
    ) {
        sb.append("<div class=\"section\"><h2>").append(title).append("</h2>")
        items.forEach { (label, value, key) ->
            val revisit = bps.revisitPromptKeys.contains(key)
            val followUp = bps.followUpFor(key)
            sb.append("<div class=\"qa\">")
            sb.append("<div class=\"q\">").append(escapeHtml(label))
            if (revisit) {
                sb.append("<span class=\"revisit\">Revisit</span>")
            }
            sb.append("</div>")
            if (value.isBlank()) {
                sb.append("<div class=\"a empty\">—</div>")
            } else {
                sb.append("<div class=\"a\">").append(escapeHtml(value)).append("</div>")
            }
            if (followUp.hasContent()) {
                sb.append("<div class=\"followup\">").append(escapeHtml(followUp.formattedSummary())).append("</div>")
            }
            sb.append("</div>")
        }
        sb.append("</div>")
    }

    internal fun escapeHtml(input: String): String {
        val out = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> out.append("&amp;")
                '<' -> out.append("&lt;")
                '>' -> out.append("&gt;")
                '"' -> out.append("&quot;")
                '\'' -> out.append("&#39;")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }
}
