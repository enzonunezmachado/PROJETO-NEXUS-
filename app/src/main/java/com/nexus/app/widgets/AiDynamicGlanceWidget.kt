package com.nexus.app.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.nexus.app.R
import com.nexus.app.core.DateTimeUtils

class AiDynamicWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AiDynamicGlanceWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        NexusWidgetConfigStore.delete(context, appWidgetIds)
        AiDynamicWidgetStore.delete(context, appWidgetIds)
        AiDynamicWidgetSyncEngine.cancel(context, appWidgetIds)
    }
}

class RefreshDynamicAiWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val appWidgetId = parameters[NexusWidgetActionKeys.AppWidgetId]
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            AiDynamicWidgetSyncEngine.syncWidget(context.applicationContext, appWidgetId)
        }
    }
}

class AiDynamicGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(NexusWidgetSizes.ALL)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val config = NexusWidgetConfigStore.load(context, appWidgetId, NexusWidgetType.AI_DYNAMIC)
        val state = NexusWidgetUpdater.loadSafeSnapshots(context)
        val pendingConfirmTaskId = NexusWidgetConfigStore.getPendingCompleteTask(context, appWidgetId)

        val readyData = (state as? WidgetDataState.Ready)?.data
        val payload = AiDynamicWidgetStore.load(context, appWidgetId)
            ?: readyData?.let { AiDynamicWidgetSyncEngine.buildLocalFallbackPayload(it) }

        val featuredEvent = if (readyData != null && payload?.featuredEventId != null) {
            readyData.events.events.firstOrNull { it.id == payload.featuredEventId }
        } else {
            null
        }
        val eventCoverBitmap: Bitmap? = if (featuredEvent != null && config.showEventCovers) {
            WidgetBitmapHelper.loadRoundedCoverBitmap(
                context = context,
                coverUri = featuredEvent.coverUri,
                targetWidthPx = 144,
                targetHeightPx = 144,
                cornerRadiusPx = 22f,
                monochrome = featuredEvent.coverTintMonochrome
            )
        } else null

        provideContent {
            val tier = NexusWidgetSizes.tierFor(LocalSize.current)
            when (state) {
                is WidgetDataState.Error -> NexusWidgetErrorState(
                    context = context,
                    appWidgetId = appWidgetId,
                    widgetTitle = "NEXUS IA",
                    errorMessage = state.message,
                    tier = tier
                )

                is WidgetDataState.Ready -> AiDynamicWidgetContent(
                    context = context,
                    appWidgetId = appWidgetId,
                    snapshots = state.data,
                    payload = payload ?: AiDynamicWidgetSyncEngine.buildLocalFallbackPayload(state.data),
                    featuredEvent = featuredEvent,
                    eventCoverBitmap = eventCoverBitmap,
                    pendingConfirmTaskId = pendingConfirmTaskId,
                    tier = tier
                )
            }
        }
    }
}

@Composable
private fun AiDynamicWidgetContent(
    context: Context,
    appWidgetId: Int,
    snapshots: AllWidgetSnapshots,
    payload: AiDynamicWidgetPayload,
    featuredEvent: WidgetEventRow?,
    eventCoverBitmap: Bitmap?,
    pendingConfirmTaskId: String?,
    tier: WidgetSizeTier
) {
    val openAiAction = actionStartActivity(NexusWidgetNavigation.openAiIntent(context, mode = "query"))
    val timeText = if (payload.updatedAtEpochMs > 0L) {
        "${DateTimeUtils.formatTime(payload.updatedAtEpochMs)} · ${payload.sourceLabel}"
    } else {
        payload.sourceLabel
    }

    NexusWidgetShell {
        // Cabecalho customizado com refresh proprio de IA
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(openAiAction)
            ) {
                Text(
                    text = "NEXUS IA • DINÂMICO",
                    style = TextStyle(
                        color = NexusWidgetColors.AccentNeon,
                        fontSize = if (tier == WidgetSizeTier.SMALL) 11.sp else 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = timeText,
                    style = TextStyle(color = NexusWidgetColors.TextMuted, fontSize = 10.sp),
                    maxLines = 1
                )
            }
            if (tier != WidgetSizeTier.SMALL) {
                Box(
                    modifier = GlanceModifier
                        .size(26.dp)
                        .background(NexusWidgetColors.SurfaceElevated)
                        .cornerRadius(8.dp)
                        .clickable(
                            actionRunCallback<RefreshDynamicAiWidgetAction>(
                                actionParametersOf(NexusWidgetActionKeys.AppWidgetId to appWidgetId)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = "Atualizar consulta IA",
                        modifier = GlanceModifier.size(14.dp),
                        colorFilter = ColorFilter.tint(NexusWidgetColors.AccentNeon)
                    )
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
                Box(
                    modifier = GlanceModifier
                        .size(26.dp)
                        .background(NexusWidgetColors.SurfaceElevated)
                        .cornerRadius(8.dp)
                        .clickable(
                            actionStartActivity(
                                NexusWidgetNavigation.openWidgetConfigIntent(context, appWidgetId)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_settings),
                        contentDescription = "Configurar prompt do widget",
                        modifier = GlanceModifier.size(14.dp),
                        colorFilter = ColorFilter.tint(NexusWidgetColors.TextSecondary)
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(7.dp))

        // Resumo IA
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(NexusWidgetColors.Surface)
                .cornerRadius(14.dp)
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .clickable(openAiAction)
        ) {
            Text(
                text = payload.headline.ifBlank { "Toque para configurar seu briefing diário com IA." },
                style = TextStyle(
                    color = NexusWidgetColors.Highlight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = if (tier == WidgetSizeTier.SMALL) 3 else 2
            )
            if (payload.highlightChips.isNotEmpty() && tier != WidgetSizeTier.SMALL) {
                Spacer(modifier = GlanceModifier.height(5.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    payload.highlightChips.take(3).forEachIndexed { idx, chip ->
                        if (idx > 0) Spacer(modifier = GlanceModifier.width(5.dp))
                        NexusWidgetPill(
                            text = chip,
                            textColor = NexusWidgetColors.TextPrimary,
                            containerColor = NexusWidgetColors.SurfaceElevated
                        )
                    }
                }
            }
        }

        // Evento escolhido pela IA (com capa!)
        if (featuredEvent != null && tier != WidgetSizeTier.SMALL) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            val evAction = if (featuredEvent.isVirtual) {
                actionStartActivity(NexusWidgetNavigation.openEventsIntent(context))
            } else {
                actionStartActivity(NexusWidgetNavigation.openEventIntent(context, featuredEvent.id))
            }
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(NexusWidgetColors.Surface)
                    .cornerRadius(14.dp)
                    .padding(8.dp)
                    .clickable(evAction),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (eventCoverBitmap != null) {
                    Image(
                        provider = ImageProvider(eventCoverBitmap),
                        contentDescription = featuredEvent.name,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier.size(42.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(9.dp))
                }
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = featuredEvent.name,
                        style = TextStyle(
                            color = NexusWidgetColors.Highlight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    val evMeta = listOf(
                        "${DateTimeUtils.formatDayMonth(DateTimeUtils.epochToLocalDate(featuredEvent.startAt))} · ${DateTimeUtils.formatTime(featuredEvent.startAt)}",
                        featuredEvent.locationLabel
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    Text(
                        text = evMeta,
                        style = TextStyle(color = NexusWidgetColors.TextMuted, fontSize = 10.sp),
                        maxLines = 1
                    )
                }
            }
        }

        // Tarefas selecionadas pela IA (interativas!)
        val taskMap = snapshots.myTasks.tasks.associateBy { it.id }
        val selectedTasks = payload.taskIds.mapNotNull { taskMap[it] }
            .ifEmpty { snapshots.myTasks.tasks.take(2) }
            .take(if (tier == WidgetSizeTier.LARGE) 3 else 1)

        if (selectedTasks.isNotEmpty() && tier != WidgetSizeTier.SMALL) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            selectedTasks.forEachIndexed { idx, task ->
                if (idx > 0) Spacer(modifier = GlanceModifier.height(4.dp))
                val isAwaitingConfirm = pendingConfirmTaskId == task.id && task.canCompleteFromWidget
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(NexusWidgetColors.Surface)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = task.title,
                        style = TextStyle(
                            color = NexusWidgetColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(NexusWidgetNavigation.openTaskIntent(context, task.id)))
                    )
                    if (task.canCompleteFromWidget) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        if (isAwaitingConfirm) {
                            NexusWidgetPill(
                                text = "Confirmar",
                                textColor = NexusWidgetColors.OnPositive,
                                containerColor = NexusWidgetColors.Positive,
                                onClick = actionRunCallback<ConfirmCompleteTaskAction>(
                                    actionParametersOf(
                                        NexusWidgetActionKeys.TaskId to task.id,
                                        NexusWidgetActionKeys.AppWidgetId to appWidgetId
                                    )
                                )
                            )
                        } else {
                            Box(
                                modifier = GlanceModifier
                                    .size(24.dp)
                                    .background(NexusWidgetColors.SurfaceElevated)
                                    .cornerRadius(12.dp)
                                    .clickable(
                                        actionRunCallback<RequestCompleteTaskAction>(
                                            actionParametersOf(
                                                NexusWidgetActionKeys.TaskId to task.id,
                                                NexusWidgetActionKeys.AppWidgetId to appWidgetId
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    provider = ImageProvider(R.drawable.ic_widget_check),
                                    contentDescription = "Concluir",
                                    modifier = GlanceModifier.size(12.dp),
                                    colorFilter = ColorFilter.tint(NexusWidgetColors.TextPrimary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
