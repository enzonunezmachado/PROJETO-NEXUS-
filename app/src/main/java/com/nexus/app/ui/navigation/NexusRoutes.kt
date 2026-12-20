package com.nexus.app.ui.navigation

import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.BackSubRouteKind

enum class MainTab(val label: String) {
    HOME("Início"),
    AGENDA("Agenda"),
    TASKS("Tarefas"),
    FINANCE("Finanças"),
    EVENTS("Eventos")
}

internal val BOTTOM_NAV_TAB_ORDER = listOf(
    MainTab.TASKS,
    MainTab.AGENDA,
    MainTab.HOME,
    MainTab.FINANCE,
    MainTab.EVENTS
)

sealed interface SubRoute {
    data object None : SubRoute
    data object MoreMenu : SubRoute
    data object WidgetsHub : SubRoute
    data object GlobalSearch : SubRoute
    data object Settings : SubRoute
    data object Backup : SubRoute
    data object InboxBridge : SubRoute
    data object Diagnostics : SubRoute
    data class RoutineAssistant(val initialTabIndex: Int = 0) : SubRoute
    data class Planning(val initialGoalId: String? = null) : SubRoute
    data class MarketAssetDetail(val assetCode: String) : SubRoute
    data object MarketTickerConfig : SubRoute
    data object DashboardCustomization : SubRoute
    data object QuoteLibrary : SubRoute
    data object CrmLeads : SubRoute
}

internal fun SubRoute.toBackSubRouteKind(): BackSubRouteKind = when (this) {
    SubRoute.None -> BackSubRouteKind.NONE
    SubRoute.MoreMenu,
    SubRoute.GlobalSearch,
    SubRoute.DashboardCustomization,
    SubRoute.MarketTickerConfig,
    is SubRoute.MarketAssetDetail,
    is SubRoute.RoutineAssistant -> BackSubRouteKind.TOP_LEVEL_SUBROUTE
    is SubRoute.Planning,
    SubRoute.QuoteLibrary,
    SubRoute.WidgetsHub,
    SubRoute.Settings,
    SubRoute.Backup,
    SubRoute.InboxBridge,
    SubRoute.CrmLeads,
    SubRoute.Diagnostics -> BackSubRouteKind.MORE_CHILD_SUBROUTE
}

sealed interface ActiveDetail {
    data object None : ActiveDetail
    data class TaskDetail(val taskId: String) : ActiveDetail
    data class EventDetail(val eventId: String) : ActiveDetail
    data class TransactionDetail(val transactionId: String) : ActiveDetail
}

sealed interface ActiveEditor {
    data object None : ActiveEditor
    data object QuickAddChooser : ActiveEditor
    data class TaskEditor(val taskId: String?, val initialEventId: String? = null) : ActiveEditor
    data class AppointmentEditor(val appointmentId: String?) : ActiveEditor
    data class ProjectEditor(val projectId: String?) : ActiveEditor
    data class EventEditor(val eventId: String?) : ActiveEditor
    data class TransactionEditor(
        val transactionId: String?,
        val initialType: TransactionType = TransactionType.EXPENSE,
        val initialEventId: String? = null,
        val initialTaskId: String? = null,
        val initialDescription: String? = null,
        val initialCategoryId: String? = null,
        val requireExplicitPaymentMethod: Boolean = false
    ) : ActiveEditor
    data class CreditCardEditor(val card: CreditCardEntity?) : ActiveEditor
    data object InstallmentEditor : ActiveEditor
    data object RecurringEditor : ActiveEditor
    data class LoanEditor(val loan: LoanEntity?) : ActiveEditor
    data class LoanPayment(val loan: LoanEntity) : ActiveEditor
    data object DeclaredBalance : ActiveEditor
    data class BudgetEditor(
        val categoryId: String? = null,
        val limitCents: Long? = null
    ) : ActiveEditor
    data class FinancialGoalEditor(val goal: FinancialGoalEntity?) : ActiveEditor
    data class PersonalGoalEditor(val goalId: String?) : ActiveEditor
}
