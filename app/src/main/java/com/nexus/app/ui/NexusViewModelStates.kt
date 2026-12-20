package com.nexus.app.ui

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.backup.BackupImportMode
import com.nexus.app.data.backup.BackupPreview
import com.nexus.app.data.backup.MergeSummary
import com.nexus.app.data.backup.RestoreSummary
import com.nexus.app.domain.model.FactoryResetSummary
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.GoalStatusFilter
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import java.time.LocalDate
import java.time.YearMonth

enum class AgendaViewMode(val label: String) {
    DAY("Dia"),
    WEEK("Semana"),
    MONTH("Mês"),
    LIST("Próximos")
}

enum class TasksTabMode(val label: String) {
    TODAY("Hoje"),
    UPCOMING("Próximas"),
    OVERDUE("Atrasadas"),
    ALL("Todas"),
    COMPLETED("Concluídas"),
    KANBAN("Kanban"),
    PROJECTS("Projetos")
}

enum class FinanceTabMode(val label: String) {
    OVERVIEW("Resumo"),
    TRANSACTIONS("Lançamentos"),
    CONTROL("Controle")
}

data class TasksFilterState(
    val tabMode: TasksTabMode = TasksTabMode.TODAY,
    val statusFilter: TaskStatus? = null,
    val priorityFilter: TaskPriority? = null,
    val projectFilterId: String? = null,
    val kanbanIncludeHistory: Boolean = false,
    val searchQuery: String = ""
)

data class AgendaFilterState(
    val viewMode: AgendaViewMode = AgendaViewMode.MONTH,
    val selectedDate: LocalDate = DateTimeUtils.todayLocalDate(),
    val kindFilter: AgendaOccurrenceKind? = null,
    val categoryFilterId: String? = null,
    val searchQuery: String = "",
    val showPaid: Boolean = false
)

data class FinanceFilterState(
    val tabMode: FinanceTabMode = FinanceTabMode.OVERVIEW,
    val selectedMonth: YearMonth = YearMonth.from(DateTimeUtils.todayLocalDate()),
    val typeFilter: TransactionType? = null,
    val statusFilter: FinancialStatus? = null,
    val selectedCategoryFilterId: String? = null,
    val paymentMethodFilter: PaymentMethod? = null,
    val searchQuery: String = ""
)

data class GoalsFilterState(
    val statusFilter: GoalStatusFilter = GoalStatusFilter.ACTIVE,
    val categoryFilterId: String? = null,
    val searchQuery: String = ""
)

data class BackupUiState(
    val isBusy: Boolean = false,
    val selectedMode: BackupImportMode = BackupImportMode.INCREMENTAL_MERGE,
    val pendingPreview: BackupPreview? = null,
    val pendingMergePlan: MergeSummary? = null,
    val isPreparingPreview: Boolean = false,
    val mergeCompatibilityError: String? = null,
    val validationError: String? = null,
    val lastRestoreSummary: RestoreSummary? = null,
    val lastMergeSummary: MergeSummary? = null
)

data class FactoryResetUiState(
    val isResetting: Boolean = false,
    val lastSummary: FactoryResetSummary? = null,
    val lastError: String? = null
)
