package com.nexus.app.ui.screens.crm

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.crm.NOTYR_CRM_STATUSES
import com.nexus.app.data.crm.NotyrCrmLead
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.crm.NotyrPhoneLinks
import com.nexus.app.data.crm.NotyrSheetsCsvParser
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.screens.more.TopSubScreenBar
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics
import kotlinx.coroutines.launch

@Composable
fun NotyrCrmScreen(
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalNexusPalette.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(context) {
        NotyrCrmStore.init(context)
    }

    val crmState by NotyrCrmStore.state.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("Todos") }
    var showSyncPanel by remember { mutableStateOf(crmState.leads.isEmpty()) }
    var sheetUrlInput by remember(crmState.spreadsheetUrl) { mutableStateOf(crmState.spreadsheetUrl) }
    var sheetGidInput by remember(crmState.spreadsheetGid) { mutableStateOf(crmState.spreadsheetGid) }
    var isSyncing by remember { mutableStateOf(false) }

    var editingLead by remember { mutableStateOf<NotyrCrmLead?>(null) }
    var showLeadEditor by remember { mutableStateOf(false) }
    var showSaveTabDialog by remember { mutableStateOf(false) }
    var newTabLabel by remember { mutableStateOf("") }

    val statusOptions = remember(crmState.leads) {
        val dynamic = crmState.leads.map { it.status.trim() }.filter { it.isNotEmpty() }.distinct()
        listOf("Todos") + (NOTYR_CRM_STATUSES + dynamic).distinct()
    }

    val filteredLeads = remember(crmState.leads, searchQuery, selectedStatusFilter) {
        val q = searchQuery.trim().lowercase()
        crmState.leads.filter { lead ->
            val matchesStatus = selectedStatusFilter == "Todos" ||
                lead.status.equals(selectedStatusFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                lead.name.lowercase().contains(q) ||
                lead.company.lowercase().contains(q) ||
                lead.phone.lowercase().contains(q) ||
                lead.nextStep.lowercase().contains(q) ||
                lead.notes.lowercase().contains(q)
            matchesStatus && matchesQuery
        }
    }

    val activeCount = remember(crmState.leads) {
        crmState.leads.count {
            !it.status.equals("Fechado", ignoreCase = true) &&
                !it.status.equals("Perdido", ignoreCase = true)
        }
    }

    fun openWhatsApp(lead: NotyrCrmLead) {
        val url = NotyrPhoneLinks.buildWhatsAppUrl(lead.phone)
        if (url == null) {
            onNotify("Número de WhatsApp inválido para ${lead.name}.")
            return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            onNotify("Não foi possível abrir o WhatsApp neste aparelho.")
        }
    }

    fun openPhoneDialer(lead: NotyrCrmLead) {
        val dialUri = NotyrPhoneLinks.buildDialUri(lead.phone)
        if (dialUri == null) {
            onNotify("Número de telefone inválido para ${lead.name}.")
            return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(dialUri)))
        } catch (_: ActivityNotFoundException) {
            onNotify("Discador do telefone indisponível neste aparelho.")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopSubScreenBar(title = "CRM & Leads", onBack = onBack)

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nexusSafeHorizontalInsets(),
            contentAlignment = Alignment.TopCenter
        ) {
            val metrics = rememberNexusLayoutMetrics(maxWidth, maxHeight)
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = metrics.listMaxWidth)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 14.dp,
                    bottom = 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "crm_header_card") {
                    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Carteira de Leads",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                val syncInfo = crmState.lastSyncedAt?.let {
                                    "Última sync: ${DateTimeUtils.formatDateTime(it)}"
                                } ?: "Armazenamento local offline-first"
                                Text(
                                    text = "${crmState.leads.size} total · $activeCount ativo(s) · $syncInfo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NexusPrimaryButton(
                                text = "Novo lead",
                                leadingIcon = Icons.Outlined.Add,
                                onClick = {
                                    editingLead = null
                                    showLeadEditor = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                            NexusSecondaryButton(
                                text = if (showSyncPanel) "Ocultar Sheets" else "Google Sheets",
                                leadingIcon = Icons.Outlined.CloudSync,
                                onClick = { showSyncPanel = !showSyncPanel },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (showSyncPanel) {
                            Spacer(modifier = Modifier.height(12.dp))
                            NexusTextField(
                                value = sheetUrlInput,
                                onValueChange = { sheetUrlInput = it },
                                label = "Link da planilha Google Sheets",
                                placeholder = "https://docs.google.com/spreadsheets/d/..."
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            NexusTextField(
                                value = sheetGidInput,
                                onValueChange = { sheetGidInput = it.filter(Char::isDigit) },
                                label = "GID da aba (opcional)",
                                placeholder = "Ex.: 0 ou 123456789",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            if (crmState.savedTabs.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Abas salvas (toque para trocar e sincronizar):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    crmState.savedTabs.forEach { tab ->
                                        val isCurrentTab = sheetGidInput == tab.gid
                                        NexusGlassPill(
                                            selected = isCurrentTab,
                                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                                            onClick = {
                                                sheetGidInput = tab.gid
                                                if (sheetUrlInput.isNotBlank() && !isSyncing) {
                                                    isSyncing = true
                                                    scope.launch {
                                                        val result = NotyrCrmStore.syncFromGoogleSheetsCsv(
                                                            spreadsheetUrl = sheetUrlInput,
                                                            gidOverride = tab.gid,
                                                            tabLabelOverride = tab.label
                                                        )
                                                        isSyncing = false
                                                        result.onSuccess { count ->
                                                            onNotify("${tab.label}: $count lead(s) sincronizado(s).")
                                                        }.onFailure { err ->
                                                            onNotify(err.message ?: "Não foi possível sincronizar a aba.")
                                                        }
                                                    }
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isCurrentTab) palette.background else palette.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Dica: no Google Sheets, libere 'Qualquer pessoa com o link (Leitor)' para puxar leads direto no celular. Contatos criados manualmente no NOTYR são preservados.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NexusPrimaryButton(
                                    text = if (isSyncing) "Sincronizando..." else "Sincronizar agora",
                                    enabled = sheetUrlInput.isNotBlank() && !isSyncing,
                                    onClick = {
                                        isSyncing = true
                                        scope.launch {
                                            val result = NotyrCrmStore.syncFromGoogleSheetsCsv(
                                                spreadsheetUrl = sheetUrlInput,
                                                gidOverride = sheetGidInput
                                            )
                                            isSyncing = false
                                            result.onSuccess { count ->
                                                onNotify("$count lead(s) sincronizado(s) da planilha.")
                                            }.onFailure { err ->
                                                onNotify(err.message ?: "Não foi possível sincronizar a planilha.")
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                val effectiveGid = sheetGidInput.trim().ifEmpty {
                                    NotyrSheetsCsvParser.extractGid(sheetUrlInput).orEmpty()
                                }
                                if (effectiveGid.isNotEmpty()) {
                                    NexusSecondaryButton(
                                        text = "Salvar aba",
                                        onClick = {
                                            newTabLabel = crmState.savedTabs.firstOrNull { it.gid == effectiveGid }?.label.orEmpty()
                                            showSaveTabDialog = true
                                        }
                                    )
                                }
                                val openUrl = NotyrSheetsCsvParser.buildSpreadsheetOpenUrl(sheetUrlInput, sheetGidInput)
                                if (openUrl != null) {
                                    NexusSecondaryButton(
                                        text = "Abrir",
                                        leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(openUrl)))
                                            }.onFailure {
                                                onNotify("Não foi possível abrir o link no navegador.")
                                            }
                                        }
                                    )
                                }
                            }
                            if (isSyncing) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.accentNeon
                                    )
                                    Text(
                                        text = "Baixando leads da planilha...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "crm_search_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexusTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = "Buscar lead, empresa ou telefone",
                            placeholder = "Ex.: clínica, João, 11 99999..."
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            statusOptions.forEach { st ->
                                val selected = st == selectedStatusFilter
                                NexusGlassPill(
                                    selected = selected,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                    onClick = { selectedStatusFilter = st }
                                ) {
                                    Text(
                                        text = st,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) palette.background else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredLeads.isEmpty()) {
                    item(key = "crm_empty") {
                        NexusCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PersonSearch,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = if (crmState.leads.isEmpty()) {
                                            "Nenhum lead cadastrado ainda"
                                        } else {
                                            "Nenhum lead corresponde ao filtro"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = if (crmState.leads.isEmpty()) {
                                            "Toque em 'Novo lead' ou conecte sua planilha do Google Sheets acima."
                                        } else {
                                            "Limpe a busca ou troque o status selecionado."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(filteredLeads, key = { it.id }) { lead ->
                        NotyrCrmLeadCard(
                            lead = lead,
                            onWhatsApp = { openWhatsApp(lead) },
                            onCall = { openPhoneDialer(lead) },
                            onCycleStatus = {
                                val currentIdx = NOTYR_CRM_STATUSES.indexOfFirst {
                                    it.equals(lead.status, ignoreCase = true)
                                }
                                val nextStatus = NOTYR_CRM_STATUSES[(currentIdx + 1) % NOTYR_CRM_STATUSES.size]
                                NotyrCrmStore.updateLeadStatus(lead.id, nextStatus)
                                onNotify("${lead.name} movido para $nextStatus")
                            },
                            onEdit = {
                                editingLead = lead
                                showLeadEditor = true
                            }
                        )
                    }
                }
            }
        }
    }

    if (showLeadEditor) {
        NotyrCrmLeadEditorDialog(
            existing = editingLead,
            onDismiss = { showLeadEditor = false },
            onSave = { saved ->
                NotyrCrmStore.upsertLead(saved)
                showLeadEditor = false
                onNotify("Lead '${saved.name}' salvo.")
            },
            onDelete = { leadId ->
                NotyrCrmStore.deleteLead(leadId)
                showLeadEditor = false
                onNotify("Lead removido.")
            }
        )
    }

    if (showSaveTabDialog) {
        val targetGid = sheetGidInput.trim().ifEmpty {
            NotyrSheetsCsvParser.extractGid(sheetUrlInput).orEmpty()
        }
        NexusDialog(
            title = "Salvar aba do Sheets",
            subtitle = "GID $targetGid — salve para alternar entre abas da planilha em 1 toque.",
            onDismiss = { showSaveTabDialog = false },
            confirmLabel = "Salvar",
            onConfirm = {
                val clean = newTabLabel.trim()
                if (clean.isNotEmpty() && targetGid.isNotEmpty()) {
                    NotyrCrmStore.saveSheetTab(clean, targetGid)
                    showSaveTabDialog = false
                    onNotify("Aba '$clean' salva no CRM.")
                }
            }
        ) {
            NexusTextField(
                value = newTabLabel,
                onValueChange = { newTabLabel = it },
                label = "Nome da aba",
                placeholder = "Ex.: Leads SP, Sites SGS, Follow-up"
            )
            if (crmState.savedTabs.any { it.gid == targetGid }) {
                NexusSecondaryButton(
                    text = "Remover aba salva",
                    leadingIcon = Icons.Outlined.DeleteOutline,
                    onClick = {
                        NotyrCrmStore.removeSheetTab(targetGid)
                        showSaveTabDialog = false
                        onNotify("Aba removida dos atalhos.")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun NotyrCrmLeadCard(
    lead: NotyrCrmLead,
    onWhatsApp: () -> Unit,
    onCall: () -> Unit,
    onCycleStatus: () -> Unit,
    onEdit: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val hasValidPhone = remember(lead.phone) { NotyrPhoneLinks.buildDialUri(lead.phone) != null }
    val hasValidWhatsApp = remember(lead.phone) { NotyrPhoneLinks.buildWhatsAppUrl(lead.phone) != null }
    val formattedPhone = remember(lead.phone) { NotyrPhoneLinks.formatDisplayPhone(lead.phone) }

    val statusColor = when (lead.status.lowercase()) {
        "fechado" -> palette.positive
        "perdido" -> palette.danger
        "proposta" -> palette.info
        "aguardando" -> palette.warning
        else -> palette.highlight
    }

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lead.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (lead.company.isNotBlank()) {
                    Text(
                        text = lead.company,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onCycleStatus,
                shape = RoundedCornerShape(10.dp),
                color = statusColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = lead.status.ifBlank { "Novo" },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Editar lead",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (formattedPhone.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formattedPhone,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textPrimary
            )
        }

        if (lead.nextStep.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Próximo passo: ${lead.nextStep}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.info
            )
        }

        if (lead.notes.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lead.notes,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (hasValidPhone || hasValidWhatsApp) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasValidWhatsApp) {
                    Surface(
                        onClick = onWhatsApp,
                        shape = RoundedCornerShape(12.dp),
                        color = palette.positive.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, palette.positive.copy(alpha = 0.50f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Chat,
                                contentDescription = "Mensagem no WhatsApp",
                                tint = palette.positive,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "WhatsApp",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.positive
                            )
                        }
                    }
                }
                if (hasValidPhone) {
                    Surface(
                        onClick = onCall,
                        shape = RoundedCornerShape(12.dp),
                        color = palette.info.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, palette.info.copy(alpha = 0.50f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Call,
                                contentDescription = "Ligar no telefone",
                                tint = palette.info,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ligar",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.info
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotyrCrmLeadEditorDialog(
    existing: NotyrCrmLead?,
    onDismiss: () -> Unit,
    onSave: (NotyrCrmLead) -> Unit,
    onDelete: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var company by remember(existing?.id) { mutableStateOf(existing?.company.orEmpty()) }
    var phone by remember(existing?.id) { mutableStateOf(existing?.phone.orEmpty()) }
    var status by remember(existing?.id) { mutableStateOf(existing?.status?.ifBlank { "Novo" } ?: "Novo") }
    var nextStep by remember(existing?.id) { mutableStateOf(existing?.nextStep.orEmpty()) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var nameError by remember { mutableStateOf<String?>(null) }

    NexusDialog(
        title = if (existing == null) "Novo lead" else "Editar lead",
        onDismiss = onDismiss,
        confirmLabel = "Salvar",
        onConfirm = {
            if (name.isBlank()) {
                nameError = "Informe o nome do lead."
            } else {
                onSave(
                    (existing ?: NotyrCrmLead(name = name.trim())).copy(
                        name = name.trim(),
                        company = company.trim(),
                        phone = phone.trim(),
                        status = status,
                        nextStep = nextStep.trim(),
                        notes = notes.trim()
                    )
                )
            }
        }
    ) {
        NexusTextField(
            value = name,
            onValueChange = {
                name = it
                nameError = null
            },
            label = "Nome *",
            errorText = nameError
        )
        NexusTextField(
            value = company,
            onValueChange = { company = it },
            label = "Empresa / Negócio"
        )
        NexusTextField(
            value = phone,
            onValueChange = { phone = it },
            label = "WhatsApp / Telefone (com DDD)",
            placeholder = "(11) 99999-8888",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NOTYR_CRM_STATUSES.forEach { st ->
                val selected = st.equals(status, ignoreCase = true)
                NexusGlassPill(
                    selected = selected,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    onClick = { status = st }
                ) {
                    Text(
                        text = st,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) palette.background else palette.textPrimary
                    )
                }
            }
        }
        NexusTextField(
            value = nextStep,
            onValueChange = { nextStep = it },
            label = "Próximo passo",
            placeholder = "Ex.: Enviar proposta na sexta"
        )
        NexusTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Observações",
            singleLine = false
        )
        if (existing != null) {
            NexusSecondaryButton(
                text = "Remover lead",
                leadingIcon = Icons.Outlined.DeleteOutline,
                onClick = { onDelete(existing.id) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
