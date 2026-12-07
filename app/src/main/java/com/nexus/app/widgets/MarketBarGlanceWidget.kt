package com.nexus.app.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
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
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.nexus.app.data.market.FileMarketHistoryStore
import com.nexus.app.data.market.SharedPreferencesMarketQuoteStore
import com.nexus.app.data.market.SharedPreferencesMarketWatchlistStore
import com.nexus.app.domain.model.MarketHistoryRange
import java.text.NumberFormat
import java.util.Locale

class MarketBarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MarketBarGlanceWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        NexusWidgetConfigStore.delete(context, appWidgetIds)
    }
}

private data class MarketWidgetAssetItem(
    val code: String,
    val shortCode: String,
    val priceLabel: String,
    val changeLabel: String,
    val isPositive: Boolean,
    val sparkline: Bitmap?
)

class MarketBarGlanceWidget : GlanceAppWidget() {
    companion object {
        private val BAR_COMPACT = DpSize(240.dp, 56.dp)
        private val BAR_TALL = DpSize(280.dp, 120.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(BAR_COMPACT, BAR_TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val config = NexusWidgetConfigStore.load(context, appWidgetId, NexusWidgetType.MARKET_BAR)

        val watchlist = SharedPreferencesMarketWatchlistStore(context).loadFavoriteCodes()
        val codes = (watchlist.ifEmpty { listOf("USD-BRL", "BTC-USD", "IBOV") })
            .distinct()
            .take(config.marketMaxAssets.coerceIn(1, 3))

        val quoteStore = SharedPreferencesMarketQuoteStore(context)
        val historyStore = FileMarketHistoryStore(context)

        val items = codes.mapNotNull { code ->
            val quote = quoteStore.loadRecord(code)?.lastValidQuote ?: return@mapNotNull null
            val allHistory = historyStore.loadAllForAsset(code)
            val series = allHistory[MarketHistoryRange.SEVEN_DAYS]?.series
                ?: allHistory[MarketHistoryRange.ONE_DAY]?.series
                ?: allHistory.values.firstOrNull()?.series
            val points = series?.points?.map { it.price }.orEmpty()
            val pct = quote.changePercent ?: 0.0
            val isPositive = pct >= 0.0
            val strokeColor = if (isPositive) 0xFF34C759.toInt() else 0xFFE5484D.toInt()
            val fillColor = if (isPositive) 0x4434C759 else 0x44E5484D
            val spark = WidgetBitmapHelper.renderSparklineBitmap(
                values = points,
                widthPx = 140,
                heightPx = 44,
                strokeColorArgb = strokeColor,
                fillTopArgb = fillColor
            )
            MarketWidgetAssetItem(
                code = code,
                shortCode = code.substringBefore("-"),
                priceLabel = formatMarketPrice(quote.price, quote.quoteCurrency),
                changeLabel = formatMarketPct(pct),
                isPositive = isPositive,
                sparkline = spark
            )
        }

        provideContent {
            val isTall = LocalSize.current.height >= 100.dp
            MarketBarContent(
                context = context,
                items = items,
                isTall = isTall
            )
        }
    }
}

@Composable
private fun MarketBarContent(
    context: Context,
    items: List<MarketWidgetAssetItem>,
    isTall: Boolean
) {
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(NexusWidgetColors.Background)
            .cornerRadius(20.dp)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (items.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(NexusWidgetColors.Surface)
                    .cornerRadius(14.dp)
                    .padding(horizontal = 12.dp)
                    .clickable(actionStartActivity(NexusWidgetNavigation.openFinanceIntent(context))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "MERCADO · Abra o app para sincronizar seus ativos favoritos",
                    style = TextStyle(color = NexusWidgetColors.TextSecondary, fontSize = 11.sp),
                    maxLines = 1
                )
            }
            return@Row
        }

        items.forEachIndexed { idx, item ->
            if (idx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .background(NexusWidgetColors.Surface)
                    .cornerRadius(14.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clickable(actionStartActivity(NexusWidgetNavigation.openMarketAssetIntent(context, item.code))),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.shortCode,
                        style = TextStyle(
                            color = NexusWidgetColors.Highlight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight(),
                        maxLines = 1
                    )
                    Text(
                        text = item.changeLabel,
                        style = TextStyle(
                            color = if (item.isPositive) NexusWidgetColors.Positive else NexusWidgetColors.Danger,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                Text(
                    text = item.priceLabel,
                    style = TextStyle(
                        color = NexusWidgetColors.TextPrimary,
                        fontSize = if (isTall) 13.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                if (item.sparkline != null) {
                    Spacer(modifier = GlanceModifier.height(if (isTall) 6.dp else 2.dp))
                    Image(
                        provider = ImageProvider(item.sparkline),
                        contentDescription = item.shortCode,
                        contentScale = ContentScale.FillBounds,
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .height(if (isTall) 32.dp else 14.dp)
                    )
                }
            }
        }
    }
}

private fun formatMarketPrice(price: Double, quoteCurrency: String): String {
    val br = Locale("pt", "BR")
    val nf = NumberFormat.getNumberInstance(br).apply {
        minimumFractionDigits = if (price >= 100.0) 0 else 2
        maximumFractionDigits = if (price >= 100.0) 0 else 2
    }
    return when (quoteCurrency.uppercase(Locale.US)) {
        "BRL" -> "R$ ${nf.format(price)}"
        "USD" -> "$${nf.format(price)}"
        else -> nf.format(price)
    }
}

private fun formatMarketPct(pct: Double): String {
    val sign = if (pct >= 0.0) "+" else ""
    return String.format(Locale("pt", "BR"), "%s%.1f%%", sign, pct)
}
