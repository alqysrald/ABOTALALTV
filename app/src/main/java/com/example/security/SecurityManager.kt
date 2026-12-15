package com.example.security

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.db.ViewingPolicyEntity
import com.example.data.db.ViewerEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.securityDataStore by preferencesDataStore(name = "abotalal_security")

class SecurityManager(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private val KEY_PASSWORD_HASH = stringPreferencesKey("admin_password_hash")
        private val KEY_PASSWORD_SALT = stringPreferencesKey("admin_password_salt")
        private val KEY_SESSION_EPOCH = stringPreferencesKey("admin_session_epoch")
        private val KEY_ADMIN_TOKEN = stringPreferencesKey("admin_active_token")

        private val BLOCKED_UPLOAD_EXTENSIONS = setOf(
            "sh", "bash", "bat", "cmd", "exe", "msi", "dex", "jar", "so", "dll", "php", "jsp", "py", "rb", "pl"
        )
    }

    val isPasswordConfigured: Flow<Boolean> = context.securityDataStore.data.map { prefs ->
        !prefs[KEY_PASSWORD_HASH].isNullOrBlank() && !prefs[KEY_PASSWORD_SALT].isNullOrBlank()
    }

    val activeAdminToken: Flow<String?> = context.securityDataStore.data.map { prefs ->
        prefs[KEY_ADMIN_TOKEN]
    }

    suspend fun setupAdminPassword(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password, salt)
        val token = generateSecureToken()
        context.securityDataStore.edit { prefs ->
            prefs[KEY_PASSWORD_SALT] = Base64.getEncoder().encodeToString(salt)
            prefs[KEY_PASSWORD_HASH] = Base64.getEncoder().encodeToString(hash)
            prefs[KEY_SESSION_EPOCH] = System.currentTimeMillis().toString()
            prefs[KEY_ADMIN_TOKEN] = token
        }
        return token
    }

    suspend fun verifyAdminPassword(password: String): String? {
        val prefs = context.securityDataStore.data.first()
        val saltB64 = prefs[KEY_PASSWORD_SALT] ?: return null
        val hashB64 = prefs[KEY_PASSWORD_HASH] ?: return null
        val salt = Base64.getDecoder().decode(saltB64)
        val expectedHash = Base64.getDecoder().decode(hashB64)
        val actualHash = pbkdf2(password, salt)
        return if (expectedHash.contentEquals(actualHash)) {
            val token = generateSecureToken()
            context.securityDataStore.edit { it[KEY_ADMIN_TOKEN] = token }
            token
        } else {
            null
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Boolean {
        val valid = verifyAdminPassword(currentPassword) != null
        if (!valid) return false
        setupAdminPassword(newPassword)
        return true
    }

    suspend fun logoutAllSessions() {
        context.securityDataStore.edit { prefs ->
            prefs.remove(KEY_ADMIN_TOKEN)
            prefs[KEY_SESSION_EPOCH] = System.currentTimeMillis().toString()
        }
    }

    fun hashViewerPassword(password: String): Pair<String, String> {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password, salt)
        return Base64.getEncoder().encodeToString(hash) to Base64.getEncoder().encodeToString(salt)
    }

    fun verifyViewerPassword(password: String, expectedHashB64: String, saltB64: String): Boolean {
        if (expectedHashB64.isBlank() || saltB64.isBlank()) return false
        return runCatching {
            val salt = Base64.getDecoder().decode(saltB64)
            val expected = Base64.getDecoder().decode(expectedHashB64)
            val actual = pbkdf2(password, salt)
            expected.contentEquals(actual)
        }.getOrDefault(false)
    }

    fun generateSecureToken(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun sanitizeFileName(rawName: String): String {
        val cleaned = rawName.trim()
            .replace("..", "")
            .replace("/", "_")
            .replace("\\", "_")
            .replace("\u0000", "")
        return cleaned.ifBlank { "file_${System.currentTimeMillis()}" }
    }

    fun isSafeUploadFileName(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isBlank()) return false
        return ext !in BLOCKED_UPLOAD_EXTENSIONS
    }

    fun resolveSafeChild(rootDir: File, relativePath: String): File? {
        val cleanRel = relativePath.trimStart('/', '\\')
        val candidate = File(rootDir, cleanRel)
        val rootCanonical = runCatching { rootDir.canonicalPath }.getOrNull() ?: return null
        val targetCanonical = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        return if (targetCanonical == rootCanonical || targetCanonical.startsWith("$rootCanonical${File.separator}")) {
            candidate
        } else {
            null
        }
    }

    fun checkViewerAccess(
        viewer: ViewerEntity?,
        policy: ViewingPolicyEntity,
        categoryId: Long,
        contentAccessType: String,
        contentKey: String
    ): AccessCheckResult {
        if (viewer != null) {
            if (viewer.isBlocked) return AccessCheckResult(false, "تم حظر وصول هذا الجهاز من قبل الإدارة")
            if (!viewer.isAllowed) return AccessCheckResult(false, "صلاحية المشاهدة متوقفة لهذا الحساب")
            if (policy.stopOnExpiry && viewer.expiresAt > 0 && System.currentTimeMillis() > viewer.expiresAt) {
                return AccessCheckResult(false, "انتهت صلاحية جلسة المشاهدة")
            }
            val blockedCats = runCatching { json.decodeFromString<List<Long>>(viewer.blockedCategoryIdsJson) }.getOrDefault(emptyList())
            if (categoryId in blockedCats) {
                return AccessCheckResult(false, "هذا القسم غير متاح لهذا المستخدم")
            }
        }

        val freeCats = runCatching { json.decodeFromString<List<Long>>(policy.freeCategoryIdsJson) }.getOrDefault(emptyList())
        val paidCats = runCatching { json.decodeFromString<List<Long>>(policy.paidCategoryIdsJson) }.getOrDefault(emptyList())
        val freeKeys = runCatching { json.decodeFromString<List<String>>(policy.freeContentKeysJson) }.getOrDefault(emptyList())
        val paidKeys = runCatching { json.decodeFromString<List<String>>(policy.paidContentKeysJson) }.getOrDefault(emptyList())

        val isItemFree = when {
            contentKey in paidKeys -> false
            contentKey in freeKeys -> true
            categoryId in paidCats -> false
            categoryId in freeCats -> true
            else -> contentAccessType.equals("FREE", ignoreCase = true)
        }

        val now = System.currentTimeMillis()
        val hasPaidSub = viewer != null &&
            (viewer.subscriptionType == "PAID" || viewer.mikrotikUsername.isNotBlank()) &&
            (viewer.expiresAt == 0L || now <= viewer.expiresAt)

        return when (policy.mode) {
            "FREE" -> {
                if (!contentAccessType.equals("PAID", ignoreCase = true) || hasPaidSub) {
                    AccessCheckResult(true, "مشاهدة مجانية متاحة", isQuotaExempt = true)
                } else {
                    AccessCheckResult(
                        allowed = false,
                        reason = "هذا المحتوى مدفوع ويتطلب تفعيل كود اشتراك أو تسجيل الدخول بحساب مشترك",
                        isQuotaExempt = false,
                        requiresSubscriptionCode = true
                    )
                }
            }
            "PAID" -> {
                if (hasPaidSub || isItemFree) {
                    AccessCheckResult(true, "مشاهدة مصرح بها وفق الاشتراك", isQuotaExempt = false)
                } else {
                    AccessCheckResult(
                        allowed = false,
                        reason = "الاستراحة في الوضع المدفوع — أدخل كود التفعيل أو سجل الدخول للمتابعة",
                        isQuotaExempt = false,
                        requiresSubscriptionCode = true
                    )
                }
            }
            else -> { // HYBRID
                if (isItemFree || hasPaidSub) {
                    AccessCheckResult(
                        allowed = true,
                        reason = if (isItemFree) "محتوى مجاني" else "محتوى مدفوع مفعّل بالاشتراك",
                        isQuotaExempt = isItemFree
                    )
                } else {
                    AccessCheckResult(
                        allowed = false,
                        reason = "محتوى مدفوع — أدخل كود التفعيل أو سجل الدخول للمتابعة",
                        isQuotaExempt = false,
                        requiresSubscriptionCode = true
                    )
                }
            }
        }
    }

    private fun pbkdf2(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 65_536, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }
}

data class AccessCheckResult(
    val allowed: Boolean,
    val reason: String,
    val isQuotaExempt: Boolean = false,
    val requiresSubscriptionCode: Boolean = false
)
