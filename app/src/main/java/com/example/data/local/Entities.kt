package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceType: String, // "URL" or "LOCAL_FILE"
    val sourceUri: String,
    val epgUrl: String? = null,
    val channelCount: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val epgLastUpdated: Long = 0L,
    val isSelected: Boolean = false
)

@Entity(
    tableName = "channels",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("playlistId"),
        Index("groupTitle"),
        Index("tvgId")
    ]
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val name: String,
    val streamUrl: String,
    val groupTitle: String,
    val tvgId: String = "",
    val tvgName: String = "",
    val tvgLogo: String = "",
    val userAgent: String? = null,
    val referer: String? = null,
    val isHidden: Boolean = false,
    val isFavorite: Boolean = false,
    val orderIndex: Int = 0
)

@Entity(
    tableName = "epg_channels",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("epgChannelId")]
)
data class EpgChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val epgChannelId: String,
    val displayName: String,
    val normalizedName: String,
    val iconUrl: String? = null
)

@Entity(
    tableName = "epg_programs",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("playlistId"),
        Index("epgChannelId"),
        Index("startTimeMs"),
        Index("stopTimeMs")
    ]
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val epgChannelId: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val startTimeMs: Long,
    val stopTimeMs: Long
)

data class CategorySummary(
    val groupTitle: String,
    val channelCount: Int
)

data class ChannelEpgStatus(
    val currentProgram: EpgProgramEntity? = null,
    val nextProgram: EpgProgramEntity? = null
) {
    fun progressFraction(nowMs: Long = System.currentTimeMillis()): Float {
        val current = currentProgram ?: return 0f
        val duration = (current.stopTimeMs - current.startTimeMs).coerceAtLeast(1L)
        return ((nowMs - current.startTimeMs).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }
}
