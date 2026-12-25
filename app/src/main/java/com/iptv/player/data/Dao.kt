package com.iptv.player.data

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // ---- playlists ----
    @Query("SELECT * FROM playlists ORDER BY id")
    fun playlists(): Flow<List<Playlist>>

    @Query("SELECT * FROM playlists ORDER BY id")
    suspend fun playlistsOnce(): List<Playlist>

    @Insert
    suspend fun insertPlaylist(p: Playlist): Long

    @Update
    suspend fun updatePlaylist(p: Playlist)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    // ---- channels ----
    @Insert
    suspend fun insertChannels(list: List<Channel>)

    @Query("DELETE FROM channels WHERE playlistId = :pid")
    suspend fun clearChannels(pid: Long)

    @Query(
        """SELECT * FROM channels
           WHERE playlistId = :pid
             AND (:kind < 0 OR kind = :kind)
             AND (:grp = '' OR groupTitle = :grp)
             AND (:q = '' OR name LIKE '%' || :q || '%')
           ORDER BY sortOrder ASC, id ASC"""
    )
    fun channels(pid: Long, kind: Int, grp: String, q: String): PagingSource<Int, Channel>

    /** Distinct channel names sorted by custom sortOrder (if set) then alphabetically, with server counts. */
    @Query(
        """SELECT baseName,
                  MAX(logo) AS sampleLogo,
                  MIN(groupTitle) AS groupTitle,
                  COUNT(*) AS serverCount,
                  MIN(num) AS minNum,
                  MIN(id) AS sampleId,
                  MIN(url) AS sampleUrl,
                  MIN(sortOrder) AS sortOrder
           FROM channels
           WHERE playlistId = :pid
             AND (:kind < 0 OR kind = :kind)
             AND (:grp = '' OR groupTitle = :grp)
             AND (:q = '' OR baseName LIKE '%' || :q || '%' OR name LIKE '%' || :q || '%')
           GROUP BY baseName COLLATE NOCASE
           ORDER BY MIN(sortOrder) ASC, baseName COLLATE NOCASE ASC"""
    )
    fun channelGroups(pid: Long, kind: Int, grp: String, q: String): PagingSource<Int, ChannelGroupItem>

    /** Reactive list of grouped channels supporting direct long-press drag reordering and search. */
    @Query(
        """SELECT baseName,
                  MAX(logo) AS sampleLogo,
                  MIN(groupTitle) AS groupTitle,
                  COUNT(*) AS serverCount,
                  MIN(num) AS minNum,
                  MIN(id) AS sampleId,
                  MIN(url) AS sampleUrl,
                  MIN(sortOrder) AS sortOrder
           FROM channels
           WHERE playlistId = :pid
             AND (:kind < 0 OR kind = :kind)
             AND (:grp = '' OR groupTitle = :grp)
             AND (:q = '' OR baseName LIKE '%' || :q || '%' OR name LIKE '%' || :q || '%')
           GROUP BY baseName COLLATE NOCASE
           ORDER BY MIN(sortOrder) ASC, baseName COLLATE NOCASE ASC"""
    )
    fun channelGroupsList(pid: Long, kind: Int, grp: String, q: String): Flow<List<ChannelGroupItem>>

    /** Same filter as [channels], sorted A-Z by name (opt-in: not index-backed). */
    @Query(
        """SELECT * FROM channels
           WHERE playlistId = :pid
             AND (:kind < 0 OR kind = :kind)
             AND (:grp = '' OR groupTitle = :grp)
             AND (:q = '' OR name LIKE '%' || :q || '%')
           ORDER BY CASE WHEN baseName = '' THEN name ELSE baseName END COLLATE NOCASE ASC, name COLLATE NOCASE ASC, id ASC"""
    )
    fun channelsAz(pid: Long, kind: Int, grp: String, q: String): PagingSource<Int, Channel>

    /** Categories (group-title) with counts. One-shot: callers refresh it when an import finishes. */
    @Query(
        """SELECT groupTitle AS title, COUNT(*) AS cnt, MAX(logo) AS sampleLogo
           FROM channels WHERE playlistId = :pid AND (:kind < 0 OR kind = :kind)
           GROUP BY groupTitle ORDER BY cnt DESC, groupTitle ASC"""
    )
    suspend fun categories(pid: Long, kind: Int): List<CategoryItem>

    @Query("SELECT kind, COUNT(*) AS cnt FROM channels WHERE playlistId = :pid GROUP BY kind")
    suspend fun kindCounts(pid: Long): List<KindCount>

    @Query("SELECT * FROM channels WHERE playlistId = :pid AND kind = :kind ORDER BY sortOrder ASC, id ASC LIMIT :n")
    suspend fun firstChannels(pid: Long, kind: Int, n: Int): List<Channel>

    @Query("SELECT baseName FROM channels WHERE playlistId = :pid AND sortOrder > 0 GROUP BY baseName COLLATE NOCASE ORDER BY MIN(sortOrder)")
    suspend fun orderedBaseNames(pid: Long): List<String>

    @Query("DELETE FROM channels WHERE playlistId = :pid AND baseName = :baseName COLLATE NOCASE")
    suspend fun deleteChannelGroup(pid: Long, baseName: String)

    @Query("DELETE FROM channels WHERE id = :id")
    suspend fun deleteChannelById(id: Long)

    @Query("SELECT COUNT(*) FROM channels WHERE playlistId = :pid")
    suspend fun countChannels(pid: Long): Int

    @Query("UPDATE playlists SET count = :count WHERE id = :pid")
    suspend fun updatePlaylistCount(pid: Long, count: Int)

    @Query("UPDATE channels SET sortOrder = :order WHERE playlistId = :pid AND baseName = :baseName COLLATE NOCASE")
    suspend fun updateGroupSortOrder(pid: Long, baseName: String, order: Int)

    @Query("SELECT id FROM channels WHERE playlistId = :pid AND kind = :kind ORDER BY sortOrder ASC, id ASC")
    suspend fun orderedIds(pid: Long, kind: Int): List<Long>

    @Query("UPDATE channels SET sortOrder = :order WHERE id = :id")
    suspend fun setChannelOrder(id: Long, order: Int)

    @Query("UPDATE channels SET sortOrder = 0 WHERE playlistId = :pid")
    suspend fun resetSortOrder(pid: Long)

    /** All available servers/streams belonging to a single channel name. */
    @Query(
        """SELECT * FROM channels
           WHERE playlistId = :pid
             AND (:kind < 0 OR kind = :kind)
             AND (:grp = '' OR groupTitle = :grp)
             AND baseName = :baseName COLLATE NOCASE
           ORDER BY id ASC"""
    )
    fun serversForChannel(pid: Long, kind: Int, grp: String, baseName: String): Flow<List<Channel>>

    @Query(
        """SELECT groupTitle FROM channels
           WHERE playlistId = :pid AND (:kind < 0 OR kind = :kind)
           GROUP BY groupTitle ORDER BY groupTitle COLLATE NOCASE ASC"""
    )
    fun groups(pid: Long, kind: Int): Flow<List<String>>

    @Query(
        """SELECT * FROM channels
           WHERE playlistId = :pid AND (:kind < 0 OR kind = :kind)
             AND (:grp = '' OR groupTitle = :grp) AND id > :id
           ORDER BY id LIMIT 1"""
    )
    suspend fun nextChannel(pid: Long, kind: Int, grp: String, id: Long): Channel?

    @Query(
        """SELECT * FROM channels
           WHERE playlistId = :pid AND (:kind < 0 OR kind = :kind)
             AND (:grp = '' OR groupTitle = :grp) AND id < :id
           ORDER BY id DESC LIMIT 1"""
    )
    suspend fun prevChannel(pid: Long, kind: Int, grp: String, id: Long): Channel?

    // ---- favorites ----
    @Query("SELECT * FROM favorites WHERE (:q = '' OR name LIKE '%' || :q || '%') ORDER BY addedAt DESC")
    fun favorites(q: String): Flow<List<Favorite>>

    @Query("SELECT url FROM favorites")
    fun favoriteUrls(): Flow<List<String>>

    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    suspend fun allFavorites(): List<Favorite>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(f: Favorite)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorites(list: List<Favorite>)

    @Query("UPDATE favorites SET addedAt = :at WHERE url = :url")
    suspend fun setFavoriteTime(url: String, at: Long)

    @Query("DELETE FROM favorites WHERE url = :url")
    suspend fun removeFavorite(url: String)
}

@Database(entities = [Playlist::class, Channel::class, Favorite::class], version = 5, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao
}
