package com.nexus.app.ui.screens.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics

@Composable
fun MoreScreen(
    onOpenPlanning: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenMarket: () -> Unit = {},
    onOpenCustomizeDashboard: () -> Unit,
    onOpenQuoteLibrary: () -> Unit,
    onOpenRoutineAssistant: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenInboxBridge: () -> Unit = {},
    onOpenCrmLeads: () -> Unit = {},
    onOpenDiagnostics: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current

    val experienceEntries = listOf(
        Triple(Icons.Outlined.ContactPhone, "CRM & Leads", "Gerencie clientes, sincronize Google Sheets e acione WhatsApp ou ligação em 1 toque") to onOpenCrmLeads,
        Triple(Icons.Outlined.Flag, "Planejamento e Objetivos", "Objetivos pessoais, marcos, evolução e vínculo com tarefas e projetos") to onOpenPlanning,
        Triple(Icons.Outlined.DashboardCustomize, "Personalizar Dashboard", "Ative, oculte, reordene blocos e ajuste a tela inicial") to onOpenCustomizeDashboard,
        Triple(Icons.Outlined.FormatQuote, "Biblioteca de Frases", "Frases diárias personalizadas, rotação offline e importação") to onOpenQuoteLibrary,
        Triple(Icons.Outlined.NotificationsActive, "Assistente de Rotina e Notificações", "Briefing diário, revisão noturna, horário de silêncio e lembretes") to onOpenRoutineAssistant,
        Triple(Icons.Outlined.Widgets, "Widgets da Tela Inicial", "Adicione, configure e sincronize os 9 widgets do NOTYR na tela do aparelho") to onOpenWidgets
    )
    val dataEntries = listOf(
        Triple(Icons.Outlined.Search, "Pesquisa global", "Encontre tarefas, objetivos, projetos, eventos, compromissos e finanças") to onOpenSearch,
        Triple(Icons.Outlined.Backup, "Backup e Restauração", "Exporte ou restaure seus dados e configurações em um arquivo de segurança") to onOpenBackup,
        Triple(Icons.Outlined.CloudDownload, "NEXUS-INBOX (Ponte ChatGPT)", "Revise atualizações enviadas pelo ChatGPT, valide a prévia e acompanhe o histórico") to onOpenInboxBridge
    )
    val systemEntries = listOf(
        Triple(Icons.Outlined.Settings, "Configurações", "Aparência, saudação, formato de data, categorias e preferências do app") to onOpenSettings,
        Triple(Icons.Outlined.BugReport, "Diagnóstico", "Verifique a integridade do aplicativo, resumo dos registros e histórico de eventos") to onOpenDiagnostics
    )
    val sections = listOf(
        "Experiência e Personalização" to experienceEntries,
        "Dados e Integrações" to dataEntries,
        "Sistema e Suporte" to systemEntries
    )

    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) {
            TopSubScreenBar(title = "Mais", onBack = onBack)
        }
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nexusSafeHorizontalInsets(),
            contentAlignment = Alignment.TopCenter
        ) {
            val metrics = rememberNexusLayoutMetrics(maxWidth, maxHeight)
            val isWide = metrics.useTwoColumnContent
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = metrics.listMaxWidth)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 16.dp,
                    bottom = if (onBack != null) 28.dp else metrics.dockBottomClearance
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (onBack == null) {
                    item {
                        Text(
                            text = "Mais",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                sections.forEach { (sectionTitle, entries) ->
                    item(key = "more_hdr_$sectionTitle") {
                        SectionHeader(title = sectionTitle)
                    }
                    if (!isWide) {
                        items(entries, key = { it.first.second }) { (meta, action) ->
                            MoreMenuItem(
                                icon = meta.first,
                                title = meta.second,
                                subtitle = meta.third,
                                onClick = action
                            )
                        }
                    } else {
                        items(
                            items = entries.chunked(2),
                            key = { pair -> "more_row_${pair.first().first.second}" }
                        ) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    MoreMenuItem(
                                        icon = pair[0].first.first,
                                        title = pair[0].first.second,
                                        subtitle = pair[0].first.third,
                                        onClick = pair[0].second
                                    )
                                }
                                if (pair.size > 1) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        MoreMenuItem(
                                            icon = pair[1].first.first,
                                            title = pair[1].first.second,
                                            subtitle = pair[1].first.third,
                                            onClick = pair[1].second
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = palette.highlight)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textSecondary
            )
        }
    }
}
