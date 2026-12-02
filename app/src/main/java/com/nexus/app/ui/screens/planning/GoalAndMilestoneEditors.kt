package com.nexus.app.ui.screens.planning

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
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.resolveBackAction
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
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonalGoalEditorSheet(
    existing: PersonalGoalEntity?,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        title: String,
        description: String,
        categoryId: String?,
        targetDateAt: Long?,
        status: GoalStatus,
        progressMode: GoalProgressMode,
        manualProgressPercent: Int,
        notes: String
    ) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val goalIdKey: String? = existing?.id
    val initialTargetDate = remember(goalIdKey) {
        existing?.targetDateAt?.let { DateTimeUtils.toLocalDate(it) }
    }
    val initTitle = existing?.title ?: ""
    val initDescription = existing?.description ?: ""
    val initCategoryId = existing?.categoryId
    val initStatus = existing?.status ?: GoalStatus.ACTIVE
    val initProgressMode = existing?.progressMode ?: GoalProgressMode.AUTO
    val initManualPct = existing?.manualProgressPercent ?: 0
    val initNotes = existing?.notes ?: ""

    var title by remember(goalIdKey) { mutableStateOf(initTitle) }
    var description by remember(goalIdKey) { mutableStateOf(initDescription) }
    var categoryId by remember(goalIdKey) { mutableStateOf(initCategoryId) }
    var targetDate by remember(goalIdKey) { mutableStateOf(initialTargetDate) }
    var status by remember(goalIdKey) { mutableStateOf(initStatus) }
    var progressMode by remember(goalIdKey) { mutableStateOf(initProgressMode) }
    var manualPct by remember(goalIdKey) { mutableFloatStateOf(initManualPct.toFloat()) }
    var notes by remember(goalIdKey) { mutableStateOf(initNotes) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }

    val hasUnsavedChanges = title != initTitle ||
        description != initDescription ||
        categoryId != initCategoryId ||
        targetDate != initialTargetDate ||
        status != initStatus ||
        progressMode != initProgressMode ||
        manualPct.toInt() != initManualPct ||
        notes != initNotes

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

    val selectedCategory = categories.firstOrNull { it.id == categoryId }

    NexusFormSheet(
        title = if (existing == null) "Novo objetivo pessoal" else "Editar objetivo",
        subtitle = "Defina metas de médio ou longo prazo e conecte marcos e tarefas",
        onDismiss = requestDismiss,
        sheetState = sheetState,
        footer = {
            NexusPrimaryButton(
                text = "Salvar objetivo",
                onClick = {
                    if (title.isBlank()) {
                        titleError = true
                    } else {
                        val targetEpoch = targetDate?.let { DateTimeUtils.localDateToEndOfDayEpoch(it) }
                        onSave(
                            existing?.id,
                            title,
                            description,
                            categoryId,
                            targetEpoch,
                            status,
                            progressMode,
                            manualPct.toInt().coerceIn(0, 100),
                            notes
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        NexusTextField(
            value = title,
            onValueChange = {
                title = it
                if (it.isNotBlank()) titleError = false
            },
            label = "Título *",
            placeholder = "Ex.: Certificação em arquitetura cloud",
            errorText = if (titleError) "Informe o título do objetivo." else null
        )

        NexusTextField(
            value = description,
            onValueChange = { description = it },
            label = "Descrição",
            placeholder = "Contexto e critério de sucesso",
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )

        NexusSelectField(
            label = "Categoria",
            value = selectedCategory?.name ?: "Sem categoria",
            leadingDotColor = selectedCategory?.let { parseHexColorOrDefault(it.colorHex, palette.highlight) },
            onClick = { showCategoryDialog = true }
        )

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
                        text = "Prazo-alvo",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = targetDate?.let { DateTimeUtils.formatDate(it) } ?: "Sem prazo-alvo definido",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (targetDate != null) {
                        TextButton(
                            onClick = { targetDate = null },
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
                            text = if (targetDate == null) "Definir" else "Alterar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Status",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GoalStatus.entries.forEach { st ->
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
                text = "Cálculo de progresso",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            NexusGlassSegmentedControl(
                options = GoalProgressMode.entries,
                selected = progressMode,
                labelOf = { mode ->
                    if (mode == GoalProgressMode.AUTO) "Automático" else "Manual (%)"
                },
                onSelect = { progressMode = it },
                modifier = Modifier.fillMaxWidth()
            )
            if (progressMode == GoalProgressMode.MANUAL) {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = false) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Progresso manual",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${manualPct.toInt()}%",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.highlight
                        )
                    }
                    Slider(
                        value = manualPct,
                        onValueChange = { manualPct = it },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.highlight,
                            activeTrackColor = palette.highlight,
                            inactiveTrackColor = palette.border
                        )
                    )
                }
            } else {
                Text(
                    text = "Calculado automaticamente por marcos, tarefas e projetos vinculados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        NexusTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Observações",
            placeholder = "Notas livres, aprendizados ou referências",
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )

        Spacer(modifier = Modifier.height(4.dp))
    }

    if (showCategoryDialog) {
        val options: List<CategoryEntity?> = listOf(null) + categories
        NexusSelectionDialog(
            title = "Categoria do objetivo",
            options = options,
            selected = selectedCategory,
            labelOf = { it?.name ?: "Sem categoria" },
            dotColorOf = { cat -> cat?.let { parseHexColorOrDefault(it.colorHex, palette.highlight) } },
            onSelect = { chosen -> categoryId = chosen?.id },
            onDismiss = { showCategoryDialog = false }
        )
    }

    if (showDatePicker) {
        NexusDatePickerDialog(
            initialDate = targetDate ?: DateTimeUtils.todayLocalDate(),
            onDateSelected = { targetDate = it },
            onDismiss = { showDatePicker = false }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MilestoneEditorSheet(
    existing: GoalMilestoneEntity?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, dueAt: Long?) -> Unit
) {
    val palette = LocalNexusPalette.current
    val milestoneIdKey: String? = existing?.id
    val initialDueDate = remember(milestoneIdKey) {
        existing?.dueAt?.let { DateTimeUtils.toLocalDate(it) }
    }
    val initTitle = existing?.title ?: ""
    val initDescription = existing?.description ?: ""

    var title by remember(milestoneIdKey) { mutableStateOf(initTitle) }
    var description by remember(milestoneIdKey) { mutableStateOf(initDescription) }
    var dueDate by remember(milestoneIdKey) { mutableStateOf(initialDueDate) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }

    val hasUnsavedChanges = title != initTitle ||
        description != initDescription ||
        dueDate != initialDueDate

    val currentIsDirty by rememberUpdatedState(hasUnsavedChanges)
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
        title = if (existing == null) "Novo marco" else "Editar marco",
        subtitle = "Etapa intermediária mensurável do objetivo",
        onDismiss = requestDismiss,
        sheetState = sheetState,
        footer = {
            NexusPrimaryButton(
                text = "Salvar marco",
                onClick = {
                    if (title.isBlank()) {
                        titleError = true
                    } else {
                        onSave(title, description, dueDate?.let { DateTimeUtils.localDateToEndOfDayEpoch(it) })
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        NexusTextField(
            value = title,
            onValueChange = {
                title = it
                if (it.isNotBlank()) titleError = false
            },
            label = "Título do marco *",
            placeholder = "Ex.: Concluir simulado oficial",
            errorText = if (titleError) "Informe o título do marco." else null
        )

        NexusTextField(
            value = description,
            onValueChange = { description = it },
            label = "Descrição",
            placeholder = "Detalhes opcionais do marco",
            singleLine = false,
            minLines = 2,
            maxLines = 3
        )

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
                        text = "Prazo do marco",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = dueDate?.let { DateTimeUtils.formatDate(it) } ?: "Sem prazo",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dueDate != null) {
                        TextButton(
                            onClick = { dueDate = null },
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
                            text = if (dueDate == null) "Definir" else "Alterar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        NexusDatePickerDialog(
            initialDate = dueDate ?: DateTimeUtils.todayLocalDate(),
            onDateSelected = { dueDate = it },
            onDismiss = { showDatePicker = false }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProgressLogSheet(
    initialPercent: Int,
    isManualMode: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, String) -> Unit
) {
    val palette = LocalNexusPalette.current
    var sliderValue by remember(initialPercent) { mutableFloatStateOf(initialPercent.toFloat()) }
    var note by remember { mutableStateOf("") }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val hasUnsavedChanges = note.isNotEmpty() || (isManualMode && sliderValue.toInt() != initialPercent)
    val currentIsDirty by rememberUpdatedState(hasUnsavedChanges)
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
        title = "Registrar evolução",
        subtitle = "Acompanhe marcos e aprendizados ao longo do tempo",
        onDismiss = requestDismiss,
        sheetState = sheetState,
        footer = {
            NexusPrimaryButton(
                text = "Registrar evolução",
                onClick = { onSave(sliderValue.toInt().coerceIn(0, 100), note) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        if (isManualMode) {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Percentual atual",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${sliderValue.toInt()}%",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.highlight
                    )
                }
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.highlight,
                        activeTrackColor = palette.highlight,
                        inactiveTrackColor = palette.border
                    )
                )
            }
        } else {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = false) {
                Text(
                    text = "Progresso automático atual: $initialPercent%. Este registro será salvo no histórico de evolução.",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }
        }

        NexusTextField(
            value = note,
            onValueChange = { note = it },
            label = "Anotação sobre o avanço",
            placeholder = "O que avançou desde a última atualização?",
            singleLine = false,
            minLines = 2,
            maxLines = 4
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> GoalLinkPickerSheet(
    title: String,
    emptyMessage: String,
    items: List<T>,
    titleOf: (T) -> String,
    subtitleOf: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusFormSheet(
        title = title,
        onDismiss = onDismiss
    ) {
        if (items.isEmpty()) {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = false) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        } else {
            items.forEach { entry ->
                NexusCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    onClick = {
                        onSelect(entry)
                        onDismiss()
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Link,
                            contentDescription = null,
                            tint = palette.highlight,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = titleOf(entry),
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = subtitleOf(entry),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
