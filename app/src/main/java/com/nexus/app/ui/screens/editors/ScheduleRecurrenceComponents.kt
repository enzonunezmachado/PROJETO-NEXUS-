package com.nexus.app.ui.screens.editors

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusSelectionDialog
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

fun buildTaskRecurrenceDraft(
    recurrenceFrequency: TaskRecurrenceFrequency?,
    customIntervalDaysText: String,
    weekdaysMask: Int,
    recurrenceStartDate: LocalDate,
    recurrenceEndMode: String,
    recurrenceEndDate: LocalDate?,
    maxOccurrencesText: String
): TaskRecurrenceDraft? {
    val freq = recurrenceFrequency ?: return null
    val interval = (customIntervalDaysText.toIntOrNull() ?: 1).coerceAtLeast(1)
    val effectiveMask = if (freq == TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS) {
        weekdaysMask.takeIf { it > 0 } ?: RecurrenceEngine.weekdayBit(recurrenceStartDate.dayOfWeek)
    } else {
        0
    }
    val effectiveEndDateIso = if (recurrenceEndMode == "DATE") {
        (recurrenceEndDate ?: recurrenceStartDate.plusMonths(1)).toString()
    } else {
        null
    }
    val effectiveMaxOccurrences = if (recurrenceEndMode == "COUNT") {
        (maxOccurrencesText.toIntOrNull() ?: 5).coerceAtLeast(1)
    } else {
        null
    }
    return TaskRecurrenceDraft(
        frequency = freq,
        customIntervalDays = interval,
        weekdaysMask = effectiveMask,
        startDateIso = recurrenceStartDate.toString(),
        endDateIso = effectiveEndDateIso,
        maxOccurrences = effectiveMaxOccurrences
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskRecurrenceSectionCard(
    showMoreDetails: Boolean,
    onToggleMoreDetails: () -> Unit,
    recurrenceFrequency: TaskRecurrenceFrequency?,
    showRecurrenceFreqDropdown: Boolean,
    onToggleRecurrenceFreqDropdown: (Boolean) -> Unit,
    onSelectRecurrenceFrequency: (TaskRecurrenceFrequency?) -> Unit,
    customIntervalDaysText: String,
    onCustomIntervalChange: (String) -> Unit,
    weekdaysMask: Int,
    onWeekdaysMaskChange: (Int) -> Unit,
    recurrenceStartDate: LocalDate,
    onPickRecurrenceStartDate: () -> Unit,
    recurrenceEndMode: String,
    onSelectRecurrenceEndMode: (String) -> Unit,
    recurrenceEndDate: LocalDate?,
    onPickRecurrenceEndDate: () -> Unit,
    maxOccurrencesText: String,
    onMaxOccurrencesChange: (String) -> Unit,
    subtitleWhenEmpty: String = "Repetição e opções da série",
    infoNotice: String? = null
) {
    val palette = LocalNexusPalette.current
    val selectedPillTextColor = if (palette.isDark) palette.background else Color.White

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { onToggleMoreDetails() },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Repeat,
                    contentDescription = null,
                    tint = if (recurrenceFrequency != null) palette.accentNeon else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Mais detalhes",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = recurrenceFrequency?.let { "Repetir: ${it.label}" } ?: subtitleWhenEmpty,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                }
            }
            Icon(
                imageVector = if (showMoreDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (showMoreDetails) "Recolher detalhes" else "Expandir detalhes",
                tint = palette.textSecondary
            )
        }

        if (showMoreDetails) {
            Spacer(modifier = Modifier.height(12.dp))
            NexusSelectField(
                label = "Repetição",
                value = recurrenceFrequency?.label ?: "Não repetir",
                onClick = { onToggleRecurrenceFreqDropdown(true) }
            )

            if (recurrenceFrequency == TaskRecurrenceFrequency.CUSTOM_DAYS) {
                Spacer(modifier = Modifier.height(10.dp))
                NexusTextField(
                    value = customIntervalDaysText,
                    onValueChange = { raw ->
                        onCustomIntervalChange(raw.filter { it.isDigit() }.take(3))
                    },
                    label = "Intervalo em dias",
                    supportingText = "Mínimo de 1 dia entre ocorrências.",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }

            if (recurrenceFrequency == TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Dias da semana",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DayOfWeek.entries.forEach { day ->
                        val bit = RecurrenceEngine.weekdayBit(day)
                        val selected = (weekdaysMask and bit) != 0
                        val dayLabel = day.getDisplayName(TextStyle.SHORT, DateTimeUtils.LOCALE_PT_BR)
                            .replace(".", "")
                            .replaceFirstChar { it.uppercase(DateTimeUtils.LOCALE_PT_BR) }
                        NexusGlassPill(
                            selected = selected,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            onClick = {
                                val nextMask = if (selected) weekdaysMask and bit.inv() else weekdaysMask or bit
                                if (nextMask != 0) {
                                    onWeekdaysMaskChange(nextMask)
                                }
                            }
                        ) {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) selectedPillTextColor else palette.textPrimary
                            )
                        }
                    }
                }
            }

            if (recurrenceFrequency != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Início da série",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = DateTimeUtils.formatDate(recurrenceStartDate),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textPrimary
                        )
                    }
                    NexusSecondaryButton(
                        text = "Alterar",
                        onClick = onPickRecurrenceStartDate
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Término da repetição",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "NONE" to "Sem fim",
                        "DATE" to "Até data",
                        "COUNT" to "Máx. ocorrências"
                    ).forEach { (modeKey, label) ->
                        val isSelected = recurrenceEndMode == modeKey
                        NexusGlassPill(
                            selected = isSelected,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            onClick = { onSelectRecurrenceEndMode(modeKey) }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSelected) selectedPillTextColor else palette.textPrimary
                            )
                        }
                    }
                }

                if (recurrenceEndMode == "DATE") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Data final",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                            Text(
                                text = DateTimeUtils.formatDate(recurrenceEndDate ?: recurrenceStartDate.plusMonths(1)),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textPrimary
                            )
                        }
                        NexusSecondaryButton(
                            text = "Alterar",
                            onClick = onPickRecurrenceEndDate
                        )
                    }
                } else if (recurrenceEndMode == "COUNT") {
                    Spacer(modifier = Modifier.height(10.dp))
                    NexusTextField(
                        value = maxOccurrencesText,
                        onValueChange = { raw ->
                            onMaxOccurrencesChange(raw.filter { it.isDigit() }.take(3))
                        },
                        label = "Máximo de ocorrências",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }

                if (!infoNotice.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = infoNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }

    if (showRecurrenceFreqDropdown) {
        val options: List<TaskRecurrenceFrequency?> = listOf(null) + TaskRecurrenceFrequency.entries
        NexusSelectionDialog(
            title = "Repetição",
            options = options,
            selected = recurrenceFrequency,
            labelOf = { it?.label ?: "Não repetir" },
            onSelect = onSelectRecurrenceFrequency,
            onDismiss = { onToggleRecurrenceFreqDropdown(false) }
        )
    }
}

@Composable
fun RecurringScopeConfirmDialogs(
    entityTitle: String?,
    hasActiveRecurrence: Boolean,
    recurrenceFrequency: TaskRecurrenceFrequency?,
    deleteTitle: String,
    deleteRecurringTitle: String,
    deleteSingleMessage: String,
    deleteRecurringMessage: String,
    updateRecurringTitle: String,
    showDeleteConfirm: Boolean,
    onDismissDeleteConfirm: () -> Unit,
    onConfirmDelete: (RecurringEditScope) -> Unit,
    pendingScopeSaveAction: ((RecurringEditScope) -> Unit)?,
    onClearPendingScopeSave: () -> Unit,
    pendingRuleChangeConfirmAction: (() -> Unit)?,
    onClearPendingRuleChange: () -> Unit
) {
    val palette = LocalNexusPalette.current

    if (showDeleteConfirm && entityTitle != null) {
        if (hasActiveRecurrence) {
            ScopeChoiceGlassDialog(
                title = deleteRecurringTitle,
                message = deleteRecurringMessage,
                isDestructive = true,
                secondaryActionLabel = "Toda a série",
                primaryActionLabel = "Só esta",
                onDismiss = onDismissDeleteConfirm,
                onSecondaryAction = { onConfirmDelete(RecurringEditScope.ENTIRE_SERIES) },
                onPrimaryAction = { onConfirmDelete(RecurringEditScope.THIS_OCCURRENCE_ONLY) }
            )
        } else {
            ConfirmDangerDialog(
                title = deleteTitle,
                message = deleteSingleMessage,
                onConfirm = { onConfirmDelete(RecurringEditScope.THIS_OCCURRENCE_ONLY) },
                onDismiss = onDismissDeleteConfirm
            )
        }
    }

    pendingScopeSaveAction?.let { executeSave ->
        ScopeChoiceGlassDialog(
            title = updateRecurringTitle,
            message = "Deseja aplicar as alterações somente nesta ocorrência ou no modelo de toda a série?",
            isDestructive = false,
            secondaryActionLabel = "Toda a série",
            primaryActionLabel = "Só esta ocorrência",
            onDismiss = onClearPendingScopeSave,
            onSecondaryAction = {
                onClearPendingScopeSave()
                executeSave(RecurringEditScope.ENTIRE_SERIES)
            },
            onPrimaryAction = {
                onClearPendingScopeSave()
                executeSave(RecurringEditScope.THIS_OCCURRENCE_ONLY)
            }
        )
    }

    pendingRuleChangeConfirmAction?.let { confirmSeriesSave ->
        NexusDialog(
            title = "Alterar regra da série?",
            onDismiss = onClearPendingRuleChange,
            icon = Icons.Outlined.Repeat,
            iconTint = palette.highlight,
            confirmLabel = "Aplicar na série",
            onConfirm = {
                onClearPendingRuleChange()
                confirmSeriesSave()
            }
        ) {
            Text(
                text = if (recurrenceFrequency == null) {
                    "Remover a repetição encerrará a série recorrente, preservando registros já realizados quando aplicável."
                } else {
                    "Alterações na frequência, dias ou período de repetição serão aplicadas a toda a série."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun ScopeChoiceGlassDialog(
    title: String,
    message: String,
    isDestructive: Boolean,
    secondaryActionLabel: String,
    primaryActionLabel: String,
    onDismiss: () -> Unit,
    onSecondaryAction: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val shape = RoundedCornerShape(24.dp)
    val fillBrush = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.verticalGradient(listOf(Color(0xFF19191F), Color(0xFF0D0D11)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFF7F8FA), Color(0xFFE7EAEE)))
        }
    }
    val borderBrush = remember(palette.isDark, palette.border) {
        if (palette.isDark) {
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f)))
        } else {
            Brush.linearGradient(listOf(palette.border, palette.border))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(fillBrush, shape)
                    .border(BorderStroke(1.dp, borderBrush), shape)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isDestructive) Icons.Outlined.WarningAmber else Icons.Outlined.Repeat,
                        contentDescription = null,
                        tint = if (isDestructive) palette.danger else palette.highlight,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexusPrimaryButton(
                        text = primaryActionLabel,
                        onClick = onPrimaryAction,
                        isDestructive = isDestructive,
                        modifier = Modifier.fillMaxWidth()
                    )
                    NexusSecondaryButton(
                        text = secondaryActionLabel,
                        onClick = onSecondaryAction,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Cancelar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}
