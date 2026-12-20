package com.nexus.app.ui.screens.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.data.crm.NotyrCrmLead
import com.nexus.app.data.crm.NotyrPhoneLinks
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun HomeCrmRadarCard(
    radarLeads: List<NotyrCrmLead>,
    totalActiveCount: Int,
    onOpenCrmLeads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current

    if (radarLeads.isEmpty()) {
        NexusCard(
            modifier = modifier.fillMaxWidth(),
            elevated = false,
            onClick = onOpenCrmLeads
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContactPhone,
                    contentDescription = null,
                    tint = palette.accentNeon,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nenhum lead ativo no radar",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Toque para cadastrar clientes ou sincronizar sua planilha do Google Sheets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
        return
    }

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        radarLeads.forEachIndexed { index, lead ->
            if (index > 0) {
                HorizontalDivider(
                    color = palette.border,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            val whatsAppUrl = remember(lead.phone) { NotyrPhoneLinks.buildWhatsAppUrl(lead.phone) }
            val dialUri = remember(lead.phone) { NotyrPhoneLinks.buildDialUri(lead.phone) }
            val subtitle = buildList {
                if (lead.company.isNotBlank()) add(lead.company)
                if (lead.nextStep.isNotBlank()) add(lead.nextStep)
                else if (lead.phone.isNotBlank()) add(NotyrPhoneLinks.formatDisplayPhone(lead.phone))
            }.joinToString(" · ")

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenCrmLeads)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = lead.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = lead.status.ifBlank { "Novo" },
                            style = MaterialTheme.typography.labelSmall,
                            color = when (lead.status.lowercase()) {
                                "proposta" -> palette.info
                                "aguardando" -> palette.warning
                                else -> palette.textSecondary
                            },
                            maxLines = 1
                        )
                    }
                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (whatsAppUrl != null) {
                    Surface(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(whatsAppUrl)))
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = palette.positive.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, palette.positive.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = "WhatsApp de ${lead.name}",
                            tint = palette.positive,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(17.dp)
                        )
                    }
                }

                if (dialUri != null) {
                    Surface(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(dialUri)))
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = palette.info.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, palette.info.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = "Ligar para ${lead.name}",
                            tint = palette.info,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(17.dp)
                        )
                    }
                }
            }
        }

        if (totalActiveCount > radarLeads.size) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenCrmLeads),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "+${totalActiveCount - radarLeads.size} ativo(s) no CRM",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentNeon
                )
            }
        }
    }
}
