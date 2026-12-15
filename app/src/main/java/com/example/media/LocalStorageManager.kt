package com.example.media

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.example.data.db.MediaFileEntity
import com.example.security.SecurityManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import kotlin.coroutines.coroutineContext

data class StorageStats(
    val rootPath: String,
    val totalDeviceBytes: Long,
    val freeDeviceBytes: Long,
    val usedByLoungeBytes: Long,
    val fileCount: Int
)

data class StoredFileItem(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val mediaType: String,
    val isOrphaned: Boolean = false
)

data class UploadProgressState(
    val fileName: String,
    val bytesCopied: Long,
    val totalBytes: Long,
    val isCompleted: Boolean = false,
    val isCancelled: Boolean = false,
    val error: String? = null
) {
    val percent: Int
        get() = if (totalBytes > 0) ((bytesCopied * 100) / totalBytes).toInt().coerceIn(0, 100) else 0
}

class LocalStorageManager(
    private val context: Context,
    private val securityManager: SecurityManager
) {
    val mediaRoot: File by lazy {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        File(base, "abotalal_lounge_media").apply {
            if (!exists()) mkdirs()
        }
    }

    init {
        listOf("videos", "posters", "audio", "books", "apks", "subtitles", "uploads_tmp", "backups").forEach { sub ->
            File(mediaRoot, sub).apply { if (!exists()) mkdirs() }
        }
    }

    fun getStorageStats(): StorageStats {
        val stat = StatFs(mediaRoot.absolutePath)
        val total = stat.totalBytes
        val free = stat.availableBytes
        var used = 0L
        var count = 0
        mediaRoot.walkTopDown().forEach { f ->
            if (f.isFile) {
                used += f.length()
                count++
            }
        }
        return StorageStats(
            rootPath = mediaRoot.absolutePath,
            totalDeviceBytes = total,
            freeDeviceBytes = free,
            usedByLoungeBytes = used,
            fileCount = count
        )
    }

    fun listFolder(relativeFolder: String, referencedPaths: Set<String> = emptySet()): List<StoredFileItem> {
        val target = if (relativeFolder.isBlank()) mediaRoot else securityManager.resolveSafeChild(mediaRoot, relativeFolder) ?: mediaRoot
        if (!target.exists() || !target.isDirectory) return emptyList()
        return (target.listFiles() ?: emptyArray())
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            .map { f ->
                val rel = f.relativeTo(mediaRoot).path.replace('\\', '/')
                val type = if (f.isDirectory) "FOLDER" else detectMediaType(f.name)
                StoredFileItem(
                    name = f.name,
                    relativePath = rel,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) folderSize(f) else f.length(),
                    lastModified = f.lastModified(),
                    mediaType = type,
                    isOrphaned = f.isFile && !rel.startsWith("uploads_tmp/") && !rel.startsWith("backups/") && rel !in referencedPaths
                )
            }
    }

    fun findOrphanedFiles(referencedPaths: Set<String>): List<StoredFileItem> {
        return mediaRoot.walkTopDown()
            .filter { it.isFile }
            .map { f ->
                val rel = f.relativeTo(mediaRoot).path.replace('\\', '/')
                StoredFileItem(
                    name = f.name,
                    relativePath = rel,
                    isDirectory = false,
                    sizeBytes = f.length(),
                    lastModified = f.lastModified(),
                    mediaType = detectMediaType(f.name),
                    isOrphaned = !rel.startsWith("uploads_tmp/") && !rel.startsWith("backups/") && rel !in referencedPaths
                )
            }
            .filter { it.isOrphaned }
            .toList()
    }

    fun createFolder(parentRelative: String, folderName: String): Boolean {
        val safeName = securityManager.sanitizeFileName(folderName)
        val parent = if (parentRelative.isBlank()) mediaRoot else securityManager.resolveSafeChild(mediaRoot, parentRelative) ?: return false
        val newDir = File(parent, safeName)
        return newDir.exists() || newDir.mkdirs()
    }

    fun renameFile(relativePath: String, newName: String): String? {
        val file = securityManager.resolveSafeChild(mediaRoot, relativePath) ?: return null
        if (!file.exists()) return null
        val safeNew = securityManager.sanitizeFileName(newName)
        val dest = File(file.parentFile, safeNew)
        return if (file.renameTo(dest)) {
            dest.relativeTo(mediaRoot).path.replace('\\', '/')
        } else null
    }

    fun moveFile(relativePath: String, targetFolderRelative: String): String? {
        val src = securityManager.resolveSafeChild(mediaRoot, relativePath) ?: return null
        val dstFolder = if (targetFolderRelative.isBlank()) mediaRoot else securityManager.resolveSafeChild(mediaRoot, targetFolderRelative) ?: return null
        if (!src.exists() || !dstFolder.isDirectory) return null
        val dst = File(dstFolder, src.name)
        if (src.renameTo(dst)) {
            return dst.relativeTo(mediaRoot).path.replace('\\', '/')
        }
        return runCatching {
            src.inputStream().use { input ->
                dst.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
            }
            src.delete()
            dst.relativeTo(mediaRoot).path.replace('\\', '/')
        }.getOrNull()
    }

    fun deleteFile(relativePath: String): Boolean {
        val target = securityManager.resolveSafeChild(mediaRoot, relativePath) ?: return false
        if (!target.exists() || target == mediaRoot) return false
        return if (target.isDirectory) target.deleteRecursively() else target.delete()
    }

    fun resolveFile(relativePath: String): File? {
        if (relativePath.isBlank()) return null
        val f = securityManager.resolveSafeChild(mediaRoot, relativePath) ?: return null
        return if (f.exists() && f.isFile) f else null
    }

    /**
     * Streams a file from Android SAF URI into app-managed lounge storage in 64KB chunks.
     * Supports cancellation and progress callbacks without loading the file into RAM.
     */
    suspend fun importFromSafUri(
        uri: Uri,
        targetFolder: String,
        maxSizeMb: Int = 4096,
        onProgress: (UploadProgressState) -> Unit = {}
    ): MediaFileEntity = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val (originalName, reportedSize) = queryUriMetadata(uri)
        val safeName = securityManager.sanitizeFileName(originalName)
        if (!securityManager.isSafeUploadFileName(safeName) && !safeName.endsWith(".apk", ignoreCase = true)) {
            throw IllegalArgumentException("نوع الملف غير مسموح به لأسباب أمنية: $safeName")
        }
        val maxBytes = maxSizeMb.toLong() * 1024L * 1024L
        if (reportedSize > 0 && reportedSize > maxBytes) {
            throw IllegalArgumentException("حجم الملف يتجاوز الحد الأقصى المسموح ($maxSizeMb ميجابايت)")
        }

        val folder = securityManager.resolveSafeChild(mediaRoot, targetFolder) ?: File(mediaRoot, "videos")
        if (!folder.exists()) folder.mkdirs()

        var destFile = File(folder, safeName)
        if (destFile.exists()) {
            val base = safeName.substringBeforeLast('.')
            val ext = safeName.substringAfterLast('.', "")
            val stamped = if (ext.isNotEmpty()) "${base}_${System.currentTimeMillis()}.$ext" else "${base}_${System.currentTimeMillis()}"
            destFile = File(folder, stamped)
        }
        val partFile = File(folder, "${destFile.name}.part")

        var copied = 0L
        try {
            resolver.openInputStream(uri)?.use { rawIn ->
                BufferedInputStream(rawIn, 64 * 1024).use { input ->
                    BufferedOutputStream(FileOutputStream(partFile), 64 * 1024).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var lastEmit = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copied += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L) {
                                lastEmit = now
                                onProgress(UploadProgressState(destFile.name, copied, reportedSize))
                            }
                        }
                        output.flush()
                    }
                }
            } ?: throw IllegalStateException("تعذر فتح الملف المحدد عبر SAF")

            if (!partFile.renameTo(destFile)) {
                partFile.copyTo(destFile, overwrite = true)
                partFile.delete()
            }

            onProgress(UploadProgressState(destFile.name, copied, copied, isCompleted = true))

            val relPath = destFile.relativeTo(mediaRoot).path.replace('\\', '/')
            val mime = resolver.getType(uri) ?: detectMimeType(destFile.name)
            MediaFileEntity(
                fileName = destFile.name,
                relativePath = relPath,
                folderPath = targetFolder,
                mimeType = mime,
                mediaType = detectMediaType(destFile.name),
                sizeBytes = destFile.length(),
                sourceUri = uri.toString()
            )
        } catch (ce: CancellationException) {
            partFile.delete()
            onProgress(UploadProgressState(destFile.name, copied, reportedSize, isCancelled = true))
            throw ce
        } catch (t: Throwable) {
            partFile.delete()
            onProgress(UploadProgressState(destFile.name, copied, reportedSize, error = t.message))
            throw t
        }
    }

    suspend fun importRawBytes(
        bytes: ByteArray,
        fileName: String,
        targetFolder: String = "posters"
    ): MediaFileEntity = withContext(Dispatchers.IO) {
        val safeName = securityManager.sanitizeFileName(fileName)
        val folder = securityManager.resolveSafeChild(mediaRoot, targetFolder) ?: File(mediaRoot, "posters")
        if (!folder.exists()) folder.mkdirs()
        var destFile = File(folder, safeName)
        if (destFile.exists()) {
            val base = safeName.substringBeforeLast('.')
            val ext = safeName.substringAfterLast('.', "")
            val stamped = if (ext.isNotEmpty()) "${base}_${System.currentTimeMillis()}.$ext" else "${base}_${System.currentTimeMillis()}"
            destFile = File(folder, stamped)
        }
        destFile.writeBytes(bytes)
        val relPath = destFile.relativeTo(mediaRoot).path.replace('\\', '/')
        MediaFileEntity(
            fileName = destFile.name,
            relativePath = relPath,
            folderPath = targetFolder,
            mimeType = detectMimeType(destFile.name),
            mediaType = detectMediaType(destFile.name),
            sizeBytes = destFile.length()
        )
    }

    suspend fun importFromLocalFile(
        sourceFile: File,
        targetFolder: String,
        copyFile: Boolean = true,
        onProgress: (UploadProgressState) -> Unit = {}
    ): MediaFileEntity = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            throw IllegalArgumentException("الملف المحلي غير موجود: ${sourceFile.name}")
        }
        val rootCanon = runCatching { mediaRoot.canonicalPath }.getOrDefault("")
        val srcCanon = runCatching { sourceFile.canonicalPath }.getOrDefault("")
        if (!copyFile || (rootCanon.isNotBlank() && srcCanon.startsWith(rootCanon))) {
            val relPath = if (rootCanon.isNotBlank() && srcCanon.startsWith(rootCanon)) {
                sourceFile.relativeTo(mediaRoot).path.replace('\\', '/')
            } else {
                sourceFile.name
            }
            return@withContext MediaFileEntity(
                fileName = sourceFile.name,
                relativePath = relPath,
                folderPath = relPath.substringBeforeLast('/', targetFolder),
                mimeType = detectMimeType(sourceFile.name),
                mediaType = detectMediaType(sourceFile.name),
                sizeBytes = sourceFile.length()
            )
        }
        val safeName = securityManager.sanitizeFileName(sourceFile.name)
        val folder = securityManager.resolveSafeChild(mediaRoot, targetFolder) ?: File(mediaRoot, "videos")
        if (!folder.exists()) folder.mkdirs()
        var destFile = File(folder, safeName)
        if (destFile.exists()) {
            val base = safeName.substringBeforeLast('.')
            val ext = safeName.substringAfterLast('.', "")
            val stamped = if (ext.isNotEmpty()) "${base}_${System.currentTimeMillis()}.$ext" else "${base}_${System.currentTimeMillis()}"
            destFile = File(folder, stamped)
        }
        val total = sourceFile.length()
        var copied = 0L
        BufferedInputStream(FileInputStream(sourceFile), 64 * 1024).use { input ->
            BufferedOutputStream(FileOutputStream(destFile), 64 * 1024).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    copied += read
                    onProgress(UploadProgressState(destFile.name, copied, total))
                }
                output.flush()
            }
        }
        onProgress(UploadProgressState(destFile.name, copied, total, isCompleted = true))
        val relPath = destFile.relativeTo(mediaRoot).path.replace('\\', '/')
        MediaFileEntity(
            fileName = destFile.name,
            relativePath = relPath,
            folderPath = targetFolder,
            mimeType = detectMimeType(destFile.name),
            mediaType = detectMediaType(destFile.name),
            sizeBytes = destFile.length()
        )
    }

    /**
     * Appends a chunk for resumable HTTP chunked upload without loading full file into RAM.
     */
    fun writeChunk(
        uploadId: String,
        chunkIndex: Int,
        offsetBytes: Long,
        bytes: ByteArray
    ): File {
        val safeId = securityManager.sanitizeFileName(uploadId)
        val tmpDir = File(mediaRoot, "uploads_tmp").apply { if (!exists()) mkdirs() }
        val partFile = File(tmpDir, "$safeId.part")
        RandomAccessFile(partFile, "rw").use { raf ->
            raf.seek(offsetBytes)
            raf.write(bytes)
        }
        return partFile
    }

    fun finalizeChunkedUpload(
        uploadId: String,
        fileName: String,
        targetFolder: String
    ): MediaFileEntity {
        val safeId = securityManager.sanitizeFileName(uploadId)
        val safeName = securityManager.sanitizeFileName(fileName)
        if (!securityManager.isSafeUploadFileName(safeName) && !safeName.endsWith(".apk", ignoreCase = true)) {
            throw IllegalArgumentException("نوع الملف محظور: $safeName")
        }
        val tmpFile = File(File(mediaRoot, "uploads_tmp"), "$safeId.part")
        if (!tmpFile.exists()) throw IllegalStateException("ملف الرفع المؤقت غير موجود")
        val destDir = securityManager.resolveSafeChild(mediaRoot, targetFolder)?.apply { if (!exists()) mkdirs() }
            ?: File(mediaRoot, "videos")
        val destFile = File(destDir, safeName)
        if (!tmpFile.renameTo(destFile)) {
            tmpFile.copyTo(destFile, overwrite = true)
            tmpFile.delete()
        }
        val relPath = destFile.relativeTo(mediaRoot).path.replace('\\', '/')
        return MediaFileEntity(
            fileName = destFile.name,
            relativePath = relPath,
            folderPath = targetFolder,
            mimeType = detectMimeType(destFile.name),
            mediaType = detectMediaType(destFile.name),
            sizeBytes = destFile.length()
        )
    }

    private fun queryUriMetadata(uri: Uri): Pair<String, Long> {
        var name = "media_${System.currentTimeMillis()}"
        var size = -1L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    private fun folderSize(dir: File): Long {
        var total = 0L
        dir.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return total
    }

    companion object {
        fun detectMediaType(fileName: String): String {
            return when (fileName.substringAfterLast('.', "").lowercase()) {
                "mp4", "mkv", "webm", "m3u8", "ts", "mov", "avi" -> "VIDEO"
                "jpg", "jpeg", "png", "webp", "gif", "svg" -> "IMAGE"
                "mp3", "aac", "m4a", "wav", "ogg", "flac" -> "AUDIO"
                "pdf", "epub" -> "PDF"
                "apk" -> "APK"
                "vtt", "srt" -> "SUBTITLE"
                else -> "OTHER"
            }
        }

        fun detectMimeType(fileName: String): String {
            return when (fileName.substringAfterLast('.', "").lowercase()) {
                "mp4" -> "video/mp4"
                "mkv" -> "video/x-matroska"
                "webm" -> "video/webm"
                "m3u8" -> "application/vnd.apple.mpegurl"
                "ts" -> "video/mp2t"
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "aac" -> "audio/aac"
                "wav" -> "audio/wav"
                "ogg" -> "audio/ogg"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "svg" -> "image/svg+xml"
                "ttf" -> "font/ttf"
                "m3u", "m3u8" -> "application/vnd.apple.mpegurl"
                "pdf" -> "application/pdf"
                "apk" -> "application/vnd.android.package-archive"
                "vtt" -> "text/vtt"
                "srt" -> "application/x-subrip"
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileName.substringAfterLast('.', "")) ?: "application/octet-stream"
            }
        }
    }
}
