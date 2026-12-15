package com.example.media

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

data class ApkExtractedMetadata(
    val appName: String = "",
    val packageName: String = "",
    val versionName: String = "1.0",
    val versionCode: Int = 1,
    val fileSizeBytes: Long = 0L,
    val extractedIconRelativePath: String = ""
)

object ApkMetadataExtractor {

    suspend fun extractFromLocalApk(
        context: Context,
        storageManager: LocalStorageManager,
        apkRelativePath: String
    ): ApkExtractedMetadata? = withContext(Dispatchers.IO) {
        val apkFile = storageManager.resolveFile(apkRelativePath) ?: return@withContext null
        extractFromFile(context, storageManager, apkFile)
    }

    suspend fun extractFromFile(
        context: Context,
        storageManager: LocalStorageManager,
        apkFile: File
    ): ApkExtractedMetadata? = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || !apkFile.isFile) return@withContext null
        runCatching {
            val pm = context.packageManager
            val pkgInfo: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_META_DATA)
            }
            val appInfo = pkgInfo?.applicationInfo
            if (appInfo != null) {
                appInfo.sourceDir = apkFile.absolutePath
                appInfo.publicSourceDir = apkFile.absolutePath
            }

            val label = runCatching {
                appInfo?.loadLabel(pm)?.toString()?.trim()
            }.getOrNull().orEmpty().ifBlank {
                apkFile.nameWithoutExtension
            }
            val pkgName = pkgInfo?.packageName.orEmpty()
            val verName = pkgInfo?.versionName.orEmpty().ifBlank { "1.0" }
            val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                (pkgInfo?.longVersionCode ?: 1L).toInt()
            } else {
                @Suppress("DEPRECATION")
                pkgInfo?.versionCode ?: 1
            }

            var iconRelPath = ""
            val iconDrawable: Drawable? = runCatching { appInfo?.loadIcon(pm) }.getOrNull()
            if (iconDrawable != null) {
                val bmp = drawableToBitmap(iconDrawable)
                if (bmp != null) {
                    val out = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                    val safePkg = (pkgName.ifBlank { apkFile.nameWithoutExtension })
                        .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val saved = storageManager.importRawBytes(
                        bytes = out.toByteArray(),
                        fileName = "apk_icon_${safePkg}_${System.currentTimeMillis()}.png",
                        targetFolder = "posters"
                    )
                    iconRelPath = saved.relativePath
                }
            }

            ApkExtractedMetadata(
                appName = label,
                packageName = pkgName,
                versionName = verName,
                versionCode = verCode,
                fileSizeBytes = apkFile.length(),
                extractedIconRelativePath = iconRelPath
            )
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 192
        val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 192
        val bitmap = Bitmap.createBitmap(width.coerceIn(64, 512), height.coerceIn(64, 512), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
