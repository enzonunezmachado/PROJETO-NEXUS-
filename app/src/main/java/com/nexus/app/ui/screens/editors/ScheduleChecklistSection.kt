package com.nexus.app.ui.screens.editors

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.theme.LocalNexusPalette

fun buildFinalChecklistDrafts(
    draftChecklist: List<Triple<String?, String, Boolean>>,
    pendingItemText: String
): List<Triple<String?, String, Boolean>> {
    val cleanPending = pendingItemText.trim()
    return if (cleanPending.isNotEmpty()) {
        draftChecklist + Triple<String?, String, Boolean>(null, cleanPending, false)
    } else {
        draftChecklist.toList()
    }
}

@Composable
fun ScheduleChecklistSectionCard(
    items: SnapshotStateList<Triple<String?, String, Boolean>>,
    newItemText: String,
    onNewItemTextChange: (String) -> Unit,
    notice: String? = null
) {
    val palette = LocalNexusPalette.current
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingTitle by remember { mutableStateOf("") }

    val addPendingItem = {
        val clean = newItemText.trim()
        if (clean.isNotEmpty()) {
            items.add(Triple(null, clean, false))
            onNewItemTextChange("")
        }
    }

    val doneCount = items.count { it.third }
    val totalCount = items.size
    val allDone = totalCount > 0 && doneCount == totalCount

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Checklist",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            if (totalCount > 0) {
                val pct = ((doneCount.toFloat() / totalCount.toFloat()) * 100f).toInt()
                Text(
                    text = if (allDone) "$doneCount/$totalCount · Concluído" else "$doneCount/$totalCount ($pct%)",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (allDone) palette.positive else palette.textSecondary
                )
            }
        }

        if (totalCount > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { doneCount.toFloat() / totalCount.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = if (allDone) palette.positive else palette.highlight,
                trackColor = palette.border
            )
        }

        if (!notice.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = notice,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (items.isEmpty()) {
            Text(
                text = "Nenhum item no checklist.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
        } else {
            items.forEachIndexed { index, (itemId, itemTitle, isDone) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { items[index] = Triple(itemId, itemTitle, !isDone) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { items[index] = Triple(itemId, itemTitle, !isDone) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = if (isDone) "Desmarcar item" else "Marcar item",
                            tint = if (isDone) palette.positive else palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = itemTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (isDone) palette.textSecondary else palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            editingIndex = index
                            editingTitle = itemTitle
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Editar item",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        enabled = index > 0,
                        onClick = {
                            if (index > 0) {
                                val current = items[index]
                                items[index] = items[index - 1]
                                items[index - 1] = current
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowUp,
                            contentDescription = "Mover acima",
                            tint = if (index > 0) palette.textSecondary else palette.border,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        enabled = index < items.lastIndex,
                        onClick = {
                            if (index < items.lastIndex) {
                                val current = items[index]
                                items[index] = items[index + 1]
                                items[index + 1] = current
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Mover abaixo",
                            tint = if (index < items.lastIndex) palette.textSecondary else palette.border,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { items.removeAt(index) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remover item",
                            tint = palette.danger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexusTextField(
                value = newItemText,
                onValueChange = onNewItemTextChange,
                label = "Novo item do checklist",
                placeholder = "Adicionar item ao checklist",
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addPendingItem() }),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = addPendingItem,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Adicionar item",
                    tint = palette.highlight
                )
            }
        }
    }

    val activeEditIdx = editingIndex
    if (activeEditIdx != null && activeEditIdx in items.indices) {
        NexusDialog(
            title = "Editar item do checklist",
            onDismiss = { editingIndex = null },
            confirmLabel = "Salvar",
            confirmEnabled = editingTitle.trim().isNotEmpty(),
            onConfirm = {
                val clean = editingTitle.trim()
                if (clean.isNotEmpty() && activeEditIdx in items.indices) {
                    val current = items[activeEditIdx]
                    items[activeEditIdx] = Triple(current.first, clean, current.third)
                }
                editingIndex = null
            }
        ) {
            NexusTextField(
                value = editingTitle,
                onValueChange = { editingTitle = it },
                label = "Título do item",
                singleLine = true
            )
        }
    }
}

@Composable
internal fun TaskChecklistSectionCard(
    draftSubtasks: SnapshotStateList<Triple<String?, String, Boolean>>,
    newSubtaskText: String,
    onNewSubtaskTextChange: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val addPendingSubtask = {
        val clean = newSubtaskText.trim()
        if (clean.isNotEmpty()) {
            draftSubtasks.add(Triple(null, clean, false))
            onNewSubtaskTextChange("")
        }
    }

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Checklist", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            if (draftSubtasks.isNotEmpty()) {
                val doneCount = draftSubtasks.count { it.third }
                Text(
                    text = "$doneCount/${draftSubtasks.size}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        draftSubtasks.forEachIndexed { index, (subId, subTitle, isDone) ->
            val toggleItem = {
                draftSubtasks[index] = Triple(subId, subTitle, !isDone)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { toggleItem() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = toggleItem,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (isDone) "Reabrir item" else "Concluir item",
                        tint = if (isDone) palette.positive else palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = subTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isDone) palette.textSecondary else palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { draftSubtasks.removeAt(index) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remover item",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexusTextField(
                value = newSubtaskText,
                onValueChange = onNewSubtaskTextChange,
                label = "Nova subtarefa",
                placeholder = "Adicionar item ao checklist",
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addPendingSubtask() }),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = addPendingSubtask,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Adicionar item",
                    tint = palette.highlight
                )
            }
        }
    }
}
