package com.nexus.app.ui.screens.editors

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusHalftoneSphere
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics

private data class QuickAddEntry(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddChooserSheet(
    onDismiss: () -> Unit,
    onSelectNewTask: () -> Unit,
    onSelectNewAppointment: () -> Unit,
    onSelectNewProject: () -> Unit,
    onSelectNewEvent: () -> Unit,
    onSelectNewTransaction: () -> Unit,
    onSelectNewGoal: (() -> Unit)? = null,
    onSelectCrmLeads: (() -> Unit)? = null
) {
    val palette = LocalNexusPalette.current
    val metrics = rememberNexusLayoutMetrics()
    val dailyEntries = buildList {
        add(
            QuickAddEntry(
                icon = Icons.Outlined.TaskAlt,
                title = "Nova tarefa",
                subtitle = "Ação rápida com prazo, projeto ou subtarefas opcionais.",
                onClick = onSelectNewTask
            )
        )
        add(
            QuickAddEntry(
                icon = Icons.Outlined.CalendarMonth,
                title = "Novo compromisso",
                subtitle = "Horário na agenda com alerta de conflito e lembrete.",
                onClick = onSelectNewAppointment
            )
        )
        add(
            QuickAddEntry(
                icon = Icons.Outlined.AccountBalanceWallet,
                title = "Novo lançamento",
                subtitle = "Receita ou despesa vinculável a cartão, projeto ou evento.",
                onClick = onSelectNewTransaction
            )
        )
        if (onSelectCrmLeads != null) {
            add(
                QuickAddEntry(
                    icon = Icons.Outlined.ContactPhone,
                    title = "CRM & Leads",
                    subtitle = "Cadastrar cliente, sincronizar Google Sheets ou chamar no WhatsApp.",
                    onClick = onSelectCrmLeads
                )
            )
        }
    }
    val planningEntries = buildList {
        add(
            QuickAddEntry(
                icon = Icons.Outlined.ConfirmationNumber,
                title = "Novo evento",
                subtitle = "Data, local no mapa, ingresso e checklist.",
                onClick = onSelectNewEvent
            )
        )
        add(
            QuickAddEntry(
                icon = Icons.Outlined.FolderOpen,
                title = "Novo projeto",
                subtitle = "Agrupe tarefas com progresso automático.",
                onClick = onSelectNewProject
            )
        )
        if (onSelectNewGoal != null) {
            add(
                QuickAddEntry(
                    icon = Icons.Outlined.Flag,
                    title = "Novo objetivo",
                    subtitle = "Metas pessoais, marcos e vínculo com tarefas.",
                    onClick = onSelectNewGoal
                )
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetMaxWidth = 680.dp,
        containerColor = if (palette.isDark) Color(0xFF0C0C0E) else palette.surface,
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = if (palette.isDark) 0.72f else 0.48f),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .nexusSafeHorizontalInsets()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
            ) {
                NexusHalftoneSphere(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 34.dp, y = (-18).dp)
                        .size(160.dp),
                    spacingDp = 10.dp,
                    maxDotRadiusDp = 3.2.dp,
                    minDotRadiusDp = 0.55.dp,
                    animateBreathing = false
                )

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isWide = maxWidth >= 520.dp
                    val hPad = if (metrics.isUltraCompactPhone) 16.dp else 20.dp

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = hPad, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cadastro rápido",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Escolha o que deseja registrar agora",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Fechar",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Text(
                            text = "Ações do dia",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary
                        )
                        QuickAddEntriesGrid(entries = dailyEntries, isWide = isWide, emphasized = true)

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "Planejamento e eventos",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary
                        )
                        QuickAddEntriesGrid(entries = planningEntries, isWide = isWide, emphasized = false)

                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddEntriesGrid(
    entries: List<QuickAddEntry>,
    isWide: Boolean,
    emphasized: Boolean
) {
    if (isWide) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        QuickAddOptionCard(entry = pair[0], emphasized = emphasized)
                    }
                    if (pair.size > 1) {
                        Box(modifier = Modifier.weight(1f)) {
                            QuickAddOptionCard(entry = pair[1], emphasized = emphasized)
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            entries.forEach { entry ->
                QuickAddOptionCard(entry = entry, emphasized = emphasized)
            }
        }
    }
}

@Composable
private fun QuickAddOptionCard(
    entry: QuickAddEntry,
    emphasized: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val iconShape = RoundedCornerShape(12.dp)

    NexusGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
        shape = RoundedCornerShape(20.dp),
        elevated = emphasized,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = entry.onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(iconShape)
                    .background(
                        palette.highlight.copy(alpha = if (emphasized) 0.12f else 0.07f),
                        iconShape
                    )
                    .border(BorderStroke(1.dp, palette.border), iconShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = palette.highlight,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
