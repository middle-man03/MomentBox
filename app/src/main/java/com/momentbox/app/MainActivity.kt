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
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.momentbox.app.data.CountdownEntity
import com.momentbox.app.data.DrawerTab
import com.momentbox.app.data.DynamicColorMode
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.ExpenseEntity
import com.momentbox.app.data.HaysHubPreferences
import com.momentbox.app.data.HaysHubState
import com.momentbox.app.data.MediaPlaybackState
import com.momentbox.app.data.ModuleToggles
import com.momentbox.app.data.MomentEntity
import com.momentbox.app.data.NoteEntity
import com.momentbox.app.data.OfflineBackupManager
import com.momentbox.app.data.QuoteAlign
import com.momentbox.app.data.ReminderEntity
import com.momentbox.app.data.ThemeArchetype
import com.momentbox.app.data.WidgetConfig
import com.momentbox.app.data.WidgetPreferences
import com.momentbox.app.media.DynamicColorEngine
import com.momentbox.app.media.ExportFont
import com.momentbox.app.media.ExportFrameTone
import com.momentbox.app.media.ExportQuotePos
import com.momentbox.app.media.ExportStyleConfig
import com.momentbox.app.media.ExportTemplate
import com.momentbox.app.media.ExportTextColor
import com.momentbox.app.media.LyricsRepository
import com.momentbox.app.media.MediaNotificationListener
import com.momentbox.app.media.PhotoProcessor
import com.momentbox.app.media.StoryExporter
import com.momentbox.app.media.TrackLyrics
import com.momentbox.app.reminder.ReminderScheduler
import com.momentbox.app.ui.HaysDynamicAppTheme
import com.momentbox.app.ui.HaysHomeScreen
import com.momentbox.app.ui.HaysModulesSettingsScreen
import com.momentbox.app.ui.HaysProductiveScreen
import com.momentbox.app.widget.MomentBoxWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val navTabState = mutableIntStateOf(0)
    private val navSubTabState = mutableStateOf(DrawerTab.NOTES)
    private val navWidgetIdState = mutableStateOf<Int?>(null)
    private val navTriggerState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        applyNavigationIntent(intent)

        setContent {
            MomentBoxStudioAppTheme {
                MomentBoxRoot(
                    externalTab = navTabState.intValue,
                    externalSubTab = navSubTabState.value,
                    externalWidgetId = navWidgetIdState.value,
                    externalNavTrigger = navTriggerState.intValue
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyNavigationIntent(intent)
    }

    private fun applyNavigationIntent(intent: Intent?) {
        if (intent == null) return
        val wId = intent.getIntExtra(EXTRA_WIDGET_ID, -1).takeIf { it > 0 }
        if (wId != null) {
            navWidgetIdState.value = wId
        }
        if (intent.hasExtra(EXTRA_OPEN_TAB) || wId != null) {
            if (intent.hasExtra(EXTRA_OPEN_TAB)) {
                navTabState.intValue = intent.getIntExtra(EXTRA_OPEN_TAB, 0)
            }
            val sub = intent.getStringExtra(EXTRA_OPEN_SUBTAB)
            if (!sub.isNullOrBlank()) {
                navSubTabState.value = DrawerTab.fromId(sub)
            }
            navTriggerState.intValue++
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val EXTRA_OPEN_SUBTAB = "extra_open_subtab"
        const val EXTRA_WIDGET_ID = "extra_widget_id"
    }
}

/**
 * Consistent dark studio shell so controls & text fields always remain 100% legible
 * whether the user selects a Dark Mode or Light Mode widget theme!
 */
@Composable
private fun MomentBoxStudioAppTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Color(0xFFE5C787),
        onPrimary = Color(0xFF12100C),
        background = Color(0xFF090B10),
        surface = Color(0xFF12151E),
        surfaceVariant = Color(0xFF1B202D),
        onBackground = Color(0xFFF3F4F6),
        onSurface = Color(0xFFF3F4F6)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun MomentBoxRoot(
    externalTab: Int,
    externalSubTab: DrawerTab,
    externalWidgetId: Int?,
    externalNavTrigger: Int
) {
    var selectedTab by remember { mutableIntStateOf(externalTab) }
    var selectedSubTab by remember { mutableStateOf(externalSubTab) }

    val context = LocalContext.current
    val app = context.applicationContext as MomentBoxApp
    val prefs = remember { WidgetPreferences(context) }
    val hubPrefs = remember { HaysHubPreferences(context) }

    var activeWidgetIds by remember {
        mutableStateOf(MomentBoxWidgetProvider.getActiveWidgetIds(context))
    }
    var selectedWidgetId by remember {
        mutableStateOf(
            externalWidgetId?.takeIf { it in activeWidgetIds } ?: activeWidgetIds.firstOrNull()
        )
    }

    LaunchedEffect(externalNavTrigger) {
        selectedTab = externalTab.coerceIn(0, 4)
        selectedSubTab = externalSubTab
        val freshIds = MomentBoxWidgetProvider.getActiveWidgetIds(context)
        activeWidgetIds = freshIds
        if (externalWidgetId != null && externalWidgetId in freshIds) {
            selectedWidgetId = externalWidgetId
        } else if (selectedWidgetId == null || selectedWidgetId !in freshIds) {
            selectedWidgetId = freshIds.firstOrNull()
        }
    }

    val widgetConfigFlow = remember(selectedWidgetId) {
        prefs.configFlowForWidget(selectedWidgetId)
    }
    val loadedConfig by widgetConfigFlow.collectAsState(initial = null)
    val allWidgetConfigsFlow = remember(activeWidgetIds) {
        prefs.allWidgetConfigsFlow(activeWidgetIds)
    }
    val allWidgetConfigs by allWidgetConfigsFlow.collectAsState(initial = emptyMap())

    val hubState by hubPrefs.hubFlow.collectAsState(initial = HaysHubState())
    val widgetModulesFlow = remember(selectedWidgetId) {
        hubPrefs.modulesFlowForWidget(selectedWidgetId)
    }
    val widgetModules by widgetModulesFlow.collectAsState(initial = ModuleToggles())

    val mediaFlowState by prefs.mediaFlow.collectAsState(initial = MediaPlaybackState())
    var liveMediaOverride by remember { mutableStateOf<MediaPlaybackState?>(null) }
    val mediaState = liveMediaOverride ?: mediaFlowState

    val reminders by app.database.reminderDao().observeAll().collectAsState(initial = emptyList())
    val notes by app.database.noteDao().observeAll().collectAsState(initial = emptyList())
    val moments by app.database.momentDao().observeAll().collectAsState(initial = emptyList())
    val countdowns by app.database.countdownDao().observeAll().collectAsState(initial = emptyList())
    val expenses by app.database.expenseDao().observeAll().collectAsState(initial = emptyList())
    var exportSession by remember { mutableStateOf<ExportSession?>(null) }

    LaunchedEffect(loadedConfig != null, selectedWidgetId) {
        val cfg = loadedConfig ?: return@LaunchedEffect
        val recovered = withContext(Dispatchers.IO) {
            PhotoProcessor.resolvePhotoFiles(context, cfg)
        }
        if (recovered.isNotEmpty() && recovered != cfg.photoFiles) {
            prefs.saveConfigForWidget(selectedWidgetId, cfg.copy(photoFiles = recovered, hasCustomPhoto = true))
        }
        val live = withContext(Dispatchers.IO) {
            MediaNotificationListener.readLiveMediaState(context)
        }
        if (live != null) {
            liveMediaOverride = live
            prefs.saveMediaState(live)
        }
        MediaNotificationListener.ensureConnectedAndTicking(context, live)
        MomentBoxWidgetProvider.requestDirectUpdate(context)
    }

    LaunchedEffect(mediaFlowState) {
        liveMediaOverride = null
    }

    val resolvedPalette = loadedConfig?.effectivePalette() ?: EditorialPalette.LEICA

    HaysDynamicAppTheme(
        activePalette = resolvedPalette,
        accent = hubState.accent,
        amoledBlack = hubState.amoledBlack
    ) {
        val activeExport = exportSession
        if (activeExport != null) {
            ExportStudioScreen(
                initialSession = activeExport,
                onClose = { exportSession = null }
            )
            return@HaysDynamicAppTheme
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Beranda") },
                        label = { Text("Beranda", fontSize = 11.sp, maxLines = 1) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Tune, contentDescription = "Widget") },
                        label = { Text("Widget", fontSize = 11.sp, maxLines = 1) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "Momen") },
                        label = { Text("Momen", fontSize = 11.sp, maxLines = 1) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.Timer, contentDescription = "Produktif") },
                        label = { Text("Produktif", fontSize = 11.sp, maxLines = 1) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Modul") },
                        label = { Text("Modul", fontSize = 11.sp, maxLines = 1) }
                    )
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                val readyConfig = loadedConfig
                if (readyConfig != null) {
                    when (selectedTab) {
                        0 -> HaysHomeScreen(
                            widgetConfig = readyConfig,
                            selectedWidgetId = selectedWidgetId,
                            hubState = hubState,
                            modules = widgetModules,
                            mediaState = mediaState,
                            countdowns = countdowns,
                            expenses = expenses,
                            hubPrefs = hubPrefs,
                            onChangeTheme = { newPalette ->
                                prefs.saveConfigForWidget(selectedWidgetId, readyConfig.copy(palette = newPalette))
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            onAddExpense = { title, cat, amount ->
                                app.database.expenseDao().insert(
                                    ExpenseEntity(title = title, category = cat, amount = amount)
                                )
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            onAddCountdown = { title, targetMillis ->
                                app.database.countdownDao().insert(
                                    CountdownEntity(title = title, targetDateMillis = targetMillis)
                                )
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            onOpenExport = {
                                val activeFile = readyConfig.photoFiles.getOrNull(
                                    readyConfig.activePhotoIndex.coerceIn(0, (readyConfig.photoFiles.size - 1).coerceAtLeast(0))
                                )?.let { File(context.filesDir, it) }
                                exportSession = ExportSession(
                                    initialPhotoFile = activeFile,
                                    initialStyle = ExportStyleConfig(
                                        quote = readyConfig.quote,
                                        songTitle = mediaState.title,
                                        songArtist = mediaState.artist,
                                        showSong = mediaState.isActive
                                    )
                                )
                            },
                            onOpenTab = { targetTab -> selectedTab = targetTab.coerceIn(0, 4) }
                        )
                        1 -> WidgetStudioScreen(
                            savedConfig = readyConfig,
                            selectedWidgetId = selectedWidgetId,
                            activeWidgetIds = activeWidgetIds,
                            allWidgetConfigs = allWidgetConfigs,
                            onSelectWidget = { newId ->
                                selectedWidgetId = newId
                            },
                            onRefreshWidgets = {
                                val fresh = MomentBoxWidgetProvider.getActiveWidgetIds(context)
                                activeWidgetIds = fresh
                                if (selectedWidgetId == null || selectedWidgetId !in fresh) {
                                    selectedWidgetId = fresh.firstOrNull()
                                }
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            prefs = prefs,
                            reminders = reminders,
                            notes = notes,
                            mediaState = mediaState,
                            onSave = { config ->
                                prefs.saveConfigForWidget(selectedWidgetId, config)
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            onSaveMoment = { cfg, lyricLine, noteText ->
                                val copiedPhoto = withContext(Dispatchers.IO) {
                                    StoryExporter.copyPhotoForMoment(context, cfg)
                                }
                                app.database.momentDao().insert(
                                    MomentEntity(
                                        createdAtMillis = System.currentTimeMillis(),
                                        photoFileName = copiedPhoto,
                                        songTitle = mediaState.title,
                                        songArtist = mediaState.artist,
                                        lyricSnippet = lyricLine,
                                        quoteText = cfg.quote,
                                        noteText = noteText,
                                        paletteId = cfg.effectivePalette().id
                                    )
                                )
                            },
                            onOpenExportStudio = { session ->
                                exportSession = session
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
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            onOpenTasksAndNotes = { targetSub ->
                                selectedSubTab = targetSub
                                selectedTab = 3
                            }
                        )
                        2 -> MomentsTimelineScreen(
                            moments = moments,
                            currentConfig = readyConfig,
                            mediaState = mediaState,
                            onSaveMoment = { lyricLine, noteText ->
                                val copiedPhoto = withContext(Dispatchers.IO) {
                                    StoryExporter.copyPhotoForMoment(context, readyConfig)
                                }
                                app.database.momentDao().insert(
                                    MomentEntity(
                                        createdAtMillis = System.currentTimeMillis(),
                                        photoFileName = copiedPhoto,
                                        songTitle = mediaState.title,
                                        songArtist = mediaState.artist,
                                        lyricSnippet = lyricLine,
                                        quoteText = readyConfig.quote,
                                        noteText = noteText,
                                        paletteId = readyConfig.effectivePalette().id
                                    )
                                )
                            },
                            onDeleteMoment = { moment ->
                                withContext(Dispatchers.IO) {
                                    StoryExporter.deleteMomentPhoto(context, moment.photoFileName)
                                }
                                app.database.momentDao().deleteById(moment.id)
                            },
                            onOpenExportStudio = { session ->
                                exportSession = session
                            }
                        )
                        3 -> HaysProductiveScreen(
                            hubState = hubState,
                            countdowns = countdowns,
                            expenses = expenses,
                            hubPrefs = hubPrefs,
                            initialSubTab = if (externalNavTrigger > 0 && externalTab == 3) 2 else 0,
                            onAddExpense = { title, cat, amount ->
                                app.database.expenseDao().insert(
                                    ExpenseEntity(title = title, category = cat, amount = amount)
                                )
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            onDeleteExpense = { id ->
                                app.database.expenseDao().deleteById(id)
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            onAddCountdown = { title, targetMillis ->
                                app.database.countdownDao().insert(
                                    CountdownEntity(title = title, targetDateMillis = targetMillis)
                                )
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            onDeleteCountdown = { id ->
                                app.database.countdownDao().deleteById(id)
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            },
                            tasksContent = {
                                TasksAndNotesScreen(
                                    initialSubTab = selectedSubTab,
                                    onSubTabChanged = { selectedSubTab = it },
                                    reminders = reminders,
                                    notes = notes,
                                    onAddReminder = { title, hour, minute ->
                                        val trigger = ReminderScheduler.computeNextTriggerMillis(hour, minute)
                                        val entity = ReminderEntity(
                                            title = title,
                                            triggerAtMillis = trigger,
                                            hour = hour,
                                            minute = minute
                                        )
                                        val id = app.database.reminderDao().insert(entity)
                                        ReminderScheduler.schedule(context, entity.copy(id = id))
                                        prefs.setDrawerTab(DrawerTab.TASKS)
                                        MomentBoxWidgetProvider.requestDirectUpdate(context)
                                    },
                                    onToggleReminder = { item ->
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
                                        MomentBoxWidgetProvider.requestDirectUpdate(context)
                                    },
                                    onDeleteReminder = { item ->
                                        ReminderScheduler.cancel(context, item.id)
                                        app.database.reminderDao().delete(item)
                                        MomentBoxWidgetProvider.requestDirectUpdate(context)
                                    },
                                    onSaveNote = { existingId, title, body, isPinned ->
                                        val now = System.currentTimeMillis()
                                        if (existingId != null && existingId > 0L) {
                                            app.database.noteDao().update(
                                                NoteEntity(
                                                    id = existingId,
                                                    title = title,
                                                    body = body,
                                                    isPinned = isPinned,
                                                    updatedAtMillis = now
                                                )
                                            )
                                        } else {
                                            app.database.noteDao().insert(
                                                NoteEntity(
                                                    title = title,
                                                    body = body,
                                                    isPinned = isPinned,
                                                    updatedAtMillis = now
                                                )
                                            )
                                        }
                                        if (isPinned) {
                                            prefs.setDrawerTab(DrawerTab.NOTES)
                                        }
                                        MomentBoxWidgetProvider.requestDirectUpdate(context)
                                    },
                                    onTogglePinNote = { note ->
                                        app.database.noteDao().update(
                                            note.copy(
                                                isPinned = !note.isPinned,
                                                updatedAtMillis = System.currentTimeMillis()
                                            )
                                        )
                                        MomentBoxWidgetProvider.requestDirectUpdate(context)
                                    },
                                    onDeleteNote = { note ->
                                        app.database.noteDao().delete(note)
                                        MomentBoxWidgetProvider.requestDirectUpdate(context)
                                    }
                                )
                            },
                            spotifyContent = {
                                SpotifyHyperOsScreen(mediaState = mediaState)
                            }
                        )
                        4 -> HaysModulesSettingsScreen(
                            selectedWidgetId = selectedWidgetId,
                            hubState = hubState,
                            modules = widgetModules,
                            hubPrefs = hubPrefs
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetStudioScreen(
    savedConfig: WidgetConfig,
    selectedWidgetId: Int?,
    activeWidgetIds: List<Int>,
    allWidgetConfigs: Map<Int, WidgetConfig>,
    onSelectWidget: (Int) -> Unit,
    onRefreshWidgets: () -> Unit,
    prefs: WidgetPreferences,
    reminders: List<ReminderEntity>,
    notes: List<NoteEntity>,
    mediaState: MediaPlaybackState,
    onSave: suspend (WidgetConfig) -> Unit,
    onSaveMoment: suspend (WidgetConfig, String, String) -> Unit,
    onOpenExportStudio: (ExportSession) -> Unit,
    onToggleTaskFromPreview: suspend (ReminderEntity) -> Unit,
    onOpenTasksAndNotes: (DrawerTab) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember(selectedWidgetId) { mutableStateOf(savedConfig) }
    var themeModeTabLight by remember(selectedWidgetId) { mutableStateOf(savedConfig.palette.isLight) }
    var previewDrawerOpen by remember(selectedWidgetId) { mutableStateOf(savedConfig.drawerOpen) }
    var previewDrawerTab by remember(selectedWidgetId) { mutableStateOf(savedConfig.drawerTab) }
    var photoVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(
        selectedWidgetId,
        savedConfig.photoFiles,
        savedConfig.activePhotoIndex,
        savedConfig.drawerOpen,
        savedConfig.drawerTab
    ) {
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
        if (savedConfig.drawerOpen != updated.drawerOpen || savedConfig.drawerTab != updated.drawerTab) {
            updated = updated.copy(
                drawerOpen = savedConfig.drawerOpen,
                drawerTab = savedConfig.drawerTab
            )
            previewDrawerOpen = savedConfig.drawerOpen
            previewDrawerTab = savedConfig.drawerTab
        }
        if (updated != draft) {
            draft = updated
        }
    }

    LaunchedEffect(draft, selectedWidgetId) {
        if (draft != savedConfig) {
            delay(260L)
            onSave(draft)
        }
    }

    var activeLyrics by remember { mutableStateOf<TrackLyrics?>(null) }
    var liveTickMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(mediaState.title, mediaState.artist, mediaState.durationMs, mediaState.isActive) {
        if (mediaState.isActive && mediaState.title.isNotBlank()) {
            activeLyrics = withContext(Dispatchers.IO) {
                LyricsRepository.getOrFetch(
                    context,
                    mediaState.title,
                    mediaState.artist,
                    mediaState.durationMs,
                    mediaState.album
                )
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

    // Full 32-bit 1080p HD in-app preview bitmap (never blurry 520px RGB_565!)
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
        if (draft.palette.archetype == ThemeArchetype.VINYL_SPLIT) {
            PhotoProcessor.renderVinylCompositeBitmap(context, draft, width = 760, height = 640)
        } else {
            PhotoProcessor.renderEditorialPhoto(context, draft, width = 1080, height = 570)
        }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(PhotoProcessor.MAX_PHOTOS)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val (beforeSize, updatedList) = withContext(Dispatchers.IO) {
                    val diskCfg = prefs.getConfigForWidget(selectedWidgetId)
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
                    "Foto 1.5K HD tersimpan (${updatedList.size}/${PhotoProcessor.MAX_PHOTOS})",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val pal = draft.palette
    val pendingCount = reminders.count { !it.isDone }
    val notesCount = notes.size

    val lyricAnnotated = remember(
        mediaState,
        activeLyrics,
        draft.palette,
        draft.lyricsEnabled,
        liveTickMs
    ) {
        buildComposeLyricPreview(mediaState, activeLyrics, draft.palette, draft.lyricsEnabled)
    }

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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "hays! Studio · 20 Tema HD",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${pal.num} · ${pal.displayName} (${if (pal.isLight) "Mode Terang" else "Mode Gelap"})",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
            }
            OutlinedButton(
                onClick = onRefreshWidgets,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh Widget", modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    if (activeWidgetIds.isEmpty()) "Deteksi" else "${activeWidgetIds.size} Widget",
                    fontSize = 11.5.sp
                )
            }
        }

        // Multi-Widget Selector Bar (each home screen widget has its own independent theme, photos & quote!)
        if (activeWidgetIds.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(activeWidgetIds) { idx, wId ->
                        val isSel = wId == selectedWidgetId
                        val wCfg = allWidgetConfigs[wId]
                        val themeShort = wCfg?.palette?.displayName?.split(" ")?.firstOrNull() ?: "Tema"
                        FilterChip(
                            selected = isSel,
                            onClick = { onSelectWidget(wId) },
                            label = {
                                Text(
                                    "Widget #${idx + 1} · $themeShort",
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }
                Text(
                    if (activeWidgetIds.size >= 2) {
                        "Tiap widget punya tema, foto, quote, & laci terpisah. Pilih widget di atas untuk mengedit."
                    } else {
                        "Tips: Pasang widget hays! kedua di layar utama untuk atur tema, foto, & isi berbeda."
                    },
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8)
                )
            }
        }

        // Live 1:1 Archetype-Accurate Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(if (pal.isLight) Color(0xFFD6D3CD) else Color(0xFF06070A))
                .padding(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LiveThemePreviewCard(
                    draft = draft,
                    previewBitmap = previewBitmap,
                    lyricAnnotated = lyricAnnotated,
                    mediaState = mediaState,
                    pendingCount = pendingCount,
                    notesCount = notesCount,
                    previewDrawerOpen = previewDrawerOpen,
                    onToggleDrawer = { previewDrawerOpen = !previewDrawerOpen },
                    onStepPhoto = { delta ->
                        val total = draft.photoFiles.size
                        if (total >= 2) {
                            val next = ((draft.activePhotoIndex + delta) % total + total) % total
                            draft = draft.copy(activePhotoIndex = next)
                        }
                    },
                    onTransport = { act ->
                        MediaNotificationListener.dispatchTransport(context, act)
                    }
                )

                // Interactive Dual-Tab Tasks & Notes Preview Drawer
                if (previewDrawerOpen) {
                    val cardBg = Color(pal.cardHex)
                    val borderCol = Color(pal.borderHex)
                    val rowBg = Color(pal.rowBgHex)
                    val txtCol = Color(pal.textHex)
                    val mutCol = Color(pal.mutedHex)
                    val actCol = Color(pal.checkHex)
                    val actFg = Color(pal.tabActiveTextHex)
                    val isTasks = previewDrawerTab == DrawerTab.TASKS

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(pal.cardRadiusDp.dp))
                            .background(cardBg)
                            .border(1.dp, borderCol, RoundedCornerShape(pal.cardRadiusDp.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isTasks) actCol else rowBg)
                                        .clickable {
                                            previewDrawerTab = DrawerTab.TASKS
                                            draft = draft.copy(drawerTab = DrawerTab.TASKS)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        "✓ Tugas ($pendingCount)",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isTasks) actFg else mutCol
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (!isTasks) actCol else rowBg)
                                        .clickable {
                                            previewDrawerTab = DrawerTab.NOTES
                                            draft = draft.copy(drawerTab = DrawerTab.NOTES)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        "✎ Catatan ($notesCount)",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (!isTasks) actFg else mutCol
                                    )
                                }
                            }
                            Text(
                                "+ Baru",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = actCol,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(rowBg)
                                    .clickable { onOpenTasksAndNotes(previewDrawerTab) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        if (isTasks) {
                            if (reminders.isEmpty()) {
                                Text("Belum ada tugas · Ketuk + Baru", fontSize = 10.5.sp, color = mutCol)
                            } else {
                                reminders.take(3).forEach { task ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(rowBg)
                                            .clickable { scope.launch { onToggleTaskFromPreview(task) } }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (task.isDone) "✓" else "○",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (task.isDone) actCol else mutCol
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = task.title,
                                            fontSize = 10.5.sp,
                                            color = if (task.isDone) mutCol else txtCol,
                                            textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%02d:%02d", task.hour, task.minute),
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = mutCol
                                        )
                                    }
                                }
                            }
                        } else {
                            if (notes.isEmpty()) {
                                Text("Belum ada catatan · Ketuk + Baru", fontSize = 10.5.sp, color = mutCol)
                            } else {
                                notes.take(2).forEach { note ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(rowBg)
                                            .clickable { onOpenTasksAndNotes(DrawerTab.NOTES) }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "✎ ${note.title}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = txtCol,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (note.isPinned) {
                                                Text("Dipin", fontSize = 8.5.sp, color = actCol)
                                            }
                                        }
                                        if (note.body.isNotBlank()) {
                                            Text(
                                                note.body,
                                                fontSize = 9.5.sp,
                                                color = mutCol,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Action Row: 1-Tap Simpan Momen + Export 9:16 HD ke IG Story / WhatsApp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    scope.launch {
                        val activeLyricStr = LyricsRepository.buildWidgetLyricSpannable(
                            media = mediaState,
                            lyrics = activeLyrics,
                            palette = pal,
                            lyricsEnabled = true
                        ).toString()
                        onSaveMoment(draft, activeLyricStr, "")
                        Toast.makeText(context, "✦ Momen tersimpan ke Timeline!", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Simpan Momen", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = {
                    val resolved = draft.resolvedForNow(draft.photoFiles.size)
                    val activeFiles = PhotoProcessor.resolvePhotoFiles(context, resolved)
                    val photoFile = activeFiles.getOrNull(
                        resolved.activePhotoIndex.coerceIn(0, (activeFiles.size - 1).coerceAtLeast(0))
                    )?.let { File(context.filesDir, it) }
                    val lyricStr = if (mediaState.isActive) {
                        LyricsRepository.buildWidgetLyricSpannable(
                            media = mediaState,
                            lyrics = activeLyrics,
                            palette = resolved.palette,
                            lyricsEnabled = true
                        ).toString()
                    } else ""
                    onOpenExportStudio(
                        ExportSession(
                            initialPhotoFile = photoFile,
                            initialStyle = ExportStyleConfig(
                                quote = resolved.quote,
                                lyric = lyricStr,
                                songTitle = mediaState.title,
                                songArtist = mediaState.artist,
                                customDate = StoryExporter.defaultDateString(),
                                showLyric = lyricStr.isNotBlank(),
                                showSong = mediaState.title.isNotBlank()
                            )
                        )
                    )
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export 9:16", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Dynamic Color (Palette API) Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Warna Dinamis (Palette API)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Border, sorotan lirik, & aksen widget otomatis mengikuti warna foto atau cover lagu Spotify.",
                    fontSize = 11.5.sp,
                    color = Color(0xFF94A3B8)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DynamicColorMode.entries.forEach { mode ->
                        val isSel = draft.dynamicColorMode == mode
                        FilterChip(
                            selected = isSel,
                            onClick = { draft = draft.copy(dynamicColorMode = mode) },
                            label = { Text(mode.label, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        // Auto-Switch Day / Night Theme & Photo Card (06:00 <-> 18:00)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Switch Tema & Foto", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (draft.autoSwitchEnabled) {
                                if (draft.isDaytime()) "Aktif · Sekarang Mode Siang (06:00–17:59)"
                                else "Aktif · Sekarang Mode Malam (18:00–05:59)"
                            } else {
                                "06:00 otomatis Mode Terang, 18:00 otomatis Mode Gelap"
                            },
                            fontSize = 11.5.sp,
                            color = if (draft.autoSwitchEnabled) Color(0xFFE5C787) else Color(0xFF94A3B8)
                        )
                    }
                    Switch(
                        checked = draft.autoSwitchEnabled,
                        onCheckedChange = { enabled ->
                            draft = draft.copy(autoSwitchEnabled = enabled)
                        }
                    )
                }

                if (draft.autoSwitchEnabled) {
                    Text("Tema Siang (06:00 – 17:59)", fontSize = 11.5.sp, color = Color(0xFF94A3B8))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EditorialPalette.entries.filter { it.isLight }) { lightPal ->
                            FilterChip(
                                selected = draft.dayPaletteId == lightPal.id,
                                onClick = { draft = draft.copy(dayPaletteId = lightPal.id) },
                                label = { Text(lightPal.displayName, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    Text("Tema Malam (18:00 – 05:59)", fontSize = 11.5.sp, color = Color(0xFF94A3B8))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EditorialPalette.entries.filter { !it.isLight }) { darkPal ->
                            FilterChip(
                                selected = draft.nightPaletteId == darkPal.id,
                                onClick = { draft = draft.copy(nightPaletteId = darkPal.id) },
                                label = { Text(darkPal.displayName, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    if (draft.photoFiles.size >= 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val next = (draft.dayPhotoIndex + 1) % draft.photoFiles.size
                                    draft = draft.copy(dayPhotoIndex = next)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("Foto Siang: #${draft.dayPhotoIndex + 1}", fontSize = 11.5.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val next = (draft.nightPhotoIndex + 1) % draft.photoFiles.size
                                    draft = draft.copy(nightPhotoIndex = next)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("Foto Malam: #${draft.nightPhotoIndex + 1}", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }

        // Section 1: 20 Built-in Themes (10 Dark + 10 Light)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pilih Tema Bawaan (20 Tema)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)

                // Mode Switcher: 10 Dark vs 10 Light
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A0C12))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (!themeModeTabLight) Color(0xFF1F2637) else Color.Transparent)
                            .clickable { themeModeTabLight = false }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "☾ 10 Mode Gelap",
                            fontSize = 12.sp,
                            fontWeight = if (!themeModeTabLight) FontWeight.Bold else FontWeight.Medium,
                            color = if (!themeModeTabLight) Color.White else Color(0xFF94A3B8)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (themeModeTabLight) Color(0xFFFDE68A) else Color.Transparent)
                            .clickable { themeModeTabLight = true }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "☀ 10 Mode Terang",
                            fontSize = 12.sp,
                            fontWeight = if (themeModeTabLight) FontWeight.Bold else FontWeight.Medium,
                            color = if (themeModeTabLight) Color(0xFF111317) else Color(0xFF94A3B8)
                        )
                    }
                }

                val filteredThemes = remember(themeModeTabLight) {
                    EditorialPalette.entries.filter { it.isLight == themeModeTabLight }
                }
                filteredThemes.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { option ->
                            val selected = draft.palette == option
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(option.cardHex))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color(0xFFFBBF24) else Color(option.borderHex),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        val updated = draft.copy(palette = option)
                                        draft = updated
                                        scope.launch { onSave(updated) }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${option.num} · ${option.badge}",
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(option.mutedHex),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(option.dotActiveHex))
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = option.displayName,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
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
                                    if (active) Color(0xFF232B3E) else Color.Transparent
                                )
                                .border(
                                    1.dp,
                                    if (active) Color(0xFFE5C787) else Color(0xFF2A3142),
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
                                color = if (active) Color.White else Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }

        // Section 3: 1.5K HD Multi-Photo Slide Gallery + Crop
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Galeri Slide Foto 1.5K HD (${draft.photoFiles.size}/${PhotoProcessor.MAX_PHOTOS})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Foto baru disimpan hingga 2560px (32-bit + rotasi EXIF) & dikirim ke widget kualitas penuh 1280px tanpa kompromi.",
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8)
                )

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
                            "Pilih Foto HD dari Galeri"
                        } else {
                            "Tambah Foto HD Baru"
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
                                    .size(width = 88.dp, height = 64.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) Color(0xFFE5C787) else Color(0xFF2B3244),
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
                                            PhotoProcessor.deletePhotoFile(context, fileName)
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
                    Toast.makeText(context, "Widget HD diperbarui!", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFE5C787),
                contentColor = Color(0xFF111317)
            )
        ) {
            Text("Terapkan ke Widget", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LiveThemePreviewCard(
    draft: WidgetConfig,
    previewBitmap: android.graphics.Bitmap,
    lyricAnnotated: AnnotatedString,
    mediaState: MediaPlaybackState,
    pendingCount: Int,
    notesCount: Int,
    previewDrawerOpen: Boolean,
    onToggleDrawer: () -> Unit,
    onStepPhoto: (Int) -> Unit,
    onTransport: (MediaNotificationListener.TransportAction) -> Unit
) {
    val pal = draft.palette
    val cardColor = Color(pal.cardHex)
    val card2Color = Color(pal.card2Hex)
    val borderColor = Color(pal.borderHex)
    val dividerColor = Color(pal.dividerHex)
    val textColor = Color(pal.textHex)
    val mutedColor = Color(pal.mutedHex)

    val totalPhotos = draft.photoFiles.size
    val safePhotoIdx = if (totalPhotos > 0) draft.activePhotoIndex.coerceIn(0, totalPhotos - 1) else 0
    val counterStr = String.format(Locale.US, "%02d/%02d", safePhotoIdx + 1, totalPhotos.coerceAtLeast(1))
    val trimmedQuote = draft.quote.trim()
    val rawNoQuotes = trimmedQuote.removePrefix("“").removeSuffix("”").removeSurrounding("\"")
    val displayQuote = if (trimmedQuote.isEmpty()) "" else if (
        pal == EditorialPalette.NOTHING || pal == EditorialPalette.TE_PAPER
    ) rawNoQuotes else "“$rawNoQuotes”"

    val qAlign = when (draft.quoteAlign) {
        QuoteAlign.LEFT -> TextAlign.Start
        QuoteAlign.CENTER -> TextAlign.Center
        QuoteAlign.RIGHT -> TextAlign.End
    }
    val arrow = if (previewDrawerOpen) "▴" else "▾"
    val shortPill = "${pendingCount}✓ · ${notesCount}✎ $arrow"
    val btnShape = if (
        pal == EditorialPalette.NOTHING || pal == EditorialPalette.TE_PAPER ||
        pal == EditorialPalette.BRAUN || pal == EditorialPalette.RAMS_SNOW
    ) RoundedCornerShape(7.dp) else CircleShape

    @Composable
    fun TransportButtons() {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(btnShape)
                    .background(Color(pal.btnSecBgHex))
                    .clickable { onTransport(MediaNotificationListener.TransportAction.PREV) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Prev", tint = Color(pal.btnSecTextHex), modifier = Modifier.size(14.dp))
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(btnShape)
                    .background(Color(pal.btnPrimaryBgHex))
                    .clickable { onTransport(MediaNotificationListener.TransportAction.PLAY_PAUSE) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (mediaState.isActive && mediaState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color(pal.btnPrimaryTextHex),
                    modifier = Modifier.size(14.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(btnShape)
                    .background(Color(pal.btnSecBgHex))
                    .clickable { onTransport(MediaNotificationListener.TransportAction.NEXT) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color(pal.btnSecTextHex), modifier = Modifier.size(14.dp))
            }
        }
    }

    @Composable
    fun PhotoBox(heightDp: Int) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(RoundedCornerShape(pal.photoRadiusDp.dp))
                .background(Color.Black)
        ) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "Preview Foto HD",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (totalPhotos >= 2) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                        .clickable { onStepPhoto(-1) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                        .clickable { onStepPhoto(1) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (i in 0 until totalPhotos) {
                        val isAct = i == safePhotoIdx
                        Box(
                            modifier = Modifier
                                .width(if (isAct) 13.dp else 5.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (isAct) Color(pal.dotActiveHex) else Color(0x6BFFFFFF))
                        )
                    }
                }
            }
        }
    }

    when (pal.archetype) {
        ThemeArchetype.VINYL_SPLIT -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(pal.cardRadiusDp.dp))
                    .background(cardColor)
                    .border(1.dp, borderColor, RoundedCornerShape(pal.cardRadiusDp.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.width(134.dp).fillMaxHeight()) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Vinyl Sleeve HD",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (pal.isLight) "LP · SIDE A" else "SIDE A",
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(pal.dotActiveHex)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color(pal.pillBgHex))
                                    .border(1.dp, Color(pal.pillBorderHex), RoundedCornerShape(99.dp))
                                    .clickable { onToggleDrawer() }
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(shortPill, fontSize = 8.5.sp, color = Color(pal.pillTextHex))
                            }
                        }
                        if (displayQuote.isNotEmpty()) {
                            Text(
                                displayQuote,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Serif,
                                fontStyle = FontStyle.Italic,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = qAlign,
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                            )
                        }
                    }
                    Text(lyricAnnotated, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = dividerColor, modifier = Modifier.padding(bottom = 5.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (mediaState.isActive) mediaState.title else "Spotify",
                                fontSize = 9.sp,
                                color = mutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 4.dp)
                            )
                            TransportButtons()
                        }
                    }
                }
            }
        }

        ThemeArchetype.SMOKE_GLASS -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(226.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, borderColor, RoundedCornerShape(22.dp))
            ) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Full Bleed HD",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier.fillMaxSize().padding(9.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(99.dp))
                            .background(card2Color)
                            .border(1.dp, borderColor, RoundedCornerShape(99.dp))
                            .padding(horizontal = 11.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            displayQuote.ifBlank { "hays!" },
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Serif,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = qAlign,
                            modifier = Modifier.weight(1f)
                        )
                        if (totalPhotos >= 2) {
                            Text(counterStr, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = mutedColor)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardColor)
                            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(lyricAnnotated, fontSize = 10.5.sp, maxLines = 2, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color(pal.pillBgHex))
                                    .clickable { onToggleDrawer() }
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(shortPill, fontSize = 8.5.sp, color = Color(pal.pillTextHex))
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = dividerColor)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(pal.spotifyHex)))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                if (mediaState.isActive) "${mediaState.title} · ${mediaState.artist}" else "Ketuk untuk buka Spotify",
                                fontSize = 9.5.sp,
                                color = mutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            TransportButtons()
                        }
                    }
                }
            }
        }

        ThemeArchetype.BENTO_MODULAR -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(pal.cardRadiusDp.dp))
                        .background(cardColor)
                        .border(1.dp, borderColor, RoundedCornerShape(pal.cardRadiusDp.dp))
                        .padding(8.dp)
                ) {
                    if (displayQuote.isNotEmpty()) {
                        Text(
                            displayQuote,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Serif,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = qAlign,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp, start = 4.dp, end = 4.dp)
                        )
                    }
                    PhotoBox(heightDp = 140)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.85f)
                            .clip(RoundedCornerShape(pal.cardRadiusDp.dp))
                            .background(cardColor)
                            .border(1.dp, borderColor, RoundedCornerShape(pal.cardRadiusDp.dp))
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(lyricAnnotated, fontSize = 10.5.sp, maxLines = 2, minLines = 2)
                        HorizontalDivider(thickness = 1.dp, color = dividerColor)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(pal.spotifyHex)))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                if (mediaState.isActive) "${mediaState.title} · ${mediaState.artist}" else "Ketuk untuk buka Spotify",
                                fontSize = 9.sp,
                                color = mutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(pal.cardRadiusDp.dp))
                            .background(card2Color)
                            .border(1.dp, borderColor, RoundedCornerShape(pal.cardRadiusDp.dp))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(pal.pillBgHex))
                                .border(1.dp, Color(pal.pillBorderHex), RoundedCornerShape(8.dp))
                                .clickable { onToggleDrawer() }
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(shortPill, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = Color(pal.pillTextHex))
                        }
                        Spacer(Modifier.height(10.dp))
                        TransportButtons()
                    }
                }
            }
        }

        else -> {
            val isMasthead = pal.archetype == ThemeArchetype.MASTHEAD
            val hasInnerBezel = pal == EditorialPalette.GALLERY ||
                pal == EditorialPalette.LOUVRE_MAT ||
                pal == EditorialPalette.BRAUN ||
                pal == EditorialPalette.RAMS_SNOW
            val showHiFi = pal == EditorialPalette.BRAUN || pal == EditorialPalette.RAMS_SNOW

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(pal.cardRadiusDp.dp))
                    .background(cardColor)
                    .border(1.dp, borderColor, RoundedCornerShape(pal.cardRadiusDp.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                if (isMasthead) {
                    val tag = when (pal) {
                        EditorialPalette.LEICA -> "400TX · 0${safePhotoIdx + 1}A"
                        EditorialPalette.LEICA_SILVER -> "● M6 · 0${safePhotoIdx + 1}A"
                        EditorialPalette.GALLERY, EditorialPalette.LOUVRE_MAT -> "PLATE I"
                        EditorialPalette.NOTHING, EditorialPalette.TE_PAPER -> "[$counterStr]"
                        EditorialPalette.KINFOLK, EditorialPalette.KINFOLK_CREAM -> "ISSUE 0${safePhotoIdx + 1}"
                        EditorialPalette.BRAUN -> "● MB-09"
                        EditorialPalette.RAMS_SNOW -> "● SK-19"
                        else -> ""
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tag,
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color(pal.dotActiveHex),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        if (displayQuote.isNotEmpty()) {
                            Text(
                                displayQuote,
                                fontSize = 11.sp,
                                fontFamily = if (pal == EditorialPalette.NOTHING || pal == EditorialPalette.TE_PAPER) FontFamily.Monospace else FontFamily.Serif,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = qAlign,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = dividerColor, modifier = Modifier.padding(bottom = 6.dp))
                } else if (displayQuote.isNotEmpty()) {
                    Text(
                        displayQuote,
                        color = textColor,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = qAlign,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 6.dp)
                    )
                }

                if (hasInnerBezel) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape((pal.photoRadiusDp + 3).dp))
                            .background(card2Color)
                            .border(1.dp, borderColor, RoundedCornerShape((pal.photoRadiusDp + 3).dp))
                            .padding(5.dp)
                    ) {
                        PhotoBox(heightDp = 154)
                    }
                } else {
                    PhotoBox(heightDp = 164)
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 2.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                            .clip(if (btnShape == CircleShape) RoundedCornerShape(999.dp) else RoundedCornerShape(6.dp))
                            .background(Color(pal.pillBgHex))
                            .border(
                                1.dp,
                                Color(pal.pillBorderHex),
                                if (btnShape == CircleShape) RoundedCornerShape(999.dp) else RoundedCornerShape(6.dp)
                            )
                            .clickable { onToggleDrawer() }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isMasthead) shortPill else "$pendingCount Tugas · $notesCount Note $arrow",
                            color = Color(pal.pillTextHex),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (showHiFi) {
                    LinearProgressIndicator(
                        progress = { (if (mediaState.isActive) mediaState.progressPercent().coerceAtLeast(18) else 25) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 5.dp, start = 2.dp, end = 2.dp)
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = Color(0xFFEA580C),
                        trackColor = if (pal.isLight) Color(0xFFD4D4D8) else Color(0xFF27272A)
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                    thickness = 1.dp,
                    color = dividerColor
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (mediaState.isActive) Color(pal.spotifyHex) else mutedColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (mediaState.isActive) "${mediaState.title} · ${mediaState.artist}" else "Ketuk untuk buka Spotify",
                            color = mutedColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    TransportButtons()
                }
            }
        }
    }
}

private fun buildComposeLyricPreview(
    media: MediaPlaybackState,
    lyrics: TrackLyrics?,
    palette: EditorialPalette,
    lyricsEnabled: Boolean
): AnnotatedString {
    val bright = Color(palette.lyricActiveHex)
    val past = Color(palette.textHex)
    val dim = Color(palette.textHex).copy(alpha = if (palette.isLight) 0.40f else 0.46f)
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
private fun TasksAndNotesScreen(
    initialSubTab: DrawerTab,
    onSubTabChanged: (DrawerTab) -> Unit,
    reminders: List<ReminderEntity>,
    notes: List<NoteEntity>,
    onAddReminder: suspend (String, Int, Int) -> Unit,
    onToggleReminder: suspend (ReminderEntity) -> Unit,
    onDeleteReminder: suspend (ReminderEntity) -> Unit,
    onSaveNote: suspend (Long?, String, String, Boolean) -> Unit,
    onTogglePinNote: suspend (NoteEntity) -> Unit,
    onDeleteNote: suspend (NoteEntity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeSubTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }

    // Note Composer State
    var editingNoteId by remember { mutableStateOf<Long?>(null) }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var notePinned by remember { mutableStateOf(true) }

    // Task Composer State
    var taskTitle by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(9) }
    var minute by remember { mutableIntStateOf(30) }

    val dateFmt = remember { SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Tugas & Catatan Offline", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            "Tersimpan permanen di HP & langsung muncul di laci 2-tab widget.",
            fontSize = 12.sp,
            color = Color(0xFF94A3B8)
        )

        // Sub-Tab Switcher: [ ✎ Catatan | ✓ Pengingat Tugas ]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val isNotes = activeSubTab == DrawerTab.NOTES
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isNotes) Color(0xFFE5C787) else Color.Transparent)
                    .clickable {
                        activeSubTab = DrawerTab.NOTES
                        onSubTabChanged(DrawerTab.NOTES)
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "✎ Catatan (${notes.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isNotes) Color(0xFF111317) else Color(0xFFCBD5E1)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (!isNotes) Color(0xFFE5C787) else Color.Transparent)
                    .clickable {
                        activeSubTab = DrawerTab.TASKS
                        onSubTabChanged(DrawerTab.TASKS)
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "✓ Tugas (${reminders.count { !it.isDone }})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (!isNotes) Color(0xFF111317) else Color(0xFFCBD5E1)
                )
            }
        }

        if (activeSubTab == DrawerTab.NOTES) {
            // Note Composer Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (editingNoteId != null) "Edit Catatan" else "Bikin Catatan Baru",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (editingNoteId != null) {
                            Text(
                                "Batal",
                                fontSize = 12.sp,
                                color = Color(0xFFF87171),
                                modifier = Modifier.clickable {
                                    editingNoteId = null
                                    noteTitle = ""
                                    noteBody = ""
                                    notePinned = true
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it.take(60) },
                        label = { Text("Judul catatan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it.take(300) },
                        label = { Text("Isi catatan singkat...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = notePinned,
                                onCheckedChange = { notePinned = it }
                            )
                            Text("Pin ke laci Widget", fontSize = 12.5.sp)
                        }
                        Button(
                            onClick = {
                                val cleanT = noteTitle.trim().ifBlank { "Catatan Cepat" }
                                val cleanB = noteBody.trim()
                                scope.launch {
                                    onSaveNote(editingNoteId, cleanT, cleanB, notePinned)
                                    editingNoteId = null
                                    noteTitle = ""
                                    noteBody = ""
                                    notePinned = true
                                    Toast.makeText(context, "Catatan tersimpan ke widget!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = noteTitle.isNotBlank() || noteBody.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE5C787),
                                contentColor = Color(0xFF111317)
                            )
                        ) {
                            Text(
                                if (editingNoteId != null) "Update" else "+ Simpan Catatan",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            if (notes.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Belum ada catatan. Tulis satu di atas biar langsung tampil di laci Catatan widget.",
                        modifier = Modifier.padding(16.dp),
                        fontSize = 12.5.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(notes, key = { it.id }) { note ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editingNoteId = note.id
                                    noteTitle = note.title
                                    noteBody = note.body
                                    notePinned = note.isPinned
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = note.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(
                                                    if (note.isPinned) Color(0x33E5C787) else Color(0xFF1E2433)
                                                )
                                                .clickable { scope.launch { onTogglePinNote(note) } }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.PushPin,
                                                    contentDescription = "Pin",
                                                    tint = if (note.isPinned) Color(0xFFE5C787) else Color(0xFF94A3B8),
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    if (note.isPinned) "Dipin" else "Pin",
                                                    fontSize = 10.sp,
                                                    color = if (note.isPinned) Color(0xFFE5C787) else Color(0xFF94A3B8)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { scope.launch { onDeleteNote(note) } },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Hapus catatan",
                                                tint = Color(0xFFF87171),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                if (note.body.isNotBlank()) {
                                    Text(
                                        text = note.body,
                                        fontSize = 12.5.sp,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                                Text(
                                    text = "${dateFmt.format(Date(note.updatedAtMillis))} · Ketuk kartu untuk edit",
                                    fontSize = 10.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Tasks Sub-Tab
            OutlinedTextField(
                value = taskTitle,
                onValueChange = { taskTitle = it },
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
                        val clean = taskTitle.trim()
                        if (clean.isNotEmpty()) {
                            scope.launch {
                                onAddReminder(clean, hour, minute)
                                taskTitle = ""
                            }
                        }
                    },
                    enabled = taskTitle.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE5C787),
                        contentColor = Color(0xFF111317)
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah", fontWeight = FontWeight.Bold)
                }
            }

            if (reminders.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Belum ada tugas. Tambah satu biar muncul di laci Tugas widget.",
                        modifier = Modifier.padding(16.dp),
                        fontSize = 12.5.sp,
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
                                    onCheckedChange = { scope.launch { onToggleReminder(item) } }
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
                                IconButton(onClick = { scope.launch { onDeleteReminder(item) } }) {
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
}

@Composable
private fun SpotifyHyperOsScreen(mediaState: MediaPlaybackState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasNotifAccess by remember {
        mutableStateOf(MediaNotificationListener.isNotificationAccessEnabled(context))
    }
    var cachedLyrics by remember { mutableStateOf<TrackLyrics?>(null) }
    var isFetchingLyrics by remember { mutableStateOf(false) }
    var isSwitchingVersion by remember { mutableStateOf(false) }
    var versionHint by remember { mutableStateOf<String?>(null) }
    var liveLyricLine by remember { mutableStateOf("") }

    LaunchedEffect(mediaState.title, mediaState.artist, mediaState.durationMs, mediaState.isActive) {
        hasNotifAccess = MediaNotificationListener.isNotificationAccessEnabled(context)
        versionHint = null
        if (mediaState.isActive && mediaState.title.isNotBlank()) {
            isFetchingLyrics = true
            cachedLyrics = withContext(Dispatchers.IO) {
                LyricsRepository.getOrFetch(
                    context,
                    mediaState.title,
                    mediaState.artist,
                    mediaState.durationMs,
                    mediaState.album
                )
            }
            isFetchingLyrics = false
        } else {
            cachedLyrics = null
            liveLyricLine = ""
        }
    }

    // Live lyric line preview while on Spotify tab so user can sync offset in real time
    LaunchedEffect(mediaState, cachedLyrics) {
        val lyr = cachedLyrics
        if (!mediaState.isActive || lyr == null || (!lyr.hasSynced && !lyr.hasPlain)) {
            liveLyricLine = ""
            return@LaunchedEffect
        }
        while (true) {
            liveLyricLine = LyricsRepository.buildWidgetLyricSpannable(
                media = mediaState,
                lyrics = lyr,
                palette = EditorialPalette.LEICA,
                lyricsEnabled = true
            ).toString()
            if (!mediaState.isPlaying) break
            kotlinx.coroutines.delay(450L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Spotify, Lirik & HyperOS", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            "Kontrol Spotify offline (MediaSession) + lirik otomatis LRCLIB dengan cache lokal.",
            fontSize = 12.sp,
            color = Color(0xFF94A3B8)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Lagu & Status Lirik", fontSize = 12.sp, color = Color(0xFF94A3B8))
                Text(
                    text = if (mediaState.isActive) mediaState.title else "Belum ada lagu terdeteksi",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (mediaState.isActive) {
                    Text(
                        "${mediaState.artist} · ${if (mediaState.isPlaying) "Playing" else "Paused"}",
                        fontSize = 12.sp,
                        color = Color(0xFF4ADE80)
                    )
                    val lyricStatus = when {
                        isFetchingLyrics -> "Mengambil & menyimpan cache lirik..."
                        cachedLyrics?.hasSynced == true -> "Lirik Kata-per-Kata siap (${cachedLyrics!!.syncedLines.size} baris · tersimpan offline)"
                        cachedLyrics?.hasPlain == true -> "Lirik teks standar siap (tersimpan offline)"
                        else -> "Lirik belum ditemukan untuk lagu ini"
                    }
                    Text(lyricStatus, fontSize = 11.5.sp, color = Color(0xFFE5C787))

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

        if (mediaState.isActive && cachedLyrics != null && (cachedLyrics!!.hasSynced || cachedLyrics!!.hasPlain)) {
            val lyr = cachedLyrics!!
            val offsetSec = lyr.offsetMs / 1000.0
            val offsetLabel = when {
                lyr.offsetMs == 0L -> "Pas (0.0 dtk)"
                lyr.offsetMs < 0L -> String.format(Locale.US, "%.1f dtk (lebih lambat)", offsetSec)
                else -> String.format(Locale.US, "+%.1f dtk (lebih cepat)", offsetSec)
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sinkronisasi Timing Lirik", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(offsetLabel, fontSize = 11.5.sp, color = Color(0xFFE5C787))
                    }
                    Text(
                        "Lirik terlalu cepat? Tekan -2d / -0.5d untuk memperlambat (otomatis tersimpan khusus lagu ini).",
                        fontSize = 11.5.sp,
                        color = Color(0xFF94A3B8)
                    )
                    if (liveLyricLine.isNotBlank()) {
                        Text(
                            text = "♪ $liveLyricLine",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFF8FAFC),
                            maxLines = 2
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val applyOffset: (Long) -> Unit = { deltaMs ->
                            scope.launch {
                                val updated = withContext(Dispatchers.IO) {
                                    if (deltaMs == 0L) {
                                        LyricsRepository.resetTrackOffset(
                                            context,
                                            mediaState.title,
                                            mediaState.artist,
                                            mediaState.durationMs
                                        )
                                    } else {
                                        LyricsRepository.adjustTrackOffset(
                                            context,
                                            mediaState.title,
                                            mediaState.artist,
                                            mediaState.durationMs,
                                            deltaMs
                                        )
                                    }
                                }
                                if (updated != null) {
                                    cachedLyrics = updated
                                    MomentBoxWidgetProvider.requestDirectUpdate(context)
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { applyOffset(-2000L) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("-2d", fontSize = 12.sp) }

                        OutlinedButton(
                            onClick = { applyOffset(-500L) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("-0.5d", fontSize = 12.sp) }

                        OutlinedButton(
                            onClick = { applyOffset(0L) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("0d", fontSize = 12.sp) }

                        OutlinedButton(
                            onClick = { applyOffset(500L) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("+0.5d", fontSize = 12.sp) }

                        OutlinedButton(
                            onClick = { applyOffset(2000L) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("+2d", fontSize = 12.sp) }
                    }

                    OutlinedButton(
                        enabled = !isSwitchingVersion,
                        onClick = {
                            scope.launch {
                                isSwitchingVersion = true
                                val (switched, total) = withContext(Dispatchers.IO) {
                                    LyricsRepository.fetchAlternativeVersion(
                                        context,
                                        mediaState.title,
                                        mediaState.artist,
                                        mediaState.durationMs,
                                        mediaState.album
                                    )
                                }
                                isSwitchingVersion = false
                                if (switched != null) {
                                    cachedLyrics = switched
                                    versionHint = if (total > 1) {
                                        "Beralih ke versi ${switched.versionIndex + 1} dari $total"
                                    } else {
                                        "Hanya ada 1 versi lirik — geser dengan tombol - / + di atas"
                                    }
                                    MomentBoxWidgetProvider.requestDirectUpdate(context)
                                } else {
                                    versionHint = "Gagal memuat versi lain (cek koneksi internet)"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isSwitchingVersion) "Mencari versi lirik lain..." else "Coba Versi Timing Lirik Lain (LRCLIB)",
                            fontSize = 12.5.sp
                        )
                    }
                    if (!versionHint.isNullOrBlank()) {
                        Text(versionHint!!, fontSize = 11.5.sp, color = Color(0xFF93C5FD))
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
                    badgeColor = if (hasNotifAccess) Color(0xFF4ADE80) else Color(0xFFF59E0B),
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                )
                SettingRow(
                    title = "2. Autostart & Baterai: Tanpa pembatasan",
                    subtitle = "Biar HyperOS gak matiin listener lagu, lirik, & alarm tugas",
                    badge = "Info Apl",
                    badgeColor = Color(0xFFE5C787),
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
                MediaNotificationListener.ensureConnectedAndTicking(context)
                if (mediaState.isActive && mediaState.title.isNotBlank()) {
                    scope.launch {
                        isFetchingLyrics = true
                        cachedLyrics = withContext(Dispatchers.IO) {
                            LyricsRepository.getOrFetch(
                                context,
                                mediaState.title,
                                mediaState.artist,
                                mediaState.durationMs,
                                mediaState.album
                            )
                        }
                        isFetchingLyrics = false
                        MomentBoxWidgetProvider.requestDirectUpdate(context)
                    }
                } else {
                    MomentBoxWidgetProvider.requestDirectUpdate(context)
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
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1A202D))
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

@Composable
private fun MomentsTimelineScreen(
    moments: List<MomentEntity>,
    currentConfig: WidgetConfig,
    mediaState: MediaPlaybackState,
    onSaveMoment: suspend (lyricLine: String, noteText: String) -> Unit,
    onDeleteMoment: suspend (MomentEntity) -> Unit,
    onOpenExportStudio: (ExportSession) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var quickNote by remember { mutableStateOf("") }
    var activeLyrics by remember { mutableStateOf<TrackLyrics?>(null) }
    var liveLyricLine by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()) }

    LaunchedEffect(mediaState.title, mediaState.artist, mediaState.durationMs, mediaState.isActive) {
        if (mediaState.isActive && mediaState.title.isNotBlank()) {
            activeLyrics = withContext(Dispatchers.IO) {
                LyricsRepository.getOrFetch(
                    context,
                    mediaState.title,
                    mediaState.artist,
                    mediaState.durationMs,
                    mediaState.album
                )
            }
        } else {
            activeLyrics = null
            liveLyricLine = ""
        }
    }

    LaunchedEffect(mediaState, activeLyrics) {
        val lyr = activeLyrics
        if (!mediaState.isActive || lyr == null || (!lyr.hasSynced && !lyr.hasPlain)) {
            liveLyricLine = ""
            return@LaunchedEffect
        }
        while (true) {
            liveLyricLine = LyricsRepository.buildWidgetLyricSpannable(
                media = mediaState,
                lyrics = lyr,
                palette = EditorialPalette.LEICA,
                lyricsEnabled = true
            ).toString()
            if (!mediaState.isPlaying) break
            delay(450L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Timeline Momen", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Foto + lagu + bait lirik + catatan tersimpan offline di HP.",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
            }
            Text(
                "${moments.size} Momen",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFE5C787)
            )
        }

        // 1-Tap Save Moment Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1-Tap Simpan Momen Sekarang", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (mediaState.isActive) {
                        "♪ ${mediaState.title} · ${mediaState.artist}"
                    } else {
                        "Tidak ada lagu aktif — tetap bisa simpan foto & catatan hari ini"
                    },
                    fontSize = 12.sp,
                    color = Color(0xFF4ADE80)
                )
                if (liveLyricLine.isNotBlank()) {
                    Text(
                        text = "“$liveLyricLine”",
                        fontSize = 12.5.sp,
                        fontStyle = FontStyle.Italic,
                        color = Color(0xFFF8FAFC),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedTextField(
                    value = quickNote,
                    onValueChange = { quickNote = it.take(160) },
                    label = { Text("Catatan singkat hari ini (opsional)") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        scope.launch {
                            onSaveMoment(liveLyricLine, quickNote.trim())
                            quickNote = ""
                            Toast.makeText(context, "✦ Momen tersimpan offline!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Momen ke Timeline", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (moments.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Belum ada momen tersimpan. Putar lagu favorit di Spotify lalu ketuk Simpan Momen di atas!",
                    fontSize = 12.5.sp,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            moments.forEach { m ->
                val photoFile = remember(m.photoFileName) {
                    StoryExporter.resolveMomentPhotoFile(context, m.photoFileName)
                }
                val thumbBmp = remember(photoFile?.absolutePath) {
                    photoFile?.let { PhotoProcessor.loadThumbnail(context, "moments/${it.name}", 240) }
                        ?: photoFile?.let {
                            try {
                                android.graphics.BitmapFactory.decodeFile(it.absolutePath)
                            } catch (_: Exception) {
                                null
                            }
                        }
                }
                val mPal = EditorialPalette.fromId(m.paletteId)

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            if (thumbBmp != null) {
                                Image(
                                    bitmap = thumbBmp.asImageBitmap(),
                                    contentDescription = "Foto Momen",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(mPal.card2Hex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("h!", fontWeight = FontWeight.Bold, color = Color(mPal.dotActiveHex))
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    dateFmt.format(Date(m.createdAtMillis)),
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8)
                                )
                                if (m.songTitle.isNotBlank()) {
                                    Text(
                                        "${m.songTitle}${if (m.songArtist.isNotBlank()) " · ${m.songArtist}" else ""}",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (m.lyricSnippet.isNotBlank()) {
                                    Text(
                                        "“${m.lyricSnippet}”",
                                        fontSize = 12.sp,
                                        fontStyle = FontStyle.Italic,
                                        color = Color(0xFFE5C787),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (m.noteText.isNotBlank()) {
                                    Text(m.noteText, fontSize = 12.5.sp, color = Color(0xFFF3F4F6))
                                } else if (m.quoteText.isNotBlank()) {
                                    Text(m.quoteText, fontSize = 12.sp, color = Color(0xFFCBD5E1))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val momentDateStr = SimpleDateFormat("dd MMM yyyy", Locale.US)
                                        .format(Date(m.createdAtMillis))
                                    onOpenExportStudio(
                                        ExportSession(
                                            initialPhotoFile = photoFile,
                                            initialStyle = ExportStyleConfig(
                                                quote = m.noteText.ifBlank { m.quoteText.ifBlank { currentConfig.quote } },
                                                lyric = m.lyricSnippet,
                                                songTitle = m.songTitle,
                                                songArtist = m.songArtist,
                                                customDate = momentDateStr,
                                                showLyric = m.lyricSnippet.isNotBlank(),
                                                showSong = m.songTitle.isNotBlank()
                                            )
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Export Story 9:16", fontSize = 12.sp)
                            }
                            IconButton(
                                onClick = {
                                    scope.launch { onDeleteMoment(m) }
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus Momen", tint = Color(0xFFF87171))
                            }
                        }
                    }
                }
            }
        }

        // Offline 1-File Backup & Restore Card
        var isBackupBusy by remember { mutableStateOf(false) }
        var backupStatusMsg by remember { mutableStateOf<String?>(null) }

        val backupLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/zip")
        ) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    isBackupBusy = true
                    backupStatusMsg = "Menyimpan backup..."
                    val res = OfflineBackupManager.exportToUri(context, uri)
                    isBackupBusy = false
                    res.onSuccess { s ->
                        val msg = "Backup sukses: ${s.momentsCount} momen, ${s.notesCount} catatan, ${s.remindersCount} tugas, ${s.photosCount} foto"
                        backupStatusMsg = msg
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        val msg = "Backup gagal: ${err.message ?: "error"}"
                        backupStatusMsg = msg
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        val restoreLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    isBackupBusy = true
                    backupStatusMsg = "Memulihkan backup..."
                    val res = OfflineBackupManager.importFromUri(context, uri)
                    isBackupBusy = false
                    res.onSuccess { s ->
                        val msg = "Restore sukses: +${s.momentsCount} momen, +${s.notesCount} catatan, +${s.remindersCount} tugas, ${s.photosCount} foto"
                        backupStatusMsg = msg
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        val msg = "Restore gagal: ${err.message ?: "file tidak valid"}"
                        backupStatusMsg = msg
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup & Restore Offline (1 File)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Simpan semua Momen, Catatan, Tugas, setting widget, dan foto ke 1 file .zip di HP — aman buat pindah HP atau install ulang.",
                    fontSize = 11.5.sp,
                    color = Color(0xFF94A3B8)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { backupLauncher.launch(OfflineBackupManager.suggestedFileName()) },
                        enabled = !isBackupBusy,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Backup (.zip)", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        enabled = !isBackupBusy,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Restore (.zip)", fontSize = 12.sp)
                    }
                }
                if (isBackupBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                backupStatusMsg?.let { msg ->
                    Text(msg, fontSize = 11.5.sp, color = Color(0xFFE5C787))
                }
            }
        }
    }
}

private data class ExportSession(
    val initialPhotoFile: File?,
    val initialStyle: ExportStyleConfig
)

@Composable
private fun ExportStudioScreen(
    initialSession: ExportSession,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var style by remember { mutableStateOf(initialSession.initialStyle) }
    var customPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var previewPhotoBmp by remember { mutableStateOf<Bitmap?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            StoryExporter.ensureFontsLoaded(context)
        }
    }

    LaunchedEffect(initialSession.initialPhotoFile?.absolutePath, customPhotoUri) {
        val loaded = withContext(Dispatchers.IO) {
            StoryExporter.ensureFontsLoaded(context)
            val uri = customPhotoUri
            if (uri != null) {
                StoryExporter.decodePhotoFromUri(context, uri, maxDim = 1440)
            } else {
                StoryExporter.decodePhotoFromFile(initialSession.initialPhotoFile, maxDim = 1440)
            }
        }
        previewPhotoBmp = loaded
    }

    val previewCardBmp = remember(style, previewPhotoBmp) {
        StoryExporter.renderStoryBitmap(
            style = style,
            sourcePhoto = previewPhotoBmp,
            previewMode = true
        )
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            customPhotoUri = uri
        }
    }

    fun runExport(alsoShare: Boolean) {
        if (isExporting) return
        scope.launch {
            isExporting = true
            val result = withContext(Dispatchers.IO) {
                val fullSrc = customPhotoUri?.let {
                    StoryExporter.decodePhotoFromUri(context, it, maxDim = 3200)
                } ?: StoryExporter.decodePhotoFromFile(initialSession.initialPhotoFile, maxDim = 3200)
                val finalBmp = StoryExporter.renderStoryBitmap(
                    style = style,
                    sourcePhoto = fullSrc,
                    previewMode = false
                )
                fullSrc?.recycle()
                val saved = StoryExporter.saveStoryToGallery(context, finalBmp)
                val shared = if (alsoShare) StoryExporter.shareStoryPng(context, finalBmp) else false
                finalBmp.recycle()
                saved to shared
            }
            isExporting = false
            if (result.first) {
                Toast.makeText(
                    context,
                    if (alsoShare) "Tersimpan 2K PNG & membuka menu bagikan..." else "Kartu 2K PNG tersimpan di Galeri (Pictures/hays)!",
                    Toast.LENGTH_SHORT
                ).show()
            } else if (!result.second) {
                Toast.makeText(context, "Gagal menyimpan gambar 2K PNG", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    enabled = !isExporting,
                    onClick = { runExport(alsoShare = false) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isExporting) "Menyimpan..." else "Simpan 2K PNG", fontSize = 12.5.sp)
                }
                Button(
                    enabled = !isExporting,
                    onClick = { runExport(alsoShare = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bagikan IG / WA", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onClose)
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Kembali")
                    Text("Export Studio 9:16", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        galleryPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Foto Galeri", fontSize = 12.sp)
                }
            }

            // Crisp 9:16 Live Preview
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = previewCardBmp.asImageBitmap(),
                    contentDescription = "Preview 9:16",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(230.dp)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Color(0xFF2B3242), RoundedCornerShape(18.dp))
                )
            }

            // 10 Templates Selector
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("10 Referensi Desain", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExportTemplate.entries) { tpl ->
                            FilterChip(
                                selected = style.template == tpl,
                                onClick = { style = style.copy(template = tpl) },
                                label = { Text("${tpl.code} · ${tpl.label}", fontSize = 12.sp) }
                            )
                        }
                    }

                    Text("Pilih Font (Literature IG Story)", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExportFont.entries) { f ->
                            FilterChip(
                                selected = style.font == f,
                                onClick = { style = style.copy(font = f) },
                                label = { Text(f.label, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            // Sliders + Position + Tone + Text Color
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ukuran Teks", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            Text("${(style.textScale * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Slider(
                            value = style.textScale,
                            onValueChange = { style = style.copy(textScale = it) },
                            valueRange = 0.75f..1.35f
                        )
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Gelap / Dim Latar", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            Text("${(style.dimAlpha * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Slider(
                            value = style.dimAlpha,
                            onValueChange = { style = style.copy(dimAlpha = it) },
                            valueRange = 0f..0.70f
                        )
                    }

                    Text("Posisi Quote", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportQuotePos.entries.forEach { pos ->
                            FilterChip(
                                selected = style.quotePos == pos,
                                onClick = { style = style.copy(quotePos = pos) },
                                label = { Text(pos.label, fontSize = 12.sp) }
                            )
                        }
                    }

                    Text("Latar Framed (Buku / Polaroid / Split)", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFrameTone.entries.forEach { tone ->
                            FilterChip(
                                selected = style.frameTone == tone,
                                onClick = { style = style.copy(frameTone = tone) },
                                label = { Text(tone.label, fontSize = 12.sp) }
                            )
                        }
                    }

                    Text("Warna Teks (Full-Bleed)", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExportTextColor.entries) { col ->
                            FilterChip(
                                selected = style.textColor == col,
                                onClick = { style = style.copy(textColor = col) },
                                label = { Text(col.label, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            // Custom Date + 1-4 Line Quote & Lyric + Song + Toggles
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Isi Teks & Custom Tanggal", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)

                    OutlinedTextField(
                        value = style.customDate,
                        onValueChange = { style = style.copy(customDate = it.take(40)) },
                        label = { Text("Custom Tanggal (mis. 27 Dec 2026 / Sabtu Senja)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = style.quote,
                        onValueChange = { style = style.copy(quote = it.take(220)) },
                        label = { Text("Quote (1–4 baris, Enter untuk baris baru)") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = style.lyric,
                        onValueChange = { style = style.copy(lyric = it.take(260)) },
                        label = { Text("Bait Lirik (1–4 baris, Enter untuk baris baru)") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = style.songTitle,
                            onValueChange = { style = style.copy(songTitle = it.take(80)) },
                            label = { Text("Judul Lagu") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = style.songArtist,
                            onValueChange = { style = style.copy(songArtist = it.take(80)) },
                            label = { Text("Artis") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = style.showDate,
                            onClick = { style = style.copy(showDate = !style.showDate) },
                            label = { Text("Tanggal", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = style.showLyric,
                            onClick = { style = style.copy(showLyric = !style.showLyric) },
                            label = { Text("Lirik", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = style.showSong,
                            onClick = { style = style.copy(showSong = !style.showSong) },
                            label = { Text("Info Lagu", fontSize = 12.sp) }
                        )
                    }
                }
            }
        }
    }
}


