package com.momentbox.app

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.momentbox.app.data.ReminderEntity
import com.momentbox.app.data.WidgetConfig
import com.momentbox.app.data.WidgetPreferences
import com.momentbox.app.media.MediaNotificationListener
import com.momentbox.app.media.PhotoProcessor
import com.momentbox.app.reminder.ReminderScheduler
import com.momentbox.app.widget.MomentBoxWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Ask POST_NOTIFICATIONS on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        val initialTab = intent?.getIntExtra(EXTRA_OPEN_TAB, 0) ?: 0
        setContent {
            MomentBoxTheme {
                MomentBoxRoot(initialTab = initialTab)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }
}

@Composable
private fun MomentBoxTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Color(0xFF22C55E),
        onPrimary = Color(0xFF041A0C),
        background = Color(0xFF090C0A),
        surface = Color(0xFF111613),
        surfaceVariant = Color(0xFF18201B),
        onBackground = Color(0xFFF3F4F6),
        onSurface = Color(0xFFF3F4F6)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun MomentBoxRoot(initialTab: Int) {
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    val context = LocalContext.current
    val app = context.applicationContext as MomentBoxApp
    val prefs = remember { WidgetPreferences(context) }

    val savedConfig by prefs.configFlow.collectAsState(initial = WidgetConfig())
    val mediaState by prefs.mediaFlow.collectAsState(initial = com.momentbox.app.data.MediaPlaybackState())
    val reminders by app.database.reminderDao().observeAll().collectAsState(initial = emptyList())

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Tune, contentDescription = "Widget") },
                    label = { Text("Widget") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Notifications, contentDescription = "Reminder") },
                    label = { Text("Reminder") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.MusicNote, contentDescription = "Spotify") },
                    label = { Text("Spotify") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> WidgetStudioScreen(
                    savedConfig = savedConfig,
                    nextReminder = reminders.firstOrNull { !it.isDone },
                    mediaState = mediaState,
                    onSave = { config ->
                        prefs.saveConfig(config)
                        MomentBoxWidgetProvider.triggerUpdate(context)
                    }
                )
                1 -> RemindersScreen(
                    reminders = reminders,
                    onAdd = { title, hour, minute ->
                        val trigger = ReminderScheduler.computeNextTriggerMillis(hour, minute)
                        val entity = ReminderEntity(
                            title = title,
                            triggerAtMillis = trigger,
                            hour = hour,
                            minute = minute
                        )
                        val id = app.database.reminderDao().insert(entity)
                        ReminderScheduler.schedule(context, entity.copy(id = id))
                        MomentBoxWidgetProvider.triggerUpdate(context)
                    },
                    onToggle = { item ->
                        val updated = item.copy(isDone = !item.isDone)
                        app.database.reminderDao().update(updated)
                        if (updated.isDone) {
                            ReminderScheduler.cancel(context, updated.id)
                        } else {
                            ReminderScheduler.schedule(
                                context,
                                updated.copy(triggerAtMillis = ReminderScheduler.computeNextTriggerMillis(updated.hour, updated.minute))
                            )
                        }
                        MomentBoxWidgetProvider.triggerUpdate(context)
                    },
                    onDelete = { item ->
                        ReminderScheduler.cancel(context, item.id)
                        app.database.reminderDao().delete(item)
                        MomentBoxWidgetProvider.triggerUpdate(context)
                    }
                )
                2 -> SpotifyHyperOsScreen(mediaState = mediaState)
            }
        }
    }
}

@Composable
private fun WidgetStudioScreen(
    savedConfig: WidgetConfig,
    nextReminder: ReminderEntity?,
    mediaState: com.momentbox.app.data.MediaPlaybackState,
    onSave: suspend (WidgetConfig) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember(savedConfig) { mutableStateOf(savedConfig) }
    var photoVersion by remember { mutableIntStateOf(0) }

    val previewBitmap = remember(draft, photoVersion) {
        PhotoProcessor.renderWidgetBackground(context, draft, width = 720, height = 380)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    PhotoProcessor.saveSourcePhoto(context, uri)
                }
                if (ok) {
                    draft = draft.copy(hasCustomPhoto = true)
                    photoVersion++
                    Toast.makeText(context, "Foto tersimpan lokal (offline)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Gagal membaca foto", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Studio Widget", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            "Preview 1:1 dengan widget 4×2 di home screen Xiaomi 15T Pro.",
            fontSize = 12.sp,
            color = Color(0xFF9CA3AF)
        )

        // Live 1:1 Preview Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(26.dp))
        ) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "Preview widget",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                            .then(
                                if (draft.frostedBacking) {
                                    Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x9E0C0C10))
                                        .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                } else {
                                    Modifier.padding(vertical = 2.dp)
                                }
                            )
                    ) {
                        Text(
                            text = draft.quote.ifBlank { " " },
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x9E0C0C10))
                            .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (nextReminder != null) Color(0xFFFBBF24) else Color(0xFF9CA3AF))
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (nextReminder != null) {
                                "${String.format(Locale.US, "%02d:%02d", nextReminder.hour, nextReminder.minute)} • ${nextReminder.title}"
                            } else "+ Reminder",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Bottom Spotify preview bar
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xA60C0C10))
                        .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF1DB954)))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (mediaState.isActive) "${mediaState.title} • ${mediaState.artist}" else "Buka Spotify",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Photo Picker Button
        OutlinedButton(
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (draft.hasCustomPhoto) "Ganti Foto Latar" else "Pilih Foto dari Galeri")
        }

        // Custom quote input
        OutlinedTextField(
            value = draft.quote,
            onValueChange = { draft = draft.copy(quote = it.take(64)) },
            label = { Text("Teks Kustom (${draft.quote.length}/64)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Crop / Zoom / Scrim Controls
        LabeledSlider(
            label = "Zoom Foto",
            valueText = String.format(Locale.US, "%.1f×", draft.zoom),
            value = draft.zoom,
            range = 1.0f..2.0f,
            onChange = { draft = draft.copy(zoom = it) }
        )
        LabeledSlider(
            label = "Geser Kiri/Kanan (X)",
            valueText = "${(draft.panX * 100).toInt()}%",
            value = draft.panX,
            range = 0f..1f,
            onChange = { draft = draft.copy(panX = it) }
        )
        LabeledSlider(
            label = "Geser Atas/Bawah (Y)",
            valueText = "${(draft.panY * 100).toInt()}%",
            value = draft.panY,
            range = 0f..1f,
            onChange = { draft = draft.copy(panY = it) }
        )
        LabeledSlider(
            label = "Scrim Gelap",
            valueText = "${draft.dimPercent}%",
            value = draft.dimPercent.toFloat(),
            range = 0f..70f,
            onChange = { draft = draft.copy(dimPercent = it.toInt()) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Backing Teks Frosted Pill (Anti Silau)", fontSize = 13.sp)
            Switch(
                checked = draft.frostedBacking,
                onCheckedChange = { draft = draft.copy(frostedBacking = it) }
            )
        }

        Button(
            onClick = {
                scope.launch {
                    onSave(draft)
                    Toast.makeText(context, "Widget diperbarui!", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E))
        ) {
            Text("Terapkan ke Widget", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp, color = Color(0xFFD1D5DB))
            Text(valueText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(value = value, valueRange = range, onValueChange = onChange)
    }
}

@Composable
private fun RemindersScreen(
    reminders: List<ReminderEntity>,
    onAdd: suspend (String, Int, Int) -> Unit,
    onToggle: suspend (ReminderEntity) -> Unit,
    onDelete: suspend (ReminderEntity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(9) }
    var minute by remember { mutableIntStateOf(30) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Reminder Offline", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            "Jadwal disimpan lokal (Room SQLite) & alarm pakai AlarmManager.",
            fontSize = 12.sp,
            color = Color(0xFF9CA3AF)
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul reminder") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    TimePickerDialog(context, { _, h, m ->
                        hour = h
                        minute = m
                    }, hour, minute, true).show()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(String.format(Locale.US, "Jam: %02d:%02d", hour, minute))
            }
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isNotEmpty()) {
                        scope.launch {
                            onAdd(clean, hour, minute)
                            title = ""
                        }
                    }
                },
                enabled = title.isNotBlank()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah")
            }
        }

        if (reminders.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Belum ada reminder. Tambah satu biar muncul di pill widget.",
                    modifier = Modifier.padding(16.dp),
                    fontSize = 13.sp,
                    color = Color(0xFF9CA3AF)
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reminders, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.isDone,
                                onCheckedChange = { scope.launch { onToggle(item) } }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    fontSize = 14.sp,
                                    textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (item.isDone) Color(0xFF9CA3AF) else Color.White
                                )
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", item.hour, item.minute),
                                    fontSize = 11.sp,
                                    color = Color(0xFF9CA3AF)
                                )
                            }
                            IconButton(onClick = { scope.launch { onDelete(item) } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFF87171))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyHyperOsScreen(mediaState: com.momentbox.app.data.MediaPlaybackState) {
    val context = LocalContext.current
    var hasNotifAccess by remember {
        mutableStateOf(MediaNotificationListener.isNotificationAccessEnabled(context))
    }

    LaunchedEffect(Unit) {
        hasNotifAccess = MediaNotificationListener.isNotificationAccessEnabled(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Spotify & Izin HyperOS", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            "100% offline lewat NotificationListenerService + MediaSessionManager (tanpa login Spotify).",
            fontSize = 12.sp,
            color = Color(0xFF9CA3AF)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Status Media Saat Ini", fontSize = 12.sp, color = Color(0xFF9CA3AF))
                Text(
                    text = if (mediaState.isActive) mediaState.title else "Belum ada lagu terdeteksi",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (mediaState.isActive) {
                    Text("${mediaState.artist} • ${if (mediaState.isPlaying) "Playing" else "Paused"}", fontSize = 12.sp, color = Color(0xFF22C55E))
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Checklist Wajib Xiaomi 15T Pro (HyperOS)", fontSize = 14.sp, fontWeight = FontWeight.Bold)

                SettingRow(
                    title = "1. Notification Access",
                    subtitle = if (hasNotifAccess) "Aktif — siap baca Spotify offline" else "Belum aktif — tap buat buka pengaturan",
                    badge = if (hasNotifAccess) "Aktif" else "Wajib",
                    badgeColor = if (hasNotifAccess) Color(0xFF22C55E) else Color(0xFFF59E0B),
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                )
                SettingRow(
                    title = "2. Autostart & Battery: No restrictions",
                    subtitle = "Biar HyperOS gak matiin listener lagu & gak telat bunyiin alarm reminder",
                    badge = "Buka Info",
                    badgeColor = Color(0xFF38BDF8),
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    }
                )
            }
        }

        OutlinedButton(
            onClick = {
                hasNotifAccess = MediaNotificationListener.isNotificationAccessEnabled(context)
                MomentBoxWidgetProvider.triggerUpdate(context)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Refresh Status & Widget")
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF18201B))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 11.sp, color = Color(0xFF9CA3AF))
        }
        Text(
            text = badge,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = badgeColor
        )
    }
}
