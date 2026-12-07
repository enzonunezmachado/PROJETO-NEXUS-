package com.nexus.app.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.nexus.app.core.DateTimeUtils
import java.time.temporal.ChronoUnit

class PulseBarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PulseBarGlanceWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        NexusWidgetConfigStore.delete(context, appWidgetIds)
    }
}

class PulseBarGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val config = NexusWidgetConfigStore.load(context, appWidgetId, NexusWidgetType.PULSE_BAR)
        val state = NexusWidgetUpdater.loadSafeSnapshots(context)
        val orbBitmap = WidgetBitmapHelper.renderHalftoneOrbBitmap(
            sizePx = 72,
            dotColorArgb = 0xFF7CFFB2.toInt()
        )

        provideContent {
            when (state) {
                is WidgetDataState.Error -> {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(NexusWidgetColors.Background)
                            .cornerRadius(20.dp)
                            .padding(10.dp)
                            .clickable(actionStartActivity(NexusWidgetNavigation.openHomeIntent(context))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "NEXUS · Toque para abrir",
                            style = TextStyle(color = NexusWidgetColors.TextSecondary, fontSize = 11.sp)
                        )
                    }
                }

                is WidgetDataState.Ready -> PulseBarContent(
                    context = context,
                    snapshots = state.data,
                    config = config,
                    orbBitmap = orbBitmap
                )
            }
        }
    }
}

@Composable
private fun PulseBarContent(
    context: Context,
    snapshots: AllWidgetSnapshots,
    config: NexusWidgetInstanceConfig,
    orbBitmap: Bitmap
) {
    val slots = buildList<@Composable (GlanceModifier) -> Unit> {
        if (config.pulseShowTasks) {
            val done = snapshots.myDay.completedTasksTodayCount
            val total = done + snapshots.myDay.pendingTasksCount
            add { mod ->
                PulseSlotPill(
                    modifier = mod,
                    label = "TAREFAS",
                    value = "$done/$total",
                    valueColor = if (snapshots.myTasks.urgentOrHighCount > 0) NexusWidgetColors.Warning else NexusWidgetColors.AccentNeon,
                    onClick = actionStartActivity(NexusWidgetNavigation.openTasksIntent(context))
                )
            }
        }
        if (config.pulseShowAgenda) {
            val nextAppt = snapshots.summary.nextAppointment
            val value = if (nextAppt != null) {
                if (nextAppt.appointment.isAllDay) "Hoje" else DateTimeUtils.formatTime(nextAppt.appointment.startAt)
            } else {
                "Livre"
            }
            add { mod ->
                PulseSlotPill(
                    modifier = mod,
                    label = "AGENDA",
                    value = value,
                    valueColor = NexusWidgetColors.Info,
                    onClick = actionStartActivity(NexusWidgetNavigation.openAgendaIntent(context))
                )
            }
        }
        if (config.pulseShowEvents) {
            val nextEv = snapshots.events.events.firstOrNull()
            val value = if (nextEv != null) {
                val days = ChronoUnit.DAYS.between(
                    DateTimeUtils.todayLocalDate(),
                    DateTimeUtils.epochToLocalDate(nextEv.startAt)
                )
                when {
                    days <= 0L -> "Hoje"
                    days == 1L -> "Amanhã"
                    else -> "${days}d"
                }
            } else {
                "—"
            }
            val action = if (nextEv != null && !nextEv.isVirtual) {
                actionStartActivity(NexusWidgetNavigation.openEventIntent(context, nextEv.id))
            } else {
                actionStartActivity(NexusWidgetNavigation.openEventsIntent(context))
            }
            add { mod ->
                PulseSlotPill(
                    modifier = mod,
                    label = "EVENTO",
                    value = value,
                    valueColor = NexusWidgetColors.Highlight,
                    onClick = action
                )
            }
        }
        if (config.pulseShowFinance) {
            val overdue = snapshots.finance.overdueCount
            val value = if (overdue > 0) {
                "$overdue atras."
            } else {
                DateTimeUtils.formatBrl(snapshots.finance.declaredBalanceCents)
            }
            add { mod ->
                PulseSlotPill(
                    modifier = mod,
                    label = "CAIXA",
                    value = value,
                    valueColor = if (overdue > 0) NexusWidgetColors.Danger else NexusWidgetColors.Positive,
                    onClick = actionStartActivity(NexusWidgetNavigation.openFinanceIntent(context))
                )
            }
        }
        if (config.pulseShowAi) {
            add { mod ->
                Box(
                    modifier = mod
                        .background(NexusWidgetColors.SurfaceElevated)
                        .cornerRadius(14.dp)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .clickable(actionStartActivity(NexusWidgetNavigation.openAiIntent(context, mode = "create"))),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            provider = ImageProvider(orbBitmap),
                            contentDescription = "NEXUS IA",
                            modifier = GlanceModifier.size(20.dp)
                        )
                        Text(
                            text = "IA",
                            style = TextStyle(
                                color = NexusWidgetColors.AccentNeon,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }.take(4)

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(NexusWidgetColors.Background)
            .cornerRadius(20.dp)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (slots.isEmpty()) {
            PulseSlotPill(
                modifier = GlanceModifier.fillMaxWidth().fillMaxHeight(),
                label = "NEXUS",
                value = "Abrir painel",
                valueColor = NexusWidgetColors.Highlight,
                onClick = actionStartActivity(NexusWidgetNavigation.openHomeIntent(context))
            )
        } else {
            slots.forEachIndexed { idx, render ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
                render(GlanceModifier.defaultWeight().fillMaxHeight())
            }
        }
    }
}

@Composable
private fun PulseSlotPill(
    modifier: GlanceModifier,
    label: String,
    value: String,
    valueColor: ColorProvider,
    onClick: Action
) {
    Column(
        modifier = modifier
            .background(NexusWidgetColors.Surface)
            .cornerRadius(14.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clickable(onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = NexusWidgetColors.TextMuted,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(
                color = valueColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}
