package com.nexus.app.domain.rules

import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity
import java.time.LocalDate

data class DateRange(
    val startInclusive: LocalDate,
    val endInclusive: LocalDate
) {
    init {
        require(!endInclusive.isBefore(startInclusive)) {
            "DateRange inválido: $endInclusive < $startInclusive"
        }
    }

    operator fun contains(date: LocalDate): Boolean =
        !date.isBefore(startInclusive) && !date.isAfter(endInclusive)

    fun dates(): List<LocalDate> {
        val result = mutableListOf<LocalDate>()
        var cursor = startInclusive
        while (!cursor.isAfter(endInclusive)) {
            result.add(cursor)
            cursor = cursor.plusDays(1)
        }
        return result
    }
}

enum class AgendaOccurrenceKind(val label: String) {
    TASK("Tarefas"),
    APPOINTMENT("Compromissos"),
    EVENT("Eventos"),
    FINANCE("Financeiro"),
    PROJECT("Projetos")
}

enum class AgendaSourceType {
    TASK,
    APPOINTMENT,
    EVENT,
    TRANSACTION,
    STATEMENT,
    PROJECT
}

data class AgendaOccurrence(
    val sourceType: AgendaSourceType,
    val sourceId: String,
    val occurrenceDateIso: String,
    val startAt: Long,
    val endAt: Long?,
    val isAllDay: Boolean,
    val spanStartDateIso: String,
    val spanEndDateIso: String,
    val title: String,
    val subtitle: String,
    val status: String,
    val kind: AgendaOccurrenceKind,
    val categoryId: String? = null,
    val colorHex: String? = null,
    val isOverdue: Boolean = false,
    val isDoneOrSettled: Boolean = false,
    val hasConflict: Boolean = false,
    val conflictTitles: List<String> = emptyList(),
    val amountCents: Long? = null,
    val isIncome: Boolean = false,
    val sortEpochMillis: Long = startAt,
    val searchableText: String = "",
    val recurrenceId: String? = null,
    val seriesOccurrenceDateIso: String? = null,
    val isVirtualRecurrence: Boolean = false,
    val checklistDoneCount: Int = 0,
    val checklistTotalCount: Int = 0
) {
    val occurrenceDate: LocalDate
        get() = LocalDate.parse(occurrenceDateIso)

    val stableKey: String
        get() = if (isVirtualRecurrence) {
            "vrec:$sourceType:$sourceId:${seriesOccurrenceDateIso ?: occurrenceDateIso}:$occurrenceDateIso"
        } else {
            "$sourceType:$sourceId:$occurrenceDateIso"
        }
}

data class AgendaSources(
    val appointments: List<AppointmentEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val events: List<EventEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val statements: List<CreditCardStatementEntity> = emptyList(),
    val creditCards: List<CreditCardEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val taskRecurrences: List<TaskRecurrenceEntity> = emptyList(),
    val recurrenceExceptions: List<RecurrenceExceptionEntity> = emptyList(),
    val checklistCountsByAppointmentId: Map<String, Pair<Int, Int>> = emptyMap(),
    val checklistCountsByEventId: Map<String, Pair<Int, Int>> = emptyMap()
)

data class AgendaFilters(
    val kindFilter: AgendaOccurrenceKind? = null,
    val categoryId: String? = null,
    val searchQuery: String = "",
    val showPaid: Boolean = false
)
