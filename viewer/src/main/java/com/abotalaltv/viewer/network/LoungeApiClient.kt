package com.abotalaltv.viewer.network

import com.abotalaltv.viewer.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class LoungeApiClient {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val wsClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun bootstrap(baseUrl: String, token: String): Result<BootstrapResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val enc = URLEncoder.encode(token, "UTF-8")
            val req = Request.Builder().url("$baseUrl/api/v1/bootstrap?token=$enc").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("فشل الاتصال بالاستراحة (${resp.code})")
                json.decodeFromString<BootstrapResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun fetchCatalog(baseUrl: String, token: String): Result<CatalogResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val enc = URLEncoder.encode(token, "UTF-8")
            val req = Request.Builder().url("$baseUrl/api/v1/catalog?token=$enc").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("تعذر جلب المحتوى (${resp.code})")
                json.decodeFromString<CatalogResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun fetchSeriesDetails(baseUrl: String, seriesId: Long): Result<SeriesDetailsResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("$baseUrl/api/v1/series/$seriesId").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("تعذر جلب تفاصيل المسلسل")
                json.decodeFromString<SeriesDetailsResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun search(
        baseUrl: String,
        query: String,
        sectionType: String = "",
        translationType: String = "",
        onlyNew: Boolean = false
    ): Result<SearchResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode(query, "UTF-8")
            val st = URLEncoder.encode(sectionType, "UTF-8")
            val tr = URLEncoder.encode(translationType, "UTF-8")
            val url = "$baseUrl/api/v1/search?q=$q&sectionType=$st&translationType=$tr&isNew=$onlyNew"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("فشل البحث")
                json.decodeFromString<SearchResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun register(baseUrl: String, payload: ViewerRegisterRequest): RedeemCodeResponse = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(payload).toRequestBody(jsonMedia)
            val req = Request.Builder().url("$baseUrl/api/v1/auth/register").post(body).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                runCatching { json.decodeFromString<RedeemCodeResponse>(raw) }
                    .getOrElse { RedeemCodeResponse(false, "خطأ من الخادم (${resp.code})") }
            }
        }.getOrElse {
            RedeemCodeResponse(false, it.localizedMessage ?: "تعذر الاتصال بالخادم")
        }
    }

    suspend fun login(baseUrl: String, payload: ViewerLoginRequest): RedeemCodeResponse = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(payload).toRequestBody(jsonMedia)
            val req = Request.Builder().url("$baseUrl/api/v1/auth/login").post(body).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                runCatching { json.decodeFromString<RedeemCodeResponse>(raw) }
                    .getOrElse { RedeemCodeResponse(false, "فشل تسجيل الدخول (${resp.code})") }
            }
        }.getOrElse {
            RedeemCodeResponse(false, it.localizedMessage ?: "تعذر الاتصال بالخادم")
        }
    }

    suspend fun checkAuthStatus(baseUrl: String, token: String, phone: String): RedeemCodeResponse = withContext(Dispatchers.IO) {
        runCatching {
            val tEnc = URLEncoder.encode(token, "UTF-8")
            val pEnc = URLEncoder.encode(phone, "UTF-8")
            val req = Request.Builder().url("$baseUrl/api/v1/auth/status?token=$tEnc&phone=$pEnc").get().build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                runCatching { json.decodeFromString<RedeemCodeResponse>(raw) }
                    .getOrElse { RedeemCodeResponse(false, "تعذر فحص الحالة") }
            }
        }.getOrElse {
            RedeemCodeResponse(false, "انقطع الاتصال بالخادم")
        }
    }

    suspend fun redeemCode(baseUrl: String, token: String, code: String): RedeemCodeResponse = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(RedeemCodeRequest(token, code)).toRequestBody(jsonMedia)
            val req = Request.Builder().url("$baseUrl/api/v1/subscription/redeem").post(body).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                runCatching { json.decodeFromString<RedeemCodeResponse>(raw) }
                    .getOrElse { RedeemCodeResponse(false, "تعذر تفعيل الكود") }
            }
        }.getOrElse {
            RedeemCodeResponse(false, it.localizedMessage ?: "تعذر الاتصال بالخادم")
        }
    }

    suspend fun checkStreamAccess(baseUrl: String, token: String, type: String, id: Long): StreamCheckResponse = withContext(Dispatchers.IO) {
        runCatching {
            val enc = URLEncoder.encode(token, "UTF-8")
            val req = Request.Builder().url("$baseUrl/api/v1/stream/check/$type/$id?token=$enc").get().build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                runCatching { json.decodeFromString<StreamCheckResponse>(raw) }
                    .getOrElse { StreamCheckResponse(false, "تعذر التحقق من صلاحية التشغيل") }
            }
        }.getOrElse {
            StreamCheckResponse(false, "تعذر الاتصال بالاستراحة")
        }
    }

    suspend fun checkDownloadAccess(
        baseUrl: String,
        token: String,
        type: String,
        id: Long
    ): DownloadCheckResponse = withContext(Dispatchers.IO) {
        runCatching {
            val enc = URLEncoder.encode(token, "UTF-8")
            val req = Request.Builder().url("$baseUrl/api/v1/download/check/$type/$id?token=$enc").get().build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                runCatching { json.decodeFromString<DownloadCheckResponse>(raw) }
                    .getOrElse { DownloadCheckResponse(false, "تعذر التحقق من صلاحية التحميل (${resp.code})") }
            }
        }.getOrElse {
            DownloadCheckResponse(false, "تعذر الاتصال بالاستراحة للتحقق من التحميل")
        }
    }

    suspend fun toggleFavorite(baseUrl: String, token: String, type: String, id: Long): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(FavoriteToggleRequest(token, type, id)).toRequestBody(jsonMedia)
            val req = Request.Builder().url("$baseUrl/api/v1/viewer/favorite").post(body).build()
            client.newCall(req).execute().use { resp ->
                resp.isSuccessful && (resp.body?.string()?.contains("true") == true)
            }
        }.getOrDefault(false)
    }

    suspend fun sendHeartbeat(baseUrl: String, reqPayload: ViewerHeartbeatRequest) = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(reqPayload).toRequestBody(jsonMedia)
            val req = Request.Builder().url("$baseUrl/api/v1/viewer/heartbeat").post(body).build()
            client.newCall(req).execute().close()
        }
    }

    suspend fun sendBehavior(baseUrl: String, reqPayload: ViewerBehaviorRequest) = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(reqPayload).toRequestBody(jsonMedia)
            val req = Request.Builder().url("$baseUrl/api/v1/viewer/behavior").post(body).build()
            client.newCall(req).execute().close()
        }
    }

    suspend fun fetchChatHistory(baseUrl: String, token: String): List<MessageDto> = withContext(Dispatchers.IO) {
        runCatching {
            val enc = URLEncoder.encode(token, "UTF-8")
            val req = Request.Builder().url("$baseUrl/api/v1/chat/history?token=$enc").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) emptyList()
                else json.decodeFromString<List<MessageDto>>(resp.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())
    }

    suspend fun sendChatMessage(baseUrl: String, token: String, bodyText: String): Result<MessageDto> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(ChatSendRequest(token, bodyText)).toRequestBody(jsonMedia)
            val req = Request.Builder().url("$baseUrl/api/v1/chat/send").post(body).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("تم منع الإرسال (${resp.code})")
                json.decodeFromString<MessageDto>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun downloadAssetWithProgress(
        baseUrl: String,
        relPath: String,
        token: String,
        contentType: String,
        contentId: Long,
        destFile: File,
        onProgress: (Float) -> Unit
    ): Result<File> = downloadFileWithMetrics(
        fullUrl = "$baseUrl/media/asset?path=${URLEncoder.encode(relPath, "UTF-8")}&token=${URLEncoder.encode(token, "UTF-8")}&download=1&type=$contentType&id=$contentId",
        destFile = destFile,
        expectedTotalBytes = 0L,
        isCancelled = { false },
        onMetrics = { pct, _, _, _ -> onProgress(pct) }
    )

    suspend fun downloadFileWithMetrics(
        fullUrl: String,
        destFile: File,
        expectedTotalBytes: Long,
        isCancelled: () -> Boolean,
        onMetrics: (progress: Float, downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(fullUrl).get().build()
            val call = client.newCall(req)
            call.execute().use { resp ->
                if (!resp.isSuccessful) error("تعذر التحميل (${resp.code})")
                val body = resp.body ?: error("ملف فارغ")
                val total = body.contentLength().takeIf { it > 0L } ?: expectedTotalBytes
                destFile.parentFile?.mkdirs()
                val startNs = System.nanoTime()
                var lastEmitMs = 0L
                body.byteStream().use { input ->
                    destFile.outputStream().use { output ->
                        val buf = ByteArray(32 * 1024)
                        var copied = 0L
                        while (true) {
                            if (isCancelled()) {
                                call.cancel()
                                error("تم إلغاء التحميل")
                            }
                            val r = input.read(buf)
                            if (r <= 0) break
                            output.write(buf, 0, r)
                            copied += r
                            val nowMs = System.currentTimeMillis()
                            if (nowMs - lastEmitMs >= 120L || (total > 0 && copied >= total)) {
                                lastEmitMs = nowMs
                                val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.15)
                                val speed = (copied / elapsedSec).toLong()
                                val pct = if (total > 0) (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.5f
                                onMetrics(pct, copied, total, speed)
                            }
                        }
                        output.flush()
                        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.15)
                        onMetrics(1f, copied, total.coerceAtLeast(copied), (copied / elapsedSec).toLong())
                    }
                }
                destFile
            }
        }
    }

    fun openWebSocket(
        baseUrl: String,
        token: String,
        onEnvelope: (WsEnvelope) -> Unit,
        onClosed: () -> Unit
    ): WebSocket {
        val wsUrl = baseUrl
            .replaceFirst("https://", "wss://", ignoreCase = true)
            .replaceFirst("http://", "ws://", ignoreCase = true) +
            "/ws/lounge?token=${URLEncoder.encode(token, "UTF-8")}"
        val req = Request.Builder().url(wsUrl).build()
        return wsClient.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { json.decodeFromString<WsEnvelope>(text) }.getOrNull()?.let(onEnvelope)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onClosed()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onClosed()
            }
        })
    }

    companion object {
        fun buildAssetUrl(baseUrl: String, relPath: String, token: String = ""): String {
            if (relPath.isBlank() || baseUrl.isBlank()) return ""
            if (relPath.startsWith("http://", true) || relPath.startsWith("https://", true)) return relPath
            val enc = URLEncoder.encode(relPath, "UTF-8")
            val tokPart = if (token.isNotBlank()) "&token=${URLEncoder.encode(token, "UTF-8")}" else ""
            return "$baseUrl/media/asset?path=$enc$tokPart"
        }

        fun buildStreamUrl(baseUrl: String, contentType: String, contentId: Long, token: String): String {
            val enc = URLEncoder.encode(token, "UTF-8")
            return "$baseUrl/media/stream/$contentType/$contentId?token=$enc"
        }
    }
}
