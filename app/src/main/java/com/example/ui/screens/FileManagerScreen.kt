package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.player.ExternalPlayerHelper
import com.example.storage.StorageEntry
import com.example.storage.StorageManagerHelper
import com.example.storage.StorageUnit
import com.example.storage.StorageVolumeType
import com.example.ui.components.tvFocusBorder
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LiveRed
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme
import com.example.ui.viewmodel.FileManagerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FileManagerScreen(
    viewModel: FileManagerViewModel,
    onOpenPlaylistFile: (name: String, uriOrPath: String) -> Unit,
    onPlayLocalMedia: (title: String, uriOrPath: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var infoTarget by remember { mutableStateOf<StorageEntry?>(null) }
    var renameTarget by remember { mutableStateOf<StorageEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<StorageEntry?>(null) }

    val allFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshStorageUnits()
    }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.registerSafTreeUri(uri)
        }
    }

    if (uiState.activeUnit != null) {
        BackHandler {
            viewModel.navigateBack()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageUnits()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        Surface(
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder)
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.activeUnit != null) {
                        IconButton(
                            onClick = { viewModel.navigateBack() },
                            modifier = Modifier.testTag("fm_back_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.arrowBack,
                                contentDescription = "Geri",
                                tint = palette.primary
                            )
                        }
                    } else {
                        Icon(
                            imageVector = AppIcons.sdStorage,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.activeUnit?.label ?: "Dosya Yöneticisi",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.activeUnit == null) {
                                "Dahili Depolama, SD Kart ve USB OTG"
                            } else {
                                viewModel.getCurrentPathDisplay()
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { viewModel.toggleHiddenFiles() },
                        modifier = Modifier.testTag("fm_toggle_hidden_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.showHiddenFiles) AppIcons.visibility else AppIcons.visibilityOff,
                            contentDescription = "Gizli Dosyaları Göster/Gizle",
                            tint = if (uiState.showHiddenFiles) palette.primary else palette.textSecondary
                        )
                    }

                    IconButton(
                        onClick = {
                            if (uiState.activeUnit == null) viewModel.refreshStorageUnits()
                            else viewModel.reloadCurrentFolder()
                        },
                        modifier = Modifier.testTag("fm_refresh_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.refresh,
                            contentDescription = "Yenile",
                            tint = palette.primary
                        )
                    }
                }

                if (uiState.breadcrumbs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(uiState.breadcrumbs) { idx, node ->
                            if (idx > 0) {
                                Icon(
                                    imageVector = AppIcons.chevronRight,
                                    contentDescription = null,
                                    tint = palette.textDim,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (idx == uiState.breadcrumbs.lastIndex) palette.container else PureBlack,
                                border = BorderStroke(1.dp, palette.surfaceBorder),
                                modifier = Modifier.clickable { viewModel.navigateToBreadcrumb(idx) }
                            ) {
                                Text(
                                    text = node.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (idx == uiState.breadcrumbs.lastIndex) palette.primary else palette.textSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.activeUnit == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!uiState.hasAllFilesAccess) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.container,
                            border = BorderStroke(1.dp, palette.primary)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(AppIcons.security, null, tint = palette.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Tüm Dosyalara Erişim İzni Gerekli (Android 11+)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Dahili depolamadaki tüm .m3u ve medya dosyalarını doğrudan yönetmek için izin verin veya aşağıdan SD Kart / USB klasörü seçin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        allFilesLauncher.launch(StorageManagerHelper.createAllFilesAccessIntent(context))
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primary,
                                        contentColor = PureBlack
                                    ),
                                    modifier = Modifier.testTag("grant_all_files_button")
                                ) {
                                    Text("Tüm Dosyalara İzin Ver")
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = { safTreeLauncher.launch(null) },
                        border = BorderStroke(1.dp, palette.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_saf_tree_button")
                    ) {
                        Icon(AppIcons.createNewFolder, contentDescription = null, tint = palette.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Harici SD Kart / USB OTG Klasörü Bağla (SAF)",
                            color = palette.primary
                        )
                    }
                }

                items(uiState.storageUnits, key = { it.id }) { unit ->
                    StorageUnitCard(
                        unit = unit,
                        onClick = { viewModel.openStorageUnit(unit) },
                        onRemoveSaf = if (unit.type == StorageVolumeType.SAF_TREE) {
                            { viewModel.removeSafUnit(unit) }
                        } else null
                    )
                }
            }
        } else {
            if (uiState.entries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Bu klasör boş veya okuma izni yok.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(uiState.entries, key = { "${it.name}_${it.filePath ?: it.contentUri}" }) { entry ->
                        FileEntryRow(
                            entry = entry,
                            onClick = {
                                when {
                                    entry.isDirectory -> viewModel.openDirectory(entry)
                                    entry.isPlaylistFile -> {
                                        val source = entry.filePath ?: entry.contentUri?.toString() ?: return@FileEntryRow
                                        onOpenPlaylistFile(entry.name.substringBeforeLast('.'), source)
                                    }
                                    entry.isMediaFile -> {
                                        val source = entry.filePath ?: entry.contentUri?.toString() ?: return@FileEntryRow
                                        onPlayLocalMedia(entry.name, source)
                                    }
                                    else -> infoTarget = entry
                                }
                            },
                            onInfo = { infoTarget = entry },
                            onRename = { renameTarget = entry },
                            onDelete = { deleteTarget = entry },
                            onOpenExternal = {
                                val target = entry.filePath ?: entry.contentUri?.toString() ?: return@FileEntryRow
                                ExternalPlayerHelper.openInExternalPlayer(context, target, entry.name)
                            },
                            onShare = {
                                StorageManagerHelper.createShareIntent(context, entry)?.let { intent ->
                                    context.startActivity(Intent.createChooser(intent, "Dosyayı Paylaş"))
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    infoTarget?.let { entry ->
        val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale("tr", "TR"))
            .format(Date(entry.lastModifiedMs))
        AlertDialog(
            onDismissRequest = { infoTarget = null },
            containerColor = palette.surfaceElevated,
            title = { Text("Dosya Bilgisi", color = palette.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ad: ${entry.name}", color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = if (entry.isDirectory) "Tür: Klasör" else "Boyut: ${StorageManagerHelper.formatSize(entry.sizeBytes)}",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("Değiştirilme: $dateStr", color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Yol: ${entry.filePath ?: entry.contentUri?.toString() ?: "-"}",
                        color = palette.textDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTarget = null }) {
                    Text("Tamam", color = palette.primary)
                }
            }
        )
    }

    renameTarget?.let { entry ->
        var newName by remember(entry) { mutableStateOf(entry.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = palette.surfaceElevated,
            title = { Text("Yeniden Adlandır", color = palette.primary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.surfaceBorder,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameEntry(entry, newName)
                        renameTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = PureBlack)
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("İptal", color = palette.textSecondary)
                }
            }
        )
    }

    deleteTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = palette.surfaceElevated,
            title = { Text("Dosyayı Sil", color = LiveRed) },
            text = {
                Text(
                    text = "'${entry.name}' kalıcı olarak silinecek. Emin misiniz?",
                    color = palette.textPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteEntry(entry)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LiveRed, contentColor = PureBlack)
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("İptal", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun StorageUnitCard(
    unit: StorageUnit,
    onClick: () -> Unit,
    onRemoveSaf: (() -> Unit)?
) {
    val palette = TivonTheme.colors
    val icon = when (unit.type) {
        StorageVolumeType.INTERNAL -> AppIcons.phoneAndroid
        StorageVolumeType.SD_CARD -> AppIcons.sdStorage
        StorageVolumeType.USB_OTG -> AppIcons.usb
        StorageVolumeType.SAF_TREE -> AppIcons.folder
        StorageVolumeType.RECORDINGS -> AppIcons.movie
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.surfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusBorder(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("storage_unit_${unit.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(30.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = unit.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = unit.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onRemoveSaf != null) {
                    IconButton(onClick = onRemoveSaf) {
                        Icon(AppIcons.delete, contentDescription = "Bağlantıyı Kaldır", tint = LiveRed)
                    }
                }
            }
            if (unit.totalBytes > 0L) {
                val used = (unit.totalBytes - unit.freeBytes).coerceAtLeast(0L)
                val ratio = (used.toFloat() / unit.totalBytes.toFloat()).coerceIn(0f, 1f)
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = palette.primary,
                    trackColor = PureBlack
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Boş: ${StorageManagerHelper.formatSize(unit.freeBytes)} / Toplam: ${StorageManagerHelper.formatSize(unit.totalBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileEntryRow(
    entry: StorageEntry,
    onClick: () -> Unit,
    onInfo: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit
) {
    val palette = TivonTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    val icon = when {
        entry.isDirectory -> AppIcons.folder
        entry.isPlaylistFile -> AppIcons.queueMusic
        entry.isMediaFile -> AppIcons.videoFile
        else -> AppIcons.insertDriveFile
    }
    val iconTint = when {
        entry.isDirectory || entry.isPlaylistFile || entry.isMediaFile -> palette.primary
        else -> palette.textDim
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.surfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusBorder()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = when {
                    entry.isDirectory -> "Klasör"
                    entry.isPlaylistFile -> "M3U Çalma Listesi • ${StorageManagerHelper.formatSize(entry.sizeBytes)}"
                    entry.isMediaFile -> "Medya Dosyası • ${StorageManagerHelper.formatSize(entry.sizeBytes)}"
                    else -> StorageManagerHelper.formatSize(entry.sizeBytes)
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textDim
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(AppIcons.moreVert, contentDescription = "Dosya İşlemleri", tint = palette.textSecondary)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.surfaceElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Bilgi / Boyut / Yol", color = palette.textPrimary) },
                        leadingIcon = { Icon(AppIcons.info, null, tint = palette.primary) },
                        onClick = {
                            menuExpanded = false
                            onInfo()
                        }
                    )
                    if (!entry.isDirectory && (entry.isMediaFile || entry.isPlaylistFile)) {
                        DropdownMenuItem(
                            text = { Text("Harici Oynatıcıda Aç", color = palette.textPrimary) },
                            leadingIcon = { Icon(AppIcons.openInNew, null, tint = palette.primary) },
                            onClick = {
                                menuExpanded = false
                                onOpenExternal()
                            }
                        )
                    }
                    if (!entry.isDirectory) {
                        DropdownMenuItem(
                            text = { Text("Paylaş", color = palette.textPrimary) },
                            leadingIcon = { Icon(AppIcons.share, null, tint = palette.primary) },
                            onClick = {
                                menuExpanded = false
                                onShare()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Yeniden Adlandır", color = palette.textPrimary) },
                        leadingIcon = { Icon(AppIcons.rename, null, tint = palette.primary) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    HorizontalDivider(color = palette.surfaceBorder)
                    DropdownMenuItem(
                        text = { Text("Sil", color = LiveRed) },
                        leadingIcon = { Icon(AppIcons.delete, null, tint = LiveRed) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}
