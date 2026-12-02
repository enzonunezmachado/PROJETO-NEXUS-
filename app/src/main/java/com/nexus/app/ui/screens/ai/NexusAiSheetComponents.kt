package com.nexus.app.ui.screens.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.data.ai.AiConnectionTestResult
import com.nexus.app.data.ai.AiErrorKind
import com.nexus.app.data.ai.AiException
import com.nexus.app.data.ai.AiModelPreferences
import com.nexus.app.data.ai.AiPersonalMemory
import com.nexus.app.data.ai.NexusAiTabMode
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun AiApiKeyConfigCard(
    hasSavedKey: Boolean,
    maskedKey: String?,
    apiKeyDraft: String,
    modelPrefs: AiModelPreferences,
    isTestingConnection: Boolean,
    isRefreshingModels: Boolean,
    connectionTestResult: AiConnectionTestResult?,
    onDraftChange: (String) -> Unit,
    onSaveKey: () -> Unit,
    onClearKey: () -> Unit,
    onTestConnection: () -> Unit,
    onToggleAutoModel: (Boolean) -> Unit,
    onSelectModel: (String) -> Unit,
    onRefreshModels: () -> Unit
) {
    val palette = LocalNexusPalette.current
    var manualModelDraft by remember(modelPrefs.selectedModelId) {
        mutableStateOf(modelPrefs.selectedModelId)
    }

    NexusGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = palette.positive,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Chave Gemini API (criptografada no Android Keystore)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
        }
        if (hasSavedKey && !maskedKey.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Chave ativa: $maskedKey",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = apiKeyDraft,
            onValueChange = onDraftChange,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            placeholder = {
                Text(if (hasSavedKey) "Cole nova chave para substituir (AIza...)" else "Cole sua chave (AIza...)")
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
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onTestConnection,
                enabled = !isTestingConnection && (hasSavedKey || apiKeyDraft.isNotBlank()),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (isTestingConnection) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Testando...", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                } else {
                    Text("Testar conexão", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (hasSavedKey) {
                TextButton(onClick = onClearKey) {
                    Text("Remover", style = MaterialTheme.typography.labelSmall, color = palette.danger)
                }
            }
            NexusGlassPill(
                selected = true,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                onClick = onSaveKey
            ) {
                Text(
                    text = "Salvar",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.background
                )
            }
        }

        connectionTestResult?.let { result ->
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (result.success) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = if (result.success) palette.positive else palette.danger,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (result.success) palette.positive else palette.danger
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = palette.border.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(10.dp))

        // Seção de Seleção Dinâmica de Modelo Gemini
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = palette.accentNeon,
                    modifier = Modifier.size(15.dp)
                )
                Column {
                    Text(
                        text = "Modelo automático (Flash mais recente)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Em uso: ${modelPrefs.selectedModelId} · troca sozinho se der 404",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
            Switch(
                checked = modelPrefs.autoSelectFlash,
                onCheckedChange = onToggleAutoModel
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (modelPrefs.cachedModels.isNotEmpty()) {
                    "Modelos detectados na sua conta (${modelPrefs.cachedModels.size})"
                } else {
                    "Buscar modelos disponíveis na conta"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            TextButton(
                onClick = onRefreshModels,
                enabled = !isRefreshingModels && (hasSavedKey || apiKeyDraft.isNotBlank()),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                if (isRefreshingModels) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 2.dp,
                        color = palette.accentNeon
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Buscando...", style = MaterialTheme.typography.labelSmall, color = palette.accentNeon)
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Atualizar modelos",
                        tint = palette.accentNeon,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Atualizar lista", style = MaterialTheme.typography.labelSmall, color = palette.accentNeon)
                }
            }
        }

        if (modelPrefs.cachedModels.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                modelPrefs.cachedModels.take(12).forEach { model ->
                    val isSelected = model.id == modelPrefs.selectedModelId
                    NexusGlassPill(
                        selected = isSelected,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        onClick = { onSelectModel(model.id) }
                    ) {
                        Text(
                            text = model.id,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) palette.background else palette.textPrimary
                        )
                    }
                }
            }
        }

        if (!modelPrefs.autoSelectFlash) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = manualModelDraft,
                    onValueChange = { manualModelDraft = it },
                    singleLine = true,
                    label = { Text("ID do modelo manual", style = MaterialTheme.typography.labelSmall) },
                    placeholder = { Text("ex.: gemini-2.5-flash ou gemini-3-flash") },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                NexusGlassPill(
                    selected = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = {
                        val clean = manualModelDraft.trim()
                        if (clean.isNotEmpty()) onSelectModel(clean)
                    }
                ) {
                    Text(
                        text = "Usar",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.background
                    )
                }
            }
        }
    }
}

@Composable
internal fun AiApiErrorBanner(
    error: AiException,
    canUseOfflineFallback: Boolean,
    onOpenApiKeyConfig: () -> Unit,
    onRetryCloud: () -> Unit,
    onUseOfflineExplicitly: (() -> Unit)? = null
) {
    val palette = LocalNexusPalette.current
    NexusGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.danger.copy(alpha = 0.65f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = palette.danger,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Não foi possível concluir com o Gemini",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.danger
                )
                Text(
                    text = error.userMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (error.kind == AiErrorKind.INVALID_API_KEY || error.kind == AiErrorKind.MODEL_UNAVAILABLE) {
                OutlinedButton(
                    onClick = onOpenApiKeyConfig,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (error.kind == AiErrorKind.MODEL_UNAVAILABLE) "Ajustar modelo" else "Revisar chave",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textPrimary
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onRetryCloud,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Tentar novamente", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                }
            }
            if (canUseOfflineFallback && onUseOfflineExplicitly != null) {
                TextButton(onClick = onUseOfflineExplicitly) {
                    Text(
                        text = "Usar modo offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
internal fun AiExampleChip(label: String, onClick: () -> Unit) {
    val palette = LocalNexusPalette.current
    NexusGlassPill(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        onClick = onClick
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary
        )
    }
}

@Composable
internal fun AiExampleChipsRow(
    isSmartInputMode: Boolean,
    onSelectPrompt: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isSmartInputMode) {
            AiExampleChip("Tarefa + Subtarefas") {
                onSelectPrompt("Tarefa: finalizar relatório mensal até sexta (revisar planilhas, validar gráficos, enviar e-mail) prioridade alta")
            }
            AiExampleChip("Evento + Local") {
                onSelectPrompt("Evento: jantar de aniversário sexta às 20h no Outback Shopping Morumbi (levar presente)")
            }
            AiExampleChip("Gasto + Cartão") {
                onSelectPrompt("Gasto: R$ 84,50 no mercado hoje no cartão de crédito, categoria Alimentação")
            }
            AiExampleChip("Rotina Semanal") {
                onSelectPrompt("Compromisso: toda quinta 07h corrida no parque (aquecimento 10min, 5km leve, alongamento)")
            }
        } else {
            AiExampleChip("Gastos da semana") {
                onSelectPrompt("Quanto gastei essa semana e em quais categorias?")
            }
            AiExampleChip("Livres sexta") {
                onSelectPrompt("O que tenho livre na próxima sexta?")
            }
            AiExampleChip("Tarefas amanhã") {
                onSelectPrompt("Quais tarefas vencem amanhã ou estão atrasadas?")
            }
            AiExampleChip("Agenda de hoje") {
                onSelectPrompt("O que tenho na minha agenda hoje?")
            }
        }
    }
}

@Composable
internal fun AiSheetHeaderBar(
    hasSavedKey: Boolean,
    modelPrefs: AiModelPreferences,
    personalMemory: AiPersonalMemory,
    showApiKeyPanel: Boolean,
    onOpenMemory: () -> Unit,
    onToggleApiKeyPanel: () -> Unit
) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NexusGlassPill(selected = true, contentPadding = PaddingValues(8.dp)) {
            NexusGeminiSparkleIcon(size = 18.dp, tint = palette.background)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "NEXUS IA",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Text(
                text = if (hasSavedKey) {
                    val modeTag = if (modelPrefs.autoSelectFlash) "auto" else "manual"
                    "${modelPrefs.selectedModelId} ($modeTag)"
                } else {
                    "Modo offline · Configure sua chave"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        NexusGlassPill(
            selected = personalMemory.isActive,
            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
            onClick = onOpenMemory
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = "Memória pessoal da IA",
                tint = if (personalMemory.isActive) palette.background else palette.textPrimary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (personalMemory.isActive) "Memória (${personalMemory.lineCount}L)" else "Memória",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (personalMemory.isActive) palette.background else palette.textPrimary
            )
        }
        NexusGlassPill(
            selected = showApiKeyPanel || hasSavedKey,
            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
            onClick = onToggleApiKeyPanel
        ) {
            Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = "Configurar chave e modelo Gemini",
                tint = if (showApiKeyPanel || hasSavedKey) palette.background else palette.textPrimary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (hasSavedKey) "Chave" else "API Key",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (showApiKeyPanel || hasSavedKey) palette.background else palette.textPrimary
            )
        }
    }
}

@Composable
internal fun AiSheetModeTabs(
    activeMode: NexusAiTabMode,
    onSelectMode: (NexusAiTabMode) -> Unit
) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NexusAiTabMode.entries.forEach { mode ->
            val isSelected = activeMode == mode
            NexusGlassPill(
                selected = isSelected,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                onClick = { onSelectMode(mode) },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (mode == NexusAiTabMode.SMART_INPUT) "Criar (Entrada)" else "Consultar (Privado)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isSelected) palette.background else palette.textPrimary
                )
            }
        }
    }
}
