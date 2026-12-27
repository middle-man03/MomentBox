package com.momentbox.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.hubDataStore by preferencesDataStore(name = "hays_hub_prefs")

enum class AppAccentColor(val id: String, val label: String, val argb: Int, val onAccentArgb: Int) {
    GOLD("gold", "Emas", 0xFFE0B96F.toInt(), 0xFF14110B.toInt()),
    MATCHA("matcha", "Matcha", 0xFF4D8B61.toInt(), 0xFFFFFFFF.toInt()),
    TERRACOTTA("terra", "Terracotta", 0xFFD97757.toInt(), 0xFFFFFFFF.toInt()),
    ICE_BLUE("ice", "Biru Es", 0xFF5DA9E9.toInt(), 0xFF0B1622.toInt()),
    NOTHING_RED("red", "Merah", 0xFFEF4444.toInt(), 0xFFFFFFFF.toInt()),
    LAVENDER("lavender", "Lavender", 0xFFA78BFA.toInt(), 0xFF140E24.toInt());

    companion object {
        fun fromId(id: String?): AppAccentColor = entries.firstOrNull { it.id == id } ?: GOLD
    }
}

enum class AppPresetMode(val id: String, val label: String) {
    SANTAI("santai", "Santai"),
    KULIAH("kuliah", "Kuliah"),
    LENGKAP("lengkap", "Lengkap");

    companion object {
        fun fromId(id: String?): AppPresetMode = entries.firstOrNull { it.id == id } ?: LENGKAP
    }
}

data class ModuleToggles(
    val weather: Boolean = true,
    val prayer: Boolean = true,
    val calendar: Boolean = true,
    val countdown: Boolean = true,
    val tasks: Boolean = true,
    val focus: Boolean = true,
    val screenTime: Boolean = true,
    val messages: Boolean = true,
    val budget: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("weather", weather)
        put("prayer", prayer)
        put("calendar", calendar)
        put("countdown", countdown)
        put("tasks", tasks)
        put("focus", focus)
        put("screenTime", screenTime)
        put("messages", messages)
        put("budget", budget)
    }

    companion object {
        fun fromPreset(preset: AppPresetMode): ModuleToggles = when (preset) {
            AppPresetMode.SANTAI -> ModuleToggles(
                weather = true, prayer = false, calendar = false, countdown = false,
                tasks = false, focus = false, screenTime = false, messages = false, budget = false
            )
            AppPresetMode.KULIAH -> ModuleToggles(
                weather = true, prayer = true, calendar = true, countdown = true,
                tasks = true, focus = true, screenTime = false, messages = false, budget = false
            )
            AppPresetMode.LENGKAP -> ModuleToggles()
        }

        fun fromJson(raw: String?, fallback: ModuleToggles = ModuleToggles()): ModuleToggles {
            if (raw.isNullOrBlank()) return fallback
            return try {
                val o = JSONObject(raw)
                ModuleToggles(
                    weather = o.optBoolean("weather", fallback.weather),
                    prayer = o.optBoolean("prayer", fallback.prayer),
                    calendar = o.optBoolean("calendar", fallback.calendar),
                    countdown = o.optBoolean("countdown", fallback.countdown),
                    tasks = o.optBoolean("tasks", fallback.tasks),
                    focus = o.optBoolean("focus", fallback.focus),
                    screenTime = o.optBoolean("screenTime", fallback.screenTime),
                    messages = o.optBoolean("messages", fallback.messages),
                    budget = o.optBoolean("budget", fallback.budget)
                )
            } catch (_: Exception) {
                fallback
            }
        }
    }
}

data class CachedWeather(
    val tempC: Int = 29,
    val weatherCode: Int = 2,
    val icon: String = "☁",
    val label: String = "Berawan",
    val tip: String = "Cuaca nyaman buat beraktivitas.",
    val updatedAtMillis: Long = 0L
)

data class PomodoroState(
    val isRunning: Boolean = false,
    val isBreak: Boolean = false,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val remainingSec: Int = 25 * 60,
    val endAtMillis: Long = 0L,
    val silentInClass: Boolean = false
) {
    fun currentRemainingSec(nowMillis: Long = System.currentTimeMillis()): Int {
        if (!isRunning || endAtMillis <= 0L) return remainingSec.coerceAtLeast(0)
        return ((endAtMillis - nowMillis) / 1000L).toInt().coerceAtLeast(0)
    }

    fun formattedClock(nowMillis: Long = System.currentTimeMillis()): String {
        val sec = currentRemainingSec(nowMillis)
        val m = sec / 60
        val s = sec % 60
        return String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}

data class PriorityMessage(
    val key: String,
    val source: String, // "WA" or "Gmail"
    val sender: String,
    val snippet: String,
    val timestampMillis: Long
)

data class HaysHubState(
    val accent: AppAccentColor = AppAccentColor.GOLD,
    val preset: AppPresetMode = AppPresetMode.LENGKAP,
    val discreetMode: Boolean = false,
    val amoledBlack: Boolean = false,
    val cityName: String = "Jakarta",
    val cityLat: Double = -6.2088,
    val cityLon: Double = 106.8456,
    val dailyBudgetRp: Long = 75_000L,
    val screenTimeLimitMin: Int = 300,
    val priorityWaKeywords: String = "Dosen, Ketua, PPI, Ibu, Ayah",
    val priorityGmailKeywords: String = "Bimbingan, UTS, UAS, Skripsi, Kampus",
    val hiddenCalendarIds: Set<Long> = emptySet(),
    val prayerNotifyEnabled: Boolean = true,
    val globalModules: ModuleToggles = ModuleToggles(),
    val weather: CachedWeather = CachedWeather(),
    val pomodoro: PomodoroState = PomodoroState(),
    val priorityMessages: List<PriorityMessage> = emptyList()
)

data class CityOption(val name: String, val lat: Double, val lon: Double)

val INDONESIAN_CITIES = listOf(
    CityOption("Jakarta", -6.2088, 106.8456),
    CityOption("Depok", -6.4025, 106.7942),
    CityOption("Tangerang", -6.1783, 106.6319),
    CityOption("Bekasi", -6.2383, 106.9756),
    CityOption("Bogor", -6.5971, 106.8060),
    CityOption("Bandung", -6.9175, 107.6191),
    CityOption("Semarang", -6.9667, 110.4167),
    CityOption("Yogyakarta", -7.7956, 110.3695),
    CityOption("Surabaya", -7.2575, 112.7521),
    CityOption("Malang", -7.9666, 112.6326),
    CityOption("Medan", 3.5952, 98.6722),
    CityOption("Makassar", -5.1477, 119.4327),
    CityOption("Denpasar", -8.6705, 115.2126)
)

class HaysHubPreferences(private val context: Context) {

    private object Keys {
        val ACCENT = stringPreferencesKey("accent_id")
        val PRESET = stringPreferencesKey("preset_id")
        val DISCREET = booleanPreferencesKey("discreet_mode")
        val AMOLED = booleanPreferencesKey("amoled_black")
        val CITY_NAME = stringPreferencesKey("city_name")
        val CITY_LAT = doublePreferencesKey("city_lat")
        val CITY_LON = doublePreferencesKey("city_lon")
        val DAILY_BUDGET = longPreferencesKey("daily_budget_rp")
        val SCREEN_LIMIT = intPreferencesKey("screen_time_limit_min")
        val WA_KW = stringPreferencesKey("priority_wa_kw")
        val GMAIL_KW = stringPreferencesKey("priority_gmail_kw")
        val HIDDEN_CALS = stringPreferencesKey("hidden_cal_ids")
        val PRAYER_NOTIFY = booleanPreferencesKey("prayer_notify_enabled")
        val GLOBAL_MODULES = stringPreferencesKey("global_modules_json")

        val WEATHER_TEMP = intPreferencesKey("weather_temp_c")
        val WEATHER_CODE = intPreferencesKey("weather_code")
        val WEATHER_ICON = stringPreferencesKey("weather_icon")
        val WEATHER_LABEL = stringPreferencesKey("weather_label")
        val WEATHER_TIP = stringPreferencesKey("weather_tip")
        val WEATHER_UPDATED = longPreferencesKey("weather_updated_ms")

        val POMO_RUNNING = booleanPreferencesKey("pomo_running")
        val POMO_BREAK = booleanPreferencesKey("pomo_break")
        val POMO_FOCUS_MIN = intPreferencesKey("pomo_focus_min")
        val POMO_BREAK_MIN = intPreferencesKey("pomo_break_min")
        val POMO_REMAINING = intPreferencesKey("pomo_remaining_sec")
        val POMO_END_AT = longPreferencesKey("pomo_end_at_ms")
        val POMO_SILENT = booleanPreferencesKey("pomo_silent")

        val MESSAGES_JSON = stringPreferencesKey("priority_messages_json")
    }

    private fun widgetModulesKey(widgetId: Int) = stringPreferencesKey("widget_modules_$widgetId")

    val hubFlow: Flow<HaysHubState> = context.hubDataStore.data.map { p -> readState(p) }

    fun modulesFlowForWidget(widgetId: Int?): Flow<ModuleToggles> = context.hubDataStore.data.map { p ->
        val fallback = ModuleToggles.fromJson(p[Keys.GLOBAL_MODULES])
        if (widgetId == null || widgetId <= 0) fallback
        else ModuleToggles.fromJson(p[widgetModulesKey(widgetId)], fallback)
    }

    suspend fun getState(): HaysHubState = hubFlow.first()

    suspend fun getModulesForWidget(widgetId: Int?): ModuleToggles = modulesFlowForWidget(widgetId).first()

    private fun readState(p: Preferences): HaysHubState {
        val hiddenIds = p[Keys.HIDDEN_CALS]
            ?.split(",")
            ?.mapNotNull { it.trim().toLongOrNull() }
            ?.toSet()
            .orEmpty()
        return HaysHubState(
            accent = AppAccentColor.fromId(p[Keys.ACCENT]),
            preset = AppPresetMode.fromId(p[Keys.PRESET]),
            discreetMode = p[Keys.DISCREET] ?: false,
            amoledBlack = p[Keys.AMOLED] ?: false,
            cityName = p[Keys.CITY_NAME] ?: "Jakarta",
            cityLat = p[Keys.CITY_LAT] ?: -6.2088,
            cityLon = p[Keys.CITY_LON] ?: 106.8456,
            dailyBudgetRp = p[Keys.DAILY_BUDGET] ?: 75_000L,
            screenTimeLimitMin = p[Keys.SCREEN_LIMIT] ?: 300,
            priorityWaKeywords = p[Keys.WA_KW] ?: "Dosen, Ketua, PPI, Ibu, Ayah",
            priorityGmailKeywords = p[Keys.GMAIL_KW] ?: "Bimbingan, UTS, UAS, Skripsi, Kampus",
            hiddenCalendarIds = hiddenIds,
            prayerNotifyEnabled = p[Keys.PRAYER_NOTIFY] ?: true,
            globalModules = ModuleToggles.fromJson(p[Keys.GLOBAL_MODULES]),
            weather = CachedWeather(
                tempC = p[Keys.WEATHER_TEMP] ?: 29,
                weatherCode = p[Keys.WEATHER_CODE] ?: 2,
                icon = p[Keys.WEATHER_ICON] ?: "☁",
                label = p[Keys.WEATHER_LABEL] ?: "Berawan",
                tip = p[Keys.WEATHER_TIP] ?: "Cuaca nyaman buat beraktivitas.",
                updatedAtMillis = p[Keys.WEATHER_UPDATED] ?: 0L
            ),
            pomodoro = PomodoroState(
                isRunning = p[Keys.POMO_RUNNING] ?: false,
                isBreak = p[Keys.POMO_BREAK] ?: false,
                focusMinutes = p[Keys.POMO_FOCUS_MIN] ?: 25,
                breakMinutes = p[Keys.POMO_BREAK_MIN] ?: 5,
                remainingSec = p[Keys.POMO_REMAINING] ?: (25 * 60),
                endAtMillis = p[Keys.POMO_END_AT] ?: 0L,
                silentInClass = p[Keys.POMO_SILENT] ?: false
            ),
            priorityMessages = decodeMessages(p[Keys.MESSAGES_JSON])
        )
    }

    suspend fun setAccent(accent: AppAccentColor) {
        context.hubDataStore.edit { it[Keys.ACCENT] = accent.id }
    }

    suspend fun setDiscreetMode(enabled: Boolean) {
        context.hubDataStore.edit { it[Keys.DISCREET] = enabled }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        context.hubDataStore.edit { it[Keys.AMOLED] = enabled }
    }

    suspend fun setCity(city: CityOption) {
        context.hubDataStore.edit {
            it[Keys.CITY_NAME] = city.name
            it[Keys.CITY_LAT] = city.lat
            it[Keys.CITY_LON] = city.lon
        }
    }

    suspend fun setDailyBudget(amountRp: Long) {
        context.hubDataStore.edit { it[Keys.DAILY_BUDGET] = amountRp.coerceAtLeast(1_000L) }
    }

    suspend fun setScreenTimeLimit(minutes: Int) {
        context.hubDataStore.edit { it[Keys.SCREEN_LIMIT] = minutes.coerceIn(30, 960) }
    }

    suspend fun setPriorityKeywords(wa: String, gmail: String) {
        context.hubDataStore.edit {
            it[Keys.WA_KW] = wa.trim()
            it[Keys.GMAIL_KW] = gmail.trim()
        }
    }

    suspend fun setHiddenCalendarIds(ids: Set<Long>) {
        context.hubDataStore.edit { it[Keys.HIDDEN_CALS] = ids.joinToString(",") }
    }

    suspend fun setPrayerNotify(enabled: Boolean) {
        context.hubDataStore.edit { it[Keys.PRAYER_NOTIFY] = enabled }
    }

    suspend fun applyPreset(widgetId: Int?, preset: AppPresetMode) {
        val toggles = ModuleToggles.fromPreset(preset)
        context.hubDataStore.edit {
            it[Keys.PRESET] = preset.id
            if (widgetId != null && widgetId > 0) {
                it[widgetModulesKey(widgetId)] = toggles.toJson().toString()
            } else {
                it[Keys.GLOBAL_MODULES] = toggles.toJson().toString()
            }
        }
    }

    suspend fun saveModules(widgetId: Int?, toggles: ModuleToggles) {
        context.hubDataStore.edit {
            if (widgetId != null && widgetId > 0) {
                it[widgetModulesKey(widgetId)] = toggles.toJson().toString()
            } else {
                it[Keys.GLOBAL_MODULES] = toggles.toJson().toString()
            }
        }
    }

    suspend fun saveWeather(weather: CachedWeather) {
        context.hubDataStore.edit {
            it[Keys.WEATHER_TEMP] = weather.tempC
            it[Keys.WEATHER_CODE] = weather.weatherCode
            it[Keys.WEATHER_ICON] = weather.icon
            it[Keys.WEATHER_LABEL] = weather.label
            it[Keys.WEATHER_TIP] = weather.tip
            it[Keys.WEATHER_UPDATED] = weather.updatedAtMillis
        }
    }

    suspend fun savePomodoro(pomo: PomodoroState) {
        context.hubDataStore.edit {
            it[Keys.POMO_RUNNING] = pomo.isRunning
            it[Keys.POMO_BREAK] = pomo.isBreak
            it[Keys.POMO_FOCUS_MIN] = pomo.focusMinutes
            it[Keys.POMO_BREAK_MIN] = pomo.breakMinutes
            it[Keys.POMO_REMAINING] = pomo.remainingSec
            it[Keys.POMO_END_AT] = pomo.endAtMillis
            it[Keys.POMO_SILENT] = pomo.silentInClass
        }
    }

    suspend fun upsertPriorityMessage(msg: PriorityMessage) {
        context.hubDataStore.edit { prefs ->
            val current = decodeMessages(prefs[Keys.MESSAGES_JSON])
                .filterNot { it.key == msg.key }
                .toMutableList()
            current.add(0, msg)
            prefs[Keys.MESSAGES_JSON] = encodeMessages(current.take(4))
        }
    }

    suspend fun removePriorityMessage(key: String) {
        context.hubDataStore.edit { prefs ->
            val current = decodeMessages(prefs[Keys.MESSAGES_JSON])
                .filterNot { it.key == key }
            prefs[Keys.MESSAGES_JSON] = encodeMessages(current)
        }
    }

    suspend fun clearPriorityMessages() {
        context.hubDataStore.edit { it[Keys.MESSAGES_JSON] = "[]" }
    }

    private fun encodeMessages(list: List<PriorityMessage>): String {
        val arr = JSONArray()
        for (m in list) {
            arr.put(JSONObject().apply {
                put("key", m.key)
                put("source", m.source)
                put("sender", m.sender)
                put("snippet", m.snippet)
                put("ts", m.timestampMillis)
            })
        }
        return arr.toString()
    }

    private fun decodeMessages(raw: String?): List<PriorityMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        PriorityMessage(
                            key = o.optString("key", ""),
                            source = o.optString("source", "WA"),
                            sender = o.optString("sender", ""),
                            snippet = o.optString("snippet", ""),
                            timestampMillis = o.optLong("ts", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
