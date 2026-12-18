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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.ChannelEntity
import com.example.data.preferences.AppIconStyle
import com.example.data.preferences.BufferPreset
import com.example.data.preferences.DecoderMode
import com.example.data.preferences.IpTvSettings
import com.example.data.preferences.RotationButtonPosition
import com.example.data.preferences.ThemeAccentColor
import com.example.player.ExternalPlayerHelper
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
    hiddenChannels: List<ChannelEntity>,
    viewModel: IpTvViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    var showHiddenDialog by remember { mutableStateOf(false) }
    var showCrashLogsDialog by remember { mutableStateOf(false) }
    var showExternalPrefDialog by remember { mutableStateOf(false) }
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
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.setHttpHeaders(userAgentInput, refererInput) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = PureBlack
                            ),
                            modifier = Modifier
                                .align(Alignment.End)
                                .tvFocusBorder()
                        ) {
                            Text("Başlıkları Kaydet")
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
                Button(
                    onClick = { showCrashLogsDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = PureBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .tvFocusBorder()
                        .testTag("view_crash_logs_button")
                ) {
                    Icon(AppIcons.bugReport, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Çökme Kayıtlarını Görüntüle ve Paylaş")
                }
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
            onSelect = { pkg ->
                viewModel.setExternalPlayerPackage(pkg)
                showExternalPrefDialog = false
            },
            onDismiss = { showExternalPrefDialog = false }
        )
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
    onUnhideAll: () -> Unit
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
                                    TextButton(onClick = { onUnhide(ch) }) {
                                        Text("Geri Getir", color = palette.primary)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onUnhideAll,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = PureBlack),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Tümünü Geri Getir")
                    }
                }
            }
        }
    }
}

@Composable
private fun DefaultExternalPlayerDialog(
    currentPackage: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = TivonTheme.colors
    val players = remember { ExternalPlayerHelper.queryInstalledVideoPlayers(context) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.surfaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Varsayılan Harici Oynatıcı", style = MaterialTheme.typography.titleLarge, color = palette.primary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(IpTvSettings.EXTERNAL_PLAYER_ASK) }
                        .padding(vertical = 8.dp)
                ) {
                    RadioButton(
                        selected = currentPackage == IpTvSettings.EXTERNAL_PLAYER_ASK,
                        onClick = { onSelect(IpTvSettings.EXTERNAL_PLAYER_ASK) },
                        colors = RadioButtonDefaults.colors(selectedColor = palette.primary)
                    )
                    Text("Her Zaman Sor", color = palette.textPrimary)
                }
                players.forEach { app ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(app.packageName) }
                            .padding(vertical = 8.dp)
                    ) {
                        RadioButton(
                            selected = currentPackage == app.packageName,
                            onClick = { onSelect(app.packageName) },
                            colors = RadioButtonDefaults.colors(selectedColor = palette.primary)
                        )
                        Column {
                            Text(app.appName, color = palette.textPrimary)
                            Text(app.packageName, color = palette.textDim, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Kapat", color = palette.textSecondary)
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                CrashLogger.deleteCrashLog(viewing.file)
                                logs = CrashLogger.listCrashLogs(context)
                                selectedLog = null
                            },
                            border = BorderStroke(1.dp, LiveRed),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(AppIcons.delete, null, tint = LiveRed, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sil", color = LiveRed)
                        }
                        Button(
                            onClick = {
                                val intent = CrashLogger.createShareIntent(context, viewing.file)
                                context.startActivity(Intent.createChooser(intent, "Çökme Kaydını Paylaş"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = PureBlack),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(AppIcons.share, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Paylaş")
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
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                CrashLogger.clearAllLogs(context)
                                logs = emptyList()
                            },
                            border = BorderStroke(1.dp, LiveRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Tüm Kayıtları Temizle", color = LiveRed)
                        }
                    }
                }
            }
        }
    }
}
