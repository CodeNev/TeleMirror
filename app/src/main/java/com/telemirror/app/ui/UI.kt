package com.telemirror.app.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.telemirror.app.data.*
import com.telemirror.app.vm.AppViewModel
import com.telemirror.app.vm.TeleRoxyViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ═══════════════ Color Palettes ═══════════════
enum class AppThemePreset(
    val key: String, val label: String,
    val primary: Long, val primaryLight: Long, val mint: Long
) {
    GREEN("green", "سبز لجنی", 0xFF2D5A3D, 0xFF4A8B62, 0xFFB8E0C4),
    BLUE("blue", "آبی اقیانوس", 0xFF1E3A5F, 0xFF2E6BB0, 0xFF8FC7F0),
    PURPLE("purple", "بنفش شب", 0xFF3D2D5A, 0xFF6A4A8B, 0xFFC4B8E0),
    RED("red", "قرمز آتشین", 0xFF5A2D2D, 0xFF8B4A4A, 0xFFE0B8B8),
    AMBER("amber", "کهربایی", 0xFF5A4A2D, 0xFF8B704A, 0xFFE0D0B8);
    companion object { fun byKey(k: String) = values().find { it.key == k } ?: GREEN }
}

// ═══════════════ Static colors ═══════════════
val DarkBg       = Color(0xFF0A0F0C)
val DarkSurface  = Color(0xFF161E18)
val DarkSurface2 = Color(0xFF1E281F)
val GlassWhite   = Color(0x1AFFFFFF)
val TextPrimary  = Color(0xFFE8F1EA)
val TextSecondary= Color(0xFF8FA394)
val DangerRed    = Color(0xFFE57373)

// ═══════════════ Theme ═══════════════
private val AppTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = TextPrimary),
    titleLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = TextPrimary),
    titleMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = TextPrimary),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 15.sp, color = TextPrimary, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 13.sp, color = TextSecondary),
    labelSmall = TextStyle(fontFamily = FontFamily.Default, fontSize = 11.sp, color = TextSecondary)
)

@Composable
fun TeleMirrorTheme(themeKey: String, content: @Composable () -> Unit) {
    val p = AppThemePreset.byKey(themeKey)
    val scheme = darkColorScheme(
        primary = Color(p.primaryLight),
        onPrimary = Color.White,
        primaryContainer = Color(p.primary),
        onPrimaryContainer = Color(p.mint),
        background = DarkBg, onBackground = TextPrimary,
        surface = DarkSurface, onSurface = TextPrimary,
        surfaceVariant = DarkSurface2, onSurfaceVariant = TextSecondary,
        outline = Color(p.mint).copy(alpha = 0.35f),
        error = DangerRed
    )
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
}

// ═══════════════ Components ═══════════════
@Composable
fun GlassPanel(modifier: Modifier = Modifier, corner: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val accent = MaterialTheme.colorScheme.primaryContainer
    Column(
        modifier = modifier
            .shadow(10.dp, RoundedCornerShape(corner), ambientColor = accent.copy(alpha = 0.4f))
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(GlassWhite, DarkSurface2.copy(alpha = 0.85f))))
            .border(1.dp, Brush.linearGradient(listOf(
                MaterialTheme.colorScheme.outline,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
            )), RoundedCornerShape(corner)),
        content = content
    )
}

@Composable
fun GlowFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f), label = "fab")
    val c1 = MaterialTheme.colorScheme.primary
    val c2 = MaterialTheme.colorScheme.primaryContainer
    Box(
        modifier = modifier.scale(scale).size(60.dp)
            .shadow(20.dp, CircleShape, ambientColor = c1)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(c1, c2)))
            .border(1.dp, MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        TextButton(onClick = onClick, interactionSource = source,
            modifier = Modifier.fillMaxSize(), shape = CircleShape,
            colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
            Text("＋", style = MaterialTheme.typography.headlineMedium)
        }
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
    val note by vm.savedNote.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var showNote by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // Search bar
            Box(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(GlassWhite, DarkSurface2)))
                    .padding(horizontal = 16.dp)
            ) {
                TextField(
                    value = q, onValueChange = vm::onSearch, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("جستجوی کانال‌ها…", color = TextSecondary) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true
                )
            }

            // Pinned note
            PinnedNoteCard(note = note, onClick = { showNote = true })

            if (channels.isEmpty()) EmptyChannels()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(channels, key = { it.username }) { ch ->
                    ChannelRow(ch, onClick = { onChannelOpen(ch.username) }, onDelete = { vm.removeChannel(ch.username) })
                }
            }
        }
        GlowFab(onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 100.dp))

        AnimatedVisibility(
            visible = showAdd,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f)
        ) { AddChannelDialog(loading, err, onDismiss = { showAdd = false; vm.clearAddError() },
            onAdd = { vm.addChannel(it) { showAdd = false } }) }

        AnimatedVisibility(
            visible = showNote,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f)
        ) { EditNoteDialog(current = note?.content ?: "", onDismiss = { showNote = false },
            onSave = { vm.saveNote(it); showNote = false },
            onClear = { vm.clearNote(); showNote = false }) }
    }
}

@Composable
private fun PinnedNoteCard(note: SavedNote?, onClick: () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clickable { onClick() }) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (note != null && note.content.isNotBlank()) {
                    Text(note.content, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text("یادداشت پین‌شده", style = MaterialTheme.typography.titleMedium)
                    Text("برای افزودن کلیک کنید", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Icon(Icons.Default.Edit, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun EditNoteDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit, onClear: () -> Unit) {
    var text by remember { mutableStateOf(current) }
    // پس‌زمینه Solid (نه شفاف) برای خوانایی بهتر
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable { onDismiss() },
        contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.9f).clickable { },
            color = DarkSurface, tonalElevation = 12.dp,
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("یادداشت پین‌شده", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text("همیشه بالای صفحه نمایش داده می‌شود", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                    label = { Text("متن یادداشت") }, maxLines = 8
                )
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (current.isNotBlank())
                        TextButton(onClick = onClear) { Text("پاک‌کردن", color = DangerRed) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("انصراف") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { onSave(text) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) { Text("ذخیره") }
                }
            }
        }
    }
}

@Composable
private fun ChannelRow(ch: Channel, onClick: () -> Unit, onDelete: () -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = ch.avatarUrl, contentDescription = null,
                modifier = Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(ch.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("@${ch.username}", style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, null, tint = DangerRed.copy(alpha = 0.8f)) }
        }
    }
}

@Composable
private fun EmptyChannels() {
    Column(Modifier.fillMaxWidth().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.AlternateEmail, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(12.dp))
        Text("هنوز کانالی اضافه نکرده‌اید", style = MaterialTheme.typography.titleMedium)
        Text("روی دکمه + بزنید و آیدی یا لینک کانال را وارد کنید", style = MaterialTheme.typography.bodyMedium)
    }
}

// ✅ دیالوگ افزودن کانال — پس‌زمینه Solid (نه شفاف)
@Composable
private fun AddChannelDialog(loading: Boolean, error: String?, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable { onDismiss() },
        contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).clickable { },
            color = DarkSurface, tonalElevation = 12.dp,
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("افزودن کانال", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("آیدی یا لینک کانال") },
                    placeholder = { Text("@channel یا t.me/channel") },
                    singleLine = true, enabled = !loading,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = DarkSurface2, unfocusedContainerColor = DarkSurface2
                    )
                )
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(color = DangerRed.copy(alpha = 0.15f), shape = RoundedCornerShape(8.dp)) {
                        Text(error, color = DangerRed, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(10.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, enabled = !loading) { Text("انصراف") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { if (input.isNotBlank()) onAdd(input) },
                        enabled = !loading && input.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("افزودن")
                    }
                }
            }
        }
    }
}

// ═══════════════ CHANNEL ═══════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelScreen(vm: AppViewModel, username: String, onBack: () -> Unit) {
    val posts by vm.postsFor(username).collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    var search by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    LaunchedEffect(username) { vm.refreshChannel(username) }
    val filtered = remember(posts, search) {
        if (search.isBlank()) posts else posts.filter { it.text?.contains(search, true) == true }
    }
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { if (showSearch) OutlinedTextField(
                value = search, onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(), placeholder = { Text("جستجو در پست‌ها…") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = DarkSurface2, unfocusedContainerColor = DarkSurface2
                )
            ) else Text("@$username", fontWeight = FontWeight.SemiBold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } },
            actions = {
                IconButton(onClick = { showSearch = !showSearch; if (!showSearch) search = "" }) {
                    Icon(if (showSearch) Icons.Default.Close else Icons.Default.Search, null)
                }
                IconButton(onClick = { vm.refreshChannel(username) }, enabled = !refreshing) {
                    if (refreshing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Refresh, null)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent, titleContentColor = TextPrimary,
                actionIconContentColor = MaterialTheme.colorScheme.primary,
                navigationIconContentColor = TextPrimary
            )
        )
        if (filtered.isEmpty() && !refreshing) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Inbox, null, tint = TextSecondary, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(if (search.isNotBlank()) "نتیجه‌ای یافت نشد" else "پستی برای نمایش نیست",
                        color = TextSecondary)
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filtered, key = { it.id }) { p ->
                PostCard(
                    p = p,
                    onCopy = { clip.setText(AnnotatedString(p.text ?: "")) },
                    onShare = {
                        val i = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "${p.text}\n\nhttps://t.me/$username/${p.postId}")
                        }
                        ctx.startActivity(Intent.createChooser(i, "اشتراک‌گذاری"))
                    },
                    onOpenTelegram = {
                        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/$username/${p.postId}"))
                        ctx.startActivity(i)
                    }
                )
            }
        }
    }
}

@Composable
private fun PostCard(p: Post, onCopy: () -> Unit, onShare: () -> Unit, onOpenTelegram: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            if (!p.text.isNullOrBlank()) {
                Text(p.text, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
            }
            p.imageUrl?.let { url ->
                AsyncImage(model = url, contentDescription = null,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.FillWidth)
                Spacer(Modifier.height(8.dp))
            }
            p.videoUrl?.let { url ->
                Text("🎬 ویدئو: $url", style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Row {
                    Text(formatDate(p.dateMillis), style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.width(12.dp))
                    Text("👁 ${p.views.toFa()}", style = MaterialTheme.typography.labelSmall)
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, null, tint = TextSecondary)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("کپی متن") },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                            onClick = { onCopy(); menu = false })
                        DropdownMenuItem(text = { Text("اشتراک‌گذاری") },
                            leadingIcon = { Icon(Icons.Default.Share, null) },
                            onClick = { onShare(); menu = false })
                        DropdownMenuItem(text = { Text("باز در تلگرام") },
                            leadingIcon = { Icon(Icons.Default.OpenInNew, null) },
                            onClick = { onOpenTelegram(); menu = false })
                    }
                }
            }
        }
    }
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale("fa")).format(Date(millis))

// ═══════════════ TELEROXY ═══════════════
@Composable
fun TeleRoxyScreen(vm: TeleRoxyViewModel) {
    val configs by vm.configs.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val clip = LocalClipboardManager.current
    var showCustom by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var customDns by remember { mutableStateOf("") }
    var importCode by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("TeleRoxy", style = MaterialTheme.typography.headlineMedium)
        Text("مسیر جایگزین دسترسی به منابع TeleMirror", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = vm::scan, enabled = !scanning,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f)) {
                if (scanning) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (scanning) "در حال اسکن" else "اسکن خودکار")
            }
            OutlinedButton(onClick = { showCustom = !showCustom },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
            ) { Icon(Icons.Default.Add, null) }
            OutlinedButton(onClick = { showImport = !showImport },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
            ) { Icon(Icons.Default.Download, null) }
        }
        if (progress.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(progress, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (showCustom) {
            Spacer(Modifier.height(10.dp))
            Surface(color = DarkSurface, shape = RoundedCornerShape(14.dp), tonalElevation = 8.dp) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = customDns, onValueChange = { customDns = it },
                        label = { Text("DNS دلخواه") }, placeholder = { Text("1.1.1.1") },
                        modifier = Modifier.weight(1f), singleLine = true)
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { vm.testCustom(customDns); customDns = ""; showCustom = false },
                        enabled = customDns.isNotBlank() && !scanning,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) { Text("تست") }
                }
            }
        }
        if (showImport) {
            Spacer(Modifier.height(10.dp))
            Surface(color = DarkSurface, shape = RoundedCornerShape(14.dp), tonalElevation = 8.dp) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = importCode, onValueChange = { importCode = it },
                        label = { Text("کد TeleRoxy") }, placeholder = { Text("TeleRoxy://?DNS=…") },
                        modifier = Modifier.weight(1f), singleLine = true)
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { vm.importCode(importCode); importCode = ""; showImport = false },
                        enabled = importCode.isNotBlank() && !scanning,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) { Text("ایمپورت") }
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
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(configs, key = { it.dnsAddress }) { cfg ->
                DnsRow(cfg, onActivate = { vm.activate(cfg) }, onDeactivate = { vm.deactivate() },
                    onCopy = { clip.setText(AnnotatedString(cfg.shareCode)) }, onDelete = { vm.delete(cfg) })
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
                        Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(6.dp)) {
                            Text(" فعال ", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text("${cfg.label} • ${cfg.latencyMs.toFa()}ms", style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onCopy) { Icon(Icons.Default.ContentCopy, null, tint = MaterialTheme.colorScheme.primary) }
            IconButton(onClick = if (cfg.active) onDeactivate else onActivate) {
                Icon(if (cfg.active) Icons.Default.Close else Icons.Default.Check, null,
                    tint = if (cfg.active) DangerRed else MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, null, tint = DangerRed.copy(alpha = 0.7f)) }
        }
    }
}

// ═══════════════ LOCK SCREEN ═══════════════
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(DarkBg).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(16.dp))
        Text("قفل برنامه", style = MaterialTheme.typography.headlineMedium)
        Text("رمز ۴ رقمی را وارد کنید", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) { pin = it; error = false } },
            modifier = Modifier.width(200.dp),
            textStyle = MaterialTheme.typography.headlineMedium.copy(
                color = TextPrimary, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = error, singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = DarkSurface, unfocusedContainerColor = DarkSurface
            )
        )
        if (error) { Spacer(Modifier.height(8.dp)); Text("رمز اشتباه است", color = DangerRed) }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { if (Prefs.verifyPin(pin)) onUnlock() else { error = true; pin = "" } },
            enabled = pin.length == 4,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.width(200.dp)
        ) { Text("باز کردن") }
    }
}

// ═══════════════ SETTINGS ═══════════════
@Composable
fun SettingsScreen(vm: AppViewModel, currentTheme: String, onThemeChange: (String) -> Unit, onLockChanged: () -> Unit) {
    val ctx = LocalContext.current
    val diagnose by vm.diagnose.collectAsStateWithLifecycle()
    val diagnosing by vm.diagnosing.collectAsStateWithLifecycle()
    var showTheme by remember { mutableStateOf(false) }
    var showPin by remember { mutableStateOf(false) }
    var lockEnabled by remember { mutableStateOf(Prefs.lockEnabled()) }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp).verticalScroll(
        androidx.compose.foundation.rememberScrollState()
    ), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("تنظیمات", style = MaterialTheme.typography.headlineMedium)

        // Theme
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp).fillMaxWidth().clickable { showTheme = true },
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Palette, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("تم", style = MaterialTheme.typography.titleMedium)
                    Text(AppThemePreset.byKey(currentTheme).label, style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.Default.ChevronLeft, null, tint = TextSecondary)
            }
        }

        // Lock
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("قفل برنامه", style = MaterialTheme.typography.titleMedium)
                    Text(if (lockEnabled) "فعال (۴ رقمی)" else "غیرفعال", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(checked = lockEnabled, onCheckedChange = { on ->
                    if (on) showPin = true
                    else { Prefs.setLockEnabled(false); Prefs.setPinHash(null); lockEnabled = false; onLockChanged() }
                }, colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary))
            }
        }

        // Diagnose
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NetworkCheck, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("تست اتصال", style = MaterialTheme.typography.titleMedium)
                        Text("بررسی دسترسی به منابع", style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(onClick = { vm.runDiagnose() }, enabled = !diagnosing,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        if (diagnosing) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("اجرا")
                    }
                }
                if (diagnose.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(color = DarkSurface2, shape = RoundedCornerShape(8.dp)) {
                        Text(diagnose, style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace), modifier = Modifier.padding(10.dp))
                    }
                }
            }
        }

        // Clear cache
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Storage, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("مدیریت کش", style = MaterialTheme.typography.titleMedium)
                    Text("پست‌های ذخیره‌شده حذف می‌شوند", style = MaterialTheme.typography.bodyMedium)
                }
                Button(onClick = vm::clearCache,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text("پاک‌سازی") }
            }
        }

        // Clear all
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DeleteForever, null, tint = DangerRed)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("حذف همه داده‌ها", style = MaterialTheme.typography.titleMedium)
                    Text("کانال‌ها و پست‌ها حذف می‌شوند", style = MaterialTheme.typography.bodyMedium)
                }
                Button(onClick = vm::clearAll,
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("حذف") }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("TeleMirror v2.0", modifier = Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.bodyMedium)
    }

    // Dialogs
    if (showTheme) {
        AlertDialog(
            onDismissRequest = { showTheme = false },
            title = { Text("انتخاب تم") },
            text = {
                Column {
                    AppThemePreset.values().forEach { p ->
                        Row(Modifier.fillMaxWidth().clickable {
                            onThemeChange(p.key); Prefs.setTheme(p.key); showTheme = false
                        }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(28.dp).clip(CircleShape)
                                .background(Color(p.primaryLight)))
                            Spacer(Modifier.width(12.dp))
                            Text(p.label, style = MaterialTheme.typography.titleMedium,
                                color = if (currentTheme == p.key) MaterialTheme.colorScheme.primary else TextPrimary)
                            if (currentTheme == p.key) {
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTheme = false }) { Text("بستن") } },
            containerColor = DarkSurface
        )
    }
    if (showPin) {
        var pin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPin = false },
            title = { Text("تنظیم رمز قفل") },
            text = {
                Column {
                    OutlinedTextField(value = pin, onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pin = it },
                        label = { Text("رمز ۴ رقمی") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = confirm, onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) confirm = it },
                        label = { Text("تکرار رمز") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                    if (pin.length == 4 && confirm.length == 4 && pin != confirm) {
                        Spacer(Modifier.height(8.dp)); Text("رمزها یکسان نیستند", color = DangerRed)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pin.length == 4 && pin == confirm) {
                        Prefs.setPinHash(Prefs.hashPin(pin)); Prefs.setLockEnabled(true)
                        lockEnabled = true; showPin = false; onLockChanged()
                    }
                }, enabled = pin.length == 4 && pin == confirm) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { showPin = false }) { Text("انصراف") } },
            containerColor = DarkSurface
        )
    }
}

@Composable
private fun Column.verticalScroll(state: androidx.compose.foundation.ScrollState) =
    androidx.compose.foundation.verticalScroll(state).let { this }
