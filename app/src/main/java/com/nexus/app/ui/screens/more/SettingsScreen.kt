package com.nexus.app.ui.screens.more

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.BuildConfig
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.domain.model.NexusDateFormat
import com.nexus.app.ui.FactoryResetUiState
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusThemeMode
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    settings: SettingsEntity,
    personalization: PersonalizationSettingsEntity,
    routineSettings: RoutineAssistantSettingsEntity,
    categories: List<CategoryEntity>,
    factoryResetState: FactoryResetUiState = FactoryResetUiState(),
    onBack: () -> Unit,
    onSaveSettings: (userName: String, darkTheme: Boolean) -> Unit,
    onSaveGreetingAndPresentation: (
        greetingEnabled: Boolean,
        greetingTemplate: String,
        dateFormatPattern: NexusDateFormat,
        showDailyQuoteOnDashboard: Boolean,
        compactDashboardMode: Boolean,
        showMetricSummaryOnDashboard: Boolean
    ) -> Unit,
    onOpenCustomizeDashboard: () -> Unit,
    onOpenQuoteLibrary: () -> Unit,
    onResetDashboardToDefault: () -> Unit,
    onEditDeclaredBalance: () -> Unit,
    onOpenRoutineAssistant: (tabIndex: Int) -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onSaveCategory: (id: String?, name: String, colorHex: String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onGenerateBackupJson: suspend () -> Result<String> = {
        Result.failure(IllegalStateException("Exportação indisponível."))
    },
    onNotifyBackupExported: () -> Unit = {},
    onTriggerFactoryReset: () -> Unit = {},
    onDismissFactoryResetFeedback: () -> Unit = {},
    onLogError: (String, Throwable) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = DateTimeUtils.todayLocalDate()
    var userNameInput by remember(settings.userName) { mutableStateOf(settings.userName) }
    var greetingTemplateInput by remember(personalization.greetingTemplate) {
        mutableStateOf(personalization.greetingTemplate)
    }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var pendingDeleteCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showCreateCategory by remember { mutableStateOf(false) }
    var factoryResetDialogStep by remember { mutableStateOf(0) }
    var factoryResetAcknowledged by remember { mutableStateOf(false) }

    val preResetExportLauncher = rememberLauncherForActivityResult(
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
                        } ?: error("Não foi possível gravar o backup selecionado.")
                    }
                }.onSuccess {
                    onNotifyBackupExported()
                }.onFailure { err ->
                    onLogError("Backup pré-restauração (SAF)", err)
                }
            }.onFailure { err ->
                onLogError("Backup pré-restauração (JSON)", err)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopSubScreenBar(title = "Configurações", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { SectionHeader(title = "Aparência") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
                    val systemDark = isSystemInDarkTheme()
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Tema do aplicativo", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            text = when (visualPrefs.themeMode) {
                                NexusThemeMode.SYSTEM -> "Segue o padrão do sistema (${if (systemDark) "Escuro" else "Claro"})"
                                NexusThemeMode.LIGHT -> "Tema claro ativo"
                                NexusThemeMode.DARK -> "Tema escuro minimalista ativo"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        NexusGlassSegmentedControl(
                            options = NexusThemeMode.entries.toList(),
                            selected = visualPrefs.themeMode,
                            labelOf = { it.label },
                            onSelect = { mode ->
                                NexusVisualPreferencesStore.setThemeMode(mode)
                                if (mode != NexusThemeMode.SYSTEM) {
                                    onSaveSettings(settings.userName, mode == NexusThemeMode.DARK)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item { SectionHeader(title = "Dashboard") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Modo compacto no painel", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "Ajusta o espaçamento vertical entre os blocos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        NexusSwitch(
                            checked = personalization.compactDashboardMode,
                            onCheckedChange = { compact ->
                                onSaveGreetingAndPresentation(
                                    personalization.greetingEnabled,
                                    personalization.greetingTemplate,
                                    personalization.dateFormatPattern,
                                    personalization.showDailyQuoteOnDashboard,
                                    compact,
                                    personalization.showMetricSummaryOnDashboard
                                )
                            }
                        )
                    }
                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Resumo numérico de tarefas", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "Exibe pendentes, concluídas e atrasadas na tela inicial.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        NexusSwitch(
                            checked = personalization.showMetricSummaryOnDashboard,
                            onCheckedChange = { showSummary ->
                                onSaveGreetingAndPresentation(
                                    personalization.greetingEnabled,
                                    personalization.greetingTemplate,
                                    personalization.dateFormatPattern,
                                    personalization.showDailyQuoteOnDashboard,
                                    personalization.compactDashboardMode,
                                    showSummary
                                )
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexusSecondaryButton(
                            text = "Blocos e ordem",
                            onClick = onOpenCustomizeDashboard,
                            modifier = Modifier.weight(1f)
                        )
                        NexusSecondaryButton(
                            text = "Restaurar padrão",
                            onClick = onResetDashboardToDefault,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { SectionHeader(title = "Experiência visual e Eventos") }
            item { SettingsVisualExperienceCard() }

            item { SectionHeader(title = "Saudação e identidade") }
            item {
                SettingsGreetingCard(
                    settings = settings,
                    personalization = personalization,
                    userNameInput = userNameInput,
                    onUserNameChange = { userNameInput = it },
                    greetingTemplateInput = greetingTemplateInput,
                    onGreetingTemplateChange = { greetingTemplateInput = it },
                    onSaveSettings = onSaveSettings,
                    onSaveGreetingAndPresentation = onSaveGreetingAndPresentation
                )
            }

            item { SectionHeader(title = "Frases diárias") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Exibir frase do dia no dashboard", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "Usa apenas frases cadastradas ou importadas localmente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        NexusSwitch(
                            checked = personalization.showDailyQuoteOnDashboard,
                            onCheckedChange = { showQuote ->
                                onSaveGreetingAndPresentation(
                                    personalization.greetingEnabled,
                                    personalization.greetingTemplate,
                                    personalization.dateFormatPattern,
                                    showQuote,
                                    personalization.compactDashboardMode,
                                    personalization.showMetricSummaryOnDashboard
                                )
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    NexusSecondaryButton(
                        text = "Abrir biblioteca de frases",
                        onClick = onOpenQuoteLibrary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item { SectionHeader(title = "Idioma e região") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Português (Brasil) · pt-BR", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    Text(
                        text = "Fuso horário configurado: America/Sao_Paulo",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            item { SectionHeader(title = "Data e horário") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text("Formato de data no dashboard", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    NexusDateFormat.entries.forEach { fmt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    onSaveGreetingAndPresentation(
                                        personalization.greetingEnabled,
                                        personalization.greetingTemplate,
                                        fmt,
                                        personalization.showDailyQuoteOnDashboard,
                                        personalization.compactDashboardMode,
                                        personalization.showMetricSummaryOnDashboard
                                    )
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = personalization.dateFormatPattern == fmt,
                                onClick = {
                                    onSaveGreetingAndPresentation(
                                        personalization.greetingEnabled,
                                        personalization.greetingTemplate,
                                        fmt,
                                        personalization.showDailyQuoteOnDashboard,
                                        personalization.compactDashboardMode,
                                        personalization.showMetricSummaryOnDashboard
                                    )
                                }
                            )
                            Column {
                                Text(fmt.label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                Text(
                                    text = DateTimeUtils.formatDateByPattern(today, fmt),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
                    Text("Padrão de horário: 24 horas (00:00–23:59)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                }
            }

            item { SectionHeader(title = "Moeda e financeiro") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Moeda: BRL (R$)", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text(
                                text = "Saldo informado: ${DateTimeUtils.formatBrl(settings.declaredBalanceCents)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary
                            )
                        }
                        NexusSecondaryButton(
                            text = "Ajustar saldo",
                            onClick = onEditDeclaredBalance
                        )
                    }
                }
            }

            item { SectionHeader(title = "Notificações e Briefing") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text(
                        text = if (routineSettings.notificationsEnabled) {
                            "Notificações ativas · Briefing ${"%02d:%02d".format(routineSettings.morningBriefingHour, routineSettings.morningBriefingMinute)} · Revisão ${"%02d:%02d".format(routineSettings.nightReviewHour, routineSettings.nightReviewMinute)}"
                        } else {
                            "Notificações desativadas nas preferências locais"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexusSecondaryButton(
                            text = "Notificações",
                            onClick = { onOpenRoutineAssistant(2) },
                            modifier = Modifier.weight(1f)
                        )
                        NexusSecondaryButton(
                            text = "Briefing",
                            onClick = { onOpenRoutineAssistant(0) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { SectionHeader(title = "Widgets e Backup") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexusSecondaryButton(
                            text = "Widgets",
                            onClick = onOpenWidgets,
                            modifier = Modifier.weight(1f)
                        )
                        NexusSecondaryButton(
                            text = "Backup JSON",
                            onClick = onOpenBackup,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { SectionHeader(title = "Privacidade e armazenamento local") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Armazenamento 100% local e privado no dispositivo",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "O NEXUS funciona localmente sem nuvem, login ou rastreamento. Ocultar blocos ou detalhes do dashboard altera somente a exibição e nunca apaga registros reais.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Categorias", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    NexusSecondaryButton(
                        text = "Nova categoria",
                        onClick = { showCreateCategory = true }
                    )
                }
            }

            items(categories, key = { it.id }) { cat ->
                SettingsCategoryCard(
                    category = cat,
                    onEdit = { editingCategory = cat },
                    onDelete = { pendingDeleteCategory = cat }
                )
            }

            item { SectionHeader(title = "Dados e armazenamento") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text(
                        text = "Restaurar banco de dados de fábrica",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.danger
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Apaga todos os dados locais do aparelho (tarefas, compromissos, eventos, checklists, projetos, metas, financeiro, lembretes, séries recorrentes, frases, favoritos/alertas do Mercado e rastreamento local da NEXUS-INBOX) e recria a base inicial de fábrica.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Preserva: instalação do app, repositório remoto GitHub, token PAT criptografado e coordenadas configuradas da NEXUS-INBOX.",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.info
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        enabled = !factoryResetState.isResetting,
                        onClick = {
                            factoryResetAcknowledged = false
                            factoryResetDialogStep = 1
                        },
                        border = BorderStroke(1.dp, palette.danger),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (factoryResetState.isResetting) {
                                "Restaurando banco de fábrica..."
                            } else {
                                "Restaurar banco de dados de fábrica"
                            },
                            color = palette.danger
                        )
                    }
                }
            }

            item { SectionHeader(title = "Diagnóstico e versão") }
            item {
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "NEXUS ${BuildConfig.VERSION_NAME} (compilação ${BuildConfig.VERSION_CODE} · base v${NexusDatabase.DATABASE_VERSION})",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    NexusSecondaryButton(
                        text = "Abrir diagnóstico e logs",
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showCreateCategory || editingCategory != null) {
        CategoryEditDialog(
            category = editingCategory,
            onDismiss = {
                showCreateCategory = false
                editingCategory = null
            },
            onSave = { name, colorHex ->
                onSaveCategory(editingCategory?.id, name, colorHex)
                showCreateCategory = false
                editingCategory = null
            }
        )
    }

    pendingDeleteCategory?.let { cat ->
        ConfirmDangerDialog(
            title = "Excluir categoria?",
            message = "Deseja excluir a categoria \"${cat.name}\"? Itens vinculados permanecerão sem categoria.",
            confirmLabel = "Excluir categoria",
            onConfirm = {
                val targetId = cat.id
                pendingDeleteCategory = null
                onDeleteCategory(targetId)
            },
            onDismiss = { pendingDeleteCategory = null }
        )
    }

    FactoryResetDialogs(
        factoryResetStep = factoryResetDialogStep,
        factoryResetAcknowledged = factoryResetAcknowledged,
        factoryResetState = factoryResetState,
        onChangeStep = { factoryResetDialogStep = it },
        onChangeAcknowledged = { factoryResetAcknowledged = it },
        onLaunchPreResetBackup = {
            val timestamp = DateTimeUtils.formatDate(DateTimeUtils.nowEpochMillis())
                .replace("/", "-")
            preResetExportLauncher.launch("nexus-backup-pre-reset-$timestamp.json")
        },
        onTriggerFactoryReset = onTriggerFactoryReset,
        onDismissFactoryResetFeedback = onDismissFactoryResetFeedback
    )
}
