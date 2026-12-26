package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object VideoThumbnailExtractor {

    /**
     * Extracts a representative frame (~20% of video duration or ~3s) from a video URI or local path
     * and saves it as a JPEG inside MediaStorageManager posters directory.
     * Returns the relative storage path (e.g. "posters/frame_xxx.jpg") or empty string on failure.
     */
    suspend fun extractFrameToPosters(
        context: Context,
        storage: LocalStorageManager,
        sourceUri: Uri?,
        localRelativePath: String = "",
        maxWidth: Int = 640
    ): String = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            when {
                localRelativePath.isNotBlank() -> {
                    val file = storage.resolveFile(localRelativePath)
                    if (file != null && file.exists()) {
                        retriever.setDataSource(file.absolutePath)
                    } else if (sourceUri != null) {
                        retriever.setDataSource(context, sourceUri)
                    } else {
                        return@withContext ""
                    }
                }
                sourceUri != null -> retriever.setDataSource(context, sourceUri)
                else -> return@withContext ""
            }

            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val targetTimeUs = when {
                durationMs > 15_000L -> (durationMs * 200L).coerceAtMost(180_000_000L) // ~20% in us, capped at 3m
                durationMs > 3_000L -> (durationMs * 500L) // 50% in us
                else -> 1_000_000L
            }

            val rawFrame = retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext ""

            val scaled = scaleDownIfNeeded(rawFrame, maxWidth)
            val fileName = "frame_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
            val postersDir = File(storage.mediaRoot, "posters").apply { if (!exists()) mkdirs() }
            val outFile = File(postersDir, fileName)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (scaled !== rawFrame) rawFrame.recycle()
            scaled.recycle()

            "posters/$fileName"
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Also returns the duration in seconds for convenience when scanning/importing.
     */
    suspend fun readDurationSeconds(
        context: Context,
        sourceUri: Uri
    ): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, sourceUri)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            ms / 1000L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxWidth: Int): Bitmap {
        if (bitmap.width <= maxWidth) return bitmap
        val ratio = maxWidth.toFloat() / bitmap.width.toFloat()
        val newHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, maxWidth, newHeight, true)
    }
}
