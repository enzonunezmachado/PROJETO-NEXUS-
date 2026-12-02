package com.nexus.app.ui.screens.ai

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.app.data.ai.AiPersonalMemory
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette

/**
 * Bolinha pequenininha e discreta com "?" para abrir o guia prático de como estruturar
 * múltiplos itens sem confundir Tarefa, Compromisso, Evento e Financeiro.
 */
@Composable
internal fun AiGuideHelpDotButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Ajuda: como estruturar itens corretamente" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(19.dp)
                .clip(CircleShape)
                .background(palette.surfaceElevated.copy(alpha = 0.85f))
                .border(1.dp, palette.border.copy(alpha = 0.9f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "?",
                fontSize = 11.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
internal fun AiInputGuideDialog(
    onDismiss: () -> Unit,
    onInsertMultiItemExample: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val multiExample = remember {
        """
        Tarefa: revisar apresentação até sexta (slides, revisar números, enviar PDF) prioridade alta
        Compromisso: dentista amanhã das 14h às 15h30 na Av. Paulista, 1000
        Evento: aniversário do Lucas sábado às 20h no Outback (levar presente)
        Gasto: R$ 84,50 no mercado hoje no Nubank
        """.trimIndent()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF141418) else palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        title = {
            Text(
                text = "Como escrever sem misturar tipos",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Cada tipo tem um papel diferente no NEXUS. Para lançar vários itens de uma vez (online ou offline), coloque 1 por linha ou separe com ponto e vírgula (;).",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                GuideDomainItem(
                    badge = "Tarefa:",
                    title = "Ação para concluir (sem precisar bloquear agenda)",
                    example = "Tarefa: enviar relatório até sexta (revisar dados, gerar PDF) prioridade alta",
                    accentColor = palette.accentNeon
                )
                GuideDomainItem(
                    badge = "Compromisso:",
                    title = "Horário marcado da rotina (reunião, médico, academia, aula)",
                    example = "Compromisso: dentista amanhã das 14h às 15h30 na Av. Paulista, 1000",
                    accentColor = palette.highlight
                )
                GuideDomainItem(
                    badge = "Evento:",
                    title = "Ocasião especial, social, lazer ou viagem (show, festa, jogo)",
                    example = "Evento: show dia 20/11 às 20h no Morumbi (levar ingresso)",
                    accentColor = palette.warning
                )
                GuideDomainItem(
                    badge = "Gasto: / Receita:",
                    title = "Dinheiro que saiu ou entrou (sempre com valor em R$)",
                    example = "Gasto: R$ 84,50 no mercado no Nubank · Receita: R$ 1.200 pix freela",
                    accentColor = palette.positive
                )

                HorizontalDivider(color = palette.border.copy(alpha = 0.5f))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Dicas rápidas",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "• Use parênteses (item 1, item 2) para subtarefas ou checklist.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "• Horários funcionam como \"às 14h\", \"14:30\" ou \"das 14h às 16h\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "• No modo offline, começar a linha com Tarefa:, Compromisso:, Evento:, Gasto: ou Receita: garante 100% de acerto.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = palette.textSecondary)
            }
        },
        confirmButton = {
            NexusGlassPill(
                selected = true,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                onClick = {
                    onInsertMultiItemExample(multiExample)
                    onDismiss()
                }
            ) {
                Text(
                    text = "Inserir exemplo",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.background
                )
            }
        }
    )
}

@Composable
private fun GuideDomainItem(
    badge: String,
    title: String,
    example: String,
    accentColor: Color
) {
    val palette = LocalNexusPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.75f))
            .border(1.dp, palette.border.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accentColor
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary
            )
        }
        Text(
            text = example,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}

@Composable
internal fun AiPersonalMemoryDialog(
    initialMemory: AiPersonalMemory,
    onDismiss: () -> Unit,
    onSave: (AiPersonalMemory) -> Unit,
    onNotify: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current

    var enabled by remember(initialMemory) { mutableStateOf(initialMemory.enabled) }
    var allowExternal by remember(initialMemory) { mutableStateOf(initialMemory.allowExternalAssistant) }
    var draftContent by remember(initialMemory) { mutableStateOf(initialMemory.content) }

    val lineCount = if (draftContent.isBlank()) 0 else draftContent.lines().size
    val limitColor = when {
        lineCount >= AiPersonalMemory.MAX_LINES -> palette.danger
        lineCount >= (AiPersonalMemory.MAX_LINES * 0.85).toInt() -> palette.warning
        else -> palette.positive
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.onSuccess { text ->
                if (text != null) {
                    val sanitized = AiPersonalMemory.sanitize(text)
                    val importedLines = if (sanitized.isBlank()) 0 else sanitized.lines().size
                    draftContent = sanitized
                    onNotify("Memória importada ($importedLines/${AiPersonalMemory.MAX_LINES} linhas).")
                }
            }.onFailure {
                onNotify("Não foi possível ler o arquivo selecionado.")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(draftContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onNotify("Memória pessoal exportada com sucesso.")
            }.onFailure {
                onNotify("Não foi possível exportar a memória pessoal.")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF141418) else palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Memória Pessoal da IA",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "$lineCount / ${AiPersonalMemory.MAX_LINES} linhas",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = limitColor
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Escreva ou importe um arquivo (.txt / .md) com apelidos de cartões, categorias preferidas, rotina e regras pessoais. Usado automaticamente nos modos Criar e Consultar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ativar memória no NEXUS IA",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Personaliza classificações e respostas do Gemini",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Liberar para Assistente externo",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Opcional: permite leitura via Hands-Free / AppFunctions",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Switch(checked = allowExternal, onCheckedChange = { allowExternal = it })
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("text/plain", "text/markdown", "text/*")) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.textPrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Importar .txt", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                    }
                    OutlinedButton(
                        onClick = { exportLauncher.launch("nexus_memoria_ia.txt") },
                        enabled = draftContent.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.textPrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Exportar", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            draftContent = if (draftContent.isBlank()) {
                                AiPersonalMemory.SAMPLE_TEMPLATE
                            } else {
                                AiPersonalMemory.sanitize("$draftContent\n\n${AiPersonalMemory.SAMPLE_TEMPLATE}")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.accentNeon)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Modelo pronto", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                    }
                    if (draftContent.isNotBlank()) {
                        OutlinedButton(
                            onClick = { draftContent = "" },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.danger)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Limpar", style = MaterialTheme.typography.labelSmall, color = palette.danger)
                        }
                    }
                }

                OutlinedTextField(
                    value = draftContent,
                    onValueChange = { incoming -> draftContent = AiPersonalMemory.sanitize(incoming) },
                    minLines = 6,
                    maxLines = 12,
                    placeholder = {
                        Text(
                            "Ex.: Cartão roxo = Nubank. Academia e dentista são sempre Compromissos. Shows e viagens são Eventos...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Não salve senhas, chaves ou dados bancários aqui. Este texto é enviado como contexto ao Gemini.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = palette.textSecondary)
            }
        },
        confirmButton = {
            NexusGlassPill(
                selected = true,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                onClick = {
                    onSave(
                        AiPersonalMemory(
                            enabled = enabled,
                            allowExternalAssistant = allowExternal,
                            content = AiPersonalMemory.sanitize(draftContent)
                        )
                    )
                    onDismiss()
                }
            ) {
                Text(
                    text = "Salvar memória",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.background
                )
            }
        }
    )
}
