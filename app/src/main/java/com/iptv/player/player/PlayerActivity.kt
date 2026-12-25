package com.iptv.player.player

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.iptv.player.data.DohClient
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.ts.AdtsExtractor
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.iptv.player.IptvApp
import com.iptv.player.data.Favorite
import com.iptv.player.data.Repo
import com.iptv.player.ui.IptvTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    companion object {
        private val USER_AGENTS = listOf(
            "VLC/3.0.18 LibVLC/3.0.18",
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36",
            "Lavf/60.3.100",
            "IPTVSmartersPro",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
            "okhttp/4.12.0",
        )

        /** Format fallback sequence covering TV & radio streams on extensionless/tokenized URLs. */
        private val MIME_PROBES = listOf<String?>(
            null,                           // Auto-detect via tuned DefaultExtractorsFactory
            MimeTypes.VIDEO_MP2T,           // Raw MPEG-TS (Xtream / tokenized live streams)
            MimeTypes.APPLICATION_M3U8,     // HLS
            MimeTypes.APPLICATION_MPD,      // DASH
            MimeTypes.APPLICATION_SS,       // SmoothStreaming
            MimeTypes.VIDEO_FLV,            // FLV live streams
            MimeTypes.AUDIO_MPEG,           // Radio MP3 / Icecast / Shoutcast
            MimeTypes.AUDIO_AAC,            // Radio AAC / ADTS
            MimeTypes.AUDIO_OGG,            // Radio OGG / Opus
        )

        fun start(
            ctx: Context, url: String, name: String, logo: String?,
            scope: Int = 0, playlistId: Long = -1, kind: Int = -1, group: String = "", channelId: Long = -1, num: Int = 0,
        ) {
            ctx.startActivity(
                Intent(ctx, PlayerActivity::class.java)
                    .putExtra("url", url).putExtra("name", name).putExtra("logo", logo ?: "")
                    .putExtra("scope", scope).putExtra("pid", playlistId).putExtra("kind", kind)
                    .putExtra("group", group).putExtra("cid", channelId).putExtra("num", num)
            )
        }
    }

    private class Track(val label: String, val group: Tracks.Group, val index: Int)

    private class Quality(val height: Int, val group: Tracks.Group, val index: Int, val bitrate: Int)

    private lateinit var exo: ExoPlayer
    private lateinit var httpFactory: OkHttpDataSource.Factory
    private val app get() = application as IptvApp
    private val dao get() = app.db.dao()

    // navigation scope: 0 single, 1 playlist (neighbors by id), 2 favorites list
    private var scopeType = 0
    private var pid = -1L
    private var kindF = -1
    private var grp = ""
    private var curId = -1L
    private var chNum by mutableIntStateOf(0)
    private var mirror by mutableStateOf(false)
    private var lockRot by mutableStateOf(true)
    private var flip by mutableStateOf(false)
    private var favList: List<Favorite> = emptyList()
    private var favIdx = -1

    private var maxHeightCap = 720
    private var attempt = 0
    private var uaIndex = 0
    private var mimeProbeIndex = 0
    private var retryJob: Job? = null
    private var wasPlaying = true

    // UI state
    private var chTitle by mutableStateOf("")
    private var curUrl by mutableStateOf("")
    private var curLogo: String? = null
    private var curGroup: String = ""
    private var buffering by mutableStateOf(true)
    private var playing by mutableStateOf(false)
    private var retryMsg by mutableStateOf<String?>(null)
    private var failed by mutableStateOf(false)
    private var hasPrev by mutableStateOf(false)
    private var hasNext by mutableStateOf(false)
    private var qualities by mutableStateOf<List<Quality>>(emptyList())
    private var selectedH by mutableIntStateOf(-1)
    private var videoLabel by mutableStateOf("")
    private var audioTracks by mutableStateOf<List<Track>>(emptyList())
    private var textTracks by mutableStateOf<List<Track>>(emptyList())
    private var selAudio by mutableIntStateOf(0)
    private var selText by mutableIntStateOf(-1)
    private var speed by mutableFloatStateOf(1f)
    private var sleepMin by mutableIntStateOf(0)
    private var sleepJob: Job? = null
    private var resumeFrom = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val url = intent.getStringExtra("url") ?: run { finish(); return }
        scopeType = intent.getIntExtra("scope", 0)
        pid = intent.getLongExtra("pid", -1)
        kindF = intent.getIntExtra("kind", -1)
        grp = intent.getStringExtra("group") ?: ""
        curId = intent.getLongExtra("cid", -1)

        // Nothing blocks the main thread: settings load on DataStore's IO thread, then the player starts.
        lifecycleScope.launch {
            val settings = app.prefs.flow.first()
            maxHeightCap = settings.maxHeight
            DohClient.enabled = settings.useDoh
            mirror = settings.mirror
            flip = settings.flip
            lockRot = settings.lockRotation
            applyOrientation()

            exo = buildPlayer()
            registerNetworkWatcher()

            setContent {
                IptvTheme(settings.theme, dark = true, rtl = false) { PlayerScreen() }
            }

            if (scopeType == 2) {
                favList = dao.allFavorites()
                favIdx = favList.indexOfFirst { it.url == url }
            }
            play(url, intent.getStringExtra("name") ?: "", intent.getStringExtra("logo")?.ifBlank { null }, "", intent.getIntExtra("num", 0))
        }
    }

    // ───────────── player setup ─────────────

    private fun buildPlayer(): ExoPlayer {
        httpFactory = OkHttpDataSource.Factory(DohClient.client)
            .setUserAgent(USER_AGENTS[0])

        // DefaultDataSource delegates http/https to httpFactory and handles content:// and file:// local videos.
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)

        // Tuned extractors for raw IPTV MPEG-TS (tokenized/extensionless streams), H.264/HEVC, AC3/EAC3/DTS/MP2/AAC.
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setAdtsExtractorFlags(AdtsExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING)
            .setMp3ExtractorFlags(Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS or
                    DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS
            )
            .setTsExtractorTimestampSearchBytes(1500 * TsExtractor.TS_PACKET_SIZE)

        val sourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(3))

        // Small buffers: smooth on 2GB RAM devices but still enough to ride out network hiccups.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(12_000, 30_000, 1_000, 3_500)
            .setTargetBufferBytes(10 * 1024 * 1024)
            .setBackBuffer(0, false)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()

        // Hardware decoders first + Jellyfin FFmpeg software fallback for all audio/video codecs (AC3, EAC3, DTS, MP2, FLAC, Opus, HEVC, MPEG2, etc.).
        val renderers = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        val p = ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(sourceFactory)
            .setLoadControl(loadControl)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .build()

        p.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        )
        p.trackSelectionParameters = applyCap(p.trackSelectionParameters.buildUpon())
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()

        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    attempt = 0; retryMsg = null; failed = false
                    if (resumeFrom > 0) {
                        if (isVod()) exo.seekTo(resumeFrom)
                        resumeFrom = 0
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }

            override fun onPlayerError(error: PlaybackException) {
                val clean = curUrl.substringBefore('|')
                val isLocal = clean.startsWith("content://", true) || clean.startsWith("file://", true)
                val isContainerError =
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                        error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                        error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
                        error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED
                if (!isLocal && isContainerError) {
                    mimeProbeIndex = (mimeProbeIndex + 1) % MIME_PROBES.size
                    if (mimeProbeIndex == 0) {
                        uaIndex = (uaIndex + 1) % USER_AGENTS.size
                    }
                } else if (!isLocal) {
                    uaIndex = (uaIndex + 1) % USER_AGENTS.size
                    if (uaIndex == 0) {
                        mimeProbeIndex = (mimeProbeIndex + 1) % MIME_PROBES.size
                    }
                } else {
                    uaIndex = (uaIndex + 1) % USER_AGENTS.size
                }
                scheduleRetry()
            }

            override fun onTracksChanged(tracks: Tracks) { rebuildTracks(tracks) }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoLabel = if (videoSize.height > 0) "${videoSize.height}p" else ""
            }
        })
        return p
    }

    private fun normalizeScheme(url: String): String = when {
        url.startsWith("icy://", true) -> "http://" + url.substring(6)
        url.startsWith("icecast://", true) -> "http://" + url.substring(10)
        url.startsWith("shout://", true) -> "http://" + url.substring(8)
        url.startsWith("mmsh://", true) -> "http://" + url.substring(7)
        else -> url
    }

    private fun parseStreamUrl(raw: String): Pair<String, Map<String, String>> {
        val clean = raw.trim()
        val pipeIdx = clean.indexOf('|')
        if (pipeIdx < 0) return normalizeScheme(clean) to emptyMap()
        val baseUrl = normalizeScheme(clean.substring(0, pipeIdx).trim())
        val params = clean.substring(pipeIdx + 1)
        val headers = LinkedHashMap<String, String>()
        for (part in params.split('&')) {
            val eq = part.indexOf('=')
            if (eq <= 0) continue
            val k = Uri.decode(part.substring(0, eq).trim())
            val v = Uri.decode(part.substring(eq + 1).trim())
            if (k.isBlank() || v.isBlank()) continue
            when (k.lowercase()) {
                "user-agent", "user_agent", "ua" -> headers["User-Agent"] = v
                "referer", "referrer" -> headers["Referer"] = v
                "origin" -> headers["Origin"] = v
                "cookie" -> headers["Cookie"] = v
                "authorization" -> headers["Authorization"] = v
                else -> headers[k] = v
            }
        }
        return baseUrl to headers
    }

    private fun detectMimeHint(cleanUrl: String): String? {
        val low = cleanUrl.lowercase()
        val path = low.substringBefore('?')
        val query = low.substringAfter('?', "")
        return when {
            path.endsWith(".m3u8") || path.endsWith(".m3u") ||
                query.contains("output=m3u8") || query.contains("output=hls") -> MimeTypes.APPLICATION_M3U8
            path.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
            path.endsWith(".ism") || path.endsWith(".isml") || path.contains("/manifest") -> MimeTypes.APPLICATION_SS
            path.endsWith(".ts") || path.endsWith(".m2ts") || path.endsWith(".mts") ||
                query.contains("output=ts") || query.contains("output=mpegts") -> MimeTypes.VIDEO_MP2T
            path.endsWith(".flv") -> MimeTypes.VIDEO_FLV
            path.endsWith(".mp3") -> MimeTypes.AUDIO_MPEG
            path.endsWith(".aac") || path.endsWith(".m4a") -> MimeTypes.AUDIO_AAC
            path.endsWith(".ogg") || path.endsWith(".opus") -> MimeTypes.AUDIO_OGG
            else -> null
        }
    }

    private fun buildMediaItem(rawUrl: String): MediaItem {
        val (cleanUrl, headers) = parseStreamUrl(rawUrl)
        val customUa = headers["User-Agent"]
        httpFactory.setUserAgent(customUa ?: USER_AGENTS[uaIndex % USER_AGENTS.size])
        val extraHeaders = HashMap<String, String>()
        extraHeaders["Accept"] = "*/*"
        for ((k, v) in headers) {
            if (!k.equals("User-Agent", ignoreCase = true)) extraHeaders[k] = v
        }
        httpFactory.setDefaultRequestProperties(extraHeaders)

        val isLocal = cleanUrl.startsWith("content://", true) || cleanUrl.startsWith("file://", true)
        val builder = MediaItem.Builder().setUri(cleanUrl)
        if (!isLocal) {
            val probedMime = MIME_PROBES[mimeProbeIndex % MIME_PROBES.size]
            val mime = probedMime ?: detectMimeHint(cleanUrl)
            if (mime != null) builder.setMimeType(mime)
        }
        return builder.build()
    }

    private fun applyCap(b: TrackSelectionParameters.Builder): TrackSelectionParameters.Builder {
        return if (maxHeightCap > 0) {
            b.setMaxVideoSize((maxHeightCap * 16 / 9) + 2, maxHeightCap)
        } else {
            b.setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
        }
    }

    private fun trackLabel(f: androidx.media3.common.Format, i: Int): String {
        val lang = f.language?.takeIf { it != "und" }
            ?.let { java.util.Locale(it).getDisplayLanguage(java.util.Locale("ar")) }
            ?.takeIf { it.isNotBlank() }
        val base = f.label ?: lang ?: "مسار ${i + 1}"
        val codec = f.sampleMimeType?.substringAfter('/')?.uppercase()?.takeIf { it.isNotBlank() }
        val ch = when (f.channelCount) {
            6 -> "5.1"
            8 -> "7.1"
            else -> null
        }
        val extra = listOfNotNull(codec, ch).joinToString(" ")
        return if (extra.isNotEmpty() && !base.contains(extra, ignoreCase = true)) "$base · $extra" else base
    }

    private fun rebuildTracks(t: Tracks) {
        val list = ArrayList<Quality>()
        val a = ArrayList<Track>()
        val s = ArrayList<Track>()
        for (g in t.groups) {
            for (i in 0 until g.length) {
                if (!g.isTrackSupported(i)) continue
                val f = g.getTrackFormat(i)
                when (g.type) {
                    C.TRACK_TYPE_VIDEO -> if (f.height > 0) list.add(Quality(f.height, g, i, f.bitrate))
                    C.TRACK_TYPE_AUDIO -> a.add(Track(trackLabel(f, a.size), g, i))
                    C.TRACK_TYPE_TEXT -> s.add(Track(trackLabel(f, s.size), g, i))
                }
            }
        }
        qualities = list.groupBy { it.height }
            .map { e -> e.value.maxByOrNull { it.bitrate }!! }
            .sortedByDescending { it.height }
        audioTracks = a
        textTracks = s
        selAudio = a.indexOfFirst { it.group.isTrackSelected(it.index) }.coerceAtLeast(0)
        selText = s.indexOfFirst { it.group.isTrackSelected(it.index) }
    }

    private fun isVod(): Boolean = exo.duration != C.TIME_UNSET && !exo.isCurrentMediaItemLive

    private fun selectAudio(i: Int) {
        val t = audioTracks.getOrNull(i) ?: return
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(t.group.mediaTrackGroup, listOf(t.index))).build()
        selAudio = i
    }

    private fun selectText(i: Int) {
        val b = exo.trackSelectionParameters.buildUpon()
        if (i < 0) {
            b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val t = textTracks.getOrNull(i) ?: return
            b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(t.group.mediaTrackGroup, listOf(t.index)))
        }
        exo.trackSelectionParameters = b.build()
        selText = i
    }

    /** Locked: one fixed landscape side, never follows the sensor. Unlocked: either landscape side. */
    private fun applyOrientation() {
        requestedOrientation = if (lockRot) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    private fun changeLockRot(v: Boolean) {
        lockRot = v
        applyOrientation()
        lifecycleScope.launch { app.prefs.setLockRotation(v) }
    }

    private fun changeMirror(v: Boolean) {
        mirror = v
        lifecycleScope.launch { app.prefs.setMirror(v) }
    }

    private fun changeFlip(v: Boolean) {
        flip = v
        lifecycleScope.launch { app.prefs.setFlip(v) }
    }

    private fun changeSpeed(v: Float) {
        exo.setPlaybackSpeed(v)
        speed = v
    }

    private fun setSleep(min: Int) {
        sleepJob?.cancel()
        sleepMin = min
        if (min > 0) {
            sleepJob = lifecycleScope.launch {
                delay(min * 60_000L)
                saveProgress()
                exo.pause()
                finish()
            }
        }
    }

    private fun saveProgress() {
        if (!::exo.isInitialized || curUrl.isEmpty()) return
        val d = exo.duration
        if (d == C.TIME_UNSET || exo.isCurrentMediaItemLive || d < 120_000) return
        val p = exo.currentPosition
        val ed = getSharedPreferences("resume", MODE_PRIVATE).edit()
        if (p > 10_000 && p < d - 30_000) ed.putLong(curUrl, p) else ed.remove(curUrl)
        ed.apply()
    }

    private fun selectQuality(q: Quality?) {
        val b = exo.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (q == null) {
            applyCap(b)
            selectedH = -1
        } else {
            b.setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                .setOverrideForType(TrackSelectionOverride(q.group.mediaTrackGroup, listOf(q.index)))
            selectedH = q.height
        }
        exo.trackSelectionParameters = b.build()
    }

    // ───────────── playback control ─────────────

    private fun play(url: String, name: String, logo: String?, group: String, num: Int = 0) {
        saveProgress()
        chNum = num
        retryJob?.cancel()
        attempt = 0; uaIndex = 0; mimeProbeIndex = 0; retryMsg = null; failed = false
        chTitle = name
        curUrl = url
        curLogo = logo
        curGroup = group
        qualities = emptyList()
        audioTracks = emptyList()
        textTracks = emptyList()
        selectedH = -1
        selText = -1
        changeSpeed(1f)
        resumeFrom = getSharedPreferences("resume", MODE_PRIVATE).getLong(url, 0L)
        exo.trackSelectionParameters = applyCap(
            exo.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        ).build()
        app.history.add(url, name, logo, group)
        exo.setMediaItem(buildMediaItem(url))
        exo.prepare()
        exo.playWhenReady = true
        lifecycleScope.launch {
            app.prefs.setLast(url, name, logo)
            refreshNav()
        }
    }

    private fun scheduleRetry() {
        attempt++
        if (attempt > 12) {
            failed = true
            retryMsg = "تعذر تشغيل هذا الفيديو"
            return
        }
        retryMsg = "إعادة الاتصال… ($attempt)"
        retryJob?.cancel()
        retryJob = lifecycleScope.launch {
            delay(minOf(1500L * attempt, 8000L))
            if (!isFinishing) {
                exo.setMediaItem(buildMediaItem(curUrl))
                exo.prepare()
                exo.playWhenReady = true
            }
        }
    }

    private var netCallback: android.net.ConnectivityManager.NetworkCallback? = null

    /** When the network comes back, reconnect immediately instead of waiting for the next backoff step. */
    private fun registerNetworkWatcher() {
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val cb = object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    runOnUiThread {
                        if (!isFinishing && (retryMsg != null || failed)) manualRetry()
                    }
                }
            }
            cm.registerDefaultNetworkCallback(cb)
            netCallback = cb
        } catch (e: Exception) { }
    }

    private fun unregisterNetworkWatcher() {
        try {
            val cb = netCallback ?: return
            (getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).unregisterNetworkCallback(cb)
        } catch (e: Exception) { }
        netCallback = null
    }

    private fun manualRetry() {
        attempt = 0; mimeProbeIndex = 0; failed = false; retryMsg = null
        exo.setMediaItem(buildMediaItem(curUrl))
        exo.prepare()
        exo.playWhenReady = true
    }

    private suspend fun refreshNav() {
        when (scopeType) {
            1 -> {
                hasPrev = dao.prevChannel(pid, kindF, grp, curId) != null
                hasNext = dao.nextChannel(pid, kindF, grp, curId) != null
            }
            2 -> {
                hasPrev = favIdx > 0
                hasNext = favIdx >= 0 && favIdx < favList.size - 1
            }
            else -> { hasPrev = false; hasNext = false }
        }
    }

    private fun go(dir: Int) {
        lifecycleScope.launch {
            when (scopeType) {
                1 -> {
                    val c = if (dir > 0) dao.nextChannel(pid, kindF, grp, curId) else dao.prevChannel(pid, kindF, grp, curId)
                    if (c != null) { curId = c.id; play(c.url, c.name, c.logo, c.groupTitle, c.num) }
                }
                2 -> {
                    val i = favIdx + dir
                    if (i in favList.indices) {
                        favIdx = i
                        val f = favList[i]
                        play(f.url, f.name, f.logo, f.groupTitle)
                    }
                }
            }
        }
    }

    private fun toggleFav(isFav: Boolean) {
        lifecycleScope.launch {
            if (isFav) dao.removeFavorite(curUrl)
            else dao.addFavorite(Favorite(curUrl, chTitle, curLogo, curGroup, System.currentTimeMillis()))
        }
    }

    // ───────────── lifecycle ─────────────

    override fun onStart() {
        super.onStart()
        if (!::exo.isInitialized) return
        if (wasPlaying) {
            if (exo.isCurrentMediaItemLive) exo.seekToDefaultPosition()
            exo.playWhenReady = true
        }
    }

    override fun onStop() {
        if (::exo.isInitialized) {
            saveProgress()
            wasPlaying = exo.playWhenReady
            exo.playWhenReady = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        retryJob?.cancel()
        sleepJob?.cancel()
        unregisterNetworkWatcher()
        saveProgress()
        if (::exo.isInitialized) exo.release()
        super.onDestroy()
    }

    // ───────────── UI ─────────────

    @Composable
    private fun PlayerScreen() {
        val cs = MaterialTheme.colorScheme
        val favFlow = remember { dao.favoriteUrls() }
        val favUrls by favFlow.collectAsState(initial = emptyList())
        val isFav = curUrl in favUrls

        var showControls by remember { mutableStateOf(false) }
        var banner by remember { mutableStateOf(false) }
        var touch by remember { mutableIntStateOf(0) }
        // 0 none, 1 quality, 2 speed, 3 audio, 4 subtitles, 5 sleep, 6 menu
        var panel by remember { mutableIntStateOf(0) }
        var locked by remember { mutableStateOf(false) }
        var showUnlock by remember { mutableStateOf(false) }
        var resize by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
        var hud by remember { mutableStateOf<String?>(null) }
        var hudKey by remember { mutableIntStateOf(0) }
        var pos by remember { mutableLongStateOf(0L) }
        var dur by remember { mutableLongStateOf(0L) }
        var dragFrac by remember { mutableStateOf<Float?>(null) }
        var speedText by remember { mutableStateOf("") }

        // auto-hide controls
        LaunchedEffect(showControls, touch, panel) {
            if (showControls && panel == 0) {
                delay(4500)
                showControls = false
            }
        }
        // watchdog: stuck buffering for 30s -> reconnect
        LaunchedEffect(buffering, curUrl) {
            if (buffering && !failed) {
                delay(30_000)
                if (buffering) scheduleRetry()
            }
        }
        // ticker: duration always, position + network speed while controls are visible
        LaunchedEffect(Unit) {
            val meter = DefaultBandwidthMeter.getSingletonInstance(this@PlayerActivity)
            while (true) {
                dur = if (exo.duration == C.TIME_UNSET || exo.isCurrentMediaItemLive) 0L else exo.duration
                if (showControls) {
                    pos = exo.currentPosition
                    val bps = meter.bitrateEstimate
                    speedText = if (bps > 0) "%.1f Mbps".format(bps / 1_000_000.0) else ""
                }
                delay(500)
            }
        }
        LaunchedEffect(hudKey) {
            if (hud != null) { delay(900); hud = null }
        }
        LaunchedEffect(curUrl) {
            if (curUrl.isNotEmpty()) { banner = true; delay(4200); banner = false }
        }
        LaunchedEffect(showUnlock) {
            if (showUnlock) { delay(2500); showUnlock = false }
        }

        val audio = remember { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
        val maxVol = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
        val qLabel = when {
            selectedH > 0 -> "${selectedH}p"
            videoLabel.isNotEmpty() -> "تلقائي · $videoLabel"
            else -> "تلقائي"
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                Modifier.fillMaxSize().background(Color.Black).then(
                    if (mirror || flip) Modifier.graphicsLayer {
                        scaleX = if (mirror) -1f else 1f
                        scaleY = if (flip) -1f else 1f
                    } else Modifier
                )
            ) {
                // A TextureView is needed so the picture itself can be mirrored; plain SurfaceView otherwise.
                key(mirror || flip) {
                    AndroidView(
                        factory = { ctx ->
                            val v = if (mirror || flip) {
                                android.view.LayoutInflater.from(ctx)
                                    .inflate(com.iptv.player.R.layout.view_player_texture, null, false) as PlayerView
                            } else {
                                PlayerView(ctx).apply {
                                    useController = false
                                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                                    setKeepContentOnPlayerReset(false)
                                }
                            }
                            v.player = exo
                            v
                        },
                        update = { it.resizeMode = resize },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (locked) {
                    Box(
                        Modifier.fillMaxSize().pointerInput(Unit) {
                            detectTapGestures(onTap = { showUnlock = true })
                        }
                    )
                    if (showUnlock) {
                        Box(Modifier.align(Alignment.CenterStart).padding(start = 28.dp)) {
                            RoundBtn(Icons.Rounded.LockOpen, 52, accent = true) {
                                locked = false; showControls = true; touch++
                            }
                        }
                    }
                } else {
                    // gesture layer
                    var side = 0
                    var volAcc = 0f
                    var briAcc = 0.5f
                    Box(
                        Modifier.fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { showControls = !showControls; touch++ },
                                    onDoubleTap = { off ->
                                        if (isVod()) {
                                            val rightSide = off.x >= size.width / 2
                                            val fwd = if (mirror) !rightSide else rightSide
                                            exo.seekTo((exo.currentPosition + (if (fwd) 10_000 else -10_000)).coerceAtLeast(0))
                                            hud = if (fwd) "+10 ث" else "-10 ث"
                                            hudKey++
                                        } else {
                                            exo.playWhenReady = !exo.playWhenReady
                                            showControls = true; touch++
                                        }
                                    },
                                )
                            }
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragStart = { off ->
                                        val leftSide = off.x < size.width / 2
                                        side = if (if (mirror) !leftSide else leftSide) 0 else 1
                                        volAcc = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                        val cur = window.attributes.screenBrightness
                                        briAcc = if (cur < 0f) 0.5f else cur
                                    },
                                    onVerticalDrag = { change, dy ->
                                        change.consume()
                                        val frac = (if (flip) dy else -dy) / size.height * 1.3f
                                        if (side == 1) {
                                            volAcc = (volAcc + frac * maxVol).coerceIn(0f, maxVol.toFloat())
                                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, volAcc.toInt(), 0)
                                            hud = "🔊  ${(volAcc / maxVol * 100).toInt()}%"
                                        } else {
                                            briAcc = (briAcc + frac).coerceIn(0.02f, 1f)
                                            val lp = window.attributes
                                            lp.screenBrightness = briAcc
                                            window.attributes = lp
                                            hud = "☀  ${(briAcc * 100).toInt()}%"
                                        }
                                        hudKey++
                                    },
                                )
                            }
                    )
                }

                // buffering / retry indicator
                if ((buffering || retryMsg != null) && !failed) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = cs.primary, modifier = Modifier.size(42.dp))
                        if (retryMsg != null) {
                            Spacer(Modifier.size(8.dp))
                            Text(retryMsg!!, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }

                if (failed) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("تعذر تشغيل هذا الفيديو", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.size(10.dp))
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(cs.primary)
                                .clickable { manualRetry() }.padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = cs.onPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("إعادة المحاولة", color = cs.onPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // station bug / lower third on every channel change
                AnimatedVisibility(
                    visible = banner && !showControls && !locked,
                    enter = slideInHorizontally { -it } + fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 26.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (chNum > 0) {
                            Box(Modifier.background(cs.primary).padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Text("%03d".format(chNum), fontFamily = com.iptv.player.ui.NumFont, fontSize = 26.sp, color = cs.onPrimary)
                            }
                        }
                        Column(Modifier.background(Color(0xCC000000)).padding(horizontal = 16.dp, vertical = 7.dp)) {
                            Text(chTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                            if (curGroup.isNotEmpty()) Text(curGroup, color = Color(0xCCFFFFFF), fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }

                // gesture HUD
                if (hud != null) {
                    Text(
                        hud!!, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(14.dp))
                            .background(Color(0xAA000000)).padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }

                // top bar
                AnimatedVisibility(visible = showControls && !locked, modifier = Modifier.align(Alignment.TopCenter)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { finish() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White) }
                        Column(Modifier.weight(1f)) {
                            Text(
                                chTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (speedText.isNotEmpty()) {
                                Text("الشبكة: $speedText", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                            }
                        }
                        // always-visible quality button
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(cs.primary)
                                .clickable { panel = 1; touch++ }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.HighQuality, null, tint = cs.onPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(qLabel, color = cs.onPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        IconButton(onClick = { toggleFav(isFav); touch++ }) {
                            Icon(
                                if (isFav) Icons.Rounded.Star else Icons.Outlined.StarBorder, null,
                                tint = if (isFav) cs.primary else Color.White,
                            )
                        }
                        IconButton(onClick = {
                            resize = when (resize) {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                            touch++
                        }) { Icon(Icons.Rounded.AspectRatio, null, tint = Color.White) }
                        IconButton(onClick = { panel = 6; touch++ }) { Icon(Icons.Rounded.MoreVert, null, tint = Color.White) }
                    }
                }

                // center controls
                AnimatedVisibility(visible = showControls && !locked, modifier = Modifier.align(Alignment.Center)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                        val live = dur <= 0L
                        if (!live) {
                            RoundBtn(Icons.Rounded.Replay10, 46) { exo.seekTo((exo.currentPosition - 10_000).coerceAtLeast(0)); touch++ }
                        } else if (hasPrev) {
                            RoundBtn(Icons.Rounded.SkipPrevious, 46) { go(-1); touch++ }
                        }
                        RoundBtn(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 64, accent = true) {
                            exo.playWhenReady = !exo.playWhenReady; touch++
                        }
                        if (!live) {
                            RoundBtn(Icons.Rounded.Forward10, 46) { exo.seekTo(exo.currentPosition + 10_000); touch++ }
                        } else if (hasNext) {
                            RoundBtn(Icons.Rounded.SkipNext, 46) { go(1); touch++ }
                        }
                    }
                }

                // bottom: quality chips (on-screen picker) + seek bar
                AnimatedVisibility(visible = showControls && !locked, modifier = Modifier.align(Alignment.BottomCenter)) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (qualities.isNotEmpty()) {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                QChip("تلقائي", selectedH == -1) { selectQuality(null); touch++ }
                                qualities.forEach { q ->
                                    QChip("${q.height}p", selectedH == q.height) { selectQuality(q); touch++ }
                                }
                            }
                        } else {
                            Text("هذه القناة تبث بجودة واحدة", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                        }
                        if (dur > 0L) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(fmt(dragFrac?.let { (it * dur).toLong() } ?: pos), color = Color.White, fontSize = 12.sp)
                                Slider(
                                    value = dragFrac ?: (pos.toFloat() / dur).coerceIn(0f, 1f),
                                    onValueChange = { dragFrac = it; touch++ },
                                    onValueChangeFinished = {
                                        dragFrac?.let { exo.seekTo((it * dur).toLong()) }
                                        dragFrac = null
                                    },
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                )
                                Text(fmt(dur), color = Color.White, fontSize = 12.sp)
                                if (hasPrev) IconButton(onClick = { go(-1) }) { Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White) }
                                if (hasNext) IconButton(onClick = { go(1) }) { Icon(Icons.Rounded.SkipNext, null, tint = Color.White) }
                            }
                        }
                    }
                }

                // side panels
                if (panel != 0) {
                    Box(Modifier.fillMaxSize().clickable { panel = 0 })
                    Column(
                        Modifier.align(Alignment.CenterEnd).padding(end = 24.dp)
                            .clip(RoundedCornerShape(12.dp)).background(cs.surface)
                            .heightIn(max = 280.dp).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                    ) {
                        when (panel) {
                            1 -> {
                                PanelTitle("الجودة")
                                QualityRow("تلقائي", selectedH == -1) { selectQuality(null); panel = 0 }
                                qualities.forEach { q ->
                                    QualityRow("${q.height}p", selectedH == q.height) { selectQuality(q); panel = 0 }
                                }
                                if (qualities.isEmpty()) {
                                    Text(
                                        "لا توجد جودات متعددة لهذه القناة", color = cs.onSurfaceVariant, fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp), textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            2 -> {
                                PanelTitle("سرعة التشغيل")
                                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { v ->
                                    QualityRow(if (v == 1f) "عادية" else "${v}x", speed == v) { changeSpeed(v); panel = 0 }
                                }
                            }
                            3 -> {
                                PanelTitle("الصوت")
                                audioTracks.forEachIndexed { i, t -> QualityRow(t.label, selAudio == i) { selectAudio(i); panel = 0 } }
                            }
                            4 -> {
                                PanelTitle("الترجمة")
                                QualityRow("إيقاف", selText == -1) { selectText(-1); panel = 0 }
                                textTracks.forEachIndexed { i, t -> QualityRow(t.label, selText == i) { selectText(i); panel = 0 } }
                            }
                            5 -> {
                                PanelTitle("مؤقت النوم")
                                listOf(0, 15, 30, 60, 90).forEach { m ->
                                    QualityRow(if (m == 0) "إيقاف" else "$m دقيقة", sleepMin == m) { setSleep(m); panel = 0 }
                                }
                            }
                            else -> {
                                PanelTitle("المزيد")
                                if (isVod()) MenuRow(Icons.Rounded.Speed, "السرعة", if (speed == 1f) "عادية" else "${speed}x") { panel = 2 }
                                if (audioTracks.isNotEmpty()) MenuRow(Icons.Rounded.Audiotrack, "الصوت", audioTracks.getOrNull(selAudio)?.label ?: "") { panel = 3 }
                                if (textTracks.isNotEmpty()) MenuRow(Icons.Rounded.Subtitles, "الترجمة", "") { panel = 4 }
                                MenuRow(Icons.Rounded.Bedtime, "مؤقت النوم", if (sleepMin == 0) "إيقاف" else "$sleepMin د") { panel = 5 }
                                MenuRow(Icons.Rounded.Flip, "عكس الشاشة", if (mirror) "مفعّل" else "متوقف") { changeMirror(!mirror) }
                                MenuRow(Icons.Rounded.Flip, "قلب عمودي", if (flip) "مفعّل" else "متوقف") { changeFlip(!flip) }
                                MenuRow(Icons.Rounded.ScreenLockRotation, "تثبيت الاتجاه", if (lockRot) "مفعّل" else "متوقف") { changeLockRot(!lockRot) }
                                MenuRow(Icons.Rounded.Lock, "قفل الشاشة", "") { locked = true; showControls = false; panel = 0 }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun QChip(text: String, selected: Boolean, onClick: () -> Unit) {
        val cs = MaterialTheme.colorScheme
        Text(
            text,
            color = if (selected) cs.onPrimary else Color.White,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                .background(if (selected) cs.primary else Color(0x66000000))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 7.dp),
        )
    }

    @Composable
    private fun PanelTitle(text: String) {
        Text(
            text, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )
    }

    @Composable
    private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, onClick: () -> Unit) {
        val cs = MaterialTheme.colorScheme
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = cs.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = cs.onSurface, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(24.dp))
            if (value.isNotEmpty()) Text(value, color = cs.onSurfaceVariant, fontSize = 12.sp)
        }
    }

    @Composable
    private fun RoundBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, size: Int, accent: Boolean = false, onClick: () -> Unit) {
        val cs = MaterialTheme.colorScheme
        Box(
            Modifier.size(size.dp).clip(CircleShape)
                .background(if (accent) cs.primary else Color(0x88000000))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (accent) cs.onPrimary else Color.White, modifier = Modifier.size((size * 0.55f).dp))
        }
    }

    @Composable
    private fun QualityRow(label: String, selected: Boolean, onClick: () -> Unit) {
        val cs = MaterialTheme.colorScheme
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = if (selected) cs.primary else cs.onSurface, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(24.dp))
            if (selected) Icon(Icons.Rounded.Check, null, tint = cs.primary, modifier = Modifier.size(18.dp))
        }
    }

    private fun fmt(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }
}
