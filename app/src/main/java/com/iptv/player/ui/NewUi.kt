package com.iptv.player.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.iptv.player.data.CategoryItem
import com.iptv.player.data.Channel
import com.iptv.player.data.ChannelNameNormalizer
import com.iptv.player.data.Settings
import com.iptv.player.player.PlayerActivity

val Violet = Color(0xFF9B5CFF)
val Cyan = Color(0xFF22D3EE)
val LiveRed = Color(0xFFFF3B5C)
val Gold = Color(0xFFFFC24B)
val Grad = Brush.linearGradient(listOf(Color(0xFF4F7CFF), Violet))

/** One tap = playback. Neighbours (next/prev) follow the filter the user is looking at. */
fun playChannel(ctx: Context, c: Channel, kind: Int, group: String) {
    PlayerActivity.start(
        ctx, c.url, c.name, c.logo,
        scope = 1, playlistId = c.playlistId, kind = kind, group = group, channelId = c.id, num = c.num,
    )
}

// ------------------------------------------------------------------ channel info sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelInfoSheet(c: Channel, onMove: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val clip = LocalClipboardManager.current
    val ctx = LocalContext.current
    val quality = remember(c.id) { ChannelNameNormalizer.extractQualityTag(c.name) ?: "غير محدد" }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = cs.surface) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Logo(c.logo, c.name, 56.dp)
                Spacer(Modifier.width(12.dp))
                Text("معلومات القناة", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
            }
            if (onMove != null) {
                Spacer(Modifier.height(10.dp))
                Chip("نقل القناة لمكان تاني", true) { onMove() }
            }
            Spacer(Modifier.height(14.dp))
            val fields = listOf(
                "الاسم" to c.name,
                "رابط اللوجو" to (c.logo ?: "لا يوجد لوجو في القائمة"),
                "رابط البث (السيرفر)" to c.url,
                "التصنيف" to c.groupTitle,
                "الجودة" to quality,
            )
            fields.forEach { (label, value) ->
                val copyable = !(label == "رابط اللوجو" && c.logo == null)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(12.dp))
                        .background(cs.surfaceVariant).padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(label, fontSize = 11.sp, color = cs.onSurfaceVariant)
                        Text(value, fontSize = 13.sp, color = cs.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(enabled = copyable, onClick = {
                        clip.setText(AnnotatedString(value))
                        Toast.makeText(ctx, "تم نسخ: $label", Toast.LENGTH_SHORT).show()
                    }) { Icon(Icons.Rounded.ContentCopy, "نسخ $label", tint = if (copyable) cs.primary else cs.outline) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ pieces

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelItem(c: Channel, isFav: Boolean, onPlay: () -> Unit, onInfo: () -> Unit, onFav: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val q = remember(c.id) { ChannelNameNormalizer.extractQualityTag(c.name) }
    val displayName = remember(c.id, c.name, c.url) { ChannelNameNormalizer.displayName(c.name, c.url) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp)).background(cs.surface)
            .clickable(onClick = onPlay)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Logo(c.logo, displayName, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = cs.onSurface)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.groupTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                if (q != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(q, fontSize = 10.sp, color = Cyan, fontWeight = FontWeight.Bold,
                        modifier = Modifier.border(0.5.dp, Cyan, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
                }
            }
        }
        IconButton(onClick = onInfo) {
            Icon(Icons.Outlined.Info, "معلومات القناة", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onFav) {
            Icon(if (isFav) Icons.Rounded.Star else Icons.Outlined.StarBorder, null, tint = if (isFav) Gold else cs.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelTile(c: Channel, isFav: Boolean, onPlay: () -> Unit, onInfo: () -> Unit, onFav: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.padding(horizontal = 5.dp).width(112.dp).clip(RoundedCornerShape(22.dp)).background(cs.surface).clickable(onClick = onPlay).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val cleanC = remember(c.id, c.name, c.url) { ChannelNameNormalizer.displayName(c.name, c.url) }
        Box {
            Logo(c.logo, cleanC, 92.dp)
            Box(Modifier.align(Alignment.TopEnd).size(26.dp).clip(CircleShape).background(Color(0x99000000)).clickable(onClick = onFav), contentAlignment = Alignment.Center) {
                Icon(if (isFav) Icons.Rounded.Star else Icons.Outlined.StarBorder, "مفضلة", tint = if (isFav) Gold else Color.White, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(cleanC, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = cs.onSurface, lineHeight = 14.sp)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

@Composable
private fun KindTile(title: String, count: Int, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier
            .height(108.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.45f))))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        Text("$count", fontFamily = NumFont, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 30.sp)
    }
}

// ------------------------------------------------------------------ Home

@Composable
fun NewHomeScreen(vm: MainVM, s: Settings, onAdd: () -> Unit, goKind: (Int) -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val playlists = vm.playlists.collectAsStateWithLifecycle().value
    val active = vm.activePlaylist.collectAsStateWithLifecycle().value
    val home by vm.homeData.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val favs by vm.favoriteUrls.collectAsStateWithLifecycle()
    var info by remember { mutableStateOf<Channel?>(null) }
    val homeDrag = rememberDragReorderState()
    val homeHaptics = LocalHapticFeedback.current
    val homeGap = with(LocalDensity.current) { 8.dp.toPx() }

    if (playlists == null) return
    if (playlists.isEmpty() || active == null) {
        EmptyState("ابدأ بإضافة قائمة", "الصق رابط m3u أو اختر ملف من جهازك، وتظهر قنواتك هنا.", "إضافة قائمة", onAdd)
        return
    }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("IPTV", fontWeight = FontWeight.Black, fontSize = 30.sp, color = cs.onBackground)
                    Text(active.name, fontSize = 12.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    Modifier.size(46.dp).clip(CircleShape)
                        .background(cs.surface)
                        .clickable { goKind(0) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Search, "بحث", tint = cs.onSurface, modifier = Modifier.size(20.dp)) }
            }
        }
        item {
            val resumeUrl = s.lastUrl
            val first = home.live.firstOrNull()
            val hName = if (resumeUrl.isNotBlank()) s.lastName else first?.name
            val hLogo = if (resumeUrl.isNotBlank()) s.lastLogo.ifBlank { null } else first?.logo
            if (hName != null) {
                val cleanHero = remember(hName, resumeUrl) { ChannelNameNormalizer.displayName(hName, resumeUrl.ifBlank { first?.url }) }
                ResumeHero(cleanHero, hLogo) {
                    if (resumeUrl.isNotBlank()) PlayerActivity.start(ctx, resumeUrl, cleanHero, hLogo)
                    else first?.let { playChannel(ctx, it, 0, "") }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KindTile("مباشر", home.counts[0] ?: 0, cs.primary, Modifier.weight(1f)) { goKind(0) }
                KindTile("أفلام", home.counts[1] ?: 0, cs.secondary, Modifier.weight(1f)) { goKind(1) }
                KindTile("مسلسلات", home.counts[2] ?: 0, Color(0xFF10C98F), Modifier.weight(1f)) { goKind(2) }
            }
        }
        if (history.isNotEmpty()) {
            item { SectionTitle("شاهدتها مؤخرًا") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp)) {
                    items(history.take(12), key = { it.url }) { h ->
                        Column(
                            Modifier.width(86.dp).clip(RoundedCornerShape(14.dp))
                                .clickable { PlayerActivity.start(ctx, h.url, h.name, h.logo) }.padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val cleanH = remember(h.name, h.url) { ChannelNameNormalizer.displayName(h.name, h.url) }
                            Logo(h.logo, cleanH, 60.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(cleanH, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = cs.onSurface, lineHeight = 14.sp)
                        }
                    }
                }
            }
        }
        if (home.live.isNotEmpty()) {
            item { SectionTitle(if (homeDrag.dragging()) "اسحب لمكانها الجديد" else "القنوات") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp)) {
                    itemsIndexed(home.live, key = { _, c -> c.id }) { idx, c ->
                        Box(
                            Modifier.dragReorder(
                                homeDrag, idx, home.live.size, homeHaptics,
                                gapX = homeGap, horizontal = true,
                            ) { from, to ->
                                if (from in home.live.indices && to in home.live.indices) {
                                    vm.moveChannel(home.live[from], home.live[to])
                                }
                            },
                        ) {
                            ChannelTile(c, c.url in favs, onPlay = {
                                playChannel(ctx, c, 0, "")
                            }, onInfo = { info = c }, onFav = { vm.toggleFavorite(c.url, c.name, c.logo, c.groupTitle) })
                        }
                    }
                }
            }
        }
    }
    info?.let { ch -> ChannelInfoSheet(ch) { info = null } }
}

// ------------------------------------------------------------------ Live / Movies / Series

@Composable
fun BrowseScreen(vm: MainVM, kindArg: Int) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    LaunchedEffect(kindArg) { vm.setKind(kindArg); vm.query.value = "" }
    val group by vm.group.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val sortAlpha = vm.settings.collectAsStateWithLifecycle().value?.sortAlpha == true
    val favs by vm.favoriteUrls.collectAsStateWithLifecycle()
    val items = vm.channels.collectAsLazyPagingItems()
    var showCats by rememberSaveable { mutableStateOf(false) }
    var info by remember { mutableStateOf<Channel?>(null) }
    val drag = rememberDragReorderState()
    val haptics = LocalHapticFeedback.current
    val gapPx = with(LocalDensity.current) { 10.dp.toPx() }
    val title = when (kindArg) { 0 -> "مباشر"; 1 -> "أفلام"; else -> "مسلسلات" }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = cs.onSurface, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp))
        AppTextField(
            value = query, onChange = { vm.query.value = it }, placeholder = "ابحث في $title",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            leading = { Icon(Icons.Rounded.Search, null, tint = cs.onSurfaceVariant) },
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Chip("ترتيب أ-ي", sortAlpha) { vm.setSortAlpha(!sortAlpha) } }
            item { Chip("التصنيفات", showCats) { showCats = !showCats } }
            item { Chip("الكل", group.isEmpty() && !showCats) { vm.setGroup(""); showCats = false } }
            items(cats.take(60), key = { it.title }) { c ->
                Chip("${c.title} (${c.cnt})", group == c.title && !showCats) { vm.setGroup(c.title); showCats = false }
            }
        }
        Spacer(Modifier.height(6.dp))
        if (drag.dragging()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("اسحب لمكانها الجديد ثم ارفع إيدك", color = cs.primary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Chip("إلغاء", false) { drag.cancel() }
            }
        }
        if (showCats) {
            CategoryGrid(cats) { vm.setGroup(it); showCats = false }
        } else if (kindArg == 0) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                items(items.itemCount, key = items.itemKey { it.id }) { i ->
                    val c = items[i]
                    if (c != null) Box(
                        Modifier.dragReorder(drag, i, items.itemCount, haptics) { from, to ->
                            val a = items.peek(from)
                            val b = items.peek(to)
                            if (a != null && b != null) vm.moveChannel(a, b)
                        },
                    ) {
                        ChannelItem(
                            c, c.url in favs,
                            onPlay = { playChannel(ctx, c, kindArg, group) },
                            onInfo = { info = c },
                            onFav = { vm.toggleFavorite(c.url, c.name, c.logo, c.groupTitle) },
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                GridCells.Fixed(3), Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items.itemCount, key = items.itemKey { it.id }) { i ->
                    val c = items[i]
                    if (c != null) Box(
                        Modifier.dragReorder(
                            drag, i, items.itemCount, haptics,
                            cols = 3, gapX = gapPx, gapY = gapPx,
                        ) { from, to ->
                            val a = items.peek(from)
                            val b = items.peek(to)
                            if (a != null && b != null) vm.moveChannel(a, b)
                        },
                    ) {
                        PosterTile(c.name, c.logo, c.url in favs,
                            onClick = { playChannel(ctx, c, kindArg, group) },
                            onFav = { vm.toggleFavorite(c.url, c.name, c.logo, c.groupTitle) },
                            onInfo = { info = c })
                    }
                }
            }
        }
    }
    info?.let { ch -> ChannelInfoSheet(ch) { info = null } }
}

@Composable
private fun CategoryGrid(cats: List<CategoryItem>, onPick: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val brushes = listOf(
        Brush.linearGradient(listOf(Color(0xFF3B6BFF), Violet)),
        Brush.linearGradient(listOf(Color(0xFFFF4D8D), Color(0xFFFF9150))),
        Brush.linearGradient(listOf(Color(0xFF14B8A6), Color(0xFF3B82F6))),
        Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFFEC4899))),
    )
    LazyVerticalGrid(
        GridCells.Fixed(2), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (cats.isEmpty()) item(span = { GridItemSpan(2) }) { Text("لا توجد تصنيفات", color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp)) }
        gridItems(cats, key = { it.title }) { c ->
            val idx = (c.title.hashCode() and 0x7fffffff) % brushes.size
            Row(
                Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(22.dp)).background(brushes[idx])
                    .clickable { onPick(c.title) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(c.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${c.cnt} قناة", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                }
                if (!c.sampleLogo.isNullOrBlank()) Logo(c.sampleLogo, c.title, 40.dp)
            }
        }
    }
}
