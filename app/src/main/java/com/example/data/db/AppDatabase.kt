package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CategoryEntity::class,
        SeriesEntity::class,
        SeasonEntity::class,
        EpisodeEntity::class,
        MovieEntity::class,
        ProgramEntity::class,
        LiveChannelEntity::class,
        AudioFileEntity::class,
        BookEntity::class,
        AndroidAppEntity::class,
        PosterEntity::class,
        MediaFileEntity::class,
        ViewerEntity::class,
        ViewerSessionEntity::class,
        MessageEntity::class,
        NotificationEntity::class,
        SettingsEntity::class,
        ViewingPolicyEntity::class,
        FavoriteEntity::class,
        WatchHistoryEntity::class,
        StatisticsEntity::class,
        ActivityLogEntity::class,
        HeroSlideEntity::class,
        SubscriptionCodeEntity::class,
        ViewerBehaviorEventEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun seriesDao(): SeriesDao
    abstract fun seasonDao(): SeasonDao
    abstract fun episodeDao(): EpisodeDao
    abstract fun movieDao(): MovieDao
    abstract fun programDao(): ProgramDao
    abstract fun liveChannelDao(): LiveChannelDao
    abstract fun audioFileDao(): AudioFileDao
    abstract fun bookDao(): BookDao
    abstract fun androidAppDao(): AndroidAppDao
    abstract fun posterDao(): PosterDao
    abstract fun mediaFileDao(): MediaFileDao
    abstract fun viewerDao(): ViewerDao
    abstract fun viewerSessionDao(): ViewerSessionDao
    abstract fun messageDao(): MessageDao
    abstract fun notificationDao(): NotificationDao
    abstract fun settingsDao(): SettingsDao
    abstract fun viewingPolicyDao(): ViewingPolicyDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun statisticsDao(): StatisticsDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun heroSlideDao(): HeroSlideDao
    abstract fun subscriptionCodeDao(): SubscriptionCodeDao
    abstract fun viewerBehaviorDao(): ViewerBehaviorDao

    companion object {
        // Explicit non-destructive migration preserving all existing user settings and media
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN displayStyle TEXT NOT NULL DEFAULT 'GRID'")
                db.execSQL("ALTER TABLE categories ADD COLUMN subCategoriesJson TEXT NOT NULL DEFAULT '[]'")

                db.execSQL("ALTER TABLE series ADD COLUMN subCategory TEXT NOT NULL DEFAULT 'العربية'")
                db.execSQL("ALTER TABLE series ADD COLUMN translationType TEXT NOT NULL DEFAULT 'أصلي'")
                db.execSQL("ALTER TABLE series ADD COLUMN isNew INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE series ADD COLUMN episodeDurationMin INTEGER NOT NULL DEFAULT 45")
                db.execSQL("ALTER TABLE series ADD COLUMN firstAirDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE series ADD COLUMN genresJson TEXT NOT NULL DEFAULT '[]'")

                db.execSQL("ALTER TABLE episodes ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'LOCAL'")
                db.execSQL("ALTER TABLE episodes ADD COLUMN videoUrl TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE movies ADD COLUMN subCategory TEXT NOT NULL DEFAULT 'العربية'")
                db.execSQL("ALTER TABLE movies ADD COLUMN translationType TEXT NOT NULL DEFAULT 'أصلي'")
                db.execSQL("ALTER TABLE movies ADD COLUMN isNew INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE movies ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'LOCAL'")
                db.execSQL("ALTER TABLE movies ADD COLUMN videoUrl TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE programs ADD COLUMN isNew INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE programs ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'LOCAL'")
                db.execSQL("ALTER TABLE programs ADD COLUMN videoUrl TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE live_channels ADD COLUMN categoryGroup TEXT NOT NULL DEFAULT 'عامة'")
                db.execSQL("ALTER TABLE live_channels ADD COLUMN qualityLabel TEXT NOT NULL DEFAULT 'HD'")

                db.execSQL("ALTER TABLE audio_files ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'LOCAL'")
                db.execSQL("ALTER TABLE audio_files ADD COLUMN audioUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN customIconPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE categories ADD COLUMN iconSizeDp INTEGER NOT NULL DEFAULT 44")
                db.execSQL("ALTER TABLE categories ADD COLUMN iconRadiusDp INTEGER NOT NULL DEFAULT 12")
                db.execSQL("ALTER TABLE categories ADD COLUMN iconBorderWidthDp INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE categories ADD COLUMN iconBorderColorHex TEXT NOT NULL DEFAULT '#FFFFFF'")
                db.execSQL("ALTER TABLE categories ADD COLUMN iconBgColorHex TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE android_apps ADD COLUMN versionCode INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE android_apps ADD COLUMN subCategory TEXT NOT NULL DEFAULT 'تطبيقات متنوعه'")
                db.execSQL("ALTER TABLE android_apps ADD COLUMN screenshotsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE android_apps ADD COLUMN changelog TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE android_apps ADD COLUMN hasUpdate INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE android_apps ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE viewers ADD COLUMN phoneNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE viewers ADD COLUMN passwordHash TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE viewers ADD COLUMN passwordSalt TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE viewers ADD COLUMN activatedCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE viewers ADD COLUMN canDownloadApps INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE viewers ADD COLUMN canDownloadBooks INTEGER NOT NULL DEFAULT 1")

                db.execSQL("ALTER TABLE notifications ADD COLUMN targetContentType TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE notifications ADD COLUMN targetContentId INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hero_slides` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `slideType` TEXT NOT NULL DEFAULT 'CONTENT',
                        `contentType` TEXT NOT NULL DEFAULT '',
                        `contentId` INTEGER NOT NULL DEFAULT 0,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL DEFAULT '',
                        `badgeText` TEXT NOT NULL DEFAULT '',
                        `imagePath` TEXT NOT NULL DEFAULT '',
                        `buttonText` TEXT NOT NULL DEFAULT 'مشاهدة الآن',
                        `actionUrl` TEXT NOT NULL DEFAULT '',
                        `isActive` INTEGER NOT NULL DEFAULT 1,
                        `sortOrder` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hero_slides_isActive` ON `hero_slides` (`isActive`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hero_slides_sortOrder` ON `hero_slides` (`sortOrder`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subscription_codes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `code` TEXT NOT NULL,
                        `label` TEXT NOT NULL DEFAULT 'بطاقة اشتراك',
                        `durationMinutes` INTEGER NOT NULL DEFAULT 1440,
                        `maxUses` INTEGER NOT NULL DEFAULT 1,
                        `usedCount` INTEGER NOT NULL DEFAULT 0,
                        `isActive` INTEGER NOT NULL DEFAULT 1,
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        `expiresAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_subscription_codes_code` ON `subscription_codes` (`code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_codes_isActive` ON `subscription_codes` (`isActive`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE viewers ADD COLUMN approvalStatus TEXT NOT NULL DEFAULT 'APPROVED'")
                db.execSQL("ALTER TABLE viewers ADD COLUMN requestedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `viewer_behavior_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `viewerId` INTEGER NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `categoryId` INTEGER NOT NULL DEFAULT 0,
                        `categoryTitle` TEXT NOT NULL DEFAULT '',
                        `contentType` TEXT NOT NULL DEFAULT '',
                        `contentId` INTEGER NOT NULL DEFAULT 0,
                        `contentTitle` TEXT NOT NULL DEFAULT '',
                        `subCategory` TEXT NOT NULL DEFAULT '',
                        `queryText` TEXT NOT NULL DEFAULT '',
                        `durationSec` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_viewer_behavior_events_viewerId` ON `viewer_behavior_events` (`viewerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_viewer_behavior_events_eventType` ON `viewer_behavior_events` (`eventType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_viewer_behavior_events_createdAt` ON `viewer_behavior_events` (`createdAt`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE series ADD COLUMN youtubePlaylistUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE series ADD COLUMN playlistAutoSyncEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE series ADD COLUMN playlistLastSyncAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE series ADD COLUMN downloadEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE series ADD COLUMN downloadAccessType TEXT NOT NULL DEFAULT 'INHERIT'")

                db.execSQL("ALTER TABLE episodes ADD COLUMN youtubeVideoId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE episodes ADD COLUMN downloadEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE episodes ADD COLUMN downloadAccessType TEXT NOT NULL DEFAULT 'INHERIT'")

                db.execSQL("ALTER TABLE movies ADD COLUMN downloadEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE movies ADD COLUMN downloadAccessType TEXT NOT NULL DEFAULT 'INHERIT'")

                db.execSQL("ALTER TABLE programs ADD COLUMN downloadEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE programs ADD COLUMN downloadAccessType TEXT NOT NULL DEFAULT 'INHERIT'")

                db.execSQL("ALTER TABLE audio_files ADD COLUMN downloadEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE audio_files ADD COLUMN downloadAccessType TEXT NOT NULL DEFAULT 'INHERIT'")

                db.execSQL("ALTER TABLE books ADD COLUMN downloadEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE books ADD COLUMN downloadAccessType TEXT NOT NULL DEFAULT 'INHERIT'")

                db.execSQL("ALTER TABLE android_apps ADD COLUMN downloadEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE android_apps ADD COLUMN downloadAccessType TEXT NOT NULL DEFAULT 'INHERIT'")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "abotalal_tv.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
