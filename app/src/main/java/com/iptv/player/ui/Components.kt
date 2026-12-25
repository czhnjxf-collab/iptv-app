package com.iptv.player.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.iptv.player.R
import com.iptv.player.data.Channel
import com.iptv.player.data.ChannelNameNormalizer
import com.iptv.player.data.Repo

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) cs.primary else Color.Transparent)
            .border(1.dp, if (selected) cs.primary else cs.outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) cs.onPrimary else cs.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
fun Logo(url: String?, name: String, size: Dp = 52.dp) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).clip(RoundedCornerShape(16.dp)).background(cs.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        var ok by remember(url) { mutableStateOf(false) }
        if (!ok) {
            Text(
                name.trim().take(1).uppercase(),
                color = cs.primary, fontWeight = FontWeight.Bold, fontSize = 20.sp,
            )
        }
        if (!url.isNullOrBlank()) {
            val ctx = LocalContext.current
            val req = remember(url) { ImageRequest.Builder(ctx).data(url).size(128).build() }
            AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { ok = true },
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        }
    }
}

/** Text tab with an accent underline: used for categories instead of pills. */
@Composable
fun TextTab(text: String, selected: Boolean, size: androidx.compose.ui.unit.TextUnit = 15.sp, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val w by animateDpAsState(if (selected) 24.dp else 0.dp, label = "tab")
    Column(
        Modifier.clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text, fontSize = size,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) cs.onBackground else cs.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Box(Modifier.height(2.dp).width(w).background(cs.primary))
    }
}

fun formatServerCount(count: Int): String = when {
    count <= 1 -> "سيرفر 1"
    count == 2 -> "سيرفران"
    count in 3..10 -> "$count سيرفرات"
    else -> "$count سيرفر"
}

/** Row on the Channel Names page: logo, clean channel name, category, server count badge, delete, chevron. */
@Composable
fun ChannelNameRow(
    name: String,
    group: String,
    logo: String?,
    serverCount: Int,
    isDragged: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (isDragged) Modifier.background(cs.surface).background(cs.primary.copy(alpha = 0.14f))
                else Modifier
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Logo(logo, name, 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = if (isDragged) cs.primary else cs.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    group,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 12.sp,
                    color = cs.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                formatServerCount(serverCount),
                fontSize = 12.sp,
                color = cs.onSurfaceVariant,
                maxLines = 1,
            )
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف القناة",
                        tint = cs.error.copy(alpha = 0.8f),
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Icon(
                Icons.Rounded.ChevronLeft,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Box(Modifier.fillMaxWidth().padding(start = 74.dp).height(0.5.dp).background(cs.outline.copy(alpha = 0.3f)))
    }
}

/** Card on the Channel Servers page representing one playable server/link for the selected channel. */
@Composable
fun ServerCard(
    index: Int,
    channel: Channel,
    baseName: String,
    isFav: Boolean,
    nowPlaying: Boolean,
    onPlay: () -> Unit,
    onFav: () -> Unit,
    onCopy: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val quality = remember(channel.name) { ChannelNameNormalizer.extractQualityTag(channel.name) }
    val host = remember(channel.url) { ChannelNameNormalizer.extractHost(channel.url) }
    val format = remember(channel.url) { ChannelNameNormalizer.extractFormatTag(channel.url) }
    val showRawName = remember(channel.name, baseName) {
        channel.name.trim().isNotEmpty() && !channel.name.trim().equals(baseName.trim(), ignoreCase = true)
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (nowPlaying) cs.primary.copy(alpha = 0.10f) else cs.surface)
            .then(
                if (nowPlaying) Modifier.border(1.dp, cs.primary, RoundedCornerShape(18.dp))
                else Modifier.border(0.5.dp, cs.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            )
            .clickable(onClick = onPlay)
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (nowPlaying) cs.primary else cs.onSurface.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = if (nowPlaying) cs.onPrimary else cs.onSurface,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "سيرفر $index",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (nowPlaying) cs.primary else cs.onSurface,
                )
                if (quality != null) {
                    SmallTag(quality, cs.primary.copy(alpha = 0.16f), cs.primary)
                }
                SmallTag(format, cs.onSurface.copy(alpha = 0.08f), cs.onSurfaceVariant)
            }
            if (showRawName) {
                Spacer(Modifier.height(2.dp))
                Text(
                    channel.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                    color = cs.onSurface.copy(alpha = 0.85f),
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (nowPlaying) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(cs.primary))
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    if (nowPlaying) "$host  •  آخر تشغيل" else host,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    color = if (nowPlaying) cs.primary else cs.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onCopy) {
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
        }
        IconButton(onClick = onFav) {
            Icon(
                if (isFav) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                contentDescription = null,
                tint = if (isFav) cs.primary else cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SmallTag(text: String, bg: Color, fg: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}

/** A channel as a tuner entry: number, logo, name. Flat row with a hairline, no card. */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun ChannelRow(
    num: Int?,
    name: String,
    group: String,
    logo: String?,
    isFav: Boolean,
    nowPlaying: Boolean = false,
    showFav: Boolean = true,
    onClick: () -> Unit,
    onFav: () -> Unit,
    onInfo: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val displayName = remember(name) { ChannelNameNormalizer.cleanDisplayName(name).ifBlank { name } }
    val cardShape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(cardShape)
            .background(if (nowPlaying) cs.primary.copy(alpha = 0.12f) else cs.surface)
            .border(
                0.75.dp,
                if (nowPlaying) cs.primary.copy(alpha = 0.7f) else cs.outline.copy(alpha = 0.38f),
                cardShape,
            )
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (num != null && num > 0) {
            Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterStart) {
                val label = remember(num) { "%03d".format(num) }
                Text(
                    label,
                    fontFamily = NumFont,
                    fontSize = if (num > 999) 14.sp else 18.sp,
                    color = if (nowPlaying) cs.primary else cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Logo(logo, displayName, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (nowPlaying) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(cs.primary))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (nowPlaying) cs.primary else cs.onSurface,
                )
            }
            if (group.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    group,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 12.sp,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        onInfo?.let { info ->
            IconButton(onClick = info) {
                Icon(Icons.Outlined.Info, "معلومات القناة", tint = cs.onSurfaceVariant)
            }
        }
        if (showFav) {
            IconButton(onClick = onFav) {
                Icon(
                    if (isFav) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                    contentDescription = null,
                    tint = if (isFav) cs.primary else cs.onSurfaceVariant,
                )
            }
        } else {
            Spacer(Modifier.width(6.dp))
        }
    }
}

/** Movie / series poster: portrait tile, title over a legibility scrim. */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun PosterTile(name: String, poster: String?, isFav: Boolean, onClick: () -> Unit, onFav: () -> Unit, onInfo: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(18.dp))
            .background(cs.surface)
            .clickable(onClick = onClick),
    ) {
        var ok by remember(poster) { mutableStateOf(false) }
        if (!ok) {
            Text(
                name.trim().take(1).uppercase(), color = cs.primary, fontWeight = FontWeight.Bold, fontSize = 34.sp,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        if (!poster.isNullOrBlank()) {
            val ctx = LocalContext.current
            val req = remember(poster) { ImageRequest.Builder(ctx).data(poster).size(240, 360).build() }
            AsyncImage(
                model = req, contentDescription = null, contentScale = ContentScale.Crop,
                onSuccess = { ok = true }, modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000))))
                .padding(start = 8.dp, end = 8.dp, top = 26.dp, bottom = 8.dp),
        ) {
            Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.align(Alignment.TopEnd).clickable(onClick = onFav).padding(7.dp)) {
            Icon(
                if (isFav) Icons.Rounded.Star else Icons.Outlined.StarBorder, null,
                tint = if (isFav) cs.primary else Color.White, modifier = Modifier.size(20.dp),
            )
        }
        onInfo?.let { info ->
            Box(Modifier.align(Alignment.TopStart).clickable(onClick = info).padding(7.dp)) {
                Icon(Icons.Outlined.Info, "معلومات القناة", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** The one loud element on Home: what you were watching. Flat panel, accent bar on the leading edge. */
@Composable
fun ResumeHero(name: String, logo: String?, onPlay: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(cs.surface)
            .clickable(onClick = onPlay),
    ) {
        Image(
            painterResource(R.drawable.home_banner), null,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f), contentScale = ContentScale.Crop,
        )
        Column(Modifier.padding(18.dp)) {
        Logo(logo, name, 56.dp)
        Spacer(Modifier.height(10.dp))
        Text("تابع من حيث وقفت", fontSize = 13.sp, color = cs.onSurfaceVariant)
        Text(name, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = cs.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(cs.primary).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.PlayArrow, null, tint = cs.onPrimary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text("شاهد الآن", color = cs.onPrimary, fontWeight = FontWeight.Bold)
        }
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(painterResource(R.drawable.empty_tv), null, Modifier.size(150.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = cs.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, fontSize = 14.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
            ) { Text(actionLabel, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
    ) { content() }
}

@Composable
fun AppTextField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    leading: @Composable (() -> Unit)? = null,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
) {
    val cs = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder, color = cs.onSurfaceVariant) },
        singleLine = singleLine,
        leadingIcon = leading,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedContainerColor = cs.surface,
            unfocusedContainerColor = cs.surface,
            focusedBorderColor = cs.primary,
            unfocusedBorderColor = cs.outline.copy(alpha = 0.4f),
            cursorColor = cs.primary,
        ),
    )
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { AppTextField(text, { text = it }, label, Modifier.fillMaxWidth()) },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text.trim()) }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
fun AddPlaylistDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    onSaveUrl: (name: String, url: String) -> Unit,
    onPickFile: () -> Unit,
    onPickVideo: () -> Unit = {},
) {
    var xtream by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var server by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قائمة أو بث مباشر", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("رابط m3u / بث / فيديو", !xtream) { xtream = false; err = null }
                    Chip("Xtream", xtream) { xtream = true; err = null }
                }
                AppTextField(name, { name = it }, "الاسم (اختياري)", Modifier.fillMaxWidth())
                if (!xtream) {
                    AppTextField(url, { url = it; err = null }, "رابط m3u / m3u8 / ts / بث مباشر / فيديو", Modifier.fillMaxWidth(), singleLine = false)
                } else {
                    AppTextField(server, { server = it; err = null }, "السيرفر مثال: http://host:8080", Modifier.fillMaxWidth())
                    AppTextField(user, { user = it; err = null }, "اسم المستخدم", Modifier.fillMaxWidth())
                    AppTextField(pass, { pass = it; err = null }, "كلمة المرور", Modifier.fillMaxWidth())
                }
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onPickFile) { Text("اختيار ملف") }
                    TextButton(onClick = onPickVideo) { Text("تشغيل فيديو من الجهاز") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val u: String
                if (xtream) {
                    var sv = Repo.cleanUrl(server).trimEnd('/')
                    if (sv.isEmpty() || user.isBlank() || pass.isBlank()) {
                        err = "املأ السيرفر واسم المستخدم وكلمة المرور"
                        return@TextButton
                    }
                    if (!sv.startsWith("http://", true) && !sv.startsWith("https://", true)) sv = "http://$sv"
                    u = "$sv/get.php?username=${android.net.Uri.encode(user.trim())}" +
                        "&password=${android.net.Uri.encode(pass.trim())}&type=m3u_plus&output=ts"
                } else {
                    u = Repo.cleanUrl(url)
                    val okScheme = u.startsWith("http://", true) || u.startsWith("https://", true) ||
                        Repo.isDirectStreamProtocol(u)
                    if (!okScheme) {
                        err = "الرابط لازم يبدأ بـ http أو https أو rtsp أو rtmp"
                        return@TextButton
                    }
                }
                val n = name.trim().ifBlank {
                    ChannelNameNormalizer.suggestNameFromUrl(u) ?: "قائمتي"
                }
                onSaveUrl(n, u)
            }) { Text("حفظ وتحميل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
