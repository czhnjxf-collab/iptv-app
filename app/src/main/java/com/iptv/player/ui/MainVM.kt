package com.iptv.player.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.iptv.player.IptvApp
import com.iptv.player.data.Channel
import com.iptv.player.data.ChannelGroupItem
import com.iptv.player.data.CategoryItem
import kotlinx.coroutines.flow.flow
import com.iptv.player.data.Favorite
import com.iptv.player.data.ImportException
import com.iptv.player.data.Playlist
import com.iptv.player.data.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel as KChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeData(
    val counts: Map<Int, Int> = emptyMap(),
    val live: List<Channel> = emptyList(),
    val movies: List<Channel> = emptyList(),
    val series: List<Channel> = emptyList(),
)

sealed interface ImportState {
    data object Idle : ImportState
    data class Running(val name: String, val count: Int, val bytes: Long = 0L) : ImportState
    data class Failed(val msg: String) : ImportState
}

private data class Filter(val pid: Long, val kind: Int, val group: String, val q: String, val busy: Boolean = false, val alpha: Boolean = false)
private data class ServerFilter(val pid: Long, val kind: Int, val group: String, val channelName: String?)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainVM(app: Application) : AndroidViewModel(app) {
    private val a = app as IptvApp
    private val dao = a.db.dao()
    val repo = a.repo
    val prefs = a.prefs

    /** null until the first read (the splash screen waits for this). */
    val settings: StateFlow<Settings?> =
        prefs.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** null until loaded, so "no playlists yet" is distinguishable from "loading". */
    val playlists: StateFlow<List<Playlist>?> =
        dao.playlists().map<List<Playlist>, List<Playlist>?> { it }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val activePlaylist: StateFlow<Playlist?> =
        combine(settings.filterNotNull(), playlists.filterNotNull()) { s, list ->
            list.firstOrNull { it.id == s.activePlaylist } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val kind = MutableStateFlow(-1)
    val group = MutableStateFlow("")
    val query = MutableStateFlow("")
    val favQuery = MutableStateFlow("")

    /** Selected channel baseName for the dedicated Servers page; null shows the Channel Names page. */
    val selectedChannelName = MutableStateFlow<String?>(null)

    private val pidFlow = activePlaylist.map { it?.id ?: -1L }.distinctUntilChanged()

    val importState = MutableStateFlow<ImportState>(ImportState.Idle)
    private val importing = importState.map { it is ImportState.Running }.distinctUntilChanged()

    // While an import runs nothing observes the channels table (no re-query per change); the
    // old list stays on screen and everything refreshes once when the import ends.
    val channels: Flow<PagingData<Channel>> =
        combine(pidFlow, kind, group, query.debounce { if (it.isEmpty()) 0L else 300L }, combine(importing, settings.map { it?.sortAlpha == true }.distinctUntilChanged()) { i, a -> i to a }) { pid, k, g, q, st ->
            Filter(pid, k, g, q.trim(), st.first, st.second)
        }.flatMapLatest { f ->
            if (f.busy) kotlinx.coroutines.flow.emptyFlow() else
            Pager(PagingConfig(pageSize = 30, prefetchDistance = 30, enablePlaceholders = false, maxSize = 180)) {
                if (f.alpha) dao.channelsAz(f.pid, f.kind, f.group, f.q) else dao.channels(f.pid, f.kind, f.group, f.q)
            }.flow
        }.cachedIn(viewModelScope)

    /** All servers belonging to the currently selected channel. */
    val selectedChannelServers: StateFlow<List<Channel>> =
        combine(pidFlow, kind, group, selectedChannelName) { pid, k, g, chName ->
            ServerFilter(pid, k, g, chName)
        }.flatMapLatest { sf ->
            val name = sf.channelName
            if (name.isNullOrBlank()) flowOf(emptyList())
            else dao.serversForChannel(sf.pid, sf.kind, sf.group, name)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Categories for the current kind. Computed once per (playlist, kind, import end). */
    val categories: StateFlow<List<CategoryItem>> =
        combine(pidFlow, kind, importing) { pid, k, imp -> Triple(pid, k, imp) }
            .flatMapLatest { (pid, k, imp) ->
                if (imp || pid <= 0L) kotlinx.coroutines.flow.emptyFlow()
                else flow { emit(dao.categories(pid, k)) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Counts per kind and the first channels, for Home. */
    val homeData: StateFlow<HomeData> =
        combine(pidFlow, importing) { pid, imp -> pid to imp }
            .flatMapLatest { (pid, imp) ->
                if (imp || pid <= 0L) kotlinx.coroutines.flow.emptyFlow()
                else flow {
                    val counts = dao.kindCounts(pid).associate { it.kind to it.cnt }
                    emit(HomeData(counts, dao.firstChannels(pid, 0, 24), dao.firstChannels(pid, 1, 12), dao.firstChannels(pid, 2, 12)))
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeData())

    val groups: StateFlow<List<String>> =
        combine(pidFlow, kind) { pid, k -> pid to k }
            .flatMapLatest { (pid, k) -> dao.groups(pid, k) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteUrls: StateFlow<Set<String>> =
        dao.favoriteUrls().map { it.toHashSet() as Set<String> }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val favorites: StateFlow<List<Favorite>> =
        favQuery.debounce { if (it.isEmpty()) 0L else 250L }
            .flatMapLatest { dao.favorites(it.trim()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var importJob: Job? = null
    private var isSilentImport = false

    val history = a.history.items
    fun clearHistory() = a.history.clear()

    /** A playlist URL opened from outside the app (VIEW intent). */
    val incomingUrl = MutableStateFlow<String?>(null)

    private val msgChannel = KChannel<String>(KChannel.BUFFERED)
    val messages: Flow<String> = msgChannel.receiveAsFlow()

    init {
        // Auto-refresh stale URL playlists once per app start.
        importJob = viewModelScope.launch {
            val s = settings.filterNotNull().first()
            if (!s.autoUpdate || !online()) return@launch
            val now = System.currentTimeMillis()
            for (p in dao.playlistsOnce()) {
                if (!p.isFile && now - p.updatedAt > 12L * 3600 * 1000) runImport(p, p.name, p.source, false, silent = true)
            }
        }
    }

    private fun online(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return cm.activeNetworkInfo?.isConnected == true
    }

    fun setKind(k: Int) {
        kind.value = k
        group.value = ""
        selectedChannelName.value = null
    }

    fun setGroup(g: String) {
        group.value = g
        selectedChannelName.value = null
    }

    fun openChannelServers(baseName: String) {
        selectedChannelName.value = baseName
    }

    fun closeChannelServers() {
        selectedChannelName.value = null
    }

    fun saveChannelOrder(orderedBaseNames: List<String>) {
        val pid = activePlaylist.value?.id ?: return
        viewModelScope.launch {
            repo.saveChannelOrder(pid, orderedBaseNames)
        }
    }

    fun deleteChannel(baseName: String) {
        val pid = activePlaylist.value?.id ?: return
        viewModelScope.launch {
            repo.deleteChannelGroup(pid, baseName)
            if (selectedChannelName.value?.equals(baseName, ignoreCase = true) == true) {
                selectedChannelName.value = null
            }
            msgChannel.trySend("تم حذف القناة «$baseName»")
        }
    }

    // ---- playlists ----
    fun addPlaylist(name: String, source: String, isFile: Boolean) {
        if (importJob?.isActive == true && isSilentImport) {
            importJob?.cancel()
            importState.value = ImportState.Idle
        }
        importJob = viewModelScope.launch { runImport(null, name, source, isFile) }
    }

    fun refresh(p: Playlist) {
        if (importJob?.isActive == true && isSilentImport) {
            importJob?.cancel()
            importState.value = ImportState.Idle
        }
        importJob = viewModelScope.launch { runImport(p, p.name, p.source, p.isFile) }
    }

    fun rename(p: Playlist, name: String) { viewModelScope.launch { repo.rename(p, name) } }

    fun delete(p: Playlist) { viewModelScope.launch { repo.delete(p.id) } }

    fun setActive(p: Playlist) {
        viewModelScope.launch { prefs.setActive(p.id) }
        kind.value = -1; group.value = ""; query.value = ""; selectedChannelName.value = null
    }

    fun dismissImportState() { importState.value = ImportState.Idle }

    private suspend fun runImport(existing: Playlist?, name: String, source: String, isFile: Boolean, silent: Boolean = false) {
        if (importState.value is ImportState.Running && !(isSilentImport && !silent)) return
        isSilentImport = silent
        importState.value = ImportState.Running(name, 0)
        val appendTarget = if (existing == null && !isFile) activePlaylist.value else null
        try {
            val id = repo.import(existing, name, source, isFile, { n ->
                importState.value = ImportState.Running(name, n)
            }, { b ->
                importState.value = ImportState.Running(name, 0, b)
            }, appendToPlaylistId = appendTarget?.id)
            val appended = appendTarget != null && id == appendTarget.id
            if (existing == null && !appended) {
                prefs.setActive(id)
                kind.value = -1; group.value = ""; query.value = ""; selectedChannelName.value = null
            }
            importState.value = ImportState.Idle
            if (!silent) {
                msgChannel.trySend(
                    if (appended) "تمت إضافة القناة «$name» إلى «${appendTarget?.name}»"
                    else "تم تحميل القائمة بنجاح"
                )
            }
        } catch (e: CancellationException) {
            if (silent) importState.value = ImportState.Idle
            throw e
        } catch (e: Exception) {
            importState.value = if (silent) ImportState.Idle else ImportState.Failed(friendly(e))
        } finally {
            isSilentImport = false
        }
    }

    private fun friendly(e: Exception): String = when (e) {
        is ImportException -> e.message ?: "تعذر التحميل"
        is java.net.UnknownHostException -> "تعذر الوصول للسيرفر، تحقق من الإنترنت أو الرابط"
        is java.net.SocketTimeoutException -> "انتهت مهلة الاتصال، حاول مرة أخرى"
        is java.net.MalformedURLException -> "الرابط غير صحيح"
        else -> "تعذر التحميل: ${e.javaClass.simpleName} ${e.message?.take(80) ?: ""}"
    }

    fun moveChannel(from: Channel, to: Channel) = viewModelScope.launch {
        repo.moveChannel(from.playlistId, from.kind, from.id, to.id)
    }

    // ---- favorites ----
    fun moveFavoriteTo(fromUrl: String, toUrl: String) = viewModelScope.launch {
        val list = withContext(Dispatchers.IO) { dao.allFavorites() }.map { it.url }.toMutableList()
        val to = list.indexOf(toUrl)
        if (to >= 0 && list.remove(fromUrl)) {
            list.add(to, fromUrl)
            val base = System.currentTimeMillis()
            withContext(Dispatchers.IO) { list.forEachIndexed { i, u -> dao.setFavoriteTime(u, base + (list.size - i)) } }
        }
    }

    fun toggleFavorite(url: String, name: String, logo: String?, group: String) {
        viewModelScope.launch {
            repo.toggleFavorite(url, name, logo, group, url in favoriteUrls.value)
        }
    }

    // ---- settings ----
    fun setSortAlpha(b: Boolean) = viewModelScope.launch { prefs.setSortAlpha(b) }
    fun setUseDoh(b: Boolean) = viewModelScope.launch {
        com.iptv.player.data.DohClient.enabled = b
        prefs.setUseDoh(b)
    }

    /** Moves a favorite up (-1) or down (+1) by rewriting the saved times in the new order. */
    fun moveFavorite(url: String, dir: Int) {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { dao.allFavorites() }.map { it.url }.toMutableList()
            val i = list.indexOf(url)
            val j = i + dir
            if (i < 0 || j < 0 || j >= list.size) return@launch
            java.util.Collections.swap(list, i, j)
            val base = System.currentTimeMillis()
            withContext(Dispatchers.IO) { list.forEachIndexed { idx, u -> dao.setFavoriteTime(u, base + (list.size - idx)) } }
        }
    }

    fun setTheme(i: Int) = viewModelScope.launch { prefs.setTheme(i) }
    fun setMode(i: Int) = viewModelScope.launch { prefs.setMode(i) }
    fun setMaxHeight(i: Int) = viewModelScope.launch { prefs.setMaxHeight(i) }
    fun setAutoUpdate(b: Boolean) = viewModelScope.launch { prefs.setAutoUpdate(b) }
    fun setPin(p: String) = viewModelScope.launch { prefs.setPin(p) }
    fun setMirror(b: Boolean) = viewModelScope.launch { prefs.setMirror(b) }
    fun setFlip(b: Boolean) = viewModelScope.launch { prefs.setFlip(b) }
    fun setLockRotation(b: Boolean) = viewModelScope.launch { prefs.setLockRotation(b) }

    // ---- backup / M3U export ----
    fun backupTo(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = repo.exportJson(settings.value ?: Settings(), a.history.items.value)
                withContext(Dispatchers.IO) {
                    val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("no output stream")
                    out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                msgChannel.trySend("تم حفظ النسخة الاحتياطية كاملة (بالإعدادات والقنوات والمفضلة)")
            } catch (e: Exception) {
                msgChannel.trySend("تعذر حفظ النسخة الاحتياطية")
            }
        }
    }

    fun exportM3uTo(uri: Uri) {
        viewModelScope.launch {
            try {
                val m3u = repo.exportFavoritesM3u()
                withContext(Dispatchers.IO) {
                    val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("no output stream")
                    out.use { it.write(m3u.toByteArray(Charsets.UTF_8)) }
                }
                msgChannel.trySend("تم تصدير قائمة القنوات بصيغة M3U")
            } catch (e: Exception) {
                msgChannel.trySend("تعذر تصدير ملف M3U")
            }
        }
    }

    fun restoreFrom(uri: Uri) {
        viewModelScope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.use { String(it.readBytes(), Charsets.UTF_8).removePrefix("\uFEFF").trim() } ?: ""
                }
                if (raw.isEmpty()) {
                    msgChannel.trySend("الملف فارغ")
                    return@launch
                }
                // If the user picked an M3U/PLS file instead of a JSON backup, import it directly as a playlist!
                if (!raw.startsWith("{")) {
                    if (raw.contains("#EXTINF", true) || raw.contains("#EXTM3U", true) || raw.contains("[playlist]", true)) {
                        addPlaylist("قائمة مستوردة", uri.toString(), true)
                        return@launch
                    }
                    msgChannel.trySend("ملف النسخة الاحتياطية غير صالح")
                    return@launch
                }
                val r = repo.restoreJson(raw, prefs, a.history)
                var failed = 0
                for ((n, src, isFile) in r.pending) {
                    runImport(null, n, src, isFile)
                    if (importState.value is ImportState.Failed) { failed++; importState.value = ImportState.Idle }
                }
                for (p in dao.playlistsOnce()) r.orders[p.source]?.let { repo.saveChannelOrder(p.id, it) }
                dao.playlistsOnce().firstOrNull { it.source == r.activeSource }?.let { prefs.setActive(it.id) }
                msgChannel.trySend(
                    when {
                        failed == 0 -> "تمت استعادة النسخة الاحتياطية كاملة"
                        else -> "تمت الاستعادة، وتعذر تحميل $failed قائمة خارجية"
                    }
                )
            } catch (e: Exception) {
                msgChannel.trySend("ملف النسخة الاحتياطية غير صالح")
            }
        }
    }

    fun toast(msg: String) { msgChannel.trySend(msg) }
}
