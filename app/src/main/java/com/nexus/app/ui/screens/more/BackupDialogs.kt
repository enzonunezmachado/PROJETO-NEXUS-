package com.nexus.app.ui.screens.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.data.backup.BackupImportMode
import com.nexus.app.ui.BackupUiState
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun BackupDialogs(
    backupState: BackupUiState,
    onConfirmMerge: () -> Unit,
    onConfirmRestore: () -> Unit,
    onDismissDialogs: () -> Unit
) {
    val palette = LocalNexusPalette.current

    backupState.pendingPreview?.let { preview ->
        if (backupState.selectedMode == BackupImportMode.INCREMENTAL_MERGE) {
            val mergePlan = backupState.pendingMergePlan
            val mergeBlockedReason = backupState.mergeCompatibilityError

            NexusDialog(
                title = "Prévia da mesclagem incremental",
                onDismiss = onDismissDialogs,
                icon = Icons.Outlined.Backup,
                iconTint = palette.highlight,
                confirmLabel = "Confirmar mesclagem",
                confirmEnabled = !backupState.isBusy &&
                    !backupState.isPreparingPreview &&
                    mergePlan != null &&
                    mergeBlockedReason == null,
                onConfirm = onConfirmMerge
            ) {
                Text(
                    text = "Formato v${preview.formatVersion} · Banco v${preview.databaseVersion} · App ${preview.appVersion}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
                Text(
                    text = "Exportado em: ${preview.exportedAt}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
                preview.compatibilityNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warning
                    )
                }
                mergeBlockedReason?.let { blocked ->
                    Text(
                        text = blocked,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.danger,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 4.dp))
                if (backupState.isPreparingPreview) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.highlight
                        )
                        Text(
                            text = "Comparando arquivo com os dados locais (nenhuma gravação foi feita)...",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                } else if (mergePlan != null) {
                    Text(
                        text = "Simulação real antes de aplicar:",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("• Encontrados no arquivo: ${mergePlan.totalFoundInFile}", color = palette.textSecondary)
                    Text("• Novos a adicionar: ${mergePlan.totalNewRecords}", color = palette.positive, fontWeight = FontWeight.SemiBold)
                    Text("• Já existentes (iguais): ${mergePlan.totalAlreadyExisting}", color = palette.textSecondary)
                    Text(
                        text = "• Conflitos (versão local será mantida): ${mergePlan.totalConflicts}",
                        color = if (mergePlan.totalConflicts > 0) palette.warning else palette.textSecondary
                    )
                    Text(
                        text = "• Inválidos / rejeitados: ${mergePlan.totalInvalid}",
                        color = if (mergePlan.totalInvalid > 0) palette.danger else palette.textSecondary
                    )
                    Text(
                        text = "• Exigem revisão / vínculos ajustados: ${mergePlan.totalNeedsReview}",
                        color = if (mergePlan.totalNeedsReview > 0) palette.warning else palette.textSecondary
                    )
                    Text("• Exclusivos locais preservados: ${mergePlan.totalPreservedLocalOnly}", color = palette.textSecondary)
                    Text("• Configurações locais mantidas: ${mergePlan.totalSingletonSkipped}", color = palette.textSecondary)

                    if (preview.includesMarketConfig || mergePlan.marketFavoritesFound > 0 || mergePlan.marketAlertsFound > 0) {
                        Text(
                            text = "• Mercado: +${mergePlan.marketFavoritesAdded} fav. (${mergePlan.marketFavoritesAlreadyExisting} existentes) · " +
                                "+${mergePlan.marketAlertsAdded} alerta(s) (${mergePlan.marketAlertsConflicts} conflito(s), ${mergePlan.marketAlertsInvalid} inválido(s))",
                            color = palette.textSecondary
                        )
                    }

                    val activeEntities = mergePlan.perEntity.filter {
                        it.newRecords > 0 || it.conflicts > 0 || it.invalid > 0 || it.needsReview > 0
                    }
                    if (activeEntities.isNotEmpty()) {
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Alterações previstas por categoria:",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        activeEntities.forEach { e ->
                            Text(
                                text = "• ${e.label}: +${e.newRecords} novo(s) · ${e.alreadyExisting} exist. · ${e.conflicts} confl. · ${e.invalid} inv.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    if (mergePlan.issues.isNotEmpty()) {
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Destaques de conflitos/revisão (${mergePlan.issues.size}):",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.warning,
                            fontWeight = FontWeight.SemiBold
                        )
                        mergePlan.issues.take(8).forEach { issue ->
                            Text(
                                text = "• ${issue.tableName} (${issue.recordId}): ${issue.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        if (mergePlan.issues.size > 8) {
                            Text(
                                text = "... e mais ${mergePlan.issues.size - 8} ocorrência(s).",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Nenhum registro atual será apagado ou sobrescrito.",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.positive
                )
            }
        } else {
            var destructiveConfirmed by remember(preview) { mutableStateOf(false) }

            NexusDialog(
                title = "Restaurar backup completo?",
                onDismiss = onDismissDialogs,
                icon = Icons.Outlined.WarningAmber,
                iconTint = palette.danger,
                confirmLabel = "Substituir tudo",
                confirmEnabled = !backupState.isBusy && destructiveConfirmed,
                isDestructive = true,
                onConfirm = onConfirmRestore
            ) {
                Text(
                    text = "ATENÇÃO — AÇÃO DESTRUTIVA",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.danger,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Todos os dados atualmente salvos neste aparelho serão apagados e substituídos pelos ${preview.totalRecords} itens deste arquivo. Se você só deseja importar registros novos sem apagar nada, cancele e use 'Mesclar informações de um backup'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Formato v${preview.formatVersion} · Banco v${preview.databaseVersion} · App ${preview.appVersion}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
                Text(
                    text = "Exportado em: ${preview.exportedAt}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
                preview.compatibilityNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warning
                    )
                }
                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 4.dp))
                Text("Conteúdo que substituirá o banco (${preview.totalRecords} itens):", color = palette.textPrimary)
                Text("• Configurações: ${preview.settingsCount} · Categorias: ${preview.categoriesCount}", color = palette.textSecondary)
                Text("• Personalização: ${preview.personalizationSettingsCount} · Frases: ${preview.quotesCount}", color = palette.textSecondary)
                Text("• Objetivos pessoais: ${preview.personalGoalsCount} · Marcos: ${preview.goalMilestonesCount} · Evolução: ${preview.goalProgressLogsCount}", color = palette.textSecondary)
                Text("• Projetos: ${preview.projectsCount} · Eventos: ${preview.eventsCount}", color = palette.textSecondary)
                Text("• Tarefas: ${preview.tasksCount} · Subtarefas: ${preview.subtasksCount}", color = palette.textSecondary)
                Text("• Séries recorrentes: ${preview.recurrencesCount} · Exceções: ${preview.recurrenceExceptionsCount}", color = palette.textSecondary)
                Text("• Compromissos: ${preview.appointmentsCount}", color = palette.textSecondary)
                Text("• Cartões: ${preview.creditCardsCount} · Faturas: ${preview.statementsCount}", color = palette.textSecondary)
                Text("• Parcelamentos: ${preview.installmentPurchasesCount} · Recorrências: ${preview.recurringRulesCount}", color = palette.textSecondary)
                Text("• Transações: ${preview.transactionsCount} · Empréstimos: ${preview.loansCount}", color = palette.textSecondary)
                Text("• Orçamentos: ${preview.budgetsCount} · Metas: ${preview.financialGoalsCount}", color = palette.textSecondary)
                Text("• Lembretes: ${preview.remindersCount} · Rotina: ${preview.routineSettingsCount} · Briefings: ${preview.briefingHistoryCount}", color = palette.textSecondary)
                Text("• Auditoria: ${preview.auditHistoryCount} · Logs: ${preview.errorLogsCount}", color = palette.textSecondary)
                Text(
                    text = if (preview.includesMarketConfig) {
                        "• Mercado: ${preview.marketFavoritesCount} favorito(s) · ${preview.marketAlertsCount} alerta(s)"
                    } else {
                        "• Mercado: não incluído neste backup (favoritos e alertas locais preservados)"
                    },
                    color = palette.textSecondary
                )
                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { destructiveConfirmed = !destructiveConfirmed }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { destructiveConfirmed = !destructiveConfirmed },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (destructiveConfirmed) {
                                Icons.Outlined.CheckCircle
                            } else {
                                Icons.Outlined.RadioButtonUnchecked
                            },
                            contentDescription = "Confirmar substituição total",
                            tint = if (destructiveConfirmed) palette.danger else palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Entendo que todos os dados atuais deste aparelho serão apagados e substituídos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }

    backupState.validationError?.let { errorMsg ->
        NexusDialog(
            title = "Operação não concluída",
            onDismiss = onDismissDialogs,
            icon = Icons.Outlined.ErrorOutline,
            iconTint = palette.danger,
            dismissLabel = null,
            confirmLabel = "Entendi",
            isDestructive = true,
            onConfirm = onDismissDialogs
        ) {
            Text(
                text = errorMsg,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary
            )
        }
    }
}
