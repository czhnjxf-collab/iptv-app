package com.iptv.player.data

import java.io.BufferedReader
import java.net.URL

data class Parsed(
    val name: String,
    val url: String,
    val logo: String?,
    val group: String,
    val kind: Int,
)

/** Streaming M3U parser: never holds the whole file in memory, emits batches. */
object M3uParser {
    private val ATTR = Regex("""([A-Za-z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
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
        var logo: String? = null
        var group: String? = null
        var extGrp: String? = null
        var vlcUa: String? = null
        var vlcRef: String? = null

        while (true) {
            val raw = reader.readLine() ?: break
            val line = raw.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) continue

            if (line.startsWith("#")) {
                if (line.startsWith("#EXTINF", ignoreCase = true)) {
                    var lastAttrEnd = line.indexOf(':')
                    var gTitle: String? = null
                    var lg: String? = null
                    var tn: String? = null
                    for (m in ATTR.findAll(line)) {
                        lastAttrEnd = m.range.last
                        val value = m.groupValues[2].ifEmpty { m.groupValues[3] }
                        when (m.groupValues[1].lowercase()) {
                            "group-title" -> gTitle = value
                            "tvg-logo" -> lg = value
                            "tvg-name" -> tn = value
                        }
                    }
                    val comma = line.indexOf(',', lastAttrEnd + 1)
                    name = if (comma >= 0) line.substring(comma + 1).trim() else null
                    group = gTitle
                    logo = lg
                    tvgName = tn
                } else if (line.startsWith("#EXTGRP:", ignoreCase = true)) {
                    extGrp = line.substring(8).trim()
                } else if (line.startsWith("#EXTVLCOPT:", ignoreCase = true)) {
                    val opt = line.substring(11).trim()
                    when {
                        opt.startsWith("http-user-agent=", ignoreCase = true) ->
                            vlcUa = opt.substringAfter('=').trim()
                        opt.startsWith("http-referrer=", ignoreCase = true) ->
                            vlcRef = opt.substringAfter('=').trim()
                    }
                }
                continue
            }

            val resolvedUrl = resolveUrl(line, baseUrl) ?: continue
            val finalUrl = if (!resolvedUrl.contains('|') && (vlcUa != null || vlcRef != null)) {
                val headers = buildList {
                    vlcUa?.takeIf { it.isNotBlank() }?.let { add("User-Agent=$it") }
                    vlcRef?.takeIf { it.isNotBlank() }?.let { add("Referer=$it") }
                }
                if (headers.isEmpty()) resolvedUrl else "$resolvedUrl|${headers.joinToString("&")}"
            } else {
                resolvedUrl
            }

            val g = group?.takeIf { it.isNotBlank() }
                ?: extGrp?.takeIf { it.isNotBlank() }
                ?: UNCATEGORIZED
            val n = name?.takeIf { it.isNotBlank() }
                ?: tvgName?.takeIf { it.isNotBlank() }
                ?: resolvedUrl.substringBefore('|').substringAfterLast('/').substringBefore('?').ifBlank { resolvedUrl }

            batch.add(Parsed(n, finalUrl, normLogo(logo), g, guessKind(resolvedUrl, g)))
            total++
            name = null; tvgName = null; logo = null; group = null; vlcUa = null; vlcRef = null

            if (batch.size >= batchSize) {
                onBatch(batch)
                batch = ArrayList(batchSize)
            }
        }
        if (batch.isNotEmpty()) onBatch(batch)
        return total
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
