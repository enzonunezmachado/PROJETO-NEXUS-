package com.nexus.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.ai.GeminiApiKeyStore
import com.nexus.app.data.ai.GeminiSmartInputEngine
import com.nexus.app.data.ai.SmartInputPlan
import com.nexus.app.data.ai.SmartPlanSource
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.theme.LocalNexusPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiSmartInputSheet(
    onDismiss: () -> Unit,
    onCreateTaskManual: () -> Unit,
    onCreateAppointmentManual: () -> Unit,
    onCreateEventManual: () -> Unit,
    onConfirmPlan: (SmartInputPlan) -> Unit,
    onNotifyPlannedFeature: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var savedApiKey by remember { mutableStateOf(GeminiApiKeyStore.load(context)) }
    var apiKeyDraft by remember { mutableStateOf(savedApiKey) }
    var showApiKeyPanel by remember { mutableStateOf(false) }

    var promptText by remember { mutableStateOf("") }
    var isAnalyzing by remember { mutableStateOf(false) }
    var previewPlan by remember { mutableStateOf<SmartInputPlan?>(null) }

    val monochromeFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        containerColor = if (palette.isDark) Color(0xFF0E0E10) else palette.surface,
        contentColor = palette.textPrimary
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // Cabeçalho + botão de configuração de chave Gemini
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NexusGlassPill(
                    selected = true,
                    contentPadding = PaddingValues(8.dp)
                ) {
                    NexusGeminiSparkleIcon(size = 18.dp, tint = palette.background)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gemini Smart Input",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (savedApiKey.isNotBlank()) {
                            "Gemini 2.5 Flash conectado · Preview antes de salvar"
                        } else {
                            "Modo offline pronto · Configure sua chave para IA na nuvem"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                NexusGlassPill(
                    selected = showApiKeyPanel || savedApiKey.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    onClick = { showApiKeyPanel = !showApiKeyPanel }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = "Chave Gemini API",
                        tint = if (showApiKeyPanel || savedApiKey.isNotBlank()) palette.background else palette.textPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (savedApiKey.isNotBlank()) "Chave OK" else "API Key",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (showApiKeyPanel || savedApiKey.isNotBlank()) palette.background else palette.textPrimary
                    )
                }
            }

            // Painel recolhível para configurar chave Gemini localmente
            if (showApiKeyPanel) {
                NexusGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Text(
                        text = "Chave Gemini API (salva apenas neste aparelho)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        placeholder = { Text("AIza...") },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (savedApiKey.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    apiKeyDraft = ""
                                    savedApiKey = ""
                                    GeminiApiKeyStore.save(context, "")
                                    showApiKeyPanel = false
                                    onNotifyPlannedFeature("Chave Gemini removida. Modo offline ativo.")
                                }
                            ) {
                                Text("Limpar", color = palette.danger)
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        NexusGlassPill(
                            selected = true,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                            onClick = {
                                val trimmed = apiKeyDraft.trim()
                                savedApiKey = trimmed
                                GeminiApiKeyStore.save(context, trimmed)
                                showApiKeyPanel = false
                                onNotifyPlannedFeature(
                                    if (trimmed.isNotBlank()) "Chave Gemini salva localmente." else "Modo offline ativo."
                                )
                            }
                        ) {
                            Text(
                                text = "Salvar chave",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.background
                            )
                        }
                    }
                }
            }

            // Prompts de exemplo
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    onClick = {
                        promptText = "Segunda treino de peito (Supino Inclinado, Crucifixo, Elevação Lateral, Tríceps Corda), terça costas, quarta perna, corridinha recorrente toda quinta 07h."
                        previewPlan = null
                    }
                ) {
                    Text("Rotina de Treinos", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    onClick = {
                        promptText = "Domingo 12:30 almoço na casa da vó (levar sobremesa, passar na padaria)"
                        previewPlan = null
                    }
                ) {
                    Text("Almoço na Casa da Vó", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    onClick = {
                        promptText = "Terça 19h prova de compiladores (revisar slides 4 e 5, levar calculadora), gastei R$ 45,90 no mercado hoje"
                        previewPlan = null
                    }
                ) {
                    Text("Prova + Gasto", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                }
            }

            OutlinedTextField(
                value = promptText,
                onValueChange = {
                    promptText = it
                    if (previewPlan != null) previewPlan = null
                },
                minLines = 3,
                maxLines = 5,
                placeholder = { Text("Ex.: Segunda treino de peito, quinta corrida 07h, ou gastei R$ 45 no mercado") },
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Botão Estruturar com IA
            Button(
                onClick = {
                    if (isAnalyzing) return@Button
                    isAnalyzing = true
                    scope.launch {
                        val plan = GeminiSmartInputEngine.analyzePrompt(
                            prompt = promptText,
                            apiKey = savedApiKey,
                            today = DateTimeUtils.todayLocalDate(),
                            fetchCoverSuggestions = true
                        )
                        previewPlan = plan
                        isAnalyzing = false
                    }
                },
                enabled = !isAnalyzing && promptText.isNotBlank(),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.highlight,
                    contentColor = palette.background
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = palette.background
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Estruturando...", fontWeight = FontWeight.SemiBold)
                } else {
                    NexusGeminiSparkleIcon(size = 16.dp, tint = palette.background)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (previewPlan == null) "Estruturar com IA" else "Reanalisar texto",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Preview Editável Obrigatório antes de gravar no Room
            previewPlan?.let { plan ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PREVIEW · ${plan.source.label.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (plan.source == SmartPlanSource.GEMINI_FLASH) palette.positive else palette.textSecondary
                        )
                        Text(
                            text = "${plan.totalSelectedCount} selecionado(s)",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }

                    plan.notice?.let { notice ->
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }

                    if (plan.isEmpty) {
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Text(
                                text = "Nenhum item reconhecido. Tente detalhar dia, horário ou atividade.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    // Compromissos com checklist inline e recorrência
                    plan.appointments.forEach { appt ->
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        previewPlan = plan.copy(
                                            appointments = plan.appointments.map {
                                                if (it.id == appt.id) it.copy(selected = !it.selected) else it
                                            }
                                        )
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (appt.selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = "Selecionar",
                                        tint = if (appt.selected) palette.positive else palette.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "COMPROMISSO · ${appt.dateIso} · ${appt.startTime}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = palette.textSecondary
                                        )
                                        if (appt.recurrenceWeeklyDay != null) {
                                            Icon(
                                                imageVector = Icons.Outlined.Repeat,
                                                contentDescription = "Recorrente",
                                                tint = palette.highlight,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = appt.title,
                                        onValueChange = { nextTitle ->
                                            previewPlan = plan.copy(
                                                appointments = plan.appointments.map {
                                                    if (it.id == appt.id) it.copy(title = nextTitle) else it
                                                }
                                            )
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = palette.highlight.copy(alpha = 0.5f),
                                            unfocusedBorderColor = palette.border.copy(alpha = 0.5f),
                                            focusedTextColor = palette.textPrimary,
                                            unfocusedTextColor = palette.textPrimary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                    )
                                }
                            }
                            if (appt.checklist.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Checklist: ${appt.checklist.joinToString(" · ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Eventos com sugestão automática de capa P&B
                    plan.events.forEach { ev ->
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        previewPlan = plan.copy(
                                            events = plan.events.map {
                                                if (it.id == ev.id) it.copy(selected = !it.selected) else it
                                            }
                                        )
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (ev.selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = "Selecionar",
                                        tint = if (ev.selected) palette.positive else palette.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "EVENTO · ${ev.dateIso} · ${ev.startTime}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary
                                    )
                                    OutlinedTextField(
                                        value = ev.name,
                                        onValueChange = { nextName ->
                                            previewPlan = plan.copy(
                                                events = plan.events.map {
                                                    if (it.id == ev.id) it.copy(name = nextName) else it
                                                }
                                            )
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = palette.highlight.copy(alpha = 0.5f),
                                            unfocusedBorderColor = palette.border.copy(alpha = 0.5f),
                                            focusedTextColor = palette.textPrimary,
                                            unfocusedTextColor = palette.textPrimary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                    )
                                }
                            }

                            if (!ev.suggestedCoverUri.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black)
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(ev.suggestedCoverUri)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Capa sugerida",
                                        contentScale = ContentScale.Crop,
                                        colorFilter = if (ev.useMonochromeCover) monochromeFilter else null,
                                        modifier = Modifier.fillMaxWidth().height(100.dp)
                                    )
                                    NexusGlassPill(
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        onClick = {
                                            previewPlan = plan.copy(
                                                events = plan.events.map {
                                                    if (it.id == ev.id) it.copy(suggestedCoverUri = null) else it
                                                }
                                            )
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Remover capa",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Sem capa", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                }
                            }

                            if (ev.checklist.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Checklist: ${ev.checklist.joinToString(" · ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }

                    // Tarefas
                    plan.tasks.forEach { task ->
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        previewPlan = plan.copy(
                                            tasks = plan.tasks.map {
                                                if (it.id == task.id) it.copy(selected = !it.selected) else it
                                            }
                                        )
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (task.selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = "Selecionar",
                                        tint = if (task.selected) palette.positive else palette.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = buildString {
                                            append("TAREFA")
                                            task.dueDateIso?.let { append(" · $it") }
                                            task.dueTime?.let { append(" · $it") }
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary
                                    )
                                    OutlinedTextField(
                                        value = task.title,
                                        onValueChange = { nextTitle ->
                                            previewPlan = plan.copy(
                                                tasks = plan.tasks.map {
                                                    if (it.id == task.id) it.copy(title = nextTitle) else it
                                                }
                                            )
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = palette.highlight.copy(alpha = 0.5f),
                                            unfocusedBorderColor = palette.border.copy(alpha = 0.5f),
                                            focusedTextColor = palette.textPrimary,
                                            unfocusedTextColor = palette.textPrimary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                    )
                                }
                            }
                            if (task.subtasks.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Subtarefas: ${task.subtasks.joinToString(" · ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }

                    // Lançamentos Financeiros
                    plan.transactions.forEach { tx ->
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        previewPlan = plan.copy(
                                            transactions = plan.transactions.map {
                                                if (it.id == tx.id) it.copy(selected = !it.selected) else it
                                            }
                                        )
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (tx.selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = "Selecionar",
                                        tint = if (tx.selected) palette.positive else palette.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    val prefix = if (tx.type == "INCOME") "+" else "-"
                                    Text(
                                        text = "FINANÇAS · ${tx.dateIso} · $prefix${DateTimeUtils.formatBrl(tx.amountCents)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (tx.type == "INCOME") palette.positive else palette.warning
                                    )
                                    Text(
                                        text = tx.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (plan.totalSelectedCount > 0) {
                        Button(
                            onClick = {
                                onConfirmPlan(plan)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.positive,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                        ) {
                            Text(
                                text = "Confirmar e salvar (${plan.totalSelectedCount})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            // Atalhos manuais (sempre disponíveis mesmo offline)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onCreateTaskManual()
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+ Tarefa", color = palette.textPrimary, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onCreateAppointmentManual()
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+ Compromisso", color = palette.textPrimary, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onCreateEventManual()
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+ Evento", color = palette.textPrimary, style = MaterialTheme.typography.labelMedium)
                }
            }
            }
        }
    }
}
