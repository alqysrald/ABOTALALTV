package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "categories",
    indices = [Index("slug", unique = true), Index("sortOrder")]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slug: String,
    val title: String,
    val sectionType: String, // SERIES, MOVIES, PROGRAMS, LIVE, AUDIO, BOOKS, APPS, EPISODES
    val iconKey: String,
    val description: String = "",
    val sortOrder: Int = 0,
    val isVisible: Boolean = true,
    val isEnabled: Boolean = true,
    val accessType: String = "FREE", // FREE, PAID
    val displayStyle: String = "GRID", // GRID, CAROUSEL, LIST, WIDE
    val subCategoriesJson: String = "[]",
    val customIconPath: String = "",
    val iconSizeDp: Int = 44,
    val iconRadiusDp: Int = 12,
    val iconBorderWidthDp: Int = 1,
    val iconBorderColorHex: String = "#FFFFFF",
    val iconBgColorHex: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "series",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("isVisible"), Index("sortOrder")]
)
data class SeriesEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val title: String,
    val originalTitle: String = "",
    val description: String = "",
    val authors: String = "",
    val director: String = "",
    val castMembers: String = "",
    val rating: Float = 0f,
    val releaseYear: Int = 2026,
    val language: String = "العربية",
    val country: String = "",
    val genre: String = "",
    val seasonsCount: Int = 1,
    val posterPath: String = "",
    val coverPath: String = "",
    val extraImagesJson: String = "[]",
    val status: String = "مستمر", // مستمر, مكتمل, متوقف
    val accessType: String = "FREE", // FREE, PAID
    val isVisible: Boolean = true,
    val sortOrder: Int = 0,
    val viewCount: Long = 0,
    val subCategory: String = "العربية", // اليمنية, العربية, التركية, الهندية, الأجنبية, التاريخية
    val translationType: String = "أصلي", // مترجم, مدبلج, أصلي
    val isNew: Boolean = true,
    val episodeDurationMin: Int = 45,
    val firstAirDate: String = "",
    val genresJson: String = "[]",
    val youtubePlaylistUrl: String = "",
    val playlistAutoSyncEnabled: Boolean = false,
    val playlistLastSyncAt: Long = 0L,
    val downloadEnabled: Boolean = true,
    val downloadAccessType: String = "INHERIT", // INHERIT, FREE, PAID, DISABLED
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "seasons",
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("seriesId"), Index("sortOrder")]
)
data class SeasonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seriesId: Long,
    val seasonNumber: Int = 1,
    val title: String,
    val description: String = "",
    val posterPath: String = "",
    val sortOrder: Int = 1,
    val isVisible: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "episodes",
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SeasonEntity::class,
            parentColumns = ["id"],
            childColumns = ["seasonId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("seriesId"), Index("seasonId"), Index("episodeNumber")]
)
data class EpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seriesId: Long,
    val seasonId: Long,
    val episodeNumber: Int = 1,
    val title: String,
    val description: String = "",
    val thumbnailPath: String = "",
    val videoPath: String = "",
    val subtitlePath: String = "",
    val durationSec: Long = 0,
    val fileSizeBytes: Long = 0,
    val qualityLabel: String = "1080p",
    val status: String = "ACTIVE", // ACTIVE, HIDDEN
    val accessType: String = "FREE", // FREE, PAID
    val viewCount: Long = 0,
    val sourceType: String = "LOCAL", // LOCAL, URL, YOUTUBE, HLS, DASH, RTSP
    val videoUrl: String = "",
    val youtubeVideoId: String = "",
    val downloadEnabled: Boolean = true,
    val downloadAccessType: String = "INHERIT", // INHERIT, FREE, PAID, DISABLED
    val addedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "movies",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("isVisible"), Index("sortOrder")]
)
data class MovieEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val title: String,
    val originalTitle: String = "",
    val description: String = "",
    val posterPath: String = "",
    val coverPath: String = "",
    val releaseYear: Int = 2026,
    val language: String = "العربية",
    val country: String = "",
    val genre: String = "",
    val durationMin: Int = 0,
    val rating: Float = 0f,
    val director: String = "",
    val castMembers: String = "",
    val videoPath: String = "",
    val subtitlePath: String = "",
    val fileSizeBytes: Long = 0,
    val qualityLabel: String = "1080p",
    val accessType: String = "FREE",
    val isVisible: Boolean = true,
    val sortOrder: Int = 0,
    val viewCount: Long = 0,
    val subCategory: String = "العربية", // العربية, الهندية, التركية, الأجنبية, التاريخية, الوثائقية
    val translationType: String = "أصلي", // مترجم, مدبلج, أصلي
    val isNew: Boolean = true,
    val sourceType: String = "LOCAL", // LOCAL, URL, YOUTUBE, HLS, DASH
    val videoUrl: String = "",
    val downloadEnabled: Boolean = true,
    val downloadAccessType: String = "INHERIT", // INHERIT, FREE, PAID, DISABLED
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "programs",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("isVisible"), Index("sortOrder")]
)
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val title: String,
    val description: String = "",
    val hostOrParticipants: String = "",
    val genre: String = "",
    val releaseYear: Int = 2026,
    val durationMin: Int = 0,
    val posterPath: String = "",
    val videoPath: String = "",
    val fileSizeBytes: Long = 0,
    val qualityLabel: String = "1080p",
    val accessType: String = "FREE",
    val isVisible: Boolean = true,
    val sortOrder: Int = 0,
    val viewCount: Long = 0,
    val isNew: Boolean = true,
    val sourceType: String = "LOCAL", // LOCAL, URL, YOUTUBE, HLS, DASH
    val videoUrl: String = "",
    val downloadEnabled: Boolean = true,
    val downloadAccessType: String = "INHERIT", // INHERIT, FREE, PAID, DISABLED
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "live_channels",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("isActive"), Index("sortOrder")]
)
data class LiveChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val description: String = "",
    val streamUrl: String,
    val sourceType: String = "HLS", // HLS, MP4, HTTP_TS, RTSP, DASH, YOUTUBE, AUDIO_STREAM
    val logoPath: String = "",
    val isActive: Boolean = true,
    val isStreamingEnabled: Boolean = false,
    val accessType: String = "FREE",
    val sortOrder: Int = 0,
    val viewCount: Long = 0,
    val lastCheckStatus: String = "لم يتم الفحص",
    val lastCheckedAt: Long = 0,
    val categoryGroup: String = "عامة",
    val qualityLabel: String = "HD",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "audio_files",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("isVisible"), Index("sortOrder")]
)
data class AudioFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val title: String,
    val artistOrReciter: String = "",
    val albumOrSurah: String = "",
    val description: String = "",
    val coverPath: String = "",
    val audioPath: String = "",
    val durationSec: Long = 0,
    val fileSizeBytes: Long = 0,
    val accessType: String = "FREE",
    val isVisible: Boolean = true,
    val sortOrder: Int = 0,
    val playCount: Long = 0,
    val sourceType: String = "LOCAL", // LOCAL, URL, YOUTUBE
    val audioUrl: String = "",
    val downloadEnabled: Boolean = true,
    val downloadAccessType: String = "INHERIT", // INHERIT, FREE, PAID, DISABLED
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "books",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("isVisible"), Index("sortOrder")]
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val title: String,
    val author: String = "",
    val publisher: String = "",
    val releaseYear: Int = 2026,
    val pagesCount: Int = 0,
    val description: String = "",
    val coverPath: String = "",
    val filePath: String = "",
    val fileFormat: String = "PDF",
    val fileSizeBytes: Long = 0,
    val accessType: String = "FREE",
    val isVisible: Boolean = true,
    val sortOrder: Int = 0,
    val downloadCount: Long = 0,
    val downloadEnabled: Boolean = true,
    val downloadAccessType: String = "INHERIT", // INHERIT, FREE, PAID, DISABLED
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "android_apps",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("isVisible"), Index("sortOrder")]
)
data class AndroidAppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val packageName: String = "",
    val versionName: String = "1.0",
    val versionCode: Int = 1,
    val subCategory: String = "تطبيقات متنوعه",
    val developer: String = "",
    val description: String = "",
    val iconPath: String = "",
    val filePath: String = "",
    val fileSizeBytes: Long = 0,
    val screenshotsJson: String = "[]",
    val changelog: String = "",
    val hasUpdate: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val accessType: String = "FREE",
    val isVisible: Boolean = true,
    val sortOrder: Int = 0,
    val downloadCount: Long = 0,
    val downloadEnabled: Boolean = true,
    val downloadAccessType: String = "INHERIT", // INHERIT, FREE, PAID, DISABLED
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "hero_slides",
    indices = [Index("isActive"), Index("sortOrder")]
)
data class HeroSlideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slideType: String = "CONTENT", // CONTENT, AD
    val contentType: String = "", // SERIES, MOVIE, PROGRAM, LIVE, APP, BOOK
    val contentId: Long = 0,
    val title: String,
    val subtitle: String = "",
    val badgeText: String = "",
    val imagePath: String = "",
    val buttonText: String = "مشاهدة الآن",
    val actionUrl: String = "",
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "posters",
    indices = [Index("targetType"), Index("isActive"), Index("sortOrder")]
)
data class PosterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subtitle: String = "",
    val imagePath: String,
    val targetType: String = "BANNER", // HERO, BANNER, PROMO, LOGO, BACKGROUND
    val targetId: Long = 0,
    val actionUrl: String = "",
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "media_files",
    indices = [Index("relativePath", unique = true), Index("mediaType"), Index("folderPath")]
)
data class MediaFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val relativePath: String,
    val folderPath: String,
    val mimeType: String,
    val mediaType: String, // VIDEO, IMAGE, AUDIO, PDF, APK, SUBTITLE, OTHER
    val sizeBytes: Long = 0,
    val sourceUri: String = "",
    val linkedContentType: String = "",
    val linkedContentId: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)
