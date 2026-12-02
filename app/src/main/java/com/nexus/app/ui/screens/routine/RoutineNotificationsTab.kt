package com.nexus.app.ui.screens.routine

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.domain.model.ReminderStatus
import com.nexus.app.domain.rules.ReminderRules
import com.nexus.app.notifications.NexusNotificationScheduler
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.components.NexusTimePickerDialog
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalTime
import java.util.Locale

@Composable
internal fun NotificationsSettingsTab(
    settings: RoutineAssistantSettingsEntity,
    reminders: List<ReminderEntity>,
    onSaveSettings: (RoutineAssistantSettingsEntity) -> Unit,
    onSnoozeReminder: (String) -> Unit,
    onCancelReminder: (String) -> Unit,
    onSendTestNotification: () -> Unit,
    onRescheduleAllReminders: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scheduler = remember(context) { NexusNotificationScheduler(context) }

    var hasNotifPermission by remember { mutableStateOf(scheduler.hasNotificationPermission()) }
    var canExactAlarm by remember { mutableStateOf(scheduler.canUseExactAlarms()) }
    var editingTimeTarget by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = scheduler.hasNotificationPermission()
                canExactAlarm = scheduler.canUseExactAlarms()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || scheduler.hasNotificationPermission()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = palette.highlight)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Permissões do Android", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notificações (Android 13+)", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Text(
                            text = if (hasNotifPermission) "Concedida" else "Pendente — necessária para exibir alertas",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasNotifPermission) palette.positive else palette.warning
                        )
                    }
                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        NexusSecondaryButton(
                            text = "Permitir",
                            onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Alarmes exatos", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Text(
                            text = if (canExactAlarm) "Ativos (disparo pontual com app fechado)" else "Janela do sistema (economia de bateria adaptativa)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (canExactAlarm) palette.positive else palette.textSecondary
                        )
                    }
                    if (!canExactAlarm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        NexusSecondaryButton(
                            text = "Configurar",
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }.onFailure {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        item {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notificações locais do NEXUS", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            text = "Funcionam mesmo sem internet, direto no seu aparelho",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    NexusSwitch(
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { onSaveSettings(settings.copy(notificationsEnabled = it)) }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.border)
                ChannelToggleRow(
                    label = "Agenda e Tarefas",
                    checked = settings.scheduleChannelEnabled,
                    onCheckedChange = { onSaveSettings(settings.copy(scheduleChannelEnabled = it)) }
                )
                ChannelToggleRow(
                    label = "Financeiro e Faturas",
                    checked = settings.financeChannelEnabled,
                    onCheckedChange = { onSaveSettings(settings.copy(financeChannelEnabled = it)) }
                )
                ChannelToggleRow(
                    label = "Eventos",
                    checked = settings.eventsChannelEnabled,
                    onCheckedChange = { onSaveSettings(settings.copy(eventsChannelEnabled = it)) }
                )
                ChannelToggleRow(
                    label = "Assistente de Rotina (Briefing e Revisão)",
                    checked = settings.routineChannelEnabled,
                    onCheckedChange = { onSaveSettings(settings.copy(routineChannelEnabled = it)) }
                )
            }
        }

        item {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Text("Horários do Assistente de Rotina", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Briefing Diário", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Text(
                            text = formatHhMm(settings.morningBriefingHour, settings.morningBriefingMinute),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.info
                        )
                    }
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        onClick = { editingTimeTarget = "morning" }
                    ) {
                        Text("Horário", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    NexusSwitch(
                        checked = settings.morningBriefingEnabled,
                        onCheckedChange = { onSaveSettings(settings.copy(morningBriefingEnabled = it)) }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Revisão Noturna", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Text(
                            text = formatHhMm(settings.nightReviewHour, settings.nightReviewMinute),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.info
                        )
                    }
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        onClick = { editingTimeTarget = "night" }
                    ) {
                        Text("Horário", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    NexusSwitch(
                        checked = settings.nightReviewEnabled,
                        onCheckedChange = { onSaveSettings(settings.copy(nightReviewEnabled = it)) }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Horário de silêncio", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Text(
                            text = "Adia lembretes entre ${formatHhMm(settings.quietHoursStartHour, settings.quietHoursStartMinute)} e ${formatHhMm(settings.quietHoursEndHour, settings.quietHoursEndMinute)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    NexusSwitch(
                        checked = settings.quietHoursEnabled,
                        onCheckedChange = { onSaveSettings(settings.copy(quietHoursEnabled = it)) }
                    )
                }
                if (settings.quietHoursEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexusSecondaryButton(
                            text = "Início ${formatHhMm(settings.quietHoursStartHour, settings.quietHoursStartMinute)}",
                            onClick = { editingTimeTarget = "quietStart" },
                            modifier = Modifier.weight(1f)
                        )
                        NexusSecondaryButton(
                            text = "Fim ${formatHhMm(settings.quietHoursEndHour, settings.quietHoursEndMinute)}",
                            onClick = { editingTimeTarget = "quietEnd" },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Text("Antecedência padrão dos lembretes", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                LeadTimePresetRow(
                    label = "Tarefas",
                    currentMinutes = settings.defaultTaskReminderMinutes,
                    onSelect = { onSaveSettings(settings.copy(defaultTaskReminderMinutes = it)) }
                )
                LeadTimePresetRow(
                    label = "Compromissos",
                    currentMinutes = settings.defaultAppointmentReminderMinutes,
                    onSelect = { onSaveSettings(settings.copy(defaultAppointmentReminderMinutes = it)) }
                )
                LeadTimePresetRow(
                    label = "Eventos",
                    currentMinutes = settings.defaultEventReminderMinutes,
                    onSelect = { onSaveSettings(settings.copy(defaultEventReminderMinutes = it)) }
                )
                LeadTimePresetRow(
                    label = "Contas financeiras",
                    currentMinutes = settings.defaultFinanceReminderMinutes,
                    onSelect = { onSaveSettings(settings.copy(defaultFinanceReminderMinutes = it)) }
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusPrimaryButton(
                    text = "Notificação teste",
                    onClick = onSendTestNotification,
                    modifier = Modifier.weight(1f)
                )
                NexusSecondaryButton(
                    text = "Reagendar tudo",
                    onClick = onRescheduleAllReminders,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val visibleReminders = reminders.filter { ReminderRules.isQueueVisible(it) }

        item {
            SectionHeader(title = "Fila local de lembretes", trailing = "${visibleReminders.size}")
        }

        if (visibleReminders.isEmpty()) {
            item {
                NexusEmptyState(
                    icon = Icons.Outlined.Alarm,
                    title = "Nenhum lembrete agendado",
                    subtitle = "Ao criar tarefas, compromissos, eventos ou contas futuras, os lembretes locais aparecerão aqui."
                )
            }
        } else {
            items(visibleReminders.take(40), key = { it.id }) { rem ->
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(rem.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        Text(
                            text = rem.status.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = when (rem.status) {
                                ReminderStatus.ACTIVE -> palette.info
                                ReminderStatus.FIRED -> palette.warning
                                ReminderStatus.DISMISSED -> palette.positive
                                ReminderStatus.CANCELLED -> palette.textSecondary
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(rem.message, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Disparo: ${DateTimeUtils.formatDateTime(rem.triggerAt)} · ${if (rem.isExactScheduled) "Alarme exato" else "Alarme do sistema"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    if (rem.status == ReminderStatus.ACTIVE || rem.status == ReminderStatus.FIRED) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { onSnoozeReminder(rem.id) }) {
                                Text("Adiar 15m", color = palette.info)
                            }
                            TextButton(onClick = { onCancelReminder(rem.id) }) {
                                Text("Cancelar", color = palette.danger)
                            }
                        }
                    }
                }
            }
        }
    }

    val initialPickerTime = when (editingTimeTarget) {
        "morning" -> LocalTime.of(settings.morningBriefingHour, settings.morningBriefingMinute)
        "night" -> LocalTime.of(settings.nightReviewHour, settings.nightReviewMinute)
        "quietStart" -> LocalTime.of(settings.quietHoursStartHour, settings.quietHoursStartMinute)
        "quietEnd" -> LocalTime.of(settings.quietHoursEndHour, settings.quietHoursEndMinute)
        else -> null
    }
    if (editingTimeTarget != null && initialPickerTime != null) {
        NexusTimePickerDialog(
            initialTime = initialPickerTime,
            onTimeSelected = { picked ->
                val updated = when (editingTimeTarget) {
                    "morning" -> settings.copy(morningBriefingHour = picked.hour, morningBriefingMinute = picked.minute)
                    "night" -> settings.copy(nightReviewHour = picked.hour, nightReviewMinute = picked.minute)
                    "quietStart" -> settings.copy(quietHoursStartHour = picked.hour, quietHoursStartMinute = picked.minute)
                    "quietEnd" -> settings.copy(quietHoursEndHour = picked.hour, quietHoursEndMinute = picked.minute)
                    else -> settings
                }
                onSaveSettings(updated)
            },
            onDismiss = { editingTimeTarget = null }
        )
    }
}

@Composable
private fun ChannelToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
        NexusSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeadTimePresetRow(
    label: String,
    currentMinutes: Int,
    onSelect: (Int) -> Unit
) {
    val palette = LocalNexusPalette.current
    val presets = listOf(0 to "Na hora", 15 to "15m", 30 to "30m", 60 to "1h")
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (mins, text) ->
                val selected = currentMinutes == mins
                NexusGlassPill(
                    selected = selected,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    onClick = { onSelect(mins) }
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) {
                            if (palette.isDark) palette.background else Color.White
                        } else {
                            palette.textPrimary
                        }
                    )
                }
            }
        }
    }
}

private fun formatHhMm(hour: Int, minute: Int): String =
    String.format(Locale("pt", "BR"), "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
