package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.IpTvDatabase
import com.example.data.local.SqlQueryResult
import com.example.data.local.SqlTableStats
import com.example.data.local.WatchHistoryEntity
import com.example.storage.StorageManagerHelper
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LiveRed
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WatchHistoryDialog(
    history: List<WatchHistoryEntity>,
    onResume: (WatchHistoryEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = TivonTheme.colors
    val dateFmt = remember { SimpleDateFormat("dd.MM HH:mm", Locale("tr", "TR")) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .testTag("watch_history_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.history,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "İzleme Geçmişi",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primary,
                        modifier = Modifier.weight(1f)
                    )
                    if (history.isNotEmpty()) {
                        IconButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("clear_watch_history_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.deleteForever,
                                contentDescription = "Tüm Geçmişi Temizle",
                                tint = LiveRed
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(AppIcons.close, contentDescription = "Kapat", tint = palette.textSecondary)
                    }
                }
                HorizontalDivider(color = palette.surfaceBorder)
                Spacer(modifier = Modifier.height(8.dp))

                if (history.isEmpty()) {
                    Text(
                        text = "Henüz kaydedilmiş bir yayın bulunmuyor.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(vertical = 28.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(history, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.surfaceCard,
                                border = BorderStroke(1.dp, palette.surfaceBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onResume(item)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val meta = buildString {
                                            append(dateFmt.format(Date(item.watchedAtMs)))
                                            if (item.groupTitle.isNotBlank()) {
                                                append(" • ")
                                                append(item.groupTitle)
                                            }
                                        }
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textDim,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onResume(item)
                                            onDismiss()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.playArrow,
                                            contentDescription = "Yayını Oynat",
                                            tint = palette.primary
                                        )
                                    }
                                    IconButton(onClick = { onDeleteItem(item.id) }) {
                                        Icon(
                                            imageVector = AppIcons.delete,
                                            contentDescription = "Kaydı Sil",
                                            tint = LiveRed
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

@Composable
fun SqlDatabaseDialog(
    stats: SqlTableStats,
    queryResult: SqlQueryResult?,
    onRefreshStats: () -> Unit,
    onOptimize: () -> Unit,
    onExportBackup: ((File) -> Unit) -> Unit,
    onClearEpg: () -> Unit,
    onClearHistory: () -> Unit,
    onRunQuery: (String) -> Unit,
    onClearResult: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    var sqlInput by remember {
        mutableStateOf("SELECT id, name, channelCount FROM playlists LIMIT 20")
    }

    val presets = remember {
        listOf(
            "Listeler" to "SELECT id, name, sourceType, channelCount FROM playlists LIMIT 20",
            "Kanallar" to "SELECT id, name, groupTitle, isFavorite FROM channels LIMIT 25",
            "Favori" to "SELECT name, groupTitle FROM channels WHERE isFavorite = 1 LIMIT 25",
            "Geçmiş" to "SELECT title, groupTitle, watchedAtMs FROM watch_history ORDER BY watchedAtMs DESC LIMIT 20",
            "EPG" to "SELECT epgChannelId, title FROM epg_programs LIMIT 20",
            "Tablolar" to "SELECT name FROM sqlite_master WHERE type='table'"
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .testTag("sql_database_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(AppIcons.storage, contentDescription = null, tint = palette.primary, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SQL Veritabanı",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primary
                        )
                        Text(
                            text = "SQLite v2 • ${StorageManagerHelper.formatSize(stats.databaseSizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(AppIcons.close, contentDescription = "Kapat", tint = palette.textSecondary)
                    }
                }

                HorizontalDivider(color = palette.surfaceBorder)

                // Live table stats grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SqlStatChip("Listeler", stats.playlistCount, Modifier.weight(1f))
                    SqlStatChip("Kanallar", stats.channelCount, Modifier.weight(1f))
                    SqlStatChip("Favori", stats.favoriteCount, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SqlStatChip("Gizli", stats.hiddenCount, Modifier.weight(1f))
                    SqlStatChip("EPG", stats.epgProgramCount, Modifier.weight(1f))
                    SqlStatChip("Geçmiş", stats.watchHistoryCount, Modifier.weight(1f))
                }

                // Icon-first maintenance action bar
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onRefreshStats,
                            modifier = Modifier.testTag("sql_refresh_button")
                        ) {
                            Icon(AppIcons.refresh, contentDescription = "İstatistikleri Yenile", tint = palette.primary)
                        }
                        IconButton(
                            onClick = onOptimize,
                            modifier = Modifier.testTag("sql_vacuum_button")
                        ) {
                            Icon(AppIcons.cleaningServices, contentDescription = "Optimize Et (VACUUM)", tint = palette.primary)
                        }
                        IconButton(
                            onClick = {
                                onExportBackup { backupFile ->
                                    val shareIntent = IpTvDatabase.createBackupShareIntent(context, backupFile)
                                    context.startActivity(Intent.createChooser(shareIntent, "SQL Yedeğini Paylaş"))
                                }
                            },
                            modifier = Modifier.testTag("sql_backup_button")
                        ) {
                            Icon(AppIcons.save, contentDescription = "SQL Yedeği Paylaş", tint = palette.primary)
                        }
                        IconButton(
                            onClick = onClearEpg,
                            modifier = Modifier.testTag("sql_clear_epg_button")
                        ) {
                            Icon(AppIcons.eventNote, contentDescription = "EPG Kayıtlarını Temizle", tint = LiveRed)
                        }
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("sql_clear_history_button")
                        ) {
                            Icon(AppIcons.history, contentDescription = "İzleme Geçmişini Temizle", tint = LiveRed)
                        }
                    }
                }

                HorizontalDivider(color = palette.surfaceBorder)

                // Read-only SQL Console
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.terminal, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SQL Konsolu (Salt Okunur)",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.primary
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { (label, query) ->
                        FilterChip(
                            selected = sqlInput.trim() == query,
                            onClick = { sqlInput = query },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.container,
                                selectedLabelColor = palette.primary,
                                containerColor = PureBlack,
                                labelColor = palette.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = sqlInput.trim() == query,
                                borderColor = palette.surfaceBorder,
                                selectedBorderColor = palette.primary
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedTextField(
                        value = sqlInput,
                        onValueChange = { sqlInput = it },
                        label = { Text("SELECT / PRAGMA / EXPLAIN") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.surfaceBorder,
                            focusedLabelColor = palette.primary,
                            unfocusedLabelColor = palette.textSecondary,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = palette.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sql_query_input")
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = { onRunQuery(sqlInput) },
                            modifier = Modifier.testTag("sql_run_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.playArrow,
                                contentDescription = "Sorguyu Çalıştır",
                                tint = palette.primary
                            )
                        }
                        if (queryResult != null) {
                            IconButton(onClick = onClearResult) {
                                Icon(
                                    imageVector = AppIcons.clear,
                                    contentDescription = "Sonucu Temizle",
                                    tint = palette.textSecondary
                                )
                            }
                        }
                    }
                }

                if (queryResult != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PureBlack,
                        border = BorderStroke(
                            1.dp,
                            if (queryResult.error != null) LiveRed else palette.surfaceBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                    ) {
                        if (queryResult.error != null) {
                            Text(
                                text = queryResult.error,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = LiveRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        } else if (queryResult.columns.isEmpty()) {
                            Text(
                                text = "0 kayıt döndü.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = queryResult.columns.joinToString(" | "),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.primary
                                )
                                HorizontalDivider(color = palette.surfaceBorder)
                                queryResult.rows.forEach { row ->
                                    Text(
                                        text = row.joinToString(" | "),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = palette.textPrimary
                                    )
                                }
                                if (queryResult.truncated) {
                                    Text(
                                        text = "... (ilk 50 kayıt gösteriliyor)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textDim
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

@Composable
private fun SqlStatChip(label: String, count: Int, modifier: Modifier = Modifier) {
    val palette = TivonTheme.colors
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.surfaceBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
