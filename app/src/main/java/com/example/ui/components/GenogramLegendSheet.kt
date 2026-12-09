package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BondAbuse
import com.example.ui.theme.BondClose
import com.example.ui.theme.BondConflict
import com.example.ui.theme.BondCutoff
import com.example.ui.theme.BondDistant
import com.example.ui.theme.BondFused
import com.example.ui.theme.BondHarmonious
import com.example.ui.theme.GenogramDeceased
import com.example.ui.theme.GenogramFemale
import com.example.ui.theme.GenogramIPBorder
import com.example.ui.theme.GenogramMale
import com.example.ui.theme.GenogramOther

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenogramLegendSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier.testTag("genogram_legend_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Clinical Genogram Legend",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Based on standard McGoldrick-Gerson clinical family systems notation.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 1. Individual Demographic Symbols
            Text("1. Individual Symbols", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendItem(
                        badge = {
                            Box(modifier = Modifier.size(24.dp).background(GenogramMale, RoundedCornerShape(2.dp)))
                        },
                        title = "Male",
                        subtitle = "Square symbol; age or birth year inscribed inside."
                    )
                    LegendItem(
                        badge = {
                            Box(modifier = Modifier.size(24.dp).background(GenogramFemale, CircleShape))
                        },
                        title = "Female",
                        subtitle = "Circle symbol."
                    )
                    LegendItem(
                        badge = {
                            Box(modifier = Modifier.size(24.dp).background(GenogramOther, RoundedCornerShape(4.dp)))
                        },
                        title = "Non-Binary / Unknown",
                        subtitle = "Diamond / rotated square."
                    )
                    LegendItem(
                        badge = {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .border(2.5.dp, GenogramIPBorder, RoundedCornerShape(2.dp))
                                    .padding(3.dp)
                                    .border(1.5.dp, GenogramIPBorder, RoundedCornerShape(1.dp))
                            )
                        },
                        title = "Identified Patient (IP / Client)",
                        subtitle = "Double border indicating primary therapy client."
                    )
                    LegendItem(
                        badge = {
                            Box(
                                modifier = Modifier.size(24.dp).background(Color(0xFF334155), RoundedCornerShape(2.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✕", color = GenogramDeceased, fontWeight = FontWeight.Black)
                            }
                        },
                        title = "Deceased Member",
                        subtitle = "Diagonal X cross with death year."
                    )
                    LegendItem(
                        badge = {
                            Box(modifier = Modifier.size(24.dp).background(Color(0xFF1E293B), RoundedCornerShape(2.dp))) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(12.dp)
                                        .align(Alignment.BottomCenter)
                                        .background(Color(0xFF0F766E))
                                )
                            }
                        },
                        title = "Substance / Alcohol Abuse",
                        subtitle = "Lower hemisphere filled solid (clinical standard)."
                    )
                }
            }

            // 2. Union & Marital Status Lines
            Text("2. Union & Marital Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendItem(
                        badge = {
                            Box(modifier = Modifier.width(32.dp).height(3.dp).background(Color(0xFF64748B)))
                        },
                        title = "Married / Committed",
                        subtitle = "Horizontal baseline connecting partners; dropdown line branches to children."
                    )
                    LegendItem(
                        badge = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.width(14.dp).height(3.dp).background(Color(0xFF64748B)))
                                Text("//", color = Color(0xFFDC2626), fontWeight = FontWeight.Black)
                                Box(modifier = Modifier.width(14.dp).height(3.dp).background(Color(0xFF64748B)))
                            }
                        },
                        title = "Divorced",
                        subtitle = "Two diagonal slashes (//) across marriage cross-bar."
                    )
                    LegendItem(
                        badge = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.width(14.dp).height(3.dp).background(Color(0xFF64748B)))
                                Text("/", color = Color(0xFFEAB308), fontWeight = FontWeight.Black)
                                Box(modifier = Modifier.width(14.dp).height(3.dp).background(Color(0xFF64748B)))
                            }
                        },
                        title = "Separated",
                        subtitle = "Single diagonal slash (/) across union line."
                    )
                }
            }

            // 3. Emotional Dynamics (Relational Tagging)
            Text("3. Emotional Dynamics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendItem(
                        badge = { Box(modifier = Modifier.width(32.dp).height(3.dp).background(BondHarmonious)) },
                        title = "Harmonious",
                        subtitle = "Single solid green line; healthy mutual support."
                    )
                    LegendItem(
                        badge = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Box(modifier = Modifier.width(32.dp).height(2.dp).background(BondClose))
                                Box(modifier = Modifier.width(32.dp).height(2.dp).background(BondClose))
                            }
                        },
                        title = "Close Bond",
                        subtitle = "Double parallel green lines; strong attachment."
                    )
                    LegendItem(
                        badge = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Box(modifier = Modifier.width(32.dp).height(2.dp).background(BondFused))
                                Box(modifier = Modifier.width(32.dp).height(2.dp).background(BondFused))
                                Box(modifier = Modifier.width(32.dp).height(2.dp).background(BondFused))
                            }
                        },
                        title = "Fused / Enmeshed",
                        subtitle = "Triple parallel purple lines; lack of emotional boundaries."
                    )
                    LegendItem(
                        badge = { Text("∿∿∿", color = BondConflict, fontWeight = FontWeight.Black) },
                        title = "Conflictual",
                        subtitle = "Red jagged zigzag line; recurring friction or hostility."
                    )
                    LegendItem(
                        badge = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.width(10.dp).height(2.dp).background(BondCutoff))
                                Text("||", color = BondCutoff, fontWeight = FontWeight.Black)
                                Box(modifier = Modifier.width(10.dp).height(2.dp).background(BondCutoff))
                            }
                        },
                        title = "Cut-Off / Estranged",
                        subtitle = "Broken line with perpendicular barrier bars; no communication."
                    )
                    LegendItem(
                        badge = {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                repeat(4) {
                                    Box(modifier = Modifier.size(5.dp, 2.dp).background(BondDistant))
                                }
                            }
                        },
                        title = "Distant / Detached",
                        subtitle = "Dashed grey line; low emotional connection."
                    )
                    LegendItem(
                        badge = { Text("⚡⚡", color = BondAbuse, fontWeight = FontWeight.Black) },
                        title = "Abuse (Physical / Emotional)",
                        subtitle = "Heavy jagged line indicating active or past abuse."
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendItem(
    badge: @Composable () -> Unit,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            badge()
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(text = title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
