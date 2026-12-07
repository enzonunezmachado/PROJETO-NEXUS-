package com.nexus.app.ui.screens.more

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.nexus.app.BuildConfig
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.domain.model.DatabaseTableCounts
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.theme.LocalNexusPalette
import kotlinx.coroutines.launch

@Composable
fun DiagnosticsScreen(
    tableCounts: DatabaseTableCounts,
    errorLogs: List<ErrorLogEntity>,
    auditHistory: List<AuditHistoryEntity> = emptyList(),
    onBack: () -> Unit,
    onClearErrorLogs: () -> Unit,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val clipboard = LocalClipboardManager.current
    var showClearConfirm by remember { mutableStateOf(false) }

    val tableRows = listOf(
        "settings" to tableCounts.settings,
        "categories" to tableCounts.categories,
        "projects" to tableCounts.projects,
        "events" to tableCounts.events,
        "tasks" to tableCounts.tasks,
        "subtasks" to tableCounts.subtasks,
        "appointments" to tableCounts.appointments,
        "credit_cards" to tableCounts.creditCards,
        "credit_card_statements" to tableCounts.statements,
        "installment_purchases" to tableCounts.installmentPurchases,
        "recurring_rules" to tableCounts.recurringRules,
        "transactions" to tableCounts.transactions,
        "loans" to tableCounts.loans,
        "budgets" to tableCounts.budgets,
        "financial_goals" to tableCounts.financialGoals,
        "audit_history" to tableCounts.auditHistory,
        "error_logs" to tableCounts.errorLogs,
        "reminders" to tableCounts.reminders,
        "routine_assistant_settings" to tableCounts.routineSettings,
        "briefing_history" to tableCounts.briefingHistory,
        "personalization_settings" to tableCounts.personalizationSettings,
        "quotes" to tableCounts.quotes,
        "personal_goals" to tableCounts.personalGoals,
        "goal_milestones" to tableCounts.goalMilestones,
        "goal_progress_logs" to tableCounts.goalProgressLogs,
        "recurrences" to tableCounts.recurrences,
        "recurrence_exceptions" to tableCounts.recurrenceExceptions,
        "schedule_checklist_items" to tableCounts.scheduleChecklistItems
    )

    Column(modifier = modifier.fillMaxSize()) {
        TopSubScreenBar(title = "Diagnóstico", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text("Versões", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "App: ${BuildConfig.VERSION_NAME} (código ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                    Text(
                        text = "Banco SQLite (Room): versão ${NexusDatabase.DATABASE_VERSION}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
            }

            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text("Registros por tabela (${tableRows.size} tabelas)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    tableRows.forEach { (tableName, count) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tableName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                color = palette.textSecondary
                            )
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Últimos ${errorLogs.size} erros (máx. 50)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (errorLogs.isNotEmpty()) {
                            TextButton(
                                onClick = { showClearConfirm = true },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Limpar", color = palette.danger)
                            }
                        }
                        NexusSecondaryButton(
                            text = "Copiar erros",
                            leadingIcon = Icons.Outlined.ContentCopy,
                            onClick = {
                                val report = buildString {
                                    appendLine("NEXUS Diagnóstico")
                                    appendLine("App: ${BuildConfig.VERSION_NAME} | DB v${NexusDatabase.DATABASE_VERSION}")
                                    appendLine("Tabelas: " + tableRows.joinToString(", ") { "${it.first}=${it.second}" })
                                    appendLine("---")
                                    if (errorLogs.isEmpty()) {
                                        appendLine("Nenhum erro registrado.")
                                    } else {
                                        errorLogs.forEach { log ->
                                            appendLine("[${DateTimeUtils.formatDateTime(log.occurredAt)}] ${log.source}: ${log.message}")
                                            appendLine(log.stackTrace)
                                            appendLine("---")
                                        }
                                    }
                                }
                                clipboard.setText(AnnotatedString(report))
                                onCopied()
                            }
                        )
                    }
                }
            }

            if (errorLogs.isEmpty()) {
                item {
                    NexusCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Nenhum erro capturado até o momento.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            } else {
                items(errorLogs, key = { it.id }) { log ->
                    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Text(
                            text = "${DateTimeUtils.formatDateTime(log.occurredAt)} · ${log.source}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.danger
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = log.message,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = log.stackTrace.take(500),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = palette.textSecondary
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Histórico recente de auditoria (${auditHistory.take(15).size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
            }

            if (auditHistory.isEmpty()) {
                item {
                    NexusCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Nenhum evento de auditoria registrado ainda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            } else {
                items(auditHistory.take(15), key = { "audit_${it.id}" }) { audit ->
                    NexusCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${audit.action} · ${DateTimeUtils.formatDateTime(audit.occurredAt)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = audit.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        ConfirmDangerDialog(
            title = "Limpar histórico de erros?",
            message = "Todos os registros de diagnóstico de erro serão apagados.",
            confirmLabel = "Limpar",
            onConfirm = {
                showClearConfirm = false
                onClearErrorLogs()
            },
            onDismiss = { showClearConfirm = false }
        )
    }
}

private data class WidgetCatalogSpec(
    val title: String,
    val description: String,
    val receiverClassName: String
)

@Composable
fun WidgetsHubScreen(
    onBack: () -> Unit,
    onNotifyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appWidgetManager = remember(context) { AppWidgetManager.getInstance(context) }
    val supportsPinning = remember(appWidgetManager) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported
    }

    val widgetSpecs = remember {
        listOf(
            WidgetCatalogSpec(
                title = "NEXUS — IA Dinâmico",
                description = "Briefing inteligente configurável por prompt com atualização periódica, capa de evento e checkboxes interativos.",
                receiverClassName = "com.nexus.app.widgets.AiDynamicWidgetReceiver"
            ),
            WidgetCatalogSpec(
                title = "NEXUS — Eventos & Capas",
                description = "Próximos eventos com foto de capa arredondada, contagem regressiva e local.",
                receiverClassName = "com.nexus.app.widgets.EventsWidgetReceiver"
            ),
            WidgetCatalogSpec(
                title = "NEXUS — Barra Rápida 4x1",
                description = "Dock compacto em 1 linha com blocos configuráveis de Tarefas, Agenda, Evento, Caixa e atalho IA.",
                receiverClassName = "com.nexus.app.widgets.PulseBarWidgetReceiver"
            ),
            WidgetCatalogSpec(
                title = "NEXUS — Mercado 4x1",
                description = "Até 3 ativos favoritos com preço, variação e mini-gráfico sparkline.",
                receiverClassName = "com.nexus.app.widgets.MarketBarWidgetReceiver"
            ),
            WidgetCatalogSpec(
                title = "NEXUS — Barra NEXUS IA",
                description = "Barra direta com esfera Halftone Orbit e atalhos para Criar, Consultar e Voz.",
                receiverClassName = "com.nexus.app.widgets.AiBarWidgetReceiver"
            ),
            WidgetCatalogSpec(
                title = "NEXUS — Meu Dia",
                description = "Data de hoje, compromissos, tarefas com prazo hoje, contagem de pendentes/concluídas e atalhos diretos.",
                receiverClassName = "com.nexus.app.widgets.MyDayWidgetReceiver"
            ),
            WidgetCatalogSpec(
                title = "NEXUS — Minhas Tarefas",
                description = "Lista priorizada por urgência e prazo com conclusão em 2 etapas diretamente no widget e barra de prioridade.",
                receiverClassName = "com.nexus.app.widgets.MyTasksWidgetReceiver"
            ),
            WidgetCatalogSpec(
                title = "NEXUS — Financeiro",
                description = "Saldo declarado separado dos cálculos, receitas/despesas previstas e realizadas, contas vencidas e faturas abertas.",
                receiverClassName = "com.nexus.app.widgets.FinanceWidgetReceiver"
            ),
            WidgetCatalogSpec(
                title = "NEXUS — Resumo NEXUS",
                description = "Painel consolidado com miniatura da capa do próximo evento, tarefas, compromissos, vencimentos e metas.",
                receiverClassName = "com.nexus.app.widgets.NexusSummaryWidgetReceiver"
            )
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopSubScreenBar(title = "Widgets da Tela Inicial", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text(
                        text = "Widgets Nativos do Sistema",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Todos os widgets consultam diretamente seus dados locais e são atualizados automaticamente ao alterar itens, concluir tarefas, restaurar backup ou virar o dia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    NexusPrimaryButton(
                        text = "Sincronizar widgets agora",
                        leadingIcon = Icons.Outlined.Refresh,
                        onClick = {
                            scope.launch {
                                com.nexus.app.widgets.NexusWidgetUpdater.updateAllWidgets(context.applicationContext)
                                onNotifyMessage("Widgets sincronizados com os dados locais")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            items(widgetSpecs) { spec ->
                val component = remember(spec.receiverClassName, context) {
                    ComponentName(context.packageName, spec.receiverClassName)
                }
                val activeIds = remember(component, appWidgetManager) {
                    runCatching { appWidgetManager.getAppWidgetIds(component).toList() }.getOrDefault(emptyList())
                }
                val activeCount = activeIds.size
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = spec.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (activeCount > 0) "$activeCount ativo(s)" else "Não fixado",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (activeCount > 0) palette.positive else palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = spec.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NexusSecondaryButton(
                            text = if (supportsPinning) "Fixar na tela inicial" else "Como adicionar",
                            leadingIcon = Icons.Outlined.Widgets,
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsPinning) {
                                    val requested = runCatching {
                                        appWidgetManager.requestPinAppWidget(component, null, null)
                                    }.getOrDefault(false)
                                    if (requested) {
                                        onNotifyMessage("Solicitação enviada ao launcher do Android")
                                    } else {
                                        onNotifyMessage("Este launcher não permitiu fixar automaticamente; adicione pela tela inicial.")
                                    }
                                } else {
                                    onNotifyMessage("Pressione e segure na tela inicial do Android → Widgets → NEXUS.")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (activeIds.isNotEmpty() && spec.receiverClassName != "com.nexus.app.widgets.AiBarWidgetReceiver") {
                            NexusSecondaryButton(
                                text = "Configurar",
                                onClick = {
                                    context.startActivity(
                                        com.nexus.app.widgets.NexusWidgetNavigation.openWidgetConfigIntent(
                                            context = context,
                                            appWidgetId = activeIds.first()
                                        )
                                    )
                                },
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                    }
                }
            }

            item {
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Como adicionar manualmente",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "1. Pressione e segure uma área vazia da tela inicial do Android.\n2. Toque em Widgets e procure por NEXUS.\n3. Escolha entre os 9 widgets (IA Dinâmico, Eventos & Capas, Barra Rápida 4x1, Mercado 4x1, Barra NEXUS IA, Meu Dia, Minhas Tarefas, Financeiro ou Resumo NEXUS).\n4. Redimensione livremente e toque no ícone de engrenagem no widget (ou em Configurar acima) para personalizar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}
