package com.iptv.player

import android.app.Application
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.iptv.player.data.AppDb
import com.iptv.player.data.HistoryStore
import com.iptv.player.data.Prefs
import com.iptv.player.data.Repo
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy

class IptvApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        if (CookieHandler.getDefault() == null) {
            CookieHandler.setDefault(CookieManager(null, CookiePolicy.ACCEPT_ALL))
        }
    }

    val db: AppDb by lazy {
        Room.databaseBuilder(this, AppDb::class.java, "iptv.db")
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .fallbackToDestructiveMigration()
            .build()
    }
    val prefs: Prefs by lazy { Prefs(this) }
    val repo: Repo by lazy { Repo(this, db) }
    val history: HistoryStore by lazy { HistoryStore(this) }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            coil.Coil.imageLoader(this).memoryCache?.clear()
        }
    }

    // Image loader tuned for ~2GB RAM devices: small memory cache, RGB565, capped disk cache.
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.06).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("logos"))
                    .maxSizeBytes(60L * 1024 * 1024)
                    .build()
            }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()

    companion object {
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE channels ADD COLUMN baseName TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE channels SET baseName = name WHERE baseName = ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_channels_playlistId_baseName ON channels(playlistId, baseName)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP INDEX IF EXISTS index_channels_playlistId_kind")
                db.execSQL("DROP INDEX IF EXISTS index_channels_playlistId_groupTitle")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_channels_playlistId_kind_sortOrder ON channels(playlistId, kind, sortOrder)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_channels_playlistId_groupTitle_sortOrder ON channels(playlistId, groupTitle, sortOrder)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE channels ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
