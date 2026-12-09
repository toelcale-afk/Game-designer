package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.EcoMapConnectionStrength
import com.example.model.EcoMapEnergyFlow
import com.example.model.EcoMapNode
import com.example.model.EcoMapSystemCategory

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcoMapEditDialog(
    node: EcoMapNode?,
    onDismiss: () -> Unit,
    onSave: (EcoMapNode) -> Unit,
    onDelete: (String) -> Unit
) {
    var label by remember(node) { mutableStateOf(node?.label ?: "") }
    var category by remember(node) { mutableStateOf(node?.category ?: EcoMapSystemCategory.FRIENDS_SOCIAL) }
    var strength by remember(node) { mutableStateOf(node?.strength ?: EcoMapConnectionStrength.STRONG) }
    var energyFlow by remember(node) { mutableStateOf(node?.energyFlow ?: EcoMapEnergyFlow.MUTUAL) }
    var notes by remember(node) { mutableStateOf(node?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (node != null) "Edit Eco-Map System" else "Add Eco-Map System",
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
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("System / Resource Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_ecomap_label")
                )

                Text("Domain:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EcoMapSystemCategory.values().forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("Connection Strength:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EcoMapConnectionStrength.values().forEach { s ->
                        FilterChip(
                            selected = strength == s,
                            onClick = { strength = s },
                            label = { Text(s.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("Energy / Resource Flow:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EcoMapEnergyFlow.values().forEach { flow ->
                        FilterChip(
                            selected = energyFlow == flow,
                            onClick = { energyFlow = flow },
                            label = { Text(flow.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (label.isNotBlank()) {
                        val updated = (node ?: EcoMapNode(label = label.trim(), category = category)).copy(
                            label = label.trim(),
                            category = category,
                            strength = strength,
                            energyFlow = energyFlow,
                            notes = notes.trim()
                        )
                        onSave(updated)
                    }
                },
                enabled = label.isNotBlank(),
                modifier = Modifier.testTag("save_ecomap_node_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (node != null) {
                    IconButton(
                        onClick = { onDelete(node.id) },
                        modifier = Modifier.testTag("delete_ecomap_node_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete System", tint = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
