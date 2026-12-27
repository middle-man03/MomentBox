package com.momentbox.app.data

import android.content.Context
import android.net.Uri
import com.momentbox.app.MomentBoxApp
import com.momentbox.app.reminder.ReminderScheduler
import com.momentbox.app.widget.MomentBoxWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(
    val momentsCount: Int,
    val notesCount: Int,
    val remindersCount: Int,
    val photosCount: Int
)

/**
 * 100% offline 1-file ZIP backup & restore for hays!
 * Bundles Moments, Notes, Reminders, Widget Configs, and all Widget + Moment photos.
 */
object OfflineBackupManager {

    private const val BACKUP_FORMAT_VERSION = 2
    private const val MANIFEST_ENTRY = "backup.json"
    private const val PHOTOS_PREFIX = "photos/"
    private const val MOMENTS_PREFIX = "moments/"

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "hays-backup-$stamp.zip"
    }

    suspend fun exportToUri(context: Context, destinationUri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val app = appCtx as MomentBoxApp
            val db = app.database
            val prefs = WidgetPreferences(appCtx)

            val moments = db.momentDao().observeAll().first()
            val notes = db.noteDao().observeAll().first()
            val reminders = db.reminderDao().observeAll().first()
            val countdowns = db.countdownDao().getAllSync()
            val expenses = db.expenseDao().observeAll().first()
            val prefsJson = prefs.exportBackupJson()

            val momentsArr = JSONArray().apply {
                for (m in moments) {
                    put(JSONObject().apply {
                        put("createdAtMillis", m.createdAtMillis)
                        put("photoFileName", m.photoFileName)
                        put("songTitle", m.songTitle)
                        put("songArtist", m.songArtist)
                        put("lyricSnippet", m.lyricSnippet)
                        put("quoteText", m.quoteText)
                        put("noteText", m.noteText)
                        put("paletteId", m.paletteId)
                    })
                }
            }

            val notesArr = JSONArray().apply {
                for (n in notes) {
                    put(JSONObject().apply {
                        put("title", n.title)
                        put("body", n.body)
                        put("isPinned", n.isPinned)
                        put("updatedAtMillis", n.updatedAtMillis)
                    })
                }
            }

            val remindersArr = JSONArray().apply {
                for (r in reminders) {
                    put(JSONObject().apply {
                        put("title", r.title)
                        put("triggerAtMillis", r.triggerAtMillis)
                        put("hour", r.hour)
                        put("minute", r.minute)
                        put("isDone", r.isDone)
                    })
                }
            }

            val countdownsArr = JSONArray().apply {
                for (c in countdowns) {
                    put(JSONObject().apply {
                        put("title", c.title)
                        put("targetDateMillis", c.targetDateMillis)
                        put("createdAtMillis", c.createdAtMillis)
                    })
                }
            }

            val expensesArr = JSONArray().apply {
                for (e in expenses) {
                    put(JSONObject().apply {
                        put("title", e.title)
                        put("category", e.category)
                        put("amount", e.amount)
                        put("createdAtMillis", e.createdAtMillis)
                    })
                }
            }

            val root = JSONObject().apply {
                put("formatVersion", BACKUP_FORMAT_VERSION)
                put("app", "hays!")
                put("exportedAtMillis", System.currentTimeMillis())
                put("moments", momentsArr)
                put("notes", notesArr)
                put("reminders", remindersArr)
                put("countdowns", countdownsArr)
                put("expenses", expensesArr)
                put("widgetPrefs", prefsJson)
            }

            var photoCount = 0
            val outStream = appCtx.contentResolver.openOutputStream(destinationUri)
                ?: return@withContext Result.failure(IllegalStateException("Tidak bisa membuka file tujuan"))

            ZipOutputStream(BufferedOutputStream(outStream)).use { zos ->
                // 1. Manifest JSON
                zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                zos.write(root.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                // 2. Root widget photos (custom_photo_*.jpg, etc.)
                val rootPhotos = appCtx.filesDir.listFiles()?.filter { f ->
                    f.isFile && f.length() > 0L && isImageFile(f.name) && !f.name.startsWith("spotify_art")
                }.orEmpty()
                for (photo in rootPhotos) {
                    writeFileToZip(zos, "$PHOTOS_PREFIX${photo.name}", photo)
                    photoCount++
                }

                // 3. Moment timeline photos (filesDir/moments/*)
                val momentsDir = File(appCtx.filesDir, "moments")
                val momentPhotos = momentsDir.listFiles()?.filter { f ->
                    f.isFile && f.length() > 0L && isImageFile(f.name)
                }.orEmpty()
                for (photo in momentPhotos) {
                    writeFileToZip(zos, "$MOMENTS_PREFIX${photo.name}", photo)
                    photoCount++
                }
            }

            Result.success(
                BackupSummary(
                    momentsCount = moments.size,
                    notesCount = notes.size,
                    remindersCount = reminders.size,
                    photosCount = photoCount
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importFromUri(context: Context, sourceUri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val app = appCtx as MomentBoxApp
            val db = app.database
            val prefs = WidgetPreferences(appCtx)

            val inStream = appCtx.contentResolver.openInputStream(sourceUri)
                ?: return@withContext Result.failure(IllegalStateException("File backup tidak bisa dibaca"))

            var manifestText: String? = null
            var restoredPhotos = 0
            val momentsDir = File(appCtx.filesDir, "moments").apply { if (!exists()) mkdirs() }

            ZipInputStream(BufferedInputStream(inStream)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory) {
                        when {
                            name == MANIFEST_ENTRY -> {
                                manifestText = zis.readBytes().toString(Charsets.UTF_8)
                            }
                            name.startsWith(PHOTOS_PREFIX) -> {
                                val safeName = File(name).name
                                if (safeName.isNotBlank() && isImageFile(safeName)) {
                                    val dst = File(appCtx.filesDir, safeName)
                                    FileOutputStream(dst).use { fos -> zis.copyTo(fos) }
                                    restoredPhotos++
                                }
                            }
                            name.startsWith(MOMENTS_PREFIX) -> {
                                val safeName = File(name).name
                                if (safeName.isNotBlank() && isImageFile(safeName)) {
                                    val dst = File(momentsDir, safeName)
                                    FileOutputStream(dst).use { fos -> zis.copyTo(fos) }
                                    restoredPhotos++
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val rawManifest = manifestText
                ?: return@withContext Result.failure(IllegalArgumentException("File ini bukan backup hays! yang valid"))
            val root = JSONObject(rawManifest)

            // Restore widget configs first
            root.optJSONObject("widgetPrefs")?.let { prefs.importBackupJson(it) }

            // Restore Moments (deduplicated by createdAtMillis + quoteText)
            val existingMoments = db.momentDao().observeAll().first()
                .map { "${it.createdAtMillis}|${it.quoteText}" }
                .toHashSet()
            var addedMoments = 0
            val momentsArr = root.optJSONArray("moments")
            if (momentsArr != null) {
                for (i in 0 until momentsArr.length()) {
                    val o = momentsArr.optJSONObject(i) ?: continue
                    val created = o.optLong("createdAtMillis", System.currentTimeMillis())
                    val quote = o.optString("quoteText", "")
                    val key = "$created|$quote"
                    if (existingMoments.add(key)) {
                        db.momentDao().insert(
                            MomentEntity(
                                id = 0L,
                                createdAtMillis = created,
                                photoFileName = o.optString("photoFileName", ""),
                                songTitle = o.optString("songTitle", ""),
                                songArtist = o.optString("songArtist", ""),
                                lyricSnippet = o.optString("lyricSnippet", ""),
                                quoteText = quote,
                                noteText = o.optString("noteText", ""),
                                paletteId = o.optString("paletteId", EditorialPalette.LEICA.id)
                            )
                        )
                        addedMoments++
                    }
                }
            }

            // Restore Notes (deduplicated by title + body)
            val existingNotes = db.noteDao().observeAll().first()
                .map { "${it.title}|${it.body}" }
                .toHashSet()
            var addedNotes = 0
            val notesArr = root.optJSONArray("notes")
            if (notesArr != null) {
                for (i in 0 until notesArr.length()) {
                    val o = notesArr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "")
                    val body = o.optString("body", "")
                    if (title.isBlank() && body.isBlank()) continue
                    if (existingNotes.add("$title|$body")) {
                        db.noteDao().insert(
                            NoteEntity(
                                id = 0L,
                                title = title,
                                body = body,
                                isPinned = o.optBoolean("isPinned", true),
                                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                            )
                        )
                        addedNotes++
                    }
                }
            }

            // Restore Reminders (deduplicated by title + triggerAtMillis)
            val now = System.currentTimeMillis()
            val existingReminders = db.reminderDao().observeAll().first()
                .map { "${it.title}|${it.triggerAtMillis}" }
                .toHashSet()
            var addedReminders = 0
            val remindersArr = root.optJSONArray("reminders")
            if (remindersArr != null) {
                for (i in 0 until remindersArr.length()) {
                    val o = remindersArr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "")
                    val trigger = o.optLong("triggerAtMillis", 0L)
                    if (title.isBlank()) continue
                    if (existingReminders.add("$title|$trigger")) {
                        val isDone = o.optBoolean("isDone", false)
                        val entity = ReminderEntity(
                            id = 0L,
                            title = title,
                            triggerAtMillis = trigger,
                            hour = o.optInt("hour", 8),
                            minute = o.optInt("minute", 0),
                            isDone = isDone
                        )
                        val newId = db.reminderDao().insert(entity)
                        if (!isDone && trigger > now) {
                            ReminderScheduler.schedule(appCtx, entity.copy(id = newId))
                        }
                        addedReminders++
                    }
                }
            }

            // Restore Countdowns (deduplicated by title + targetDateMillis)
            val existingCountdowns = db.countdownDao().getAllSync()
                .map { "${it.title}|${it.targetDateMillis}" }
                .toHashSet()
            val countdownsArr = root.optJSONArray("countdowns")
            if (countdownsArr != null) {
                for (i in 0 until countdownsArr.length()) {
                    val o = countdownsArr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "")
                    val target = o.optLong("targetDateMillis", 0L)
                    if (title.isBlank() || target <= 0L) continue
                    if (existingCountdowns.add("$title|$target")) {
                        db.countdownDao().insert(
                            CountdownEntity(
                                id = 0L,
                                title = title,
                                targetDateMillis = target,
                                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            // Restore Expenses (deduplicated by title + amount + createdAtMillis)
            val existingExpenses = db.expenseDao().observeAll().first()
                .map { "${it.title}|${it.amount}|${it.createdAtMillis}" }
                .toHashSet()
            val expensesArr = root.optJSONArray("expenses")
            if (expensesArr != null) {
                for (i in 0 until expensesArr.length()) {
                    val o = expensesArr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "")
                    val amt = o.optLong("amount", 0L)
                    val created = o.optLong("createdAtMillis", System.currentTimeMillis())
                    if (title.isBlank() || amt <= 0L) continue
                    if (existingExpenses.add("$title|$amt|$created")) {
                        db.expenseDao().insert(
                            ExpenseEntity(
                                id = 0L,
                                title = title,
                                category = o.optString("category", "Lainnya"),
                                amount = amt,
                                createdAtMillis = created
                            )
                        )
                    }
                }
            }

            MomentBoxWidgetProvider.requestDirectUpdate(appCtx)

            Result.success(
                BackupSummary(
                    momentsCount = addedMoments,
                    notesCount = addedNotes,
                    remindersCount = addedReminders,
                    photosCount = restoredPhotos
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isImageFile(name: String): Boolean {
        val lower = name.lowercase(Locale.US)
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")
    }

    private fun writeFileToZip(zos: ZipOutputStream, entryName: String, file: File) {
        zos.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { fis -> fis.copyTo(zos) }
        zos.closeEntry()
    }
}
