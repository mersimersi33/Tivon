package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "iptv_settings")

enum class BufferPreset(
    val label: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val playBufferMs: Int,
    val rebufferMs: Int
) {
    FAST("Hızlı Başlatma (Düşük Gecikme)", 2500, 15000, 1000, 2000),
    BALANCED("Dengeli (Önerilen)", 8000, 45000, 2500, 4500),
    HIGH("Yüksek Tampon (Donma Önleyici)", 20000, 90000, 4000, 8000)
}

enum class DecoderMode(val badge: String, val label: String) {
    AUTO("OTO", "Otomatik Hibrit (HW + SW)"),
    HW("HW", "Sadece Donanım (HW)"),
    SW("SW", "Yazılım Öncelikli (SW)");

    fun next(): DecoderMode = when (this) {
        AUTO -> HW
        HW -> SW
        SW -> AUTO
    }
}

enum class ThemeAccentColor(
    val label: String,
    val primaryHex: Long,
    val darkHex: Long,
    val mutedHex: Long,
    val containerHex: Long,
    val textPrimaryHex: Long,
    val textSecondaryHex: Long,
    val textDimHex: Long,
    val borderHex: Long,
    val cardHex: Long
) {
    DARK_AMBER(
        label = "Koyu Sarı",
        primaryHex = 0xFFE5A900,
        darkHex = 0xFFD49B00,
        mutedHex = 0xFF9C7200,
        containerHex = 0xFF2B2000,
        textPrimaryHex = 0xFFF5C438,
        textSecondaryHex = 0xFFB59A5B,
        textDimHex = 0xFF7D6B3F,
        borderHex = 0xFF2E260D,
        cardHex = 0xFF161510
    ),
    GOLD(
        label = "Altın",
        primaryHex = 0xFFFFD54F,
        darkHex = 0xFFFFC107,
        mutedHex = 0xFFB28900,
        containerHex = 0xFF2D2404,
        textPrimaryHex = 0xFFFFE57F,
        textSecondaryHex = 0xFFCDB56A,
        textDimHex = 0xFF8A7945,
        borderHex = 0xFF33290C,
        cardHex = 0xFF17150E
    ),
    TURQUOISE(
        label = "Turkuaz",
        primaryHex = 0xFF00E5FF,
        darkHex = 0xFF00B8D4,
        mutedHex = 0xFF00838F,
        containerHex = 0xFF00272E,
        textPrimaryHex = 0xFF84FFFF,
        textSecondaryHex = 0xFF6BBEC7,
        textDimHex = 0xFF427A82,
        borderHex = 0xFF0B353B,
        cardHex = 0xFF0D1618
    ),
    EMERALD(
        label = "Zümrüt Yeşili",
        primaryHex = 0xFF10B981,
        darkHex = 0xFF059669,
        mutedHex = 0xFF047857,
        containerHex = 0xFF06291E,
        textPrimaryHex = 0xFF6EE7B7,
        textSecondaryHex = 0xFF68B094,
        textDimHex = 0xFF3E705D,
        borderHex = 0xFF0E382A,
        cardHex = 0xFF0E1714
    ),
    CRIMSON(
        label = "Kırmızı",
        primaryHex = 0xFFFF453A,
        darkHex = 0xFFD32F2F,
        mutedHex = 0xFF9A1B1B,
        containerHex = 0xFF2E0B0B,
        textPrimaryHex = 0xFFFF8A80,
        textSecondaryHex = 0xFFC47A76,
        textDimHex = 0xFF854C49,
        borderHex = 0xFF3D1414,
        cardHex = 0xFF170E0E
    ),
    WHITE(
        label = "Beyaz",
        primaryHex = 0xFFFFFFFF,
        darkHex = 0xFFD4D4D8,
        mutedHex = 0xFF94A3B8,
        containerHex = 0xFF262626,
        textPrimaryHex = 0xFFFFFFFF,
        textSecondaryHex = 0xFFB4B4B8,
        textDimHex = 0xFF71717A,
        borderHex = 0xFF303033,
        cardHex = 0xFF141416
    ),
    PURPLE(
        label = "Mor",
        primaryHex = 0xFFBB86FC,
        darkHex = 0xFF985EFF,
        mutedHex = 0xFF6A38C2,
        containerHex = 0xFF221338,
        textPrimaryHex = 0xFFDAB8FF,
        textSecondaryHex = 0xFFA289C4,
        textDimHex = 0xFF6C5987,
        borderHex = 0xFF321E4F,
        cardHex = 0xFF14101C
    ),
    ORANGE(
        label = "Turuncu",
        primaryHex = 0xFFFF7043,
        darkHex = 0xFFE64A19,
        mutedHex = 0xFFAC3814,
        containerHex = 0xFF2E1208,
        textPrimaryHex = 0xFFFFAB91,
        textSecondaryHex = 0xFFC48672,
        textDimHex = 0xFF875849,
        borderHex = 0xFF3D1B10,
        cardHex = 0xFF17100D
    )
}

enum class RotationButtonPosition(val label: String) {
    TOP_BAR("Üst İkon Çubuğu"),
    BOTTOM_BAR("Alt Kontrol Çubuğu")
}

enum class AppIconStyle(val label: String) {
    FILLED("Klasik Dolgulu İkonlar"),
    OUTLINED("İnce Çizgili / Minimal İkonlar"),
    ROUNDED("Yuvarlatılmış İkonlar")
}

enum class PlayerCardSize(val label: String, val widthDp: Int, val heightDp: Int) {
    COMPACT("Kompakt", 136, 56),
    NORMAL("Normal", 168, 66),
    LARGE("Büyük", 204, 78)
}

enum class PlayerCardSpacing(val label: String, val topGapDp: Int) {
    TIGHT("Çok Yakın", 4),
    CLOSE("Yayın Altında", 10),
    RELAXED("Orta Mesafe", 20)
}

enum class MarqueeSpeed(val label: String, val dpPerSec: Int) {
    SLOW("Yavaş", 24),
    NORMAL("Orta", 38),
    FAST("Hızlı", 56)
}

data class IpTvSettings(
    val keepScreenOn: Boolean = true,
    val pipEnabled: Boolean = true,
    val compactPipMode: Boolean = true,
    val touchGesturesEnabled: Boolean = true,
    val swipeChannelSwitchEnabled: Boolean = true,
    val autoDetectExternalMedia: Boolean = true,
    val allowedMediaExtensions: Set<String> = DEFAULT_MEDIA_EXTENSIONS,
    val externalPlayerPackage: String = EXTERNAL_PLAYER_ASK,
    val decoderMode: DecoderMode = DecoderMode.AUTO,
    val autoReconnect: Boolean = true,
    val autoNextOnError: Boolean = true,
    val controlsTimeoutSec: Int = 5,
    val customUserAgent: String = DEFAULT_USER_AGENT,
    val customReferer: String = "",
    val bufferPreset: BufferPreset = BufferPreset.BALANCED,
    val showHiddenFiles: Boolean = false,
    val safTreeUris: Set<String> = emptySet(),
    val themeColor: ThemeAccentColor = ThemeAccentColor.DARK_AMBER,
    val rotationButtonPosition: RotationButtonPosition = RotationButtonPosition.TOP_BAR,
    val iconStyle: AppIconStyle = AppIconStyle.FILLED,
    val blockedCategories: Set<String> = emptySet(),
    val fullScreenMode: Boolean = false,
    val rememberLastWatched: Boolean = true,
    val autoResumeLastWatched: Boolean = false,
    val customExternalPlayerPackages: Set<String> = emptySet(),
    val showPlayerChannelCards: Boolean = true,
    val showCardEpgMarquee: Boolean = true,
    val showCardLogos: Boolean = true,
    val playerCardSize: PlayerCardSize = PlayerCardSize.NORMAL,
    val playerCardSpacing: PlayerCardSpacing = PlayerCardSpacing.CLOSE,
    val cardMarqueeSpeed: MarqueeSpeed = MarqueeSpeed.NORMAL
) {
    companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        const val EXTERNAL_PLAYER_ASK = "ASK"
        val CONTROLS_TIMEOUT_OPTIONS = listOf(3, 5, 8, 10)
        val DEFAULT_MEDIA_EXTENSIONS = setOf(
            "mp4", "mkv", "ts", "avi", "mov", "flv", "webm", "mp3", "aac", "m3u", "m3u8"
        )
    }
}

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val PIP_ENABLED = booleanPreferencesKey("pip_enabled")
        val COMPACT_PIP = booleanPreferencesKey("compact_pip")
        val TOUCH_GESTURES = booleanPreferencesKey("touch_gestures")
        val SWIPE_CHANNEL = booleanPreferencesKey("swipe_channel")
        val AUTO_DETECT_EXTERNAL_MEDIA = booleanPreferencesKey("auto_detect_external_media")
        val ALLOWED_EXTENSIONS = stringSetPreferencesKey("allowed_extensions")
        val EXTERNAL_PLAYER_PKG = stringPreferencesKey("external_player_pkg")
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val AUTO_NEXT_ON_ERROR = booleanPreferencesKey("auto_next_on_error")
        val CONTROLS_TIMEOUT_SEC = intPreferencesKey("controls_timeout_sec")
        val BUFFER_PRESET = stringPreferencesKey("buffer_preset")
        val CUSTOM_USER_AGENT = stringPreferencesKey("custom_user_agent")
        val CUSTOM_REFERER = stringPreferencesKey("custom_referer")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val SAF_TREE_URIS = stringSetPreferencesKey("saf_tree_uris")
        val THEME_COLOR = stringPreferencesKey("theme_color")
        val ROTATION_BUTTON_POSITION = stringPreferencesKey("rotation_button_position")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val BLOCKED_CATEGORIES = stringSetPreferencesKey("blocked_categories")
        val FULL_SCREEN_MODE = booleanPreferencesKey("full_screen_mode")
        val REMEMBER_LAST_WATCHED = booleanPreferencesKey("remember_last_watched")
        val AUTO_RESUME_LAST_WATCHED = booleanPreferencesKey("auto_resume_last_watched")
        val CUSTOM_EXTERNAL_PLAYER_PKGS = stringSetPreferencesKey("custom_external_player_pkgs")
        val SHOW_PLAYER_CHANNEL_CARDS = booleanPreferencesKey("show_player_channel_cards")
        val SHOW_CARD_EPG_MARQUEE = booleanPreferencesKey("show_card_epg_marquee")
        val SHOW_CARD_LOGOS = booleanPreferencesKey("show_card_logos")
        val PLAYER_CARD_SIZE = stringPreferencesKey("player_card_size")
        val PLAYER_CARD_SPACING = stringPreferencesKey("player_card_spacing")
        val CARD_MARQUEE_SPEED = stringPreferencesKey("card_marquee_speed")
    }

    val settingsFlow: Flow<IpTvSettings> = context.settingsDataStore.data.map { prefs ->
        val presetName = prefs[Keys.BUFFER_PRESET] ?: BufferPreset.BALANCED.name
        val preset = runCatching { BufferPreset.valueOf(presetName) }.getOrDefault(BufferPreset.BALANCED)
        val decoderName = prefs[Keys.DECODER_MODE] ?: DecoderMode.AUTO.name
        val decoder = runCatching { DecoderMode.valueOf(decoderName) }.getOrDefault(DecoderMode.AUTO)
        val timeoutSec = (prefs[Keys.CONTROLS_TIMEOUT_SEC] ?: 5).coerceIn(3, 10)
        val themeName = prefs[Keys.THEME_COLOR] ?: ThemeAccentColor.DARK_AMBER.name
        val themeColor = runCatching { ThemeAccentColor.valueOf(themeName) }.getOrDefault(ThemeAccentColor.DARK_AMBER)
        val rotPosName = prefs[Keys.ROTATION_BUTTON_POSITION] ?: RotationButtonPosition.TOP_BAR.name
        val rotPos = runCatching { RotationButtonPosition.valueOf(rotPosName) }.getOrDefault(RotationButtonPosition.TOP_BAR)
        val iconStyleName = prefs[Keys.ICON_STYLE] ?: AppIconStyle.FILLED.name
        val iconStyle = runCatching { AppIconStyle.valueOf(iconStyleName) }.getOrDefault(AppIconStyle.FILLED)
        val cardSize = runCatching {
            PlayerCardSize.valueOf(prefs[Keys.PLAYER_CARD_SIZE] ?: PlayerCardSize.NORMAL.name)
        }.getOrDefault(PlayerCardSize.NORMAL)
        val cardSpacing = runCatching {
            PlayerCardSpacing.valueOf(prefs[Keys.PLAYER_CARD_SPACING] ?: PlayerCardSpacing.CLOSE.name)
        }.getOrDefault(PlayerCardSpacing.CLOSE)
        val marqueeSpeed = runCatching {
            MarqueeSpeed.valueOf(prefs[Keys.CARD_MARQUEE_SPEED] ?: MarqueeSpeed.NORMAL.name)
        }.getOrDefault(MarqueeSpeed.NORMAL)

        IpTvSettings(
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            pipEnabled = prefs[Keys.PIP_ENABLED] ?: true,
            compactPipMode = prefs[Keys.COMPACT_PIP] ?: true,
            touchGesturesEnabled = prefs[Keys.TOUCH_GESTURES] ?: true,
            swipeChannelSwitchEnabled = prefs[Keys.SWIPE_CHANNEL] ?: true,
            autoDetectExternalMedia = prefs[Keys.AUTO_DETECT_EXTERNAL_MEDIA] ?: true,
            allowedMediaExtensions = prefs[Keys.ALLOWED_EXTENSIONS] ?: IpTvSettings.DEFAULT_MEDIA_EXTENSIONS,
            externalPlayerPackage = prefs[Keys.EXTERNAL_PLAYER_PKG] ?: IpTvSettings.EXTERNAL_PLAYER_ASK,
            decoderMode = decoder,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            autoNextOnError = prefs[Keys.AUTO_NEXT_ON_ERROR] ?: true,
            controlsTimeoutSec = timeoutSec,
            bufferPreset = preset,
            customUserAgent = prefs[Keys.CUSTOM_USER_AGENT]
                ?.takeIf { it.isNotBlank() && !it.startsWith("Tivon/1.0") }
                ?: IpTvSettings.DEFAULT_USER_AGENT,
            customReferer = prefs[Keys.CUSTOM_REFERER] ?: "",
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            safTreeUris = prefs[Keys.SAF_TREE_URIS] ?: emptySet(),
            themeColor = themeColor,
            rotationButtonPosition = rotPos,
            iconStyle = iconStyle,
            blockedCategories = prefs[Keys.BLOCKED_CATEGORIES] ?: emptySet(),
            fullScreenMode = prefs[Keys.FULL_SCREEN_MODE] ?: false,
            rememberLastWatched = prefs[Keys.REMEMBER_LAST_WATCHED] ?: true,
            autoResumeLastWatched = prefs[Keys.AUTO_RESUME_LAST_WATCHED] ?: false,
            customExternalPlayerPackages = prefs[Keys.CUSTOM_EXTERNAL_PLAYER_PKGS] ?: emptySet(),
            showPlayerChannelCards = prefs[Keys.SHOW_PLAYER_CHANNEL_CARDS] ?: true,
            showCardEpgMarquee = prefs[Keys.SHOW_CARD_EPG_MARQUEE] ?: true,
            showCardLogos = prefs[Keys.SHOW_CARD_LOGOS] ?: true,
            playerCardSize = cardSize,
            playerCardSpacing = cardSpacing,
            cardMarqueeSpeed = marqueeSpeed
        )
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setPipEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PIP_ENABLED] = enabled }
    }

    suspend fun setCompactPipMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.COMPACT_PIP] = enabled }
    }

    suspend fun setTouchGesturesEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.TOUCH_GESTURES] = enabled }
    }

    suspend fun setSwipeChannelSwitchEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SWIPE_CHANNEL] = enabled }
    }

    suspend fun setAutoDetectExternalMedia(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_DETECT_EXTERNAL_MEDIA] = enabled }
    }

    suspend fun toggleMediaExtension(ext: String) {
        val clean = ext.lowercase().trimStart('.')
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[Keys.ALLOWED_EXTENSIONS] ?: IpTvSettings.DEFAULT_MEDIA_EXTENSIONS).toMutableSet()
            if (current.contains(clean)) {
                if (current.size > 1) current.remove(clean)
            } else {
                current.add(clean)
            }
            prefs[Keys.ALLOWED_EXTENSIONS] = current
        }
    }

    suspend fun setExternalPlayerPackage(pkg: String) {
        context.settingsDataStore.edit { it[Keys.EXTERNAL_PLAYER_PKG] = pkg }
    }

    suspend fun setDecoderMode(mode: DecoderMode) {
        context.settingsDataStore.edit { it[Keys.DECODER_MODE] = mode.name }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setAutoNextOnError(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_NEXT_ON_ERROR] = enabled }
    }

    suspend fun setControlsTimeoutSec(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.CONTROLS_TIMEOUT_SEC] = seconds.coerceIn(3, 10) }
    }

    suspend fun setBufferPreset(preset: BufferPreset) {
        context.settingsDataStore.edit { it[Keys.BUFFER_PRESET] = preset.name }
    }

    suspend fun setHttpHeaders(userAgent: String, referer: String) {
        context.settingsDataStore.edit {
            it[Keys.CUSTOM_USER_AGENT] = userAgent.ifBlank { IpTvSettings.DEFAULT_USER_AGENT }
            it[Keys.CUSTOM_REFERER] = referer.trim()
        }
    }

    suspend fun setShowHiddenFiles(show: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_HIDDEN_FILES] = show }
    }

    suspend fun addSafTreeUri(uriString: String) {
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[Keys.SAF_TREE_URIS] ?: emptySet()).toMutableSet()
            current.add(uriString)
            prefs[Keys.SAF_TREE_URIS] = current
        }
    }

    suspend fun removeSafTreeUri(uriString: String) {
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[Keys.SAF_TREE_URIS] ?: emptySet()).toMutableSet()
            current.remove(uriString)
            prefs[Keys.SAF_TREE_URIS] = current
        }
    }

    suspend fun setThemeColor(color: ThemeAccentColor) {
        context.settingsDataStore.edit { it[Keys.THEME_COLOR] = color.name }
    }

    suspend fun setRotationButtonPosition(position: RotationButtonPosition) {
        context.settingsDataStore.edit { it[Keys.ROTATION_BUTTON_POSITION] = position.name }
    }

    suspend fun setIconStyle(style: AppIconStyle) {
        context.settingsDataStore.edit { it[Keys.ICON_STYLE] = style.name }
    }

    suspend fun blockCategories(categories: Collection<String>) {
        val cleaned = categories.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[Keys.BLOCKED_CATEGORIES] ?: emptySet()).toMutableSet()
            current.addAll(cleaned)
            prefs[Keys.BLOCKED_CATEGORIES] = current
        }
    }

    suspend fun unblockCategory(category: String) {
        val target = category.trim()
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[Keys.BLOCKED_CATEGORIES] ?: emptySet())
                .filterNot { it.equals(target, ignoreCase = true) }
                .toSet()
            prefs[Keys.BLOCKED_CATEGORIES] = current
        }
    }

    suspend fun unblockAllCategories() {
        context.settingsDataStore.edit { it[Keys.BLOCKED_CATEGORIES] = emptySet() }
    }

    suspend fun setFullScreenMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.FULL_SCREEN_MODE] = enabled }
    }

    suspend fun setRememberLastWatched(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.REMEMBER_LAST_WATCHED] = enabled }
    }

    suspend fun setAutoResumeLastWatched(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_RESUME_LAST_WATCHED] = enabled }
    }

    suspend fun addCustomExternalPlayerPackage(pkg: String) {
        val cleaned = pkg.trim()
        if (cleaned.isEmpty()) return
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[Keys.CUSTOM_EXTERNAL_PLAYER_PKGS] ?: emptySet()).toMutableSet()
            current.add(cleaned)
            prefs[Keys.CUSTOM_EXTERNAL_PLAYER_PKGS] = current
        }
    }

    suspend fun removeCustomExternalPlayerPackage(pkg: String) {
        val target = pkg.trim()
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[Keys.CUSTOM_EXTERNAL_PLAYER_PKGS] ?: emptySet()).toMutableSet()
            current.remove(target)
            prefs[Keys.CUSTOM_EXTERNAL_PLAYER_PKGS] = current
        }
    }

    suspend fun setShowPlayerChannelCards(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_PLAYER_CHANNEL_CARDS] = enabled }
    }

    suspend fun setShowCardEpgMarquee(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_CARD_EPG_MARQUEE] = enabled }
    }

    suspend fun setShowCardLogos(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_CARD_LOGOS] = enabled }
    }

    suspend fun setPlayerCardSize(size: PlayerCardSize) {
        context.settingsDataStore.edit { it[Keys.PLAYER_CARD_SIZE] = size.name }
    }

    suspend fun setPlayerCardSpacing(spacing: PlayerCardSpacing) {
        context.settingsDataStore.edit { it[Keys.PLAYER_CARD_SPACING] = spacing.name }
    }

    suspend fun setCardMarqueeSpeed(speed: MarqueeSpeed) {
        context.settingsDataStore.edit { it[Keys.CARD_MARQUEE_SPEED] = speed.name }
    }
}
