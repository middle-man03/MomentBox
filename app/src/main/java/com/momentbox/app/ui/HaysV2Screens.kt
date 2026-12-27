package com.momentbox.app.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momentbox.app.data.AppAccentColor
import com.momentbox.app.data.AppPresetMode
import com.momentbox.app.data.CityOption
import com.momentbox.app.data.CountdownEntity
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.ExpenseEntity
import com.momentbox.app.data.HaysHubPreferences
import com.momentbox.app.data.HaysHubState
import com.momentbox.app.data.INDONESIAN_CITIES
import com.momentbox.app.data.MediaPlaybackState
import com.momentbox.app.data.ModuleToggles
import com.momentbox.app.data.WidgetConfig
import com.momentbox.app.hub.CalendarReader
import com.momentbox.app.hub.DeviceCalendarInfo
import com.momentbox.app.hub.PomodoroController
import com.momentbox.app.hub.PrayerTimeCalculator
import com.momentbox.app.hub.ScreenTimeReader
import com.momentbox.app.hub.UpcomingCalendarEvent
import com.momentbox.app.hub.WeatherRepository
import com.momentbox.app.media.PhotoProcessor
import com.momentbox.app.widget.MomentBoxWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val EXPENSE_CATEGORIES = listOf("Makan", "Kopi", "Transport", "Lainnya")

private fun formatRupiah(amount: Long): String {
    val nf = NumberFormat.getInstance(Locale("in", "ID"))
    return if (amount < 0) "-Rp${nf.format(-amount)}" else "Rp${nf.format(amount)}"
}

private fun startOfTodayMillis(): Long {
    return Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun dynamicGreeting(city: String, weatherLabel: String, tempC: Int, showWeather: Boolean): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val salutation = when (hour) {
        in 4..10 -> "Pagi"
        in 11..14 -> "Siang"
        in 15..17 -> "Sore"
        else -> "Malam"
    }
    return if (showWeather) "$salutation, $city ${weatherLabel.lowercase(Locale.getDefault())} · ${tempC}°"
    else "$salutation · ${SimpleDateFormat("EEE, dd MMM", Locale("in", "ID")).format(Date())}"
}

@Composable
fun HaysDynamicAppTheme(
    activePalette: EditorialPalette,
    accent: AppAccentColor,
    amoledBlack: Boolean,
    content: @Composable () -> Unit
) {
    val primary = Color(accent.argb)
    val onPrimary = Color(accent.onAccentArgb)

    val scheme = if (activePalette.isLight && !amoledBlack) {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            background = Color(0xFFF6F3EC),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFECE7DC),
            onBackground = Color(0xFF1C1917),
            onSurface = Color(0xFF1C1917),
            onSurfaceVariant = Color(0xFF57534E),
            outline = Color(0xFFD8D2C5)
        )
    } else {
        val bg = if (amoledBlack) Color(0xFF000000) else Color(0xFF0B0C10)
        val surf = if (amoledBlack) Color(0xFF0D0E12) else Color(0xFF14161D)
        val surfVar = if (amoledBlack) Color(0xFF161820) else Color(0xFF1D202A)
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            background = bg,
            surface = surf,
            surfaceVariant = surfVar,
            onBackground = Color(0xFFF3F1EC),
            onSurface = Color(0xFFF3F1EC),
            onSurfaceVariant = Color(0xFF9E9B93),
            outline = Color(0xFF282B36)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun HaysHomeScreen(
    widgetConfig: WidgetConfig,
    selectedWidgetId: Int?,
    hubState: HaysHubState,
    modules: ModuleToggles,
    mediaState: MediaPlaybackState,
    countdowns: List<CountdownEntity>,
    expenses: List<ExpenseEntity>,
    hubPrefs: HaysHubPreferences,
    onChangeTheme: suspend (EditorialPalette) -> Unit,
    onAddExpense: suspend (String, String, Long) -> Unit,
    onAddCountdown: suspend (String, Long) -> Unit,
    onOpenExport: () -> Unit,
    onOpenTab: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val borderCol = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val mutedCol = MaterialTheme.colorScheme.onSurfaceVariant

    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var showQuickExpenseDialog by remember { mutableStateOf(false) }

    var upcomingEvents by remember { mutableStateOf<List<UpcomingCalendarEvent>>(emptyList()) }
    var screenTimeMin by remember { mutableStateOf<Int?>(null) }
    var clockTick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(hubState.cityLat, hubState.cityLon, hubState.hiddenCalendarIds) {
        withContext(Dispatchers.IO) {
            WeatherRepository.refreshIfNeeded(context, force = false)
        }
        upcomingEvents = withContext(Dispatchers.IO) {
            CalendarReader.getUpcomingEvents(context, hubState.hiddenCalendarIds, limit = 2)
        }
        screenTimeMin = withContext(Dispatchers.IO) {
            ScreenTimeReader.getTodayScreenTimeMinutes(context)
        }
    }

    LaunchedEffect(hubState.pomodoro.isRunning) {
        while (hubState.pomodoro.isRunning) {
            clockTick = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val nextPrayer = remember(hubState.cityLat, hubState.cityLon, clockTick / 30_000L) {
        PrayerTimeCalculator.computeNextPrayer(hubState.cityLat, hubState.cityLon)
    }

    val todayStart = remember { startOfTodayMillis() }
    val todaySpent = remember(expenses) {
        expenses.filter { it.createdAtMillis >= todayStart }.sumOf { it.amount }
    }
    val remainBudget = hubState.dailyBudgetRp - todaySpent
    val nearestCountdown = remember(countdowns) {
        countdowns.firstOrNull { it.daysRemaining() >= 0 } ?: countdowns.firstOrNull()
    }

    val activePhotoName = remember(widgetConfig.photoFiles, widgetConfig.activePhotoIndex) {
        val files = widgetConfig.photoFiles
        if (files.isEmpty()) null else files[widgetConfig.activePhotoIndex.coerceIn(0, files.lastIndex)]
    }
    val heroBitmap = remember(activePhotoName) {
        activePhotoName?.let { PhotoProcessor.loadThumbnail(context, it, 720) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Dynamic Greeting Header + Discreet & Appearance Quick Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dynamicGreeting(
                        city = hubState.cityName,
                        weatherLabel = hubState.weather.label,
                        tempC = hubState.weather.tempC,
                        showWeather = modules.weather
                    ),
                    fontSize = 12.sp,
                    color = mutedCol,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "hays!",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        scope.launch {
                            hubPrefs.setDiscreetMode(!hubState.discreetMode)
                            MomentBoxWidgetProvider.requestDirectUpdate(context)
                        }
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (hubState.discreetMode) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface
                        )
                        .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        imageVector = if (hubState.discreetMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Mode Privasi",
                        tint = if (hubState.discreetMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                OutlinedButton(
                    onClick = { showAppearanceDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, borderCol),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Tampilan", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 2. Preset Chips (Santai / Kuliah / Lengkap) + Quick Add (+)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppPresetMode.entries.forEach { preset ->
                    FilterChip(
                        selected = hubState.preset == preset,
                        onClick = {
                            scope.launch {
                                hubPrefs.applyPreset(selectedWidgetId, preset)
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            }
                        },
                        label = { Text(preset.label, fontSize = 12.sp) }
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { showQuickAddDialog = true },
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text("Tambah", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 3. Hero Moment Photo + Quote + Smart Spotify/Prayer Footer
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "“${widgetConfig.quote.ifBlank { "Lari sebentar, pulang waras." }}”",
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onOpenExport,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export 9:16", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onOpenTab(1) }
                ) {
                    if (heroBitmap != null) {
                        Image(
                            bitmap = heroBitmap.asImageBitmap(),
                            contentDescription = "Foto Hari Ini",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                                    startY = 120f
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        if (mediaState.isActive) {
                            Text(
                                text = "♪ ${mediaState.title}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = mediaState.artist.ifBlank { "Sedang diputar di Spotify" },
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = if (modules.prayer) "🕌 ${nextPrayer.name} ${nextPrayer.timeText} · ${nextPrayer.remainingText}"
                                else "${hubState.weather.icon} ${hubState.weather.tempC}° ${hubState.weather.label}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = hubState.weather.tip,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 4. Glance 2-Column Tiles (Sholat, Countdown, Budget, Screen Time)
        if (modules.prayer || modules.countdown) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (modules.prayer) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.weight(1f).clickable { onOpenTab(4) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("🕌 Sholat · Kemenag", fontSize = 11.sp, color = mutedCol)
                            Text(nextPrayer.name, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${nextPrayer.timeText} · ${nextPrayer.remainingText}",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                if (modules.countdown) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.weight(1f).clickable { onOpenTab(3) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("⏳ Countdown", fontSize = 11.sp, color = mutedCol)
                                Text(
                                    nearestCountdown?.badgeLabel() ?: "+ Baru",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                nearestCountdown?.title ?: "Tambah tanggal penting",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            LinearProgressIndicator(
                                progress = { (nearestCountdown?.progressPercent() ?: 20) / 100f },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }

        if (modules.budget || modules.screenTime) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (modules.budget) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("💸 Sisa Hari Ini", fontSize = 11.sp, color = mutedCol)
                            Text(
                                text = if (hubState.discreetMode) "Rp ••••••" else formatRupiah(remainBudget),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "+ Catat Cepat",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { showQuickExpenseDialog = true }
                            )
                        }
                    }
                }
                if (modules.screenTime) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.weight(1f).clickable { onOpenTab(4) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("📱 Screen Time", fontSize = 11.sp, color = mutedCol)
                            Text(
                                text = screenTimeMin?.let { ScreenTimeReader.formatMinutes(it) } ?: "Izin diperlukan",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Target max ${ScreenTimeReader.formatMinutes(hubState.screenTimeLimitMin)}",
                                fontSize = 11.sp,
                                color = mutedCol
                            )
                        }
                    }
                }
            }
        }

        // 5. Google Calendar Card
        if (modules.calendar) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth().clickable { onOpenTab(4) }
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("📅 Google Calendar", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text("Terdekat", fontSize = 11.5.sp, color = mutedCol)
                    }
                    if (!CalendarReader.hasPermission(context)) {
                        Text(
                            "Ketuk tab Modul untuk aktifkan izin Kalender HP (tanpa login ulang).",
                            fontSize = 12.sp,
                            color = mutedCol
                        )
                    } else if (upcomingEvents.isEmpty()) {
                        Text("Tidak ada jadwal dalam 36 jam ke depan.", fontSize = 12.sp, color = mutedCol)
                    } else {
                        upcomingEvents.forEachIndexed { idx, ev ->
                            if (idx > 0) HorizontalDivider(color = borderCol)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        ev.timeLabel(),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ev.title, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (ev.location.isNotBlank()) {
                                            Text(ev.location, fontSize = 11.sp, color = mutedCol, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                                Text(ev.relativeTag(), fontSize = 11.sp, color = mutedCol)
                            }
                        }
                    }
                }
            }
        }

        // 6. WA & Gmail Priority Card
        if (modules.messages) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("💬 WA & Gmail Prioritas", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${hubState.priorityMessages.size} aktif",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (hubState.priorityMessages.isEmpty()) {
                        Text(
                            "Belum ada pesan prioritas masuk. Tetap tertangkap walau mode Jangan Ganggu aktif.",
                            fontSize = 12.sp,
                            color = mutedCol
                        )
                    } else {
                        hubState.priorityMessages.take(3).forEach { msg ->
                            Text(
                                text = if (hubState.discreetMode) {
                                    "${msg.source} · ${msg.sender}: (Isi disembunyikan — Mode Privasi)"
                                } else {
                                    "${msg.source} · ${msg.sender}: ${msg.snippet}"
                                },
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 7. Pomodoro Quick Card
        if (modules.focus) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            if (hubState.pomodoro.isBreak) "⏱ Istirahat Pomodoro" else "⏱ Fokus Pomodoro",
                            fontSize = 12.sp,
                            color = mutedCol
                        )
                        Text(
                            hubState.pomodoro.formattedClock(clockTick),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = { scope.launch { PomodoroController.toggleStartPause(context) } },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (hubState.pomodoro.isRunning) "Jeda" else "Mulai", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showAppearanceDialog) {
        QuickAppearanceDialog(
            hubState = hubState,
            activePalette = widgetConfig.palette,
            hubPrefs = hubPrefs,
            onChangeTheme = onChangeTheme,
            onDismiss = { showAppearanceDialog = false }
        )
    }

    if (showQuickExpenseDialog) {
        QuickExpenseDialog(
            onSave = { title, cat, amount ->
                scope.launch {
                    onAddExpense(title, cat, amount)
                    showQuickExpenseDialog = false
                    Toast.makeText(context, "Pengeluaran dicatat!", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showQuickExpenseDialog = false }
        )
    }

    if (showQuickAddDialog) {
        QuickAddHubDialog(
            onAddExpense = {
                showQuickAddDialog = false
                showQuickExpenseDialog = true
            },
            onSaveCountdown = { title, daysAhead ->
                scope.launch {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysAhead) }
                    onAddCountdown(title, cal.timeInMillis)
                    showQuickAddDialog = false
                    Toast.makeText(context, "Countdown H-$daysAhead tersimpan!", Toast.LENGTH_SHORT).show()
                }
            },
            onOpenTasks = {
                showQuickAddDialog = false
                onOpenTab(3)
            },
            onDismiss = { showQuickAddDialog = false }
        )
    }
}

@Composable
fun HaysProductiveScreen(
    hubState: HaysHubState,
    countdowns: List<CountdownEntity>,
    expenses: List<ExpenseEntity>,
    hubPrefs: HaysHubPreferences,
    initialSubTab: Int = 0,
    onAddExpense: suspend (String, String, Long) -> Unit,
    onDeleteExpense: suspend (Long) -> Unit,
    onAddCountdown: suspend (String, Long) -> Unit,
    onDeleteCountdown: suspend (Long) -> Unit,
    tasksContent: @Composable () -> Unit,
    spotifyContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val borderCol = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val mutedCol = MaterialTheme.colorScheme.onSurfaceVariant

    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 3)) } // 0=Fokus, 1=Keuangan, 2=Tugas & H-N, 3=Spotify
    var showExpenseDialog by remember { mutableStateOf(false) }
    var showCountdownDialog by remember { mutableStateOf(false) }
    var clockTick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(hubState.pomodoro.isRunning) {
        while (hubState.pomodoro.isRunning) {
            clockTick = System.currentTimeMillis()
            delay(1000L)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("⏱ Fokus", "💸 Keuangan", "✓ Tugas & H-N", "♪ Spotify").forEachIndexed { idx, title ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(title, fontSize = 12.sp) }
                )
            }
        }

        when (subTab) {
            0 -> {
                val pomo = hubState.pomodoro
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                if (pomo.isBreak) "MODE ISTIRAHAT" else "MODE FOKUS POMODORO",
                                fontSize = 12.sp,
                                color = mutedCol,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                pomo.formattedClock(clockTick),
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { scope.launch { PomodoroController.toggleStartPause(context) } },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(if (pomo.isRunning) "Jeda" else "Mulai Fokus", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { scope.launch { PomodoroController.reset(context) } },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Reset")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !pomo.isBreak,
                                    onClick = { scope.launch { PomodoroController.reset(context, switchToBreak = false) } },
                                    label = { Text("Fokus (${pomo.focusMinutes}m)") }
                                )
                                FilterChip(
                                    selected = pomo.isBreak,
                                    onClick = { scope.launch { PomodoroController.reset(context, switchToBreak = true) } },
                                    label = { Text("Istirahat (${pomo.breakMinutes}m)") }
                                )
                            }
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Preset Durasi", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(15 to 3, 25 to 5, 45 to 10, 60 to 10).forEach { (f, b) ->
                                    FilterChip(
                                        selected = pomo.focusMinutes == f,
                                        onClick = {
                                            scope.launch {
                                                PomodoroController.updateDurations(context, f, b, pomo.silentInClass)
                                            }
                                        },
                                        label = { Text("${f}/${b}m", fontSize = 12.sp) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Senyapkan di Kelas", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text("Notifikasi tanpa getar/suara saat sesi selesai", fontSize = 11.5.sp, color = mutedCol)
                                }
                                Switch(
                                    checked = pomo.silentInClass,
                                    onCheckedChange = { silent ->
                                        scope.launch {
                                            PomodoroController.updateDurations(context, pomo.focusMinutes, pomo.breakMinutes, silent)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                val todayStart = remember { startOfTodayMillis() }
                val todayList = remember(expenses) { expenses.filter { it.createdAtMillis >= todayStart } }
                val spentToday = remember(todayList) { todayList.sumOf { it.amount } }
                val remain = hubState.dailyBudgetRp - spentToday
                var budgetInput by remember(hubState.dailyBudgetRp) { mutableStateOf(hubState.dailyBudgetRp.toString()) }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Sisa Budget Hari Ini", fontSize = 12.sp, color = mutedCol)
                                    Text(
                                        if (hubState.discreetMode) "Rp ••••••" else formatRupiah(remain),
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Terpakai: ${if (hubState.discreetMode) "•••" else formatRupiah(spentToday)} / ${formatRupiah(hubState.dailyBudgetRp)}",
                                        fontSize = 11.5.sp,
                                        color = mutedCol
                                    )
                                }
                                Button(
                                    onClick = { showExpenseDialog = true },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("+ Catat", fontWeight = FontWeight.Bold)
                                }
                            }

                            HorizontalDivider(color = borderCol)
                            Text("Grafik Pengeluaran per Kategori", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            EXPENSE_CATEGORIES.forEach { cat ->
                                val catSum = todayList.filter { it.category == cat }.sumOf { it.amount }
                                if (catSum > 0L) {
                                    val ratio = (catSum.toFloat() / hubState.dailyBudgetRp.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(cat, fontSize = 12.sp)
                                            Text(
                                                if (hubState.discreetMode) "•••" else formatRupiah(catSum),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { ratio },
                                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Daily budget target setter
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = budgetInput,
                                onValueChange = { budgetInput = it.filter { ch -> ch.isDigit() }.take(9) },
                                label = { Text("Budget Harian (Rp)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                val parsed = budgetInput.toLongOrNull() ?: return@Button
                                scope.launch {
                                    hubPrefs.setDailyBudget(parsed)
                                    MomentBoxWidgetProvider.requestDirectUpdate(context)
                                    Toast.makeText(context, "Budget harian diperbarui!", Toast.LENGTH_SHORT).show()
                                }
                            }) {
                                Text("Simpan")
                            }
                        }
                    }

                    // Expense History
                    Text("Riwayat Pengeluaran", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    if (expenses.isEmpty()) {
                        Text("Belum ada pengeluaran dicatat hari ini.", fontSize = 12.sp, color = mutedCol)
                    } else {
                        val fmt = remember { SimpleDateFormat("dd MMM · HH:mm", Locale.US) }
                        expenses.take(30).forEach { exp ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, borderCol),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(exp.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${exp.category} · ${fmt.format(Date(exp.createdAtMillis))}", fontSize = 11.sp, color = mutedCol)
                                    }
                                    Text(
                                        if (hubState.discreetMode) "•••" else formatRupiah(exp.amount),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(onClick = { scope.launch { onDeleteExpense(exp.id) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact Countdown Manager bar on top of existing Tasks & Notes
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("⏳ Countdown Hari Penting", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = { showCountdownDialog = true }) {
                                    Text("+ Tambah H-N", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (countdowns.isEmpty()) {
                                Text("Belum ada countdown. Tambah UTS atau deadline tugas!", fontSize = 12.sp, color = mutedCol)
                            } else {
                                countdowns.take(4).forEach { cd ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cd.title, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                            LinearProgressIndicator(
                                                progress = { cd.progressPercent() / 100f },
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(4.dp).clip(RoundedCornerShape(4.dp))
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Text(cd.badgeLabel(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        IconButton(onClick = { scope.launch { onDeleteCountdown(cd.id) } }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        tasksContent()
                    }
                }
            }
            3 -> spotifyContent()
        }
    }

    if (showExpenseDialog) {
        QuickExpenseDialog(
            onSave = { title, cat, amt ->
                scope.launch {
                    onAddExpense(title, cat, amt)
                    showExpenseDialog = false
                }
            },
            onDismiss = { showExpenseDialog = false }
        )
    }

    if (showCountdownDialog) {
        AddCountdownDialog(
            onSave = { title, days ->
                scope.launch {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }
                    onAddCountdown(title, cal.timeInMillis)
                    showCountdownDialog = false
                }
            },
            onDismiss = { showCountdownDialog = false }
        )
    }
}

@Composable
fun HaysModulesSettingsScreen(
    selectedWidgetId: Int?,
    hubState: HaysHubState,
    modules: ModuleToggles,
    hubPrefs: HaysHubPreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val borderCol = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val mutedCol = MaterialTheme.colorScheme.onSurfaceVariant

    var cityQuery by remember { mutableStateOf("") }
    var waKeywords by remember(hubState.priorityWaKeywords) { mutableStateOf(hubState.priorityWaKeywords) }
    var gmailKeywords by remember(hubState.priorityGmailKeywords) { mutableStateOf(hubState.priorityGmailKeywords) }
    var calendars by remember { mutableStateOf<List<DeviceCalendarInfo>>(emptyList()) }
    var hasCalPerm by remember { mutableStateOf(CalendarReader.hasPermission(context)) }
    var hasUsagePerm by remember { mutableStateOf(ScreenTimeReader.hasUsageAccess(context)) }

    val calPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCalPerm = granted
        if (granted) {
            scope.launch {
                calendars = withContext(Dispatchers.IO) { CalendarReader.listCalendars(context) }
                MomentBoxWidgetProvider.requestDirectUpdate(context)
            }
        }
    }

    LaunchedEffect(hasCalPerm) {
        if (hasCalPerm) {
            calendars = withContext(Dispatchers.IO) { CalendarReader.listCalendars(context) }
        }
        hasUsagePerm = ScreenTimeReader.hasUsageAccess(context)
    }

    val nextPrayer = remember(hubState.cityLat, hubState.cityLon) {
        PrayerTimeCalculator.computeNextPrayer(hubState.cityLat, hubState.cityLon)
    }

    fun updateModules(transform: (ModuleToggles) -> ModuleToggles) {
        scope.launch {
            hubPrefs.saveModules(selectedWidgetId, transform(modules))
            MomentBoxWidgetProvider.requestDirectUpdate(context)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Atur Modul & Pengaturan", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            "Semua saklar di bawah independen untuk widget aktif saat ini. Matikan yang tidak kamu butuhkan biar tetap bersih.",
            fontSize = 12.sp,
            color = mutedCol
        )

        // 1. Master Light-Switch Board
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Saklar Modul (ON / OFF)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                ModuleSwitchRow("☁ Cuaca (Open-Meteo)", "Refresh tiap 20 menit · ${hubState.cityName}", modules.weather) { on ->
                    updateModules { it.copy(weather = on) }
                }
                ModuleSwitchRow("🕌 Jadwal Sholat Kemenag RI", "Hitung mundur sholat berikutnya (offline)", modules.prayer) { on ->
                    updateModules { it.copy(prayer = on) }
                }
                ModuleSwitchRow("📅 Google Calendar HP", "1–2 jadwal terdekat + ruang kelas", modules.calendar) { on ->
                    updateModules { it.copy(calendar = on) }
                }
                ModuleSwitchRow("⏳ Countdown Hari Penting", "Format H-4 + garis progres", modules.countdown) { on ->
                    updateModules { it.copy(countdown = on) }
                }
                ModuleSwitchRow("✓ Tugas & Reminder", "Tersimpan lokal di hays!", modules.tasks) { on ->
                    updateModules { it.copy(tasks = on) }
                }
                ModuleSwitchRow("⏱ Pomodoro / Fokus", "Mulai/Jeda langsung dari widget saat Spotify mati", modules.focus) { on ->
                    updateModules { it.copy(focus = on) }
                }
                ModuleSwitchRow("📱 Screen Time", "Total jam pakai HP hari ini", modules.screenTime) { on ->
                    updateModules { it.copy(screenTime = on) }
                }
                ModuleSwitchRow("💬 WA & Gmail Prioritas", "Potongan pesan penting (jalan walau DND)", modules.messages) { on ->
                    updateModules { it.copy(messages = on) }
                }
                ModuleSwitchRow("💸 Dompet / Budget Harian", "Sisa budget hari ini + grafik kategori", modules.budget) { on ->
                    updateModules { it.copy(budget = on) }
                }
            }
        }

        // 2. City Picker (Weather & Prayer)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Kota Cuaca & Sholat", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${hubState.cityName} · ${hubState.weather.icon} ${hubState.weather.tempC}° ${hubState.weather.label}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = {
                        scope.launch {
                            WeatherRepository.refreshIfNeeded(context, force = true)
                            MomentBoxWidgetProvider.requestDirectUpdate(context)
                            Toast.makeText(context, "Cuaca diperbarui!", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Cuaca")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    INDONESIAN_CITIES.forEach { c ->
                        FilterChip(
                            selected = hubState.cityName.equals(c.name, ignoreCase = true),
                            onClick = {
                                scope.launch {
                                    hubPrefs.setCity(c)
                                    WeatherRepository.refreshIfNeeded(context, force = true)
                                    MomentBoxWidgetProvider.requestDirectUpdate(context)
                                }
                            },
                            label = { Text(c.name, fontSize = 12.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = cityQuery,
                        onValueChange = { cityQuery = it },
                        label = { Text("Cari kota lain...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        scope.launch {
                            val found = WeatherRepository.searchCity(cityQuery)
                            if (found != null) {
                                hubPrefs.setCity(found)
                                WeatherRepository.refreshIfNeeded(context, force = true)
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                                cityQuery = ""
                                Toast.makeText(context, "Kota diatur ke ${found.name}", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Kota tidak ditemukan", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) {
                        Text("Cari")
                    }
                }
                // Today's 5 Prayer Times
                HorizontalDivider(color = borderCol)
                Text("Jadwal Sholat Hari Ini (Kemenag RI)", fontSize = 12.sp, color = mutedCol)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    nextPrayer.allToday.forEach { p ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(p.name, fontSize = 11.sp, color = mutedCol)
                            Text(p.formatted(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 3. Google Calendar Permission & Filter
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("📅 Google Calendar HP", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (!hasCalPerm) {
                    Text("Izinkan baca kalender HP agar jadwal kuliah Google Calendar muncul otomatis tanpa login.", fontSize = 12.sp, color = mutedCol)
                    Button(onClick = { calPermLauncher.launch(Manifest.permission.READ_CALENDAR) }) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Aktifkan Izin Kalender")
                    }
                } else {
                    Text("Kalender tersambung (${calendars.size}). Matikan kalender yang ingin disembunyikan:", fontSize = 12.sp, color = mutedCol)
                    calendars.forEach { cal ->
                        val visible = cal.id !in hubState.hiddenCalendarIds
                        ModuleSwitchRow(cal.displayName, cal.accountName, visible) { show ->
                            scope.launch {
                                val next = hubState.hiddenCalendarIds.toMutableSet()
                                if (show) next.remove(cal.id) else next.add(cal.id)
                                hubPrefs.setHiddenCalendarIds(next)
                                MomentBoxWidgetProvider.requestDirectUpdate(context)
                            }
                        }
                    }
                }
            }
        }

        // 4. Screen Time Permission
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("📱 Izin Screen Time (Usage Access)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (hasUsagePerm) "Sudah aktif — total waktu layar hari ini terbaca otomatis."
                    else "Belum aktif — ketuk tombol di bawah lalu izinkan hays! di menu Akses Penggunaan.",
                    fontSize = 12.sp,
                    color = mutedCol
                )
                if (!hasUsagePerm) {
                    OutlinedButton(onClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                        }
                    }) {
                        Text("Buka Pengaturan Akses Penggunaan")
                    }
                }
            }
        }

        // 5. WA & Gmail Priority Keywords
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("💬 Filter WA & Gmail Prioritas", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Pisahkan dengan koma. Hanya pesan/email dari kontak atau kata kunci ini yang tampil di widget (tetap jalan saat Jangan Ganggu aktif).",
                    fontSize = 11.5.sp,
                    color = mutedCol
                )
                OutlinedTextField(
                    value = waKeywords,
                    onValueChange = { waKeywords = it },
                    label = { Text("Kontak / Grup WA Prioritas") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gmailKeywords,
                    onValueChange = { gmailKeywords = it },
                    label = { Text("Kata Kunci Gmail Prioritas") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                hubPrefs.setPriorityKeywords(waKeywords, gmailKeywords)
                                Toast.makeText(context, "Filter prioritas disimpan!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Simpan Filter")
                    }
                    OutlinedButton(onClick = {
                        scope.launch {
                            hubPrefs.clearPriorityMessages()
                            MomentBoxWidgetProvider.requestDirectUpdate(context)
                            Toast.makeText(context, "Daftar pesan dibersihkan", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Text("Bersihkan")
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun QuickAppearanceDialog(
    hubState: HaysHubState,
    activePalette: EditorialPalette,
    hubPrefs: HaysHubPreferences,
    onChangeTheme: suspend (EditorialPalette) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🎨 Ubah Tampilan Cepat", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("6 Warna Aksen Aplikasi", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppAccentColor.entries.forEach { acc ->
                        val selected = hubState.accent == acc
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(acc.argb))
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable { scope.launch { hubPrefs.setAccent(acc) } }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(acc.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(acc.onAccentArgb))
                        }
                    }
                }

                ModuleSwitchRow(
                    title = "Mode AMOLED Hitam Pekat",
                    subtitle = "Latar #000000 hemat baterai Xiaomi 15T Pro",
                    checked = hubState.amoledBlack
                ) { on ->
                    scope.launch { hubPrefs.setAmoledBlack(on) }
                }

                Text("Ganti Tema Cepat (Gelap / Terang)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                val quickThemes = listOf(
                    EditorialPalette.LEICA,
                    EditorialPalette.LEICA_SILVER,
                    EditorialPalette.NOTHING,
                    EditorialPalette.KYOTO_WASHI,
                    EditorialPalette.VINYL,
                    EditorialPalette.KINFOLK_CREAM,
                    EditorialPalette.BENTO,
                    EditorialPalette.BRAUN
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickThemes.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { pal ->
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            onChangeTheme(pal)
                                            MomentBoxWidgetProvider.requestDirectUpdate(context)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    border = BorderStroke(
                                        width = if (activePalette == pal) 2.dp else 1.dp,
                                        color = if (activePalette == pal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text("${pal.num} ${pal.displayName.substringBefore(" ")}", fontSize = 11.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Selesai") }
        }
    )
}

@Composable
private fun QuickExpenseDialog(
    onSave: (String, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Makan") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💸 Catat Pengeluaran Cepat", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { ch -> ch.isDigit() }.take(9) },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(40) },
                    label = { Text("Keterangan (opsional, mis. Kopi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EXPENSE_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 12.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toLongOrNull() ?: return@Button
                    if (amt <= 0L) return@Button
                    onSave(title.trim().ifBlank { category }, category, amt)
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun AddCountdownDialog(
    onSave: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var daysStr by remember { mutableStateOf("7") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("⏳ Tambah Countdown", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(40) },
                    label = { Text("Nama Acara (mis. UTS Ergonomi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = daysStr,
                    onValueChange = { daysStr = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("Berapa hari lagi dari hari ini?") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val d = daysStr.toIntOrNull() ?: return@Button
                    if (title.isBlank()) return@Button
                    onSave(title.trim(), d)
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun QuickAddHubDialog(
    onAddExpense: () -> Unit,
    onSaveCountdown: (String, Int) -> Unit,
    onOpenTasks: () -> Unit,
    onDismiss: () -> Unit
) {
    var showCd by remember { mutableStateOf(false) }
    if (showCd) {
        AddCountdownDialog(onSave = onSaveCountdown, onDismiss = onDismiss)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("+ Tambah Cepat", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAddExpense, modifier = Modifier.fillMaxWidth()) {
                    Text("💸 Catat Pengeluaran Hari Ini")
                }
                OutlinedButton(onClick = { showCd = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("⏳ Tambah Countdown (H-N)")
                }
                OutlinedButton(onClick = onOpenTasks, modifier = Modifier.fillMaxWidth()) {
                    Text("✓ Buka Tugas & Catatan")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
