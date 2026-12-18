package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.IpTvApplication
import com.example.data.local.CategorySummary
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelEpgStatus
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlaylistEntity
import com.example.data.preferences.BufferPreset
import com.example.data.preferences.DecoderMode
import com.example.data.preferences.IpTvSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ChannelTabMode {
    FOLDERS,
    ALL_CHANNELS,
    FAVORITES
}

data class IpTvBrowserUiState(
    val playlists: List<PlaylistEntity> = emptyList(),
    val selectedPlaylist: PlaylistEntity? = null,
    val categories: List<CategorySummary> = emptyList(),
    val visibleChannels: List<ChannelEntity> = emptyList(),
    val hiddenChannels: List<ChannelEntity> = emptyList(),
    val hiddenCount: Int = 0,
    val epgMap: Map<Long, ChannelEpgStatus> = emptyMap(),
    val tabMode: ChannelTabMode = ChannelTabMode.FOLDERS,
    val openedCategory: String? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val isRefreshingEpg: Boolean = false,
    val feedbackMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class IpTvViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as IpTvApplication
    private val repo = app.repository
    val settingsDataStore = app.settingsDataStore

    val settings: StateFlow<IpTvSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), IpTvSettings())

    private val _tabMode = MutableStateFlow(ChannelTabMode.FOLDERS)
    private val _openedCategory = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _isLoading = MutableStateFlow(false)
    private val _isRefreshingEpg = MutableStateFlow(false)
    private val _feedbackMessage = MutableStateFlow<String?>(null)

    private val _epgSheetChannel = MutableStateFlow<ChannelEntity?>(null)
    val epgSheetChannel: StateFlow<ChannelEntity?> = _epgSheetChannel.asStateFlow()

    private val _epgSheetPrograms = MutableStateFlow<List<EpgProgramEntity>>(emptyList())
    val epgSheetPrograms: StateFlow<List<EpgProgramEntity>> = _epgSheetPrograms.asStateFlow()

    private val selectedPlaylistIdFlow = repo.selectedPlaylistFlow

    private val categoriesFlow = selectedPlaylistIdFlow.flatMapLatest { pl ->
        if (pl == null) flowOf(emptyList()) else repo.observeCategories(pl.id)
    }

    private val visibleChannelsFlow = selectedPlaylistIdFlow.flatMapLatest { pl ->
        if (pl == null) flowOf(emptyList()) else repo.observeVisibleChannels(pl.id)
    }

    private val hiddenChannelsFlow = selectedPlaylistIdFlow.flatMapLatest { pl ->
        if (pl == null) flowOf(emptyList()) else repo.observeHiddenChannels(pl.id)
    }

    private val hiddenCountFlow = selectedPlaylistIdFlow.flatMapLatest { pl ->
        if (pl == null) flowOf(0) else repo.observeHiddenCount(pl.id)
    }

    private val epgMapFlow = selectedPlaylistIdFlow.flatMapLatest { pl ->
        if (pl == null) flowOf(emptyMap()) else repo.observeChannelEpgMap(pl.id)
    }

    val uiState: StateFlow<IpTvBrowserUiState> = combine(
        repo.playlistsFlow,
        selectedPlaylistIdFlow,
        categoriesFlow,
        visibleChannelsFlow,
        hiddenChannelsFlow,
        hiddenCountFlow,
        epgMapFlow,
        _tabMode,
        _openedCategory,
        _searchQuery,
        _isLoading,
        _isRefreshingEpg,
        _feedbackMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        IpTvBrowserUiState(
            playlists = values[0] as List<PlaylistEntity>,
            selectedPlaylist = values[1] as PlaylistEntity?,
            categories = values[2] as List<CategorySummary>,
            visibleChannels = values[3] as List<ChannelEntity>,
            hiddenChannels = values[4] as List<ChannelEntity>,
            hiddenCount = values[5] as Int,
            epgMap = values[6] as Map<Long, ChannelEpgStatus>,
            tabMode = values[7] as ChannelTabMode,
            openedCategory = values[8] as String?,
            searchQuery = values[9] as String,
            isLoading = values[10] as Boolean,
            isRefreshingEpg = values[11] as Boolean,
            feedbackMessage = values[12] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), IpTvBrowserUiState())

    fun setTabMode(mode: ChannelTabMode) {
        _tabMode.value = mode
        if (mode != ChannelTabMode.FOLDERS) {
            _openedCategory.value = null
        }
    }

    fun openCategory(groupTitle: String?) {
        _openedCategory.value = groupTitle
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun importPlaylistFromUrl(name: String, url: String, epgUrl: String? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repo.importPlaylistFromUrl(
                name = name,
                url = url,
                customEpgUrl = epgUrl,
                userAgent = settings.value.customUserAgent
            )
            _isLoading.value = false
            result.onSuccess { pl ->
                _openedCategory.value = null
                _feedbackMessage.value = "'${pl.name}' yüklendi (${pl.channelCount} kanal)."
            }.onFailure { err ->
                _feedbackMessage.value = "Hata: ${err.localizedMessage ?: "Liste yüklenemedi"}"
            }
        }
    }

    fun importPlaylistFromLocalUri(name: String, uriOrPath: String, epgUrl: String? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repo.importPlaylistFromLocalFile(
                name = name,
                uriOrPath = uriOrPath,
                customEpgUrl = epgUrl
            )
            _isLoading.value = false
            result.onSuccess { pl ->
                _openedCategory.value = null
                _feedbackMessage.value = "'${pl.name}' içe aktarıldı (${pl.channelCount} kanal)."
            }.onFailure { err ->
                _feedbackMessage.value = "Hata: ${err.localizedMessage ?: "Dosya okunamadı"}"
            }
        }
    }

    fun importPickedM3uUri(uri: Uri, displayName: String) {
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        importPlaylistFromLocalUri(displayName.substringBeforeLast('.'), uri.toString())
    }

    fun selectPlaylist(playlistId: Long) {
        viewModelScope.launch {
            _openedCategory.value = null
            repo.selectPlaylist(playlistId)
        }
    }

    fun refreshSelectedPlaylist() {
        val pl = uiState.value.selectedPlaylist ?: return
        viewModelScope.launch {
            _isLoading.value = true
            val res = repo.refreshPlaylist(pl, settings.value.customUserAgent)
            _isLoading.value = false
            res.onSuccess { updated ->
                _feedbackMessage.value = "Liste güncellendi (${updated.channelCount} kanal)."
            }.onFailure { err ->
                _feedbackMessage.value = "Güncelleme hatası: ${err.localizedMessage}"
            }
        }
    }

    fun refreshEpg(customUrl: String? = null) {
        val pl = uiState.value.selectedPlaylist ?: return
        val targetUrl = customUrl?.takeIf { it.isNotBlank() } ?: pl.epgUrl
        if (targetUrl.isNullOrBlank()) {
            _feedbackMessage.value = "Bu liste için EPG (XMLTV) adresi tanımlı değil."
            return
        }
        viewModelScope.launch {
            _isRefreshingEpg.value = true
            val res = repo.refreshEpgForPlaylist(pl.id, targetUrl, settings.value.customUserAgent)
            _isRefreshingEpg.value = false
            res.onSuccess { count ->
                _feedbackMessage.value = "EPG güncellendi ($count program yüklendi)."
            }.onFailure { err ->
                _feedbackMessage.value = "EPG hatası: ${err.localizedMessage}"
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repo.deletePlaylist(playlistId)
            _openedCategory.value = null
            _feedbackMessage.value = "Çalma listesi silindi."
        }
    }

    fun hideChannel(channel: ChannelEntity) {
        viewModelScope.launch {
            repo.hideChannel(channel.id)
            _feedbackMessage.value = "'${channel.name}' gizlendi. Ayarlardan geri getirebilirsiniz."
        }
    }

    fun unhideChannel(channel: ChannelEntity) {
        viewModelScope.launch {
            repo.unhideChannel(channel.id)
        }
    }

    fun unhideAllChannels() {
        val pl = uiState.value.selectedPlaylist ?: return
        viewModelScope.launch {
            repo.unhideAllChannels(pl.id)
            _feedbackMessage.value = "Tüm gizlenen kanallar geri getirildi."
        }
    }

    fun hideCategory(groupTitle: String) {
        val pl = uiState.value.selectedPlaylist ?: return
        viewModelScope.launch {
            repo.hideCategory(pl.id, groupTitle)
            if (_openedCategory.value == groupTitle) _openedCategory.value = null
            _feedbackMessage.value = "'$groupTitle' kategorisi gizlendi."
        }
    }

    fun deleteChannelPermanently(channel: ChannelEntity) {
        viewModelScope.launch {
            repo.deleteChannelPermanently(channel.id)
            _feedbackMessage.value = "'${channel.name}' kalıcı olarak silindi."
        }
    }

    fun deleteCategoryPermanently(groupTitle: String) {
        val pl = uiState.value.selectedPlaylist ?: return
        viewModelScope.launch {
            repo.deleteCategoryPermanently(pl.id, groupTitle)
            if (_openedCategory.value == groupTitle) _openedCategory.value = null
            _feedbackMessage.value = "'$groupTitle' kategorisi kalıcı olarak silindi."
        }
    }

    fun toggleFavorite(channel: ChannelEntity) {
        viewModelScope.launch {
            repo.toggleFavorite(channel.id, !channel.isFavorite)
        }
    }

    fun openEpgSheet(channel: ChannelEntity) {
        val plId = channel.playlistId
        _epgSheetChannel.value = channel
        viewModelScope.launch {
            _epgSheetPrograms.value = repo.getScheduleForChannel(plId, channel)
        }
    }

    fun closeEpgSheet() {
        _epgSheetChannel.value = null
        _epgSheetPrograms.value = emptyList()
    }

    // Settings updates
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setKeepScreenOn(enabled) }
    fun setPipEnabled(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setPipEnabled(enabled) }
    fun setCompactPipMode(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setCompactPipMode(enabled) }
    fun setTouchGesturesEnabled(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setTouchGesturesEnabled(enabled) }
    fun setSwipeChannelSwitchEnabled(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setSwipeChannelSwitchEnabled(enabled) }
    fun setAutoDetectExternalMedia(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setAutoDetectExternalMedia(enabled) }
    fun toggleMediaExtension(ext: String) = viewModelScope.launch { settingsDataStore.toggleMediaExtension(ext) }
    fun setExternalPlayerPackage(pkg: String) = viewModelScope.launch { settingsDataStore.setExternalPlayerPackage(pkg) }
    fun setDecoderMode(mode: DecoderMode) = viewModelScope.launch { settingsDataStore.setDecoderMode(mode) }
    fun cycleDecoderMode() = viewModelScope.launch { settingsDataStore.setDecoderMode(settings.value.decoderMode.next()) }
    fun setAutoReconnect(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setAutoReconnect(enabled) }
    fun setAutoNextOnError(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setAutoNextOnError(enabled) }
    fun setControlsTimeoutSec(seconds: Int) = viewModelScope.launch { settingsDataStore.setControlsTimeoutSec(seconds) }
    fun setBufferPreset(preset: BufferPreset) = viewModelScope.launch { settingsDataStore.setBufferPreset(preset) }
    fun setHttpHeaders(ua: String, ref: String) = viewModelScope.launch { settingsDataStore.setHttpHeaders(ua, ref) }
    fun addSafTreeUri(uri: String) = viewModelScope.launch { settingsDataStore.addSafTreeUri(uri) }
    fun setThemeColor(color: com.example.data.preferences.ThemeAccentColor) = viewModelScope.launch { settingsDataStore.setThemeColor(color) }
    fun setRotationButtonPosition(pos: com.example.data.preferences.RotationButtonPosition) = viewModelScope.launch { settingsDataStore.setRotationButtonPosition(pos) }
    fun setIconStyle(style: com.example.data.preferences.AppIconStyle) = viewModelScope.launch { settingsDataStore.setIconStyle(style) }
}
