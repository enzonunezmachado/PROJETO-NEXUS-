package com.nexus.app.ui.navigation

import android.content.Intent
import android.net.Uri
import android.os.Build
import com.nexus.app.data.ai.appfunctions.NexusAiDeepLink
import com.nexus.app.data.ai.appfunctions.NexusAiLaunchRequest
import com.nexus.app.data.ai.appfunctions.NexusShareTargetParser
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.notifications.NexusNotificationScheduler
import com.nexus.app.ui.screens.finance.FinanceHubSegment
import com.nexus.app.widgets.NexusWidgetNavigation
import java.time.LocalDate

@Suppress("DEPRECATION")
private fun Intent.extractSharedStreamUri(): Uri? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
    }

internal fun handleIncomingNexusIntent(
    intent: Intent,
    navigateToSubRoute: (SubRoute) -> Unit,
    onSetTab: (MainTab) -> Unit,
    onSetFinanceSegment: (FinanceHubSegment) -> Unit,
    onClearEditor: () -> Unit,
    onSetAgendaDate: (LocalDate) -> Unit,
    onOpenTaskEditor: (String) -> Unit,
    onOpenAppointmentEditor: (String) -> Unit,
    onOpenEventEditor: (String) -> Unit,
    onOpenTransactionEditor: (String) -> Unit,
    onOpenTransactionDetail: (String) -> Unit,
    onOpenFinanceCards: () -> Unit,
    onOpenAiSheet: (NexusAiLaunchRequest) -> Unit = {},
    onIntentConsumed: () -> Unit
) {
    val shareRequest = NexusShareTargetParser.parse(
        action = intent.action,
        mimeType = intent.type,
        sharedText = intent.getStringExtra(Intent.EXTRA_TEXT),
        sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT),
        sharedImageUri = intent.extractSharedStreamUri()?.toString()
    )
    if (shareRequest != null) {
        navigateToSubRoute(SubRoute.None)
        onClearEditor()
        onOpenAiSheet(shareRequest)
        onIntentConsumed()
        return
    }

    val aiDeepLink = NexusAiDeepLink.parse(intent.data)
    if (aiDeepLink != null) {
        navigateToSubRoute(SubRoute.None)
        onClearEditor()
        onOpenAiSheet(aiDeepLink)
        onIntentConsumed()
        return
    }

    val openRoutine = intent.getBooleanExtra(NexusNotificationScheduler.EXTRA_OPEN_ROUTINE, false)
    val openInbox = intent.getBooleanExtra(NexusNotificationScheduler.EXTRA_OPEN_INBOX, false)
    val marketAssetCode = intent.getStringExtra(NexusNotificationScheduler.EXTRA_MARKET_ASSET_CODE)
    val sourceTypeRaw = intent.getStringExtra(NexusNotificationScheduler.EXTRA_SOURCE_TYPE)
    val sourceId = intent.getStringExtra(NexusNotificationScheduler.EXTRA_SOURCE_ID)
    val sourceType = sourceTypeRaw?.let { runCatching { ReminderSourceType.valueOf(it) }.getOrNull() }

    val widgetUri = intent.data
    val isWidgetDeepLink = widgetUri?.scheme == NexusWidgetNavigation.SCHEME &&
        widgetUri.host == NexusWidgetNavigation.HOST
    val widgetTargetFromUri = widgetUri?.takeIf { isWidgetDeepLink }?.pathSegments?.firstOrNull()
    val widgetRecordFromUri = widgetUri?.takeIf { isWidgetDeepLink }?.pathSegments?.getOrNull(1)
    val widgetDateFromUri = widgetUri?.takeIf { isWidgetDeepLink }?.getQueryParameter("date")

    val widgetTarget = intent.getStringExtra(NexusWidgetNavigation.EXTRA_WIDGET_TARGET) ?: widgetTargetFromUri
    val widgetRecordId = intent.getStringExtra(NexusWidgetNavigation.EXTRA_WIDGET_RECORD_ID) ?: widgetRecordFromUri
    val widgetDateIso = intent.getStringExtra(NexusWidgetNavigation.EXTRA_WIDGET_DATE_ISO) ?: widgetDateFromUri

    if (!marketAssetCode.isNullOrBlank()) {
        navigateToSubRoute(SubRoute.None)
        navigateToSubRoute(SubRoute.MarketAssetDetail(marketAssetCode))
        onIntentConsumed()
    } else if (openInbox) {
        navigateToSubRoute(SubRoute.None)
        navigateToSubRoute(SubRoute.MoreMenu)
        navigateToSubRoute(SubRoute.InboxBridge)
        onIntentConsumed()
    } else if (openRoutine || sourceType == ReminderSourceType.ROUTINE_MORNING || sourceType == ReminderSourceType.ROUTINE_NIGHT) {
        val tabIdx = if (sourceType == ReminderSourceType.ROUTINE_NIGHT) 1 else 0
        navigateToSubRoute(SubRoute.None)
        navigateToSubRoute(SubRoute.RoutineAssistant(tabIdx))
        onIntentConsumed()
    } else if (sourceType != null && !sourceId.isNullOrBlank()) {
        navigateToSubRoute(SubRoute.None)
        when (sourceType) {
            ReminderSourceType.TASK -> {
                onSetTab(MainTab.TASKS)
                onOpenTaskEditor(sourceId)
            }
            ReminderSourceType.APPOINTMENT -> {
                onSetTab(MainTab.AGENDA)
                onOpenAppointmentEditor(sourceId)
            }
            ReminderSourceType.EVENT -> {
                onSetTab(MainTab.EVENTS)
                onOpenEventEditor(sourceId)
            }
            ReminderSourceType.TRANSACTION -> {
                onSetTab(MainTab.FINANCE)
                onOpenTransactionEditor(sourceId)
            }
            ReminderSourceType.STATEMENT -> onOpenFinanceCards()
            ReminderSourceType.ROUTINE_MORNING -> navigateToSubRoute(SubRoute.RoutineAssistant(0))
            ReminderSourceType.ROUTINE_NIGHT -> navigateToSubRoute(SubRoute.RoutineAssistant(1))
        }
        onIntentConsumed()
    } else if (!widgetTarget.isNullOrBlank()) {
        navigateToSubRoute(SubRoute.None)
        when (widgetTarget) {
            NexusWidgetNavigation.TARGET_HOME -> {
                onSetTab(MainTab.HOME)
                onClearEditor()
            }
            NexusWidgetNavigation.TARGET_AGENDA -> {
                widgetDateIso?.let { iso ->
                    runCatching { LocalDate.parse(iso) }.getOrNull()?.let(onSetAgendaDate)
                }
                onSetTab(MainTab.AGENDA)
                onClearEditor()
            }
            NexusWidgetNavigation.TARGET_TASKS -> {
                onSetTab(MainTab.TASKS)
                onClearEditor()
            }
            NexusWidgetNavigation.TARGET_FINANCE,
            NexusWidgetNavigation.TARGET_FINANCE_CARDS -> {
                onSetFinanceSegment(FinanceHubSegment.PERSONAL)
                onSetTab(MainTab.FINANCE)
                onClearEditor()
            }
            NexusWidgetNavigation.TARGET_EVENTS -> {
                onSetTab(MainTab.EVENTS)
                onClearEditor()
            }
            NexusWidgetNavigation.TARGET_APPOINTMENT -> {
                onSetTab(MainTab.AGENDA)
                if (!widgetRecordId.isNullOrBlank()) {
                    onOpenAppointmentEditor(widgetRecordId)
                }
            }
            NexusWidgetNavigation.TARGET_TASK -> {
                onSetTab(MainTab.TASKS)
                if (!widgetRecordId.isNullOrBlank()) {
                    onOpenTaskEditor(widgetRecordId)
                }
            }
            NexusWidgetNavigation.TARGET_TRANSACTION -> {
                onSetTab(MainTab.FINANCE)
                onSetFinanceSegment(FinanceHubSegment.PERSONAL)
                if (!widgetRecordId.isNullOrBlank()) {
                    onOpenTransactionDetail(widgetRecordId)
                }
            }
            NexusWidgetNavigation.TARGET_EVENT -> {
                onSetTab(MainTab.EVENTS)
                if (!widgetRecordId.isNullOrBlank()) {
                    onOpenEventEditor(widgetRecordId)
                }
            }
        }
        onIntentConsumed()
    }
}
