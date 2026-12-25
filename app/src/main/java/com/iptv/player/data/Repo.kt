package com.iptv.player.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

class ImportException(message: String) : Exception(message)

private enum class FetchOutcome {
    PLAYLIST_FILE,
    DIRECT_LIVE_STREAM,
    DIRECT_VIDEO,
}

class Repo(private val ctx: Context, private val db: AppDb) {
    private val dao = db.dao()

    private val ua = "VLC/3.0.18 LibVLC/3.0.18"

    companion object {
        private val INVISIBLE_CHARS = Regex("[\\u200E\\u200F\\u202A-\\u202E\\uFEFF\\r\\n\\t]")
        val VIDEO_EXTS = setOf(
            "mp4", "mkv", "avi", "mov", "webm", "m4v", "flv", "wmv", "3gp",
            "ts", "m2ts", "mts", "mpg", "mpeg", "vob", "ogv", "asf",
        )
        val LIVE_EXTS = setOf("ts", "m2ts", "mts", "flv", "mp3", "aac", "ogg", "opus", "flac", "wav", "wma", "m4a")

        fun cleanUrl(raw: String): String =
            raw.replace(INVISIBLE_CHARS, "").trim().replace(" ", "%20")

        fun isVideoExtension(url: String): Boolean {
            val ext = url.substringBefore('|').substringBefore('?').substringAfterLast('.', "").lowercase()
            return ext in VIDEO_EXTS
        }

        fun isLiveExtension(url: String): Boolean {
            val ext = url.substringBefore('|').substringBefore('?').substringAfterLast('.', "").lowercase()
            return ext in LIVE_EXTS
        }

        fun isDirectStreamProtocol(url: String): Boolean {
            val low = url.substringBefore('|').trim().lowercase()
            return low.startsWith("rtsp://") || low.startsWith("rtsps://") ||
                low.startsWith("rtmp://") || low.startsWith("rtmps://") ||
                low.startsWith("udp://") || low.startsWith("rtp://") ||
                low.startsWith("mms://") || low.startsWith("mmsh://") ||
                low.startsWith("icy://") || low.startsWith("icecast://") || low.startsWith("shout://")
        }
    }

    private fun isDirectVideo(source: String, isFile: Boolean): Boolean {
        if (isDirectStreamProtocol(source)) return true
        if (isFile) {
            val mime = runCatching { ctx.contentResolver.getType(Uri.parse(source)) }.getOrNull() ?: ""
            if (mime.startsWith("video/", ignoreCase = true) || mime.startsWith("audio/", ignoreCase = true)) return true
            return isVideoExtension(source) || isLiveExtension(source)
        }
        return isVideoExtension(source) || isLiveExtension(source)
    }

    /**
     * Downloads the playlist to a temp file first (so the DB transaction is short and local),
     * then streams it into Room in batches. On any failure the old channels are kept.
     * Raw live streams (including tokenized MPEG-TS links without extension) are detected via
     * Content-Type and magic-byte sniffing so they are saved immediately without infinite download.
     */
    suspend fun import(
        existing: Playlist?,
        name: String,
        source: String,
        isFile: Boolean,
        onProgress: (Int) -> Unit,
        onDownload: (Long) -> Unit = {},
    ): Long = withContext(Dispatchers.IO) {
        val cleanSource = if (isFile) source else cleanUrl(source)

        // Direct video file, streaming protocol, or video URL: save directly without downloading the media.
        if (isDirectVideo(cleanSource, isFile)) {
            val isLive = isDirectStreamProtocol(cleanSource) || isLiveExtension(cleanSource)
            return@withContext saveSingleItem(
                existing = existing,
                name = name,
                cleanSource = cleanSource,
                isFile = isFile,
                groupTitle = if (isLive) "بث مباشر" else "فيديو",
                kind = if (isLive) 0 else 1,
                onProgress = onProgress,
            )
        }

        val tmp = File.createTempFile("playlist_", ".m3u", ctx.cacheDir)
        try {
            when (fetch(cleanSource, isFile, tmp, onDownload)) {
                FetchOutcome.DIRECT_LIVE_STREAM -> {
                    return@withContext saveSingleItem(
                        existing = existing,
                        name = name,
                        cleanSource = cleanSource,
                        isFile = isFile,
                        groupTitle = "بث مباشر",
                        kind = 0,
                        onProgress = onProgress,
                    )
                }
                FetchOutcome.DIRECT_VIDEO -> {
                    return@withContext saveSingleItem(
                        existing = existing,
                        name = name,
                        cleanSource = cleanSource,
                        isFile = isFile,
                        groupTitle = "فيديو",
                        kind = 1,
                        onProgress = onProgress,
                    )
                }
                FetchOutcome.PLAYLIST_FILE -> Unit
            }

            val head = tmp.bufferedReader(Charsets.UTF_8, 128 * 1024).use { r ->
                val buf = CharArray(65536)
                val n = r.read(buf)
                if (n > 0) String(buf, 0, n) else ""
            }
            val isStream = !isFile && (
                head.contains("#EXT-X-STREAM-INF", ignoreCase = true) ||
                    head.contains("#EXT-X-TARGETDURATION", ignoreCase = true) ||
                    head.contains("#EXT-X-MEDIA-SEQUENCE", ignoreCase = true) ||
                    head.contains("#EXT-X-VERSION", ignoreCase = true) ||
                    head.contains("#EXT-X-INDEPENDENT-SEGMENTS", ignoreCase = true) ||
                    head.contains("#EXT-X-MEDIA", ignoreCase = true) ||
                    head.contains("#EXT-X-PLAYLIST-TYPE", ignoreCase = true) ||
                    head.contains("<MPD", ignoreCase = true) ||
                    head.contains("<SmoothStreamingMedia", ignoreCase = true)
                )
            var pid = existing?.id ?: 0L
            val itemName = existing?.name ?: name
            db.withTransaction {
                if (existing == null) {
                    pid = dao.insertPlaylist(Playlist(name = name, source = cleanSource, isFile = isFile))
                } else {
                    dao.clearChannels(pid)
                }
                var done = 0
                val total = if (isStream) {
                    // A single HLS/DASH/SS stream (not a channel list): keep it as one channel.
                    dao.insertChannels(
                        listOf(
                            Channel(
                                playlistId = pid, name = itemName, url = cleanSource,
                                logo = null, groupTitle = "بث مباشر", kind = 0, num = 1,
                                baseName = ChannelNameNormalizer.baseName(itemName),
                            )
                        )
                    )
                    onProgress(1)
                    1
                } else tmp.bufferedReader(Charsets.UTF_8, 128 * 1024).use { r ->
                    M3uParser.parse(r, baseUrl = if (isFile) null else cleanSource) { batch ->
                        val base = done
                        dao.insertChannels(batch.mapIndexed { i, it ->
                            Channel(
                                playlistId = pid, name = it.name, url = it.url,
                                logo = it.logo, groupTitle = it.group, kind = it.kind,
                                num = base + i + 1,
                                baseName = ChannelNameNormalizer.baseName(it.name),
                            )
                        })
                        done += batch.size
                        onProgress(done)
                    }
                }
                if (total == 0) {
                    val snip = head.take(100).replace('\n', ' ').replace('\r', ' ')
                    throw ImportException(
                        if (head.contains("<html", ignoreCase = true)) "السيرفر رجّع صفحة ويب بدل القائمة. بداية الرد: «$snip»"
                        else "لا توجد قنوات صالحة في هذا الرابط. بداية الرد: «$snip»"
                    )
                }
                dao.updatePlaylist(
                    Playlist(
                        id = pid,
                        name = itemName,
                        source = cleanSource,
                        isFile = isFile,
                        count = total,
                        updatedAt = System.currentTimeMillis(),
                    )
                )
            }
            pid
        } finally {
            tmp.delete()
        }
    }

    private suspend fun saveSingleItem(
        existing: Playlist?,
        name: String,
        cleanSource: String,
        isFile: Boolean,
        groupTitle: String,
        kind: Int,
        onProgress: (Int) -> Unit,
    ): Long {
        var pid = existing?.id ?: 0L
        val itemName = existing?.name ?: name
        db.withTransaction {
            if (existing == null) {
                pid = dao.insertPlaylist(Playlist(name = name, source = cleanSource, isFile = isFile))
            } else {
                dao.clearChannels(pid)
            }
            dao.insertChannels(
                listOf(
                    Channel(
                        playlistId = pid,
                        name = itemName,
                        url = cleanSource,
                        logo = null,
                        groupTitle = groupTitle,
                        kind = kind,
                        num = 1,
                        baseName = ChannelNameNormalizer.baseName(itemName),
                    )
                )
            )
            onProgress(1)
            dao.updatePlaylist(
                Playlist(
                    id = pid,
                    name = itemName,
                    source = cleanSource,
                    isFile = isFile,
                    count = 1,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
        return pid
    }

    /** Detects raw binary media headers (MPEG-TS, FLV, MP4/MOV, MKV/WebM, OGG, RIFF, etc.). */
    private fun sniffMediaOutcome(head: ByteArray, len: Int): FetchOutcome? {
        if (len <= 0) return null
        // MPEG-TS sync byte 0x47 at offset 0 (and again at 188 if enough bytes read)
        if (head[0] == 0x47.toByte() && (len < 189 || head[188] == 0x47.toByte())) {
            return FetchOutcome.DIRECT_LIVE_STREAM
        }
        // FLV header: 'F','L','V'
        if (len >= 3 && head[0] == 0x46.toByte() && head[1] == 0x4C.toByte() && head[2] == 0x56.toByte()) {
            return FetchOutcome.DIRECT_LIVE_STREAM
        }
        // MKV / WebM EBML header: 0x1A 0x45 0xDF 0xA3
        if (len >= 4 && head[0] == 0x1A.toByte() && head[1] == 0x45.toByte() &&
            head[2] == 0xDF.toByte() && head[3] == 0xA3.toByte()
        ) {
            return FetchOutcome.DIRECT_VIDEO
        }
        // MP4 / MOV / 3GP ftyp box at offset 4
        if (len >= 8 && head[4] == 0x66.toByte() && head[5] == 0x74.toByte() &&
            head[6] == 0x79.toByte() && head[7] == 0x70.toByte()
        ) {
            return FetchOutcome.DIRECT_VIDEO
        }
        // OGG ('OggS') or AVI/WAV ('RIFF')
        if (len >= 4 && (
                (head[0] == 0x4F.toByte() && head[1] == 0x67.toByte() && head[2] == 0x67.toByte() && head[3] == 0x53.toByte()) ||
                    (head[0] == 0x52.toByte() && head[1] == 0x49.toByte() && head[2] == 0x46.toByte() && head[3] == 0x46.toByte())
                )
        ) {
            return FetchOutcome.DIRECT_VIDEO
        }
        // Fallback binary check: playlists are UTF-8 text; if NUL or many control bytes appear, treat as live stream.
        val sampleLen = minOf(len, 512)
        var nonText = 0
        for (i in 0 until sampleLen) {
            val b = head[i].toInt() and 0xFF
            if (b == 0) return FetchOutcome.DIRECT_LIVE_STREAM
            if (b < 0x09 || (b in 0x0E..0x1F)) nonText++
        }
        if (nonText > sampleLen / 10) return FetchOutcome.DIRECT_LIVE_STREAM
        return null
    }

    private fun copyCounting(i: InputStream, out: File, prefix: ByteArray?, prefixLen: Int, onDownload: (Long) -> Unit) {
        out.outputStream().use { o ->
            var total = 0L
            var last = 0L
            if (prefix != null && prefixLen > 0) {
                o.write(prefix, 0, prefixLen)
                total += prefixLen
            }
            val buf = ByteArray(128 * 1024)
            while (true) {
                val n = i.read(buf)
                if (n < 0) break
                o.write(buf, 0, n)
                total += n
                if (total - last >= 262_144) { last = total; onDownload(total) }
            }
            onDownload(total)
        }
    }

    private fun fetch(source: String, isFile: Boolean, out: File, onDownload: (Long) -> Unit): FetchOutcome {
        if (isFile) {
            val input = ctx.contentResolver.openInputStream(Uri.parse(source))
                ?: throw ImportException("تعذر فتح الملف")
            input.use { i -> copyCounting(i, out, null, 0, onDownload) }
            return FetchOutcome.PLAYLIST_FILE
        }
        // Some servers block unknown player names or return 400/403/429/503, so retry with other common user agents.
        val agents = listOf(
            ua,
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36",
            "Lavf/60.3.100",
            "okhttp/4.12.0",
        )
        var lastCode = 0
        for (agent in agents) {
            var url = source
            var redirects = 0
            var retryNext = false
            while (true) {
                val req = okhttp3.Request.Builder()
                    .url(url)
                    .header("User-Agent", agent)
                    .header("Accept", "*/*")
                    .header("Accept-Language", "en-US,en;q=0.9,ar;q=0.8")
                    .build()
                val resp = DohClient.client.newBuilder().followRedirects(false).followSslRedirects(false).build().newCall(req).execute()
                var doRedirect = false
                var doNextAgent = false
                var finished = false
                resp.use { r ->
                    val code = r.code
                    if (code in 300..399) {
                        val loc = r.header("Location")?.trim()?.replace(" ", "%20")
                            ?: throw ImportException("إعادة توجيه غير صالحة")
                        url = URL(URL(url), loc).toString()
                        if (++redirects > 12) throw ImportException("تحويلات كثيرة جدًا")
                        doRedirect = true
                    } else if (code == 400 || code == 401 || code == 403 || code == 406 || code == 429 || code in 500..599) {
                        lastCode = code
                        retryNext = true
                        doNextAgent = true
                    } else if (code != 200) {
                        throw ImportException(
                            when (code) {
                                404 -> "الرابط غير موجود (404)"
                                451 -> "المحتوى محجوب في منطقتك (451)"
                                else -> "فشل التحميل (رمز $code)"
                            }
                        )
                    } else {
                    val body = r.body ?: throw ImportException("الرد فارغ من السيرفر")
                    val ct = (r.header("Content-Type") ?: "").lowercase()
                    val isPlaylistType = ct.contains("mpegurl") || ct.contains("m3u") ||
                        url.substringBefore('?').lowercase().let { it.endsWith(".m3u") || it.endsWith(".m3u8") }
                    if (!isPlaylistType) {
                        if (ct.contains("mp2t") || ct.contains("mpegts") || ct.contains("x-flv")) {
                            return FetchOutcome.DIRECT_LIVE_STREAM
                        }
                        if (ct.startsWith("video/") || ct.startsWith("audio/")) {
                            return if (body.contentLength() <= 0L) FetchOutcome.DIRECT_LIVE_STREAM else FetchOutcome.DIRECT_VIDEO
                        }
                    }
                    body.byteStream().use { i ->
                        // Sniff initial bytes before downloading to avoid hanging on infinite raw TS/octet-stream live feeds.
                        val probe = ByteArray(4096)
                        var read = 0
                        while (read < 1024) {
                            val n = i.read(probe, read, probe.size - read)
                            if (n <= 0) break
                            read += n
                        }
                        if (!isPlaylistType) {
                            val sniffed = sniffMediaOutcome(probe, read)
                            if (sniffed != null) return sniffed
                        }
                        copyCounting(i, out, probe, read, onDownload)
                    }
                    finished = true
                    }
                }
                if (doRedirect) continue
                if (doNextAgent) break
                if (finished) return FetchOutcome.PLAYLIST_FILE
            }
            if (!retryNext) break
        }
        throw ImportException(
            if (lastCode == 429) "السيرفر مشغول أو يحد الطلبات حاليًا (429)، حاول مرة أخرى بعد قليل"
            else "السيرفر رفض الطلب (رمز $lastCode). قد يكون الرابط منتهيًا أو محجوبًا في بلدك"
        )
    }

    suspend fun saveChannelOrder(pid: Long, orderedBaseNames: List<String>) = withContext(Dispatchers.IO) {
        db.withTransaction {
            orderedBaseNames.forEachIndexed { idx, baseName ->
                dao.updateGroupSortOrder(pid, baseName, idx + 1)
            }
        }
    }

    suspend fun deleteChannelGroup(pid: Long, baseName: String) = withContext(Dispatchers.IO) {
        db.withTransaction {
            dao.deleteChannelGroup(pid, baseName)
            val remaining = dao.countChannels(pid)
            dao.updatePlaylistCount(pid, remaining)
        }
    }

    suspend fun resetSortOrder(pid: Long) = withContext(Dispatchers.IO) {
        dao.resetSortOrder(pid)
    }

    suspend fun rename(p: Playlist, newName: String) = dao.updatePlaylist(p.copy(name = newName))
    suspend fun delete(id: Long) = dao.deletePlaylist(id)

    suspend fun toggleFavorite(url: String, name: String, logo: String?, group: String, isFav: Boolean) {
        if (isFav) dao.removeFavorite(url)
        else dao.addFavorite(Favorite(url, name, logo, group, System.currentTimeMillis()))
    }

    // ---- backup / restore ----
    class Restored(val pending: List<Triple<String, String, Boolean>>, val orders: Map<String, List<String>>, val activeSource: String)

    /**
     * Full backup (version 2): settings, playlists (with their manual channel order), favorites,
     * watch history, saved playback positions and the last-played item.
     */
    suspend fun exportJson(settings: Settings, history: List<HistItem>): String = withContext(Dispatchers.IO) {
        val o = JSONObject().put("version", 2).put("app", "IPTV").put("createdAt", System.currentTimeMillis())
        val all = dao.playlistsOnce()
        val activeSrc = all.firstOrNull { it.id == settings.activePlaylist }?.source ?: ""
        o.put("settings", JSONObject()
            .put("theme", settings.theme).put("mode", settings.mode).put("maxHeight", settings.maxHeight)
            .put("autoUpdate", settings.autoUpdate).put("pin", settings.pin)
            .put("mirror", settings.mirror).put("flip", settings.flip).put("lockRotation", settings.lockRotation).put("sortAlpha", settings.sortAlpha).put("useDoh", settings.useDoh)
            .put("activePlaylistSource", activeSrc)
            .put("lastUrl", settings.lastUrl).put("lastName", settings.lastName).put("lastLogo", settings.lastLogo))
        val pls = JSONArray()
        all.forEach {
            val order = JSONArray(dao.orderedBaseNames(it.id))
            pls.put(JSONObject().put("name", it.name).put("source", it.source).put("isFile", it.isFile)
                .put("count", it.count).put("channelOrder", order))
        }
        val favs = JSONArray()
        dao.allFavorites().forEach {
            favs.put(
                JSONObject().put("url", it.url).put("name", it.name)
                    .put("logo", it.logo ?: "").put("group", it.groupTitle).put("at", it.addedAt)
            )
        }
        val hist = JSONArray()
        history.forEach { hist.put(JSONObject().put("url", it.url).put("name", it.name).put("logo", it.logo ?: "").put("group", it.group)) }
        val resume = JSONObject()
        ctx.getSharedPreferences("resume", Context.MODE_PRIVATE).all.forEach { (k, v) -> if (v is Long) resume.put(k, v) }
        o.put("playlists", pls).put("favorites", favs).put("history", hist).put("resumePositions", resume)
        o.toString(2)
    }

    /**
     * Restores settings, favorites, history and positions immediately. Returns the playlists that
     * still need importing plus the manual channel order for every playlist (keyed by source).
     */
    suspend fun restoreJson(json: String, prefs: Prefs, history: HistoryStore): Restored = withContext(Dispatchers.IO) {
        val o = JSONObject(json)
        val favs = o.optJSONArray("favorites") ?: JSONArray()
        val list = ArrayList<Favorite>()
        for (i in 0 until favs.length()) {
            val f = favs.getJSONObject(i)
            list.add(
                Favorite(
                    url = f.getString("url"),
                    name = f.optString("name", ""),
                    logo = f.optString("logo", "").ifBlank { null },
                    groupTitle = f.optString("group", ""),
                    addedAt = f.optLong("at", System.currentTimeMillis()),
                )
            )
        }
        dao.addFavorites(list)

        o.optJSONObject("settings")?.let { st ->
            if (st.has("theme")) prefs.setTheme(st.getInt("theme"))
            if (st.has("mode")) prefs.setMode(st.getInt("mode"))
            if (st.has("maxHeight")) prefs.setMaxHeight(st.getInt("maxHeight"))
            if (st.has("autoUpdate")) prefs.setAutoUpdate(st.getBoolean("autoUpdate"))
            if (st.has("pin")) prefs.setPin(st.getString("pin"))
            if (st.has("mirror")) prefs.setMirror(st.getBoolean("mirror"))
            if (st.has("flip")) prefs.setFlip(st.getBoolean("flip"))
            if (st.has("sortAlpha")) prefs.setSortAlpha(st.getBoolean("sortAlpha"))
            if (st.has("useDoh")) prefs.setUseDoh(st.getBoolean("useDoh"))
            if (st.has("lockRotation")) prefs.setLockRotation(st.getBoolean("lockRotation"))
            val lu = st.optString("lastUrl", "")
            if (lu.isNotBlank()) prefs.setLast(lu, st.optString("lastName", ""), st.optString("lastLogo", "").ifBlank { null })
        }
        o.optJSONArray("history")?.let { h ->
            history.replaceAll((0 until h.length()).map {
                val x = h.getJSONObject(it)
                HistItem(x.getString("url"), x.optString("name"), x.optString("logo").ifBlank { null }, x.optString("group"))
            })
        }
        o.optJSONObject("resumePositions")?.let { r ->
            val ed = ctx.getSharedPreferences("resume", Context.MODE_PRIVATE).edit()
            r.keys().forEach { k -> ed.putLong(k, r.getLong(k)) }
            ed.apply()
        }

        val have = dao.playlistsOnce().map { it.source }.toSet()
        val pls = o.optJSONArray("playlists") ?: JSONArray()
        val out = ArrayList<Triple<String, String, Boolean>>()
        val orders = HashMap<String, List<String>>()
        for (i in 0 until pls.length()) {
            val p = pls.getJSONObject(i)
            val src = p.getString("source")
            val ord = p.optJSONArray("channelOrder")
            if (ord != null && ord.length() > 0) orders[src] = (0 until ord.length()).map { ord.getString(it) }
            if (src !in have) out.add(Triple(p.optString("name", "قائمة"), src, p.optBoolean("isFile", false)))
        }
        Restored(out, orders, o.optJSONObject("settings")?.optString("activePlaylistSource", "") ?: "")
    }
}
