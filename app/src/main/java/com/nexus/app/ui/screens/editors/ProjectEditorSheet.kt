package com.nexus.app.ui.screens.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusDatePickerDialog
import com.nexus.app.ui.components.NexusFormSheet
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusSelectionDialog
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.theme.LocalNexusPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectEditorSheet(
    existingProject: ProjectWithProgress?,
    goals: List<PersonalGoalWithDetails> = emptyList(),
    countLinkedTasks: suspend (String) -> Int,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        description: String,
        deadlineAt: Long?,
        status: ProjectStatus,
        priority: TaskPriority,
        goalId: String?
    ) -> Unit,
    onDelete: (String) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val project = existingProject?.project
    val projectIdKey: String? = project?.id

    val initialDeadlineDate = remember(projectIdKey) {
        project?.deadlineAt?.let { DateTimeUtils.toLocalDate(it) }
    }
    val initName = project?.name ?: ""
    val initDescription = project?.description ?: ""
    val initStatus = project?.status ?: ProjectStatus.ACTIVE
    val initPriority = project?.priority ?: TaskPriority.NORMAL
    val initGoalId = project?.goalId

    var name by remember(projectIdKey) { mutableStateOf(initName) }
    var description by remember(projectIdKey) { mutableStateOf(initDescription) }
    var deadlineDate by remember(projectIdKey) { mutableStateOf(initialDeadlineDate) }
    var status by remember(projectIdKey) { mutableStateOf(initStatus) }
    var priority by remember(projectIdKey) { mutableStateOf(initPriority) }
    var goalId by remember(projectIdKey) { mutableStateOf(initGoalId) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var linkedTaskCount by remember { mutableStateOf(0) }
    var nameError by remember { mutableStateOf(false) }

    LaunchedEffect(showDeleteConfirm, projectIdKey) {
        if (showDeleteConfirm && project != null) {
            linkedTaskCount = countLinkedTasks(project.id)
        }
    }

    val hasUnsavedChanges = name != initName ||
        description != initDescription ||
        deadlineDate != initialDeadlineDate ||
        status != initStatus ||
        priority != initPriority ||
        goalId != initGoalId

    val currentIsDirty by rememberUpdatedState(hasUnsavedChanges)
    LaunchedEffect(hasUnsavedChanges) { onDirtyStateChange(hasUnsavedChanges) }
    val requestDismiss: () -> Unit = {
        val action = resolveBackAction(
            BackNavigationState(
                hasOpenEditor = true,
                editorHasUnsavedChanges = currentIsDirty,
                subRouteKind = BackSubRouteKind.NONE,
                currentTab = BackTabKind.HOME
            )
        )
        if (action == BackAction.CONFIRM_DISCARD_EDITOR) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && currentIsDirty) {
                showDiscardConfirm = true
                false
            } else {
                true
            }
        }
    )

    NexusFormSheet(
        title = if (project == null) "Novo projeto" else "Editar projeto",
        subtitle = if (existingProject != null) {
            "Progresso: ${existingProject.completedTasks}/${existingProject.totalTasks} tarefas (${existingProject.progressPercent}%)"
        } else {
            "Agrupe tarefas e acompanhe o avanço automaticamente"
        },
        onDismiss = requestDismiss,
        sheetState = sheetState,
        headerAction = if (project != null) {
            {
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Excluir projeto",
                        tint = palette.danger
                    )
                }
            }
        } else {
            null
        },
        footer = {
            NexusPrimaryButton(
                text = "Salvar projeto",
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                        return@NexusPrimaryButton
                    }
                    val deadlineEpoch = deadlineDate?.let { DateTimeUtils.localDateToEndOfDayEpoch(it) }
                    onSave(project?.id, name, description, deadlineEpoch, status, priority, goalId)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        if (existingProject != null && existingProject.linkedTransactionsCount > 0) {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = false) {
                Text(
                    text = "Financeiro vinculado (${existingProject.linkedTransactionsCount}): ${DateTimeUtils.formatBrl(existingProject.estimatedCostCents)} · Pago: ${DateTimeUtils.formatBrl(existingProject.paidCostCents)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.info
                )
            }
        }

        NexusTextField(
            value = name,
            onValueChange = {
                name = it
                if (it.isNotBlank()) nameError = false
            },
            label = "Nome do projeto *",
            placeholder = "Ex.: Reforma do escritório",
            errorText = if (nameError) "Informe o nome do projeto." else null
        )

        NexusTextField(
            value = description,
            onValueChange = { description = it },
            label = "Descrição",
            placeholder = "Objetivo, escopo ou observações",
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Status do projeto",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProjectStatus.entries.forEach { st ->
                    val isSelected = status == st
                    NexusGlassPill(
                        selected = isSelected,
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp),
                        onClick = { status = st }
                    ) {
                        Text(
                            text = st.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) palette.background else palette.textPrimary
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Prioridade",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            NexusGlassSegmentedControl(
                options = TaskPriority.entries,
                selected = priority,
                labelOf = { it.label },
                onSelect = { priority = it },
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Prazo do projeto",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = deadlineDate?.let { DateTimeUtils.formatDate(it) } ?: "Sem prazo definido",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (deadlineDate != null) {
                        TextButton(
                            onClick = { deadlineDate = null },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Limpar", color = palette.textSecondary)
                        }
                    }
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        onClick = { showDatePicker = true },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (deadlineDate == null) "Definir" else "Alterar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        if (goals.isNotEmpty()) {
            val goalTitle = goals.firstOrNull { it.goal.id == goalId }?.goal?.title ?: "Sem objetivo pessoal"
            NexusSelectField(
                label = "Objetivo pessoal vinculado",
                value = goalTitle,
                onClick = { showGoalDialog = true }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
    }

    if (showGoalDialog && goals.isNotEmpty()) {
        val options: List<PersonalGoalWithDetails?> = listOf(null) + goals
        val selectedOption = goals.firstOrNull { it.goal.id == goalId }
        NexusSelectionDialog(
            title = "Vincular a objetivo pessoal",
            options = options,
            selected = selectedOption,
            labelOf = { it?.goal?.title ?: "Sem objetivo pessoal" },
            onSelect = { chosen -> goalId = chosen?.goal?.id },
            onDismiss = { showGoalDialog = false }
        )
    }

    if (showDatePicker) {
        NexusDatePickerDialog(
            initialDate = deadlineDate ?: DateTimeUtils.todayLocalDate(),
            onDateSelected = { deadlineDate = it },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showDeleteConfirm && project != null) {
        val message = if (linkedTaskCount > 0) {
            "Excluir o projeto \"${project.name}\" desvinculará $linkedTaskCount tarefa(s), sem apagá-las."
        } else {
            "Excluir o projeto \"${project.name}\"?"
        }
        ConfirmDangerDialog(
            title = "Excluir projeto?",
            message = message,
            confirmLabel = "Excluir projeto",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(project.id)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showDiscardConfirm) {
        ConfirmDiscardChangesDialog(
            onConfirmDiscard = {
                showDiscardConfirm = false
                onDismiss()
            },
            onContinueEditing = { showDiscardConfirm = false }
        )
    }
}
