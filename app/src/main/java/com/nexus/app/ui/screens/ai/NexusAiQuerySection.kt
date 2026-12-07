package com.nexus.app.ui.screens.ai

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
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.nexus.app.data.ai.AiDiscretionConfig
import com.nexus.app.data.ai.AiQueryAnswer
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun AiDiscretionShieldCard(
    config: AiDiscretionConfig,
    categories: List<CategoryEntity>,
    onUpdateConfig: (AiDiscretionConfig) -> Unit
) {
    val palette = LocalNexusPalette.current
    var expanded by remember { mutableStateOf(false) }
    var keywordsDraft by remember(config.sensitiveKeywords) {
        mutableStateOf(config.sensitiveKeywords.joinToString(", "))
    }

    NexusGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = null,
                tint = if (config.discreetModeEnabled) palette.accentNeon else palette.positive,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (config.discreetModeEnabled) {
                        "Modo Discreto ATIVO"
                    } else {
                        "Escudo de Discrição ativo"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Text(
                    text = if (config.discreetModeEnabled) {
                        "Todos os títulos saem mascarados (ex.: Compromisso privado)"
                    } else {
                        "Apenas o recorte pedido é lido · ${config.sensitiveKeywords.size} termo(s) sensível(is) protegido(s)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            Switch(
                checked = config.discreetModeEnabled,
                onCheckedChange = { enabled ->
                    onUpdateConfig(config.copy(discreetModeEnabled = enabled))
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (expanded) "Ocultar regras" else "Regras do Escudo",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        if (expanded) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = keywordsDraft,
                onValueChange = { keywordsDraft = it },
                singleLine = false,
                minLines = 2,
                maxLines = 3,
                label = { Text("Palavras sensíveis (separadas por vírgula)", style = MaterialTheme.typography.labelSmall) },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                NexusGlassPill(
                    selected = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                    onClick = {
                        val parsed = keywordsDraft.split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        onUpdateConfig(config.copy(sensitiveKeywords = parsed))
                    }
                ) {
                    Text(
                        text = "Salvar termos",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.background
                    )
                }
            }

            if (categories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Categorias sempre mascaradas antes do envio:",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.distinctBy { it.name.lowercase() }.take(20).forEach { cat ->
                        val isMarked = config.sensitiveCategoryNames.any { it.equals(cat.name, ignoreCase = true) }
                        NexusGlassPill(
                            selected = isMarked,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            onClick = {
                                val next = if (isMarked) {
                                    config.sensitiveCategoryNames.filterNot { it.equals(cat.name, ignoreCase = true) }
                                } else {
                                    config.sensitiveCategoryNames + cat.name
                                }
                                onUpdateConfig(config.copy(sensitiveCategoryNames = next))
                            }
                        ) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMarked) palette.background else palette.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiFormattedMarkdownText(text: String) {
    val palette = LocalNexusPalette.current
    val lines = remember(text) { text.lines() }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    Spacer(modifier = Modifier.height(4.dp))
                }
                trimmed.startsWith("#") -> {
                    val headingText = trimmed.trimStart('#').trim()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = parseInlineMarkdown(
                            text = headingText,
                            boldColor = palette.highlight,
                            italicColor = palette.textSecondary,
                            codeColor = palette.info
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.highlight
                    )
                }
                trimmed.startsWith("* ") || trimmed.startsWith("- ") || trimmed.startsWith("• ") -> {
                    val bulletContent = trimmed.drop(2).trim()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accentNeon
                        )
                        Text(
                            text = parseInlineMarkdown(
                                text = bulletContent,
                                boldColor = palette.highlight,
                                italicColor = palette.textSecondary,
                                codeColor = palette.info
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(
                            text = trimmed,
                            boldColor = palette.highlight,
                            italicColor = palette.textSecondary,
                            codeColor = palette.info
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(
    text: String,
    boldColor: Color,
    italicColor: Color,
    codeColor: Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = boldColor)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '*' -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = italicColor)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = codeColor)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}

@Composable
internal fun AiPrivateQueryAnswerCard(answer: AiQueryAnswer) {
    val palette = LocalNexusPalette.current

    NexusGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Resposta privada",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            NexusGlassPill(
                selected = false,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = answer.modelUsed,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        AiFormattedMarkdownText(text = answer.answerText)

        if (answer.executedTools.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Recorte consultado localmente:",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                answer.executedTools.forEach { badge ->
                    NexusGlassPill(
                        selected = false,
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = badge.summaryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        if (answer.maskedItemsCount > 0 || answer.discreetModeWasActive) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PrivacyTip,
                    contentDescription = null,
                    tint = palette.positive,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (answer.maskedItemsCount > 0) {
                        "Escudo ativo: ${answer.maskedItemsCount} item(ns) mascarado(s) localmente antes do envio."
                    } else {
                        "Modo Discreto ativo nesta consulta."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.positive
                )
            }
        }
    }
}

@Composable
private fun AiFormattedMarkdownText(text: String) {
    val palette = LocalNexusPalette.current
    val lines = remember(text) { text.lines() }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    Spacer(modifier = Modifier.height(4.dp))
                }
                trimmed.startsWith("#") -> {
                    val headingText = trimmed.trimStart('#').trim()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = parseInlineMarkdown(
                            text = headingText,
                            boldColor = palette.highlight,
                            italicColor = palette.textSecondary,
                            codeColor = palette.info
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.highlight
                    )
                }
                trimmed.startsWith("* ") || trimmed.startsWith("- ") || trimmed.startsWith("• ") -> {
                    val bulletContent = trimmed.drop(2).trim()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accentNeon
                        )
                        Text(
                            text = parseInlineMarkdown(
                                text = bulletContent,
                                boldColor = palette.highlight,
                                italicColor = palette.textSecondary,
                                codeColor = palette.info
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(
                            text = trimmed,
                            boldColor = palette.highlight,
                            italicColor = palette.textSecondary,
                            codeColor = palette.info
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(
    text: String,
    boldColor: Color,
    italicColor: Color,
    codeColor: Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = boldColor)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '*' -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = italicColor)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = codeColor)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}
