package com.nexus.app.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.domain.model.NexusDateFormat
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.AmbientGlowIntensity
import com.nexus.app.ui.theme.DashboardToneMode
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore

@Composable
internal fun SettingsVisualExperienceCard() {
    val palette = LocalNexusPalette.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Efeito Vidro (Estilo Apple)",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "Ativa transparência e desfoque em tempo real nos botões",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            NexusSwitch(
                checked = visualPrefs.isGlassEffectEnabled,
                onCheckedChange = NexusVisualPreferencesStore::setGlassEffectEnabled
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Iluminação ambiente (Ambient Glow)",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "Projeta luz suave atrás dos cartões de eventos a partir das cores da capa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            NexusSwitch(
                checked = visualPrefs.ambientGlowEnabled,
                onCheckedChange = NexusVisualPreferencesStore::setAmbientGlowEnabled
            )
        }

        if (visualPrefs.ambientGlowEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Intensidade da iluminação",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            NexusGlassSegmentedControl(
                options = AmbientGlowIntensity.entries.toList(),
                selected = visualPrefs.ambientGlowIntensity,
                labelOf = { it.label },
                onSelect = NexusVisualPreferencesStore::setAmbientGlowIntensity,
                modifier = Modifier.fillMaxWidth(),
                compact = true
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Influência no ambiente: ${(visualPrefs.ambientGlowScale * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
            Slider(
                value = visualPrefs.ambientGlowScale,
                onValueChange = NexusVisualPreferencesStore::setAmbientGlowScale,
                valueRange = 0.4f..2.2f,
                colors = SliderDefaults.colors(
                    thumbColor = palette.highlight,
                    activeTrackColor = palette.highlight,
                    inactiveTrackColor = palette.border
                )
            )
            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Glow monocromático em capas P&B",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Quando desligado, mantém o brilho ambiente com os tons reais da fotografia.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                NexusSwitch(
                    checked = visualPrefs.ambientGlowMonochromeForMonoCovers,
                    onCheckedChange = NexusVisualPreferencesStore::setAmbientGlowMonochromeForMonoCovers
                )
            }
        }

        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 10.dp))
        Text(
            text = "Aparência do painel inicial",
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        NexusGlassSegmentedControl(
            options = DashboardToneMode.entries.toList(),
            selected = visualPrefs.dashboardToneMode,
            labelOf = { it.label },
            onSelect = NexusVisualPreferencesStore::setDashboardToneMode,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun SettingsGreetingCard(
    settings: SettingsEntity,
    personalization: PersonalizationSettingsEntity,
    userNameInput: String,
    onUserNameChange: (String) -> Unit,
    greetingTemplateInput: String,
    onGreetingTemplateChange: (String) -> Unit,
    onSaveSettings: (userName: String, darkTheme: Boolean) -> Unit,
    onSaveGreetingAndPresentation: (
        greetingEnabled: Boolean,
        greetingTemplate: String,
        dateFormatPattern: NexusDateFormat,
        showDailyQuoteOnDashboard: Boolean,
        compactDashboardMode: Boolean,
        showMetricSummaryOnDashboard: Boolean
    ) -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Efeito Vidro (Estilo Apple)",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "Ativa transparência e desfoque em tempo real nos botões",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            NexusSwitch(
                checked = visualPrefs.isGlassEffectEnabled,
                onCheckedChange = NexusVisualPreferencesStore::setGlassEffectEnabled
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Exibir saudação no dashboard", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    text = DateTimeUtils.formatGreeting(userNameInput.ifBlank { settings.userName }, greetingTemplateInput),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.info
                )
            }
            NexusSwitch(
                checked = personalization.greetingEnabled,
                onCheckedChange = { enabled ->
                    onSaveGreetingAndPresentation(
                        enabled,
                        personalization.greetingTemplate,
                        personalization.dateFormatPattern,
                        personalization.showDailyQuoteOnDashboard,
                        personalization.compactDashboardMode,
                        personalization.showMetricSummaryOnDashboard
                    )
                }
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        NexusTextField(
            value = userNameInput,
            onValueChange = onUserNameChange,
            label = "Nome de exibição",
            singleLine = true
        )
        Spacer(modifier = Modifier.height(10.dp))
        NexusTextField(
            value = greetingTemplateInput,
            onValueChange = onGreetingTemplateChange,
            label = "Texto da saudação",
            supportingText = "Use AUTO para bom dia/tarde/noite automático ou escreva um texto usando {nome}.",
            singleLine = true
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexusPrimaryButton(
                text = "Salvar saudação",
                onClick = {
                    onSaveSettings(userNameInput, settings.darkTheme)
                    onSaveGreetingAndPresentation(
                        personalization.greetingEnabled,
                        greetingTemplateInput,
                        personalization.dateFormatPattern,
                        personalization.showDailyQuoteOnDashboard,
                        personalization.compactDashboardMode,
                        personalization.showMetricSummaryOnDashboard
                    )
                },
                modifier = Modifier.weight(1f)
            )
            if (greetingTemplateInput != "AUTO") {
                NexusSecondaryButton(
                    text = "Usar AUTO",
                    onClick = {
                        onGreetingTemplateChange("AUTO")
                        onSaveGreetingAndPresentation(
                            personalization.greetingEnabled,
                            "AUTO",
                            personalization.dateFormatPattern,
                            personalization.showDailyQuoteOnDashboard,
                            personalization.compactDashboardMode,
                            personalization.showMetricSummaryOnDashboard
                        )
                    }
                )
            }
        }
    }
}

@Composable
internal fun SettingsCategoryCard(
    category: CategoryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val catColor = parseHexColorOrDefault(category.colorHex, palette.textSecondary)
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(catColor)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = category.scope.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = "Editar categoria", tint = palette.textPrimary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir categoria", tint = palette.danger)
            }
        }
    }
}
