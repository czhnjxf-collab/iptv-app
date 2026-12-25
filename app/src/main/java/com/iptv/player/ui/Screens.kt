package com.iptv.player.ui

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.R
import com.iptv.player.data.Playlist
import com.iptv.player.data.Settings
import com.iptv.player.player.PlayerActivity

// ───────────────────────── Home (Channel Names & Channel Servers) ─────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoritesScreen(vm: MainVM, showStars: Boolean = true, onAdd: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val hist by vm.history.collectAsStateWithLifecycle()
    val favUrls by vm.favoriteUrls.collectAsStateWithLifecycle()
    val q by vm.favQuery.collectAsStateWithLifecycle()
    var showHistory by remember { mutableStateOf(false) }
    var sortAz by remember { mutableStateOf(false) }
    val drag = rememberDragReorderState()
    val haptics = LocalHapticFeedback.current

    val displayedFavs = remember(favs, sortAz) {
        if (sortAz) {
            favs.sortedBy {
                com.iptv.player.data.ChannelNameNormalizer.displayName(it.name, it.url).lowercase()
            }
        } else {
            favs
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Unified modern header: title + compact toggle + A-Z sort + direct Add button
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (showStars) "المفضلة" else "قائمة القنوات",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = cs.onBackground,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            // Compact segmented switcher (القنوات / السجل)
            Row(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(cs.surface)
                    .border(0.75.dp, cs.outline.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(3.dp),
            ) {
                listOf("القنوات" to false, "السجل" to true).forEach { (label, isHist) ->
                    val sel = showHistory == isHist
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (sel) cs.primary else Color.Transparent)
                            .clickable { showHistory = isHist }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            label,
                            fontSize = 12.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) cs.onPrimary else cs.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!showHistory) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (sortAz) cs.primary.copy(alpha = 0.2f) else cs.surface)
                        .border(
                            0.75.dp,
                            if (sortAz) cs.primary else cs.outline.copy(alpha = 0.4f),
                            RoundedCornerShape(16.dp),
                        )
                        .clickable { sortAz = !sortAz },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.SortByAlpha,
                        contentDescription = "ترتيب أبجدي",
                        tint = if (sortAz) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (onAdd != null && !showHistory) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cs.primary)
                        .clickable { onAdd() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "إضافة ملف أو رابط",
                        tint = cs.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (showHistory && hist.isNotEmpty()) {
                IconButton(onClick = { vm.clearHistory() }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "مسح السجل", tint = cs.error)
                }
            }
        }

        if (showHistory) {
            if (hist.isEmpty()) {
                EmptyState("السجل فارغ", "القنوات اللي تشاهدها تظهر هنا")
                return@Column
            }
            LazyColumn(contentPadding = PaddingValues(top = 4.dp, bottom = 110.dp)) {
                items(hist, key = { it.url }) { h ->
                    val cleanName = remember(h.name, h.url) { com.iptv.player.data.ChannelNameNormalizer.displayName(h.name, h.url) }
                    ChannelRow(
                        num = null, name = cleanName, group = h.group, logo = h.logo, isFav = h.url in favUrls,
                        showFav = showStars,
                        onClick = { PlayerActivity.start(ctx, h.url, cleanName, h.logo) },
                        onFav = { vm.toggleFavorite(h.url, cleanName, h.logo, h.group) },
                    )
                }
            }
            return@Column
        }

        if (favs.isEmpty() && q.isEmpty()) {
            EmptyState(
                if (showStars) "لا توجد قنوات مفضلة" else "قائمة القنوات فارغة",
                if (showStars) "اضغط على النجمة بجانب أي قناة لإضافتها هنا" else "أضف ملف M3U خارجي أو رابط مباشر من الزر بالأسفل",
                actionLabel = if (!showStars && onAdd != null) "إضافة ملف أو رابط" else null,
                onAction = onAdd,
            )
            return@Column
        }

        AppTextField(
            value = q,
            onChange = { vm.favQuery.value = it },
            placeholder = if (showStars) "ابحث في المفضلة…" else "ابحث في قائمة القنوات…",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            leading = { Icon(Icons.Rounded.Search, null, tint = cs.onSurfaceVariant) },
        )
        Spacer(Modifier.height(6.dp))
        if (drag.dragging()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("اسحب القناة لمكانها الجديد ثم ارفع إيدك", color = cs.primary, modifier = Modifier.weight(1f))
                TextButton(onClick = { drag.cancel() }) { Text("إلغاء") }
            }
        }

        LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 110.dp)) {
            items(displayedFavs.size, key = { displayedFavs[it].url }) { idx ->
                val f = displayedFavs[idx]
                val cleanName = remember(f.name, f.url) { com.iptv.player.data.ChannelNameNormalizer.displayName(f.name, f.url) }
                Row(
                    Modifier.fillMaxWidth()
                        .dragReorder(drag, idx, displayedFavs.size, haptics) { from, to ->
                            if (from in displayedFavs.indices && to in displayedFavs.indices) {
                                vm.moveFavoriteTo(displayedFavs[from].url, displayedFavs[to].url)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        ChannelRow(
                            num = null, name = cleanName, group = f.groupTitle, logo = f.logo, isFav = true,
                            showFav = showStars,
                            onClick = { PlayerActivity.start(ctx, f.url, cleanName, f.logo, scope = 2) },
                            onFav = { vm.toggleFavorite(f.url, cleanName, f.logo, f.groupTitle) },
                        )
                    }
                    if (q.isEmpty() && !sortAz) {
                        Column(
                            Modifier.padding(end = 10.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(cs.surface)
                                .border(0.75.dp, cs.outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            IconButton(
                                enabled = idx > 0,
                                onClick = { vm.moveFavorite(f.url, -1) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, "أعلى", tint = if (idx > 0) cs.primary else cs.outline.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                enabled = idx < displayedFavs.size - 1,
                                onClick = { vm.moveFavorite(f.url, 1) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, "أسفل", tint = if (idx < displayedFavs.size - 1) cs.primary else cs.outline.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── Playlists ─────────────────────────

@Composable
fun PlaylistsScreen(vm: MainVM, onAdd: () -> Unit, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val playlists = vm.playlists.collectAsStateWithLifecycle().value ?: emptyList()
    val active = vm.activePlaylist.collectAsStateWithLifecycle().value
    var renaming by remember { mutableStateOf<Playlist?>(null) }
    var deleting by remember { mutableStateOf<Playlist?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("قوائمي", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = cs.onBackground, modifier = Modifier.weight(1f))
            Button(
                onClick = onAdd, shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("إضافة", fontWeight = FontWeight.Bold)
            }
        }
        if (playlists.isEmpty()) {
            EmptyState("لا توجد قوائم", "أضف رابط m3u أو اختر ملف من جهازك", "إضافة قائمة", onAdd)
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(playlists, key = { it.id }) { p ->
                val isActive = p.id == active?.id
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cs.surface)
                        .border(0.5.dp, if (isActive) cs.primary.copy(alpha = 0.7f) else cs.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .clickable { vm.setActive(p); onOpen() },
                ) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(if (isActive) cs.primary else Color.Transparent))
                    Column(Modifier.weight(1f).padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 4.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "${p.count}", fontFamily = NumFont, fontSize = 36.sp,
                                color = if (isActive) cs.primary else cs.onSurface,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("عنصر", fontSize = 12.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 7.dp))
                            Spacer(Modifier.weight(1f))
                            if (isActive) Text("القائمة الحالية", fontSize = 11.sp, color = cs.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 7.dp))
                        }
                        Text(p.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = cs.onSurface, maxLines = 1)
                        val whenText = if (p.updatedAt > 0)
                            DateUtils.getRelativeTimeSpanString(p.updatedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
                        else "—"
                        Text(
                            (if (p.isFile) "ملف من الجهاز" else p.source) + "  •  " + whenText,
                            fontSize = 11.sp, color = cs.onSurfaceVariant, maxLines = 1,
                        )
                        Row {
                            IconButton(onClick = { vm.refresh(p) }) { Icon(Icons.Rounded.Refresh, null, tint = cs.primary) }
                            IconButton(onClick = { renaming = p }) { Icon(Icons.Rounded.Edit, null, tint = cs.onSurfaceVariant) }
                            if (!p.isFile) {
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(p.source)); vm.toast("تم نسخ الرابط")
                                }) { Icon(Icons.Rounded.ContentCopy, null, tint = cs.onSurfaceVariant) }
                                IconButton(onClick = {
                                    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, p.source)
                                    ctx.startActivity(Intent.createChooser(i, "مشاركة الرابط"))
                                }) { Icon(Icons.Rounded.Share, null, tint = cs.onSurfaceVariant) }
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { deleting = p }) { Icon(Icons.Rounded.Delete, null, tint = cs.error) }
                        }
                    }
                }
            }
        }
    }

    renaming?.let { p ->
        TextInputDialog("تسمية القائمة", p.name, "الاسم", "حفظ", { renaming = null }) {
            vm.rename(p, it); renaming = null
        }
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("حذف القائمة", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف «${p.name}» وكل قنواتها. المفضلة تبقى محفوظة.") },
            confirmButton = { TextButton(onClick = { vm.delete(p); deleting = null }) { Text("حذف", color = cs.error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("إلغاء") } },
        )
    }
}

// ───────────────────────── Settings ─────────────────────────

@Composable
fun SettingsScreen(vm: MainVM, s: Settings) {
    val cs = MaterialTheme.colorScheme
    var pinDialog by remember { mutableStateOf(false) }

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) vm.backupTo(uri)
    }
    val exportM3u = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri: Uri? ->
        if (uri != null) vm.exportM3uTo(uri)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.restoreFrom(uri)
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("الإعدادات", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = cs.onBackground) }

        item {
            Section("الألوان") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Palettes.forEachIndexed { i, p ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { vm.setTheme(i) }) {
                            Box(
                                Modifier.size(42.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(p.primary, p.secondary)))
                                    .border(if (i == s.theme) 3.dp else 0.dp, cs.onBackground, androidx.compose.foundation.shape.CircleShape),
                            )
                            Text(p.name, fontSize = 11.sp, color = if (i == s.theme) cs.onBackground else cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Section("المشغل") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("تثبيت اتجاه الشاشة", color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                        Text("المشغل يبقى بوضع أفقي ثابت حتى لو قلبت الهاتف", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    }
                    Switch(checked = s.lockRotation, onCheckedChange = { vm.setLockRotation(it) })
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DNS مشفّر (DoH)", color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                        Text("يستخدم Cloudflare وGoogle لتخطي حجب الـ DNS تلقائيًا", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    }
                    Switch(checked = s.useDoh, onCheckedChange = { vm.setUseDoh(it) })
                }
            }
        }

        item {
            Section("العرض على البروجيكتور") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("عكس الشاشة", color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                        Text("يعكس كل شيء أفقيًا: الصورة والكلام", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    }
                    Switch(checked = s.mirror, onCheckedChange = { vm.setMirror(it) })
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("قلب عمودي", color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                        Text("للبروجيكتور المعلّق بالسقف", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    }
                    Switch(checked = s.flip, onCheckedChange = { vm.setFlip(it) })
                }
            }
        }

        item {
            Section("جودة التشغيل") {
                Text("أقصى جودة (الأفضل لجهازك: 720)", fontSize = 12.sp, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "أعلى جودة", 1080 to "1080p", 720 to "720p", 480 to "480p", 360 to "360p").forEach { (v, l) ->
                        Chip(l, s.maxHeight == v) { vm.setMaxHeight(v) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("ويمكنك تغيير الجودة يدويًا أثناء التشغيل.", fontSize = 11.sp, color = cs.onSurfaceVariant)
            }
        }

        item {
            Section("القوائم") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("تحديث تلقائي", color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                        Text("تحديث القوائم القديمة عند فتح التطبيق", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    }
                    Switch(checked = s.autoUpdate, onCheckedChange = { vm.setAutoUpdate(it) })
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("نسخ احتياطي", Icons.Rounded.CloudUpload, Modifier.weight(1f)) { backup.launch("iptv-backup.json") }
                    ActionButton("استعادة", Icons.Rounded.CloudDownload, Modifier.weight(1f)) {
                        restore.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                }
                Spacer(Modifier.height(8.dp))
                ActionButton("تصدير قائمة القنوات (M3U)", Icons.Rounded.Share, Modifier.fillMaxWidth()) {
                    exportM3u.launch("iptv-channels.m3u")
                }
            }
        }

        item {
            Section("الأمان") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = cs.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("قفل التطبيق بالرمز", color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(if (s.pin.isEmpty()) "غير مفعّل" else "مفعّل", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    }
                    if (s.pin.isEmpty()) TextButton(onClick = { pinDialog = true }) { Text("تفعيل") }
                    else TextButton(onClick = { vm.setPin("") }) { Text("إلغاء", color = cs.error) }
                }
            }
        }

        item {
            Text(
                "IPTV  •  الإصدار 2.3\nمشغّل فقط — المحتوى من القوائم التي تضيفها أنت.",
                fontSize = 12.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }

    if (pinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pinDialog = false },
            title = { Text("رمز من 4 أرقام", fontWeight = FontWeight.Bold) },
            text = {
                AppTextField(
                    pin, { if (it.length <= 4 && it.all(Char::isDigit)) pin = it }, "0000",
                    Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
            },
            confirmButton = {
                TextButton(onClick = { if (pin.length == 4) { vm.setPin(pin); pinDialog = false } }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { pinDialog = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(cs.surface).padding(16.dp)) {
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = cs.primary)
        Spacer(Modifier.height(12.dp))
        content()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ActionButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).border(1.dp, cs.primary.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = cs.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = cs.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

// ───────────────────────── PIN lock ─────────────────────────

@Composable
fun PinScreen(pin: String, onUnlock: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.Lock, null, tint = cs.primary, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(12.dp))
        Text(if (wrong) "الرمز غير صحيح" else "أدخل الرمز", fontSize = 20.sp, fontWeight = FontWeight.Bold,
            color = if (wrong) cs.error else cs.onBackground)
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { i ->
                Box(
                    Modifier.size(14.dp).clip(RoundedCornerShape(3.dp))
                        .background(if (i < entered.length) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.3f))
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
        for (r in 0 until 4) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 7.dp)) {
                for (c in 0 until 3) {
                    val k = keys[r * 3 + c]
                    Box(
                        Modifier.size(68.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (k.isEmpty()) Color.Transparent else cs.surface)
                            .then(
                                if (k.isEmpty()) Modifier else Modifier.clickable {
                                    wrong = false
                                    if (k == "⌫") entered = entered.dropLast(1)
                                    else if (entered.length < 4) {
                                        entered += k
                                        if (entered.length == 4) {
                                            if (entered == pin) onUnlock() else { wrong = true; entered = "" }
                                        }
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center,
                    ) { Text(k, fontSize = 24.sp, color = cs.onSurface, fontWeight = FontWeight.Medium) }
                }
            }
        }
    }
}
