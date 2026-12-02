package com.nexus.app.ui.screens.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.components.NexusFormSheet
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.screens.editors.ScheduleChecklistSectionCard
import com.nexus.app.ui.screens.editors.TaskRecurrenceSectionCard
import com.nexus.app.ui.screens.editors.buildFinalChecklistDrafts
import com.nexus.app.ui.screens.editors.buildTaskRecurrenceDraft
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditorSheet(
    existingEvent: EventWithDetails?,
    existingRecurrence: TaskRecurrenceEntity? = null,
    existingChecklistItems: List<ScheduleChecklistItemEntity> = emptyList(),
    categories: List<CategoryEntity>,
    creditCards: List<CreditCardEntity>,
    existingReminder: ReminderEntity? = null,
    defaultReminderMinutes: Int = 60,
    countLinkedAppointments: suspend (String) -> Int = { 0 },
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        description: String,
        categoryId: String?,
        startAt: Long,
        endAt: Long,
        isAllDay: Boolean,
        officialLink: String,
        ticketLink: String,
        locationName: String,
        address: String,
        city: String,
        state: String,
        notes: String,
        eventStatus: EventLifecycleStatus,
        ticketStatus: TicketStatus,
        ticketPriceCents: Long,
        ticketQuantity: Int,
        ticketFeesCents: Long,
        ticketPurchaseDate: Long?,
        ticketDueDate: Long?,
        paymentMethod: PaymentMethod,
        creditCardId: String?,
        installmentsCount: Int,
        reminderMinutesBefore: Int?,
        recurrenceDraft: TaskRecurrenceDraft?,
        recurringEditScope: RecurringEditScope,
        checklistDrafts: List<Triple<String?, String, Boolean>>
    ) -> Unit,
    onDelete: (String, RecurringEditScope) -> Unit,
    onAddLinkedTask: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    onAddAdditionalExpense: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onError: (String, Throwable) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val ev = existingEvent?.event
    val evId: String? = ev?.id
    val activeRecurrence = existingRecurrence?.takeIf { it.isActive }
    val activeRecurrenceId: String? = activeRecurrence?.id
    val activeRecurrenceUpdatedAt: Long? = activeRecurrence?.updatedAt
    val reminderId: String? = existingReminder?.id
    val reminderMinutesKey: Int? = existingReminder?.minutesBefore
    val reminderStatusKey: Any? = existingReminder?.status

    val init = remember(
        evId,
        activeRecurrenceId,
        activeRecurrenceUpdatedAt,
        reminderId,
        reminderMinutesKey,
        reminderStatusKey
    ) {
        buildEventEditorInitialState(ev, activeRecurrence, existingReminder)
    }

    var name by remember(evId) { mutableStateOf(init.name) }
    var description by remember(evId) { mutableStateOf(init.description) }
    var categoryId by remember(evId) { mutableStateOf(init.categoryId) }
    var isAllDay by remember(evId) { mutableStateOf(init.isAllDay) }
    var startDate by remember(evId) { mutableStateOf(init.startDate) }
    var startTime by remember(evId) { mutableStateOf(init.startTime) }
    var endDate by remember(evId) { mutableStateOf(init.endDate) }
    var endTime by remember(evId) { mutableStateOf(init.endTime) }

    var officialLink by remember(evId) { mutableStateOf(init.officialLink) }
    var ticketLink by remember(evId) { mutableStateOf(init.ticketLink) }
    var locationName by remember(evId) { mutableStateOf(init.locationName) }
    var address by remember(evId) { mutableStateOf(init.address) }
    var city by remember(evId) { mutableStateOf(init.city) }
    var state by remember(evId) { mutableStateOf(init.state) }
    var notes by remember(evId) { mutableStateOf(init.notes) }

    var eventStatus by remember(evId) { mutableStateOf(init.eventStatus) }
    var ticketStatus by remember(evId) { mutableStateOf(init.ticketStatus) }
    var ticketPriceInput by remember(evId) { mutableStateOf(init.ticketPrice) }
    var ticketQtyInput by remember(evId) { mutableStateOf(init.ticketQty) }
    var ticketFeesInput by remember(evId) { mutableStateOf(init.ticketFees) }
    var ticketDueDate by remember(evId) { mutableStateOf(init.ticketDueDate) }
    var paymentMethod by remember(evId) { mutableStateOf(init.paymentMethod) }
    var creditCardId by remember(evId) { mutableStateOf(init.creditCardId) }
    var installmentsInput by remember(evId) { mutableStateOf(init.installments) }

    var recurrenceFrequency by remember(evId, activeRecurrenceId, activeRecurrenceUpdatedAt) { mutableStateOf(init.recFrequency) }
    var customIntervalDaysText by remember(evId, activeRecurrenceId, activeRecurrenceUpdatedAt) { mutableStateOf(init.customIntervalText) }
    var weekdaysMask by remember(evId, activeRecurrenceId, activeRecurrenceUpdatedAt) { mutableStateOf(init.weekdaysMask) }
    var recurrenceStartDate by remember(evId, activeRecurrenceId, activeRecurrenceUpdatedAt) { mutableStateOf(init.recStartDate) }
    var recurrenceStartCustomized by remember(evId, activeRecurrenceId, activeRecurrenceUpdatedAt) { mutableStateOf(init.hasActiveRecurrence) }
    var recurrenceEndMode by remember(evId, activeRecurrenceId, activeRecurrenceUpdatedAt) { mutableStateOf(init.recEndMode) }
    var recurrenceEndDate by remember(evId, activeRecurrenceId, activeRecurrenceUpdatedAt) { mutableStateOf(init.recEndDate) }
    var maxOccurrencesText by remember(evId, activeRecurrenceId, activeRecurrenceUpdatedAt) { mutableStateOf(init.maxOccurrencesText) }
    var showMoreDetails by remember(evId, activeRecurrenceId) { mutableStateOf(init.hasActiveRecurrence) }
    var showRecurrenceFreqDropdown by remember { mutableStateOf(false) }
    var showRecStartDatePicker by remember { mutableStateOf(false) }
    var showRecEndDatePicker by remember { mutableStateOf(false) }
    var pendingScopeSaveAction by remember { mutableStateOf<((RecurringEditScope) -> Unit)?>(null) }
    var pendingRuleChangeConfirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var pickTarget by remember { mutableStateOf<String?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showLifecycleDialog by remember { mutableStateOf(false) }
    var showTicketStatusDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showCardDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }
    var reminderMinutesBefore by remember(evId, reminderId) { mutableStateOf(init.reminderMinutes) }
    var reminderModified by remember(evId, reminderId) { mutableStateOf(false) }
    var linkedAppointmentsCount by remember(evId) { mutableStateOf(0) }

    var checklistInitialized by remember(evId) { mutableStateOf(false) }
    var initialChecklistSnapshot by remember(evId) { mutableStateOf<List<Triple<String?, String, Boolean>>>(emptyList()) }
    val draftChecklist = remember(evId) { mutableStateListOf<Triple<String?, String, Boolean>>() }
    var newChecklistItemText by remember(evId) { mutableStateOf("") }

    LaunchedEffect(evId, existingChecklistItems) {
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

    LaunchedEffect(evId, showDeleteConfirm) {
        if (ev != null && showDeleteConfirm) {
            linkedAppointmentsCount = countLinkedAppointments(ev.id)
        }
    }

    val recurrenceRuleChanged = recurrenceFrequency != init.recFrequency ||
        (recurrenceFrequency == TaskRecurrenceFrequency.CUSTOM_DAYS && customIntervalDaysText.trim() != init.customIntervalText) ||
        (recurrenceFrequency == TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS && weekdaysMask != init.weekdaysMask) ||
        (recurrenceFrequency != null && (
            recurrenceStartDate != init.recStartDate ||
                recurrenceEndMode != init.recEndMode ||
                (recurrenceEndMode == "DATE" && recurrenceEndDate != init.recEndDate) ||
                (recurrenceEndMode == "COUNT" && maxOccurrencesText.trim() != init.maxOccurrencesText)
            ))

    val initChecklistTitles = initialChecklistSnapshot.map { it.second.trim() }
    val currentChecklistTitles = draftChecklist.map { it.second.trim() } +
        listOfNotNull(newChecklistItemText.trim().takeIf { it.isNotEmpty() })
    val checklistStructureChanged = currentChecklistTitles != initChecklistTitles
    val checklistChanged = draftChecklist.toList() != initialChecklistSnapshot || newChecklistItemText.isNotBlank()

    val templateFieldsChanged = name != init.name ||
        description != init.description ||
        categoryId != init.categoryId ||
        isAllDay != init.isAllDay ||
        startDate != init.startDate ||
        endDate != init.endDate ||
        (!isAllDay && (startTime != init.startTime || endTime != init.endTime)) ||
        officialLink != init.officialLink ||
        ticketLink != init.ticketLink ||
        locationName != init.locationName ||
        address != init.address ||
        city != init.city ||
        state != init.state ||
        notes != init.notes ||
        eventStatus != init.eventStatus ||
        ticketStatus != init.ticketStatus ||
        ticketPriceInput != init.ticketPrice ||
        ticketQtyInput != init.ticketQty ||
        ticketFeesInput != init.ticketFees ||
        ticketDueDate != init.ticketDueDate ||
        paymentMethod != init.paymentMethod ||
        creditCardId != init.creditCardId ||
        installmentsInput != init.installments ||
        reminderModified ||
        checklistStructureChanged

    val hasUnsavedChanges = templateFieldsChanged || checklistChanged || recurrenceRuleChanged

    fun dispatchSaveWithScopeHandling(executeSave: (RecurringEditScope) -> Unit) {
        when {
            activeRecurrence == null -> executeSave(RecurringEditScope.THIS_OCCURRENCE_ONLY)
            recurrenceRuleChanged -> pendingRuleChangeConfirmAction = { executeSave(RecurringEditScope.ENTIRE_SERIES) }
            templateFieldsChanged -> pendingScopeSaveAction = executeSave
            else -> executeSave(RecurringEditScope.THIS_OCCURRENCE_ONLY)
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
        if (action == BackAction.CONFIRM_DISCARD_EDITOR) showDiscardConfirm = true else onDismiss()
    }

    val selectedCategory = categories.firstOrNull { it.id == categoryId }

    NexusFormSheet(
        title = if (ev == null) "Novo evento" else "Detalhes do evento",
        onDismiss = requestDismiss,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target ->
                if (target == SheetValue.Hidden && currentIsDirty) {
                    showDiscardConfirm = true
                    false
                } else {
                    true
                }
            }
        ),
        headerAction = if (ev != null) {
            {
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Excluir evento",
                        tint = palette.danger
                    )
                }
            }
        } else null,
        footer = {
            NexusPrimaryButton(
                text = "Salvar evento",
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                        return@NexusPrimaryButton
                    }
                    val startEpoch = if (isAllDay) DateTimeUtils.startOfDayEpoch(startDate) else DateTimeUtils.localDateTimeToEpoch(startDate, startTime)
                    val normalizedEndDate = if (endDate < startDate) startDate else endDate
                    val endEpoch = if (isAllDay) DateTimeUtils.localDateToEndOfDayEpoch(normalizedEndDate) else DateTimeUtils.localDateTimeToEpoch(normalizedEndDate, endTime)
                    val priceCents = DateTimeUtils.parseBrlToCents(ticketPriceInput) ?: 0L
                    val feesCents = DateTimeUtils.parseBrlToCents(ticketFeesInput) ?: 0L
                    val qty = ticketQtyInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val instCount = installmentsInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val dueEpoch = ticketDueDate?.let { DateTimeUtils.localDateTimeToEpoch(it, LocalTime.of(12, 0)) }
                    val purchaseEpoch = if (ticketStatus.isPaidOrBought) ev?.ticketPurchaseDate ?: DateTimeUtils.nowEpochMillis() else null
                    val recDraft = buildTaskRecurrenceDraft(
                        recurrenceFrequency = recurrenceFrequency,
                        customIntervalDaysText = customIntervalDaysText,
                        weekdaysMask = weekdaysMask,
                        recurrenceStartDate = recurrenceStartDate,
                        recurrenceEndMode = recurrenceEndMode,
                        recurrenceEndDate = recurrenceEndDate,
                        maxOccurrencesText = maxOccurrencesText
                    )
                    val finalChecklistDrafts = buildFinalChecklistDrafts(draftChecklist = draftChecklist, pendingItemText = newChecklistItemText)
                    dispatchSaveWithScopeHandling { editScope ->
                        onSave(
                            ev?.id, name, description, categoryId, startEpoch, endEpoch, isAllDay,
                            officialLink, ticketLink, locationName, address, city, state, notes,
                            eventStatus, ticketStatus, priceCents, qty, feesCents, purchaseEpoch,
                            dueEpoch, paymentMethod, creditCardId, instCount,
                            if (reminderModified) (reminderMinutesBefore ?: defaultReminderMinutes) else null,
                            recDraft, editScope, finalChecklistDrafts
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        NexusTextField(
            value = name,
            onValueChange = {
                name = it
                if (it.isNotBlank()) nameError = false
            },
            label = "Nome do evento *",
            errorText = if (nameError) "Informe o nome do evento." else null
        )

        NexusTextField(
            value = description,
            onValueChange = { description = it },
            label = "Descrição",
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NexusSelectField(
                label = "Categoria",
                value = selectedCategory?.name ?: "Sem categoria",
                leadingDotColor = selectedCategory?.let { parseHexColorOrDefault(it.colorHex, palette.highlight) },
                onClick = { showCategoryDialog = true },
                modifier = Modifier.weight(1f)
            )
            NexusSelectField(
                label = "Situação",
                value = eventStatus.label,
                onClick = { showLifecycleDialog = true },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Dia inteiro", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            NexusSwitch(checked = isAllDay, onCheckedChange = { isAllDay = it })
        }

        EventEditorScheduleCard(
            startDate = startDate,
            startTime = startTime,
            endDate = endDate,
            endTime = endTime,
            isAllDay = isAllDay,
            reminderMinutesBefore = reminderMinutesBefore,
            onPickStartDate = { pickTarget = "startDate" },
            onPickStartTime = { pickTarget = "startTime" },
            onPickEndDate = { pickTarget = "endDate" },
            onPickEndTime = { pickTarget = "endTime" },
            onSelectReminderMinutes = {
                reminderMinutesBefore = it
                reminderModified = true
            }
        )

        TaskRecurrenceSectionCard(
            showMoreDetails = showMoreDetails,
            onToggleMoreDetails = { showMoreDetails = !showMoreDetails },
            recurrenceFrequency = recurrenceFrequency,
            showRecurrenceFreqDropdown = showRecurrenceFreqDropdown,
            onToggleRecurrenceFreqDropdown = { showRecurrenceFreqDropdown = it },
            onSelectRecurrenceFrequency = { freq ->
                recurrenceFrequency = freq
                if (freq != null) {
                    if (!recurrenceStartCustomized) recurrenceStartDate = startDate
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
                if (modeKey == "DATE" && recurrenceEndDate == null) recurrenceEndDate = recurrenceStartDate.plusMonths(1)
                else if (modeKey == "COUNT" && maxOccurrencesText.isBlank()) maxOccurrencesText = "5"
            },
            recurrenceEndDate = recurrenceEndDate,
            onPickRecurrenceEndDate = { showRecEndDatePicker = true },
            maxOccurrencesText = maxOccurrencesText,
            onMaxOccurrencesChange = { maxOccurrencesText = it },
            infoNotice = "Ocorrências futuras aparecem na Agenda sem gerar cobranças financeiras até serem abertas e confirmadas."
        )

        ScheduleChecklistSectionCard(
            items = draftChecklist,
            newItemText = newChecklistItemText,
            onNewItemTextChange = { newChecklistItemText = it },
            notice = if (activeRecurrence != null) {
                "Marcações e edições neste checklist ficam isoladas apenas nesta ocorrência."
            } else null
        )

        EventEditorLocationCard(
            locationName = locationName,
            onLocationNameChange = { locationName = it },
            address = address,
            onAddressChange = { address = it },
            city = city,
            onCityChange = { city = it },
            state = state,
            onStateChange = { state = it },
            officialLink = officialLink,
            onOfficialLinkChange = { officialLink = it },
            ticketLink = ticketLink,
            onTicketLinkChange = { ticketLink = it },
            onError = onError
        )

        EventEditorTicketCard(
            ticketStatus = ticketStatus,
            onOpenTicketStatusDialog = { showTicketStatusDialog = true },
            ticketPriceInput = ticketPriceInput,
            onTicketPriceChange = { ticketPriceInput = it },
            ticketQtyInput = ticketQtyInput,
            onTicketQtyChange = { ticketQtyInput = it.filter { ch -> ch.isDigit() } },
            ticketFeesInput = ticketFeesInput,
            onTicketFeesChange = { ticketFeesInput = it },
            paymentMethod = paymentMethod,
            onOpenPaymentDialog = { showPaymentDialog = true },
            ticketDueDate = ticketDueDate,
            onPickTicketDueDate = { pickTarget = "ticketDueDate" },
            creditCards = creditCards,
            creditCardId = creditCardId,
            onOpenCardDialog = { showCardDialog = true },
            installmentsInput = installmentsInput,
            onInstallmentsChange = { installmentsInput = it.filter { c -> c.isDigit() } }
        )

        if (existingEvent != null) {
            EventEditorLinkedSections(
                existingEvent = existingEvent,
                onAddAdditionalExpense = onAddAdditionalExpense,
                onOpenTransaction = onOpenTransaction,
                onAddLinkedTask = onAddLinkedTask,
                onOpenTask = onOpenTask
            )
        }

        NexusTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Observações",
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )
    }

    EventEditorDialogs(
        existingEvent = existingEvent,
        categories = categories,
        selectedCategoryId = categoryId,
        onSelectCategoryId = { categoryId = it },
        showCategoryDialog = showCategoryDialog,
        onDismissCategoryDialog = { showCategoryDialog = false },
        eventStatus = eventStatus,
        onSelectEventStatus = { eventStatus = it },
        showLifecycleDialog = showLifecycleDialog,
        onDismissLifecycleDialog = { showLifecycleDialog = false },
        ticketStatus = ticketStatus,
        onSelectTicketStatus = { ticketStatus = it },
        showTicketStatusDialog = showTicketStatusDialog,
        onDismissTicketStatusDialog = { showTicketStatusDialog = false },
        paymentMethod = paymentMethod,
        onSelectPaymentMethod = { paymentMethod = it },
        showPaymentDialog = showPaymentDialog,
        onDismissPaymentDialog = { showPaymentDialog = false },
        creditCards = creditCards,
        creditCardId = creditCardId,
        onSelectCreditCardId = { creditCardId = it },
        showCardDialog = showCardDialog,
        onDismissCardDialog = { showCardDialog = false },
        pickTarget = pickTarget,
        onClearPickTarget = { pickTarget = null },
        startDate = startDate,
        onStartDateSelected = {
            startDate = it
            if (endDate < it) endDate = it
            if (!recurrenceStartCustomized) recurrenceStartDate = it
        },
        endDate = endDate,
        onEndDateSelected = { endDate = it },
        startTime = startTime,
        onStartTimeSelected = { startTime = it },
        endTime = endTime,
        onEndTimeSelected = { endTime = it },
        ticketDueDate = ticketDueDate,
        onTicketDueDateSelected = { ticketDueDate = it },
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
        hasActiveRecurrence = activeRecurrence != null,
        recurrenceFrequency = recurrenceFrequency,
        linkedAppointmentsCount = linkedAppointmentsCount,
        showDeleteConfirm = showDeleteConfirm,
        onDismissDeleteConfirm = { showDeleteConfirm = false },
        onConfirmDelete = { deleteScope ->
            showDeleteConfirm = false
            ev?.let { onDelete(it.id, deleteScope) }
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
