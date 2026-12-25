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

    private val LEADING_NUMBER = Regex("""^(?:#|ch\.?|channel\s*)?\d{1,5}\s*[\-|:/•–—\.)]+\s*(?=\S)""", RegexOption.IGNORE_CASE)
    private val PURE_NUMBER_OR_PUNCT = Regex("""^[\d\s\-|:/•–—_.#]+$""")
    private val MULTI_SPACE = Regex("""\s+""")
    private val EDGE_SEP = Regex("""^[\s\-|:/•–—_]+|[\s\-|:/•–—_]+$""")

    private val QUALITY_EXTRACT = Regex(
        """(?i)(?:^|[\s\(\[\{\-|:/•–—])(4K|UHD|Full\s*HD|FHD|HD|SD|LOW|HEVC|H\.?265|1080p|720p|480p|360p|50\s*FPS|60\s*FPS|VIP|Backup|احتياطي)(?=$|[\s\)\]\}\-|:/•–—])"""
    )

    /** Removes noisy leading channel numbers/separators (e.g. "01 - MBC 1" -> "MBC 1") while keeping real names like "MBC 1". */
    fun cleanDisplayName(raw: String): String {
        val trimmed = MULTI_SPACE.replace(raw.trim(), " ")
        if (trimmed.isEmpty()) return ""
        val stripped = LEADING_NUMBER.replace(trimmed, "").trim()
        val cleaned = EDGE_SEP.replace(stripped, "").trim()
        return cleaned.ifBlank { trimmed }
    }

    /** Returns true when a name is only digits/punctuation (e.g. "1001" or "02 - ") rather than a readable channel name. */
    fun isMostlyNumeric(raw: String?): Boolean {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return true
        return PURE_NUMBER_OR_PUNCT.matches(s)
    }

    /**
     * Returns a clear channel name for display in lists/favorites.
     * Strips noisy leading numbers ("01 - MBC 1" -> "MBC 1"). If the saved name itself is just a
     * number (e.g. "1", "2"), falls back to a readable name from the stream URL when available.
     */
    private val GENERIC_SEGMENTS = setOf(
        "playlist", "index", "master", "live", "stream", "streams", "video", "audio",
        "media", "hls", "dash", "chunklist", "manifest", "mono", "tracks", "out", "v1",
        "hd", "sd", "fhd", "uhd", "tv", "channel", "channels", "api", "cdn", "edge",
        "play", "watch", "get", "player", "content", "origin", "pub", "public", "app",
    )

    private val HOST_LIKE = Regex("""^[a-z0-9-]+(\.[a-z0-9-]+)+$""", RegexOption.IGNORE_CASE)
    private val TOKEN_SUFFIX = Regex("""[-_][A-Za-z0-9]{10,}$""")
    private val SHORT_HEX_OR_HASH = Regex("""^[a-f0-9]{12,}$""", RegexOption.IGNORE_CASE)

    fun isHostnameLike(raw: String?): Boolean {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty() || s.contains(' ')) return false
        return HOST_LIKE.matches(s)
    }

    /**
     * Derives a clean, readable channel name from a stream URL instead of a raw CDN hostname
     * (e.g. "https://rotana.hibridcdn.net/rotananet/cinemamasr_net-7Y83PP5adWixDF93/playlist.m3u8"
     *  -> "cinemamasr" / "Cinamamasr").
     */
    fun suggestNameFromUrl(rawUrl: String): String? {
        val clean = rawUrl.substringBefore('|').trim()
        val parsed = runCatching { URL(clean) }.getOrNull() ?: return null
        val pathParts = parsed.path
            .split('/')
            .map { seg ->
                runCatching { java.net.URLDecoder.decode(seg, "UTF-8") }.getOrDefault(seg)
                    .substringBeforeLast('.')
                    .trim()
            }
            .filter { it.isNotBlank() }

        for (seg in pathParts.asReversed()) {
            val noToken = TOKEN_SUFFIX.replace(seg, "")
            val stripped = noToken
                .replace(Regex("_(?:net|tv|hd|fhd|sd|live|stream|hls|ar|en|org|com)$", RegexOption.IGNORE_CASE), "")
                .replace(Regex("^(?:live|ch|channel)[-_]", RegexOption.IGNORE_CASE), "")
                .replace('_', ' ')
                .replace('-', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
            val low = stripped.lowercase()
            if (stripped.isBlank() || isMostlyNumeric(stripped)) continue
            if (low in GENERIC_SEGMENTS || low.startsWith("tracks ")) continue
            if (SHORT_HEX_OR_HASH.matches(seg)) continue
            if (stripped.length >= 2) {
                return stripped.split(' ').joinToString(" ") { w ->
                    if (w.length <= 3 && w.all { it.isLetter() }) w.uppercase()
                    else w.replaceFirstChar { it.uppercaseChar() }
                }
            }
        }
        return parsed.host.removePrefix("www.").takeIf { it.isNotBlank() }
    }

    fun displayName(raw: String, url: String? = null): String {
        val cleaned = cleanDisplayName(raw)
        if (!isMostlyNumeric(cleaned) && !isHostnameLike(cleaned)) return cleaned
        if (!url.isNullOrBlank()) {
            val suggested = suggestNameFromUrl(url)
            if (!suggested.isNullOrBlank() && !isHostnameLike(suggested)) {
                return suggested
            }
        }
        return cleaned.ifBlank { raw.trim() }
    }

    fun baseName(raw: String): String {
        val trimmed = cleanDisplayName(raw)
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
            path.endsWith(".mp3") -> "MP3"
            path.endsWith(".aac") || path.endsWith(".m4a") -> "AAC"
            path.endsWith(".ogg") || path.endsWith(".opus") -> "OGG"
            path.endsWith(".flac") -> "FLAC"
            path.endsWith(".wav") -> "WAV"
            full.startsWith("rtmp://") || full.startsWith("rtmps://") -> "RTMP"
            full.startsWith("rtsp://") || full.startsWith("rtsps://") -> "RTSP"
            full.startsWith("icy://") || full.startsWith("icecast://") || full.startsWith("shout://") -> "RADIO"
            full.startsWith("https://") -> "HTTPS"
            full.startsWith("http://") -> "HTTP"
            else -> "STREAM"
        }
    }
}
