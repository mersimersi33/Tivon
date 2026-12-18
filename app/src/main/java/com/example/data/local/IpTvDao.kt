package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface IpTvDao {

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY isSelected DESC, lastUpdated DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE isSelected = 1 LIMIT 1")
    fun observeSelectedPlaylist(): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getPlaylistById(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE sourceUri = :sourceUri LIMIT 1")
    suspend fun getPlaylistBySourceUri(sourceUri: String): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET isSelected = CASE WHEN id = :playlistId THEN 1 ELSE 0 END")
    suspend fun selectPlaylist(playlistId: Long)

    @Query("UPDATE playlists SET epgUrl = :epgUrl WHERE id = :playlistId")
    suspend fun updatePlaylistEpgUrl(playlistId: Long, epgUrl: String?)

    @Query("UPDATE playlists SET epgLastUpdated = :timestamp WHERE id = :playlistId")
    suspend fun updatePlaylistEpgTimestamp(playlistId: Long, timestamp: Long)

    @Query("UPDATE playlists SET channelCount = :count, lastUpdated = :timestamp WHERE id = :playlistId")
    suspend fun updatePlaylistMeta(playlistId: Long, count: Int, timestamp: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlists WHERE id IN (:playlistIds)")
    suspend fun deletePlaylists(playlistIds: List<Long>)

    @Query("SELECT * FROM playlists ORDER BY lastUpdated DESC LIMIT 1")
    suspend fun getFirstPlaylist(): PlaylistEntity?

    // Channels
    @Query("SELECT * FROM channels WHERE playlistId = :playlistId AND isHidden = 0 ORDER BY orderIndex ASC")
    fun observeVisibleChannels(playlistId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId AND isHidden = 1 ORDER BY groupTitle ASC, name ASC")
    fun observeHiddenChannels(playlistId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT COUNT(*) FROM channels WHERE playlistId = :playlistId AND isHidden = 1")
    fun observeHiddenChannelCount(playlistId: Long): Flow<Int>

    @Query(
        """
        SELECT groupTitle, COUNT(*) as channelCount
        FROM channels
        WHERE playlistId = :playlistId AND isHidden = 0
        GROUP BY groupTitle
        ORDER BY CASE WHEN groupTitle = 'Genel / Kategorisiz' THEN 1 ELSE 0 END, groupTitle ASC
        """
    )
    fun observeCategories(playlistId: Long): Flow<List<CategorySummary>>

    @Query("SELECT * FROM channels WHERE id = :channelId LIMIT 1")
    suspend fun getChannelById(channelId: Long): ChannelEntity?

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId AND isHidden = 0 ORDER BY orderIndex ASC")
    suspend fun getVisibleChannelsOnce(playlistId: Long): List<ChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteChannelsByPlaylist(playlistId: Long)

    @Query("UPDATE channels SET isHidden = :hidden WHERE id = :channelId")
    suspend fun setChannelHidden(channelId: Long, hidden: Boolean)

    @Query("UPDATE channels SET isHidden = :hidden WHERE id IN (:channelIds)")
    suspend fun setChannelsHidden(channelIds: List<Long>, hidden: Boolean)

    @Query("UPDATE channels SET isHidden = :hidden WHERE playlistId = :playlistId AND groupTitle = :groupTitle")
    suspend fun setCategoryHidden(playlistId: Long, groupTitle: String, hidden: Boolean)

    @Query("UPDATE channels SET isHidden = :hidden WHERE playlistId = :playlistId AND groupTitle IN (:groupTitles)")
    suspend fun setCategoriesHidden(playlistId: Long, groupTitles: List<String>, hidden: Boolean)

    @Query("UPDATE channels SET isHidden = 0 WHERE playlistId = :playlistId")
    suspend fun unhideAllChannels(playlistId: Long)

    @Query("UPDATE channels SET isFavorite = :favorite WHERE id = :channelId")
    suspend fun setChannelFavorite(channelId: Long, favorite: Boolean)

    @Query("DELETE FROM channels WHERE id = :channelId")
    suspend fun deleteChannelPermanently(channelId: Long)

    @Query("DELETE FROM channels WHERE id IN (:channelIds)")
    suspend fun deleteChannelsPermanently(channelIds: List<Long>)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId AND groupTitle = :groupTitle")
    suspend fun deleteCategoryPermanently(playlistId: Long, groupTitle: String)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId AND groupTitle IN (:groupTitles)")
    suspend fun deleteCategoriesPermanently(playlistId: Long, groupTitles: List<String>)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId AND isHidden = 1")
    suspend fun deleteAllHiddenChannels(playlistId: Long)

    @Query(
        """
        SELECT groupTitle, COUNT(*) as channelCount
        FROM channels
        WHERE playlistId = :playlistId
        GROUP BY groupTitle
        ORDER BY CASE WHEN groupTitle = 'Genel / Kategorisiz' THEN 1 ELSE 0 END, groupTitle ASC
        """
    )
    fun observeAllCategoriesIncludingHidden(playlistId: Long): Flow<List<CategorySummary>>

    // EPG
    @Query("SELECT * FROM epg_channels WHERE playlistId = :playlistId")
    fun observeEpgChannels(playlistId: Long): Flow<List<EpgChannelEntity>>

    @Query("SELECT epgChannelId FROM epg_channels WHERE playlistId = :playlistId AND normalizedName = :normalizedName LIMIT 1")
    suspend fun getEpgChannelIdByNormalizedName(playlistId: Long, normalizedName: String): String?

    @Query("SELECT * FROM epg_programs WHERE playlistId = :playlistId AND stopTimeMs >= :minTimeMs ORDER BY startTimeMs ASC")
    fun observeActiveEpgPrograms(playlistId: Long, minTimeMs: Long): Flow<List<EpgProgramEntity>>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE playlistId = :playlistId AND LOWER(epgChannelId) = LOWER(:epgChannelId) AND stopTimeMs >= :fromTimeMs
        ORDER BY startTimeMs ASC
        LIMIT 80
        """
    )
    suspend fun getScheduleForChannel(playlistId: Long, epgChannelId: String, fromTimeMs: Long): List<EpgProgramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpgChannels(channels: List<EpgChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpgPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_channels WHERE playlistId = :playlistId")
    suspend fun deleteEpgChannels(playlistId: Long)

    @Query("DELETE FROM epg_programs WHERE playlistId = :playlistId")
    suspend fun deleteEpgPrograms(playlistId: Long)

    @Transaction
    suspend fun replacePlaylistChannels(playlistId: Long, channels: List<ChannelEntity>) {
        deleteChannelsByPlaylist(playlistId)
        channels.chunked(500).forEach { batch ->
            insertChannels(batch)
        }
        updatePlaylistMeta(playlistId, channels.size, System.currentTimeMillis())
    }

    @Transaction
    suspend fun replacePlaylistEpg(
        playlistId: Long,
        epgChannels: List<EpgChannelEntity>,
        epgPrograms: List<EpgProgramEntity>
    ) {
        deleteEpgChannels(playlistId)
        deleteEpgPrograms(playlistId)
        epgChannels.chunked(500).forEach { insertEpgChannels(it) }
        epgPrograms.chunked(500).forEach { insertEpgPrograms(it) }
        updatePlaylistEpgTimestamp(playlistId, System.currentTimeMillis())
    }

    // Watch History (SQLite table)
    @Query("SELECT * FROM watch_history ORDER BY watchedAtMs DESC LIMIT 1")
    fun observeLatestWatchHistory(): Flow<WatchHistoryEntity?>

    @Query("SELECT * FROM watch_history ORDER BY watchedAtMs DESC LIMIT 1")
    suspend fun getLatestWatchHistory(): WatchHistoryEntity?

    @Query("SELECT * FROM watch_history ORDER BY watchedAtMs DESC LIMIT :limit")
    fun observeRecentWatchHistory(limit: Int = 30): Flow<List<WatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchHistory(entry: WatchHistoryEntity): Long

    @Query("DELETE FROM watch_history WHERE streamUrl = :streamUrl")
    suspend fun deleteWatchHistoryByUrl(streamUrl: String)

    @Query("DELETE FROM watch_history WHERE id = :id")
    suspend fun deleteWatchHistoryById(id: Long)

    @Query("DELETE FROM watch_history")
    suspend fun clearWatchHistory()

    @Transaction
    suspend fun recordWatchHistory(entry: WatchHistoryEntity) {
        deleteWatchHistoryByUrl(entry.streamUrl)
        insertWatchHistory(entry)
    }

    // SQL Aggregate Statistics
    @Query("SELECT COUNT(*) FROM playlists")
    suspend fun getPlaylistCount(): Int

    @Query("SELECT COUNT(*) FROM channels")
    suspend fun getTotalChannelCount(): Int

    @Query("SELECT COUNT(*) FROM channels WHERE isHidden = 1")
    suspend fun getTotalHiddenChannelCount(): Int

    @Query("SELECT COUNT(*) FROM channels WHERE isFavorite = 1")
    suspend fun getTotalFavoriteChannelCount(): Int

    @Query("SELECT COUNT(*) FROM epg_programs")
    suspend fun getTotalEpgProgramCount(): Int

    @Query("SELECT COUNT(*) FROM watch_history")
    suspend fun getWatchHistoryCount(): Int

    @Query("DELETE FROM epg_programs")
    suspend fun deleteAllEpgPrograms()

    @Query("DELETE FROM epg_channels")
    suspend fun deleteAllEpgChannels()
}
