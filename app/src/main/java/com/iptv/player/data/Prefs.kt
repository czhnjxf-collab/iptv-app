package com.iptv.player.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

data class Settings(
    val theme: Int = 0,
    val mode: Int = 0,            // 0 system, 1 light, 2 dark
    val maxHeight: Int = 720,     // 0 = unlimited
    val autoUpdate: Boolean = true,
    val pin: String = "",
    val activePlaylist: Long = -1,
    val lastUrl: String = "",
    val lastName: String = "",
    val lastLogo: String = "",
    val mirror: Boolean = false,   // horizontal mirror (projector lens)
    val flip: Boolean = false,     // vertical flip (ceiling mount)
    val lockRotation: Boolean = true, // player stays in one landscape orientation
    val sortAlpha: Boolean = false,   // channel lists sorted A-Z instead of playlist order
    val useDoh: Boolean = true,       // DNS over HTTPS for bypassing ISP DNS blocks
)

class Prefs(private val ctx: Context) {
    private object K {
        val THEME = intPreferencesKey("theme")
        val MODE = intPreferencesKey("mode")
        val MAXH = intPreferencesKey("max_height")
        val AUTO = booleanPreferencesKey("auto_update")
        val PIN = stringPreferencesKey("pin")
        val ACTIVE = longPreferencesKey("active_playlist")
        val L_URL = stringPreferencesKey("last_url")
        val L_NAME = stringPreferencesKey("last_name")
        val L_LOGO = stringPreferencesKey("last_logo")
        val MIRROR = booleanPreferencesKey("mirror")
        val FLIP = booleanPreferencesKey("flip")
        val LOCKROT = booleanPreferencesKey("lock_rotation")
        val SORTA = booleanPreferencesKey("sort_alpha")
        val DOH = booleanPreferencesKey("use_doh")
    }

    val flow: Flow<Settings> = ctx.store.data.map { p ->
        Settings(
            theme = p[K.THEME] ?: 0,
            mode = p[K.MODE] ?: 0,
            maxHeight = p[K.MAXH] ?: 720,
            autoUpdate = p[K.AUTO] ?: true,
            pin = p[K.PIN] ?: "",
            activePlaylist = p[K.ACTIVE] ?: -1,
            lastUrl = p[K.L_URL] ?: "",
            lastName = p[K.L_NAME] ?: "",
            lastLogo = p[K.L_LOGO] ?: "",
            mirror = p[K.MIRROR] ?: false,
            flip = p[K.FLIP] ?: false,
            lockRotation = p[K.LOCKROT] ?: true,
            sortAlpha = p[K.SORTA] ?: false,
            useDoh = p[K.DOH] ?: true,
        )
    }

    suspend fun setTheme(v: Int) { ctx.store.edit { it[K.THEME] = v } }
    suspend fun setMode(v: Int) { ctx.store.edit { it[K.MODE] = v } }
    suspend fun setMaxHeight(v: Int) { ctx.store.edit { it[K.MAXH] = v } }
    suspend fun setAutoUpdate(v: Boolean) { ctx.store.edit { it[K.AUTO] = v } }
    suspend fun setSortAlpha(v: Boolean) { ctx.store.edit { it[K.SORTA] = v } }
    suspend fun setUseDoh(v: Boolean) { ctx.store.edit { it[K.DOH] = v } }
    suspend fun setMirror(v: Boolean) { ctx.store.edit { it[K.MIRROR] = v } }
    suspend fun setFlip(v: Boolean) { ctx.store.edit { it[K.FLIP] = v } }
    suspend fun setLockRotation(v: Boolean) { ctx.store.edit { it[K.LOCKROT] = v } }
    suspend fun setPin(v: String) { ctx.store.edit { it[K.PIN] = v } }
    suspend fun setActive(v: Long) { ctx.store.edit { it[K.ACTIVE] = v } }
    suspend fun setLast(url: String, name: String, logo: String?) {
        ctx.store.edit {
            it[K.L_URL] = url
            it[K.L_NAME] = name
            it[K.L_LOGO] = logo ?: ""
        }
    }
}
