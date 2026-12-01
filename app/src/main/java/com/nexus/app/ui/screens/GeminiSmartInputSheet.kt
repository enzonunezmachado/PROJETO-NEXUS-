package com.nexus.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.theme.LocalNexusPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiSmartInputSheet(
    onDismiss: () -> Unit,
    onCreateTaskManual: () -> Unit,
    onCreateAppointmentManual: () -> Unit,
    onCreateEventManual: () -> Unit,
    onNotifyPlannedFeature: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var promptText by remember {
        mutableStateOf(
            "Segunda treino de peito (peito, 1 ombro, 2 tríceps), terça costas, quarta perna e corridinha recorrente de quinta."
        )
    }
    var showPreview by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (palette.isDark) Color(0xFF0E0E10) else palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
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
                        text = "Texto livre → Agenda, Treinos com Checklist & Capas P&B",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    onClick = {
                        promptText = "Segunda treino de peito (2 peito, 1 ombro, 2 tríceps), terça costas, quarta perna, corridinha recorrente toda quinta 07h."
                        showPreview = false
                    }
                ) {
                    Text("Rotina de Treinos", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    onClick = {
                        promptText = "Domingo 12:30 almoço na casa da vó levar sobremesa e passar na padaria."
                        showPreview = false
                    }
                ) {
                    Text("Almoço na Casa da Vó", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    onClick = {
                        promptText = "Terça 19h prova de compiladores sala 302 levar calculadora e revisar slides 4 e 5."
                        showPreview = false
                    }
                ) {
                    Text("Prova + Tarefas", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                }
            }

            OutlinedTextField(
                value = promptText,
                onValueChange = {
                    promptText = it
                    showPreview = false
                },
                minLines = 3,
                maxLines = 5,
                placeholder = { Text("Descreva seu compromisso, treino ou evento...") },
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (showPreview) {
                NexusGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    elevated = true,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Text(
                        text = "Estrutura pronta para criação via Gemini Flash",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• Extração JSON automática de datas, recorrências e checklists\n" +
                            "• Sugestão gratuita de capa P&B (Wikimedia / Openverse)\n" +
                            "• Conexão com a chave Gemini API configurada na etapa de IA",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        showPreview = true
                        onNotifyPlannedFeature("Estruturação visual pronta! API do Gemini Flash entra na etapa de IA.")
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.highlight,
                        contentColor = palette.background
                    ),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    NexusGeminiSparkleIcon(size = 16.dp, tint = palette.background)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Estruturar com IA", fontWeight = FontWeight.SemiBold)
                }
            }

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
