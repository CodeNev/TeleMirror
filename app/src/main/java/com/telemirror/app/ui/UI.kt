package com.telemirror.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.telemirror.app.data.Channel
import com.telemirror.app.data.DnsConfig
import com.telemirror.app.data.Post
import com.telemirror.app.vm.AppViewModel
import com.telemirror.app.vm.TeleRoxyViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ═══════════════ THEME ═══════════════
val SwampGreen      = Color(0xFF2D5A3D)
val SwampGreenLight = Color(0xFF4A8B62)
val SwampGreenMint  = Color(0xFFB8E0C4)
val DarkBg          = Color(0xFF0A0F0C)
val DarkSurface     = Color(0xFF131A15)
val DarkSurface2    = Color(0xFF1C241E)
val GlassWhite      = Color(0x14FFFFFF)
val GlassBorder     = Color(0x33B8E0C4)
val TextPrimary     = Color(0xFFE8F1EA)
val TextSecondary   = Color(0xFF8FA394)
val DangerRed       = Color(0xFFE57373)

private val DarkScheme = darkColorScheme(
    primary = SwampGreenLight, onPrimary = Color.White,
    primaryContainer = SwampGreen, onPrimaryContainer = SwampGreenMint,
    background = DarkBg, onBackground = TextPrimary,
    surface = DarkSurface, onSurface = TextPrimary,
    surfaceVariant = DarkSurface2, onSurfaceVariant = TextSecondary,
    outline = GlassBorder, error = DangerRed
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = TextPrimary),
    titleLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = TextPrimary),
    titleMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = TextPrimary),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 15.sp, color = TextPrimary, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 13.sp, color = TextSecondary),
    labelSmall = TextStyle(fontFamily = FontFamily.Default, fontSize = 11.sp, color = TextSecondary)
)

@Composable
fun TeleMirrorTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkScheme, typography = AppTypography, content = content)
}

// ═══════════════ COMPONENTS ═══════════════
@Composable
fun GlassPanel(modifier: Modifier = Modifier, corner: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .shadow(10.dp, RoundedCornerShape(corner), ambientColor = SwampGreen.copy(alpha = 0.4f))
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(GlassWhite, DarkSurface2.copy(alpha = 0.75f))))
            .border(1.dp, Brush.linearGradient(listOf(GlassBorder, GlassBorder.copy(alpha = 0.15f))), RoundedCornerShape(corner)),
        content = content
    )
}

@Composable
fun GlowFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f), label = "fabScale")
    Box(
        modifier = modifier.scale(scale).size(60.dp)
            .shadow(20.dp, RoundedCornerShape(50), ambientColor = SwampGreenLight)
            .clip(RoundedCornerShape(50))
            .background(Brush.linearGradient(listOf(SwampGreenLight, SwampGreen)))
            .border(1.dp, SwampGreenMint.copy(alpha = 0.5f), RoundedCornerShape(50)),
        contentAlignment = Alignment.Center
    ) {
        TextButton(
            onClick = onClick, interactionSource = source,
            modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(50),
            colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
        ) { Text("＋", style = MaterialTheme.typography.headlineMedium) }
    }
}

fun Int.toFa(): String = toString().map { if (it.isDigit()) "۰۱۲۳۴۵۶۷۸۹"[it - '0'] else it }.joinToString("")
fun Long.toFa(): String = toString().map { if (it.isDigit()) "۰۱۲۳۴۵۶۷۸۹"[it - '0'] else it }.joinToString("")

// ═══════════════ HOME ═══════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, onChannelOpen: (String) -> Unit) {
    val q by vm.search.collectAsStateWithLifecycle()
    val channels by vm.channels.collectAsStateWithLifecycle()
    val loading by vm.addLoading.collectAsStateWithLifecycle()
    val err by vm.addError.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(GlassWhite, DarkSurface2)))
                    .padding(horizontal = 16.dp)
            ) {
                TextField(
                    value = q, onValueChange = vm::onSearch, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("جستجوی کانال‌ها…", color = TextSecondary) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = SwampGreenMint) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true
                )
            }
            if (channels.isEmpty()) EmptyChannels()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(channels, key = { it.username }) { ch ->
                    ChannelRow(ch, onClick = { onChannelOpen(ch.username) }, onDelete = { vm.removeChannel(ch.username) })
                }
            }
        }
        GlowFab(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 100.dp)
        )
        AnimatedVisibility(
            visible = showAdd,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f)
        ) {
            AddChannelDialog(
                loading = loading, error = err,
                onDismiss = { showAdd = false; vm.clearAddError() },
                onAdd = { vm.addChannel(it) { showAdd = false } }
            )
        }
    }
}

@Composable
private fun ChannelRow(ch: Channel, onClick: () -> Unit, onDelete: () -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = ch.avatarUrl, contentDescription = null,
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(50)).background(SwampGreen)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(ch.title, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("@${ch.username}", style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, null, tint = DangerRed.copy(alpha = 0.8f)) }
        }
    }
}

@Composable
private fun EmptyChannels() {
    Column(Modifier.fillMaxWidth().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.AlternateEmail, null, tint = SwampGreenLight, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(12.dp))
        Text("هنوز کانالی اضافه نکرده‌اید", style = MaterialTheme.typography.titleMedium)
        Text("روی دکمه + بزنید و آیدی یا لینک کانال را وارد کنید", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AddChannelDialog(loading: Boolean, error: String?, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        GlassPanel(modifier = Modifier.fillMaxWidth(0.9f).clickable { }) {
            Column(Modifier.padding(20.dp)) {
                Text("افزودن کانال", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("آیدی یا لینک کانال") },
                    placeholder = { Text("@channel یا t.me/channel") },
                    singleLine = true, enabled = !loading
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, color = DangerRed, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, enabled = !loading) { Text("انصراف") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { if (input.isNotBlank()) onAdd(input) },
                        enabled = !loading && input.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = SwampGreen)
                    ) {
                        if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("افزودن")
                    }
                }
            }
        }
    }
}

// ═══════════════ CHANNEL SCREEN ═══════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelScreen(vm: AppViewModel, username: String, onBack: () -> Unit) {
    val posts by vm.postsFor(username).collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    LaunchedEffect(username) { vm.refreshChannel(username) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("@$username", fontWeight = FontWeight.SemiBold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } },
            actions = {
                IconButton(onClick = { vm.refreshChannel(username) }, enabled = !refreshing) {
                    if (refreshing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Refresh, null)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent, titleContentColor = TextPrimary,
                actionIconContentColor = SwampGreenMint, navigationIconContentColor = TextPrimary
            )
        )
        if (posts.isEmpty() && !refreshing) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("پستی برای نمایش نیست", color = TextSecondary)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) { items(posts, key = { it.id }) { PostCard(it) } }
    }
}

@Composable
private fun PostCard(p: Post) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            if (!p.text.isNullOrBlank()) {
                Text(p.text, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
            }
            p.imageUrl?.let { url ->
                AsyncImage(
                    model = url, contentDescription = null,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.FillWidth
                )
                Spacer(Modifier.height(8.dp))
            }
            p.videoUrl?.let { url ->
                Text("🎬 ویدئو: $url", style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDate(p.dateMillis), style = MaterialTheme.typography.labelSmall)
                Text("👁 ${p.views.toFa()}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale("fa")).format(Date(millis))

// ═══════════════ TELEROXY SCREEN ═══════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeleRoxyScreen(vm: TeleRoxyViewModel) {
    val configs by vm.configs.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val clip = LocalClipboardManager.current
    var showCustom by remember { mutableStateOf(false) }
    var customDns by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("TeleRoxy", style = MaterialTheme.typography.headlineMedium)
        Text("مسیر جایگزین دسترسی به منابع TeleMirror (نه VPN، نه Tunnel)",
            style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = vm::scan, enabled = !scanning,
                colors = ButtonDefaults.buttonColors(containerColor = SwampGreen),
                modifier = Modifier.weight(1f)
            ) {
                if (scanning) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (scanning) "در حال اسکن" else "اسکن خودکار DNS")
            }
            OutlinedButton(
                onClick = { showCustom = !showCustom },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SwampGreenMint)
            ) { Icon(Icons.Default.Add, null) }
        }
        if (progress.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(progress, style = MaterialTheme.typography.bodyMedium, color = SwampGreenMint)
        }
        if (showCustom) {
            Spacer(Modifier.height(10.dp))
            GlassPanel(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customDns, onValueChange = { customDns = it },
                        label = { Text("DNS دلخواه") }, placeholder = { Text("1.1.1.1") },
                        modifier = Modifier.weight(1f), singleLine = true
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { vm.testCustom(customDns); customDns = ""; showCustom = false },
                        enabled = customDns.isNotBlank() && !scanning,
                        colors = ButtonDefaults.buttonColors(containerColor = SwampGreen)
                    ) { Text("تست") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (configs.isEmpty() && !scanning) {
            Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                Text("هنوز DNS تأییدشده‌ای ندارید. اسکن را شروع کنید.",
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(configs, key = { it.dnsAddress }) { cfg ->
                DnsRow(
                    cfg = cfg,
                    onActivate = { vm.activate(cfg) },
                    onDeactivate = { vm.deactivate() },
                    onCopy = { clip.setText(AnnotatedString(cfg.shareCode)) },
                    onDelete = { vm.delete(cfg) }
                )
            }
        }
    }
}

@Composable
private fun DnsRow(cfg: DnsConfig, onActivate: () -> Unit, onDeactivate: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(cfg.dnsAddress, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (cfg.active) {
                        Spacer(Modifier.width(8.dp))
                        Surface(color = SwampGreen, shape = MaterialTheme.shapes.small) {
                            Text("  فعال  ", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text("${cfg.label} • ${cfg.latencyMs.toFa()}ms", style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onCopy) { Icon(Icons.Default.ContentCopy, null, tint = SwampGreenMint) }
            IconButton(onClick = if (cfg.active) onDeactivate else onActivate) {
                Icon(
                    if (cfg.active) Icons.Default.Close else Icons.Default.Check, null,
                    tint = if (cfg.active) DangerRed else SwampGreenMint
                )
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, null, tint = DangerRed.copy(alpha = 0.7f)) }
        }
    }
}

// ═══════════════ SETTINGS ═══════════════
@Composable
fun SettingsScreen(vm: AppViewModel) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("تنظیمات", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Palette, null, tint = SwampGreenMint)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("تم", style = MaterialTheme.typography.titleMedium)
                        Text("سبز لجنی تاریک (پیش‌فرض)", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Storage, null, tint = SwampGreenMint)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("مدیریت کش", style = MaterialTheme.typography.titleMedium)
                    Text("پست‌های ذخیره‌شده حذف می‌شوند", style = MaterialTheme.typography.bodyMedium)
                }
                Button(
                    onClick = vm::clearCache,
                    colors = ButtonDefaults.buttonColors(containerColor = SwampGreen)
                ) { Text("پاک‌سازی") }
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DeleteForever, null, tint = DangerRed)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("حذف همه داده‌ها", style = MaterialTheme.typography.titleMedium)
                    Text("کانال‌ها و پست‌ها حذف می‌شوند", style = MaterialTheme.typography.bodyMedium)
                }
                Button(
                    onClick = vm::clearAll,
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("حذف") }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("TeleMirror v1.0.0",
            modifier = Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.bodyMedium)
    }
}
