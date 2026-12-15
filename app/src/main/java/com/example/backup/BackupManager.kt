package com.example.backup

import android.content.Context
import android.net.Uri
import com.example.data.model.BackupArchivePayload
import com.example.data.repository.AbotalalRepository
import com.example.media.LocalStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(
    private val context: Context,
    private val repository: AbotalalRepository,
    private val storageManager: LocalStorageManager
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    /**
     * Exports database, settings, identity, categories, content metadata, viewers, and optionally chat history
     * plus small poster assets into a local ZIP archive without deleting original files.
     */
    suspend fun exportBackupToUri(destUri: Uri, includeMessages: Boolean): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = repository.exportBackupPayload(includeMessages)
            val payloadBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)

            context.contentResolver.openOutputStream(destUri)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry("database_export.json"))
                    zip.write(payloadBytes)
                    zip.closeEntry()

                    // Include posters directory (images only, preserving original files untouched)
                    val postersDir = File(storageManager.mediaRoot, "posters")
                    if (postersDir.exists() && postersDir.isDirectory) {
                        postersDir.listFiles()?.forEach { file ->
                            if (file.isFile && file.length() <= 20L * 1024L * 1024L) {
                                zip.putNextEntry(ZipEntry("posters/${file.name}"))
                                file.inputStream().use { it.copyTo(zip, 32 * 1024) }
                                zip.closeEntry()
                            }
                        }
                    }
                }
            } ?: error("تعذر فتح ملف التصدير المحدد")

            repository.logActivity("نسخ احتياطي محلي", "تم تصدير النسخة الاحتياطية بنجاح (المحادثات: $includeMessages)")
            "تم تصدير النسخة الاحتياطية بنجاح دون التأثير على الملفات الأصلية"
        }
    }

    suspend fun restoreBackupFromUri(sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            var payload: BackupArchivePayload? = null
            val postersDir = File(storageManager.mediaRoot, "posters").apply { if (!exists()) mkdirs() }

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            when {
                                entry.name == "database_export.json" -> {
                                    val text = zip.readBytes().toString(Charsets.UTF_8)
                                    payload = json.decodeFromString<BackupArchivePayload>(text)
                                }
                                entry.name.startsWith("posters/") -> {
                                    val name = entry.name.removePrefix("posters/").replace("..", "").replace("/", "_")
                                    if (name.isNotBlank()) {
                                        File(postersDir, name).outputStream().use { out ->
                                            zip.copyTo(out, 32 * 1024)
                                        }
                                    }
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: error("تعذر قراءة ملف النسخة الاحتياطية")

            val parsed = payload ?: error("ملف النسخة الاحتياطية لا يحتوي على database_export.json صالح")
            repository.restoreBackupPayload(parsed)
            "تمت استعادة البيانات (${parsed.categories.size} قسم، ${parsed.series.size} مسلسل، ${parsed.movies.size} فيلم) بنجاح"
        }
    }
}
