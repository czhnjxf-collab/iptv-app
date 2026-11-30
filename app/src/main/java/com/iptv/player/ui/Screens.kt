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
fun HomeScreen(vm: MainVM, settings: Settings, onAdd: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val playlists = vm.playlists.collectAsStateWithLifecycle().value
    val active = vm.activePlaylist.collectAsStateWithLifecycle().value
    val kind by vm.kind.collectAsStateWithLifecycle()
    val group by vm.group.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val favs by vm.favoriteUrls.collectAsStateWithLifecycle()
    val selectedChannel by vm.selectedChannelName.collectAsStateWithLifecycle()
    val channelGroups by vm.channelGroupsList.collectAsStateWithLifecycle()
    var searching by remember { mutableStateOf(false) }
    var deletingChannel by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = selectedChannel != null) {
        vm.closeChannelServers()
    }

    if (playlists == null) return
    if (playlists.isEmpty() || active == null) {
        EmptyState(
            title = "ابدأ بإضافة قائمة",
            subtitle = "الصق رابط m3u أو اختر ملف من جهازك، وتظهر قنواتك هنا.",
            actionLabel = "إضافة قائمة",
            onAction = onAdd,
        )
        return
    }

    // Second page: dedicated servers list for the selected channel.
    val openedChannel = selectedChannel
    if (openedChannel != null) {
        ChannelServersScreen(
            vm = vm,
            settings = settings,
            channelName = openedChannel,
            onBack = { vm.closeChannelServers() },
            onRequestDelete = { deletingChannel = openedChannel },
        )
    } else {
        // First page: channel names with direct long-press & drag reordering.
        val draft = remember { mutableStateListOf<com.iptv.player.data.ChannelGroupItem>() }
        var dragging by remember { mutableStateOf(false) }
        LaunchedEffect(channelGroups) {
            if (!dragging) {
                draft.clear()
                draft.addAll(channelGroups)
            }
        }
        val listState = rememberLazyListState()
        var draggedKey by remember { mutableStateOf<String?>(null) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(draggedKey) { dragging = draggedKey != null }
        var autoScroll by remember { mutableFloatStateOf(0f) }

        // Swap the dragged row with its neighbour once its centre crosses the neighbour's centre.
        fun settle() {
            val key = draggedKey ?: return
            var cur = draft.indexOfFirst { it.baseName == key }
            if (cur < 0) return
            val h = (listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == cur }?.size ?: 160)
                .toFloat().coerceAtLeast(80f)
            var moved = false
            while (dragOffsetY > h * 0.5f && cur < draft.lastIndex) {
                draft.add(cur + 1, draft.removeAt(cur)); cur++; dragOffsetY -= h; moved = true
            }
            while (dragOffsetY < -h * 0.5f && cur > 0) {
                draft.add(cur - 1, draft.removeAt(cur)); cur--; dragOffsetY += h; moved = true
            }
            if (moved) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }

        // Frame-driven edge scrolling, so the list keeps moving while the finger rests near the edge.
        LaunchedEffect(draggedKey) {
            if (draggedKey == null) { autoScroll = 0f; return@LaunchedEffect }
            while (true) {
                withFrameNanos { }
                val d = autoScroll
                if (d != 0f) {
                    dragOffsetY += listState.scrollBy(d)
                    settle()
                }
            }
        }

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // header: mark, wordmark, search, playlist switcher
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.ic_launcher_fg), null, Modifier.size(40.dp))
                Text(
                    "iptv", fontFamily = NumFont, fontSize = 28.sp, letterSpacing = 1.sp,
                    color = cs.onBackground, modifier = Modifier.padding(start = 2.dp),
                )
                Spacer(Modifier.weight(1f))
                var open by remember { mutableStateOf(false) }
                Box {
                    Text(
                        active.name + "  ⌄", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { open = true }.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        playlists.forEach { p ->
                            DropdownMenuItem(text = { Text(p.name) }, onClick = { vm.setActive(p); open = false })
                        }
                    }
                }
                IconButton(onClick = {
                    searching = !searching
                    if (!searching) vm.query.value = ""
                }) {
                    Icon(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, null, tint = cs.onBackground)
                }
            }

            if (searching) {
                AppTextField(
                    value = query,
                    onChange = { vm.query.value = it },
                    placeholder = "ابحث باسم القناة",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    leading = { Icon(Icons.Rounded.Search, null, tint = cs.onSurfaceVariant) },
                )
            } else if (settings.lastUrl.isNotBlank()) {
                ResumeHero(settings.lastName, settings.lastLogo.ifBlank { null }) {
                    PlayerActivity.start(ctx, settings.lastUrl, settings.lastName, settings.lastLogo.ifBlank { null })
                }
            }

            // sheet holding the browsable content
            Column(
                Modifier.weight(1f).padding(top = 6.dp)
                    .border(width = 0.5.dp, color = cs.outline.copy(alpha = 0.4f), shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    listOf(-1 to "الكل", 0 to "مباشر", 1 to "أفلام", 2 to "مسلسلات").forEach { (k, label) ->
                        TextTab(label, kind == k, 16.sp) { vm.setKind(k) }
                    }
                }
                if (groups.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        item { TextTab("كل الفئات", group.isEmpty(), 13.sp) { vm.setGroup("") } }
                        items(groups, key = { it }) { g -> TextTab(g, group == g, 13.sp) { vm.setGroup(g) } }
                    }
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(cs.outline.copy(alpha = 0.3f)))

                Box(Modifier.weight(1f)) {
                    if (kind == 1 || kind == 2) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 110.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(draft.size, key = { "${draft[it].sampleId}_${draft[it].baseName}" }) { i ->
                                val item = draft[i]
                                PosterTile(
                                    name = item.baseName,
                                    poster = item.sampleLogo,
                                    isFav = item.sampleUrl in favs,
                                    onClick = { vm.openChannelServers(item.baseName) },
                                    onFav = { vm.toggleFavorite(item.sampleUrl, item.baseName, item.sampleLogo, item.groupTitle) },
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(top = 2.dp, bottom = 110.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { offset ->
                                            val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                                                offset.y.toInt() in it.offset..(it.offset + it.size)
                                            }
                                            if (hit != null && hit.index in draft.indices) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggedKey = draft[hit.index].baseName
                                                dragOffsetY = 0f
                                            }
                                        },
                                        onDrag = { change, dragAmount ->
                                            if (draggedKey == null) return@detectDragGesturesAfterLongPress
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val zone = 88.dp.toPx()
                                            val hgt = size.height.toFloat()
                                            val y = change.position.y
                                            autoScroll = when {
                                                y < zone -> -((zone - y) / zone) * 22f
                                                y > hgt - zone -> ((y - (hgt - zone)) / zone) * 22f
                                                else -> 0f
                                            }
                                            settle()
                                        },
                                        onDragEnd = {
                                            autoScroll = 0f
                                            if (draggedKey != null) {
                                                vm.saveChannelOrder(draft.map { it.baseName })
                                            }
                                            draggedKey = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            autoScroll = 0f
                                            draggedKey = null
                                            dragOffsetY = 0f
                                        },
                                    )
                                },
                        ) {
                            itemsIndexed(draft, key = { _, it -> "${it.sampleId}_${it.baseName}" }) { _, item ->
                                val isDragged = draggedKey == item.baseName
                                ChannelNameRow(
                                    name = item.baseName,
                                    group = item.groupTitle,
                                    logo = item.sampleLogo,
                                    serverCount = item.serverCount,
                                    isDragged = isDragged,
                                    modifier = Modifier
                                        .then(if (isDragged) Modifier else Modifier.animateItemPlacement())
                                        .zIndex(if (isDragged) 2f else 0f)
                                        .graphicsLayer {
                                            translationY = if (isDragged) dragOffsetY else 0f
                                            scaleX = if (isDragged) 1.02f else 1f
                                            scaleY = if (isDragged) 1.02f else 1f
                                            shadowElevation = if (isDragged) 18f else 0f
                                        },
                                    onClick = { if (draggedKey == null) vm.openChannelServers(item.baseName) },
                                    onDelete = { deletingChannel = item.baseName },
                                )
                            }
                        }
                    }
                                        if (draft.isEmpty()) {
                        Text(
                            "ما لقينا نتائج", color = cs.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 40.dp),
                        )
                    }
                }
            }
        }
    }

    deletingChannel?.let { chName ->
        AlertDialog(
            onDismissRequest = { deletingChannel = null },
            title = { Text("تأكيد حذف القناة", fontWeight = FontWeight.Bold) },
            text = { Text("هل أنت متأكد من حذف قناة «$chName» وجميع سيرفراتها من القائمة؟") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteChannel(chName)
                    deletingChannel = null
                }) { Text("حذف", color = cs.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingChannel = null }) { Text("إلغاء") }
            },
        )
    }
}

// ───────────────────────── Channel Servers Page ─────────────────────────

@Composable
fun ChannelServersScreen(
    vm: MainVM,
    settings: Settings,
    channelName: String,
    onBack: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val servers by vm.selectedChannelServers.collectAsStateWithLifecycle()
    val favs by vm.favoriteUrls.collectAsStateWithLifecycle()
    val kind by vm.kind.collectAsStateWithLifecycle()
    val group by vm.group.collectAsStateWithLifecycle()

    val sample = servers.firstOrNull()
    val logo = remember(servers) { servers.firstOrNull { !it.logo.isNullOrBlank() }?.logo }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // Top bar with Back arrow, channel logo, title, and delete channel button
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowForward, contentDescription = "رجوع", tint = cs.onBackground)
            }
            Logo(logo, channelName, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    channelName,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = cs.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildString {
                    if (sample != null) {
                        append(sample.groupTitle)
                        append("  •  ")
                    }
                    append(formatServerCount(servers.size))
                }
                Text(
                    meta,
                    fontSize = 12.sp,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRequestDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف القناة", tint = cs.error)
            }
        }

        // Servers list sheet
        Column(
            Modifier
                .weight(1f)
                .border(0.5.dp, cs.outline.copy(alpha = 0.4f), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Dns, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "سيرفرات القناة",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = cs.onBackground,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "اختر سيرفر للتشغيل",
                    fontSize = 12.sp,
                    color = cs.onSurfaceVariant,
                )
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(cs.outline.copy(alpha = 0.3f)))

            if (servers.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("لا توجد سيرفرات متاحة لهذه القناة", color = cs.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(servers, key = { _, ch -> ch.id }) { idx, ch ->
                        ServerCard(
                            index = idx + 1,
                            channel = ch,
                            baseName = channelName,
                            isFav = ch.url in favs,
                            nowPlaying = ch.url == settings.lastUrl,
                            onPlay = {
                                PlayerActivity.start(
                                    ctx, ch.url, ch.name, ch.logo,
                                    scope = 1,
                                    playlistId = ch.playlistId,
                                    kind = kind,
                                    group = group,
                                    channelId = ch.id,
                                    num = ch.num,
                                )
                            },
                            onFav = { vm.toggleFavorite(ch.url, ch.name, ch.logo, ch.groupTitle) },
                            onCopy = {
                                clipboard.setText(AnnotatedString(ch.url))
                                vm.toast("تم نسخ رابط السيرفر")
                            },
                        )
                    }
                }
            }
        }
    }
}

// ───────────────────────── Favorites ─────────────────────────

@Composable
fun FavoritesScreen(vm: MainVM) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val hist by vm.history.collectAsStateWithLifecycle()
    val favUrls by vm.favoriteUrls.collectAsStateWithLifecycle()
    val q by vm.favQuery.collectAsStateWithLifecycle()
    var showHistory by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("قنواتي", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = cs.onBackground)
            Spacer(Modifier.width(10.dp))
            TextTab("المفضلة", !showHistory, 15.sp) { showHistory = false }
            TextTab("السجل", showHistory, 15.sp) { showHistory = true }
            Spacer(Modifier.weight(1f))
            if (showHistory && hist.isNotEmpty()) {
                TextButton(onClick = { vm.clearHistory() }) { Text("مسح السجل", color = cs.error) }
            }
        }
        if (showHistory) {
            if (hist.isEmpty()) {
                EmptyState("السجل فارغ", "القنوات اللي تشاهدها تظهر هنا")
                return@Column
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                items(hist, key = { it.url }) { h ->
                    ChannelRow(
                        num = null, name = h.name, group = h.group, logo = h.logo, isFav = h.url in favUrls,
                        onClick = { PlayerActivity.start(ctx, h.url, h.name, h.logo) },
                        onFav = { vm.toggleFavorite(h.url, h.name, h.logo, h.group) },
                    )
                }
            }
            return@Column
        }
        if (favs.isEmpty() && q.isEmpty()) {
            EmptyState("لا توجد قنوات مفضلة", "اضغط على النجمة بجانب أي قناة لإضافتها هنا")
            return@Column
        }
        AppTextField(
            value = q, onChange = { vm.favQuery.value = it }, placeholder = "ابحث في المفضلة…",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            leading = { Icon(Icons.Rounded.Search, null, tint = cs.onSurfaceVariant) },
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
            items(favs, key = { it.url }) { f ->
                ChannelRow(
                    num = null, name = f.name, group = f.groupTitle, logo = f.logo, isFav = true,
                    onClick = { PlayerActivity.start(ctx, f.url, f.name, f.logo, scope = 2) },
                    onFav = { vm.toggleFavorite(f.url, f.name, f.logo, f.groupTitle) },
                )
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
                onClick = onAdd, shape = RoundedCornerShape(10.dp),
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(cs.surface)
                        .border(0.5.dp, if (isActive) cs.primary.copy(alpha = 0.7f) else cs.outline.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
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
            Section("المظهر") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("تلقائي", s.mode == 0) { vm.setMode(0) }
                    Chip("نهاري", s.mode == 1) { vm.setMode(1) }
                    Chip("ليلي", s.mode == 2) { vm.setMode(2) }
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
                "iptv  •  الإصدار 1.0\nمشغّل فقط، المحتوى من القوائم التي تضيفها أنت.",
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
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(cs.outline.copy(alpha = 0.35f)))
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).height(14.dp).background(cs.primary))
            Spacer(Modifier.width(8.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = cs.onBackground)
        }
        Spacer(Modifier.height(10.dp))
        content()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ActionButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, cs.primary.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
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
