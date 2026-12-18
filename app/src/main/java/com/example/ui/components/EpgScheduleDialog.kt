package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LiveRed
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EpgScheduleDialog(
    channel: ChannelEntity,
    programs: List<EpgProgramEntity>,
    onDismiss: () -> Unit
) {
    val palette = TivonTheme.colors
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale("tr", "TR")) }
    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale("tr", "TR")) }
    val nowMs = System.currentTimeMillis()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .testTag("epg_schedule_dialog"),
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.eventNote,
                        contentDescription = "Yayın Akışı",
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Yayın Akışı (EPG)",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.primary
                        )
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("epg_close_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.close,
                            contentDescription = "Kapat",
                            tint = palette.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.surfaceBorder)
                Spacer(modifier = Modifier.height(8.dp))

                if (programs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = AppIcons.liveTv,
                                contentDescription = null,
                                tint = palette.textDim,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Bu kanal için eşleşen EPG verisi bulunamadı.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            if (channel.tvgId.isNotBlank()) {
                                Text(
                                    text = "tvg-id: ${channel.tvgId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textDim
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(programs) { prog ->
                            val isLive = prog.startTimeMs <= nowMs && prog.stopTimeMs > nowMs
                            val progress = if (isLive) {
                                ((nowMs - prog.startTimeMs).toFloat() /
                                    (prog.stopTimeMs - prog.startTimeMs).coerceAtLeast(1L).toFloat())
                                    .coerceIn(0f, 1f)
                            } else 0f

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isLive) palette.container else palette.surfaceCard,
                                border = BorderStroke(1.dp, if (isLive) palette.primary else palette.surfaceBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${dateFmt.format(Date(prog.startTimeMs))} • ${timeFmt.format(Date(prog.startTimeMs))} - ${timeFmt.format(Date(prog.stopTimeMs))}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isLive) palette.primary else palette.textSecondary
                                        )
                                        if (isLive) {
                                            Box(
                                                modifier = Modifier
                                                    .background(LiveRed, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "CANLI",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PureBlack
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = prog.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
                                    )
                                    if (prog.category.isNotBlank()) {
                                        Text(
                                            text = prog.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textDim
                                        )
                                    }
                                    if (prog.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = prog.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isLive) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp),
                                            color = palette.primary,
                                            trackColor = PureBlack
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
