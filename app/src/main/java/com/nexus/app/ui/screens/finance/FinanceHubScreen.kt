package com.nexus.app.ui.screens.finance

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.domain.model.AssetCategory
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.InstallmentPurchaseWithItems
import com.nexus.app.domain.model.MarketAlertCondition
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketPriceAlert
import com.nexus.app.domain.model.MarketQuoteCalculations
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.MonthlyFinanceDashboardData
import com.nexus.app.ui.FinanceFilterState
import com.nexus.app.ui.FinanceTabMode
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusPageHeader
import com.nexus.app.ui.components.nexusTactileClickable
import com.nexus.app.ui.screens.FinanceScreen
import com.nexus.app.ui.screens.MarketScreen
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.YearMonth

enum class FinanceHubSegment(val label: String) {
    PERSONAL("Pessoal"),
    MARKET("Mercado")
}

@Composable
fun FinanceHubScreen(
    selectedSegment: FinanceHubSegment,
    onSegmentChange: (FinanceHubSegment) -> Unit,
    dashboardData: MonthlyFinanceDashboardData,
    usdBrlQuoteState: MarketQuoteUiState,
    marketQuoteStates: Map<String, MarketQuoteUiState>,
    marketFavoriteCodes: List<String>,
    marketAlerts: List<MarketPriceAlert>,
    onRefreshUsdBrl: () -> Unit,
    onRefreshMarketAsset: (String) -> Unit,
    onRefreshAllMarketQuotes: () -> Unit,
    onAutoRefreshMarketQuotes: () -> Unit,
    onToggleMarketFavorite: (String) -> Unit,
    onCreateMarketAlert: (String, MarketAlertCondition, Double, Boolean) -> Unit,
    onUpdateMarketAlert: (String, String, MarketAlertCondition, Double, Boolean) -> Unit,
    onToggleMarketAlertActive: (String, String, Boolean) -> Unit,
    onDeleteMarketAlert: (String) -> Unit,
    onOpenMarketAsset: (String) -> Unit,
    allTransactions: List<TransactionWithDetails>,
    transactions: List<TransactionWithDetails>,
    categories: List<CategoryEntity>,
    filter: FinanceFilterState,
    cardsWithStatements: List<CardWithStatements>,
    installmentPurchases: List<InstallmentPurchaseWithItems>,
    recurringRules: List<RecurringRuleEntity>,
    financialGoals: List<FinancialGoalEntity>,
    loans: List<LoanEntity>,
    auditHistory: List<AuditHistoryEntity>,
    onTabChange: (FinanceTabMode) -> Unit,
    onMonthChange: (YearMonth) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onStatusFilterChange: (FinancialStatus?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onPaymentMethodFilterChange: (PaymentMethod?) -> Unit,
    onClearFilters: () -> Unit,
    onEditDeclaredBalance: () -> Unit,
    onCreateTransaction: (TransactionType) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onToggleSettleTransaction: (String) -> Unit,
    onCreateCard: () -> Unit,
    onEditCard: (CreditCardEntity) -> Unit,
    onCloseStatement: (String) -> Unit,
    onPayStatement: (String) -> Unit,
    onCreateInstallment: () -> Unit,
    onSettleRemainingInstallments: (String) -> Unit,
    onDeleteInstallmentPurchase: (String) -> Unit,
    onCreateRecurring: () -> Unit,
    onToggleRecurringActive: (RecurringRuleEntity) -> Unit,
    onDeleteRecurringRule: (String) -> Unit,
    onCreateBudget: () -> Unit,
    onDeleteBudget: (String) -> Unit,
    onCreateGoal: () -> Unit,
    onEditGoal: (FinancialGoalEntity) -> Unit,
    onUpdateGoalAmount: (FinancialGoalEntity, Long) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onCreateLoan: () -> Unit,
    onEditLoan: (LoanEntity) -> Unit,
    onPayLoanInstallment: (LoanEntity) -> Unit,
    onDeleteLoan: (String) -> Unit,
    onGenerateCsv: suspend () -> Result<String>,
    onCsvExported: () -> Unit,
    onLogError: (String, Throwable) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current

    Column(modifier = modifier.fillMaxSize()) {
        NexusPageHeader(
            title = "Finanças",
            actions = {
                if (selectedSegment == FinanceHubSegment.PERSONAL) {
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = { onCreateTransaction(TransactionType.EXPENSE) }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Lançar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                } else {
                    val isMarketRefreshing = marketQuoteStates.values.any { it.isRefreshing }
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = if (isMarketRefreshing) null else onRefreshAllMarketQuotes
                    ) {
                        if (isMarketRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = palette.textPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Atualizando",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Atualizar mercado",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Atualizar",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        )

        // Segmented Glass Toggle: [ Pessoal | Mercado ] sem nunca misturar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(CircleShape)
                .background(
                    if (palette.isDark) Color(0xFF141416).copy(alpha = 0.86f)
                    else palette.surfaceElevated.copy(alpha = 0.85f),
                    CircleShape
                )
                .border(
                    BorderStroke(
                        1.dp,
                        if (palette.isDark) Color.White.copy(alpha = 0.16f) else palette.border
                    ),
                    CircleShape
                )
                .padding(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FinanceHubSegment.entries.forEach { segment ->
                    val isSelected = segment == selectedSegment
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(CircleShape)
                            .nexusTactileClickable(pressedScale = 0.96f) {
                                onSegmentChange(segment)
                            }
                            .background(
                                color = if (isSelected) palette.highlight else Color.Transparent,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = segment.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) palette.background else palette.textSecondary
                        )
                    }
                }
            }
        }

        if (selectedSegment == FinanceHubSegment.PERSONAL) {
            Spacer(modifier = Modifier.height(8.dp))
            PersonalMarketContextStrip(
                usdBrlQuoteState = usdBrlQuoteState,
                ibovQuoteState = marketQuoteStates[MarketAssetCatalog.IBOV_CODE],
                onClick = { onSegmentChange(FinanceHubSegment.MARKET) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        AnimatedContent(
            targetState = selectedSegment,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
            },
            label = "FinanceHubSegmentTransition",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { segment ->
            when (segment) {
                FinanceHubSegment.PERSONAL -> FinanceScreen(
                    dashboardData = dashboardData,
                    usdBrlQuoteState = usdBrlQuoteState,
                    marketQuoteStates = marketQuoteStates,
                    onRefreshUsdBrl = onRefreshUsdBrl,
                    onRefreshMarketAsset = onRefreshMarketAsset,
                    onRefreshAllMarketQuotes = onRefreshAllMarketQuotes,
                    onAutoRefreshMarketQuotes = onAutoRefreshMarketQuotes,
                    onOpenMarket = { onSegmentChange(FinanceHubSegment.MARKET) },
                    onOpenMarketAsset = onOpenMarketAsset,
                    allTransactions = allTransactions,
                    transactions = transactions,
                    categories = categories,
                    filter = filter,
                    cardsWithStatements = cardsWithStatements,
                    installmentPurchases = installmentPurchases,
                    recurringRules = recurringRules,
                    financialGoals = financialGoals,
                    loans = loans,
                    auditHistory = auditHistory,
                    onTabChange = onTabChange,
                    onMonthChange = onMonthChange,
                    onTypeFilterChange = onTypeFilterChange,
                    onStatusFilterChange = onStatusFilterChange,
                    onCategoryFilterChange = onCategoryFilterChange,
                    onPaymentMethodFilterChange = onPaymentMethodFilterChange,
                    onClearFilters = onClearFilters,
                    onEditDeclaredBalance = onEditDeclaredBalance,
                    onCreateTransaction = onCreateTransaction,
                    onOpenTransaction = onOpenTransaction,
                    onToggleSettleTransaction = onToggleSettleTransaction,
                    onCreateCard = onCreateCard,
                    onEditCard = onEditCard,
                    onCloseStatement = onCloseStatement,
                    onPayStatement = onPayStatement,
                    onCreateInstallment = onCreateInstallment,
                    onSettleRemainingInstallments = onSettleRemainingInstallments,
                    onDeleteInstallmentPurchase = onDeleteInstallmentPurchase,
                    onCreateRecurring = onCreateRecurring,
                    onToggleRecurringActive = onToggleRecurringActive,
                    onDeleteRecurringRule = onDeleteRecurringRule,
                    onCreateBudget = onCreateBudget,
                    onDeleteBudget = onDeleteBudget,
                    onCreateGoal = onCreateGoal,
                    onEditGoal = onEditGoal,
                    onUpdateGoalAmount = onUpdateGoalAmount,
                    onDeleteGoal = onDeleteGoal,
                    onCreateLoan = onCreateLoan,
                    onEditLoan = onEditLoan,
                    onPayLoanInstallment = onPayLoanInstallment,
                    onDeleteLoan = onDeleteLoan,
                    onGenerateCsv = onGenerateCsv,
                    onCsvExported = onCsvExported,
                    onLogError = onLogError,
                    showHeader = false,
                    modifier = Modifier.fillMaxSize()
                )

                FinanceHubSegment.MARKET -> MarketScreen(
                    quoteStates = marketQuoteStates,
                    favoriteCodes = marketFavoriteCodes,
                    alerts = marketAlerts,
                    onRefreshAsset = onRefreshMarketAsset,
                    onRefreshAll = onRefreshAllMarketQuotes,
                    onAutoRefreshIfStale = onAutoRefreshMarketQuotes,
                    onToggleFavorite = onToggleMarketFavorite,
                    onCreateAlert = onCreateMarketAlert,
                    onUpdateAlert = onUpdateMarketAlert,
                    onToggleAlertActive = onToggleMarketAlertActive,
                    onDeleteAlert = onDeleteMarketAlert,
                    onOpenAssetDetail = onOpenMarketAsset,
                    onBack = { onSegmentChange(FinanceHubSegment.PERSONAL) },
                    showTopBar = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun PersonalMarketContextStrip(
    usdBrlQuoteState: MarketQuoteUiState,
    ibovQuoteState: MarketQuoteUiState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val usdSnapshot = usdBrlQuoteState.quote
    val usdText = usdSnapshot?.let { MarketQuoteCalculations.formatBrlRate(it.price) } ?: "R$ --"
    val usdDelta = usdSnapshot?.changePercent
    val ibovPrice = ibovQuoteState?.quote?.let {
        MarketQuoteCalculations.formatPrice(it.price, AssetCategory.INDEX)
    }

    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .nexusTactileClickable(onClick = onClick)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        if (palette.isDark) Color.White.copy(alpha = 0.06f) else palette.surface,
                        if (palette.isDark) Color.White.copy(alpha = 0.025f) else palette.surfaceElevated
                    )
                ),
                shape
            )
            .border(
                BorderStroke(
                    1.dp,
                    if (palette.isDark) Color.White.copy(alpha = 0.10f) else palette.border
                ),
                shape
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Pulso de Mercado",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "USD $usdText",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
            if (usdDelta != null && usdDelta.isFinite()) {
                Text(
                    text = MarketQuoteCalculations.formatSignedPercent(usdDelta),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (usdDelta >= 0.0) palette.positive else palette.danger
                )
            }
            if (!ibovPrice.isNullOrBlank()) {
                Text(
                    text = "· IBOV $ibovPrice",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }
            Text(
                text = "→",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
        }
    }
}
