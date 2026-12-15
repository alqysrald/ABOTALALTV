package com.example.media

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ScannedMediaCandidate(
    val id: String,
    val fileName: String,
    val detectedTitle: String,
    val mediaType: String, // VIDEO, AUDIO, PDF, APK, SUBTITLE, M3U_CHANNEL
    val detectedEpisodeNumber: Int = 1,
    val detectedQuality: String = "1080p",
    val sizeBytes: Long = 0L,
    val safUriString: String = "",
    val localFilePath: String = "",
    val streamUrl: String = "",
    val apkMetadata: ApkExtractedMetadata? = null,
    val selected: Boolean = true
)

object FolderScanner {

    suspend fun scanTreeUri(
        context: Context,
        treeUri: Uri,
        expectedSectionType: String
    ): List<ScannedMediaCandidate> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val results = mutableListOf<ScannedMediaCandidate>()
        collectDocumentFiles(context, root, expectedSectionType, results, depth = 0)
        results.sortedWith(compareBy<ScannedMediaCandidate> { it.detectedEpisodeNumber }.thenBy { it.fileName })
    }

    suspend fun scanInternalFolder(
        context: Context,
        storageManager: LocalStorageManager,
        relativeFolder: String,
        expectedSectionType: String
    ): List<ScannedMediaCandidate> = withContext(Dispatchers.IO) {
        val dir = if (relativeFolder.isBlank()) storageManager.mediaRoot else File(storageManager.mediaRoot, relativeFolder)
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        val results = mutableListOf<ScannedMediaCandidate>()
        dir.walkTopDown()
            .filter { it.isFile }
            .forEachIndexed { idx, file ->
                val ext = file.extension.lowercase()
                if (ext == "m3u" || ext == "m3u8") {
                    if (expectedSectionType == "LIVE") {
                        parseM3uText(file.readText(), results)
                    } else if (ext == "m3u8") {
                        results.add(buildCandidateFromName(file.name, "VIDEO", file.length(), localPath = file.absolutePath, fallbackNum = idx + 1))
                    }
                } else {
                    val mType = LocalStorageManager.detectMediaType(file.name)
                    if (matchesSection(mType, expectedSectionType)) {
                        val apkMeta = if (mType == "APK") ApkMetadataExtractor.extractFromFile(context, storageManager, file) else null
                        results.add(
                            buildCandidateFromName(
                                fileName = file.name,
                                mediaType = mType,
                                sizeBytes = file.length(),
                                localPath = file.absolutePath,
                                apkMeta = apkMeta,
                                fallbackNum = idx + 1
                            )
                        )
                    }
                }
            }
        results.sortedWith(compareBy<ScannedMediaCandidate> { it.detectedEpisodeNumber }.thenBy { it.fileName })
    }

    private fun collectDocumentFiles(
        context: Context,
        dir: DocumentFile,
        expectedSectionType: String,
        out: MutableList<ScannedMediaCandidate>,
        depth: Int
    ) {
        if (depth > 3) return
        dir.listFiles().forEach { child ->
            if (child.isDirectory) {
                collectDocumentFiles(context, child, expectedSectionType, out, depth + 1)
            } else if (child.isFile) {
                val name = child.name ?: return@forEach
                val ext = name.substringAfterLast('.', "").lowercase()
                if ((ext == "m3u" || ext == "m3u8") && expectedSectionType == "LIVE") {
                    runCatching {
                        context.contentResolver.openInputStream(child.uri)?.bufferedReader()?.use { reader ->
                            parseM3uText(reader.readText(), out)
                        }
                    }
                    return@forEach
                }
                val mType = LocalStorageManager.detectMediaType(name)
                if (matchesSection(mType, expectedSectionType)) {
                    out.add(
                        buildCandidateFromName(
                            fileName = name,
                            mediaType = mType,
                            sizeBytes = child.length(),
                            safUriString = child.uri.toString(),
                            fallbackNum = out.size + 1
                        )
                    )
                }
            }
        }
    }

    private fun matchesSection(mediaType: String, sectionType: String): Boolean = when (sectionType.uppercase()) {
        "EPISODES", "SERIES", "MOVIES", "PROGRAMS" -> mediaType == "VIDEO"
        "AUDIO" -> mediaType == "AUDIO"
        "BOOKS" -> mediaType == "PDF"
        "APPS" -> mediaType == "APK"
        "LIVE" -> mediaType == "VIDEO"
        else -> mediaType in setOf("VIDEO", "AUDIO", "PDF", "APK")
    }

    private fun buildCandidateFromName(
        fileName: String,
        mediaType: String,
        sizeBytes: Long,
        safUriString: String = "",
        localPath: String = "",
        apkMeta: ApkExtractedMetadata? = null,
        fallbackNum: Int = 1
    ): ScannedMediaCandidate {
        val epNum = parseEpisodeNumber(fileName) ?: fallbackNum
        val quality = parseQuality(fileName)
        val cleanTitle = apkMeta?.appName?.takeIf { it.isNotBlank() } ?: cleanDisplayTitle(fileName)
        return ScannedMediaCandidate(
            id = "${fileName}_${sizeBytes}_${safUriString.hashCode()}_${localPath.hashCode()}",
            fileName = fileName,
            detectedTitle = cleanTitle,
            mediaType = mediaType,
            detectedEpisodeNumber = epNum,
            detectedQuality = quality,
            sizeBytes = sizeBytes,
            safUriString = safUriString,
            localFilePath = localPath,
            apkMetadata = apkMeta,
            selected = true
        )
    }

    private fun parseM3uText(content: String, out: MutableList<ScannedMediaCandidate>) {
        var currentTitle = ""
        content.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.forEach { line ->
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                currentTitle = line.substringAfter(',', "").trim()
            } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://") || line.startsWith("rtsp://"))) {
                val label = currentTitle.ifBlank { line.substringAfterLast('/').substringBefore('?').ifBlank { "قناة بث مباشر" } }
                out.add(
                    ScannedMediaCandidate(
                        id = "m3u_${line.hashCode()}_${out.size}",
                        fileName = label,
                        detectedTitle = label,
                        mediaType = "M3U_CHANNEL",
                        detectedEpisodeNumber = out.size + 1,
                        detectedQuality = parseQuality(label),
                        streamUrl = line,
                        selected = true
                    )
                )
                currentTitle = ""
            }
        }
    }

    fun parseEpisodeNumber(fileName: String): Int? {
        val base = fileName.substringBeforeLast('.')
        val patterns = listOf(
            Regex("(?i)(?:ep|episode|e)\\s*[-_.]?\\s*(\\d{1,4})"),
            Regex("(?:الحلقة|حلقة|ح)\\s*[-_.:]?\\s*(\\d{1,4})"),
            Regex("(?:^|[^0-9])(\\d{1,3})(?:[^0-9]|$)")
        )
        for (regex in patterns) {
            val match = regex.find(base)
            val num = match?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (num != null && num in 1..2000) return num
        }
        return null
    }

    fun parseQuality(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.contains("2160") || lower.contains("4k") -> "4K"
            lower.contains("1080") || lower.contains("fhd") -> "1080p"
            lower.contains("720") || lower.contains("hd") -> "720p"
            lower.contains("480") -> "480p"
            else -> "1080p"
        }
    }

    fun cleanDisplayTitle(fileName: String): String {
        val base = fileName.substringBeforeLast('.')
        return base
            .replace(Regex("(?i)\\b(1080p|720p|480p|2160p|4k|web-dl|bluray|hdtv|x264|x265|hevc|aac)\\b"), "")
            .replace('.', ' ')
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { fileName }
    }
}
