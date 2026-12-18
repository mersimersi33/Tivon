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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.example.stalker.StalkerPortalClient
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LiveRed
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme

@Composable
fun AddPlaylistDialog(
    onDismiss: () -> Unit,
    onAddUrl: (name: String, url: String, epgUrl: String?) -> Unit,
    onPickLocalM3u: (uri: Uri, fileName: String) -> Unit,
    onAddStalker: (name: String, portalUrl: String, macAddress: String, epgUrl: String?) -> Unit = { _, _, _, _ -> },
    initialTab: Int = 0
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }
    var stalkerName by remember { mutableStateOf("") }
    var stalkerPortalUrl by remember { mutableStateOf("") }
    var stalkerMacAddress by remember { mutableStateOf("") }
    var stalkerEpgUrl by remember { mutableStateOf("") }
    var macError by remember { mutableStateOf<String?>(null) }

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
                        text = { Text("M3U Link", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Yerel Dosya", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("MAC Stalker", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_mac_stalker")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val tfColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.primary,
                    unfocusedBorderColor = palette.surfaceBorder,
                    focusedLabelColor = palette.primary,
                    unfocusedLabelColor = palette.textSecondary,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.primary
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    when (selectedTab) {
                        0 -> {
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
                        }
                        1 -> {
                            Text(
                                text = "Cihaz hafızasından, SD karttan veya USB bellekten bir .m3u / .m3u8 dosyası seçin. Ayrıca Ayarlar > Dosyalar bölümünden doğrudan klasörlere göz atabilirsiniz.",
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
                        else -> {
                            Text(
                                text = "MAG / Stalker / Ministra portal sunucu adresi ve yetkili MAC adresi ile kanalları içe aktarın.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = stalkerName,
                                onValueChange = { stalkerName = it },
                                label = { Text("Portal Adı (İsteğe Bağlı)") },
                                singleLine = true,
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stalker_name_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = stalkerPortalUrl,
                                onValueChange = { stalkerPortalUrl = it },
                                label = { Text("Portal URL *") },
                                placeholder = { Text("http://ornek.com:8080/c/", color = palette.textDim) },
                                singleLine = true,
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stalker_url_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = stalkerMacAddress,
                                onValueChange = {
                                    stalkerMacAddress = it
                                    macError = null
                                },
                                label = { Text("MAC Adresi *") },
                                placeholder = { Text("00:1A:79:XX:XX:XX", color = palette.textDim) },
                                isError = macError != null,
                                singleLine = true,
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stalker_mac_input")
                            )
                            if (macError != null) {
                                Text(
                                    text = macError.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiveRed,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = stalkerEpgUrl,
                                onValueChange = { stalkerEpgUrl = it },
                                label = { Text("EPG XMLTV Linki (İsteğe Bağlı)") },
                                singleLine = true,
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stalker_epg_input")
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    val normalizedMac = StalkerPortalClient.normalizeMacAddress(stalkerMacAddress)
                                    if (!StalkerPortalClient.isValidMacAddress(normalizedMac)) {
                                        macError = "Geçerli bir 12 haneli MAC adresi girin (Örnek: 00:1A:79:12:34:56)"
                                        return@Button
                                    }
                                    onAddStalker(
                                        stalkerName.trim(),
                                        stalkerPortalUrl.trim(),
                                        normalizedMac,
                                        stalkerEpgUrl.trim().ifBlank { null }
                                    )
                                    onDismiss()
                                },
                                enabled = stalkerPortalUrl.isNotBlank() && stalkerMacAddress.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = PureBlack
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("submit_stalker_button")
                            ) {
                                Icon(AppIcons.dns, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Portala Bağlan ve Yükle")
                            }
                        }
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
    savedCustomPackages: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSaveDefaultPackage: (String) -> Unit,
    onAddCustomPackage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    val installedPlayers: List<ExternalPlayerApp> = remember {
        ExternalPlayerHelper.queryInstalledVideoPlayers(context)
    }
    var rememberChoice by remember { mutableStateOf(false) }
    var manualPackage by remember { mutableStateOf("") }
    var manualError by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .testTag("external_player_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(AppIcons.openInNew, contentDescription = null, tint = palette.primary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Harici Oynatıcı",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(AppIcons.close, contentDescription = "Kapat", tint = palette.textSecondary)
                    }
                }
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

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (installedPlayers.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.container,
                            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Otomatik harici oynatıcı bulunamadı. Aşağıya uygulamanın paket adını yazabilirsiniz (örn: org.videolan.vlc).",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        installedPlayers.forEach { app ->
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
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                        contentDescription = "Aç",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    val customOnly = savedCustomPackages.filter { pkg ->
                        installedPlayers.none { it.packageName.equals(pkg, ignoreCase = true) }
                    }
                    if (customOnly.isNotEmpty()) {
                        HorizontalDivider(color = palette.surfaceBorder)
                        customOnly.forEach { pkg ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.surfaceCard,
                                border = BorderStroke(1.dp, palette.surfaceBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (rememberChoice) onSaveDefaultPackage(pkg)
                                        val ok = ExternalPlayerHelper.tryLaunchPackage(context, streamUrl, streamTitle, pkg)
                                        if (ok) {
                                            onDismiss()
                                        } else {
                                            manualError = "Paket açılamadı: $pkg"
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(AppIcons.terminal, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = pkg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(AppIcons.openInNew, contentDescription = "Aç", tint = palette.primary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.surfaceBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualPackage,
                            onValueChange = {
                                manualPackage = it
                                manualError = null
                            },
                            label = { Text("Paket Adı") },
                            placeholder = { Text("org.videolan.vlc", color = palette.textDim) },
                            singleLine = true,
                            isError = manualError != null,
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
                                .testTag("external_player_package_input")
                        )
                        Button(
                            onClick = {
                                val pkg = manualPackage.trim()
                                if (!ExternalPlayerHelper.isValidPackageName(pkg)) {
                                    manualError = "Geçersiz paket adı"
                                    return@Button
                                }
                                onAddCustomPackage(pkg)
                                if (rememberChoice) onSaveDefaultPackage(pkg)
                                val ok = ExternalPlayerHelper.tryLaunchPackage(context, streamUrl, streamTitle, pkg)
                                if (ok) {
                                    onDismiss()
                                } else {
                                    manualError = "Cihazda açılamadı: $pkg"
                                }
                            },
                            enabled = manualPackage.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = PureBlack
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("launch_manual_package_button")
                        ) {
                            Icon(AppIcons.openInNew, contentDescription = "Aç", modifier = Modifier.size(20.dp))
                        }
                    }
                    if (manualError != null) {
                        Text(
                            text = manualError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiveRed
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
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
                        Icon(AppIcons.save, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Varsayılan olarak kaydet",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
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
                        border = BorderStroke(1.dp, palette.primary),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(AppIcons.playlistPlay, contentDescription = "Sistem Seçicisi", tint = palette.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sistem", color = palette.primary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(AppIcons.close, contentDescription = "Kapat", tint = palette.textSecondary)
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
