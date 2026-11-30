package com.iptv.player.data

import java.net.URL

/**
 * Normalizes IPTV channel names so multiple servers/qualities of the same channel
 * (e.g. "beIN Sports 1 HD", "beIN Sports 1 FHD", "beIN Sports 1 [Server 2]")
 * group under one clean channel name while preserving distinct channel numbers.
 */
object ChannelNameNormalizer {

    private val BRACKETED_META = Regex(
        """[\(\[\{]\s*(?:4k|uhd|fhd|full\s*hd|hd|sd|low|lq|hq|hevc|h\.?265|h\.?264|vip|raw|1080p?|720p?|480p?|360p?|50\s*fps|60\s*fps|backup|bkp|main|alt|احتياطي|بديل|رئيسي|(?:server|srv|sv|link|source|ch|s|سيرفر|مصدر|رابط)\s*#?\d*)\s*[\)\]\}]""",
        RegexOption.IGNORE_CASE,
    )

    private val SERVER_TOKEN = Regex(
        """(?:^|[\s\-|:/•–—]+)(?:server|srv|link|source|backup|bkp|سيرفر|مصدر|رابط|احتياطي|بديل)\s*#?\d*(?=$|[\s\-|:/•–—]+)""",
        RegexOption.IGNORE_CASE,
    )

    private val QUALITY_TOKEN = Regex(
        """(?:^|[\s\-|:/•–—]+)(?:4k|uhd|full\s*hd|fhd|hd|sd|low|lq|hq|hevc|h\.?265|h\.?264|1080p|720p|480p|360p|50\s*fps|60\s*fps|vip|raw)(?=$|[\s\-|:/•–—]+)""",
        RegexOption.IGNORE_CASE,
    )

    private val MULTI_SPACE = Regex("""\s+""")
    private val EDGE_SEP = Regex("""^[\s\-|:/•–—_]+|[\s\-|:/•–—_]+$""")

    private val QUALITY_EXTRACT = Regex(
        """(?i)(?:^|[\s\(\[\{\-|:/•–—])(4K|UHD|Full\s*HD|FHD|HD|SD|LOW|HEVC|H\.?265|1080p|720p|480p|360p|50\s*FPS|60\s*FPS|VIP|Backup|احتياطي)(?=$|[\s\)\]\}\-|:/•–—])"""
    )

    fun baseName(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        var s = trimmed
        s = BRACKETED_META.replace(s, " ")
        s = SERVER_TOKEN.replace(s, " ")
        s = QUALITY_TOKEN.replace(s, " ")
        s = EDGE_SEP.replace(s, "")
        s = MULTI_SPACE.replace(s, " ").trim()
        return s.ifBlank { trimmed }
    }

    fun extractQualityTag(raw: String): String? {
        val m = QUALITY_EXTRACT.find(raw) ?: return null
        val v = m.groupValues[1].trim()
        return when {
            v.equals("backup", ignoreCase = true) || v == "احتياطي" -> "احتياطي"
            v.equals("full hd", ignoreCase = true) -> "FHD"
            else -> v.uppercase().replace(" ", "")
        }
    }

    fun extractHost(url: String): String {
        val clean = url.substringBefore('|').trim()
        return runCatching {
            URL(clean).host.removePrefix("www.").ifBlank { "سيرفر مباشر" }
        }.getOrElse {
            if (clean.startsWith("content://")) "ملف محلي" else "سيرفر مباشر"
        }
    }

    fun extractFormatTag(url: String): String {
        val full = url.substringBefore('|').lowercase()
        val path = full.substringBefore('?')
        val query = full.substringAfter('?', "")
        return when {
            path.endsWith(".m3u8") || query.contains("output=m3u8") || query.contains("output=hls") -> "HLS"
            path.endsWith(".mpd") -> "DASH"
            path.endsWith(".ism") || path.endsWith(".isml") || path.contains("/manifest") -> "SS"
            path.endsWith(".ts") || path.endsWith(".m2ts") || query.contains(".ts.") || query.contains("output=ts") || query.contains("output=mpegts") -> "TS"
            path.endsWith(".mp4") -> "MP4"
            path.endsWith(".mkv") -> "MKV"
            path.endsWith(".flv") -> "FLV"
            full.startsWith("rtmp://") || full.startsWith("rtmps://") -> "RTMP"
            full.startsWith("rtsp://") -> "RTSP"
            full.startsWith("https://") -> "HTTPS"
            full.startsWith("http://") -> "HTTP"
            else -> "STREAM"
        }
    }
}
