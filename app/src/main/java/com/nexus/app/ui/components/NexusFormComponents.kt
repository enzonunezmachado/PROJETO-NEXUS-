package com.nexus.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.nexus.app.ui.theme.LocalGlassEnabled
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexusFormSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    headerAction: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalNexusPalette.current
    val metrics = rememberNexusLayoutMetrics()
    val horizontalPad = if (metrics.isUltraCompactPhone) 16.dp else 20.dp
    val containerColor = if (palette.isDark) Color(0xFF0E0E11) else palette.surface
    val scrimColor = Color.Black.copy(alpha = if (palette.isDark) 0.72f else 0.48f)
    val handleColor = if (palette.isDark) Color.White.copy(alpha = 0.24f) else palette.border
    val dividerColor = if (palette.isDark) Color.White.copy(alpha = 0.10f) else palette.border

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = metrics.sheetMaxWidth,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = containerColor,
        contentColor = palette.textPrimary,
        scrimColor = scrimColor,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = if (metrics.isShortLandscape) 8.dp else 12.dp, bottom = 4.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(handleColor)
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .nexusSafeHorizontalInsets(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = modifier
                    .widthIn(max = metrics.sheetMaxWidth)
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = horizontalPad,
                            end = (horizontalPad - 6.dp).coerceAtLeast(10.dp),
                            top = if (metrics.isShortLandscape) 2.dp else 6.dp,
                            bottom = if (metrics.isShortLandscape) 8.dp else 12.dp
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (headerAction != null) {
                            headerAction()
                        } else {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Fechar",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(horizontal = horizontalPad)
                        .padding(bottom = if (footer == null) 24.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (metrics.isShortLandscape) 10.dp else 14.dp),
                    content = content
                )

                if (footer != null) {
                    HorizontalDivider(color = dividerColor)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = horizontalPad,
                                vertical = if (metrics.isShortLandscape) 10.dp else 14.dp
                            ),
                        content = footer
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexusFilterBottomSheet(
    title: String,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    applyLabel: String = "Aplicar",
    clearLabel: String = "Limpar filtros",
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusFormSheet(
        title = title,
        onDismiss = onDismiss,
        modifier = modifier,
        headerAction = {
            TextButton(
                onClick = onClearFilters,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = clearLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.info
                )
            }
        },
        footer = {
            NexusPrimaryButton(
                text = applyLabel,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        },
        scrollable = true,
        content = content
    )
}

@Composable
fun NexusDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = LocalNexusPalette.current.highlight,
    dismissLabel: String? = "Cancelar",
    confirmLabel: String = "Salvar",
    confirmEnabled: Boolean = true,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalNexusPalette.current
    val shape = RoundedCornerShape(24.dp)
    val fillBrush = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF19191F),
                    Color(0xFF0D0D11)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color(0xFFF7F8FA),
                    Color(0xFFE7EAEE)
                )
            )
        }
    }
    val borderBrush = remember(palette.isDark, palette.border) {
        if (palette.isDark) {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        } else {
            Brush.linearGradient(listOf(palette.border, palette.border))
        }
    }

    val metrics = rememberNexusLayoutMetrics()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .nexusSafeHorizontalInsets()
                .imePadding()
                .padding(horizontal = metrics.horizontalPadding, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(fillBrush, shape)
                    .border(BorderStroke(1.dp, borderBrush), shape)
                    .padding(if (metrics.isUltraCompactPhone) 16.dp else 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isDestructive && dismissLabel != null) {
                        Arrangement.SpaceBetween
                    } else {
                        Arrangement.spacedBy(10.dp, Alignment.End)
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissLabel != null) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = dismissLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                        }
                    }
                    NexusPrimaryButton(
                        text = confirmLabel,
                        onClick = onConfirm,
                        enabled = confirmEnabled,
                        isDestructive = isDestructive
                    )
                }
            }
        }
    }
}

@Composable
fun NexusPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val palette = LocalNexusPalette.current
    val useAppleGlass = LocalGlassEnabled.current && !isDestructive
    if (useAppleGlass) {
        AppleGlassButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            enabled = enabled,
            emphasized = true,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }
    val containerColor = if (isDestructive) palette.danger else palette.highlight
    val contentColor = if (isDestructive) {
        Color.White
    } else if (palette.isDark) {
        palette.background
    } else {
        Color.White
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.30f),
            disabledContentColor = contentColor.copy(alpha = 0.60f)
        )
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NexusSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val palette = LocalNexusPalette.current
    val useAppleGlass = LocalGlassEnabled.current
    if (useAppleGlass) {
        AppleGlassButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            enabled = enabled,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }
    val borderColor = if (palette.isDark) Color.White.copy(alpha = 0.18f) else palette.border
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NexusTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    errorText: String? = null,
    supportingText: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val palette = LocalNexusPalette.current
    val isError = errorText != null

    val colors = if (palette.isDark) {
        OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color(0xFF15151A),
            unfocusedContainerColor = Color(0xFF101014),
            errorContainerColor = palette.danger.copy(alpha = 0.08f),
            disabledContainerColor = Color(0xFF0D0D10),
            focusedBorderColor = palette.highlight,
            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
            errorBorderColor = palette.danger,
            focusedLabelColor = palette.highlight,
            unfocusedLabelColor = palette.textSecondary,
            errorLabelColor = palette.danger,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            errorTextColor = palette.textPrimary,
            cursorColor = palette.highlight,
            errorCursorColor = palette.danger,
            focusedPlaceholderColor = palette.textSecondary.copy(alpha = 0.72f),
            unfocusedPlaceholderColor = palette.textSecondary.copy(alpha = 0.72f),
            focusedLeadingIconColor = palette.textPrimary,
            unfocusedLeadingIconColor = palette.textSecondary,
            focusedTrailingIconColor = palette.textPrimary,
            unfocusedTrailingIconColor = palette.textSecondary
        )
    } else {
        OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White.copy(alpha = 0.90f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.72f),
            errorContainerColor = palette.danger.copy(alpha = 0.06f),
            disabledContainerColor = palette.surfaceElevated.copy(alpha = 0.50f),
            focusedBorderColor = palette.highlight,
            unfocusedBorderColor = palette.border,
            errorBorderColor = palette.danger,
            focusedLabelColor = palette.highlight,
            unfocusedLabelColor = palette.textSecondary,
            errorLabelColor = palette.danger,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            errorTextColor = palette.textPrimary,
            cursorColor = palette.highlight,
            errorCursorColor = palette.danger,
            focusedPlaceholderColor = palette.textSecondary,
            unfocusedPlaceholderColor = palette.textSecondary,
            focusedLeadingIconColor = palette.textPrimary,
            unfocusedLeadingIconColor = palette.textSecondary,
            focusedTrailingIconColor = palette.textPrimary,
            unfocusedTrailingIconColor = palette.textSecondary
        )
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        isError = isError,
        label = { Text(label) },
        placeholder = placeholder?.let { hint -> { Text(hint) } },
        supportingText = when {
            errorText != null -> {
                {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.danger
                    )
                }
            }
            supportingText != null -> {
                {
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
            else -> null
        },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(16.dp),
        colors = colors
    )
}

@Composable
fun NexusSelectField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Selecionar",
    leadingDotColor: Color? = null,
    errorText: String? = null,
    enabled: Boolean = true
) {
    val palette = LocalNexusPalette.current
    val shape = RoundedCornerShape(16.dp)
    val containerColor = if (palette.isDark) {
        if (errorText != null) palette.danger.copy(alpha = 0.08f) else Color(0xFF101014)
    } else {
        if (errorText != null) palette.danger.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.72f)
    }
    val borderColor = when {
        errorText != null -> palette.danger
        palette.isDark -> Color.White.copy(alpha = 0.16f)
        else -> palette.border
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clip(shape)
                .background(containerColor, shape)
                .border(BorderStroke(1.dp, borderColor), shape)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (leadingDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(leadingDotColor)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (errorText != null) palette.danger else palette.textSecondary
                    )
                    Text(
                        text = value.ifBlank { placeholder },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (value.isBlank()) palette.textSecondary else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        if (errorText != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.danger,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
fun <T> NexusSelectionDialog(
    title: String,
    options: List<T>,
    selected: T?,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    dotColorOf: ((T) -> Color?)? = null,
    emptyMessage: String = "Nenhuma opção disponível."
) {
    val palette = LocalNexusPalette.current
    val shape = RoundedCornerShape(24.dp)
    val fillBrush = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.verticalGradient(listOf(Color(0xFF19191F), Color(0xFF0D0D11)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFF7F8FA), Color(0xFFE7EAEE)))
        }
    }
    val borderBrush = remember(palette.isDark, palette.border) {
        if (palette.isDark) {
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f)))
        } else {
            Brush.linearGradient(listOf(palette.border, palette.border))
        }
    }

    val metrics = rememberNexusLayoutMetrics()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .nexusSafeHorizontalInsets()
                .imePadding()
                .padding(horizontal = metrics.horizontalPadding, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(fillBrush, shape)
                    .border(BorderStroke(1.dp, borderBrush), shape)
                    .padding(if (metrics.isUltraCompactPhone) 16.dp else 20.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (options.isEmpty()) {
                        Text(
                            text = emptyMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        options.forEach { option ->
                            val isSelected = option == selected
                            val rowShape = RoundedCornerShape(14.dp)
                            val rowBg = when {
                                isSelected && palette.isDark -> Color.White.copy(alpha = 0.14f)
                                isSelected -> palette.highlight.copy(alpha = 0.12f)
                                else -> Color.Transparent
                            }
                            val dotColor = dotColorOf?.invoke(option)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(rowShape)
                                    .background(rowBg, rowShape)
                                    .clickable {
                                        onSelect(option)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (dotColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                    Text(
                                        text = labelOf(option),
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = palette.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Selecionado",
                                        tint = palette.highlight,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Fechar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NexusSnackbar(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val shape = RoundedCornerShape(18.dp)
    val bgBrush = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF1D1D24).copy(alpha = 0.96f),
                    Color(0xFF141418).copy(alpha = 0.96f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color(0xFFF6F7F9).copy(alpha = 0.97f),
                    Color(0xFFECEFF3).copy(alpha = 0.97f)
                )
            )
        }
    }
    val borderColor = if (palette.isDark) Color.White.copy(alpha = 0.18f) else palette.border

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = shape,
            color = Color.Transparent,
            shadowElevation = if (palette.isDark) 8.dp else 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgBrush, shape)
                    .border(BorderStroke(1.dp, borderColor), shape)
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = snackbarData.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                val actionLabel = snackbarData.visuals.actionLabel
                if (!actionLabel.isNullOrBlank()) {
                    TextButton(
                        onClick = { snackbarData.performAction() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.highlight
                        )
                    }
                }
                if (snackbarData.visuals.withDismissAction) {
                    IconButton(
                        onClick = { snackbarData.dismiss() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Fechar aviso",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NexusSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val palette = LocalNexusPalette.current
    val colors = if (palette.isDark) {
        SwitchDefaults.colors(
            checkedThumbColor = palette.highlight,
            checkedTrackColor = Color.White.copy(alpha = 0.24f),
            checkedBorderColor = Color.White.copy(alpha = 0.42f),
            uncheckedThumbColor = palette.textSecondary,
            uncheckedTrackColor = Color(0xFF16161A),
            uncheckedBorderColor = Color.White.copy(alpha = 0.18f),
            disabledCheckedThumbColor = palette.highlight.copy(alpha = 0.45f),
            disabledCheckedTrackColor = Color.White.copy(alpha = 0.12f),
            disabledCheckedBorderColor = Color.White.copy(alpha = 0.20f),
            disabledUncheckedThumbColor = palette.textSecondary.copy(alpha = 0.45f),
            disabledUncheckedTrackColor = Color(0xFF121215),
            disabledUncheckedBorderColor = Color.White.copy(alpha = 0.10f)
        )
    } else {
        SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = palette.highlight.copy(alpha = 0.84f),
            checkedBorderColor = palette.highlight,
            uncheckedThumbColor = palette.textSecondary,
            uncheckedTrackColor = palette.surfaceElevated,
            uncheckedBorderColor = palette.border,
            disabledCheckedThumbColor = Color.White.copy(alpha = 0.70f),
            disabledCheckedTrackColor = palette.highlight.copy(alpha = 0.35f),
            disabledCheckedBorderColor = palette.highlight.copy(alpha = 0.35f),
            disabledUncheckedThumbColor = palette.textSecondary.copy(alpha = 0.50f),
            disabledUncheckedTrackColor = palette.surfaceElevated.copy(alpha = 0.50f),
            disabledUncheckedBorderColor = palette.border.copy(alpha = 0.50f)
        )
    }

    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = colors
    )
}

/**
 * Seção expansível (divulgação progressiva — Lei de Hick / Lei de Miller) com alvo de toque mínimo de 48dp
 * e resumo discreto das opções configuradas quando recolhida.
 */
@Composable
fun NexusCollapsibleSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalNexusPalette.current
    val shape = RoundedCornerShape(18.dp)
    val bgColor = if (palette.isDark) Color(0xFF121216) else palette.surfaceElevated.copy(alpha = 0.72f)
    val borderColor = if (palette.isDark) Color.White.copy(alpha = 0.12f) else palette.border

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgColor, shape)
            .border(BorderStroke(1.dp, borderColor), shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!expanded && !summary.isNullOrBlank()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Recolher $title" else "Expandir $title",
                tint = palette.textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}
