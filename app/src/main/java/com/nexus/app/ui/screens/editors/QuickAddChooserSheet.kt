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
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
    onSelectNewGoal: (() -> Unit)? = null
) {
    val palette = LocalNexusPalette.current
    val entries = buildList {
        add(
            QuickAddEntry(
                icon = Icons.Outlined.TaskAlt,
                title = "Nova tarefa",
                subtitle = "Título obrigatório; prazo, projeto, evento e subtarefas opcionais.",
                onClick = onSelectNewTask
            )
        )
        add(
            QuickAddEntry(
                icon = Icons.Outlined.CalendarMonth,
                title = "Novo compromisso",
                subtitle = "Horário, local, link externo e detecção automática de conflito.",
                onClick = onSelectNewAppointment
            )
        )
        add(
            QuickAddEntry(
                icon = Icons.Outlined.AccountBalanceWallet,
                title = "Novo lançamento financeiro",
                subtitle = "Receita ou despesa vinculável a cartão, projeto ou evento.",
                onClick = onSelectNewTransaction
            )
        )
        add(
            QuickAddEntry(
                icon = Icons.Outlined.ConfirmationNumber,
                title = "Novo evento",
                subtitle = "Data, local, ingresso integrado ao financeiro e checklist.",
                onClick = onSelectNewEvent
            )
        )
        add(
            QuickAddEntry(
                icon = Icons.Outlined.FolderOpen,
                title = "Novo projeto",
                subtitle = "Agrupe tarefas com progresso calculado automaticamente.",
                onClick = onSelectNewProject
            )
        )
        if (onSelectNewGoal != null) {
            add(
                QuickAddEntry(
                    icon = Icons.Outlined.Flag,
                    title = "Novo objetivo",
                    subtitle = "Defina um objetivo pessoal, marcos e vincule tarefas ou projetos.",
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
                    val isWide = maxWidth >= 600.dp

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Cadastro rápido",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "O que você deseja criar agora?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )

                        if (isWide) {
                            entries.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        QuickAddOptionCard(entry = pair[0])
                                    }
                                    if (pair.size > 1) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            QuickAddOptionCard(entry = pair[1])
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            entries.forEach { entry ->
                                QuickAddOptionCard(entry = entry)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddOptionCard(
    entry: QuickAddEntry,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val iconShape = RoundedCornerShape(10.dp)

    NexusGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        elevated = true,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = entry.onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(iconShape)
                    .background(palette.highlight.copy(alpha = 0.08f), iconShape)
                    .border(BorderStroke(1.dp, palette.border), iconShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = palette.highlight,
                    modifier = Modifier.size(18.dp)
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
