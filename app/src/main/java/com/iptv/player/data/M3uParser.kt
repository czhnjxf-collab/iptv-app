package com.iptv.player.data

import java.io.BufferedReader
import java.net.URL
import java.net.URLDecoder
import org.json.JSONObject

data class Parsed(
    val name: String,
    val url: String,
    val logo: String?,
    val group: String,
    val kind: Int,
)

/** Streaming M3U parser: never holds the whole file in memory, emits batches. */
object M3uParser {
    private val ATTR = Regex("""([A-Za-z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""")
    private val PLS_FILE = Regex("""^File(\d+)\s*=\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val PLS_TITLE = Regex("""^Title(\d+)\s*=\s*(.+)$""", RegexOption.IGNORE_CASE)
    private const val UNCATEGORIZED = "غير مصنف"

    suspend fun parse(
        reader: BufferedReader,
        baseUrl: String? = null,
        batchSize: Int = 2000,
        onBatch: suspend (List<Parsed>) -> Unit,
    ): Int {
        var total = 0
        var batch = ArrayList<Parsed>(batchSize)

        var name: String? = null
        var tvgName: String? = null
        var tvgId: String? = null
        var logo: String? = null
        var group: String? = null
        var extGrp: String? = null
        val pendingHeaders = LinkedHashMap<String, String>()
        val plsFiles = LinkedHashMap<String, String>()
        val plsTitles = HashMap<String, String>()

        while (true) {
            val raw = reader.readLine() ?: break
            val line = raw.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) continue

            if (line.equals("[playlist]", ignoreCase = true)) continue
            val plsFileMatch = PLS_FILE.matchEntire(line)
            if (plsFileMatch != null) {
                plsFiles[plsFileMatch.groupValues[1]] = plsFileMatch.groupValues[2].trim()
                continue
            }
            val plsTitleMatch = PLS_TITLE.matchEntire(line)
            if (plsTitleMatch != null) {
                plsTitles[plsTitleMatch.groupValues[1]] = plsTitleMatch.groupValues[2].trim()
                continue
            }

            if (line.startsWith("#")) {
                if (line.startsWith("#EXTINF", ignoreCase = true)) {
                    var lastAttrEnd = line.indexOf(':')
                    var gTitle: String? = null
                    var lg: String? = null
                    var tn: String? = null
                    var tid: String? = null
                    for (m in ATTR.findAll(line)) {
                        lastAttrEnd = m.range.last
                        val value = m.groupValues[2].ifEmpty { m.groupValues[3] }.ifEmpty { m.groupValues[4] }
                        when (m.groupValues[1].lowercase()) {
                            "group-title" -> gTitle = value
                            "tvg-logo" -> lg = value
                            "tvg-name" -> tn = value
                            "tvg-id" -> tid = value
                        }
                    }
                    val comma = line.indexOf(',', lastAttrEnd + 1)
                    name = if (comma >= 0) line.substring(comma + 1).trim() else null
                    group = gTitle
                    logo = lg
                    tvgName = tn
                    tvgId = tid
                } else if (line.startsWith("#EXTGRP:", ignoreCase = true)) {
                    extGrp = line.substring(8).trim()
                } else if (line.startsWith("#EXTVLCOPT:", ignoreCase = true)) {
                    val opt = line.substring(11).trim()
                    when {
                        opt.startsWith("http-user-agent=", ignoreCase = true) ->
                            opt.substringAfter('=').trim().trim('"').takeIf { it.isNotBlank() }?.let { pendingHeaders["User-Agent"] = it }
                        opt.startsWith("http-referrer=", ignoreCase = true) || opt.startsWith("http-referer=", ignoreCase = true) ->
                            opt.substringAfter('=').trim().trim('"').takeIf { it.isNotBlank() }?.let { pendingHeaders["Referer"] = it }
                        opt.startsWith("http-origin=", ignoreCase = true) ->
                            opt.substringAfter('=').trim().trim('"').takeIf { it.isNotBlank() }?.let { pendingHeaders["Origin"] = it }
                        opt.startsWith("http-cookie=", ignoreCase = true) ->
                            opt.substringAfter('=').trim().trim('"').takeIf { it.isNotBlank() }?.let { pendingHeaders["Cookie"] = it }
                    }
                } else if (line.startsWith("#EXTHTTP:", ignoreCase = true)) {
                    val rawJson = line.substring(9).trim()
                    runCatching {
                        val obj = JSONObject(rawJson)
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = obj.optString(k).trim()
                            if (v.isNotBlank()) pendingHeaders[k] = v
                        }
                    }
                }
                continue
            }

            val resolvedUrl = resolveUrl(line, baseUrl) ?: continue
            val finalUrl = if (!resolvedUrl.contains('|') && pendingHeaders.isNotEmpty()) {
                val headers = pendingHeaders.entries.joinToString("&") { "${it.key}=${it.value}" }
                "$resolvedUrl|$headers"
            } else {
                resolvedUrl
            }

            val g = group?.takeIf { it.isNotBlank() }
                ?: extGrp?.takeIf { it.isNotBlank() }
                ?: UNCATEGORIZED
            val n = pickDisplayName(name, tvgName, tvgId, resolvedUrl)

            batch.add(Parsed(n, finalUrl, normLogo(logo), g, guessKind(resolvedUrl, g)))
            total++
            name = null; tvgName = null; tvgId = null; logo = null; group = null; pendingHeaders.clear()

            if (batch.size >= batchSize) {
                onBatch(batch)
                batch = ArrayList(batchSize)
            }
        }
        if (plsFiles.isNotEmpty()) {
            for ((idx, rawUrl) in plsFiles) {
                val resolved = resolveUrl(rawUrl, baseUrl) ?: continue
                val n = pickDisplayName(plsTitles[idx], null, null, resolved)
                batch.add(Parsed(n, resolved, null, "قائمة مستوردة", guessKind(resolved, "")))
                total++
                if (batch.size >= batchSize) {
                    onBatch(batch)
                    batch = ArrayList(batchSize)
                }
            }
        }
        if (batch.isNotEmpty()) onBatch(batch)
        return total
    }

    /**
     * Picks the clearest human-readable channel name like VLC does:
     * prefers descriptive tvg-name over purely numeric/code names, cleans noisy leading list numbers,
     * and falls back cleanly to tvg-id or URL-decoded filename.
     */
    private fun pickDisplayName(rawName: String?, tvgName: String?, tvgId: String?, resolvedUrl: String): String {
        val cleanRaw = rawName?.trim()?.takeIf { it.isNotBlank() }?.let { ChannelNameNormalizer.cleanDisplayName(it) }
        val cleanTvg = tvgName?.trim()?.takeIf { it.isNotBlank() }?.let { ChannelNameNormalizer.cleanDisplayName(it) }

        val readable = when {
            !cleanTvg.isNullOrBlank() && (cleanRaw.isNullOrBlank() || ChannelNameNormalizer.isMostlyNumeric(cleanRaw)) -> cleanTvg
            !cleanRaw.isNullOrBlank() && !ChannelNameNormalizer.isMostlyNumeric(cleanRaw) -> cleanRaw
            !cleanTvg.isNullOrBlank() && !ChannelNameNormalizer.isMostlyNumeric(cleanTvg) -> cleanTvg
            else -> null
        }
        if (!readable.isNullOrBlank()) return readable

        val fromId = tvgId?.trim()
            ?.takeIf { it.isNotBlank() && !ChannelNameNormalizer.isMostlyNumeric(it) }
            ?.replace(Regex("\\.[a-z]{2,3}$", RegexOption.IGNORE_CASE), "")
            ?.replace('_', ' ')
            ?.trim()
        if (!fromId.isNullOrBlank()) return fromId

        val fromUrl = resolvedUrl.substringBefore('|').substringAfterLast('/').substringBefore('?').substringBeforeLast('.')
        val decoded = runCatching { URLDecoder.decode(fromUrl, "UTF-8") }.getOrDefault(fromUrl)
            .replace('_', ' ').replace('-', ' ').trim()
        if (decoded.isNotBlank() && !ChannelNameNormalizer.isMostlyNumeric(decoded)) return decoded

        return cleanTvg?.takeIf { it.isNotBlank() }
            ?: cleanRaw?.takeIf { it.isNotBlank() }
            ?: decoded.ifBlank { resolvedUrl }
    }

    /** Accepts http(s) and protocol-relative logo URLs; anything else (data:, relative paths) is dropped. */
    fun normLogo(raw: String?): String? {
        val v = raw?.trim()?.replace("&amp;", "&") ?: return null
        return when {
            v.startsWith("http://", true) || v.startsWith("https://", true) -> v
            v.startsWith("//") -> "https:$v"
            else -> null
        }
    }

    private fun resolveUrl(line: String, baseUrl: String?): String? {
        if (line.startsWith("//")) return "https:$line"
        if (line.contains("://")) return line
        if (baseUrl != null && !line.startsWith("#")) {
            return runCatching { URL(URL(baseUrl), line).toString() }.getOrNull()
        }
        return null
    }

    private fun guessKind(url: String, group: String): Int {
        val u = url.substringBefore('|').lowercase()
        if (u.contains("/series/")) return 2
        if (u.contains("/movie/")) return 1
        val ext = u.substringBefore('?').substringAfterLast('.', "")
        if (ext in setOf("mp4", "mkv", "avi", "mov", "webm", "m4v", "flv", "wmv", "3gp")) return 1
        val g = group.lowercase()
        if (g.contains("series") || g.contains("مسلسل")) return 2
        if (g.contains("vod") || g.contains("movie") || g.contains("film") ||
            g.contains("أفلام") || g.contains("افلام") || g.contains("فيلم")
        ) return 1
        return 0
    }
}
