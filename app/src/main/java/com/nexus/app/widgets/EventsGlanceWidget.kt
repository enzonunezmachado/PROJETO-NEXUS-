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
import androidx.glance.LocalSize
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
import com.nexus.app.core.DateTimeUtils
import java.time.temporal.ChronoUnit

class EventsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EventsGlanceWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        NexusWidgetConfigStore.delete(context, appWidgetIds)
    }
}

class EventsGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(NexusWidgetSizes.ALL)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val config = NexusWidgetConfigStore.load(context, appWidgetId, NexusWidgetType.EVENTS)
        val state = NexusWidgetUpdater.loadSafeSnapshots(context)

        val coverBitmaps: Map<String, Bitmap> = if (state is WidgetDataState.Ready && config.showEventCovers) {
            val map = linkedMapOf<String, Bitmap>()
            state.data.events.events.take(4).forEachIndexed { index, row ->
                val sizePx = if (index == 0) 192 else 112
                val radiusPx = if (index == 0) 28f else 18f
                val bmp = WidgetBitmapHelper.loadRoundedCoverBitmap(
                    context = context,
                    coverUri = row.coverUri,
                    targetWidthPx = sizePx,
                    targetHeightPx = sizePx,
                    cornerRadiusPx = radiusPx,
                    monochrome = row.coverTintMonochrome
                )
                if (bmp != null) {
                    map[row.id] = bmp
                }
            }
            map
        } else {
            emptyMap()
        }

        provideContent {
            val tier = NexusWidgetSizes.tierFor(LocalSize.current)
            when (state) {
                is WidgetDataState.Error -> NexusWidgetErrorState(
                    context = context,
                    appWidgetId = appWidgetId,
                    widgetTitle = "EVENTOS",
                    errorMessage = state.message,
                    tier = tier
                )

                is WidgetDataState.Ready -> EventsWidgetContent(
                    context = context,
                    appWidgetId = appWidgetId,
                    snapshot = state.data.events,
                    coverBitmaps = coverBitmaps,
                    config = config,
                    tier = tier
                )
            }
        }
    }
}

@Composable
private fun EventsWidgetContent(
    context: Context,
    appWidgetId: Int,
    snapshot: EventsWidgetSnapshot,
    coverBitmaps: Map<String, Bitmap>,
    config: NexusWidgetInstanceConfig,
    tier: WidgetSizeTier
) {
    val openEventsAction = actionStartActivity(NexusWidgetNavigation.openEventsIntent(context))
    val maxListRows = when {
        tier != WidgetSizeTier.LARGE -> 0
        config.compactMode -> 1
        else -> config.maxItems.coerceIn(1, 3)
    }

    NexusWidgetShell {
        NexusWidgetHeader(
            context = context,
            appWidgetId = appWidgetId,
            title = "EVENTOS",
            subtitle = if (snapshot.totalUpcomingCount > 0) {
                "${snapshot.totalUpcomingCount} próximo(s)"
            } else {
                "Sem eventos próximos"
            },
            tier = tier,
            onHeaderAction = openEventsAction
        )

        Spacer(modifier = GlanceModifier.height(8.dp))

        val hero = snapshot.events.firstOrNull()
        if (hero == null) {
            NexusWidgetEmptyState(
                title = "Nenhum evento futuro",
                subtitle = "Toque para planejar um evento no NEXUS.",
                onAction = openEventsAction
            )
            return@NexusWidgetShell
        }

        val heroAction = if (hero.isVirtual) {
            openEventsAction
        } else {
            actionStartActivity(NexusWidgetNavigation.openEventIntent(context, hero.id))
        }
        val heroBitmap = coverBitmaps[hero.id]
        val countdownLabel = formatEventCountdown(hero.startAt)
        val timeLabel = DateTimeUtils.formatTime(hero.startAt)

        if (tier == WidgetSizeTier.SMALL) {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(NexusWidgetColors.Surface)
                    .cornerRadius(14.dp)
                    .padding(10.dp)
                    .clickable(heroAction)
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (heroBitmap != null) {
                        Image(
                            provider = ImageProvider(heroBitmap),
                            contentDescription = hero.name,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(38.dp)
                        )
                    } else {
                        EventDateBadge(epochMillis = hero.startAt, sizeDp = 38)
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    NexusWidgetPill(
                        text = countdownLabel,
                        textColor = NexusWidgetColors.OnAccentNeon,
                        containerColor = NexusWidgetColors.AccentNeon
                    )
                }
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = hero.name,
                    style = TextStyle(
                        color = NexusWidgetColors.Highlight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2
                )
                Text(
                    text = "$timeLabel${if (hero.locationLabel.isNotBlank()) " · ${hero.locationLabel}" else ""}",
                    style = TextStyle(
                        color = NexusWidgetColors.TextMuted,
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
            return@NexusWidgetShell
        }

        // Hero card (MEDIUM e LARGE)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(NexusWidgetColors.Surface)
                .cornerRadius(16.dp)
                .padding(10.dp)
                .clickable(heroAction),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val thumbSize = if (tier == WidgetSizeTier.LARGE) 72 else 64
            if (heroBitmap != null) {
                Image(
                    provider = ImageProvider(heroBitmap),
                    contentDescription = hero.name,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.size(thumbSize.dp)
                )
            } else {
                EventDateBadge(epochMillis = hero.startAt, sizeDp = thumbSize)
            }
            Spacer(modifier = GlanceModifier.width(12.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexusWidgetPill(
                        text = countdownLabel,
                        textColor = NexusWidgetColors.OnAccentNeon,
                        containerColor = NexusWidgetColors.AccentNeon
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = "${DateTimeUtils.formatDayMonth(DateTimeUtils.epochToLocalDate(hero.startAt))} · $timeLabel",
                        style = TextStyle(
                            color = NexusWidgetColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.height(5.dp))
                Text(
                    text = hero.name,
                    style = TextStyle(
                        color = NexusWidgetColors.Highlight,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2
                )
                val locLine = listOf(hero.locationLabel, hero.cityState)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (locLine.isNotBlank() && !config.compactMode) {
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = locLine,
                        style = TextStyle(
                            color = NexusWidgetColors.TextMuted,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        // Lista complementar no tamanho LARGE
        val remaining = snapshot.events.drop(1).take(maxListRows)
        if (remaining.isNotEmpty()) {
            Spacer(modifier = GlanceModifier.height(8.dp))
            remaining.forEachIndexed { idx, row ->
                val rowAction = if (row.isVirtual) {
                    openEventsAction
                } else {
                    actionStartActivity(NexusWidgetNavigation.openEventIntent(context, row.id))
                }
                val rowBmp = coverBitmaps[row.id]
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(NexusWidgetColors.Surface)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .clickable(rowAction),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (rowBmp != null) {
                        Image(
                            provider = ImageProvider(rowBmp),
                            contentDescription = row.name,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(34.dp)
                        )
                    } else {
                        EventDateBadge(epochMillis = row.startAt, sizeDp = 34)
                    }
                    Spacer(modifier = GlanceModifier.width(9.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = row.name,
                            style = TextStyle(
                                color = NexusWidgetColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                        val meta = listOf(
                            "${DateTimeUtils.formatDayMonth(DateTimeUtils.epochToLocalDate(row.startAt))} · ${DateTimeUtils.formatTime(row.startAt)}",
                            row.locationLabel
                        ).filter { it.isNotBlank() }.joinToString(" · ")
                        Text(
                            text = meta,
                            style = TextStyle(
                                color = NexusWidgetColors.TextMuted,
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = formatEventCountdown(row.startAt),
                        style = TextStyle(
                            color = NexusWidgetColors.Info,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                if (idx < remaining.lastIndex) {
                    Spacer(modifier = GlanceModifier.height(5.dp))
                }
            }
        }
    }
}

@Composable
private fun EventDateBadge(epochMillis: Long, sizeDp: Int) {
    val date = DateTimeUtils.epochToLocalDate(epochMillis)
    val monthShort = date.month.name.take(3)
    Column(
        modifier = GlanceModifier
            .size(sizeDp.dp)
            .background(NexusWidgetColors.SurfaceElevated)
            .cornerRadius(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = monthShort,
            style = TextStyle(
                color = NexusWidgetColors.Danger,
                fontSize = if (sizeDp <= 40) 8.sp else 10.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Text(
            text = date.dayOfMonth.toString().padStart(2, '0'),
            style = TextStyle(
                color = NexusWidgetColors.Highlight,
                fontSize = if (sizeDp <= 40) 13.sp else 18.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

private fun formatEventCountdown(startAtEpoch: Long): String {
    val today = DateTimeUtils.todayLocalDate()
    val eventDate = DateTimeUtils.epochToLocalDate(startAtEpoch)
    val days = ChronoUnit.DAYS.between(today, eventDate)
    return when {
        days <= 0L -> "Hoje"
        days == 1L -> "Amanhã"
        days <= 30L -> "Em ${days}d"
        else -> DateTimeUtils.formatDayMonth(eventDate)
    }
}
