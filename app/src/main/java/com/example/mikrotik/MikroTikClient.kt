package com.example.mikrotik

import com.example.data.db.ViewingPolicyEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocketFactory

data class MikroTikTestResult(
    val success: Boolean,
    val routerIdentity: String = "",
    val routerOsVersion: String = "",
    val boardName: String = "",
    val activeHotspotCount: Int = 0,
    val addressListEntriesCount: Int = 0,
    val hasWritePermissionHint: String = "",
    val message: String
)

data class MikroTikActiveClient(
    val user: String,
    val address: String,
    val macAddress: String,
    val uptime: String
)

class MikroTikClient {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun testConnection(policy: ViewingPolicyEntity): MikroTikTestResult = withContext(Dispatchers.IO) {
        if (policy.mikrotikHost.isBlank()) {
            return@withContext MikroTikTestResult(false, message = "يرجى إدخال عنوان IP الخاص براوتر MikroTik")
        }
        return@withContext if (policy.mikrotikApiType == "REST") {
            testRestApi(policy)
        } else {
            testBinaryApi(policy)
        }
    }

    suspend fun fetchHotspotActiveClients(policy: ViewingPolicyEntity): Result<List<MikroTikActiveClient>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (policy.mikrotikApiType == "REST") {
                    val scheme = if (policy.mikrotikUseTls) "https" else "http"
                    val req = Request.Builder()
                        .url("$scheme://${policy.mikrotikHost}:${policy.mikrotikPort}/rest/ip/hotspot/active")
                        .header("Authorization", Credentials.basic(policy.mikrotikUsername, policy.mikrotikPassword))
                        .get()
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                        val arr = JSONArray(resp.body?.string().orEmpty())
                        buildList {
                            for (i in 0 until arr.length()) {
                                val obj = arr.getJSONObject(i)
                                add(
                                    MikroTikActiveClient(
                                        user = obj.optString("user"),
                                        address = obj.optString("address"),
                                        macAddress = obj.optString("mac-address"),
                                        uptime = obj.optString("uptime")
                                    )
                                )
                            }
                        }
                    }
                } else {
                    withBinarySession(policy) { session ->
                        val rows = session.executeCommand(listOf("/ip/hotspot/active/print"))
                        rows.map { r ->
                            MikroTikActiveClient(
                                user = r["user"].orEmpty(),
                                address = r["address"].orEmpty(),
                                macAddress = r["mac-address"].orEmpty(),
                                uptime = r["uptime"].orEmpty()
                            )
                        }
                    }
                }
            }
        }

    /**
     * Adds or updates an IP inside the MikroTik Firewall Address-List (only when explicitly confirmed by Admin).
     */
    suspend fun pushAddressListEntry(
        policy: ViewingPolicyEntity,
        listName: String,
        ipAddress: String,
        comment: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (policy.mikrotikApiType == "REST") {
                val scheme = if (policy.mikrotikUseTls) "https" else "http"
                val payload = JSONObject().apply {
                    put("list", listName)
                    put("address", ipAddress)
                    put("comment", comment)
                }
                val req = Request.Builder()
                    .url("$scheme://${policy.mikrotikHost}:${policy.mikrotikPort}/rest/ip/firewall/address-list")
                    .header("Authorization", Credentials.basic(policy.mikrotikUsername, policy.mikrotikPassword))
                    .put(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("فشل تنفيذ القاعدة (${resp.code}): ${resp.body?.string()}")
                    "تمت إضافة $ipAddress إلى قائمة $listName بنجاح"
                }
            } else {
                withBinarySession(policy) { session ->
                    session.executeCommand(
                        listOf(
                            "/ip/firewall/address-list/add",
                            "=list=$listName",
                            "=address=$ipAddress",
                            "=comment=$comment"
                        )
                    )
                    "تمت إضافة $ipAddress إلى قائمة $listName عبر RouterOS API بنجاح"
                }
            }
        }
    }

    private fun testRestApi(policy: ViewingPolicyEntity): MikroTikTestResult {
        val scheme = if (policy.mikrotikUseTls) "https" else "http"
        val auth = Credentials.basic(policy.mikrotikUsername, policy.mikrotikPassword)
        return runCatching {
            val resReq = Request.Builder()
                .url("$scheme://${policy.mikrotikHost}:${policy.mikrotikPort}/rest/system/resource")
                .header("Authorization", auth)
                .get()
                .build()
            val resourceJson = httpClient.newCall(resReq).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}: تعذر مصادقة REST API")
                JSONObject(resp.body?.string().orEmpty())
            }
            val idReq = Request.Builder()
                .url("$scheme://${policy.mikrotikHost}:${policy.mikrotikPort}/rest/system/identity")
                .header("Authorization", auth)
                .get()
                .build()
            val identityName = runCatching {
                httpClient.newCall(idReq).execute().use { r ->
                    if (r.isSuccessful) JSONObject(r.body?.string().orEmpty()).optString("name") else ""
                }
            }.getOrDefault("")

            val hsReq = Request.Builder()
                .url("$scheme://${policy.mikrotikHost}:${policy.mikrotikPort}/rest/ip/hotspot/active")
                .header("Authorization", auth)
                .get()
                .build()
            val hotspotCount = runCatching {
                httpClient.newCall(hsReq).execute().use { r ->
                    if (r.isSuccessful) JSONArray(r.body?.string().orEmpty()).length() else 0
                }
            }.getOrDefault(0)

            MikroTikTestResult(
                success = true,
                routerIdentity = identityName,
                routerOsVersion = resourceJson.optString("version"),
                boardName = resourceJson.optString("board-name"),
                activeHotspotCount = hotspotCount,
                hasWritePermissionHint = "تم التحقق من قراءة REST API — صلاحية التعديل تعتمد على مجموعة المستخدم (group=full/write)",
                message = "تم الاتصال بالراوتر بنجاح عبر RouterOS REST API"
            )
        }.getOrElse { e ->
            MikroTikTestResult(
                success = false,
                message = "فشل الاتصال عبر REST API: ${e.localizedMessage ?: "تأكد من تفعيل www/www-ssl وإصدار RouterOS v7.1+"}"
            )
        }
    }

    private fun testBinaryApi(policy: ViewingPolicyEntity): MikroTikTestResult {
        return runCatching {
            withBinarySession(policy) { session ->
                val res = session.executeCommand(listOf("/system/resource/print")).firstOrNull().orEmpty()
                val ident = session.executeCommand(listOf("/system/identity/print")).firstOrNull().orEmpty()
                val hotspot = runCatching { session.executeCommand(listOf("/ip/hotspot/active/print")) }.getOrDefault(emptyList())
                val addrList = runCatching { session.executeCommand(listOf("/ip/firewall/address-list/print")) }.getOrDefault(emptyList())

                MikroTikTestResult(
                    success = true,
                    routerIdentity = ident["name"].orEmpty(),
                    routerOsVersion = res["version"].orEmpty(),
                    boardName = res["board-name"].orEmpty(),
                    activeHotspotCount = hotspot.size,
                    addressListEntriesCount = addrList.size,
                    hasWritePermissionHint = "تم تسجيل الدخول بنجاح عبر RouterOS Binary API",
                    message = "اتصال ناجح براوتر MikroTik (${res["version"].orEmpty()})"
                )
            }
        }.getOrElse { e ->
            MikroTikTestResult(
                success = false,
                message = "تعذر الاتصال براوتر MikroTik: ${e.localizedMessage ?: "خطأ شبكة أو بيانات دخول غير صحيحة"}"
            )
        }
    }

    private fun <T> withBinarySession(policy: ViewingPolicyEntity, block: (BinaryApiSession) -> T): T {
        val socket = if (policy.mikrotikUseTls) {
            SSLSocketFactory.getDefault().createSocket()
        } else {
            Socket()
        }
        socket.connect(InetSocketAddress(policy.mikrotikHost.trim(), policy.mikrotikPort), 6000)
        socket.soTimeout = 7000
        return socket.use { sock ->
            val session = BinaryApiSession(sock.getInputStream().let(::DataInputStream), sock.getOutputStream())
            session.login(policy.mikrotikUsername, policy.mikrotikPassword)
            block(session)
        }
    }

    /**
     * Native implementation of the official MikroTik RouterOS Binary API word protocol.
     * Supports both post-v6.43 plaintext login and legacy v6.42 MD5 challenge-response login.
     */
    private class BinaryApiSession(
        private val input: DataInputStream,
        private val output: OutputStream
    ) {
        fun login(username: String, password: String) {
            writeSentence(listOf("/login", "=name=$username", "=password=$password"))
            val response = readSentence()
            val firstTag = response.firstOrNull()?.firstOrNull()
            if (firstTag == "!trap") {
                val err = response.first().find { it.startsWith("=message=") }?.removePrefix("=message=") ?: "فشل تسجيل الدخول"
                error(err)
            }
            val challenge = response.flatten().firstOrNull { it.startsWith("=ret=") }?.removePrefix("=ret=")
            if (!challenge.isNullOrBlank()) {
                val challengeBytes = challenge.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                val md = MessageDigest.getInstance("MD5")
                md.update(0.toByte())
                md.update(password.toByteArray(StandardCharsets.UTF_8))
                md.update(challengeBytes)
                val digestHex = md.digest().joinToString("") { "%02x".format(it) }
                writeSentence(listOf("/login", "=name=$username", "=response=00$digestHex"))
                val r2 = readSentence()
                if (r2.any { it.firstOrNull() == "!trap" }) {
                    error("بيانات اعتماد MikroTik غير صحيحة")
                }
            }
        }

        fun executeCommand(words: List<String>): List<Map<String, String>> {
            writeSentence(words)
            val rows = mutableListOf<Map<String, String>>()
            for (sentence in readSentence()) {
                when (sentence.firstOrNull()) {
                    "!re" -> {
                        val map = mutableMapOf<String, String>()
                        for (w in sentence.drop(1)) {
                            if (w.startsWith("=")) {
                                val eq = w.indexOf('=', 1)
                                if (eq > 1) {
                                    map[w.substring(1, eq)] = w.substring(eq + 1)
                                }
                            }
                        }
                        rows.add(map)
                    }
                    "!trap" -> {
                        val msg = sentence.find { it.startsWith("=message=") }?.removePrefix("=message=") ?: "خطأ من الراوتر"
                        error(msg)
                    }
                }
            }
            return rows
        }

        private fun writeSentence(words: List<String>) {
            val buf = ByteArrayOutputStream()
            for (word in words) {
                val bytes = word.toByteArray(StandardCharsets.UTF_8)
                writeLength(buf, bytes.size)
                buf.write(bytes)
            }
            buf.write(0)
            output.write(buf.toByteArray())
            output.flush()
        }

        private fun readSentence(): List<List<String>> {
            val sentences = mutableListOf<List<String>>()
            while (true) {
                val words = mutableListOf<String>()
                while (true) {
                    val len = readLength()
                    if (len == 0) break
                    val data = ByteArray(len)
                    input.readFully(data)
                    words.add(String(data, StandardCharsets.UTF_8))
                }
                if (words.isNotEmpty()) {
                    sentences.add(words)
                    if (words.first() == "!done" || words.first() == "!fatal") break
                } else {
                    break
                }
            }
            return sentences
        }

        private fun writeLength(out: ByteArrayOutputStream, len: Int) {
            when {
                len < 0x80 -> out.write(len)
                len < 0x4000 -> {
                    val l = len or 0x8000
                    out.write((l shr 8) and 0xFF)
                    out.write(l and 0xFF)
                }
                len < 0x200000 -> {
                    val l = len or 0xC00000
                    out.write((l shr 16) and 0xFF)
                    out.write((l shr 8) and 0xFF)
                    out.write(l and 0xFF)
                }
                else -> {
                    out.write(0xF0)
                    out.write((len shr 24) and 0xFF)
                    out.write((len shr 16) and 0xFF)
                    out.write((len shr 8) and 0xFF)
                    out.write(len and 0xFF)
                }
            }
        }

        private fun readLength(): Int {
            var c = input.readUnsignedByte()
            if ((c and 0x80) == 0) return c
            if ((c and 0xC0) == 0x80) {
                c = c and 0x3F
                return (c shl 8) or input.readUnsignedByte()
            }
            if ((c and 0xE0) == 0xC0) {
                c = c and 0x1F
                return (c shl 16) or (input.readUnsignedByte() shl 8) or input.readUnsignedByte()
            }
            if ((c and 0xF0) == 0xE0) {
                c = c and 0x0F
                return (c shl 24) or (input.readUnsignedByte() shl 16) or (input.readUnsignedByte() shl 8) or input.readUnsignedByte()
            }
            return (input.readUnsignedByte() shl 24) or (input.readUnsignedByte() shl 16) or (input.readUnsignedByte() shl 8) or input.readUnsignedByte()
        }
    }
}
