package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.crash.CrashLogItem
import com.example.crash.CrashLogger
import com.example.data.local.CategorySummary
import com.example.data.local.ChannelEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.SqlQueryResult
import com.example.data.local.SqlTableStats
import com.example.data.local.WatchHistoryEntity
import com.example.data.preferences.AppIconStyle
import com.example.data.preferences.BufferPreset
import com.example.data.preferences.DecoderMode
import com.example.data.preferences.IpTvSettings
import com.example.data.preferences.MarqueeSpeed
import com.example.data.preferences.PlayerCardSize
import com.example.data.preferences.PlayerCardSpacing
import com.example.data.preferences.RotationButtonPosition
import com.example.data.preferences.ThemeAccentColor
import com.example.player.ExternalPlayerHelper
import com.example.stalker.StalkerPortalClient
import com.example.storage.StorageManagerHelper
import com.example.ui.components.AddPlaylistDialog
import com.example.ui.components.SqlDatabaseDialog
import com.example.ui.components.WatchHistoryDialog
import com.example.ui.components.tvFocusBorder
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LiveRed
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme
import com.example.ui.viewmodel.IpTvViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: IpTvSettings,
    playlists: List<PlaylistEntity> = emptyList(),
    selectedPlaylist: PlaylistEntity? = null,
    categories: List<CategorySummary> = emptyList(),
    hiddenChannels: List<ChannelEntity>,
    viewModel: IpTvViewModel,
    recentWatchHistory: List<WatchHistoryEntity> = emptyList(),
    sqlStats: SqlTableStats = SqlTableStats(),
    sqlQueryResult: SqlQueryResult? = null,
    onResumeHistory: (WatchHistoryEntity) -> Unit = {},
    onOpenFiles: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    var showHiddenDialog by remember { mutableStateOf(false) }
    var showCrashLogsDialog by remember { mutableStateOf(false) }
    var showExternalPrefDialog by remember { mutableStateOf(false) }
    var showManagePlaylistsDialog by remember { mutableStateOf(false) }
    var showManageCategoriesDialog by remember { mutableStateOf(false) }
    var showStalkerAddDialog by remember { mutableStateOf(false) }
    var showWatchHistoryDialog by remember { mutableStateOf(false) }
    var showSqlDialog by remember { mutableStateOf(false) }
    var userAgentInput by remember(settings.customUserAgent) { mutableStateOf(settings.customUserAgent) }
    var refererInput by remember(settings.customReferer) { mutableStateOf(settings.customReferer) }

    val allKnownExtensions = remember {
        listOf("mp4", "mkv", "ts", "avi", "mov", "flv", "webm", "mp3", "aac", "m3u", "m3u8")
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.settings, contentDescription = null, tint = palette.primary)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Tivon Ayarları",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primary
                    )
                    Text(
                        text = "Türkçe • Tema, İkon Seti, Oynatıcı Motoru ve Çökme Günlüğü",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 0. Dosyalar, MAC Stalker & Liste/Kategori Yönetimi
            item { SectionTitle("Dosyalar, Portallar ve Liste Yönetimi") }
            item {
                SettingsActionRow(
                    icon = AppIcons.folderOpen,
                    title = "Dosyalar (Dosya Yöneticisi)",
                    subtitle = "Dahili Depolama, SD Kart, USB OTG ve ekran kayıtlarına göz atın",
                    onClick = onOpenFiles,
                    testTag = "settings_open_files_button"
                )
            }
            item {
                SettingsActionRow(
                    icon = AppIcons.dns,
                    title = "MAC Stalker Portal Ekle",
                    subtitle = "MAG / Stalker / Ministra portal URL ve MAC adresi ile bağlanın",
                    onClick = { showStalkerAddDialog = true },
                    testTag = "settings_add_stalker_button"
                )
            }
            item {
                SettingsActionRow(
                    icon = AppIcons.checklist,
                    title = "Çalma Listelerini Yönet (Toplu Seç / Sil)",
                    subtitle = "${playlists.size} kayıtlı liste • Çoklu seçimle toplu silme ve geçiş",
                    onClick = { showManagePlaylistsDialog = true },
                    testTag = "settings_manage_playlists_button"
                )
            }
            item {
                SettingsActionRow(
                    icon = AppIcons.block,
                    title = "Kategori Engelleme ve Silme",
                    subtitle = "${categories.size} aktif kategori • ${settings.blockedCategories.size} engelli kategori",
                    onClick = { showManageCategoriesDialog = true },
                    testTag = "settings_manage_categories_button"
                )
            }

            // 1. Görünüm: Tema Rengi & İkon Seti Seçimi
            item { SectionTitle("Görünüm ve Kişiselleştirme") }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.palette, null, tint = palette.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Tema Rengi Seçimi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Saf siyah arka plan üzerindeki vurgu, yazı ve ikon rengi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeAccentColor.entries.forEach { option ->
                                val isSelected = settings.themeColor == option
                                val swatchColor = Color(option.primaryHex)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) palette.container else PureBlack,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) swatchColor else palette.surfaceBorder
                                    ),
                                    modifier = Modifier
                                        .tvFocusBorder(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.setThemeColor(option) }
                                        .testTag("theme_color_${option.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = PureBlack,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) swatchColor else palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.style, null, tint = palette.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "İkon Görünümü / İkon Seti Seçimi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Oynatıcı ve menülerdeki ikon stilini anında değiştirir",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        AppIconStyle.entries.forEach { styleOption ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusBorder()
                                    .clickable { viewModel.setIconStyle(styleOption) }
                                    .padding(vertical = 4.dp)
                                    .testTag("icon_style_${styleOption.name.lowercase()}")
                            ) {
                                RadioButton(
                                    selected = settings.iconStyle == styleOption,
                                    onClick = { viewModel.setIconStyle(styleOption) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = palette.primary,
                                        unselectedColor = palette.textSecondary
                                    )
                                )
                                Text(
                                    text = styleOption.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (settings.iconStyle == styleOption) palette.primary else palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // 2. Ekran & PiP
            item { SectionTitle("Ekran ve Mini Ekran (PiP)") }
            item {
                SettingsToggleRow(
                    icon = if (settings.fullScreenMode) AppIcons.fullscreenExit else AppIcons.fullscreen,
                    title = "Tam Ekran Modu",
                    subtitle = "Bildirim panelini ve alt navigasyon tuşlarını gizler",
                    checked = settings.fullScreenMode,
                    onCheckedChange = { viewModel.setFullScreenMode(it) },
                    testTag = "setting_full_screen_mode"
                )
            }
            item {
                SettingsToggleRow(
                    icon = AppIcons.screenLockPortrait,
                    title = "Ekran Sürekli Açık Kalsın",
                    subtitle = "Uygulama ve oynatıcı açıkken ekran uyku modunu engeller",
                    checked = settings.keepScreenOn,
                    onCheckedChange = { viewModel.setKeepScreenOn(it) },
                    testTag = "setting_keep_screen_on"
                )
            }
            item {
                SettingsToggleRow(
                    icon = AppIcons.pip,
                    title = "PiP (Mini Ekran) Modu",
                    subtitle = "Uygulamadan çıkıldığında yayını küçük pencerede oynatmaya devam eder",
                    checked = settings.pipEnabled,
                    onCheckedChange = { viewModel.setPipEnabled(it) },
                    testTag = "setting_pip"
                )
            }
            item {
                SettingsToggleRow(
                    icon = AppIcons.pip,
                    title = "En Küçük Boyutlu PiP Penceresi",
                    subtitle = "Mini ekranı sistemin izin verdiği en kompakt boyutta açar",
                    checked = settings.compactPipMode,
                    onCheckedChange = { viewModel.setCompactPipMode(it) },
                    testTag = "setting_compact_pip"
                )
            }

            // 2.2 Kanal Kartları ve Kayan Yazı (EPG)
            item { SectionTitle("Kanal Kartları ve Kayan Yazı") }
            item {
                SettingsToggleRow(
                    icon = AppIcons.liveTv,
                    title = "Yayın Altında Kanal Kartları",
                    subtitle = "Oynatma esnasında kanal kartlarını yayının hemen altında gösterir",
                    checked = settings.showPlayerChannelCards,
                    onCheckedChange = { viewModel.setShowPlayerChannelCards(it) },
                    testTag = "setting_show_player_channel_cards"
                )
            }
            item {
                SettingsToggleRow(
                    icon = AppIcons.swipe,
                    title = "Kartlarda Kayan EPG Yazısı",
                    subtitle = "Yayın akışı bilgilerini kartlar üzerinde kayan yazı olarak gösterir",
                    checked = settings.showCardEpgMarquee,
                    onCheckedChange = { viewModel.setShowCardEpgMarquee(it) },
                    testTag = "setting_show_card_epg_marquee"
                )
            }
            item {
                SettingsToggleRow(
                    icon = AppIcons.visibility,
                    title = "Kartlarda Kanal Logoları",
                    subtitle = "Kanal kartlarında kanal simgelerini gösterir",
                    checked = settings.showCardLogos,
                    onCheckedChange = { viewModel.setShowCardLogos(it) },
                    testTag = "setting_show_card_logos"
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Kart Boyutu",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlayerCardSize.entries.forEach { sizeOption ->
                                val selected = settings.playerCardSize == sizeOption
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setPlayerCardSize(sizeOption) },
                                    label = { Text(sizeOption.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.container,
                                        selectedLabelColor = palette.primary,
                                        containerColor = PureBlack,
                                        labelColor = palette.textSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = palette.surfaceBorder,
                                        selectedBorderColor = palette.primary
                                    ),
                                    modifier = Modifier
                                        .tvFocusBorder()
                                        .testTag("card_size_${sizeOption.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "Yayın Altı Kart Mesafesi",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlayerCardSpacing.entries.forEach { spacingOption ->
                                val selected = settings.playerCardSpacing == spacingOption
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setPlayerCardSpacing(spacingOption) },
                                    label = { Text(spacingOption.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.container,
                                        selectedLabelColor = palette.primary,
                                        containerColor = PureBlack,
                                        labelColor = palette.textSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = palette.surfaceBorder,
                                        selectedBorderColor = palette.primary
                                    ),
                                    modifier = Modifier
                                        .tvFocusBorder()
                                        .testTag("card_spacing_${spacingOption.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "Kayan Yazı Hızı",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MarqueeSpeed.entries.forEach { speedOption ->
                                val selected = settings.cardMarqueeSpeed == speedOption
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setCardMarqueeSpeed(speedOption) },
                                    label = { Text(speedOption.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.container,
                                        selectedLabelColor = palette.primary,
                                        containerColor = PureBlack,
                                        labelColor = palette.textSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = palette.surfaceBorder,
                                        selectedBorderColor = palette.primary
                                    ),
                                    modifier = Modifier
                                        .tvFocusBorder()
                                        .testTag("marquee_speed_${speedOption.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // 2.5 Son İzlenen & SQLite Veritabanı
            item { SectionTitle("Son İzlenen Yayın ve SQL Veritabanı") }
            item {
                SettingsToggleRow(
                    icon = AppIcons.history,
                    title = "Son İzlenen Yayını Tut",
                    subtitle = "İzlenen yayınları SQLite geçmişinde saklar",
                    checked = settings.rememberLastWatched,
                    onCheckedChange = { viewModel.setRememberLastWatched(it) },
                    testTag = "setting_remember_last_watched"
                )
            }
            if (settings.rememberLastWatched) {
                item {
                    SettingsToggleRow(
                        icon = AppIcons.restore,
                        title = "Açılışta Son Yayını Oynat",
                        subtitle = "Uygulama açılınca son izlenen yayına otomatik bağlanır",
                        checked = settings.autoResumeLastWatched,
                        onCheckedChange = { viewModel.setAutoResumeLastWatched(it) },
                        testTag = "setting_auto_resume_last_watched"
                    )
                }
                item {
                    SettingsActionRow(
                        icon = AppIcons.history,
                        title = "İzleme Geçmişi (SQLite)",
                        subtitle = "${recentWatchHistory.size} kayıtlı yayın",
                        onClick = { showWatchHistoryDialog = true },
                        testTag = "settings_watch_history_button"
                    )
                }
            }
            item {
                SettingsActionRow(
                    icon = AppIcons.storage,
                    title = "SQL Veritabanı (SQLite)",
                    subtitle = "Tablo sayıları, VACUUM, yedekleme ve salt okunur konsol",
                    onClick = {
                        viewModel.refreshSqlStats()
                        showSqlDialog = true
                    },
                    testTag = "settings_sql_database_button"
                )
            }

            // 3. Oynatıcı Kontrolleri & Ekran Yönlendirme Butonu Konumu
            item { SectionTitle("Oynatıcı Kontrolleri") }
            item {
                SettingsToggleRow(
                    icon = AppIcons.touchApp,
                    title = "Dikey Parlaklık & Ses Kontrolleri",
                    subtitle = "Sol kenarda parlaklık, sağ kenarda ses (%200 artırma dahil) göstergesi",
                    checked = settings.touchGesturesEnabled,
                    onCheckedChange = { viewModel.setTouchGesturesEnabled(it) },
                    testTag = "setting_touch_gestures"
                )
            }
            item {
                SettingsToggleRow(
                    icon = AppIcons.swipe,
                    title = "Sağ / Sol Kaydırma ile Kanal Değiştir",
                    subtitle = "Yayın izlerken yatay kaydırma ile önceki/sonraki kanala geç",
                    checked = settings.swipeChannelSwitchEnabled,
                    onCheckedChange = { viewModel.setSwipeChannelSwitchEnabled(it) },
                    testTag = "setting_swipe_channel"
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.screenRotation, null, tint = palette.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ekran Yönlendirme Butonu Konumu",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        RotationButtonPosition.entries.forEach { pos ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusBorder()
                                    .clickable { viewModel.setRotationButtonPosition(pos) }
                                    .padding(vertical = 4.dp)
                                    .testTag("rotation_pos_${pos.name.lowercase()}")
                            ) {
                                RadioButton(
                                    selected = settings.rotationButtonPosition == pos,
                                    onClick = { viewModel.setRotationButtonPosition(pos) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = palette.primary,
                                        unselectedColor = palette.textSecondary
                                    )
                                )
                                Text(
                                    text = pos.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (settings.rotationButtonPosition == pos) palette.primary else palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.timer, null, tint = palette.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Kontrol Gizlenme Süresi",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IpTvSettings.CONTROLS_TIMEOUT_OPTIONS.forEach { sec ->
                                val selected = settings.controlsTimeoutSec == sec
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setControlsTimeoutSec(sec) },
                                    label = { Text("$sec sn") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.container,
                                        selectedLabelColor = palette.primary,
                                        containerColor = PureBlack,
                                        labelColor = palette.textSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = palette.surfaceBorder,
                                        selectedBorderColor = palette.primary
                                    ),
                                    modifier = Modifier
                                        .tvFocusBorder()
                                        .testTag("timeout_chip_$sec")
                                )
                            }
                        }
                    }
                }
            }

            // 4. Yayın Motoru (Media3)
            item { SectionTitle("Yayın Oynatma Motoru (Media3)") }
            item {
                SettingsToggleRow(
                    icon = AppIcons.refresh,
                    title = "Otomatik Yeniden Bağlanma",
                    subtitle = "Ağ kopmalarında yayına otomatik tekrar bağlanır",
                    checked = settings.autoReconnect,
                    onCheckedChange = { viewModel.setAutoReconnect(it) },
                    testTag = "setting_auto_reconnect"
                )
            }
            item {
                SettingsToggleRow(
                    icon = AppIcons.skipNext,
                    title = "Bozuk yayında sonraki kanala otomatik geç",
                    subtitle = "Yayın açılmazsa veya akış hatası verirse sıradaki kanala geçer",
                    checked = settings.autoNextOnError,
                    onCheckedChange = { viewModel.setAutoNextOnError(it) },
                    testTag = "setting_auto_next_on_error"
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.memory, null, tint = palette.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Dekoder Modu (OTO / HW / SW)",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        DecoderMode.entries.forEach { mode ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusBorder()
                                    .clickable { viewModel.setDecoderMode(mode) }
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(
                                    selected = settings.decoderMode == mode,
                                    onClick = { viewModel.setDecoderMode(mode) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = palette.primary,
                                        unselectedColor = palette.textSecondary
                                    )
                                )
                                Text(
                                    text = "${mode.badge} • ${mode.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (settings.decoderMode == mode) palette.primary else palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Akıllı Tampon (Buffer) Profili",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        BufferPreset.entries.forEach { preset ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusBorder()
                                    .clickable { viewModel.setBufferPreset(preset) }
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(
                                    selected = settings.bufferPreset == preset,
                                    onClick = { viewModel.setBufferPreset(preset) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = palette.primary,
                                        unselectedColor = palette.textSecondary
                                    )
                                )
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (settings.bufferPreset == preset) palette.primary else palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Özel HTTP Başlıkları (User-Agent & Referer)",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val tfColors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.surfaceBorder,
                            focusedLabelColor = palette.primary,
                            unfocusedLabelColor = palette.textSecondary,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        )
                        OutlinedTextField(
                            value = userAgentInput,
                            onValueChange = { userAgentInput = it },
                            label = { Text("User-Agent") },
                            singleLine = true,
                            colors = tfColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = refererInput,
                            onValueChange = { refererInput = it },
                            label = { Text("Referer (İsteğe Bağlı)") },
                            singleLine = true,
                            colors = tfColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        IconButton(
                            onClick = { viewModel.setHttpHeaders(userAgentInput, refererInput) },
                            modifier = Modifier
                                .align(Alignment.End)
                                .tvFocusBorder()
                                .testTag("save_http_headers_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.save,
                                contentDescription = "HTTP Başlıklarını Kaydet",
                                tint = palette.primary
                            )
                        }
                    }
                }
            }

            // 5. Yerel & 3. Parti Medya Yürütme
            item { SectionTitle("Yerel ve 3. Parti Medya Yürütme") }
            item {
                SettingsToggleRow(
                    icon = AppIcons.videoFile,
                    title = "Harici Medyayı Otomatik Algıla / Yürüt",
                    subtitle = "Dış uygulamalardan 'Birlikte Aç' ile gelen medya ve M3U dosyalarını açar",
                    checked = settings.autoDetectExternalMedia,
                    onCheckedChange = { viewModel.setAutoDetectExternalMedia(it) },
                    testTag = "setting_auto_detect_media"
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Algılanacak Dosya Uzantıları",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allKnownExtensions.forEach { ext ->
                                val selected = ext in settings.allowedMediaExtensions
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.toggleMediaExtension(ext) },
                                    label = { Text(".$ext") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.container,
                                        selectedLabelColor = palette.primary,
                                        containerColor = PureBlack,
                                        labelColor = palette.textDim
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = palette.surfaceBorder,
                                        selectedBorderColor = palette.primary
                                    ),
                                    modifier = Modifier.tvFocusBorder()
                                )
                            }
                        }
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusBorder()
                        .clickable { showExternalPrefDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.openInNew, contentDescription = null, tint = palette.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Varsayılan Harici Oynatıcı Tercihi",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (settings.externalPlayerPackage == IpTvSettings.EXTERNAL_PLAYER_ASK) {
                                    "Her zaman sor"
                                } else {
                                    settings.externalPlayerPackage
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primary
                            )
                        }
                    }
                }
            }

            // 6. Gizlenen Kanallar
            item { SectionTitle("Kanal Yönetimi") }
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.surfaceBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusBorder()
                        .clickable { showHiddenDialog = true }
                        .testTag("manage_hidden_channels_button")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.visibility, contentDescription = null, tint = palette.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gizlenen Kanalları Yönet",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${hiddenChannels.size} gizli kanal bulunuyor",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            // 7. Çökme Günlüğü (Crash Logger)
            item { SectionTitle("Sistem ve Çökme Günlüğü") }
            item {
                SettingsActionRow(
                    icon = AppIcons.bugReport,
                    title = "Çökme Kayıtları",
                    subtitle = "Hata ve oynatıcı günlüklerini görüntüle veya paylaş",
                    onClick = { showCrashLogsDialog = true },
                    testTag = "view_crash_logs_button"
                )
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showHiddenDialog) {
        HiddenChannelsDialog(
            hiddenChannels = hiddenChannels,
            onDismiss = { showHiddenDialog = false },
            onUnhide = { viewModel.unhideChannel(it) },
            onUnhideAll = {
                viewModel.unhideAllChannels()
                showHiddenDialog = false
            },
            onDeleteAllHidden = {
                viewModel.deleteAllHiddenChannels()
                showHiddenDialog = false
            }
        )
    }

    if (showCrashLogsDialog) {
        CrashLogsDialog(
            onDismiss = { showCrashLogsDialog = false }
        )
    }

    if (showExternalPrefDialog) {
        DefaultExternalPlayerDialog(
            currentPackage = settings.externalPlayerPackage,
            savedCustomPackages = settings.customExternalPlayerPackages.toList().sorted(),
            onAddCustomPackage = { pkg -> viewModel.addCustomExternalPlayerPackage(pkg) },
            onRemoveCustomPackage = { pkg -> viewModel.removeCustomExternalPlayerPackage(pkg) },
            onSelect = { pkg ->
                viewModel.setExternalPlayerPackage(pkg)
                showExternalPrefDialog = false
            },
            onDismiss = { showExternalPrefDialog = false }
        )
    }

    if (showWatchHistoryDialog) {
        WatchHistoryDialog(
            history = recentWatchHistory,
            onResume = onResumeHistory,
            onDeleteItem = { id -> viewModel.deleteWatchHistoryItem(id) },
            onClearAll = { viewModel.clearWatchHistory() },
            onDismiss = { showWatchHistoryDialog = false }
        )
    }

    if (showSqlDialog) {
        SqlDatabaseDialog(
            stats = sqlStats,
            queryResult = sqlQueryResult,
            onRefreshStats = { viewModel.refreshSqlStats() },
            onOptimize = { viewModel.optimizeDatabase() },
            onExportBackup = { onExported -> viewModel.exportDatabaseBackup(onExported) },
            onClearEpg = { viewModel.clearAllEpgData() },
            onClearHistory = { viewModel.clearWatchHistory() },
            onRunQuery = { q -> viewModel.runSqlQuery(q) },
            onClearResult = { viewModel.clearSqlQueryResult() },
            onDismiss = { showSqlDialog = false }
        )
    }

    if (showStalkerAddDialog) {
        AddPlaylistDialog(
            onDismiss = { showStalkerAddDialog = false },
            onAddUrl = { name, url, epg -> viewModel.importPlaylistFromUrl(name, url, epg) },
            onPickLocalM3u = { uri, fileName -> viewModel.importPickedM3uUri(uri, fileName) },
            onAddStalker = { name, portalUrl, mac, epg -> viewModel.importStalkerPortal(name, portalUrl, mac, epg) },
            initialTab = 2
        )
    }

    if (showManagePlaylistsDialog) {
        ManagePlaylistsDialog(
            playlists = playlists,
            selectedPlaylistId = selectedPlaylist?.id,
            onDismiss = { showManagePlaylistsDialog = false },
            onSelectPlaylist = { id ->
                viewModel.selectPlaylist(id)
                showManagePlaylistsDialog = false
            },
            onDeleteSelected = { ids ->
                viewModel.deletePlaylists(ids)
            }
        )
    }

    if (showManageCategoriesDialog) {
        ManageCategoriesDialog(
            categories = categories,
            blockedCategories = settings.blockedCategories.toList().sorted(),
            onDismiss = { showManageCategoriesDialog = false },
            onBlockCategories = { titles -> viewModel.blockCategories(titles) },
            onDeleteCategories = { titles -> viewModel.deleteCategoriesPermanently(titles) },
            onUnblockCategory = { title -> viewModel.unblockCategory(title) },
            onUnblockAll = { viewModel.unblockAllCategories() }
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = TivonTheme.colors
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.surfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusBorder()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
            Icon(AppIcons.chevronRight, contentDescription = null, tint = palette.textSecondary)
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title.uppercase(Locale("tr", "TR")),
        style = MaterialTheme.typography.labelMedium,
        color = TivonTheme.colors.primary,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = TivonTheme.colors
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.surfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusBorder()
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureBlack,
                    checkedTrackColor = palette.primary,
                    uncheckedThumbColor = palette.textSecondary,
                    uncheckedTrackColor = PureBlack,
                    uncheckedBorderColor = palette.surfaceBorder
                )
            )
        }
    }
}

@Composable
private fun HiddenChannelsDialog(
    hiddenChannels: List<ChannelEntity>,
    onDismiss: () -> Unit,
    onUnhide: (ChannelEntity) -> Unit,
    onUnhideAll: () -> Unit,
    onDeleteAllHidden: () -> Unit
) {
    val palette = TivonTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Gizlenen Kanallar", style = MaterialTheme.typography.titleLarge, color = palette.primary)
                    IconButton(onClick = onDismiss) {
                        Icon(AppIcons.close, contentDescription = "Kapat", tint = palette.textSecondary)
                    }
                }
                HorizontalDivider(color = palette.surfaceBorder)
                Spacer(modifier = Modifier.height(8.dp))

                if (hiddenChannels.isEmpty()) {
                    Text(
                        text = "Gizlenmiş kanal bulunmuyor.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(hiddenChannels, key = { it.id }) { ch ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.surfaceCard,
                                border = BorderStroke(1.dp, palette.surfaceBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ch.name, color = palette.textPrimary, style = MaterialTheme.typography.titleMedium)
                                        Text(ch.groupTitle, color = palette.textDim, style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = { onUnhide(ch) }) {
                                        Icon(
                                            imageVector = AppIcons.restore,
                                            contentDescription = "Kanalı Geri Getir",
                                            tint = palette.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = onDeleteAllHidden) {
                            Icon(
                                imageVector = AppIcons.deleteForever,
                                contentDescription = "Tüm Gizli Kanalları Sil",
                                tint = LiveRed
                            )
                        }
                        IconButton(onClick = onUnhideAll) {
                            Icon(
                                imageVector = AppIcons.restore,
                                contentDescription = "Tüm Gizli Kanalları Geri Getir",
                                tint = palette.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagePlaylistsDialog(
    playlists: List<PlaylistEntity>,
    selectedPlaylistId: Long?,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onDeleteSelected: (List<Long>) -> Unit
) {
    val palette = TivonTheme.colors
    var checkedIds by remember(playlists) { mutableStateOf(emptySet<Long>()) }
    val allSelected = playlists.isNotEmpty() && checkedIds.size == playlists.size

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .testTag("manage_playlists_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Çalma Listelerini Yönet",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(AppIcons.close, contentDescription = "Kapat", tint = palette.textSecondary)
                    }
                }
                HorizontalDivider(color = palette.surfaceBorder)
                Spacer(modifier = Modifier.height(8.dp))

                if (playlists.isEmpty()) {
                    Text(
                        text = "Kayıtlı çalma listesi bulunmuyor.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    checkedIds = if (allSelected) emptySet() else playlists.map { it.id }.toSet()
                                }
                            ) {
                                Icon(
                                    AppIcons.selectAll,
                                    contentDescription = if (allSelected) "Seçimi Kaldır" else "Tümünü Seç",
                                    tint = palette.primary
                                )
                            }
                            Text(
                                text = "${checkedIds.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                if (checkedIds.isNotEmpty()) {
                                    onDeleteSelected(checkedIds.toList())
                                    checkedIds = emptySet()
                                }
                            },
                            enabled = checkedIds.isNotEmpty(),
                            modifier = Modifier.testTag("bulk_delete_playlists_button")
                        ) {
                            Icon(
                                AppIcons.deleteForever,
                                contentDescription = "Seçili Listeleri Sil",
                                tint = if (checkedIds.isNotEmpty()) LiveRed else palette.textDim
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            val isChecked = pl.id in checkedIds
                            val isActive = pl.id == selectedPlaylistId
                            val typeBadge = when (pl.sourceType) {
                                StalkerPortalClient.SOURCE_TYPE_STALKER -> "MAC Stalker"
                                "LOCAL_URI" -> "Yerel Dosya"
                                else -> "M3U URL"
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isChecked) palette.container else palette.surfaceCard,
                                border = BorderStroke(1.dp, if (isChecked || isActive) palette.primary else palette.surfaceBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        checkedIds = if (isChecked) checkedIds - pl.id else checkedIds + pl.id
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            checkedIds = if (checked) checkedIds + pl.id else checkedIds - pl.id
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = palette.primary,
                                            uncheckedColor = palette.textSecondary,
                                            checkmarkColor = PureBlack
                                        )
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pl.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isActive) palette.primary else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$typeBadge • ${pl.channelCount} kanal" + if (isActive) " • Aktif" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textDim
                                        )
                                    }
                                    if (!isActive) {
                                        IconButton(onClick = { onSelectPlaylist(pl.id) }) {
                                            Icon(
                                                imageVector = AppIcons.playArrow,
                                                contentDescription = "Listeyi Aç",
                                                tint = palette.primary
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
}

@Composable
private fun ManageCategoriesDialog(
    categories: List<CategorySummary>,
    blockedCategories: List<String>,
    onDismiss: () -> Unit,
    onBlockCategories: (List<String>) -> Unit,
    onDeleteCategories: (List<String>) -> Unit,
    onUnblockCategory: (String) -> Unit,
    onUnblockAll: () -> Unit
) {
    val palette = TivonTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCategories by remember(categories) { mutableStateOf(emptySet<String>()) }
    var customBlockInput by remember { mutableStateOf("") }
    val allSelected = categories.isNotEmpty() && selectedCategories.size == categories.size

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .testTag("manage_categories_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Kategori Engelleme ve Silme",
                        style = MaterialTheme.typography.titleMedium,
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
                        text = { Text("Aktif (${categories.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Engellenenler (${blockedCategories.size})") }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (selectedTab == 0) {
                    if (categories.isEmpty()) {
                        Text(
                            text = "Aktif listede kategori bulunmuyor.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        selectedCategories = if (allSelected) {
                                            emptySet()
                                        } else {
                                            categories.map { it.groupTitle }.toSet()
                                        }
                                    }
                                ) {
                                    Icon(
                                        AppIcons.selectAll,
                                        contentDescription = if (allSelected) "Seçimi Kaldır" else "Tümünü Seç",
                                        tint = palette.primary
                                    )
                                }
                                Text(
                                    text = "${selectedCategories.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.primary
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        if (selectedCategories.isNotEmpty()) {
                                            onBlockCategories(selectedCategories.toList())
                                            selectedCategories = emptySet()
                                        }
                                    },
                                    enabled = selectedCategories.isNotEmpty()
                                ) {
                                    Icon(
                                        AppIcons.block,
                                        contentDescription = "Seçili Kategorileri Engelle",
                                        tint = if (selectedCategories.isNotEmpty()) palette.primary else palette.textDim
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (selectedCategories.isNotEmpty()) {
                                            onDeleteCategories(selectedCategories.toList())
                                            selectedCategories = emptySet()
                                        }
                                    },
                                    enabled = selectedCategories.isNotEmpty()
                                ) {
                                    Icon(
                                        AppIcons.deleteForever,
                                        contentDescription = "Seçili Kategorileri Kalıcı Sil",
                                        tint = if (selectedCategories.isNotEmpty()) LiveRed else palette.textDim
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(categories, key = { it.groupTitle }) { cat ->
                                val isChecked = cat.groupTitle in selectedCategories
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isChecked) palette.container else palette.surfaceCard,
                                    border = BorderStroke(1.dp, if (isChecked) palette.primary else palette.surfaceBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedCategories = if (isChecked) {
                                                selectedCategories - cat.groupTitle
                                            } else {
                                                selectedCategories + cat.groupTitle
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                selectedCategories = if (checked) {
                                                    selectedCategories + cat.groupTitle
                                                } else {
                                                    selectedCategories - cat.groupTitle
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = palette.primary,
                                                uncheckedColor = palette.textSecondary,
                                                checkmarkColor = PureBlack
                                            )
                                        )
                                        Text(
                                            text = cat.groupTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${cat.channelCount}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.primary,
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customBlockInput,
                            onValueChange = { customBlockInput = it },
                            label = { Text("Kategori adı engelle") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.surfaceBorder,
                                focusedLabelColor = palette.primary,
                                unfocusedLabelColor = palette.textSecondary,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val trimmed = customBlockInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    onBlockCategories(listOf(trimmed))
                                    customBlockInput = ""
                                }
                            },
                            enabled = customBlockInput.isNotBlank()
                        ) {
                            Icon(
                                imageVector = AppIcons.add,
                                contentDescription = "Kategori Engelle",
                                tint = if (customBlockInput.isNotBlank()) palette.primary else palette.textDim
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (blockedCategories.isEmpty()) {
                        Text(
                            text = "Engellenmiş kategori bulunmuyor. Engellenen kategoriler liste yenilendiğinde de otomatik gizlenir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(blockedCategories, key = { it }) { catName ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.surfaceCard,
                                    border = BorderStroke(1.dp, palette.surfaceBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(AppIcons.block, null, tint = LiveRed, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = catName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { onUnblockCategory(catName) }) {
                                            Icon(
                                                imageVector = AppIcons.restore,
                                                contentDescription = "Engeli Kaldır",
                                                tint = palette.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        IconButton(
                            onClick = onUnblockAll,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(
                                imageVector = AppIcons.restore,
                                contentDescription = "Tüm Engelleri Kaldır",
                                tint = palette.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DefaultExternalPlayerDialog(
    currentPackage: String,
    savedCustomPackages: List<String>,
    onAddCustomPackage: (String) -> Unit,
    onRemoveCustomPackage: (String) -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    val players = remember { ExternalPlayerHelper.queryInstalledVideoPlayers(context) }
    var manualPackage by remember { mutableStateOf("") }
    var manualError by remember { mutableStateOf<String?>(null) }

    val installedPkgSet = remember(players) { players.map { it.packageName }.toSet() }
    val extraCustomPackages = remember(savedCustomPackages, installedPkgSet) {
        savedCustomPackages.filter { it !in installedPkgSet }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .testTag("default_external_player_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Varsayılan Harici Oynatıcı",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(AppIcons.close, contentDescription = "Kapat", tint = palette.textSecondary)
                    }
                }
                HorizontalDivider(color = palette.surfaceBorder)
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(IpTvSettings.EXTERNAL_PLAYER_ASK) }
                            .padding(vertical = 6.dp)
                    ) {
                        RadioButton(
                            selected = currentPackage == IpTvSettings.EXTERNAL_PLAYER_ASK,
                            onClick = { onSelect(IpTvSettings.EXTERNAL_PLAYER_ASK) },
                            colors = RadioButtonDefaults.colors(selectedColor = palette.primary)
                        )
                        Text("Her Zaman Sor", color = palette.textPrimary)
                    }

                    if (players.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.container,
                            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "Otomatik harici oynatıcı bulunamadı. Aşağıdan uygulamanın paket adını manuel girin (örn: org.videolan.vlc).",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    players.forEach { app ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(app.packageName) }
                                .padding(vertical = 6.dp)
                        ) {
                            RadioButton(
                                selected = currentPackage == app.packageName,
                                onClick = { onSelect(app.packageName) },
                                colors = RadioButtonDefaults.colors(selectedColor = palette.primary)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appName, color = palette.textPrimary)
                                Text(app.packageName, color = palette.textDim, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    if (extraCustomPackages.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Özel Paket Adları",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                        extraCustomPackages.forEach { pkg ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(pkg) }
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(
                                    selected = currentPackage == pkg,
                                    onClick = { onSelect(pkg) },
                                    colors = RadioButtonDefaults.colors(selectedColor = palette.primary)
                                )
                                Text(
                                    text = pkg,
                                    color = palette.textPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(onClick = { onRemoveCustomPackage(pkg) }) {
                                    Icon(
                                        imageVector = AppIcons.delete,
                                        contentDescription = "Paket Adını Sil",
                                        tint = LiveRed
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = palette.surfaceBorder)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = manualPackage,
                            onValueChange = {
                                manualPackage = it
                                manualError = null
                            },
                            label = { Text("Paket Adı") },
                            placeholder = { Text("org.videolan.vlc", color = palette.textDim) },
                            isError = manualError != null,
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.surfaceBorder,
                                focusedLabelColor = palette.primary,
                                unfocusedLabelColor = palette.textSecondary,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("default_manual_package_input")
                        )
                        IconButton(
                            onClick = {
                                val pkg = manualPackage.trim()
                                if (!ExternalPlayerHelper.isValidPackageName(pkg)) {
                                    manualError = "Geçersiz paket adı"
                                    return@IconButton
                                }
                                onAddCustomPackage(pkg)
                                manualPackage = ""
                            },
                            modifier = Modifier.testTag("default_add_custom_package_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.add,
                                contentDescription = "Listeye Ekle",
                                tint = palette.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                val pkg = manualPackage.trim()
                                if (!ExternalPlayerHelper.isValidPackageName(pkg)) {
                                    manualError = "Geçersiz paket adı"
                                    return@IconButton
                                }
                                onAddCustomPackage(pkg)
                                onSelect(pkg)
                            },
                            modifier = Modifier.testTag("default_select_custom_package_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.check,
                                contentDescription = "Varsayılan Yap",
                                tint = palette.primary
                            )
                        }
                    }
                    if (manualError != null) {
                        Text(
                            text = manualError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiveRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CrashLogsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    var logs by remember { mutableStateOf(CrashLogger.listCrashLogs(context)) }
    var selectedLog by remember { mutableStateOf<CrashLogItem?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR")) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .testTag("crash_logs_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (selectedLog == null) "Tivon Çökme Kayıtları" else selectedLog!!.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (selectedLog != null) selectedLog = null else onDismiss()
                    }) {
                        Icon(AppIcons.close, contentDescription = "Kapat", tint = palette.textSecondary)
                    }
                }
                HorizontalDivider(color = palette.surfaceBorder)
                Spacer(modifier = Modifier.height(8.dp))

                val viewing = selectedLog
                if (viewing != null) {
                    val content = remember(viewing) { CrashLogger.readCrashLog(viewing.file) }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .background(PureBlack, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = content,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(
                            onClick = {
                                CrashLogger.deleteCrashLog(viewing.file)
                                logs = CrashLogger.listCrashLogs(context)
                                selectedLog = null
                            }
                        ) {
                            Icon(
                                imageVector = AppIcons.deleteForever,
                                contentDescription = "Çökme Kaydını Sil",
                                tint = LiveRed
                            )
                        }
                        IconButton(
                            onClick = {
                                val intent = CrashLogger.createShareIntent(context, viewing.file)
                                context.startActivity(Intent.createChooser(intent, "Çökme Kaydını Paylaş"))
                            }
                        ) {
                            Icon(
                                imageVector = AppIcons.share,
                                contentDescription = "Çökme Kaydını Paylaş",
                                tint = palette.primary
                            )
                        }
                    }
                } else {
                    if (logs.isEmpty()) {
                        Text(
                            text = "Henüz kaydedilmiş bir uygulama veya oynatıcı çökme kaydı bulunmuyor.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(vertical = 28.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(logs, key = { it.fileName }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.surfaceCard,
                                    border = BorderStroke(1.dp, palette.surfaceBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedLog = item }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(AppIcons.bugReport, null, tint = palette.primary)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.fileName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = dateFmt.format(Date(item.timestampMs)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textDim
                                            )
                                        }
                                        IconButton(onClick = {
                                            val intent = CrashLogger.createShareIntent(context, item.file)
                                            context.startActivity(Intent.createChooser(intent, "Çökme Kaydını Paylaş"))
                                        }) {
                                            Icon(AppIcons.share, contentDescription = "Paylaş", tint = palette.primary)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        IconButton(
                            onClick = {
                                CrashLogger.clearAllLogs(context)
                                logs = emptyList()
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(
                                imageVector = AppIcons.deleteForever,
                                contentDescription = "Tüm Çökme Kayıtlarını Temizle",
                                tint = LiveRed
                            )
                        }
                    }
                }
            }
        }
    }
}
