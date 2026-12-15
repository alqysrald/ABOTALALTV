package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "viewers",
    indices = [Index("sessionToken", unique = true), Index("ipAddress"), Index("isBlocked")]
)
data class ViewerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionToken: String,
    val displayName: String = "مشاهد",
    val ipAddress: String = "",
    val macAddress: String = "",
    val deviceName: String = "",
    val browserInfo: String = "",
    val subscriptionType: String = "FREE", // FREE, PAID, HYBRID
    val isAllowed: Boolean = true,
    val isBlocked: Boolean = false,
    val isChatBlocked: Boolean = false,
    val blockedCategoryIdsJson: String = "[]",
    val allowedCategoryIdsJson: String = "[]",
    val mikrotikUsername: String = "",
    val phoneNumber: String = "",
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val activatedCode: String = "",
    val canDownloadApps: Boolean = true,
    val canDownloadBooks: Boolean = true,
    val approvalStatus: String = "APPROVED", // APPROVED, PENDING, REJECTED
    val requestedAt: Long = 0,
    val expiresAt: Long = 0,
    val firstSeenAt: Long = System.currentTimeMillis(),
    val lastSeenAt: Long = System.currentTimeMillis(),
    val totalWatchSeconds: Long = 0
)

@Serializable
@Entity(
    tableName = "viewer_sessions",
    foreignKeys = [
        ForeignKey(
            entity = ViewerEntity::class,
            parentColumns = ["id"],
            childColumns = ["viewerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("viewerId"), Index("isActive"), Index("lastHeartbeatAt")]
)
data class ViewerSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val viewerId: Long,
    val sessionToken: String,
    val ipAddress: String = "",
    val deviceName: String = "",
    val browserInfo: String = "",
    val currentContentType: String = "",
    val currentContentId: Long = 0,
    val currentContentTitle: String = "",
    val playbackState: String = "BROWSING", // BROWSING, WATCHING, PAUSED, IDLE
    val startedAt: Long = System.currentTimeMillis(),
    val lastHeartbeatAt: Long = System.currentTimeMillis(),
    val bytesTransferred: Long = 0,
    val isActive: Boolean = true
)

@Serializable
@Entity(
    tableName = "messages",
    indices = [Index("viewerId"), Index("createdAt"), Index("isRead")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val viewerId: Long = 0, // 0 for global admin broadcast
    val senderType: String = "VIEWER", // ADMIN, VIEWER, SYSTEM
    val senderName: String = "مشاهد",
    val recipientViewerId: Long? = null,
    val body: String,
    val isBroadcast: Boolean = false,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "notifications",
    indices = [Index("isActive"), Index("createdAt"), Index("scheduledAt")]
)
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String = "ANNOUNCEMENT", // NEW_CONTENT, NEW_SERIES, NEW_EPISODE, LIVE, MAINTENANCE, ANNOUNCEMENT, WELCOME, ADMIN_MESSAGE, OCCASION, OFFER
    val title: String,
    val body: String,
    val targetViewerId: Long? = null,
    val targetCategoryId: Long? = null,
    val targetContentType: String = "",
    val targetContentId: Long = 0,
    val accentColorHex: String = "#1E56D9",
    val textColorHex: String = "#F8FAFC",
    val displayDurationSec: Int = 8,
    val isActive: Boolean = true,
    val scheduledAt: Long = 0,
    val expiresAt: Long = 0,
    val sentAt: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "subscription_codes",
    indices = [Index("code", unique = true), Index("isActive")]
)
data class SubscriptionCodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val label: String = "بطاقة اشتراك",
    val durationMinutes: Long = 1440,
    val maxUses: Int = 1,
    val usedCount: Int = 0,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = 0
)

@Serializable
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val key: String,
    val value: String,
    val category: String = "GENERAL",
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "viewing_policies")
data class ViewingPolicyEntity(
    @PrimaryKey val id: Long = 1L,
    val mode: String = "FREE", // FREE, PAID, HYBRID
    val maxConcurrentSessions: Int = 100,
    val sessionValidityMinutes: Int = 240,
    val stopOnExpiry: Boolean = true,
    val freeCategoryIdsJson: String = "[]",
    val paidCategoryIdsJson: String = "[]",
    val freeContentKeysJson: String = "[]",
    val paidContentKeysJson: String = "[]",
    val mikrotikEnabled: Boolean = false,
    val mikrotikHost: String = "192.168.88.1",
    val mikrotikPort: Int = 8728,
    val mikrotikUseTls: Boolean = false,
    val mikrotikApiType: String = "BINARY", // BINARY, REST
    val mikrotikUsername: String = "admin",
    val mikrotikPassword: String = "",
    val mikrotikFreeAddressList: String = "abotalal_free",
    val mikrotikPaidAddressList: String = "abotalal_paid",
    val mikrotikHotspotServer: String = "hotspot1",
    val routerOsVersion: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "favorites",
    indices = [Index("viewerId"), Index("contentType", "contentId")]
)
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val viewerId: Long,
    val contentType: String,
    val contentId: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "watch_history",
    indices = [Index("viewerId"), Index("contentType", "contentId"), Index("updatedAt")]
)
data class WatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val viewerId: Long,
    val contentType: String,
    val contentId: Long,
    val contentTitle: String = "",
    val positionSec: Long = 0,
    val durationSec: Long = 0,
    val completed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "statistics",
    indices = [Index("dateKey", unique = true)]
)
data class StatisticsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String, // YYYY-MM-DD
    val totalViews: Long = 0,
    val totalWatchSeconds: Long = 0,
    val totalBytesServed: Long = 0,
    val uniqueViewers: Long = 0,
    val peakConcurrentViewers: Int = 0,
    val messagesCount: Long = 0,
    val notificationsCount: Long = 0
)

@Serializable
@Entity(
    tableName = "activity_logs",
    indices = [Index("level"), Index("createdAt")]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val level: String = "INFO", // INFO, WARN, ERROR, SECURITY
    val actor: String = "SYSTEM",
    val action: String,
    val details: String = "",
    val ipAddress: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "viewer_behavior_events",
    indices = [Index("viewerId"), Index("eventType"), Index("createdAt")]
)
data class ViewerBehaviorEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val viewerId: Long,
    val eventType: String, // SECTION_OPEN, CONTENT_VIEW, PLAY_START, PLAY_PROGRESS, SEARCH_QUERY, DOWNLOAD_APP, DOWNLOAD_BOOK, FAVORITE
    val categoryId: Long = 0,
    val categoryTitle: String = "",
    val contentType: String = "",
    val contentId: Long = 0,
    val contentTitle: String = "",
    val subCategory: String = "",
    val queryText: String = "",
    val durationSec: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)
