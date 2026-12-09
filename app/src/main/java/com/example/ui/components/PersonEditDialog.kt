package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Gender
import com.example.model.MedicalTag
import com.example.model.Person
import com.example.model.PsychologicalTag
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonEditDialog(
    person: Person?,
    caseId: String,
    onDismiss: () -> Unit,
    onSave: (Person) -> Unit
) {
    var firstName by remember { mutableStateOf(person?.firstName ?: "") }
    var lastName by remember { mutableStateOf(person?.lastName ?: "") }
    var gender by remember { mutableStateOf(person?.gender ?: Gender.MALE) }
    var ageStr by remember { mutableStateOf(person?.age?.toString() ?: "") }
    var isDeceased by remember { mutableStateOf(person?.isDeceased ?: false) }
    var isIndexPerson by remember { mutableStateOf(person?.isIndexPerson ?: false) }
    var generation by remember { mutableIntStateOf(person?.generation ?: 2) }
    var occupation by remember { mutableStateOf(person?.occupation ?: "") }
    var notes by remember { mutableStateOf(person?.notes ?: "") }

    val psychTags = remember {
        mutableStateListOf<PsychologicalTag>().apply {
            if (person != null) addAll(person.psychologicalTags)
        }
    }
    val medTags = remember {
        mutableStateListOf<MedicalTag>().apply {
            if (person != null) addAll(person.medicalTags)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (person != null) "Edit ${person.firstName}" else "Add Family Member",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = firstName,
                        onValueChange = { firstName = it },
                        label = { Text("First Name *") },
                        modifier = Modifier.weight(1.2f).testTag("edit_person_firstname")
                    )
                    OutlinedTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        label = { Text("Last Name") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Gender (Shape):", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gender.values().forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            label = { Text(g.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ageStr,
                        onValueChange = { ageStr = it },
                        label = { Text("Age") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = occupation,
                        onValueChange = { occupation = it },
                        label = { Text("Occupation") },
                        modifier = Modifier.weight(1.5f)
                    )
                }

                Text("Generation Tier:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        0 to "Grandparents",
                        1 to "Parents",
                        2 to "Client/Siblings",
                        3 to "Children"
                    ).forEach { (genNum, label) ->
                        FilterChip(
                            selected = generation == genNum,
                            onClick = { generation = genNum },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Deceased (Cross X)")
                    Switch(checked = isDeceased, onCheckedChange = { isDeceased = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Identified Patient (Double Border)")
                    Switch(checked = isIndexPerson, onCheckedChange = { isIndexPerson = it })
                }

                Text("Psychological / Symptom Tags:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PsychologicalTag.values().forEach { tag ->
                        val isSelected = psychTags.contains(tag)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) psychTags.remove(tag) else psychTags.add(tag)
                            },
                            label = { Text(tag.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("Medical Conditions:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MedicalTag.values().forEach { tag ->
                        val isSelected = medTags.contains(tag)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) medTags.remove(tag) else medTags.add(tag)
                            },
                            label = { Text(tag.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Clinical Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (firstName.isNotBlank()) {
                        val currentYear = 2026
                        val calculatedBirthYear = ageStr.toIntOrNull()?.let { currentYear - it } ?: person?.birthYear
                        val toSave = (person ?: Person(caseId = caseId, firstName = firstName)).copy(
                            firstName = firstName,
                            lastName = lastName,
                            gender = gender,
                            birthYear = calculatedBirthYear,
                            isDeceased = isDeceased,
                            isIndexPerson = isIndexPerson,
                            generation = generation,
                            psychologicalTags = psychTags.toList(),
                            medicalTags = medTags.toList(),
                            occupation = occupation,
                            notes = notes
                        )
                        onSave(toSave)
                    }
                },
                enabled = firstName.isNotBlank(),
                modifier = Modifier.testTag("submit_person_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
