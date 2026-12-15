package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ViewerDao {
    @Query("SELECT * FROM viewers ORDER BY lastSeenAt DESC")
    fun observeAll(): Flow<List<ViewerEntity>>

    @Query("SELECT * FROM viewers ORDER BY lastSeenAt DESC")
    suspend fun getAll(): List<ViewerEntity>

    @Query("SELECT * FROM viewers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ViewerEntity?

    @Query("SELECT * FROM viewers WHERE sessionToken = :token LIMIT 1")
    suspend fun getByToken(token: String): ViewerEntity?

    @Query("SELECT * FROM viewers WHERE phoneNumber = :phone AND phoneNumber != '' LIMIT 1")
    suspend fun getByPhone(phone: String): ViewerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(viewer: ViewerEntity): Long

    @Update
    suspend fun update(viewer: ViewerEntity)

    @Delete
    suspend fun delete(viewer: ViewerEntity)

    @Query("DELETE FROM viewers")
    suspend fun deleteAll()
}

@Dao
interface ViewerSessionDao {
    @Query("SELECT * FROM viewer_sessions ORDER BY lastHeartbeatAt DESC")
    fun observeAll(): Flow<List<ViewerSessionEntity>>

    @Query("SELECT * FROM viewer_sessions WHERE isActive = 1 ORDER BY lastHeartbeatAt DESC")
    fun observeActive(): Flow<List<ViewerSessionEntity>>

    @Query("SELECT * FROM viewer_sessions")
    suspend fun getAll(): List<ViewerSessionEntity>

    @Query("SELECT * FROM viewer_sessions WHERE isActive = 1")
    suspend fun getActive(): List<ViewerSessionEntity>

    @Query("SELECT * FROM viewer_sessions WHERE sessionToken = :token AND isActive = 1 LIMIT 1")
    suspend fun getActiveByToken(token: String): ViewerSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: ViewerSessionEntity): Long

    @Update
    suspend fun update(session: ViewerSessionEntity)

    @Query("UPDATE viewer_sessions SET isActive = 0, playbackState = 'IDLE' WHERE viewerId = :viewerId")
    suspend fun deactivateByViewer(viewerId: Long)

    @Query("UPDATE viewer_sessions SET isActive = 0, playbackState = 'IDLE' WHERE id = :sessionId")
    suspend fun deactivateById(sessionId: Long)

    @Query("UPDATE viewer_sessions SET isActive = 0, playbackState = 'IDLE' WHERE lastHeartbeatAt < :cutoff AND isActive = 1")
    suspend fun expireStaleSessions(cutoff: Long)

    @Query("DELETE FROM viewer_sessions")
    suspend fun deleteAll()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages ORDER BY createdAt ASC")
    suspend fun getAll(): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE viewerId = :viewerId OR isBroadcast = 1 OR recipientViewerId = :viewerId ORDER BY createdAt ASC")
    suspend fun getForViewer(viewerId: Long): List<MessageEntity>

    @Query("SELECT COUNT(*) FROM messages WHERE senderType = 'VIEWER' AND isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity): Long

    @Query("UPDATE messages SET isRead = 1 WHERE viewerId = :viewerId AND senderType = 'VIEWER'")
    suspend fun markConversationRead(viewerId: Long)

    @Query("DELETE FROM messages WHERE viewerId = :viewerId")
    suspend fun deleteConversation(viewerId: Long)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
    suspend fun getAll(): List<NotificationEntity>

    @Query("SELECT * FROM notifications WHERE isActive = 1 ORDER BY createdAt DESC")
    fun observeActive(): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notification: NotificationEntity): Long

    @Update
    suspend fun update(notification: NotificationEntity)

    @Delete
    suspend fun delete(notification: NotificationEntity)

    @Query("DELETE FROM notifications")
    suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings")
    fun observeAll(): Flow<List<SettingsEntity>>

    @Query("SELECT * FROM settings")
    suspend fun getAll(): List<SettingsEntity>

    @Query("SELECT * FROM settings WHERE `key` = :key LIMIT 1")
    suspend fun getByKey(key: String): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: SettingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(settings: List<SettingsEntity>)

    @Query("DELETE FROM settings WHERE `key` = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM settings")
    suspend fun deleteAll()
}

@Dao
interface ViewingPolicyDao {
    @Query("SELECT * FROM viewing_policies WHERE id = 1 LIMIT 1")
    fun observePolicy(): Flow<ViewingPolicyEntity?>

    @Query("SELECT * FROM viewing_policies WHERE id = 1 LIMIT 1")
    suspend fun getPolicy(): ViewingPolicyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(policy: ViewingPolicyEntity)
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites WHERE viewerId = :viewerId ORDER BY createdAt DESC")
    suspend fun getByViewer(viewerId: Long): List<FavoriteEntity>

    @Query("SELECT * FROM favorites")
    suspend fun getAll(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteEntity): Long

    @Query("DELETE FROM favorites WHERE viewerId = :viewerId AND contentType = :type AND contentId = :contentId")
    suspend fun remove(viewerId: Long, type: String, contentId: Long)

    @Query("DELETE FROM favorites")
    suspend fun deleteAll()
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history WHERE viewerId = :viewerId ORDER BY updatedAt DESC")
    suspend fun getByViewer(viewerId: Long): List<WatchHistoryEntity>

    @Query("SELECT * FROM watch_history ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history")
    suspend fun getAll(): List<WatchHistoryEntity>

    @Query("SELECT * FROM watch_history WHERE viewerId = :viewerId AND contentType = :type AND contentId = :contentId LIMIT 1")
    suspend fun find(viewerId: Long, type: String, contentId: Long): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(history: WatchHistoryEntity): Long

    @Query("DELETE FROM watch_history")
    suspend fun deleteAll()
}

@Dao
interface StatisticsDao {
    @Query("SELECT * FROM statistics ORDER BY dateKey DESC")
    fun observeAll(): Flow<List<StatisticsEntity>>

    @Query("SELECT * FROM statistics ORDER BY dateKey DESC")
    suspend fun getAll(): List<StatisticsEntity>

    @Query("SELECT * FROM statistics WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getByDate(dateKey: String): StatisticsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: StatisticsEntity)

    @Query("DELETE FROM statistics")
    suspend fun deleteAll()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY createdAt DESC")
    suspend fun getAll(): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActivityLogEntity): Long

    @Query("DELETE FROM activity_logs")
    suspend fun deleteAll()
}

@Dao
interface SubscriptionCodeDao {
    @Query("SELECT * FROM subscription_codes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SubscriptionCodeEntity>>

    @Query("SELECT * FROM subscription_codes ORDER BY createdAt DESC")
    suspend fun getAll(): List<SubscriptionCodeEntity>

    @Query("SELECT * FROM subscription_codes WHERE UPPER(code) = UPPER(:code) LIMIT 1")
    suspend fun getByCode(code: String): SubscriptionCodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SubscriptionCodeEntity): Long

    @Update
    suspend fun update(item: SubscriptionCodeEntity)

    @Delete
    suspend fun delete(item: SubscriptionCodeEntity)

    @Query("DELETE FROM subscription_codes")
    suspend fun deleteAll()
}

@Dao
interface ViewerBehaviorDao {
    @Query("SELECT * FROM viewer_behavior_events ORDER BY createdAt DESC LIMIT 500")
    fun observeAll(): Flow<List<ViewerBehaviorEventEntity>>

    @Query("SELECT * FROM viewer_behavior_events WHERE viewerId = :viewerId ORDER BY createdAt DESC LIMIT 200")
    fun observeForViewer(viewerId: Long): Flow<List<ViewerBehaviorEventEntity>>

    @Query("SELECT * FROM viewer_behavior_events ORDER BY createdAt DESC")
    suspend fun getAll(): List<ViewerBehaviorEventEntity>

    @Query("SELECT * FROM viewer_behavior_events WHERE viewerId = :viewerId ORDER BY createdAt DESC LIMIT 200")
    suspend fun getForViewer(viewerId: Long): List<ViewerBehaviorEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: ViewerBehaviorEventEntity): Long

    @Query("DELETE FROM viewer_behavior_events")
    suspend fun deleteAll()
}
