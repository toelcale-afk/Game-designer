package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.EmotionalRelationship
import com.example.model.EmotionalRelationshipType
import com.example.model.Person
import com.example.ui.theme.BondAbuse
import com.example.ui.theme.BondClose
import com.example.ui.theme.BondConflict
import com.example.ui.theme.BondCutoff
import com.example.ui.theme.BondDistant
import com.example.ui.theme.BondFused
import com.example.ui.theme.BondHarmonious
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelationshipEditDialog(
    relationship: EmotionalRelationship?,
    allMembers: List<Person>,
    prefillPerson1Id: String? = null,
    onDismiss: () -> Unit,
    onSave: (EmotionalRelationship) -> Unit,
    onDelete: (String) -> Unit
) {
    val initialP1 = relationship?.person1Id ?: prefillPerson1Id ?: allMembers.firstOrNull()?.id ?: ""
    var p1Id by remember(relationship, prefillPerson1Id) {
        mutableStateOf(initialP1)
    }
    var p2Id by remember(relationship, prefillPerson1Id) {
        mutableStateOf(
            relationship?.person2Id
                ?: allMembers.firstOrNull { it.id != initialP1 }?.id
                ?: ""
        )
    }
    var selectedType by remember {
        mutableStateOf(relationship?.type ?: EmotionalRelationshipType.CONFLICTUAL)
    }
    var notes by remember {
        mutableStateOf(relationship?.notes ?: "")
    }

    var expandedP1 by remember { mutableStateOf(false) }
    var expandedP2 by remember { mutableStateOf(false) }

    val memberMap = allMembers.associateBy { it.id }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (relationship != null) "Edit Emotional Relationship" else "Tag Emotional Relationship",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Member 1 Dropdown
                ExposedDropdownMenuBox(
                    expanded = expandedP1,
                    onExpandedChange = { expandedP1 = !expandedP1 }
                ) {
                    OutlinedTextField(
                        value = memberMap[p1Id]?.fullName ?: "Select First Member",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("First Member") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedP1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedP1,
                        onDismissRequest = { expandedP1 = false }
                    ) {
                        allMembers.filter { it.id != p2Id }.forEach { m ->
                            DropdownMenuItem(
                                text = { Text("${m.fullName} (Gen ${m.generation})") },
                                onClick = {
                                    p1Id = m.id
                                    expandedP1 = false
                                }
                            )
                        }
                    }
                }

                // Member 2 Dropdown
                ExposedDropdownMenuBox(
                    expanded = expandedP2,
                    onExpandedChange = { expandedP2 = !expandedP2 }
                ) {
                    OutlinedTextField(
                        value = memberMap[p2Id]?.fullName ?: "Select Second Member",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Second Member") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedP2) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedP2,
                        onDismissRequest = { expandedP2 = false }
                    ) {
                        allMembers.filter { it.id != p1Id }.forEach { m ->
                            DropdownMenuItem(
                                text = { Text("${m.fullName} (Gen ${m.generation})") },
                                onClick = {
                                    p2Id = m.id
                                    expandedP2 = false
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "McGoldrick Clinical Bond Type:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                // Scrollable list of relationship types with visual swatches
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    LazyColumn(modifier = Modifier.padding(6.dp)) {
                        items(EmotionalRelationshipType.values()) { type ->
                            val isSelected = selectedType == type
                            val typeColor = when (type) {
                                EmotionalRelationshipType.HARMONIOUS -> BondHarmonious
                                EmotionalRelationshipType.CLOSE -> BondClose
                                EmotionalRelationshipType.VERY_CLOSE_FUSED -> BondFused
                                EmotionalRelationshipType.CONFLICTUAL -> BondConflict
                                EmotionalRelationshipType.FUSED_CONFLICTUAL -> BondConflict
                                EmotionalRelationshipType.DISTANT -> BondDistant
                                EmotionalRelationshipType.CUT_OFF -> BondCutoff
                                EmotionalRelationshipType.PHYSICAL_ABUSE, EmotionalRelationshipType.EMOTIONAL_ABUSE -> BondAbuse
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedType = type }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedType = type }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(typeColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = type.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = type.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Clinical Notes / Context") },
                    placeholder = { Text("e.g. Unresolved dispute over inheritance; 4-year silence") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (p1Id.isNotBlank() && p2Id.isNotBlank() && p1Id != p2Id) {
                        val toSave = (relationship ?: EmotionalRelationship(caseId = "", person1Id = p1Id, person2Id = p2Id)).copy(
                            person1Id = p1Id,
                            person2Id = p2Id,
                            type = selectedType,
                            notes = notes
                        )
                        onSave(toSave)
                    }
                },
                enabled = p1Id.isNotBlank() && p2Id.isNotBlank() && p1Id != p2Id,
                modifier = Modifier.testTag("save_relationship_button")
            ) {
                Text("Save Tag")
            }
        },
        dismissButton = {
            Row {
                if (relationship != null) {
                    IconButton(
                        onClick = { onDelete(relationship.id) },
                        modifier = Modifier.testTag("delete_relationship_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
