package com.nexus.app.ui.screens.more

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.ui.FactoryResetUiState
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun FactoryResetDialogs(
    factoryResetStep: Int,
    factoryResetAcknowledged: Boolean,
    factoryResetState: FactoryResetUiState,
    onChangeStep: (Int) -> Unit,
    onChangeAcknowledged: (Boolean) -> Unit,
    onLaunchPreResetBackup: () -> Unit,
    onTriggerFactoryReset: () -> Unit,
    onDismissFactoryResetFeedback: () -> Unit
) {
    val palette = LocalNexusPalette.current

    if (factoryResetStep == 1) {
        NexusDialog(
            title = "Restaurar banco de fábrica?",
            onDismiss = { onChangeStep(0) },
            icon = Icons.Outlined.WarningAmber,
            iconTint = palette.danger,
            confirmLabel = "Continuar",
            isDestructive = true,
            onConfirm = {
                onChangeAcknowledged(false)
                onChangeStep(2)
            }
        ) {
            Text(
                text = "Esta operação apaga todos os registros locais do aplicativo, cancela lembretes agendados, limpa favoritos e alertas do Mercado e zera o histórico local da NEXUS-INBOX.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary
            )
            Text(
                text = "As configurações padrão iniciais serão recriadas. Suas credenciais (token GitHub PAT) e coordenadas da NEXUS-INBOX serão mantidas.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            NexusSecondaryButton(
                text = "Fazer backup JSON antes",
                onClick = onLaunchPreResetBackup,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (factoryResetStep == 2) {
        NexusDialog(
            title = "Confirmação final e irreversível",
            onDismiss = { onChangeStep(0) },
            icon = Icons.Outlined.WarningAmber,
            iconTint = palette.danger,
            confirmLabel = "APAGAR E RESTAURAR",
            confirmEnabled = factoryResetAcknowledged && !factoryResetState.isResetting,
            isDestructive = true,
            onConfirm = {
                onChangeStep(0)
                onChangeAcknowledged(false)
                onTriggerFactoryReset()
            }
        ) {
            Text(
                text = "Todos os registros locais não exportados serão perdidos permanentemente.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onChangeAcknowledged(!factoryResetAcknowledged) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onChangeAcknowledged(!factoryResetAcknowledged) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (factoryResetAcknowledged) {
                            Icons.Outlined.CheckCircle
                        } else {
                            Icons.Outlined.RadioButtonUnchecked
                        },
                        contentDescription = "Confirmar exclusão total",
                        tint = if (factoryResetAcknowledged) palette.danger else palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Entendo que os dados locais serão apagados e o banco será reiniciado do zero.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
        }
    }

    if (factoryResetState.isResetting) {
        val shape = RoundedCornerShape(24.dp)
        val fillBrush = remember(palette.isDark) {
            if (palette.isDark) {
                Brush.verticalGradient(listOf(Color(0xFF19191F), Color(0xFF0D0D11)))
            } else {
                Brush.verticalGradient(listOf(Color(0xFFF7F8FA), Color(0xFFE7EAEE)))
            }
        }
        val borderBrush = remember(palette.isDark, palette.border) {
            if (palette.isDark) {
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f)))
            } else {
                Brush.linearGradient(listOf(palette.border, palette.border))
            }
        }
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .clip(shape)
                        .background(fillBrush, shape)
                        .border(BorderStroke(1.dp, borderBrush), shape)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Restaurando banco de fábrica",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = palette.highlight)
                        Text(
                            text = "Limpando registros e recriando dados iniciais...",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }

    factoryResetState.lastSummary?.let { summary ->
        NexusDialog(
            title = "Banco restaurado de fábrica",
            onDismiss = onDismissFactoryResetFeedback,
            icon = Icons.Outlined.CheckCircle,
            iconTint = palette.positive,
            dismissLabel = null,
            confirmLabel = "Entendi",
            onConfirm = onDismissFactoryResetFeedback
        ) {
            Text(
                text = "Registros apagados: ${summary.deletedRowsTotal}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary
            )
            Text(
                text = "Lembretes cancelados: ${summary.cancelledRemindersCount}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary
            )
            Text(
                text = "Mercado limpo: ${summary.clearedMarketFavoritesCount} favorito(s), ${summary.clearedMarketAlertsCount} alerta(s) e caches",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary
            )
            Text(
                text = "Categorias iniciais restauradas: ${summary.restoredDefaultCategoriesCount}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary
            )
            Text(
                text = if (summary.preservedCredentials && summary.preservedInboxConfig) {
                    "Credenciais GitHub PAT e coordenadas NEXUS-INBOX preservadas."
                } else {
                    "Rastreamento local da NEXUS-INBOX limpo."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.info
            )
        }
    }

    factoryResetState.lastError?.let { errorMsg ->
        NexusDialog(
            title = "Falha na restauração de fábrica",
            onDismiss = onDismissFactoryResetFeedback,
            icon = Icons.Outlined.ErrorOutline,
            iconTint = palette.danger,
            dismissLabel = null,
            confirmLabel = "Fechar",
            isDestructive = true,
            onConfirm = onDismissFactoryResetFeedback
        ) {
            Text(
                text = "A restauração falhou e a operação foi revertida para preservar os dados anteriores.\n\nDetalhe: $errorMsg",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary
            )
        }
    }
}

@Composable
internal fun CategoryEditDialog(
    category: CategoryEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, colorHex: String) -> Unit
) {
    val palette = LocalNexusPalette.current
    var name by remember(category?.id) { mutableStateOf(category?.name ?: "") }
    val presetColors = listOf("#4C8BF5", "#34C759", "#E5A000", "#E5484D", "#9A9A9A", "#F2F2F2")
    var selectedHex by remember(category?.id) { mutableStateOf(category?.colorHex ?: presetColors.first()) }
    var nameError by remember { mutableStateOf(false) }

    NexusDialog(
        title = if (category == null) "Nova categoria" else "Editar categoria",
        onDismiss = onDismiss,
        confirmLabel = "Salvar",
        onConfirm = {
            if (name.isBlank()) {
                nameError = true
            } else {
                onSave(name.trim(), selectedHex)
            }
        }
    ) {
        NexusTextField(
            value = name,
            onValueChange = {
                name = it
                if (it.isNotBlank()) nameError = false
            },
            label = "Nome *",
            errorText = if (nameError) "Informe o nome da categoria." else null,
            singleLine = true
        )
        Text("Cor discreta", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presetColors.forEach { hex ->
                val color = parseHexColorOrDefault(hex, palette.textSecondary)
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { selectedHex = hex },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 32.dp else 24.dp)
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (isSelected) {
                                    Modifier.border(2.dp, palette.highlight, CircleShape)
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Cor selecionada",
                                tint = if (hex.equals("#F2F2F2", ignoreCase = true)) Color.Black else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
