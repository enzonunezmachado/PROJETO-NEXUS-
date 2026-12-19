package com.nexus.app.ui.screens.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.domain.rules.ReminderRules
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.components.NexusCollapsibleSection
import com.nexus.app.ui.components.NexusFormSheet
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentEditorSheet(
    existingAppointment: AppointmentEntity?,
    existingRecurrence: TaskRecurrenceEntity? = null,
    existingChecklistItems: List<ScheduleChecklistItemEntity> = emptyList(),
    categories: List<CategoryEntity>,
    events: List<EventWithDetails> = emptyList(),
    initialDate: LocalDate,
    existingReminder: ReminderEntity? = null,
    defaultReminderMinutes: Int = 30,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        title: String,
        description: String,
        categoryId: String?,
        eventId: String?,
        startAt: Long,
        endAt: Long,
        isAllDay: Boolean,
        location: String,
        link: String,
        reminderMinutesBefore: Int?,
        recurrenceDraft: TaskRecurrenceDraft?,
        recurringEditScope: RecurringEditScope,
        checklistDrafts: List<Triple<String?, String, Boolean>>
    ) -> Unit,
    onDelete: (String, RecurringEditScope) -> Unit,
    onError: (String, Throwable) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current

    val appointmentId: String? = existingAppointment?.id
    val activeRecurrence = existingRecurrence?.takeIf { it.isActive }
    val activeRecurrenceId: String? = activeRecurrence?.id
    val activeRecurrenceUpdatedAt: Long? = activeRecurrence?.updatedAt
    val reminderId: String? = existingReminder?.id
    val reminderMinutesKey: Int? = existingReminder?.minutesBefore
    val reminderStatusKey: Any? = existingReminder?.status

    val initStartDate = remember(appointmentId, initialDate) {
        existingAppointment?.let { DateTimeUtils.toLocalDate(it.startAt) } ?: initialDate
    }
    val initStartTime = remember(appointmentId) {
        existingAppointment?.let { DateTimeUtils.epochToLocalTime(it.startAt) } ?: LocalTime.of(9, 0)
    }
    val initEndDate = remember(appointmentId, initialDate) {
        existingAppointment?.let { DateTimeUtils.toLocalDate(it.endAt) } ?: initialDate
    }
    val initEndTime = remember(appointmentId) {
        existingAppointment?.let { DateTimeUtils.epochToLocalTime(it.endAt) } ?: LocalTime.of(10, 0)
    }
    val initReminderMinutes = remember(appointmentId, reminderId, reminderMinutesKey, reminderStatusKey) {
        ReminderRules.resolveEditorReminderMinutes(existingReminder)
    }
    val initRecFrequency = activeRecurrence?.frequency
    val initCustomIntervalText = (activeRecurrence?.customIntervalDays?.coerceAtLeast(1) ?: 2).toString()
    val initWeekdaysMask = activeRecurrence?.weekdaysMask ?: 0
    val initRecStartDate = remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt, initStartDate) {
        RecurrenceEngine.parseLocalDateOrNull(activeRecurrence?.startDateIso) ?: initStartDate
    }
    val initRecEndDate = remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        RecurrenceEngine.parseLocalDateOrNull(activeRecurrence?.endDateIso)
    }
    val initMaxOccurrencesText = activeRecurrence?.maxOccurrences?.takeIf { it > 0 }?.toString() ?: ""
    val initRecEndMode = when {
        initRecEndDate != null -> "DATE"
        activeRecurrence?.maxOccurrences != null && activeRecurrence.maxOccurrences > 0 -> "COUNT"
        else -> "NONE"
    }

    val initTitle = existingAppointment?.title ?: ""
    val initDescription = existingAppointment?.description ?: ""
    val initCategoryId = existingAppointment?.categoryId
    val initEventId = existingAppointment?.eventId
    val initIsAllDay = existingAppointment?.isAllDay ?: false
    val initLocation = existingAppointment?.location ?: ""
    val initLink = existingAppointment?.link ?: ""

    var title by remember(appointmentId) { mutableStateOf(initTitle) }
    var description by remember(appointmentId) { mutableStateOf(initDescription) }
    var categoryId by remember(appointmentId) { mutableStateOf(initCategoryId) }
    var eventId by remember(appointmentId) { mutableStateOf(initEventId) }
    var isAllDay by remember(appointmentId) { mutableStateOf(initIsAllDay) }
    var location by remember(appointmentId) { mutableStateOf(initLocation) }
    var link by remember(appointmentId) { mutableStateOf(initLink) }

    var startDate by remember(appointmentId) { mutableStateOf(initStartDate) }
    var startTime by remember(appointmentId) { mutableStateOf(initStartTime) }
    var endDate by remember(appointmentId) { mutableStateOf(initEndDate) }
    var endTime by remember(appointmentId) { mutableStateOf(initEndTime) }

    var recurrenceFrequency by remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(initRecFrequency)
    }
    var customIntervalDaysText by remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(initCustomIntervalText)
    }
    var weekdaysMask by remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(initWeekdaysMask)
    }
    var recurrenceStartDate by remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(initRecStartDate)
    }
    var recurrenceStartCustomized by remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(activeRecurrence != null)
    }
    var recurrenceEndMode by remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(initRecEndMode)
    }
    var recurrenceEndDate by remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(initRecEndDate)
    }
    var maxOccurrencesText by remember(appointmentId, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(initMaxOccurrencesText)
    }
    var showMoreDetails by remember(appointmentId, activeRecurrenceId) {
        mutableStateOf(activeRecurrence != null)
    }
    var showLocationSection by remember(appointmentId) {
        mutableStateOf(initLocation.isNotBlank() || initLink.isNotBlank() || initDescription.isNotBlank())
    }
    var showOrganizationSection by remember(appointmentId, activeRecurrenceId) {
        mutableStateOf(
            initCategoryId != null ||
                initEventId != null ||
                activeRecurrence != null ||
                existingChecklistItems.isNotEmpty()
        )
    }
    var showRecurrenceFreqDialog by remember { mutableStateOf(false) }
    var showRecStartDatePicker by remember { mutableStateOf(false) }
    var showRecEndDatePicker by remember { mutableStateOf(false) }
    var pendingScopeSaveAction by remember { mutableStateOf<((RecurringEditScope) -> Unit)?>(null) }
    var pendingRuleChangeConfirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var pickTarget by remember { mutableStateOf<String?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }
    var reminderMinutesBefore by remember(appointmentId, reminderId) {
        mutableStateOf(initReminderMinutes)
    }
    var reminderModified by remember(appointmentId, reminderId) { mutableStateOf(false) }

    var checklistInitialized by remember(appointmentId) { mutableStateOf(false) }
    var initialChecklistSnapshot by remember(appointmentId) {
        mutableStateOf<List<Triple<String?, String, Boolean>>>(emptyList())
    }
    val draftChecklist = remember(appointmentId) {
        mutableStateListOf<Triple<String?, String, Boolean>>()
    }
    var newChecklistItemText by remember(appointmentId) { mutableStateOf("") }

    LaunchedEffect(appointmentId, existingChecklistItems) {
        val mapped = existingChecklistItems
            .sortedBy { it.sortOrder }
            .map { Triple<String?, String, Boolean>(it.id, it.title, it.isCompleted) }
        val userEditedChecklist = draftChecklist.toList() != initialChecklistSnapshot ||
            newChecklistItemText.isNotBlank()
        if (!checklistInitialized || (!userEditedChecklist && mapped != initialChecklistSnapshot)) {
            initialChecklistSnapshot = mapped
            draftChecklist.clear()
            draftChecklist.addAll(mapped)
            checklistInitialized = true
        }
    }

    val recurrenceRuleChanged = recurrenceFrequency != initRecFrequency ||
        (recurrenceFrequency == TaskRecurrenceFrequency.CUSTOM_DAYS &&
            customIntervalDaysText.trim() != initCustomIntervalText) ||
        (recurrenceFrequency == TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS &&
            weekdaysMask != initWeekdaysMask) ||
        (recurrenceFrequency != null && (
            recurrenceStartDate != initRecStartDate ||
                recurrenceEndMode != initRecEndMode ||
                (recurrenceEndMode == "DATE" && recurrenceEndDate != initRecEndDate) ||
                (recurrenceEndMode == "COUNT" && maxOccurrencesText.trim() != initMaxOccurrencesText)
            ))

    val initChecklistTitles = initialChecklistSnapshot.map { it.second.trim() }
    val currentChecklistTitles = draftChecklist.map { it.second.trim() } +
        listOfNotNull(newChecklistItemText.trim().takeIf { it.isNotEmpty() })
    val checklistStructureChanged = currentChecklistTitles != initChecklistTitles
    val checklistChanged = draftChecklist.toList() != initialChecklistSnapshot ||
        newChecklistItemText.isNotBlank()

    val templateFieldsChanged = title != initTitle ||
        description != initDescription ||
        categoryId != initCategoryId ||
        eventId != initEventId ||
        isAllDay != initIsAllDay ||
        location != initLocation ||
        link != initLink ||
        startDate != initStartDate ||
        endDate != initEndDate ||
        (!isAllDay && (startTime != initStartTime || endTime != initEndTime)) ||
        reminderModified ||
        checklistStructureChanged

    val hasUnsavedChanges = templateFieldsChanged || checklistChanged || recurrenceRuleChanged

    fun dispatchSaveWithScopeHandling(executeSave: (RecurringEditScope) -> Unit) {
        if (activeRecurrence == null) {
            executeSave(RecurringEditScope.THIS_OCCURRENCE_ONLY)
        } else if (recurrenceRuleChanged) {
            pendingRuleChangeConfirmAction = { executeSave(RecurringEditScope.ENTIRE_SERIES) }
        } else if (templateFieldsChanged) {
            pendingScopeSaveAction = executeSave
        } else {
            executeSave(RecurringEditScope.THIS_OCCURRENCE_ONLY)
        }
    }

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
        title = if (existingAppointment == null) "Novo compromisso" else "Detalhes do compromisso",
        onDismiss = requestDismiss,
        sheetState = sheetState,
        headerAction = if (existingAppointment != null) {
            {
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Excluir compromisso",
                        tint = palette.danger
                    )
                }
            }
        } else {
            null
        },
        footer = {
            NexusPrimaryButton(
                text = "Salvar compromisso",
                onClick = {
                    if (title.isBlank()) {
                        titleError = true
                        return@NexusPrimaryButton
                    }
                    val startEpoch = if (isAllDay) {
                        DateTimeUtils.startOfDayEpoch(startDate)
                    } else {
                        DateTimeUtils.localDateTimeToEpoch(startDate, startTime)
                    }
                    val endEpoch = if (isAllDay) {
                        DateTimeUtils.localDateToEndOfDayEpoch(if (endDate < startDate) startDate else endDate)
                    } else {
                        DateTimeUtils.localDateTimeToEpoch(
                            if (endDate < startDate) startDate else endDate,
                            endTime
                        )
                    }
                    val recDraft = buildTaskRecurrenceDraft(
                        recurrenceFrequency = recurrenceFrequency,
                        customIntervalDaysText = customIntervalDaysText,
                        weekdaysMask = weekdaysMask,
                        recurrenceStartDate = recurrenceStartDate,
                        recurrenceEndMode = recurrenceEndMode,
                        recurrenceEndDate = recurrenceEndDate,
                        maxOccurrencesText = maxOccurrencesText
                    )
                    val finalChecklistDrafts = buildFinalChecklistDrafts(
                        draftChecklist = draftChecklist,
                        pendingItemText = newChecklistItemText
                    )
                    dispatchSaveWithScopeHandling { editScope ->
                        onSave(
                            existingAppointment?.id,
                            title,
                            description,
                            categoryId,
                            eventId,
                            startEpoch,
                            endEpoch,
                            isAllDay,
                            location,
                            link,
                            if (reminderModified) (reminderMinutesBefore ?: defaultReminderMinutes) else null,
                            recDraft,
                            editScope,
                            finalChecklistDrafts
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
            errorText = if (titleError) "Informe o título do compromisso." else null,
            singleLine = true
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Dia inteiro", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            NexusSwitch(checked = isAllDay, onCheckedChange = { isAllDay = it })
        }

        AppointmentScheduleCard(
            startDate = startDate,
            startTime = startTime,
            endDate = endDate,
            endTime = endTime,
            isAllDay = isAllDay,
            reminderMinutesBefore = reminderMinutesBefore,
            onPickTarget = { pickTarget = it },
            onSelectReminderMinutes = {
                reminderMinutesBefore = it
                reminderModified = true
            }
        )

        val locationSummary = buildList {
            if (location.isNotBlank()) add(location.trim())
            if (link.isNotBlank()) add("Com link")
            if (description.isNotBlank()) add("Com descrição")
        }.ifEmpty { listOf("Local, link ou descrição (opcional)") }.joinToString(" · ")

        NexusCollapsibleSection(
            title = "Local, link e descrição",
            summary = locationSummary,
            expanded = showLocationSection,
            onToggle = { showLocationSection = !showLocationSection }
        ) {
            NexusTextField(
                value = location,
                onValueChange = { location = it },
                label = "Local",
                singleLine = true
            )

            NexusTextField(
                value = link,
                onValueChange = { link = it },
                label = "Link opcional (URL ou Maps)",
                singleLine = true
            )

            AppointmentExternalLinksRow(
                link = link,
                location = location,
                onError = onError
            )

            NexusTextField(
                value = description,
                onValueChange = { description = it },
                label = "Descrição",
                singleLine = false,
                minLines = 2,
                maxLines = 4
            )
        }

        val selectedCategory = categories.firstOrNull { it.id == categoryId }
        val orgSummary = buildList {
            selectedCategory?.name?.let { add(it) }
            events.firstOrNull { it.event.id == eventId }?.event?.name?.let { add(it) }
            if (draftChecklist.isNotEmpty()) add("${draftChecklist.size} item(ns) no checklist")
            if (recurrenceFrequency != null) add("Recorrente")
        }.ifEmpty { listOf("Categoria, evento, checklist e repetição") }.joinToString(" · ")

        NexusCollapsibleSection(
            title = "Organização, checklist e recorrência",
            summary = orgSummary,
            expanded = showOrganizationSection,
            onToggle = { showOrganizationSection = !showOrganizationSection }
        ) {
            NexusSelectField(
                label = "Categoria",
                value = selectedCategory?.name ?: "Sem categoria",
                leadingDotColor = selectedCategory?.colorHex?.let {
                    parseHexColorOrDefault(it, palette.highlight)
                },
                onClick = { showCategoryDialog = true }
            )

            if (events.isNotEmpty() || eventId != null) {
                val evName = events.firstOrNull { it.event.id == eventId }?.event?.name ?: "Sem evento"
                NexusSelectField(
                    label = "Evento vinculado",
                    value = evName,
                    onClick = { showEventDialog = true }
                )
            }

            ScheduleChecklistSectionCard(
                items = draftChecklist,
                newItemText = newChecklistItemText,
                onNewItemTextChange = { newChecklistItemText = it },
                notice = if (activeRecurrence != null) {
                    "Marcações e edições neste checklist ficam isoladas apenas nesta ocorrência."
                } else {
                    null
                }
            )

            TaskRecurrenceSectionCard(
                showMoreDetails = showMoreDetails,
                onToggleMoreDetails = { showMoreDetails = !showMoreDetails },
                recurrenceFrequency = recurrenceFrequency,
                showRecurrenceFreqDropdown = showRecurrenceFreqDialog,
                onToggleRecurrenceFreqDropdown = { showRecurrenceFreqDialog = it },
                onSelectRecurrenceFrequency = { freq ->
                    recurrenceFrequency = freq
                    if (freq != null) {
                        if (!recurrenceStartCustomized) {
                            recurrenceStartDate = startDate
                        }
                        if (freq == TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS && weekdaysMask == 0) {
                            weekdaysMask = RecurrenceEngine.weekdayBit(startDate.dayOfWeek)
                        }
                    }
                },
                customIntervalDaysText = customIntervalDaysText,
                onCustomIntervalChange = { customIntervalDaysText = it },
                weekdaysMask = weekdaysMask,
                onWeekdaysMaskChange = { weekdaysMask = it },
                recurrenceStartDate = recurrenceStartDate,
                onPickRecurrenceStartDate = { showRecStartDatePicker = true },
                recurrenceEndMode = recurrenceEndMode,
                onSelectRecurrenceEndMode = { modeKey ->
                    recurrenceEndMode = modeKey
                    if (modeKey == "DATE" && recurrenceEndDate == null) {
                        recurrenceEndDate = recurrenceStartDate.plusMonths(1)
                    } else if (modeKey == "COUNT" && maxOccurrencesText.isBlank()) {
                        maxOccurrencesText = "5"
                    }
                },
                recurrenceEndDate = recurrenceEndDate,
                onPickRecurrenceEndDate = { showRecEndDatePicker = true },
                maxOccurrencesText = maxOccurrencesText,
                onMaxOccurrencesChange = { maxOccurrencesText = it }
            )
        }
    }

    AppointmentEditorDialogs(
        existingAppointment = existingAppointment,
        hasActiveRecurrence = activeRecurrence != null,
        recurrenceFrequency = recurrenceFrequency,
        categories = categories,
        selectedCategoryId = categoryId,
        onSelectCategoryId = { categoryId = it },
        showCategoryDialog = showCategoryDialog,
        onDismissCategoryDialog = { showCategoryDialog = false },
        events = events,
        selectedEventId = eventId,
        onSelectEventId = { eventId = it },
        showEventDialog = showEventDialog,
        onDismissEventDialog = { showEventDialog = false },
        pickTarget = pickTarget,
        onClearPickTarget = { pickTarget = null },
        startDate = startDate,
        onStartDateSelected = {
            startDate = it
            if (endDate < it) endDate = it
            if (!recurrenceStartCustomized) {
                recurrenceStartDate = it
            }
        },
        endDate = endDate,
        onEndDateSelected = { endDate = it },
        startTime = startTime,
        onStartTimeSelected = { startTime = it },
        endTime = endTime,
        onEndTimeSelected = { endTime = it },
        showRecStartDatePicker = showRecStartDatePicker,
        onDismissRecStartDatePicker = { showRecStartDatePicker = false },
        recurrenceStartDate = recurrenceStartDate,
        onRecurrenceStartDateSelected = { picked ->
            recurrenceStartDate = picked
            recurrenceStartCustomized = true
        },
        showRecEndDatePicker = showRecEndDatePicker,
        onDismissRecEndDatePicker = { showRecEndDatePicker = false },
        recurrenceEndDate = recurrenceEndDate,
        onRecurrenceEndDateSelected = { picked ->
            recurrenceEndDate = if (picked.isBefore(recurrenceStartDate)) recurrenceStartDate else picked
        },
        showDeleteConfirm = showDeleteConfirm,
        onDismissDeleteConfirm = { showDeleteConfirm = false },
        onConfirmDelete = { deleteScope ->
            showDeleteConfirm = false
            existingAppointment?.let { onDelete(it.id, deleteScope) }
        },
        pendingScopeSaveAction = pendingScopeSaveAction,
        onClearPendingScopeSave = { pendingScopeSaveAction = null },
        pendingRuleChangeConfirmAction = pendingRuleChangeConfirmAction,
        onClearPendingRuleChange = { pendingRuleChangeConfirmAction = null },
        showDiscardConfirm = showDiscardConfirm,
        onDismissDiscardConfirm = { showDiscardConfirm = false },
        onConfirmDiscard = {
            showDiscardConfirm = false
            onDismiss()
        }
    )
}
