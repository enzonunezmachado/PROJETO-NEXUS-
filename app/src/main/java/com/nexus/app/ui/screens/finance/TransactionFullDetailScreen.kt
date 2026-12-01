package com.nexus.app.ui.screens.finance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusHalftoneSphere
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
fun TransactionFullDetailScreen(
    item: TransactionWithDetails,
    onBack: () -> Unit,
    onToggleSettle: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val tx = item.transaction
    val isIncome = tx.type == TransactionType.INCOME
    val isSettled = tx.status == FinancialStatus.SETTLED
    val refEpoch = tx.dueAt ?: tx.occurredAt
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val amountPrefix = if (isIncome) "+" else "-"
    val amountColor = when {
        tx.status == FinancialStatus.CANCELLED -> palette.textSecondary
        isIncome -> palette.positive
        else -> palette.textPrimary
    }
    val statusColor = when (tx.status) {
        FinancialStatus.SETTLED -> palette.positive
        FinancialStatus.OVERDUE -> palette.danger
        FinancialStatus.PENDING -> palette.warning
        else -> palette.textSecondary
    }
    val kicker = buildList {
        add(tx.type.label.uppercase())
        item.category?.let { add(it.name.uppercase()) }
        tx.eventCostType?.let { add(it.label.uppercase()) }
    }.joinToString(" · ")

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.background,
        contentColor = palette.textPrimary
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 112.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    NexusHalftoneSphere(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 42.dp, y = (-14).dp)
                            .size(210.dp),
                        spacingDp = 10.5.dp,
                        maxDotRadiusDp = 3.6.dp,
                        minDotRadiusDp = 0.6.dp,
                        animateBreathing = true
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexusGlassPill(
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                            onClick = onBack
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Voltar",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Finanças",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                                onClick = { onEdit(tx.id) }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Editar lançamento",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Editar",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                            }

                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                onClick = { showDeleteConfirm = true }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Excluir lançamento",
                                    tint = palette.danger,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = kicker,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = "$amountPrefix${DateTimeUtils.formatBrl(tx.amountCents)}",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = amountColor
                        )

                        Text(
                            text = tx.description,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TransactionGlassMetricTile(
                            label = "SITUAÇÃO",
                            value = tx.status.label,
                            valueColor = statusColor,
                            modifier = Modifier.weight(1f)
                        )
                        TransactionGlassMetricTile(
                            label = "PAGAMENTO",
                            value = tx.paymentMethod.label,
                            valueColor = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TransactionGlassMetricTile(
                            label = if (tx.dueAt != null) "VENCIMENTO" else "DATA",
                            value = DateTimeUtils.formatDate(refEpoch),
                            valueColor = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val installmentsTotalCount = tx.installmentsTotal ?: 0
                    val hasLinks = item.creditCard != null ||
                        item.project != null ||
                        item.event != null ||
                        item.task != null ||
                        tx.settledAt != null ||
                        installmentsTotalCount > 1

                    if (hasLinks) {
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            elevated = true,
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Text(
                                text = "DETALHES & VÍNCULOS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                item.creditCard?.let { card ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Outlined.CreditCard, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = buildString {
                                                append("Cartão: ${card.name}")
                                                if (installmentsTotalCount > 1) {
                                                    append(" (${tx.installmentNumber ?: 1}/$installmentsTotalCount)")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                                item.project?.let { proj ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                        Text("Projeto: ${proj.name}", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    }
                                }
                                item.event?.let { ev ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Outlined.Event, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                        Text("Evento: ${ev.name}", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    }
                                }
                                item.task?.let { linkedTask ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                        Text("Tarefa: ${linkedTask.title}", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    }
                                }
                                tx.settledAt?.let { settled ->
                                    Text(
                                        text = "Liquidado em ${DateTimeUtils.formatDate(settled)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = palette.positive
                                    )
                                }
                            }
                        }
                    }

                    if (tx.notes.isNotBlank()) {
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Text(
                                text = "OBSERVAÇÕES",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = tx.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }

            if (tx.status != FinancialStatus.CANCELLED) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.35f to palette.background.copy(alpha = 0.88f),
                                1.0f to palette.background
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = { onToggleSettle(tx.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSettled) palette.surfaceElevated else palette.highlight,
                            contentColor = if (isSettled) palette.textPrimary else palette.background
                        ),
                        border = if (isSettled) BorderStroke(1.dp, palette.border) else null
                    ) {
                        Icon(
                            imageVector = if (isSettled) Icons.Outlined.Replay else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isSettled -> "Reabrir como pendente"
                                isIncome -> "Marcar como recebido"
                                else -> "Marcar como pago"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = "Excluir lançamento?",
            message = "Remover \"${tx.description}\" (${DateTimeUtils.formatBrl(tx.amountCents)})?",
            confirmLabel = "Excluir",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(tx.id)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun TransactionGlassMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    NexusGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textSecondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
