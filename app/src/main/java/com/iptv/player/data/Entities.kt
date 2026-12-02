package com.iptv.player.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val source: String,          // http(s) url, or content:// uri when isFile
    val isFile: Boolean = false,
    val count: Int = 0,
    val updatedAt: Long = 0,
)

/** kind: 0 = live, 1 = movie, 2 = series */
@Entity(
    tableName = "channels",
    foreignKeys = [ForeignKey(
        entity = Playlist::class,
        parentColumns = ["id"],
        childColumns = ["playlistId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [
        Index("playlistId", "kind", "sortOrder"),
        Index("playlistId", "groupTitle", "sortOrder"),
        Index("playlistId", "baseName"),
    ],
)
data class Channel(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val name: String,
    val url: String,
    val logo: String?,
    val groupTitle: String,
    val kind: Int,
    val num: Int = 0,
    val baseName: String = "",
    val sortOrder: Int = 0,
)

data class CategoryItem(val title: String, val cnt: Int, val sampleLogo: String?)
data class KindCount(val kind: Int, val cnt: Int)

/** Grouped channel entry displayed on the Channel Names page. */
data class ChannelGroupItem(
    val baseName: String,
    val sampleLogo: String?,
    val groupTitle: String,
    val serverCount: Int,
    val minNum: Int,
    val sampleId: Long,
    val sampleUrl: String,
    val sortOrder: Int = 0,
)

@Entity(tableName = "favorites")
data class Favorite(
    @PrimaryKey val url: String,
    val name: String,
    val logo: String?,
    val groupTitle: String,
    val addedAt: Long,
)
