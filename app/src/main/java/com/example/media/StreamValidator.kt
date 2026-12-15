package com.example.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.TimeUnit

data class StreamCheckResult(
    val isFormatCompatible: Boolean,
    val isReachable: Boolean,
    val detectedType: String,
    val message: String
)

class StreamValidator {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun validateFormat(url: String, declaredType: String): StreamCheckResult {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            return StreamCheckResult(false, false, declaredType, "يرجى إدخال رابط البث أولاً")
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: return StreamCheckResult(false, false, declaredType, "صيغة الرابط غير صالحة")
        val scheme = uri.scheme?.lowercase() ?: ""
        if (scheme !in setOf("http", "https", "rtsp", "rtmp")) {
            return StreamCheckResult(false, false, declaredType, "البروتوكول غير مدعوم ($scheme). استخدم http أو https أو rtsp")
        }

        val detected = detectSourceType(trimmed, declaredType)
        val browserWarn = when {
            detected == "YOUTUBE" -> "رابط YouTube صالح — سيعمل عبر المشغل المدمج داخل التطبيق وفي متصفح الاستراحة"
            scheme == "rtsp" || detected == "HTTP_TS" ->
                "تنبيه: صيغة $detected تعمل في مشغل Media3 الداخلي عالي الجودة، وقد تحتاج HLS (.m3u8) لبعض متصفحات الهواتف"
            else -> "صيغة المصدر متوافقة ($detected)"
        }
        return StreamCheckResult(
            isFormatCompatible = true,
            isReachable = false,
            detectedType = detected,
            message = browserWarn
        )
    }

    suspend fun probeStreamUrl(url: String, declaredType: String): StreamCheckResult = withContext(Dispatchers.IO) {
        val formatCheck = validateFormat(url, declaredType)
        if (!formatCheck.isFormatCompatible) return@withContext formatCheck

        val trimmed = url.trim()
        val scheme = runCatching { URI(trimmed).scheme?.lowercase() }.getOrNull()
        if (scheme == "rtsp" || scheme == "rtmp") {
            return@withContext formatCheck.copy(
                message = "رابط ${scheme.uppercase()} صالح الصيغة (يدعمه مشغل Media3 الداخلي)"
            )
        }
        if (formatCheck.detectedType == "YOUTUBE") {
            val ytId = extractYoutubeVideoId(trimmed)
            return@withContext if (ytId != null) {
                StreamCheckResult(
                    isFormatCompatible = true,
                    isReachable = true,
                    detectedType = "YOUTUBE",
                    message = "تم التعرف على فيديو YouTube بنجاح (ID: $ytId)"
                )
            } else {
                StreamCheckResult(
                    isFormatCompatible = false,
                    isReachable = false,
                    detectedType = "YOUTUBE",
                    message = "رابط YouTube غير مكتمل أو لا يحتوي معرف فيديو صالح"
                )
            }
        }

        runCatching {
            val req = Request.Builder().url(trimmed).head().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 405 || resp.code == 403) {
                    val ctype = resp.header("Content-Type") ?: ""
                    StreamCheckResult(
                        isFormatCompatible = true,
                        isReachable = resp.isSuccessful || resp.code == 405,
                        detectedType = formatCheck.detectedType,
                        message = "المصدر متصل ويستجيب (${resp.code}) ${if (ctype.isNotBlank()) "- $ctype" else ""}"
                    )
                } else {
                    StreamCheckResult(
                        isFormatCompatible = true,
                        isReachable = false,
                        detectedType = formatCheck.detectedType,
                        message = "الخادم أعاد رمز الحالة ${resp.code} — تأكد من صلاحية الرابط"
                    )
                }
            }
        }.getOrElse { e ->
            StreamCheckResult(
                isFormatCompatible = true,
                isReachable = false,
                detectedType = formatCheck.detectedType,
                message = "تعذر الوصول للمصدر حالياً: ${e.localizedMessage ?: "خطأ اتصال"}"
            )
        }
    }

    companion object {
        fun isYoutubeUrl(url: String): Boolean {
            val low = url.trim().lowercase()
            return low.contains("youtube.com/") || low.contains("youtu.be/") || low.contains("youtube-nocookie.com/")
        }

        fun extractYoutubeVideoId(url: String): String? {
            val trimmed = url.trim()
            if (trimmed.isBlank()) return null
            val patterns = listOf(
                Regex("""(?:youtu\.be/|youtube\.com/embed/|youtube-nocookie\.com/embed/|youtube\.com/shorts/|youtube\.com/live/)([A-Za-z0-9_-]{11})"""),
                Regex("""[?&]v=([A-Za-z0-9_-]{11})""")
            )
            for (p in patterns) {
                val m = p.find(trimmed)
                if (m != null) return m.groupValues[1]
            }
            return null
        }

        fun detectSourceType(url: String, fallback: String = "URL"): String {
            val trimmed = url.trim()
            if (isYoutubeUrl(trimmed)) return "YOUTUBE"
            val low = trimmed.lowercase().substringBefore('?')
            return when {
                low.endsWith(".m3u8") || low.contains(".m3u8") -> "HLS"
                low.endsWith(".mpd") || low.contains(".mpd") -> "DASH"
                low.startsWith("rtsp://") -> "RTSP"
                low.endsWith(".ts") -> "HTTP_TS"
                low.endsWith(".mp3") || low.endsWith(".aac") || low.endsWith(".m4a") || low.endsWith(".flac") || low.endsWith(".ogg") || low.endsWith(".wav") -> "AUDIO_STREAM"
                low.endsWith(".mp4") || low.endsWith(".mkv") || low.endsWith(".webm") || low.endsWith(".mov") || low.endsWith(".avi") || low.endsWith(".m4v") -> "MP4"
                else -> fallback
            }
        }
    }
}
