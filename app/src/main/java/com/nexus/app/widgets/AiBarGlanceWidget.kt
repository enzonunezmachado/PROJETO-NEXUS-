package com.nexus.app.widgets

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle

class AiBarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AiBarGlanceWidget()
}

class AiBarGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val orbBitmap = WidgetBitmapHelper.renderHalftoneOrbBitmap(
            sizePx = 84,
            dotColorArgb = 0xFF7CFFB2.toInt()
        )
        provideContent {
            AiBarContent(context = context, orbBitmap = orbBitmap)
        }
    }
}

@Composable
private fun AiBarContent(
    context: Context,
    orbBitmap: Bitmap
) {
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(NexusWidgetColors.Background)
            .cornerRadius(24.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(34.dp)
                .background(NexusWidgetColors.SurfaceElevated)
                .cornerRadius(17.dp)
                .clickable(actionStartActivity(NexusWidgetNavigation.openAiIntent(context, mode = "create"))),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(orbBitmap),
                contentDescription = "NEXUS IA",
                modifier = GlanceModifier.size(26.dp)
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .background(NexusWidgetColors.Surface)
                .cornerRadius(16.dp)
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .clickable(actionStartActivity(NexusWidgetNavigation.openAiIntent(context, mode = "create"))),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = "Criar ou perguntar ao NEXUS...",
                style = TextStyle(
                    color = NexusWidgetColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.width(6.dp))

        Box(
            modifier = GlanceModifier
                .background(NexusWidgetColors.SurfaceElevated)
                .cornerRadius(14.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clickable(actionStartActivity(NexusWidgetNavigation.openAiIntent(context, mode = "query"))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Consultar",
                style = TextStyle(
                    color = NexusWidgetColors.Info,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.width(6.dp))

        Box(
            modifier = GlanceModifier
                .background(NexusWidgetColors.AccentNeon)
                .cornerRadius(14.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clickable(
                    actionStartActivity(
                        NexusWidgetNavigation.openAiIntent(context, mode = "create", autoVoice = true)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Voz",
                style = TextStyle(
                    color = NexusWidgetColors.OnAccentNeon,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}
