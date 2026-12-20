package com.nexus.app.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.DailyQuoteSelection
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.nexusTactileClickable
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun GreetingBlock(
    userName: String,
    greetingTemplate: String,
    formattedDate: String,
    showDate: Boolean,
    quoteSelection: DailyQuoteSelection?,
    showQuoteAuthor: Boolean,
    useSubtleColor: Boolean = false,
    onOpenQuoteLibrary: () -> Unit,
    onCustomize: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val softScrimColor = if (palette.isDark) {
        Color.Black.copy(alpha = 0.58f)
    } else {
        palette.background.copy(alpha = 0.62f)
    }
    val softSecondaryText = palette.textPrimary.copy(alpha = 0.78f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = DateTimeUtils.formatGreeting(userName, greetingTemplate),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp),
                onClick = onCustomize
            ) {
                Icon(
                    imageVector = Icons.Outlined.DashboardCustomize,
                    contentDescription = "Personalizar dashboard",
                    tint = if (useSubtleColor) palette.info else palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (showDate) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(softScrimColor)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.bodyMedium,
                    color = softSecondaryText
                )
            }
        }
        if (quoteSelection != null && quoteSelection.quote != null) {
            Spacer(modifier = Modifier.height(2.dp))
            InlineHeaderQuoteText(
                selection = quoteSelection,
                showAuthor = showQuoteAuthor,
                onClick = onOpenQuoteLibrary
            )
        }
    }
}

@Composable
internal fun InlineHeaderQuoteText(
    selection: DailyQuoteSelection,
    showAuthor: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val quote = selection.quote ?: return
    val text = buildString {
        append("\"${quote.text}\"")
        if (showAuthor && quote.author.isNotBlank()) {
            append(" — ${quote.author}")
        }
    }
    val softScrimColor = if (palette.isDark) {
        Color.Black.copy(alpha = 0.58f)
    } else {
        palette.background.copy(alpha = 0.62f)
    }
    val softQuoteColor = palette.textPrimary.copy(alpha = 0.78f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(12.dp))
            .background(softScrimColor)
            .nexusTactileClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(palette.textPrimary.copy(alpha = 0.28f))
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontStyle = FontStyle.Italic
            ),
            color = softQuoteColor,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
