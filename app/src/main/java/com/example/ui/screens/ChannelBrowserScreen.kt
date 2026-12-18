package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.CategorySummary
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelEpgStatus
import com.example.data.local.WatchHistoryEntity
import com.example.data.preferences.IpTvSettings
import com.example.player.ExternalPlayerHelper
import com.example.ui.components.AddPlaylistDialog
import com.example.ui.components.EpgUrlDialog
import com.example.ui.components.ExternalPlayerPickerDialog
import com.example.ui.components.tvFocusBorder
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LiveRed
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme
import com.example.ui.viewmodel.ChannelTabMode
import com.example.ui.viewmodel.IpTvBrowserUiState
import com.example.ui.viewmodel.IpTvViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChannelBrowserScreen(
    uiState: IpTvBrowserUiState,
    settings: IpTvSettings,
    viewModel: IpTvViewModel,
    onPlayChannel: (ChannelEntity, List<ChannelEntity>) -> Unit,
    latestWatchHistory: WatchHistoryEntity? = null,
    onResumeHistory: (WatchHistoryEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    val coroutineScope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var showEpgDialog by remember { mutableStateOf(false) }
    var showPlaylistMenu by remember { mutableStateOf(false) }
    var externalPlayerTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedCategoryNames by remember { mutableStateOf(emptySet<String>()) }
    var selectedChannelIds by remember { mutableStateOf(emptySet<Long>()) }

    if (selectionMode) {
        BackHandler {
            selectionMode = false
            selectedCategoryNames = emptySet()
            selectedChannelIds = emptySet()
        }
    } else if (uiState.tabMode == ChannelTabMode.FOLDERS && uiState.openedCategory != null) {
        BackHandler {
            viewModel.openCategory(null)
        }
    }

    val filteredChannels = remember(
        uiState.visibleChannels,
        uiState.tabMode,
        uiState.openedCategory,
        uiState.searchQuery
    ) {
        val q = uiState.searchQuery.trim()
        uiState.visibleChannels.filter { ch ->
            val matchesScope = when {
                q.isNotEmpty() -> true
                uiState.tabMode == ChannelTabMode.FAVORITES -> ch.isFavorite
                uiState.tabMode == ChannelTabMode.FOLDERS && uiState.openedCategory != null ->
                    ch.groupTitle == uiState.openedCategory
                else -> true
            }
            val matchesSearch = q.isEmpty() ||
                ch.name.contains(q, ignoreCase = true) ||
                ch.groupTitle.contains(q, ignoreCase = true)
            matchesScope && matchesSearch
        }
    }

    val filteredCategories = remember(uiState.categories, uiState.searchQuery) {
        val q = uiState.searchQuery.trim()
        if (q.isEmpty()) uiState.categories
        else uiState.categories.filter { it.groupTitle.contains(q, ignoreCase = true) }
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
                    if (uiState.tabMode == ChannelTabMode.FOLDERS && uiState.openedCategory != null) {
                        IconButton(
                            onClick = { viewModel.openCategory(null) },
                            modifier = Modifier.testTag("folder_back_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.arrowBack,
                                contentDescription = "Klasörlere Dön",
                                tint = palette.primary
                            )
                        }
                    } else {
                        Icon(
                            imageVector = AppIcons.liveTv,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.tabMode == ChannelTabMode.FOLDERS && uiState.openedCategory != null) {
                                uiState.openedCategory
                            } else {
                                "Tivon"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable(enabled = uiState.playlists.isNotEmpty()) {
                                        showPlaylistMenu = true
                                    }
                                    .padding(vertical = 2.dp)
                            ) {
                                Text(
                                    text = uiState.selectedPlaylist?.let {
                                        "${it.name} (${uiState.visibleChannels.size} kanal)"
                                    } ?: "Liste eklenmedi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = showPlaylistMenu,
                                onDismissRequest = { showPlaylistMenu = false },
                                containerColor = palette.surfaceElevated
                            ) {
                                uiState.playlists.forEach { pl ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${pl.name} (${pl.channelCount})",
                                                color = if (pl.id == uiState.selectedPlaylist?.id) palette.primary else palette.textPrimary
                                            )
                                        },
                                        onClick = {
                                            viewModel.selectPlaylist(pl.id)
                                            showPlaylistMenu = false
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = {
                                                viewModel.deletePlaylist(pl.id)
                                                showPlaylistMenu = false
                                            }) {
                                                Icon(
                                                    AppIcons.deleteForever,
                                                    contentDescription = "Listeyi Sil",
                                                    tint = LiveRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (settings.rememberLastWatched && latestWatchHistory != null) {
                        IconButton(
                            onClick = { onResumeHistory(latestWatchHistory) },
                            modifier = Modifier.testTag("resume_last_watched_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.history,
                                contentDescription = "Son İzlenen: ${latestWatchHistory.title}",
                                tint = palette.primary
                            )
                        }
                    }

                    if (uiState.selectedPlaylist != null) {
                        IconButton(
                            onClick = {
                                selectionMode = !selectionMode
                                if (!selectionMode) {
                                    selectedCategoryNames = emptySet()
                                    selectedChannelIds = emptySet()
                                }
                            },
                            modifier = Modifier.testTag("toggle_bulk_select_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.checklist,
                                contentDescription = "Toplu Seçim",
                                tint = if (selectionMode) palette.primary else palette.textSecondary
                            )
                        }
                        IconButton(
                            onClick = { showEpgDialog = true },
                            modifier = Modifier.testTag("epg_config_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.eventNote,
                                contentDescription = "EPG XMLTV Kaynağı",
                                tint = palette.primary
                            )
                        }
                        IconButton(
                            onClick = { viewModel.refreshSelectedPlaylist() },
                            modifier = Modifier.testTag("refresh_playlist_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.refresh,
                                contentDescription = "Listeyi Yenile",
                                tint = palette.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_playlist_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.add,
                            contentDescription = "Çalma Listesi Ekle",
                            tint = palette.primary
                        )
                    }
                }

                if (uiState.isLoading || uiState.isRefreshingEpg) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = palette.primary,
                        trackColor = PureBlack
                    )
                }

                if (uiState.selectedPlaylist != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = {
                            Text("Kanal veya kategori ara...", color = palette.textDim)
                        },
                        leadingIcon = {
                            Icon(AppIcons.search, contentDescription = null, tint = palette.primary)
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(AppIcons.clear, contentDescription = "Temizle", tint = palette.textSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.surfaceBorder,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedContainerColor = PureBlack,
                            unfocusedContainerColor = PureBlack,
                            cursorColor = palette.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("channel_search_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = uiState.tabMode == ChannelTabMode.FOLDERS,
                                onClick = { viewModel.setTabMode(ChannelTabMode.FOLDERS) },
                                label = { Text("Klasörler (${uiState.categories.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.container,
                                    selectedLabelColor = palette.primary,
                                    containerColor = PureBlack,
                                    labelColor = palette.textSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = uiState.tabMode == ChannelTabMode.FOLDERS,
                                    borderColor = palette.surfaceBorder,
                                    selectedBorderColor = palette.primary
                                ),
                                modifier = Modifier.testTag("tab_folders_chip")
                            )
                        }
                        item {
                            FilterChip(
                                selected = uiState.tabMode == ChannelTabMode.ALL_CHANNELS,
                                onClick = { viewModel.setTabMode(ChannelTabMode.ALL_CHANNELS) },
                                label = { Text("Tüm Kanallar (${uiState.visibleChannels.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.container,
                                    selectedLabelColor = palette.primary,
                                    containerColor = PureBlack,
                                    labelColor = palette.textSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = uiState.tabMode == ChannelTabMode.ALL_CHANNELS,
                                    borderColor = palette.surfaceBorder,
                                    selectedBorderColor = palette.primary
                                ),
                                modifier = Modifier.testTag("tab_all_channels_chip")
                            )
                        }
                        item {
                            FilterChip(
                                selected = uiState.tabMode == ChannelTabMode.FAVORITES,
                                onClick = { viewModel.setTabMode(ChannelTabMode.FAVORITES) },
                                label = { Text("Favoriler") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.container,
                                    selectedLabelColor = palette.primary,
                                    containerColor = PureBlack,
                                    labelColor = palette.textSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = uiState.tabMode == ChannelTabMode.FAVORITES,
                                    borderColor = palette.surfaceBorder,
                                    selectedBorderColor = palette.primary
                                ),
                                modifier = Modifier.testTag("tab_favorites_chip")
                            )
                        }
                    }
                    val isFolderOverview = uiState.tabMode == ChannelTabMode.FOLDERS &&
                        uiState.openedCategory == null &&
                        uiState.searchQuery.isBlank()

                    if (selectionMode) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val activeSelectionCount = if (isFolderOverview) selectedCategoryNames.size else selectedChannelIds.size
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.container,
                            border = BorderStroke(1.dp, palette.primary)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        if (isFolderOverview) {
                                            selectedCategoryNames = if (selectedCategoryNames.size == filteredCategories.size) {
                                                emptySet()
                                            } else {
                                                filteredCategories.map { it.groupTitle }.toSet()
                                            }
                                        } else {
                                            selectedChannelIds = if (selectedChannelIds.size == filteredChannels.size) {
                                                emptySet()
                                            } else {
                                                filteredChannels.map { it.id }.toSet()
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("bulk_select_all_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.selectAll,
                                        contentDescription = "Tümünü Seç",
                                        tint = palette.primary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = PureBlack,
                                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = "$activeSelectionCount",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        if (isFolderOverview && selectedCategoryNames.isNotEmpty()) {
                                            viewModel.blockCategories(selectedCategoryNames.toList())
                                            selectedCategoryNames = emptySet()
                                            selectionMode = false
                                        } else if (!isFolderOverview && selectedChannelIds.isNotEmpty()) {
                                            viewModel.hideChannels(selectedChannelIds.toList())
                                            selectedChannelIds = emptySet()
                                            selectionMode = false
                                        }
                                    },
                                    enabled = activeSelectionCount > 0,
                                    modifier = Modifier.testTag("bulk_hide_or_block_button")
                                ) {
                                    Icon(
                                        imageVector = if (isFolderOverview) AppIcons.block else AppIcons.visibilityOff,
                                        contentDescription = if (isFolderOverview) "Kategorileri Engelle" else "Kanalları Gizle",
                                        tint = if (activeSelectionCount > 0) palette.primary else palette.textDim
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (isFolderOverview && selectedCategoryNames.isNotEmpty()) {
                                            viewModel.deleteCategoriesPermanently(selectedCategoryNames.toList())
                                            selectedCategoryNames = emptySet()
                                            selectionMode = false
                                        } else if (!isFolderOverview && selectedChannelIds.isNotEmpty()) {
                                            viewModel.deleteChannelsPermanently(selectedChannelIds.toList())
                                            selectedChannelIds = emptySet()
                                            selectionMode = false
                                        }
                                    },
                                    enabled = activeSelectionCount > 0,
                                    modifier = Modifier.testTag("bulk_delete_selected_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.deleteForever,
                                        contentDescription = "Seçilenleri Sil",
                                        tint = if (activeSelectionCount > 0) LiveRed else palette.textDim
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        selectionMode = false
                                        selectedCategoryNames = emptySet()
                                        selectedChannelIds = emptySet()
                                    },
                                    modifier = Modifier.testTag("bulk_close_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.close,
                                        contentDescription = "Seçim Modundan Çık",
                                        tint = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.selectedPlaylist == null) {
            EmptyPlaylistState(onAddClick = { showAddDialog = true })
        } else if (uiState.tabMode == ChannelTabMode.FOLDERS && uiState.openedCategory == null && uiState.searchQuery.isBlank()) {
            if (filteredCategories.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Görüntülenecek kategori bulunamadı.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredCategories, key = { it.groupTitle }) { category ->
                        val isCatSelected = category.groupTitle in selectedCategoryNames
                        CategoryFolderRow(
                            category = category,
                            selectionMode = selectionMode,
                            isSelected = isCatSelected,
                            onClick = {
                                if (selectionMode) {
                                    selectedCategoryNames = if (isCatSelected) {
                                        selectedCategoryNames - category.groupTitle
                                    } else {
                                        selectedCategoryNames + category.groupTitle
                                    }
                                } else {
                                    viewModel.openCategory(category.groupTitle)
                                }
                            },
                            onHideCategory = { viewModel.hideCategory(category.groupTitle) },
                            onDeleteCategory = { viewModel.deleteCategoryPermanently(category.groupTitle) }
                        )
                    }
                }
            }
        } else {
            if (filteredChannels.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Kanal bulunamadı.",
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
                    items(filteredChannels, key = { it.id }) { channel ->
                        val isChSelected = channel.id in selectedChannelIds
                        ChannelListRow(
                            channel = channel,
                            epgStatus = uiState.epgMap[channel.id],
                            selectionMode = selectionMode,
                            isSelected = isChSelected,
                            onClick = {
                                if (selectionMode) {
                                    selectedChannelIds = if (isChSelected) {
                                        selectedChannelIds - channel.id
                                    } else {
                                        selectedChannelIds + channel.id
                                    }
                                } else {
                                    val categoryChannels = if (uiState.tabMode == ChannelTabMode.FOLDERS && uiState.openedCategory != null) {
                                        filteredChannels
                                    } else {
                                        uiState.visibleChannels
                                            .filter { it.groupTitle == channel.groupTitle }
                                            .ifEmpty { filteredChannels }
                                    }
                                    onPlayChannel(channel, categoryChannels)
                                }
                            },
                            onOpenEpg = { viewModel.openEpgSheet(channel) },
                            onToggleFavorite = { viewModel.toggleFavorite(channel) },
                            onOpenExternal = {
                                coroutineScope.launch {
                                    val finalUrl = viewModel.resolvePlayableUrl(channel.streamUrl)
                                    if (settings.externalPlayerPackage != IpTvSettings.EXTERNAL_PLAYER_ASK) {
                                        ExternalPlayerHelper.openInExternalPlayer(
                                            context,
                                            finalUrl,
                                            channel.name,
                                            settings.externalPlayerPackage
                                        )
                                    } else {
                                        externalPlayerTarget = channel.name to finalUrl
                                    }
                                }
                            },
                            onShareLink = {
                                coroutineScope.launch {
                                    val finalUrl = viewModel.resolvePlayableUrl(channel.streamUrl)
                                    ExternalPlayerHelper.shareStreamLink(context, channel.name, finalUrl)
                                }
                            },
                            onHide = { viewModel.hideChannel(channel) },
                            onDelete = { viewModel.deleteChannelPermanently(channel) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPlaylistDialog(
            onDismiss = { showAddDialog = false },
            onAddUrl = { name, url, epg -> viewModel.importPlaylistFromUrl(name, url, epg) },
            onPickLocalM3u = { uri, fileName -> viewModel.importPickedM3uUri(uri, fileName) },
            onAddStalker = { name, portalUrl, mac, epg -> viewModel.importStalkerPortal(name, portalUrl, mac, epg) }
        )
    }

    if (showEpgDialog && uiState.selectedPlaylist != null) {
        EpgUrlDialog(
            currentEpgUrl = uiState.selectedPlaylist.epgUrl.orEmpty(),
            onDismiss = { showEpgDialog = false },
            onSaveAndRefresh = { epgUrl -> viewModel.refreshEpg(epgUrl) }
        )
    }

    externalPlayerTarget?.let { (title, url) ->
        ExternalPlayerPickerDialog(
            streamUrl = url,
            streamTitle = title,
            savedCustomPackages = settings.customExternalPlayerPackages.toList().sorted(),
            onDismiss = { externalPlayerTarget = null },
            onSaveDefaultPackage = { pkg -> viewModel.setExternalPlayerPackage(pkg) },
            onAddCustomPackage = { pkg -> viewModel.addCustomExternalPlayerPackage(pkg) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryFolderRow(
    category: CategorySummary,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onHideCategory: () -> Unit,
    onDeleteCategory: () -> Unit
) {
    val palette = TivonTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) palette.container else palette.surfaceCard,
        border = BorderStroke(1.dp, if (isSelected) palette.primary else palette.surfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusBorder()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            )
            .testTag("folder_row_${category.groupTitle}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = palette.primary,
                        uncheckedColor = palette.textSecondary,
                        checkmarkColor = PureBlack
                    )
                )
            }
            Icon(
                imageVector = AppIcons.folder,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = category.groupTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = palette.container,
                border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "${category.channelCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = AppIcons.moreVert,
                        contentDescription = "Kategori Seçenekleri",
                        tint = palette.textSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.surfaceElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Kategoriyi Engelle / Gizle", color = palette.textPrimary) },
                        leadingIcon = { Icon(AppIcons.visibilityOff, null, tint = palette.primary) },
                        onClick = {
                            menuExpanded = false
                            onHideCategory()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Kategoriyi Kalıcı Sil", color = LiveRed) },
                        leadingIcon = { Icon(AppIcons.deleteForever, null, tint = LiveRed) },
                        onClick = {
                            menuExpanded = false
                            onDeleteCategory()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelListRow(
    channel: ChannelEntity,
    epgStatus: ChannelEpgStatus?,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onOpenEpg: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenExternal: () -> Unit,
    onShareLink: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = TivonTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale("tr", "TR")) }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) palette.container else palette.surfaceCard,
        border = BorderStroke(1.dp, if (isSelected) palette.primary else palette.surfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusBorder()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            )
            .testTag("channel_row_${channel.id}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.primary,
                            uncheckedColor = palette.textSecondary,
                            checkmarkColor = PureBlack
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(PureBlack),
                    contentAlignment = Alignment.Center
                ) {
                    if (channel.tvgLogo.isNotBlank()) {
                        AsyncImage(
                            model = channel.tvgLogo,
                            contentDescription = channel.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                        )
                    } else {
                        Icon(
                            imageVector = AppIcons.liveTv,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (channel.isFavorite) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = AppIcons.star,
                                contentDescription = "Favori",
                                tint = palette.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    val currentProg = epgStatus?.currentProgram
                    val nextProg = epgStatus?.nextProgram
                    if (currentProg != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${timeFmt.format(Date(currentProg.startTimeMs))}-${timeFmt.format(Date(currentProg.stopTimeMs))} • ${currentProg.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { epgStatus.progressFraction() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = palette.primary,
                            trackColor = PureBlack
                        )
                        if (nextProg != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Sonra (${timeFmt.format(Date(nextProg.startTimeMs))}): ${nextProg.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = channel.groupTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(onClick = onOpenEpg) {
                    Icon(
                        imageVector = AppIcons.eventNote,
                        contentDescription = "Yayın Akışı",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = AppIcons.moreVert,
                            contentDescription = "Kanal İşlemleri",
                            tint = palette.textSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = palette.surfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Yayın Akışı (EPG)", color = palette.textPrimary) },
                            leadingIcon = { Icon(AppIcons.eventNote, null, tint = palette.primary) },
                            onClick = {
                                menuExpanded = false
                                onOpenEpg()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (channel.isFavorite) "Favorilerden Çıkar" else "Favorilere Ekle",
                                    color = palette.textPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (channel.isFavorite) AppIcons.star else AppIcons.starBorder,
                                    null,
                                    tint = palette.primary
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Harici Oynatıcıda Aç", color = palette.textPrimary) },
                            leadingIcon = { Icon(AppIcons.openInNew, null, tint = palette.primary) },
                            onClick = {
                                menuExpanded = false
                                onOpenExternal()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Yayın Linkini Paylaş", color = palette.textPrimary) },
                            leadingIcon = { Icon(AppIcons.share, null, tint = palette.primary) },
                            onClick = {
                                menuExpanded = false
                                onShareLink()
                            }
                        )
                        HorizontalDivider(color = palette.surfaceBorder)
                        DropdownMenuItem(
                            text = { Text("Kanalı Gizle", color = palette.textPrimary) },
                            leadingIcon = { Icon(AppIcons.visibilityOff, null, tint = palette.textSecondary) },
                            onClick = {
                                menuExpanded = false
                                onHide()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Listeden Kalıcı Sil", color = LiveRed) },
                            leadingIcon = { Icon(AppIcons.deleteForever, null, tint = LiveRed) },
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
}

@Composable
private fun EmptyPlaylistState(onAddClick: () -> Unit) {
    val palette = TivonTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = AppIcons.playlistPlay,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = "Henüz Çalma Listesi Yok",
                style = MaterialTheme.typography.titleLarge,
                color = palette.primary
            )
            Text(
                text = "M3U / M3U8 yayın bağlantısı ekleyin veya dahili Dosya Yöneticisinden yerel bir .m3u dosyası açın.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onAddClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = PureBlack
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_add_playlist_button")
            ) {
                Icon(AppIcons.add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Çalma Listesi Ekle")
            }
        }
    }
}
