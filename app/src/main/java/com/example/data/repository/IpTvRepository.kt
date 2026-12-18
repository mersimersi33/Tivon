package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.CategorySummary
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelEpgStatus
import com.example.data.local.EpgChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.IpTvDao
import com.example.data.local.IpTvDatabase
import com.example.data.local.PlaylistEntity
import com.example.data.local.SqlQueryResult
import com.example.data.local.SqlTableStats
import com.example.data.local.WatchHistoryEntity
import com.example.parser.M3uParser
import com.example.parser.XmltvEpgParser
import com.example.stalker.StalkerPortalClient
import com.example.stalker.StalkerPortalConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.TimeUnit

class IpTvRepository(
    private val context: Context,
    private val dao: IpTvDao,
    private val database: IpTvDatabase = IpTvDatabase.getInstance(context)
) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val playlistsFlow: Flow<List<PlaylistEntity>> = dao.observePlaylists()
    val selectedPlaylistFlow: Flow<PlaylistEntity?> = dao.observeSelectedPlaylist()

    fun observeCategories(playlistId: Long): Flow<List<CategorySummary>> =
        dao.observeCategories(playlistId)

    fun observeAllCategories(playlistId: Long): Flow<List<CategorySummary>> =
        dao.observeAllCategoriesIncludingHidden(playlistId)

    fun observeVisibleChannels(playlistId: Long): Flow<List<ChannelEntity>> =
        dao.observeVisibleChannels(playlistId)

    fun observeHiddenChannels(playlistId: Long): Flow<List<ChannelEntity>> =
        dao.observeHiddenChannels(playlistId)

    fun observeHiddenCount(playlistId: Long): Flow<Int> =
        dao.observeHiddenChannelCount(playlistId)

    fun observeChannelEpgMap(playlistId: Long): Flow<Map<Long, ChannelEpgStatus>> {
        val now = System.currentTimeMillis()
        val windowStart = now - 4L * 60L * 60L * 1000L
        return combine(
            dao.observeVisibleChannels(playlistId),
            dao.observeEpgChannels(playlistId),
            dao.observeActiveEpgPrograms(playlistId, windowStart)
        ) { channels, epgChannels, programs ->
            buildEpgStatusMap(channels, epgChannels, programs, System.currentTimeMillis())
        }
    }

    private fun buildEpgStatusMap(
        channels: List<ChannelEntity>,
        epgChannels: List<EpgChannelEntity>,
        programs: List<EpgProgramEntity>,
        nowMs: Long
    ): Map<Long, ChannelEpgStatus> {
        if (programs.isEmpty() || channels.isEmpty()) return emptyMap()

        val programsByEpgIdLower = programs.groupBy { it.epgChannelId.lowercase() }
        val normNameToEpgId = HashMap<String, String>(epgChannels.size)
        for (ec in epgChannels) {
            if (ec.normalizedName.isNotEmpty() && !normNameToEpgId.containsKey(ec.normalizedName)) {
                normNameToEpgId[ec.normalizedName] = ec.epgChannelId.lowercase()
            }
        }

        val result = HashMap<Long, ChannelEpgStatus>(channels.size)
        for (ch in channels) {
            val matchedEpgId = resolveMatchedEpgId(ch, programsByEpgIdLower, normNameToEpgId) ?: continue
            val list = programsByEpgIdLower[matchedEpgId] ?: continue
            val current = list.firstOrNull { it.startTimeMs <= nowMs && it.stopTimeMs > nowMs }
            val next = list.firstOrNull { it.startTimeMs > nowMs }
            if (current != null || next != null) {
                result[ch.id] = ChannelEpgStatus(currentProgram = current, nextProgram = next)
            }
        }
        return result
    }

    private fun resolveMatchedEpgId(
        channel: ChannelEntity,
        programsByEpgIdLower: Map<String, List<EpgProgramEntity>>,
        normNameToEpgId: Map<String, String>
    ): String? {
        val tvgIdLower = channel.tvgId.trim().lowercase()
        if (tvgIdLower.isNotEmpty() && programsByEpgIdLower.containsKey(tvgIdLower)) {
            return tvgIdLower
        }
        val tvgNameNorm = XmltvEpgParser.normalizeChannelKey(channel.tvgName)
        if (tvgNameNorm.isNotEmpty()) {
            normNameToEpgId[tvgNameNorm]?.let { return it }
        }
        val nameNorm = XmltvEpgParser.normalizeChannelKey(channel.name)
        if (nameNorm.isNotEmpty()) {
            normNameToEpgId[nameNorm]?.let { return it }
        }
        return null
    }

    suspend fun getScheduleForChannel(playlistId: Long, channel: ChannelEntity): List<EpgProgramEntity> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis() - 60L * 60L * 1000L
            if (channel.tvgId.isNotBlank()) {
                val direct = dao.getScheduleForChannel(playlistId, channel.tvgId.trim(), now)
                if (direct.isNotEmpty()) return@withContext direct
            }
            // Fallback via normalized name
            val normTarget = XmltvEpgParser.normalizeChannelKey(
                channel.tvgName.ifBlank { channel.name }
            )
            if (normTarget.isBlank()) return@withContext emptyList()
            val mappedId = dao.getEpgChannelIdByNormalizedName(playlistId, normTarget) ?: normTarget
            dao.getScheduleForChannel(playlistId, mappedId, now)
        }

    suspend fun importPlaylistFromUrl(
        name: String,
        url: String,
        customEpgUrl: String? = null,
        userAgent: String = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
        blockedCategories: Set<String> = emptySet()
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = url.trim()
            val request = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", userAgent)
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Liste indirilemedi (HTTP ${response.code})")
                }
                val bodyStream = response.body?.byteStream() ?: error("Boş yanıt alındı")

                val existing = dao.getPlaylistBySourceUri(cleanUrl)
                val playlistId = existing?.id ?: dao.insertPlaylist(
                    PlaylistEntity(
                        name = name.ifBlank { cleanUrl.substringAfterLast("/").ifBlank { "Ağ Listesi" } },
                        sourceType = "URL",
                        sourceUri = cleanUrl,
                        epgUrl = customEpgUrl?.takeIf { it.isNotBlank() },
                        isSelected = true
                    )
                )

                val parsed = M3uParser.parse(bodyStream, playlistId)
                if (parsed.channels.isEmpty()) {
                    if (existing == null) dao.deletePlaylist(playlistId)
                    error("Çalma listesinde geçerli kanal bulunamadı.")
                }

                val filteredChannels = applyBlockedCategories(parsed.channels, blockedCategories)
                dao.replacePlaylistChannels(playlistId, filteredChannels)
                dao.selectPlaylist(playlistId)

                val resolvedEpg = customEpgUrl?.takeIf { it.isNotBlank() }
                    ?: parsed.epgUrls.firstOrNull()
                    ?: existing?.epgUrl
                if (!resolvedEpg.isNullOrBlank()) {
                    dao.updatePlaylistEpgUrl(playlistId, resolvedEpg)
                }

                val saved = dao.getPlaylistById(playlistId)!!
                if (!resolvedEpg.isNullOrBlank()) {
                    runCatching { refreshEpgForPlaylist(playlistId, resolvedEpg, userAgent) }
                }
                saved
            }
        }
    }

    suspend fun importPlaylistFromLocalFile(
        name: String,
        uriOrPath: String,
        customEpgUrl: String? = null,
        blockedCategories: Set<String> = emptySet()
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = dao.getPlaylistBySourceUri(uriOrPath)
            val playlistId = existing?.id ?: dao.insertPlaylist(
                PlaylistEntity(
                    name = name.ifBlank { "Yerel Liste" },
                    sourceType = "LOCAL_FILE",
                    sourceUri = uriOrPath,
                    epgUrl = customEpgUrl?.takeIf { it.isNotBlank() },
                    isSelected = true
                )
            )

            val stream = openLocalInputStream(uriOrPath)
                ?: error("Dosya açılamadı: $uriOrPath")

            val parsed = stream.use { M3uParser.parse(it, playlistId) }
            if (parsed.channels.isEmpty()) {
                if (existing == null) dao.deletePlaylist(playlistId)
                error("M3U dosyasında geçerli kanal bulunamadı.")
            }

            val filteredChannels = applyBlockedCategories(parsed.channels, blockedCategories)
            dao.replacePlaylistChannels(playlistId, filteredChannels)
            dao.selectPlaylist(playlistId)

            val resolvedEpg = customEpgUrl?.takeIf { it.isNotBlank() }
                ?: parsed.epgUrls.firstOrNull()
                ?: existing?.epgUrl
            if (!resolvedEpg.isNullOrBlank()) {
                dao.updatePlaylistEpgUrl(playlistId, resolvedEpg)
                runCatching { refreshEpgForPlaylist(playlistId, resolvedEpg) }
            }

            dao.getPlaylistById(playlistId)!!
        }
    }

    suspend fun importStalkerPortal(
        name: String,
        portalUrl: String,
        macAddress: String,
        customEpgUrl: String? = null,
        blockedCategories: Set<String> = emptySet()
    ): Result<Pair<PlaylistEntity, String?>> = withContext(Dispatchers.IO) {
        runCatching {
            val config = StalkerPortalConfig(
                portalUrl = portalUrl.trim(),
                macAddress = StalkerPortalClient.normalizeMacAddress(macAddress)
            )
            val sourceUri = StalkerPortalClient.buildSourceUri(config)
            val existing = dao.getPlaylistBySourceUri(sourceUri)
            val resolvedName = name.ifBlank {
                "Stalker (${config.macAddress.takeLast(8)})"
            }
            val playlistId = existing?.id ?: dao.insertPlaylist(
                PlaylistEntity(
                    name = resolvedName,
                    sourceType = StalkerPortalClient.SOURCE_TYPE_STALKER,
                    sourceUri = sourceUri,
                    epgUrl = customEpgUrl?.takeIf { it.isNotBlank() },
                    isSelected = true
                )
            )

            val loaded = try {
                StalkerPortalClient.loadPortalChannels(config, playlistId)
            } catch (e: Exception) {
                if (existing == null) dao.deletePlaylist(playlistId)
                throw e
            }

            val filteredChannels = applyBlockedCategories(loaded.channels, blockedCategories)
            dao.replacePlaylistChannels(playlistId, filteredChannels)
            dao.selectPlaylist(playlistId)

            val resolvedEpg = customEpgUrl?.takeIf { it.isNotBlank() } ?: existing?.epgUrl
            if (!resolvedEpg.isNullOrBlank()) {
                dao.updatePlaylistEpgUrl(playlistId, resolvedEpg)
                runCatching { refreshEpgForPlaylist(playlistId, resolvedEpg) }
            }

            val saved = dao.getPlaylistById(playlistId)!!
            saved to loaded.info.expiryDate
        }
    }

    suspend fun refreshPlaylist(
        playlist: PlaylistEntity,
        userAgent: String,
        blockedCategories: Set<String> = emptySet()
    ): Result<PlaylistEntity> {
        return when (playlist.sourceType) {
            "URL" -> importPlaylistFromUrl(playlist.name, playlist.sourceUri, playlist.epgUrl, userAgent, blockedCategories)
            StalkerPortalClient.SOURCE_TYPE_STALKER -> {
                val cfg = StalkerPortalClient.parseSourceUri(playlist.sourceUri)
                    ?: return Result.failure(IllegalStateException("Geçersiz Stalker portal yapılandırması"))
                importStalkerPortal(playlist.name, cfg.portalUrl, cfg.macAddress, playlist.epgUrl, blockedCategories)
                    .map { it.first }
            }
            else -> importPlaylistFromLocalFile(playlist.name, playlist.sourceUri, playlist.epgUrl, blockedCategories)
        }
    }

    suspend fun resolvePlayableStreamUrl(rawUrl: String): String = withContext(Dispatchers.IO) {
        if (StalkerPortalClient.isStalkerStreamRef(rawUrl)) {
            StalkerPortalClient.resolvePlayableStreamUrl(rawUrl)
        } else {
            rawUrl
        }
    }

    private fun applyBlockedCategories(
        channels: List<ChannelEntity>,
        blockedCategories: Set<String>
    ): List<ChannelEntity> {
        if (blockedCategories.isEmpty()) return channels
        val blockedLower = blockedCategories.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        if (blockedLower.isEmpty()) return channels
        return channels.map { ch ->
            if (ch.groupTitle.trim().lowercase() in blockedLower) {
                ch.copy(isHidden = true)
            } else {
                ch
            }
        }
    }

    suspend fun refreshEpgForPlaylist(
        playlistId: Long,
        epgUrl: String,
        userAgent: String = "IpTv/1.0"
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = epgUrl.trim()
            if (cleanUrl.isEmpty()) error("Geçerli bir EPG adresi giriniz.")
            dao.updatePlaylistEpgUrl(playlistId, cleanUrl)

            val parsed = if (cleanUrl.startsWith("http://", true) || cleanUrl.startsWith("https://", true)) {
                val req = Request.Builder()
                    .url(cleanUrl)
                    .header("User-Agent", userAgent)
                    .build()
                httpClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("EPG indirilemedi (HTTP ${res.code})")
                    val body = res.body?.byteStream() ?: error("EPG içeriği boş")
                    XmltvEpgParser.parse(body, playlistId)
                }
            } else {
                val stream = openLocalInputStream(cleanUrl) ?: error("Yerel EPG dosyası açılamadı.")
                stream.use { XmltvEpgParser.parse(it, playlistId) }
            }

            dao.replacePlaylistEpg(playlistId, parsed.channels, parsed.programs)
            parsed.programs.size
        }
    }

    private fun openLocalInputStream(uriOrPath: String) =
        if (uriOrPath.startsWith("content://") || uriOrPath.startsWith("file://")) {
            context.contentResolver.openInputStream(Uri.parse(uriOrPath))
        } else {
            val f = File(uriOrPath)
            if (f.exists() && f.canRead()) FileInputStream(f) else null
        }

    suspend fun selectPlaylist(playlistId: Long) = dao.selectPlaylist(playlistId)

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
        ensureSelectedPlaylist()
    }

    suspend fun deletePlaylists(playlistIds: List<Long>) {
        if (playlistIds.isEmpty()) return
        dao.deletePlaylists(playlistIds)
        ensureSelectedPlaylist()
    }

    private suspend fun ensureSelectedPlaylist() {
        val next = dao.getFirstPlaylist()
        if (next != null && !next.isSelected) {
            dao.selectPlaylist(next.id)
        }
    }

    suspend fun hideChannel(channelId: Long) = dao.setChannelHidden(channelId, true)

    suspend fun hideChannels(channelIds: List<Long>) {
        if (channelIds.isEmpty()) return
        channelIds.chunked(500).forEach { dao.setChannelsHidden(it, true) }
    }

    suspend fun unhideChannel(channelId: Long) = dao.setChannelHidden(channelId, false)

    suspend fun unhideAllChannels(playlistId: Long) = dao.unhideAllChannels(playlistId)

    suspend fun hideCategory(playlistId: Long, groupTitle: String) =
        dao.setCategoryHidden(playlistId, groupTitle, true)

    suspend fun hideCategories(playlistId: Long, groupTitles: List<String>) {
        if (groupTitles.isEmpty()) return
        groupTitles.chunked(200).forEach { dao.setCategoriesHidden(playlistId, it, true) }
    }

    suspend fun unhideCategory(playlistId: Long, groupTitle: String) =
        dao.setCategoryHidden(playlistId, groupTitle, false)

    suspend fun toggleFavorite(channelId: Long, favorite: Boolean) =
        dao.setChannelFavorite(channelId, favorite)

    suspend fun deleteChannelPermanently(channelId: Long) =
        dao.deleteChannelPermanently(channelId)

    suspend fun deleteChannelsPermanently(channelIds: List<Long>) {
        if (channelIds.isEmpty()) return
        channelIds.chunked(500).forEach { dao.deleteChannelsPermanently(it) }
    }

    suspend fun deleteCategoryPermanently(playlistId: Long, groupTitle: String) =
        dao.deleteCategoryPermanently(playlistId, groupTitle)

    suspend fun deleteCategoriesPermanently(playlistId: Long, groupTitles: List<String>) {
        if (groupTitles.isEmpty()) return
        groupTitles.chunked(200).forEach { dao.deleteCategoriesPermanently(playlistId, it) }
    }

    suspend fun deleteAllHiddenChannels(playlistId: Long) =
        dao.deleteAllHiddenChannels(playlistId)

    suspend fun getVisibleChannelsOnce(playlistId: Long): List<ChannelEntity> =
        dao.getVisibleChannelsOnce(playlistId)

    suspend fun getChannelById(channelId: Long): ChannelEntity? =
        dao.getChannelById(channelId)

    // Watch History (SQLite)
    val latestWatchHistoryFlow: Flow<WatchHistoryEntity?> = dao.observeLatestWatchHistory()
    val recentWatchHistoryFlow: Flow<List<WatchHistoryEntity>> = dao.observeRecentWatchHistory(30)

    suspend fun getLatestWatchHistory(): WatchHistoryEntity? = withContext(Dispatchers.IO) {
        dao.getLatestWatchHistory()
    }

    suspend fun recordWatchHistory(entry: WatchHistoryEntity) = withContext(Dispatchers.IO) {
        dao.recordWatchHistory(entry.copy(watchedAtMs = System.currentTimeMillis()))
    }

    suspend fun deleteWatchHistoryItem(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteWatchHistoryById(id)
    }

    suspend fun clearWatchHistory() = withContext(Dispatchers.IO) {
        dao.clearWatchHistory()
    }

    // SQLite Maintenance & Read-Only SQL Console
    suspend fun getSqlTableStats(): SqlTableStats = withContext(Dispatchers.IO) {
        val dbFile = database.getDatabaseFile(context)
        SqlTableStats(
            playlistCount = dao.getPlaylistCount(),
            channelCount = dao.getTotalChannelCount(),
            hiddenCount = dao.getTotalHiddenChannelCount(),
            favoriteCount = dao.getTotalFavoriteChannelCount(),
            epgProgramCount = dao.getTotalEpgProgramCount(),
            watchHistoryCount = dao.getWatchHistoryCount(),
            databaseSizeBytes = if (dbFile.exists()) dbFile.length() else 0L,
            databasePath = dbFile.absolutePath
        )
    }

    suspend fun runReadOnlySqlQuery(query: String): SqlQueryResult = withContext(Dispatchers.IO) {
        database.runReadOnlySqlQuery(query)
    }

    suspend fun optimizeDatabase(): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            database.vacuumDatabase()
            val dbFile = database.getDatabaseFile(context)
            if (dbFile.exists()) dbFile.length() else 0L
        }
    }

    suspend fun exportDatabaseBackup(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            database.exportBackupFile(context)
        }
    }

    suspend fun clearAllEpgData() = withContext(Dispatchers.IO) {
        dao.deleteAllEpgPrograms()
        dao.deleteAllEpgChannels()
    }
}
