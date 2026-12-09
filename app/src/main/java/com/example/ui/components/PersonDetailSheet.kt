package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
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
import com.example.model.EmotionalRelationship
import com.example.model.Gender
import com.example.model.Person
import com.example.ui.theme.GenogramDeceased
import com.example.ui.theme.GenogramFemale
import com.example.ui.theme.GenogramIPBorder
import com.example.ui.theme.GenogramMale
import com.example.ui.theme.GenogramOther

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonDetailSheet(
    person: Person,
    allMembers: List<Person>,
    relationships: List<EmotionalRelationship>,
    onDismiss: () -> Unit,
    onEditPerson: (Person) -> Unit,
    onDeletePerson: (String) -> Unit,
    onAddBond: (String) -> Unit,
    onEditBond: (EmotionalRelationship) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val memberMap = allMembers.associateBy { it.id }
    val personRels = relationships.filter { it.involves(person.id) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier.testTag("person_detail_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: Symbol badge + Name + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val symbolColor = when (person.gender) {
                        Gender.MALE -> GenogramMale
                        Gender.FEMALE -> GenogramFemale
                        Gender.NON_BINARY, Gender.UNKNOWN -> GenogramOther
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(if (person.gender == Gender.FEMALE) CircleShape else RoundedCornerShape(4.dp))
                            .background(symbolColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = person.age?.toString() ?: "",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = person.fullName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (person.isIndexPerson) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = GenogramIPBorder.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "INDEX CLIENT",
                                        color = GenogramIPBorder,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        val genLabel = when (person.generation) {
                            0 -> "Grandparents Generation (Gen 0)"
                            1 -> "Parents Generation (Gen 1)"
                            2 -> "Client / Siblings Generation (Gen 2)"
                            3 -> "Children Generation (Gen 3)"
                            else -> "Generation ${person.generation}"
                        }
                        Text(
                            text = "${person.gender.label} • $genLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = { onEditPerson(person) },
                        modifier = Modifier.testTag("edit_person_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Person")
                    }
                    IconButton(
                        onClick = { onDeletePerson(person.id) },
                        modifier = Modifier.testTag("delete_person_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Person", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Status Row: Deceased, Occupation, Birth/Death
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (person.isDeceased) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = GenogramDeceased, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Deceased ${person.deathYear?.let { "($it)" } ?: ""}",
                                fontWeight = FontWeight.SemiBold,
                                color = GenogramDeceased
                            )
                        }
                    }
                    if (person.occupation.isNotBlank()) {
                        Text(text = "Occupation: ${person.occupation}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (person.birthYear != null) {
                        Text(text = "Birth Year: ${person.birthYear}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Clinical / Psychological Tags
            if (person.psychologicalTags.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Psychological Diagnoses & Traits:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        person.psychologicalTags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = tag.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Medical Conditions
            if (person.medicalTags.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Medical Conditions:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        person.medicalTags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = tag.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Clinical Session Notes
            if (person.notes.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Session / Assessment Notes:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = person.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Family Relational Bonds with this person
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Emotional Dynamics (${personRels.size}):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = { onAddBond(person.id) },
                        modifier = Modifier.testTag("add_bond_for_person_button")
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tag Relationship")
                    }
                }

                if (personRels.isEmpty()) {
                    Text(
                        text = "No emotional relationships tagged yet for this person.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    personRels.forEach { rel ->
                        val otherId = rel.otherPerson(person.id)
                        val otherPerson = memberMap[otherId]
                        Card(
                            onClick = { onEditBond(rel) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "With ${otherPerson?.fullName ?: "Unknown"}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = rel.type.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (rel.notes.isNotBlank()) {
                                        Text(
                                            text = "\"${rel.notes}\"",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(Icons.Default.Edit, contentDescription = "Edit Bond", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
