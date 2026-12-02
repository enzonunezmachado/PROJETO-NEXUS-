package com.nexus.app.ui.screens.more

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.backup.BackupImportMode
import com.nexus.app.data.backup.MergeIssueKind
import com.nexus.app.data.backup.NexusBackupPayload
import com.nexus.app.ui.BackupUiState
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.theme.LocalNexusPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BackupScreen(
    backupState: BackupUiState,
    onBack: () -> Unit,
    onGenerateBackupJson: suspend () -> Result<String>,
    onNotifyExported: () -> Unit,
    onSelectImportMode: (BackupImportMode) -> Unit,
    onInspectBackupJson: (String, BackupImportMode) -> Unit,
    onConfirmRestore: () -> Unit,
    onConfirmMerge: () -> Unit,
    onDismissDialogs: () -> Unit,
    onLogError: (String, Throwable) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingLaunchMode by remember { mutableStateOf(BackupImportMode.INCREMENTAL_MERGE) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val jsonResult = onGenerateBackupJson()
            jsonResult.onSuccess { json ->
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Não foi possível abrir o destino selecionado.")
                    }
                }.onSuccess {
                    onNotifyExported()
                }.onFailure { err ->
                    onLogError("Backup (Gravação SAF)", err)
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val launchMode = pendingLaunchMode
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Não foi possível ler o arquivo selecionado.")
                }
            }.onSuccess { rawJson ->
                onInspectBackupJson(rawJson, launchMode)
            }.onFailure { err ->
                onLogError("Backup (Leitura SAF)", err)
                onInspectBackupJson("", launchMode)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopSubScreenBar(title = "Backup e Restauração", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text(
                        text = "Exportar backup completo (versão ${NexusBackupPayload.CURRENT_FORMAT_VERSION})",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Gera um arquivo JSON versionado com todos os seus registros locais (tarefas, séries recorrentes, projetos, objetivos pessoais, personalização, frases, agenda, eventos, checklists, financeiro, lembretes e rotina) e suas configurações do Mercado (favoritos e alertas de preço).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    NexusPrimaryButton(
                        text = "Exportar JSON",
                        enabled = !backupState.isBusy,
                        onClick = {
                            val timestamp = DateTimeUtils.formatDate(DateTimeUtils.nowEpochMillis())
                                .replace("/", "-")
                            exportLauncher.launch("nexus-backup-$timestamp.json")
                        }
                    )
                }
            }

            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text(
                        text = "Importar dados de um backup",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Escolha entre mesclar apenas registros novos preservando tudo o que já existe no aparelho, ou substituir o banco inteiro por um backup (compatível com versões v1 a v${NexusBackupPayload.CURRENT_FORMAT_VERSION}).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    NexusPrimaryButton(
                        text = "Mesclar informações de um backup",
                        enabled = !backupState.isBusy,
                        onClick = {
                            pendingLaunchMode = BackupImportMode.INCREMENTAL_MERGE
                            onSelectImportMode(BackupImportMode.INCREMENTAL_MERGE)
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Modo seguro (recomendado): analisa o arquivo antes de confirmar, adiciona apenas registros novos, preserva alterações locais e não apaga nenhum dado.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        enabled = !backupState.isBusy,
                        onClick = {
                            pendingLaunchMode = BackupImportMode.FULL_RESTORE
                            onSelectImportMode(BackupImportMode.FULL_RESTORE)
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.danger),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Restaurar backup completo (substituir tudo)", color = palette.danger)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Modo destrutivo: apaga integralmente os dados atuais deste dispositivo e substitui pelo conteúdo do backup escolhido.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            backupState.lastMergeSummary?.let { mergeSummary ->
                item {
                    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Text(
                            text = "Resultado da mesclagem incremental",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.positive
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                appendLine("Analisados no arquivo: ${mergeSummary.totalFoundInFile}")
                                appendLine("• Adicionados com sucesso: ${mergeSummary.totalInserted}")
                                appendLine("• Já existiam (iguais): ${mergeSummary.totalAlreadyExisting}")
                                appendLine("• Conflitos (versão local mantida): ${mergeSummary.totalConflicts}")
                                appendLine("• Rejeitados / inválidos: ${mergeSummary.totalInvalid}")
                                appendLine("• Precisam de revisão (vínculos ajustados): ${mergeSummary.totalNeedsReview}")
                                appendLine("• Configurações locais preservadas: ${mergeSummary.totalSingletonSkipped}")
                                appendLine("• Exclusivos deste aparelho mantidos intactos: ${mergeSummary.totalPreservedLocalOnly}")
                                if (mergeSummary.marketConfigApplied || mergeSummary.marketFavoritesFound > 0 || mergeSummary.marketAlertsFound > 0) {
                                    appendLine(
                                        "• Mercado: +${mergeSummary.marketFavoritesAdded} favorito(s) (${mergeSummary.marketFavoritesAlreadyExisting} existentes) · " +
                                            "+${mergeSummary.marketAlertsAdded} alerta(s) (${mergeSummary.marketAlertsConflicts} conflito(s), ${mergeSummary.marketAlertsInvalid} inválido(s))"
                                    )
                                }
                                val activeEntities = mergeSummary.perEntity.filter {
                                    it.foundInFile > 0 || it.preservedLocalOnly > 0
                                }
                                if (activeEntities.isNotEmpty()) {
                                    appendLine()
                                    appendLine("Resumo por categoria:")
                                    activeEntities.forEach { e ->
                                        appendLine(
                                            "• ${e.label}: +${e.inserted} novo(s) · ${e.alreadyExisting} já existente(s) · " +
                                                "${e.conflicts} conflito(s) · ${e.invalid} inválido(s) · ${e.preservedLocalOnly} locais"
                                        )
                                    }
                                }
                            }.trimEnd(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                        if (mergeSummary.issues.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = palette.border)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Ocorrências e conflitos (${mergeSummary.issues.size}):",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.warning,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            mergeSummary.issues.take(15).forEach { issue ->
                                val prefix = when (issue.kind) {
                                    MergeIssueKind.CONFLICT_KEPT_LOCAL -> "[Conflito/Local mantido]"
                                    MergeIssueKind.INVALID_REJECTED -> "[Inválido]"
                                    MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW -> "[Revisão]"
                                    MergeIssueKind.SINGLETON_PRESERVED -> "[Config. local]"
                                    MergeIssueKind.FINANCIAL_INTEGRITY_GUARD -> "[Proteção financeira]"
                                }
                                Text(
                                    text = "$prefix ${issue.tableName} (${issue.recordId}): ${issue.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            if (mergeSummary.issues.size > 15) {
                                Text(
                                    text = "... e mais ${mergeSummary.issues.size - 15} ocorrência(s).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            backupState.lastRestoreSummary?.let { summary ->
                item {
                    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Text(
                            text = "Resultado da última restauração completa",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.positive
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                appendLine("Total restaurado: ${summary.totalRestored} registros")
                                appendLine("Configurações: ${summary.settingsRestored} · Categorias: ${summary.categoriesRestored}")
                                appendLine("Personalização: ${summary.personalizationSettingsRestored} · Frases: ${summary.quotesRestored}")
                                appendLine("Objetivos pessoais: ${summary.personalGoalsRestored} · Marcos: ${summary.goalMilestonesRestored} · Histórico: ${summary.goalProgressLogsRestored}")
                                appendLine("Projetos: ${summary.projectsRestored} · Eventos: ${summary.eventsRestored}")
                                appendLine("Tarefas: ${summary.tasksRestored} · Subtarefas: ${summary.subtasksRestored}")
                                appendLine("Séries recorrentes: ${summary.recurrencesRestored} · Exceções: ${summary.recurrenceExceptionsRestored}")
                                appendLine("Compromissos: ${summary.appointmentsRestored}")
                                appendLine("Cartões: ${summary.creditCardsRestored} · Faturas: ${summary.statementsRestored}")
                                appendLine("Parcelamentos: ${summary.installmentPurchasesRestored} · Recorrências: ${summary.recurringRulesRestored}")
                                appendLine("Transações: ${summary.transactionsRestored} · Empréstimos: ${summary.loansRestored}")
                                appendLine("Orçamentos: ${summary.budgetsRestored} · Metas: ${summary.financialGoalsRestored}")
                                appendLine("Lembretes: ${summary.remindersRestored} · Rotina: ${summary.routineSettingsRestored} · Briefings: ${summary.briefingHistoryRestored}")
                                appendLine("Auditoria: ${summary.auditHistoryRestored} · Logs de erro: ${summary.errorLogsRestored}")
                                append(
                                    if (summary.marketConfigApplied) {
                                        "Mercado: ${summary.marketFavoritesRestored} favorito(s) · ${summary.marketAlertsRestored} alerta(s)"
                                    } else {
                                        "Mercado: configurações locais preservadas (ausente no backup)"
                                    }
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }

    BackupDialogs(
        backupState = backupState,
        onConfirmMerge = onConfirmMerge,
        onConfirmRestore = onConfirmRestore,
        onDismissDialogs = onDismissDialogs
    )
}
