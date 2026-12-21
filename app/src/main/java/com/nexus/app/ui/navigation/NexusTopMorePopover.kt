package com.nexus.app.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.app.domain.attention.AttentionSeverity
import com.nexus.app.domain.attention.AttentionSignal
import com.nexus.app.domain.attention.DrawerAttentionKey
import com.nexus.app.ui.components.AnimatedAttentionIcon
import com.nexus.app.ui.components.AttentionIconMotion
import com.nexus.app.ui.components.AttentionPulseDot
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
import com.nexus.app.ui.components.toSemanticColor
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics

private data class PopoverMenuEntry(
    val icon: ImageVector,
    val label: String,
    val iconTint: Color? = null,
    val signal: AttentionSignal? = null,
    val iconMotion: AttentionIconMotion = AttentionIconMotion.NONE,
    val onClick: () -> Unit
)

@Composable
internal fun NexusTopMorePopover(
    visible: Boolean,
    userName: String,
    drawerSignals: Map<DrawerAttentionKey, AttentionSignal> = emptyMap(),
    onDismiss: () -> Unit,
    onOpenSmartInput: () -> Unit = {},
    onOpenGlobalSearch: () -> Unit = {},
    onOpenCrmLeads: () -> Unit,
    onOpenPlanning: () -> Unit,
    onOpenRoutineAssistant: () -> Unit,
    onOpenQuoteLibrary: () -> Unit,
    onOpenCustomizeDashboard: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenWorkout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val cleanName = userName.trim().ifEmpty { "Enzo" }
    val avatarInitial = cleanName.first().uppercaseChar().toString()

    val runAndDismiss: (() -> Unit) -> () -> Unit = { action ->
        {
            onDismiss()
            action()
        }
    }

    val workoutSignal = drawerSignals[DrawerAttentionKey.WORKOUT]
    val crmSignal = drawerSignals[DrawerAttentionKey.CRM]
    val goalsSignal = drawerSignals[DrawerAttentionKey.GOALS]
    val routineSignal = drawerSignals[DrawerAttentionKey.ROUTINE]
    val backupSignal = drawerSignals[DrawerAttentionKey.BACKUP]

    val modulesEntries = listOf(
        PopoverMenuEntry(
            icon = Icons.Outlined.FitnessCenter,
            label = "Treino",
            iconTint = palette.positive,
            signal = workoutSignal,
            iconMotion = AttentionIconMotion.LIFT_VERTICAL,
            onClick = runAndDismiss(onOpenWorkout)
        ),
        PopoverMenuEntry(
            icon = Icons.Outlined.ContactPhone,
            label = "CRM & Leads",
            iconTint = palette.accentNeon,
            signal = crmSignal,
            iconMotion = AttentionIconMotion.PULSE,
            onClick = runAndDismiss(onOpenCrmLeads)
        ),
        PopoverMenuEntry(
            icon = Icons.Outlined.Flag,
            label = "Planejamento e Objetivos",
            iconTint = palette.warning,
            signal = goalsSignal,
            iconMotion = AttentionIconMotion.PULSE,
            onClick = runAndDismiss(onOpenPlanning)
        ),
        PopoverMenuEntry(
            icon = Icons.Outlined.NotificationsActive,
            label = "Assistente de Rotina",
            iconTint = if (routineSignal?.isActive == true) routineSignal.severity.toSemanticColor(palette) else null,
            signal = routineSignal,
            iconMotion = AttentionIconMotion.BELL_SWING,
            onClick = runAndDismiss(onOpenRoutineAssistant)
        ),
        PopoverMenuEntry(
            icon = Icons.Outlined.FormatQuote,
            label = "Biblioteca de Frases",
            onClick = runAndDismiss(onOpenQuoteLibrary)
        )
    )

    val customizationEntries = listOf(
        PopoverMenuEntry(
            icon = Icons.Outlined.DashboardCustomize,
            label = "Personalizar Dashboard",
            iconTint = palette.info,
            onClick = runAndDismiss(onOpenCustomizeDashboard)
        ),
        PopoverMenuEntry(
            icon = Icons.Outlined.Widgets,
            label = "Widgets da Tela Inicial",
            onClick = runAndDismiss(onOpenWidgets)
        ),
        PopoverMenuEntry(
            icon = Icons.Outlined.Settings,
            label = "Configurações",
            onClick = runAndDismiss(onOpenSettings)
        )
    )

    val systemEntries = listOf(
        PopoverMenuEntry(
            icon = Icons.Outlined.Backup,
            label = "Backup e Restauração",
            signal = backupSignal,
            iconMotion = AttentionIconMotion.BREATH_ALPHA,
            onClick = runAndDismiss(onOpenBackup)
        ),
        PopoverMenuEntry(
            icon = Icons.Outlined.BugReport,
            label = "Diagnóstico",
            onClick = runAndDismiss(onOpenDiagnostics)
        )
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val metrics = rememberNexusLayoutMetrics(maxWidth, maxHeight)
        val topAnchorOffset = if (metrics.isShortLandscape) 52.dp else 62.dp
        val maxMenuHeight = (maxHeight - topAnchorOffset - 24.dp).coerceAtLeast(220.dp)

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(durationMillis = 150)),
            exit = fadeOut(animationSpec = tween(durationMillis = 120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (palette.isDark) 0.36f else 0.20f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .nexusSafeHorizontalInsets()
                .padding(
                    top = topAnchorOffset,
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    bottom = 16.dp
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = metrics.listMaxWidth)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopEnd
            ) {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(160, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.94f,
                            transformOrigin = TransformOrigin(1f, 0f),
                            animationSpec = tween(170, easing = FastOutSlowInEasing)
                        ) +
                        slideInVertically(
                            initialOffsetY = { -10 },
                            animationSpec = tween(170, easing = FastOutSlowInEasing)
                        ),
                    exit = fadeOut(tween(120)) +
                        scaleOut(
                            targetScale = 0.95f,
                            transformOrigin = TransformOrigin(1f, 0f),
                            animationSpec = tween(120)
                        ) +
                        slideOutVertically(
                            targetOffsetY = { -8 },
                            animationSpec = tween(120)
                        )
                ) {
                    val containerColor = if (palette.isDark) {
                        palette.surface.copy(alpha = 0.96f)
                    } else {
                        palette.surfaceElevated.copy(alpha = 0.98f)
                    }
                    val borderColor = if (palette.isDark) {
                        palette.highlight.copy(alpha = 0.14f)
                    } else {
                        palette.border
                    }

                    Surface(
                        modifier = Modifier
                            .width(284.dp)
                            .heightIn(max = maxMenuHeight),
                        shape = RoundedCornerShape(20.dp),
                        color = containerColor,
                        border = BorderStroke(1.dp, borderColor),
                        shadowElevation = if (palette.isDark) 18.dp else 12.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp)
                        ) {
                            Surface(
                                onClick = runAndDismiss(onOpenSettings),
                                shape = RoundedCornerShape(14.dp),
                                color = palette.surfaceElevated.copy(alpha = if (palette.isDark) 0.90f else 0.72f),
                                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(palette.highlight.copy(alpha = if (palette.isDark) 0.12f else 0.10f))
                                            .border(
                                                BorderStroke(1.dp, palette.highlight.copy(alpha = 0.22f)),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = avatarInitial,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = palette.textPrimary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cleanName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "NOTYR · Workspace local",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Ações rápidas que saíram do header minimalista
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PopoverQuickActionTile(
                                    label = "NOTYR IA",
                                    onClick = runAndDismiss(onOpenSmartInput),
                                    modifier = Modifier.weight(1f),
                                    leadingIcon = {
                                        NexusGeminiSparkleIcon(size = 15.dp, tint = palette.highlight)
                                    }
                                )
                                PopoverQuickActionTile(
                                    label = "Buscar",
                                    onClick = runAndDismiss(onOpenGlobalSearch),
                                    modifier = Modifier.weight(1f),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = palette.highlight,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            PopoverSectionLabel(text = "MÓDULOS")
                            modulesEntries.forEach { entry ->
                                PopoverMenuRow(entry = entry)
                            }

                            HorizontalDivider(
                                color = palette.border.copy(alpha = 0.65f),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                            PopoverSectionLabel(text = "PERSONALIZAÇÃO")
                            customizationEntries.forEach { entry ->
                                PopoverMenuRow(entry = entry)
                            }

                            HorizontalDivider(
                                color = palette.border.copy(alpha = 0.65f),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                            PopoverSectionLabel(text = "DADOS & SISTEMA")
                            systemEntries.forEach { entry ->
                                PopoverMenuRow(entry = entry)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopoverQuickActionTile(
    label: String,
    onClick: () -> Unit,
    leadingIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = palette.highlight.copy(alpha = if (palette.isDark) 0.08f else 0.06f),
        border = BorderStroke(1.dp, palette.highlight.copy(alpha = if (palette.isDark) 0.18f else 0.14f)),
        modifier = modifier.heightIn(min = 42.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            leadingIcon()
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PopoverSectionLabel(text: String) {
    val palette = LocalNexusPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        ),
        color = palette.textSecondary.copy(alpha = 0.78f),
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun PopoverMenuRow(entry: PopoverMenuEntry) {
    val palette = LocalNexusPalette.current
    val activeSignal = entry.signal?.takeIf { it.isActive }
    val severity = activeSignal?.severity ?: AttentionSeverity.NONE
    val signalColor = severity.toSemanticColor(palette)
    val rowShape = RoundedCornerShape(12.dp)

    val rowModifier = Modifier
        .fillMaxWidth()
        .clip(rowShape)
        .then(
            if (activeSignal != null) {
                Modifier
                    .background(signalColor.copy(alpha = 0.08f), rowShape)
                    .border(BorderStroke(1.dp, signalColor.copy(alpha = 0.24f)), rowShape)
            } else {
                Modifier
            }
        )
        .clickable(onClick = entry.onClick)
        .padding(horizontal = 10.dp, vertical = 9.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedAttentionIcon(
            imageVector = entry.icon,
            contentDescription = null,
            tint = if (activeSignal != null) {
                entry.iconTint ?: signalColor
            } else {
                entry.iconTint ?: palette.textSecondary
            },
            severity = severity,
            motion = entry.iconMotion,
            size = 17.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (activeSignal != null) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 13.sp
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (activeSignal != null && activeSignal.reason.isNotBlank()) {
                Text(
                    text = activeSignal.reason,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = signalColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (activeSignal != null) {
            AttentionPulseDot(
                severity = severity,
                palette = palette,
                size = 7.dp
            )
        }
    }
}
