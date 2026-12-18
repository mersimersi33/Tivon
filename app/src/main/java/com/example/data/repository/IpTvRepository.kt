package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.CategorySummary
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelEpgStatus
import com.example.data.local.EpgChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.IpTvDao
import com.example.data.local.PlaylistEntity
import com.example.parser.M3uParser
import com.example.parser.XmltvEpgParser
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
    private val dao: IpTvDao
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
        userAgent: String = "IpTv/1.0"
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

                dao.replacePlaylistChannels(playlistId, parsed.channels)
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
        customEpgUrl: String? = null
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

            dao.replacePlaylistChannels(playlistId, parsed.channels)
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

    suspend fun refreshPlaylist(playlist: PlaylistEntity, userAgent: String = "IpTv/1.0"): Result<PlaylistEntity> {
        return if (playlist.sourceType == "URL") {
            importPlaylistFromUrl(playlist.name, playlist.sourceUri, playlist.epgUrl, userAgent)
        } else {
            importPlaylistFromLocalFile(playlist.name, playlist.sourceUri, playlist.epgUrl)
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

    suspend fun deletePlaylist(playlistId: Long) = dao.deletePlaylist(playlistId)

    suspend fun hideChannel(channelId: Long) = dao.setChannelHidden(channelId, true)

    suspend fun unhideChannel(channelId: Long) = dao.setChannelHidden(channelId, false)

    suspend fun unhideAllChannels(playlistId: Long) = dao.unhideAllChannels(playlistId)

    suspend fun hideCategory(playlistId: Long, groupTitle: String) =
        dao.setCategoryHidden(playlistId, groupTitle, true)

    suspend fun toggleFavorite(channelId: Long, favorite: Boolean) =
        dao.setChannelFavorite(channelId, favorite)

    suspend fun deleteChannelPermanently(channelId: Long) =
        dao.deleteChannelPermanently(channelId)

    suspend fun deleteCategoryPermanently(playlistId: Long, groupTitle: String) =
        dao.deleteCategoryPermanently(playlistId, groupTitle)

    suspend fun getVisibleChannelsOnce(playlistId: Long): List<ChannelEntity> =
        dao.getVisibleChannelsOnce(playlistId)

    suspend fun getChannelById(channelId: Long): ChannelEntity? =
        dao.getChannelById(channelId)
}
