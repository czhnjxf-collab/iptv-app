package com.iptv.player.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings as SettingsIcon
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.data.Repo
import com.iptv.player.data.Settings
import com.iptv.player.player.PlayerActivity

class MainActivity : ComponentActivity() {
    private val vm: MainVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { vm.settings.value == null }
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            val st by vm.settings.collectAsStateWithLifecycle()
            val s = st
            if (s == null) {
                Box(Modifier.fillMaxSize().background(Color(0xFF010346)))
            } else {
                com.iptv.player.data.DohClient.enabled = s.useDoh
                val dark = when (s.mode) {
                    1 -> false
                    2 -> true
                    else -> isSystemInDarkTheme()
                }
                IptvTheme(s.theme, true) { AppRoot(vm, s) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_VIEW) {
            val data = i.data ?: return
            val url = data.toString()
            val mime = i.type ?: runCatching { contentResolver.getType(data) }.getOrNull() ?: ""
            val isVideo = mime.startsWith("video/", ignoreCase = true) || Repo.isVideoExtension(url)
            if (isVideo) {
                val name = resolveDisplayName(data) ?: "فيديو"
                PlayerActivity.start(this, url, name, null)
            } else {
                vm.incomingUrl.value = url
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        runCatching {
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) return c.getString(idx).substringBeforeLast('.')
            }
        }
        return uri.lastPathSegment?.substringBeforeLast('.')?.ifBlank { null }
    }
}

@Composable
private fun AppRoot(vm: MainVM, s: Settings) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    val incoming by vm.incomingUrl.collectAsStateWithLifecycle()
    val importState by vm.importState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.messages.collect { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() }
    }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { }
            var name = "ملف محلي"
            try {
                ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) name = c.getString(idx).substringBeforeLast('.')
                }
            } catch (e: Exception) { }
            vm.addPlaylist(name, uri.toString(), true)
            showAdd = false
            vm.incomingUrl.value = null
            tab = 0
        }
    }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { }
            var name = "فيديو"
            try {
                ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) name = c.getString(idx).substringBeforeLast('.')
                }
            } catch (e: Exception) { }
            showAdd = false
            vm.incomingUrl.value = null
            PlayerActivity.start(ctx, uri.toString(), name, null)
        }
    }

    Box(
        Modifier.fillMaxSize().graphicsLayer {
            scaleX = if (s.mirror) -1f else 1f
            scaleY = if (s.flip) -1f else 1f
        }
    ) {
        AppBackground()

        if (s.pin.isNotEmpty() && !unlocked) {
            PinScreen(s.pin) { unlocked = true }
            return@Box
        }

        Box(Modifier.fillMaxSize()) {
            when (tab) {
                0 -> NewHomeScreen(vm, s, onAdd = { showAdd = true }, goKind = { tab = it + 1 })
                1 -> BrowseScreen(vm, 0)
                2 -> BrowseScreen(vm, 1)
                3 -> BrowseScreen(vm, 2)
                else -> MoreScreen(vm, s, onAdd = { showAdd = true }, onOpen = { tab = 0 })
            }
        }

        BottomPill(
            tab = tab,
            onTab = { tab = it },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // import progress / error banner
        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp)) {
            when (val st = importState) {
                is ImportState.Running -> BannerCard {
                    Text("جاري تحميل «${st.name}»", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(if (st.count == 0 && st.bytes > 0) "جاري تنزيل الملف… %.1f ميجا".format(st.bytes / 1048576.0) else if (st.count == 0) "جاري الاتصال بالسيرفر…" else "${st.count} قناة حتى الآن…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
                }
                is ImportState.Failed -> BannerCard {
                    Text(st.msg, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { vm.dismissImportState() }) { Text("حسنًا") }
                }
                else -> {}
            }
        }

        if (showAdd || incoming != null) {
            AddPlaylistDialog(
                initialUrl = incoming ?: "",
                onDismiss = { showAdd = false; vm.incomingUrl.value = null },
                onSaveUrl = { n, u ->
                    vm.addPlaylist(n, u, false)
                    showAdd = false
                    vm.incomingUrl.value = null
                    tab = 0
                },
                onPickFile = { pickFile.launch(arrayOf("*/*")) },
                onPickVideo = { pickVideo.launch(arrayOf("video/*")) },
            )
        }
    }
}

@Composable
private fun BannerCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface).padding(14.dp)
    ) { content() }
}

@Composable
private fun BottomPill(tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val items = listOf(
        "الرئيسية" to Icons.Rounded.Home,
        "مباشر" to Icons.Rounded.LiveTv,
        "أفلام" to Icons.Rounded.Movie,
        "مسلسلات" to Icons.Rounded.VideoLibrary,
        "المزيد" to Icons.Rounded.Menu,
    )
    Column(modifier.fillMaxWidth().background(cs.background)) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(cs.outline.copy(alpha = 0.4f)))
        Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
            items.forEachIndexed { i, (label, icon) ->
                val sel = i == tab
                Column(
                    Modifier.weight(1f).clickable { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.width(if (sel) 28.dp else 0.dp).height(2.dp).background(cs.primary))
                    Spacer(Modifier.height(8.dp))
                    Icon(icon, null, tint = if (sel) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(24.dp))
                    Text(
                        label, fontSize = 11.sp, maxLines = 1,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        color = if (sel) cs.primary else cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun MoreScreen(vm: MainVM, s: Settings, onAdd: () -> Unit, onOpen: () -> Unit) {
    var sub by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("المفضلة", "بدون نجوم", "القوائم", "الإعدادات").forEachIndexed { i, t -> Chip(t, sub == i) { sub = i } }
        }
        Box(Modifier.weight(1f)) {
            when (sub) {
                0 -> FavoritesScreen(vm, showStars = true)
                1 -> FavoritesScreen(vm, showStars = false)
                2 -> PlaylistsScreen(vm, onAdd = onAdd, onOpen = onOpen)
                else -> SettingsScreen(vm, s)
            }
        }
    }
}
