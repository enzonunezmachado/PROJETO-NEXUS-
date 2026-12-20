package com.nexus.app.ui.screens

import androidx.compose.runtime.Composable
import com.nexus.app.data.ai.NexusAiService
import com.nexus.app.data.ai.SmartInputPlan
import com.nexus.app.data.ai.appfunctions.NexusAiLaunchRequest
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.ui.screens.ai.NexusAiSheet

@Composable
fun GeminiSmartInputSheet(
    aiService: NexusAiService,
    categories: List<CategoryEntity> = emptyList(),
    creditCards: List<CreditCardEntity> = emptyList(),
    existingTransactions: List<TransactionEntity> = emptyList(),
    launchRequest: NexusAiLaunchRequest? = null,
    onDismiss: () -> Unit,
    onCreateTaskManual: () -> Unit,
    onCreateAppointmentManual: () -> Unit,
    onCreateEventManual: () -> Unit,
    onConfirmPlan: (SmartInputPlan) -> Unit,
    onNotifyPlannedFeature: (String) -> Unit
) {
    NexusAiSheet(
        aiService = aiService,
        categories = categories,
        creditCards = creditCards,
        existingTransactions = existingTransactions,
        launchRequest = launchRequest,
        onDismiss = onDismiss,
        onCreateTaskManual = onCreateTaskManual,
        onCreateAppointmentManual = onCreateAppointmentManual,
        onCreateEventManual = onCreateEventManual,
        onConfirmPlan = onConfirmPlan,
        onNotify = onNotifyPlannedFeature
    )
}
