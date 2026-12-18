package com.example.ui.components

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.player.ExternalPlayerApp
import com.example.player.ExternalPlayerHelper
import com.example.ui.theme.AppIcons
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme

@Composable
fun AddPlaylistDialog(
    onDismiss: () -> Unit,
    onAddUrl: (name: String, url: String, epgUrl: String?) -> Unit,
    onPickLocalM3u: (uri: Uri, fileName: String) -> Unit
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }

    val m3uPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = resolveUriFileName(context, uri) ?: "Yerel_Liste.m3u"
            onPickLocalM3u(uri, fileName)
            onDismiss()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_playlist_dialog"),
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Çalma Listesi Ekle",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(AppIcons.close, contentDescription = "Kapat", tint = palette.textSecondary)
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = PureBlack,
                    contentColor = palette.primary,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = palette.primary
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("M3U URL Linki") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Yerel M3U Dosyası") }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (selectedTab == 0) {
                    val tfColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.surfaceBorder,
                        focusedLabelColor = palette.primary,
                        unfocusedLabelColor = palette.textSecondary,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.primary
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Liste Adı (İsteğe Bağlı)") },
                        singleLine = true,
                        colors = tfColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playlist_name_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("M3U / M3U8 Bağlantı Adresi *") },
                        placeholder = { Text("https://.../playlist.m3u8", color = palette.textDim) },
                        singleLine = true,
                        colors = tfColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playlist_url_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = epgUrl,
                        onValueChange = { epgUrl = it },
                        label = { Text("EPG XMLTV Linki (.xml / .xml.gz - İsteğe Bağlı)") },
                        singleLine = true,
                        colors = tfColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playlist_epg_input")
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (url.isNotBlank()) {
                                onAddUrl(name.trim(), url.trim(), epgUrl.trim().ifBlank { null })
                                onDismiss()
                            }
                        },
                        enabled = url.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = PureBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_playlist_url_button")
                    ) {
                        Icon(AppIcons.addLink, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Listeyi Yükle")
                    }
                } else {
                    Text(
                        text = "Cihaz hafızasından, SD karttan veya USB bellekten bir .m3u / .m3u8 dosyası seçin. Ayrıca dahili Dosya Yöneticisi sekmesinden doğrudan klasörlere göz atabilirsiniz.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            m3uPicker.launch(
                                arrayOf(
                                    "audio/x-mpegurl",
                                    "application/x-mpegurl",
                                    "application/vnd.apple.mpegurl",
                                    "text/plain",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = PureBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_local_m3u_button")
                    ) {
                        Icon(AppIcons.folderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Dosya Seç (.m3u / .m3u8)")
                    }
                }
            }
        }
    }
}

@Composable
fun EpgUrlDialog(
    currentEpgUrl: String,
    onDismiss: () -> Unit,
    onSaveAndRefresh: (String) -> Unit
) {
    val palette = TivonTheme.colors
    var epgInput by remember { mutableStateOf(currentEpgUrl) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "EPG (XMLTV) Kaynağı",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Çalma listenize ait XMLTV (.xml veya .xml.gz) program rehberi adresini girin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = epgInput,
                    onValueChange = { epgInput = it },
                    label = { Text("XMLTV URL") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.surfaceBorder,
                        focusedLabelColor = palette.primary,
                        unfocusedLabelColor = palette.textSecondary,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("İptal", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (epgInput.isNotBlank()) {
                                onSaveAndRefresh(epgInput.trim())
                                onDismiss()
                            }
                        },
                        enabled = epgInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = PureBlack
                        )
                    ) {
                        Text("EPG Yükle")
                    }
                }
            }
        }
    }
}

@Composable
fun ExternalPlayerPickerDialog(
    streamUrl: String,
    streamTitle: String,
    onDismiss: () -> Unit,
    onSaveDefaultPackage: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    val installedPlayers: List<ExternalPlayerApp> = remember {
        ExternalPlayerHelper.queryInstalledVideoPlayers(context)
    }
    var rememberChoice by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .testTag("external_player_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Harici Oynatıcıda Aç",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = streamTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.surfaceBorder)
                Spacer(modifier = Modifier.height(8.dp))

                if (installedPlayers.isEmpty()) {
                    Text(
                        text = "VLC veya MX Player gibi uyumlu harici video oynatıcı bulunamadı. Yine de sistem seçicisi ile deneyebilirsiniz.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(installedPlayers, key = { it.packageName }) { app ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.surfaceCard,
                                border = BorderStroke(1.dp, palette.surfaceBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (rememberChoice) {
                                            onSaveDefaultPackage(app.packageName)
                                        }
                                        ExternalPlayerHelper.openInExternalPlayer(
                                            context = context,
                                            streamUrlOrPath = streamUrl,
                                            title = streamTitle,
                                            packageName = app.packageName
                                        )
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = AppIcons.playCircleOutline,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textDim,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = AppIcons.openInNew,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clickable { rememberChoice = !rememberChoice }
                    ) {
                        Checkbox(
                            checked = rememberChoice,
                            onCheckedChange = { rememberChoice = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = palette.primary,
                                uncheckedColor = palette.textSecondary,
                                checkmarkColor = PureBlack
                            )
                        )
                        Text(
                            text = "Varsayılan harici oynatıcı olarak kaydet",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = {
                            ExternalPlayerHelper.openInExternalPlayer(
                                context = context,
                                streamUrlOrPath = streamUrl,
                                title = streamTitle,
                                packageName = null
                            )
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, palette.primary)
                    ) {
                        Text("Sistem Seçicisi", color = palette.primary)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Kapat", color = palette.textSecondary)
                    }
                }
            }
        }
    }
}

private fun resolveUriFileName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) {
            return cursor.getString(idx)
        }
    }
    return uri.lastPathSegment
}
