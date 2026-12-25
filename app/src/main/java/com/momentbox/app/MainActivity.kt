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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.MediaPlaybackState
import com.momentbox.app.data.QuoteAlign
import com.momentbox.app.data.ReminderEntity
import com.momentbox.app.data.WidgetConfig
import com.momentbox.app.data.WidgetPreferences
import com.momentbox.app.media.LyricsRepository
import com.momentbox.app.media.MediaNotificationListener
import com.momentbox.app.media.PhotoProcessor
import com.momentbox.app.media.TrackLyrics
import com.momentbox.app.reminder.ReminderScheduler
import com.momentbox.app.widget.MomentBoxWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        val initialTab = intent?.getIntExtra(EXTRA_OPEN_TAB, 0) ?: 0
        setContent {
            MomentBoxRoot(initialTab = initialTab)
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }
}

@Composable
private fun MomentBoxTheme(
    palette: EditorialPalette,
    content: @Composable () -> Unit
) {
    val accent = Color(palette.dotActiveHex)
    val cardSurface = Color(palette.cardHex)
    val rowSurface = Color(palette.rowBgHex)
    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = Color(0xFF090D16),
        background = Color(0xFF07090E),
        surface = cardSurface,
        surfaceVariant = rowSurface,
        onBackground = Color(palette.textHex),
        onSurface = Color(palette.textHex)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun MomentBoxRoot(initialTab: Int) {
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    val context = LocalContext.current
    val app = context.applicationContext as MomentBoxApp
    val prefs = remember { WidgetPreferences(context) }

    // Wait for real DataStore emission (null until loaded) so Studio never mounts with empty fake defaults!
    val loadedConfig by prefs.configFlow.collectAsState(initial = null)
    val mediaFlowState by prefs.mediaFlow.collectAsState(initial = MediaPlaybackState())
    var liveMediaOverride by remember { mutableStateOf<MediaPlaybackState?>(null) }
    val mediaState = liveMediaOverride ?: mediaFlowState
    val reminders by app.database.reminderDao().observeAll().collectAsState(initial = emptyList())

    // Refresh live Spotify session and recover any on-disk photos once real config has loaded
    LaunchedEffect(loadedConfig != null) {
        val cfg = loadedConfig ?: return@LaunchedEffect
        val recovered = withContext(Dispatchers.IO) {
            PhotoProcessor.resolvePhotoFiles(context, cfg)
        }
        if (recovered.isNotEmpty() && recovered != cfg.photoFiles) {
            prefs.saveConfig(cfg.copy(photoFiles = recovered, hasCustomPhoto = true))
        }
        val live = withContext(Dispatchers.IO) {
            MediaNotificationListener.readLiveMediaState(context)
        }
        if (live != null) {
            liveMediaOverride = live
            prefs.saveMediaState(live)
        }
        MomentBoxWidgetProvider.requestDirectUpdate(context)
    }

    LaunchedEffect(mediaFlowState) {
        liveMediaOverride = null
    }

    val activePalette = loadedConfig?.palette ?: EditorialPalette.NAVY

    MomentBoxTheme(palette = activePalette) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Tune, contentDescription = "Studio") },
                        label = { Text("Studio") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Notifications, contentDescription = "Tugas") },
                        label = { Text("Tugas") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.MusicNote, contentDescription = "Spotify & Lirik") },
                        label = { Text("Lirik & Izin") }
                    )
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                val readyConfig = loadedConfig
                if (readyConfig != null) {
                    when (selectedTab) {
                        0 -> WidgetStudioScreen(
                            savedConfig = readyConfig,
                            prefs = prefs,
                            reminders = reminders,
                            mediaState = mediaState,
                            onSave = { config ->
                                prefs.saveConfig(config)
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                        onToggleTaskFromPreview = { item ->
                            val updated = item.copy(isDone = !item.isDone)
                            app.database.reminderDao().update(updated)
                            if (updated.isDone) {
                                ReminderScheduler.cancel(context, updated.id)
                            } else {
                                ReminderScheduler.schedule(
                                    context,
                                    updated.copy(
                                        triggerAtMillis = ReminderScheduler.computeNextTriggerMillis(
                                            updated.hour,
                                            updated.minute
                                        )
                                    )
                                )
                            }
                            MomentBoxWidgetProvider.triggerUpdate(context)
                        },
                        onOpenTasksTab = { selectedTab = 1 }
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
                                    updated.copy(
                                        triggerAtMillis = ReminderScheduler.computeNextTriggerMillis(
                                            updated.hour,
                                            updated.minute
                                        )
                                    )
                                )
                            }
                            MomentBoxWidgetProvider.triggerUpdate(context)
                        },
                        onDelete = { item ->
                            ReminderScheduler.cancel(context, item.id)
                            app.database.reminderDao().delete(item)
                            MomentBoxWidgetProvider.requestDirectUpdate(context)
                        }
                    )
                    2 -> SpotifyHyperOsScreen(mediaState = mediaState, palette = readyConfig.palette)
                }
                }
            }
        }
    }
}

@Composable
private fun WidgetStudioScreen(
    savedConfig: WidgetConfig,
    prefs: WidgetPreferences,
    reminders: List<ReminderEntity>,
    mediaState: MediaPlaybackState,
    onSave: suspend (WidgetConfig) -> Unit,
    onToggleTaskFromPreview: suspend (ReminderEntity) -> Unit,
    onOpenTasksTab: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf(savedConfig) }
    var previewDrawerOpen by remember { mutableStateOf(false) }
    var photoVersion by remember { mutableIntStateOf(0) }

    // Sync external widget changes (e.g. photo arrow tap or disk recovery) without resetting user's draft MutableState
    LaunchedEffect(savedConfig.photoFiles, savedConfig.activePhotoIndex, savedConfig.drawerOpen) {
        var updated = draft
        if (savedConfig.photoFiles.isNotEmpty() && savedConfig.photoFiles != updated.photoFiles) {
            updated = updated.copy(
                photoFiles = savedConfig.photoFiles,
                hasCustomPhoto = true,
                activePhotoIndex = savedConfig.activePhotoIndex.coerceIn(0, savedConfig.photoFiles.lastIndex)
            )
        } else if (updated.photoFiles.isNotEmpty() && savedConfig.activePhotoIndex != updated.activePhotoIndex) {
            updated = updated.copy(
                activePhotoIndex = savedConfig.activePhotoIndex.coerceIn(0, updated.photoFiles.lastIndex)
            )
        }
        if (savedConfig.drawerOpen != updated.drawerOpen) {
            updated = updated.copy(drawerOpen = savedConfig.drawerOpen)
        }
        if (updated != draft) {
            draft = updated
        }
    }

    // Automatic debounced save so changes never vanish even if user presses Home without tapping Save
    LaunchedEffect(draft) {
        if (draft != savedConfig) {
            delay(280L)
            onSave(draft)
        }
    }

    // Live synced lyrics & smooth 140ms ticker inside Studio preview
    var activeLyrics by remember { mutableStateOf<TrackLyrics?>(null) }
    var liveTickMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(mediaState.title, mediaState.artist, mediaState.isActive) {
        if (mediaState.isActive && mediaState.title.isNotBlank()) {
            activeLyrics = withContext(Dispatchers.IO) {
                LyricsRepository.getOrFetch(context, mediaState.title, mediaState.artist)
            }
        } else {
            activeLyrics = null
        }
    }

    LaunchedEffect(mediaState.isPlaying, mediaState.isActive) {
        while (isActive && mediaState.isActive && mediaState.isPlaying) {
            liveTickMs = System.currentTimeMillis()
            delay(140L)
        }
    }

    val previewBitmap = remember(
        draft.photoFiles,
        draft.activePhotoIndex,
        draft.zoom,
        draft.panX,
        draft.panY,
        draft.dimPercent,
        draft.palette,
        photoVersion
    ) {
        PhotoProcessor.renderEditorialPhoto(context, draft, width = 520, height = 274, useCache = false)
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(PhotoProcessor.MAX_PHOTOS)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val (beforeSize, updatedList) = withContext(Dispatchers.IO) {
                    val diskCfg = prefs.getConfig()
                    val baseFiles = if (draft.photoFiles.isNotEmpty()) draft.photoFiles else diskCfg.photoFiles
                    baseFiles.size to PhotoProcessor.addPhotos(context, uris, baseFiles)
                }
                if (updatedList.isEmpty() || (updatedList.size == beforeSize && beforeSize < PhotoProcessor.MAX_PHOTOS)) {
                    Toast.makeText(context, "Gagal menyimpan foto dari galeri", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val newIdx = (updatedList.size - 1).coerceAtLeast(0)
                val nextConfig = draft.copy(
                    photoFiles = updatedList,
                    hasCustomPhoto = true,
                    activePhotoIndex = newIdx
                )
                draft = nextConfig
                photoVersion++
                onSave(nextConfig)
                Toast.makeText(
                    context,
                    "Foto tersimpan (${updatedList.size}/${PhotoProcessor.MAX_PHOTOS})",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val pal = draft.palette
    val cardColor = Color(pal.cardHex)
    val borderColor = Color(pal.borderHex)
    val dividerColor = Color(pal.dividerHex)
    val textColor = Color(pal.textHex)
    val mutedColor = Color(pal.mutedHex)
    val pendingCount = reminders.count { !it.isDone }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Polaroid Editorial", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Preview 1:1 widget Xiaomi 15T Pro · ${pal.displayName}",
                    fontSize = 12.sp,
                    color = mutedColor
                )
            }
        }

        // 1:1 Live Polaroid Editorial Straight (0°) Preview Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardColor)
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            // Slim Header Quote Strip (Above Photo — Zero Overlap!)
            val trimmedQuote = draft.quote.trim()
            if (trimmedQuote.isNotEmpty()) {
                val displayQuote = if (
                    (trimmedQuote.startsWith("“") && trimmedQuote.endsWith("”")) ||
                    (trimmedQuote.startsWith("\"") && trimmedQuote.endsWith("\""))
                ) trimmedQuote else "“$trimmedQuote”"

                Text(
                    text = displayQuote,
                    color = textColor,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = when (draft.quoteAlign) {
                        QuoteAlign.LEFT -> TextAlign.Start
                        QuoteAlign.CENTER -> TextAlign.Center
                        QuoteAlign.RIGHT -> TextAlign.End
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .padding(bottom = 6.dp)
                )
            }

            // Photo Frame (0° Straight, Unobstructed)
            val totalPhotos = draft.photoFiles.size
            val safePhotoIdx = if (totalPhotos > 0) {
                draft.activePhotoIndex.coerceIn(0, totalPhotos - 1)
            } else 0

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
            ) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Preview Foto",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                if (totalPhotos >= 2) {
                    // 01/03 Counter Pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x6B000000))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%02d/%02d", safePhotoIdx + 1, totalPhotos),
                            color = Color(0xEBFFFFFF),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Prev Arrow
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0x66000000))
                            .clickable {
                                val prev = (safePhotoIdx - 1 + totalPhotos) % totalPhotos
                                draft = draft.copy(activePhotoIndex = prev)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.ChevronLeft,
                            contentDescription = "Foto sebelumnya",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Next Arrow
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0x66000000))
                            .clickable {
                                val next = (safePhotoIdx + 1) % totalPhotos
                                draft = draft.copy(activePhotoIndex = next)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = "Foto berikutnya",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Pill + Dot Indicator Row
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until totalPhotos) {
                            val isAct = i == safePhotoIdx
                            Box(
                                modifier = Modifier
                                    .width(if (isAct) 14.dp else 6.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (isAct) Color(pal.dotActiveHex) else Color(0x6BFFFFFF)
                                    )
                            )
                        }
                    }
                }
            }

            // Lyrics + Task Pill Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val lyricAnnotated = remember(
                    mediaState,
                    activeLyrics,
                    draft.palette,
                    draft.lyricsEnabled,
                    liveTickMs
                ) {
                    buildComposeLyricPreview(mediaState, activeLyrics, draft.palette, draft.lyricsEnabled)
                }

                Text(
                    text = lyricAnnotated,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(pal.pillBgHex))
                        .border(1.dp, Color(pal.pillBorderHex), RoundedCornerShape(999.dp))
                        .clickable { previewDrawerOpen = !previewDrawerOpen }
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "$pendingCount Tugas ${if (previewDrawerOpen) "▴" else "▾"}",
                        color = Color(pal.pillTextHex),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                thickness = 1.dp,
                color = dividerColor
            )

            // Spotify Row: Status Dot + Track + 3 Transport Buttons (Prev, Play/Pause, Next)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (mediaState.isActive) Color(pal.spotifyHex) else mutedColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (mediaState.isActive) {
                            "${mediaState.title} · ${mediaState.artist}"
                        } else {
                            "Ketuk untuk buka Spotify"
                        },
                        color = mutedColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(6.dp))

                // Prev Track
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(pal.btnSecBgHex))
                        .clickable {
                            MediaNotificationListener.dispatchTransport(
                                context,
                                MediaNotificationListener.TransportAction.PREV
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.SkipPrevious,
                        contentDescription = "Sebelumnya",
                        tint = Color(pal.btnSecTextHex),
                        modifier = Modifier.size(14.dp)
                    )
                }

                Spacer(Modifier.width(4.dp))

                // Play / Pause
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(pal.btnPrimaryBgHex))
                        .clickable {
                            MediaNotificationListener.dispatchTransport(
                                context,
                                MediaNotificationListener.TransportAction.PLAY_PAUSE
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (mediaState.isActive && mediaState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Jeda / Putar",
                        tint = Color(pal.btnPrimaryTextHex),
                        modifier = Modifier.size(14.dp)
                    )
                }

                Spacer(Modifier.width(4.dp))

                // Next Track
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(pal.btnSecBgHex))
                        .clickable {
                            MediaNotificationListener.dispatchTransport(
                                context,
                                MediaNotificationListener.TransportAction.NEXT
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.SkipNext,
                        contentDescription = "Selanjutnya",
                        tint = Color(pal.btnSecTextHex),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Interactive Preview Task Drawer when toggled
        if (previewDrawerOpen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardColor)
                    .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("DAFTAR TUGAS", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = mutedColor)
                    Text(
                        "+ Tambah",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(pal.dotActiveHex),
                        modifier = Modifier.clickable { onOpenTasksTab() }
                    )
                }
                if (reminders.isEmpty()) {
                    Text(
                        "Belum ada pengingat · Ketuk + Tambah",
                        fontSize = 11.sp,
                        color = mutedColor,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    reminders.take(3).forEach { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(pal.rowBgHex))
                                .clickable { scope.launch { onToggleTaskFromPreview(task) } }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (task.isDone) "✓" else "○",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (task.isDone) Color(pal.checkHex) else mutedColor
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = task.title,
                                fontSize = 11.sp,
                                color = if (task.isDone) mutedColor else textColor,
                                textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", task.hour, task.minute),
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = mutedColor
                            )
                        }
                    }
                }
            }
        }

        // Section 1: 4 Elegant Dark Palettes
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tema Warna Gelap", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                val paletteChunks = EditorialPalette.entries.chunked(2)
                paletteChunks.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { option ->
                            val selected = draft.palette == option
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(option.cardHex))
                                    .border(
                                        width = if (selected) 1.8.dp else 1.dp,
                                        color = if (selected) Color(option.dotActiveHex) else Color(option.borderHex),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        val updated = draft.copy(palette = option)
                                        draft = updated
                                        scope.launch { onSave(updated) }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(option.dotActiveHex))
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = option.displayName,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = Color(option.textHex),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Header Quote & Left / Center / Right Alignment
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Teks Atas Foto & Posisi", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = draft.quote,
                    onValueChange = { draft = draft.copy(quote = it.take(72)) },
                    label = { Text("Quote (${draft.quote.length}/72)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuoteAlign.entries.forEach { alignOpt ->
                        val active = draft.quoteAlign == alignOpt
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) Color(pal.pillBgHex) else Color.Transparent
                                )
                                .border(
                                    1.dp,
                                    if (active) Color(pal.dotActiveHex) else borderColor,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { draft = draft.copy(quoteAlign = alignOpt) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = alignOpt.label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) textColor else mutedColor
                            )
                        }
                    }
                }
            }
        }

        // Section 3: Multi-Photo Slide Gallery + Crop
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Galeri Slide Foto (${draft.photoFiles.size}/${PhotoProcessor.MAX_PHOTOS})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = {
                        multiPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (draft.photoFiles.isEmpty()) {
                            "Pilih Beberapa Foto dari Galeri"
                        } else {
                            "Tambah Foto Slide"
                        }
                    )
                }

                if (draft.photoFiles.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(draft.photoFiles, key = { _, name -> name }) { index, fileName ->
                            val thumb = remember(fileName, photoVersion) {
                                PhotoProcessor.loadThumbnail(context, fileName)
                            }
                            val isSelected = index == draft.activePhotoIndex
                            Box(
                                modifier = Modifier
                                    .size(width = 86.dp, height = 62.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) Color(pal.dotActiveHex) else borderColor,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        draft = draft.copy(activePhotoIndex = index)
                                    }
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Foto ${index + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0x99000000))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "0${index + 1}",
                                        fontSize = 9.sp,
                                        color = Color.White
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xB3000000))
                                        .clickable {
                                            val remaining = draft.photoFiles.toMutableList().also {
                                                it.removeAt(index)
                                            }
                                            if (fileName != PhotoProcessor.LEGACY_SOURCE_FILE) {
                                                PhotoProcessor.deletePhotoFile(context, fileName)
                                            }
                                            val nextIdx = if (remaining.isEmpty()) 0
                                            else draft.activePhotoIndex.coerceIn(0, remaining.lastIndex)
                                            val updated = draft.copy(
                                                photoFiles = remaining,
                                                hasCustomPhoto = remaining.isNotEmpty(),
                                                activePhotoIndex = nextIdx
                                            )
                                            draft = updated
                                            photoVersion++
                                            scope.launch { onSave(updated) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Hapus foto",
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }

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
                    label = "Redup Foto (Scrim)",
                    valueText = "${draft.dimPercent}%",
                    value = draft.dimPercent.toFloat(),
                    range = 0f..65f,
                    onChange = { draft = draft.copy(dimPercent = it.toInt()) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-slide foto saat ganti lagu", fontSize = 12.5.sp)
                    Switch(
                        checked = draft.autoSlideOnTrack,
                        onCheckedChange = { draft = draft.copy(autoSlideOnTrack = it) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lirik Kata-per-Kata Otomatis", fontSize = 12.5.sp)
                    Switch(
                        checked = draft.lyricsEnabled,
                        onCheckedChange = { draft = draft.copy(lyricsEnabled = it) }
                    )
                }
            }
        }

        Button(
            onClick = {
                scope.launch {
                    onSave(draft)
                    Toast.makeText(context, "Widget Polaroid Editorial diperbarui!", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(pal.btnPrimaryBgHex),
                contentColor = Color(pal.btnPrimaryTextHex)
            )
        ) {
            Text("Terapkan ke Widget", fontWeight = FontWeight.Bold)
        }
    }
}

private fun buildComposeLyricPreview(
    media: MediaPlaybackState,
    lyrics: TrackLyrics?,
    palette: EditorialPalette,
    lyricsEnabled: Boolean
): AnnotatedString {
    val bright = Color.White
    val past = Color(palette.textHex)
    val dim = Color(palette.textHex).copy(alpha = 0.46f)
    val muted = Color(palette.mutedHex)

    if (!lyricsEnabled) {
        val txt = if (media.isActive) "${media.title} · ${media.artist}" else "Lirik dinonaktifkan"
        return buildAnnotatedString { withStyle(SpanStyle(color = muted)) { append(txt) } }
    }
    if (!media.isActive || media.title.isBlank()) {
        return buildAnnotatedString {
            withStyle(SpanStyle(color = muted)) {
                append("Putar lagu di Spotify untuk lirik otomatis")
            }
        }
    }
    if (lyrics == null) {
        return buildAnnotatedString {
            withStyle(SpanStyle(color = muted)) {
                append("Mencari lirik · ${media.title}")
            }
        }
    }
    if (lyrics.hasSynced) {
        val lines = lyrics.syncedLines
        val posMs = media.currentPositionMs()
        val leadInMs = 750L
        var activeIndex = 0
        for (i in lines.indices) {
            val previewStart = (lines[i].timeMs - leadInMs).coerceAtLeast(0L)
            if (posMs >= previewStart) activeIndex = i else break
        }
        val line = lines[activeIndex]
        val nextStart = lines.getOrNull(activeIndex + 1)?.timeMs ?: (line.timeMs + 4200L)
        val vocalWindow = ((nextStart - leadInMs) - line.timeMs).coerceIn(1100L, 6500L)
        val words = line.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            return buildAnnotatedString { withStyle(SpanStyle(color = muted)) { append("♪  ·  ·") } }
        }
        val activeWordIdx = if (posMs < line.timeMs) {
            -1
        } else {
            val ratio = ((posMs - line.timeMs).coerceAtLeast(0L).toFloat() / vocalWindow.toFloat())
                .coerceIn(0f, 0.999f)
            (ratio * words.size).toInt().coerceIn(0, words.lastIndex)
        }
        return buildAnnotatedString {
            words.forEachIndexed { idx, w ->
                if (idx > 0) append(' ')
                val style = when {
                    idx == activeWordIdx -> SpanStyle(color = bright, fontWeight = FontWeight.Bold)
                    idx < activeWordIdx -> SpanStyle(color = past, fontWeight = FontWeight.Medium)
                    else -> SpanStyle(color = dim, fontWeight = FontWeight.Medium)
                }
                withStyle(style) { append(w) }
            }
        }
    }
    if (lyrics.hasPlain) {
        val plain = lyrics.plainLines
        val idx = if (media.durationMs > 0L) {
            val ratio = (media.currentPositionMs().toFloat() / media.durationMs.toFloat()).coerceIn(0f, 0.999f)
            (ratio * plain.size).toInt().coerceIn(0, plain.lastIndex)
        } else 0
        return buildAnnotatedString { withStyle(SpanStyle(color = past)) { append(plain[idx]) } }
    }
    return buildAnnotatedString {
        withStyle(SpanStyle(color = muted)) {
            append("♪ ${media.title} · ${media.artist}")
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
        Text("Daftar Tugas & Reminder", fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(
            "Tersimpan offline (Room SQLite) & langsung bisa dicentang dari Task Bar di widget.",
            fontSize = 12.sp,
            color = Color(0xFF94A3B8)
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul tugas / pengingat") },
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
                    "Belum ada tugas. Tambah satu biar muncul di Task Bar widget.",
                    modifier = Modifier.padding(16.dp),
                    fontSize = 13.sp,
                    color = Color(0xFF94A3B8)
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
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
                                    color = if (item.isDone) Color(0xFF94A3B8) else Color.White
                                )
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", item.hour, item.minute),
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            IconButton(onClick = { scope.launch { onDelete(item) } }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Hapus",
                                    tint = Color(0xFFF87171)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyHyperOsScreen(
    mediaState: MediaPlaybackState,
    palette: EditorialPalette
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasNotifAccess by remember {
        mutableStateOf(MediaNotificationListener.isNotificationAccessEnabled(context))
    }
    var cachedLyrics by remember { mutableStateOf<TrackLyrics?>(null) }
    var isFetchingLyrics by remember { mutableStateOf(false) }

    LaunchedEffect(mediaState.title, mediaState.artist, mediaState.isActive) {
        hasNotifAccess = MediaNotificationListener.isNotificationAccessEnabled(context)
        if (mediaState.isActive && mediaState.title.isNotBlank()) {
            isFetchingLyrics = true
            cachedLyrics = withContext(Dispatchers.IO) {
                LyricsRepository.getOrFetch(context, mediaState.title, mediaState.artist)
            }
            isFetchingLyrics = false
        } else {
            cachedLyrics = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Spotify, Lirik & HyperOS", fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(
            "Kontrol Spotify offline (MediaSession) + lirik otomatis LRCLIB dengan cache lokal.",
            fontSize = 12.sp,
            color = Color(palette.mutedHex)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Lagu & Status Lirik", fontSize = 12.sp, color = Color(palette.mutedHex))
                Text(
                    text = if (mediaState.isActive) mediaState.title else "Belum ada lagu terdeteksi",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (mediaState.isActive) {
                    Text(
                        "${mediaState.artist} · ${if (mediaState.isPlaying) "Playing" else "Paused"}",
                        fontSize = 12.sp,
                        color = Color(palette.spotifyHex)
                    )
                    val lyricStatus = when {
                        isFetchingLyrics -> "Mengambil & menyimpan cache lirik..."
                        cachedLyrics?.hasSynced == true -> "Lirik Kata-per-Kata siap (${cachedLyrics!!.syncedLines.size} baris · tersimpan offline)"
                        cachedLyrics?.hasPlain == true -> "Lirik teks standar siap (tersimpan offline)"
                        else -> "Lirik belum ditemukan untuk lagu ini"
                    }
                    Text(lyricStatus, fontSize = 11.5.sp, color = Color(palette.dotActiveHex))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                MediaNotificationListener.dispatchTransport(
                                    context,
                                    MediaNotificationListener.TransportAction.PREV
                                )
                            }
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Prev")
                        }
                        Button(
                            onClick = {
                                MediaNotificationListener.dispatchTransport(
                                    context,
                                    MediaNotificationListener.TransportAction.PLAY_PAUSE
                                )
                            }
                        ) {
                            Icon(
                                if (mediaState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause"
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                MediaNotificationListener.dispatchTransport(
                                    context,
                                    MediaNotificationListener.TransportAction.NEXT
                                )
                            }
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next")
                        }
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Checklist Xiaomi 15T Pro (HyperOS)", fontSize = 14.sp, fontWeight = FontWeight.Bold)

                SettingRow(
                    title = "1. Notification Access",
                    subtitle = if (hasNotifAccess) "Aktif — siap baca lagu & kontrol Spotify" else "Belum aktif — ketuk untuk buka pengaturan",
                    badge = if (hasNotifAccess) "Aktif" else "Wajib",
                    badgeColor = if (hasNotifAccess) Color(palette.spotifyHex) else Color(0xFFF59E0B),
                    rowBg = Color(palette.rowBgHex),
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                )
                SettingRow(
                    title = "2. Autostart & Baterai: Tanpa pembatasan",
                    subtitle = "Biar HyperOS gak matiin listener lagu, lirik, & alarm tugas",
                    badge = "Info Apl",
                    badgeColor = Color(palette.dotActiveHex),
                    rowBg = Color(palette.rowBgHex),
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
                if (mediaState.isActive && mediaState.title.isNotBlank()) {
                    scope.launch {
                        isFetchingLyrics = true
                        cachedLyrics = withContext(Dispatchers.IO) {
                            LyricsRepository.getOrFetch(context, mediaState.title, mediaState.artist)
                        }
                        isFetchingLyrics = false
                        MomentBoxWidgetProvider.triggerUpdate(context)
                    }
                } else {
                    MomentBoxWidgetProvider.triggerUpdate(context)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Refresh Lirik & Widget")
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    rowBg: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 11.sp, color = Color(0xFF94A3B8))
        }
        Text(
            text = badge,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = badgeColor
        )
    }
}
