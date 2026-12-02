package com.nexus.app.ui.screens.events

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate

@Composable
internal fun EventEditorLocationCard(
    locationName: String,
    onLocationNameChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    city: String,
    onCityChange: (String) -> Unit,
    state: String,
    onStateChange: (String) -> Unit,
    officialLink: String,
    onOfficialLinkChange: (String) -> Unit,
    ticketLink: String,
    onTicketLinkChange: (String) -> Unit,
    onError: (String, Throwable) -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val fullAddressText = listOf(locationName, address, city, state)
        .filter { it.isNotBlank() }
        .joinToString(", ")

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = palette.textSecondary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Localização e Links", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        }
        Spacer(modifier = Modifier.height(10.dp))
        NexusTextField(
            value = locationName,
            onValueChange = onLocationNameChange,
            label = "Nome do local"
        )
        Spacer(modifier = Modifier.height(8.dp))
        NexusTextField(
            value = address,
            onValueChange = onAddressChange,
            label = "Endereço"
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusTextField(
                value = city,
                onValueChange = onCityChange,
                label = "Cidade",
                modifier = Modifier.weight(2f)
            )
            NexusTextField(
                value = state,
                onValueChange = onStateChange,
                label = "UF",
                modifier = Modifier.weight(1f)
            )
        }
        if (fullAddressText.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                    onClick = {
                        runCatching {
                            val uri = Uri.parse("geo:0,0?q=${Uri.encode(fullAddressText)}")
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }.onFailure { onError("Abrir Maps", it) }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Google Maps", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                    onClick = {
                        runCatching {
                            val uri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(fullAddressText)}")
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }.onFailure { onError("Abrir Rota", it) }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Directions,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rota", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        NexusTextField(
            value = officialLink,
            onValueChange = onOfficialLinkChange,
            label = "Link oficial"
        )
        Spacer(modifier = Modifier.height(8.dp))
        NexusTextField(
            value = ticketLink,
            onValueChange = onTicketLinkChange,
            label = "Link do ingresso"
        )
    }
}

@Composable
internal fun EventEditorTicketCard(
    ticketStatus: TicketStatus,
    onOpenTicketStatusDialog: () -> Unit,
    ticketPriceInput: String,
    onTicketPriceChange: (String) -> Unit,
    ticketQtyInput: String,
    onTicketQtyChange: (String) -> Unit,
    ticketFeesInput: String,
    onTicketFeesChange: (String) -> Unit,
    paymentMethod: PaymentMethod,
    onOpenPaymentDialog: () -> Unit,
    ticketDueDate: LocalDate?,
    onPickTicketDueDate: () -> Unit,
    creditCards: List<CreditCardEntity>,
    creditCardId: String?,
    onOpenCardDialog: () -> Unit,
    installmentsInput: String,
    onInstallmentsChange: (String) -> Unit
) {
    val palette = LocalNexusPalette.current

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, tint = palette.textSecondary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Ingresso e Financeiro", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        }
        Spacer(modifier = Modifier.height(10.dp))
        NexusSelectField(
            label = "Situação do ingresso",
            value = ticketStatus.label,
            onClick = onOpenTicketStatusDialog
        )

        if (ticketStatus == TicketStatus.FREE) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Evento gratuito não gera obrigação financeira nem lembrete de pagamento.",
                style = MaterialTheme.typography.labelMedium,
                color = palette.positive
            )
        } else if (ticketStatus != TicketStatus.CANCELLED) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusTextField(
                    value = ticketPriceInput,
                    onValueChange = onTicketPriceChange,
                    label = "Preço (R$)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1.2f)
                )
                NexusTextField(
                    value = ticketQtyInput,
                    onValueChange = onTicketQtyChange,
                    label = "Qtd",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.7f)
                )
                NexusTextField(
                    value = ticketFeesInput,
                    onValueChange = onTicketFeesChange,
                    label = "Taxas",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusSelectField(
                    label = "Pagamento",
                    value = paymentMethod.label,
                    onClick = onOpenPaymentDialog,
                    modifier = Modifier.weight(1f)
                )
                NexusSelectField(
                    label = "Limite pgto",
                    value = ticketDueDate?.let { DateTimeUtils.formatDate(it) } ?: "Sem limite",
                    onClick = onPickTicketDueDate,
                    modifier = Modifier.weight(1f)
                )
            }

            if (paymentMethod == PaymentMethod.CREDIT_CARD) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val cardName = creditCards.firstOrNull { it.id == creditCardId }?.name ?: "Selecionar cartão"
                    NexusSelectField(
                        label = "Cartão",
                        value = cardName,
                        onClick = onOpenCardDialog,
                        modifier = Modifier.weight(1.4f)
                    )
                    NexusTextField(
                        value = installmentsInput,
                        onValueChange = onInstallmentsChange,
                        label = "Parcelas",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun EventEditorLinkedSections(
    existingEvent: EventWithDetails,
    onAddAdditionalExpense: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onAddLinkedTask: (String) -> Unit,
    onOpenTask: (String) -> Unit
) {
    val palette = LocalNexusPalette.current

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Custos do evento", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    text = "Estimado: ${DateTimeUtils.formatBrl(existingEvent.estimatedTotalCostCents)} · Pago: ${DateTimeUtils.formatBrl(existingEvent.paidTotalCostCents)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                onClick = { onAddAdditionalExpense(existingEvent.event.id) }
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Custo", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            }
        }
        if (existingEvent.linkedTransactions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            existingEvent.linkedTransactions.forEach { txItem ->
                val tx = txItem.transaction
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onOpenTransaction(tx.id) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "${tx.eventCostType?.label ?: "Despesa"}: ${tx.description}",
                            color = palette.textPrimary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        text = "${DateTimeUtils.formatBrl(tx.amountCents)} · ${tx.status.label}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
            }
        }
    }

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tarefas do evento", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                onClick = { onAddLinkedTask(existingEvent.event.id) }
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Tarefa", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            }
        }
        if (existingEvent.linkedTasks.isEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Nenhuma tarefa vinculada a este evento.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        } else {
            existingEvent.linkedTasks.forEach { tw ->
                TextButton(
                    onClick = { onOpenTask(tw.task.id) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("${tw.task.title} (${tw.task.status.label})", color = palette.textPrimary)
                }
            }
        }
    }
}
