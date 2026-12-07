package com.nexus.app.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.nexus.app.NexusApplication
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.ai.AndroidKeystoreAiKeyStore
import com.nexus.app.data.ai.NexusGeminiClient
import com.nexus.app.data.ai.SharedPrefsAiPreferencesStore
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

object AiDynamicWidgetSyncEngine {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun syncWidget(context: Context, appWidgetId: Int) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val appContext = context.applicationContext
        val state = NexusWidgetUpdater.loadSafeSnapshots(appContext)
        val snapshots = (state as? WidgetDataState.Ready)?.data ?: return
        val config = NexusWidgetConfigStore.load(appContext, appWidgetId, NexusWidgetType.AI_DYNAMIC)

        val payload = buildPayloadWithAiOrFallback(
            context = appContext,
            prompt = config.aiCustomPrompt,
            snapshots = snapshots
        )
        AiDynamicWidgetStore.save(appContext, appWidgetId, payload)

        val manager = GlanceAppWidgetManager(appContext)
        val glanceId = runCatching { manager.getGlanceIdBy(appWidgetId) }.getOrNull()
        if (glanceId != null) {
            runCatching { AiDynamicGlanceWidget().update(appContext, glanceId) }
        }
    }

    suspend fun buildPayloadWithAiOrFallback(
        context: Context,
        prompt: String,
        snapshots: AllWidgetSnapshots
    ): AiDynamicWidgetPayload {
        val now = System.currentTimeMillis()
        val apiKey = runCatching { AndroidKeystoreAiKeyStore(context).getKey() }.getOrNull()
        if (!apiKey.isNullOrBlank()) {
            val prefs = runCatching { SharedPrefsAiPreferencesStore(context) }.getOrNull()
            val selectedModel = prefs?.loadModelPreferences()?.selectedModelId ?: NexusGeminiClient.DEFAULT_MODEL
            val contextText = buildCompactContext(snapshots)
            val rawJson = runCatching {
                NexusGeminiClient().generateDynamicWidgetLayout(
                    userPrompt = prompt,
                    localSnapshotContext = contextText,
                    apiKey = apiKey,
                    modelId = selectedModel
                )
            }.getOrNull()

            if (!rawJson.isNullOrBlank()) {
                val parsed = runCatching {
                    json.decodeFromString<AiDynamicWidgetPayload>(rawJson)
                }.getOrNull()
                if (parsed != null && parsed.headline.isNotBlank()) {
                    val validTaskIds = (snapshots.myTasks.tasks.map { it.id } + snapshots.myDay.tasksDueToday.map { it.id }).toSet()
                    val validEventIds = snapshots.events.events.map { it.id }.toSet()
                    return parsed.copy(
                        featuredEventId = parsed.featuredEventId?.takeIf { it in validEventIds },
                        taskIds = parsed.taskIds.filter { it in validTaskIds }.distinct().take(4),
                        highlightChips = parsed.highlightChips.filter { it.isNotBlank() }.take(3),
                        updatedAtEpochMs = now,
                        sourceLabel = "Gemini"
                    )
                }
            }
        }
        return buildLocalFallbackPayload(snapshots, now)
    }

    fun buildLocalFallbackPayload(
        snapshots: AllWidgetSnapshots,
        nowEpochMs: Long = System.currentTimeMillis()
    ): AiDynamicWidgetPayload {
        val pendingCount = snapshots.myTasks.pendingTasksCount
        val nextEvent = snapshots.events.events.firstOrNull()
        val headline = buildString {
            append("$pendingCount tarefa(s) pendente(s)")
            if (nextEvent != null) {
                append(" · Próx: ${nextEvent.name}")
            } else if (snapshots.myDay.appointments.isNotEmpty()) {
                append(" · ${snapshots.myDay.appointments.size} compromisso(s) hoje")
            }
        }
        val chips = buildList {
            if (snapshots.myTasks.urgentOrHighCount > 0) {
                add("${snapshots.myTasks.urgentOrHighCount} prioritária(s)")
            }
            if (snapshots.finance.overdueCount > 0) {
                add("${snapshots.finance.overdueCount} vencida(s)")
            } else {
                add("Caixa ${DateTimeUtils.formatBrl(snapshots.finance.declaredBalanceCents)}")
            }
            if (snapshots.summary.todayAppointmentsCount > 0) {
                add("${snapshots.summary.todayAppointmentsCount} comp. hoje")
            }
        }.take(3)

        return AiDynamicWidgetPayload(
            headline = headline,
            featuredEventId = nextEvent?.id,
            taskIds = snapshots.myTasks.tasks.take(3).map { it.id },
            highlightChips = chips,
            updatedAtEpochMs = nowEpochMs,
            sourceLabel = "Local"
        )
    }

    private fun buildCompactContext(snapshots: AllWidgetSnapshots): String = buildString {
        appendLine("DATA_HOJE: ${snapshots.myDay.date} (${snapshots.myDay.dateFormatted})")
        appendLine("TAREFAS_PENDENTES (${snapshots.myTasks.pendingTasksCount}):")
        snapshots.myTasks.tasks.take(10).forEach { t ->
            appendLine("- id=${t.id} | titulo=${t.title} | prioridade=${t.priority.label} | prazo=${t.dueLabel ?: "sem prazo"} | atrasada=${t.isOverdue}")
        }
        appendLine("COMPROMISSOS_HOJE (${snapshots.myDay.appointments.size}):")
        snapshots.myDay.appointments.take(6).forEach { a ->
            appendLine("- titulo=${a.title} | hora=${a.timeLabel} | local=${a.location}")
        }
        appendLine("PROXIMOS_EVENTOS (${snapshots.events.totalUpcomingCount}):")
        snapshots.events.events.take(5).forEach { e ->
            appendLine("- id=${e.id} | nome=${e.name} | data=${DateTimeUtils.formatDateTime(e.startAt)} | local=${e.locationLabel}")
        }
        appendLine("FINANCEIRO: saldo=${DateTimeUtils.formatBrl(snapshots.finance.declaredBalanceCents)} | atrasadas=${snapshots.finance.overdueCount} | faturas_abertas=${snapshots.finance.openStatementsCount}")
    }

    fun schedulePeriodic(context: Context, appWidgetId: Int, intervalMinutes: Int) {
        val safeMinutes = intervalMinutes.coerceIn(15, 1440).toLong()
        val request = PeriodicWorkRequestBuilder<AiDynamicWidgetWorker>(safeMinutes, TimeUnit.MINUTES)
            .setInputData(workDataOf(KEY_APP_WIDGET_ID to appWidgetId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            periodicWorkName(appWidgetId),
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun enqueueImmediate(context: Context, appWidgetId: Int) {
        val request = OneTimeWorkRequestBuilder<AiDynamicWidgetWorker>()
            .setInputData(workDataOf(KEY_APP_WIDGET_ID to appWidgetId))
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            "nexus_ai_widget_now_$appWidgetId",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, appWidgetIds: IntArray) {
        val wm = WorkManager.getInstance(context.applicationContext)
        appWidgetIds.forEach { id ->
            wm.cancelUniqueWork(periodicWorkName(id))
        }
    }

    private fun periodicWorkName(appWidgetId: Int): String = "nexus_ai_widget_periodic_$appWidgetId"
    internal const val KEY_APP_WIDGET_ID = "app_widget_id"
}

class AiDynamicWidgetWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val appWidgetId = inputData.getInt(
            AiDynamicWidgetSyncEngine.KEY_APP_WIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return Result.success()
        if (applicationContext !is NexusApplication) return Result.failure()
        AiDynamicWidgetSyncEngine.syncWidget(applicationContext, appWidgetId)
        return Result.success()
    }
}
