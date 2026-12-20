package com.nexus.app.ui.screens.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.ai.SmartEventDraft
import com.nexus.app.data.ai.SmartTransactionDraft
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate

@Composable
internal fun AiEventPreviewCard(
    draft: SmartEventDraft,
    monochromeFilter: ColorFilter,
    onUpdate: (SmartEventDraft) -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    var editing by remember(draft.id) { mutableStateOf(false) }

    NexusGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp)
    ) {
        if (!draft.suggestedCoverUri.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceElevated)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(draft.suggestedCoverUri)
                        .crossfade(true)
                        .build(),
                    contentDescription = draft.name,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (draft.useMonochromeCover) monochromeFilter else null,
                    modifier = Modifier.fillMaxWidth().height(104.dp)
                )
                TextButton(
                    onClick = { onUpdate(draft.copy(useMonochromeCover = !draft.useMonochromeCover)) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = if (draft.useMonochromeCover) "P&B" else "Cor",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectToggleButton(
                selected = draft.selected,
                onClick = { onUpdate(draft.copy(selected = !draft.selected)) }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (draft.selected) palette.textPrimary else palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    add("${formatIsoDateShort(draft.dateIso)} · ${draft.startTime}–${draft.endTime}")
                    if (draft.categoryName.isNotBlank()) add(draft.categoryName)
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            IconButton(
                onClick = { editing = !editing },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Editar evento",
                    tint = if (editing) palette.accentNeon else palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (!editing) {
            val placeText = listOf(draft.locationName, draft.address, draft.city)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (placeText.isNotBlank()) {
                InlineMetaRow(icon = Icons.Outlined.Place, text = placeText)
            }
            val linkText = draft.mapsUrl.ifBlank { draft.officialLink }
            if (linkText.isNotBlank()) {
                InlineMetaRow(icon = Icons.Outlined.Link, text = linkText)
            }
            if (draft.notes.isNotBlank()) {
                Text(
                    text = draft.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(start = 34.dp, top = 4.dp)
                )
            }
            if (draft.checklist.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                draft.checklist.forEach { item ->
                    Text(
                        text = "☐ $item",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(start = 34.dp, top = 2.dp)
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            AiCompactField(
                value = draft.name,
                onValueChange = { onUpdate(draft.copy(name = it)) },
                label = "Nome do evento"
            )
            Spacer(modifier = Modifier.height(6.dp))
            AiCompactField(
                value = draft.address,
                onValueChange = { onUpdate(draft.copy(address = it)) },
                label = "Endereço"
            )
            Spacer(modifier = Modifier.height(6.dp))
            AiCompactField(
                value = draft.mapsUrl,
                onValueChange = { onUpdate(draft.copy(mapsUrl = it)) },
                label = "Link do Google Maps"
            )
            Spacer(modifier = Modifier.height(6.dp))
            AiCompactField(
                value = draft.notes,
                onValueChange = { onUpdate(draft.copy(notes = it)) },
                label = "Anotações",
                singleLine = false
            )
        }
    }
}

@Composable
internal fun AiTransactionPreviewCard(
    draft: SmartTransactionDraft,
    existingTransactions: List<TransactionEntity> = emptyList(),
    onUpdate: (SmartTransactionDraft) -> Unit
) {
    val palette = LocalNexusPalette.current
    var editing by remember(draft.id) { mutableStateOf(false) }
    var amountText by remember(draft.id) { mutableStateOf(DateTimeUtils.centsToInputString(draft.amountCents)) }
    val isIncome = draft.type.equals("INCOME", ignoreCase = true)
    val methodLabel = PaymentMethod.fromStringOrDefault(draft.paymentMethod).label
    val potentialDuplicate = remember(
        draft.type,
        draft.amountCents,
        draft.description,
        draft.dateIso,
        existingTransactions
    ) {
        if (existingTransactions.isEmpty()) {
            null
        } else {
            val targetDate = runCatching { LocalDate.parse(draft.dateIso) }
                .getOrElse { DateTimeUtils.todayLocalDate() }
            FinanceRules.findPotentialDuplicateTransaction(
                type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                amountCents = draft.amountCents,
                description = draft.description,
                targetDate = targetDate,
                existingTransactions = existingTransactions
            )
        }
    }

    NexusGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectToggleButton(
                selected = draft.selected,
                onClick = { onUpdate(draft.copy(selected = !draft.selected)) }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.description,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (draft.selected) palette.textPrimary else palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    add(if (isIncome) "Receita" else "Despesa")
                    add(formatIsoDateShort(draft.dateIso))
                    if (draft.categoryName.isNotBlank()) add(draft.categoryName)
                    add(
                        if (draft.creditCardName.isNotBlank()) {
                            "$methodLabel · ${draft.creditCardName}"
                        } else {
                            methodLabel
                        }
                    )
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            Text(
                text = (if (isIncome) "+" else "-") + DateTimeUtils.formatBrl(draft.amountCents),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (isIncome) palette.positive else palette.danger
            )
            IconButton(
                onClick = { editing = !editing },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Editar lançamento",
                    tint = if (editing) palette.accentNeon else palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (potentialDuplicate != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Possível duplicidade: '${potentialDuplicate.description}' em ${DateTimeUtils.formatDate(potentialDuplicate.dueAt ?: potentialDuplicate.occurredAt)}. Desmarque acima se já foi lançado.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.warning
            )
        }

        if (editing) {
            Spacer(modifier = Modifier.height(8.dp))
            AiCompactField(
                value = draft.description,
                onValueChange = { onUpdate(draft.copy(description = it)) },
                label = "Descrição"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiCompactField(
                    value = amountText,
                    onValueChange = { raw ->
                        amountText = raw
                        DateTimeUtils.parseBrlToCents(raw)?.takeIf { it > 0L }?.let { cents ->
                            onUpdate(draft.copy(amountCents = cents))
                        }
                    },
                    label = "Valor (R$)",
                    modifier = Modifier.weight(1f)
                )
                AiCompactField(
                    value = draft.categoryName,
                    onValueChange = { onUpdate(draft.copy(categoryName = it)) },
                    label = "Categoria",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusGlassPill(
                    selected = !isIncome,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    onClick = { onUpdate(draft.copy(type = "EXPENSE")) }
                ) {
                    Text(
                        text = "Despesa",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!isIncome) palette.background else palette.textPrimary
                    )
                }
                NexusGlassPill(
                    selected = isIncome,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    onClick = { onUpdate(draft.copy(type = "INCOME")) }
                ) {
                    Text(
                        text = "Receita",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isIncome) palette.background else palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
internal fun AiPlanPreviewContainer(
    plan: com.nexus.app.data.ai.SmartInputPlan,
    monochromeFilter: ColorFilter,
    existingTransactions: List<TransactionEntity> = emptyList(),
    onUpdatePlan: (com.nexus.app.data.ai.SmartInputPlan) -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalNexusPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Prévia para confirmação",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            NexusGlassPill(
                selected = plan.source == com.nexus.app.data.ai.SmartPlanSource.GEMINI_FLASH,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = plan.modelUsed ?: plan.source.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (plan.source == com.nexus.app.data.ai.SmartPlanSource.GEMINI_FLASH) {
                        palette.background
                    } else {
                        palette.textSecondary
                    }
                )
            }
        }

        if (!plan.notice.isNullOrBlank()) {
            Text(
                text = plan.notice,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        if (plan.isEmpty) {
            Text(
                text = "Nenhum item identificado. Tente incluir uma ação, data ou valor.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        if (plan.tasks.isNotEmpty()) {
            AiPreviewSectionHeader("Tarefas", plan.tasks.size)
            plan.tasks.forEachIndexed { idx, task ->
                AiTaskPreviewCard(
                    draft = task,
                    onUpdate = { updated ->
                        onUpdatePlan(plan.copy(tasks = plan.tasks.toMutableList().apply { set(idx, updated) }))
                    }
                )
            }
        }

        if (plan.appointments.isNotEmpty()) {
            AiPreviewSectionHeader("Compromissos (Agenda)", plan.appointments.size)
            plan.appointments.forEachIndexed { idx, appt ->
                AiAppointmentPreviewCard(
                    draft = appt,
                    onUpdate = { updated ->
                        onUpdatePlan(plan.copy(appointments = plan.appointments.toMutableList().apply { set(idx, updated) }))
                    }
                )
            }
        }

        if (plan.events.isNotEmpty()) {
            AiPreviewSectionHeader("Eventos", plan.events.size)
            plan.events.forEachIndexed { idx, ev ->
                AiEventPreviewCard(
                    draft = ev,
                    monochromeFilter = monochromeFilter,
                    onUpdate = { updated ->
                        onUpdatePlan(plan.copy(events = plan.events.toMutableList().apply { set(idx, updated) }))
                    }
                )
            }
        }

        if (plan.transactions.isNotEmpty()) {
            AiPreviewSectionHeader("Lançamentos Financeiros", plan.transactions.size)
            plan.transactions.forEachIndexed { idx, tx ->
                AiTransactionPreviewCard(
                    draft = tx,
                    existingTransactions = existingTransactions,
                    onUpdate = { updated ->
                        onUpdatePlan(plan.copy(transactions = plan.transactions.toMutableList().apply { set(idx, updated) }))
                    }
                )
            }
        }

        if (!plan.isEmpty) {
            androidx.compose.material3.Button(
                onClick = onConfirm,
                enabled = plan.totalSelectedCount > 0,
                shape = RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = palette.positive,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "Confirmar e salvar (${plan.totalSelectedCount})",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

