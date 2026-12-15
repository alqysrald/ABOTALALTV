package com.abotalaltv.viewer.model

import kotlinx.serialization.Serializable

@Serializable
data class LoungeIdentityConfig(
    val loungeName: String = "ABOTALAL TV",
    val subtitle: String = "الاستراحة الترفيهية المحلية فائقة الجودة",
    val logoPath: String = "",
    val backgroundImagePath: String = "",
    val heroBannerPath: String = "",
    val primaryColorHex: String = "#1E56D9",
    val secondaryColorHex: String = "#D4AF37",
    val accentRedHex: String = "#DC2626",
    val backgroundColorHex: String = "#050B18",
    val welcomePhrase: String = "أهلاً بكم في استراحة ABOTALAL TV",
    val aboutText: String = "منصة ترفيهية محلية متكاملة عبر شبكة Wi-Fi",
    val contactInfo: String = "",
    val cardStyle: String = "CINEMA",
    val homeFeaturedMode: String = "ALL_RECENT"
)

@Serializable
data class OccasionThemeConfig(
    val activeOccasionName: String = "رمضان المبارك",
    val enabled: Boolean = false,
    val ramadanAtmosphere: Boolean = true,
    val lanternsEnabled: Boolean = true,
    val crescentMoon: Boolean = true,
    val greetingText: String = "",
    val ramadanPrimaryHex: String = "#1B4332",
    val ramadanGoldHex: String = "#E9C46A"
)

@Serializable
data class EpisodeDisplayConfig(
    val layoutMode: String = "HORIZONTAL", // HORIZONTAL, VERTICAL, GRID
    val columnsCount: Int = 3,
    val columnWidthPx: Int = 210,
    val cardSize: String = "MEDIUM", // SMALL, MEDIUM, LARGE
    val spacingPx: Int = 12
)

@Serializable
data class HeroSliderConfig(
    val mode: String = "HYBRID", // AUTO_NEW, MANUAL, HYBRID
    val autoSlideSec: Int = 5,
    val maxAutoSlides: Int = 5
)

@Serializable
data class LoungeIconConfig(
    val sizePx: Int = 46,
    val cornerRadiusPx: Int = 14,
    val borderWidthPx: Int = 1,
    val borderColorHex: String = "#F5C451",
    val bgColorHex: String = "#0B46C4"
)

@Serializable
data class ViewerSummaryDto(
    val id: Long = 0,
    val sessionToken: String = "",
    val displayName: String = "مشاهد",
    val subscriptionType: String = "FREE",
    val isAllowed: Boolean = true,
    val isBlocked: Boolean = false,
    val isChatBlocked: Boolean = false,
    val phoneNumber: String = "",
    val expiresAt: Long = 0L,
    val activatedCode: String = "",
    val hasActivePaidSubscription: Boolean = false,
    val totalWatchSeconds: Long = 0L,
    val canDownloadApps: Boolean = true,
    val canDownloadBooks: Boolean = true,
    val approvalStatus: String = "APPROVED"
)

@Serializable
data class CategoryDto(
    val id: Long = 0,
    val slug: String = "",
    val title: String = "",
    val sectionType: String = "",
    val iconKey: String = "tv",
    val customIconPath: String = "",
    val iconSizeDp: Int = 44,
    val iconRadiusDp: Int = 12,
    val iconBorderWidthDp: Int = 1,
    val iconBorderColorHex: String = "#FFFFFF",
    val iconBgColorHex: String = "",
    val description: String = "",
    val sortOrder: Int = 0,
    val isVisible: Boolean = true,
    val isEnabled: Boolean = true,
    val accessType: String = "FREE"
)

@Serializable
data class SeriesDto(
    val id: Long = 0,
    val categoryId: Long = 0,
    val title: String = "",
    val description: String = "",
    val authors: String = "",
    val genre: String = "",
    val country: String = "",
    val language: String = "",
    val releaseYear: Int = 2026,
    val rating: Float = 0f,
    val posterPath: String = "",
    val coverPath: String = "",
    val seasonsCount: Int = 1,
    val accessType: String = "FREE",
    val subCategory: String = "",
    val translationType: String = "أصلي",
    val isNew: Boolean = false
)

@Serializable
data class SeasonDto(
    val id: Long = 0,
    val seriesId: Long = 0,
    val seasonNumber: Int = 1,
    val title: String = ""
)

@Serializable
data class EpisodeDto(
    val id: Long = 0,
    val seriesId: Long = 0,
    val seasonId: Long = 0,
    val episodeNumber: Int = 1,
    val title: String = "",
    val description: String = "",
    val thumbnailPath: String = "",
    val videoPath: String = "",
    val subtitlePath: String = "",
    val durationSec: Long = 0,
    val qualityLabel: String = "1080p",
    val accessType: String = "FREE",
    val viewCount: Long = 0,
    val sourceType: String = "LOCAL",
    val videoUrl: String = ""
)

@Serializable
data class RecentEpisodeDto(
    val episode: EpisodeDto,
    val seriesTitle: String = "",
    val seriesPosterPath: String = "",
    val seriesSubCategory: String = "",
    val translationType: String = ""
)

@Serializable
data class MovieDto(
    val id: Long = 0,
    val categoryId: Long = 0,
    val title: String = "",
    val description: String = "",
    val director: String = "",
    val cast: String = "",
    val genre: String = "",
    val releaseYear: Int = 2026,
    val durationMin: Int = 0,
    val rating: Float = 0f,
    val posterPath: String = "",
    val coverPath: String = "",
    val videoPath: String = "",
    val subtitlePath: String = "",
    val qualityLabel: String = "1080p",
    val accessType: String = "FREE",
    val subCategory: String = "",
    val translationType: String = "أصلي",
    val isNew: Boolean = false,
    val sourceType: String = "LOCAL",
    val videoUrl: String = ""
)

@Serializable
data class ProgramDto(
    val id: Long = 0,
    val categoryId: Long = 0,
    val title: String = "",
    val description: String = "",
    val hostOrParticipants: String = "",
    val genre: String = "",
    val releaseYear: Int = 2026,
    val durationMin: Int = 0,
    val posterPath: String = "",
    val videoPath: String = "",
    val qualityLabel: String = "1080p",
    val accessType: String = "FREE",
    val isNew: Boolean = false,
    val sourceType: String = "LOCAL",
    val videoUrl: String = ""
)

@Serializable
data class LiveChannelDto(
    val id: Long = 0,
    val categoryId: Long = 0,
    val name: String = "",
    val description: String = "",
    val streamUrl: String = "",
    val sourceType: String = "HLS",
    val logoPath: String = "",
    val isStreamingEnabled: Boolean = false,
    val accessType: String = "FREE",
    val categoryGroup: String = "عامة",
    val qualityLabel: String = "HD"
)

@Serializable
data class AudioFileDto(
    val id: Long = 0,
    val categoryId: Long = 0,
    val title: String = "",
    val artistOrReciter: String = "",
    val albumOrSurah: String = "",
    val description: String = "",
    val coverPath: String = "",
    val audioPath: String = "",
    val durationSec: Long = 0,
    val accessType: String = "FREE",
    val sourceType: String = "LOCAL",
    val audioUrl: String = ""
)

@Serializable
data class BookDto(
    val id: Long = 0,
    val categoryId: Long = 0,
    val title: String = "",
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
    val downloadCount: Long = 0
)

@Serializable
data class AndroidAppDto(
    val id: Long = 0,
    val categoryId: Long = 0,
    val name: String = "",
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
    val accessType: String = "FREE",
    val downloadCount: Long = 0
)

@Serializable
data class HeroSlideDto(
    val id: Long = 0,
    val slideType: String = "CONTENT",
    val contentType: String = "",
    val contentId: Long = 0,
    val title: String = "",
    val subtitle: String = "",
    val badgeText: String = "",
    val imagePath: String = "",
    val buttonText: String = "مشاهدة الآن",
    val actionUrl: String = ""
)

@Serializable
data class PosterDto(
    val id: Long = 0,
    val title: String = "",
    val subtitle: String = "",
    val imagePath: String = "",
    val targetType: String = "BANNER",
    val targetId: Long = 0,
    val actionUrl: String = ""
)

@Serializable
data class NotificationDto(
    val id: Long = 0,
    val type: String = "ANNOUNCEMENT",
    val title: String = "",
    val body: String = "",
    val targetCategoryId: Long? = null,
    val targetContentType: String = "",
    val targetContentId: Long = 0,
    val accentColorHex: String = "#1E56D9",
    val displayDurationSec: Int = 8,
    val createdAt: Long = 0
)

@Serializable
data class MessageDto(
    val id: Long = 0,
    val viewerId: Long = 0,
    val senderType: String = "VIEWER",
    val senderName: String = "",
    val body: String = "",
    val isBroadcast: Boolean = false,
    val createdAt: Long = 0
)

@Serializable
data class FavoriteDto(
    val id: Long = 0,
    val viewerId: Long = 0,
    val contentType: String = "",
    val contentId: Long = 0
)

@Serializable
data class WatchHistoryDto(
    val id: Long = 0,
    val viewerId: Long = 0,
    val contentType: String = "",
    val contentId: Long = 0,
    val contentTitle: String = "",
    val positionSec: Long = 0,
    val durationSec: Long = 0,
    val completed: Boolean = false,
    val updatedAt: Long = 0
)

@Serializable
data class BootstrapResponse(
    val viewer: ViewerSummaryDto,
    val identity: LoungeIdentityConfig = LoungeIdentityConfig(),
    val occasion: OccasionThemeConfig = OccasionThemeConfig(),
    val chatEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val policyMode: String = "FREE",
    val banners: List<PosterDto> = emptyList(),
    val heroSlides: List<HeroSlideDto> = emptyList(),
    val sliderConfig: HeroSliderConfig = HeroSliderConfig(),
    val episodeDisplay: EpisodeDisplayConfig = EpisodeDisplayConfig(),
    val iconConfig: LoungeIconConfig = LoungeIconConfig(),
    val categories: List<CategoryDto> = emptyList(),
    val activeNotifications: List<NotificationDto> = emptyList()
)

@Serializable
data class CatalogResponse(
    val categories: List<CategoryDto> = emptyList(),
    val series: List<SeriesDto> = emptyList(),
    val recentEpisodes: List<RecentEpisodeDto> = emptyList(),
    val latestSeries: SeriesDto? = null,
    val newEpisodesEnabled: Boolean = true,
    val movies: List<MovieDto> = emptyList(),
    val programs: List<ProgramDto> = emptyList(),
    val liveChannels: List<LiveChannelDto> = emptyList(),
    val audioFiles: List<AudioFileDto> = emptyList(),
    val books: List<BookDto> = emptyList(),
    val androidApps: List<AndroidAppDto> = emptyList(),
    val favorites: List<FavoriteDto> = emptyList(),
    val watchHistory: List<WatchHistoryDto> = emptyList()
)

@Serializable
data class SeriesDetailsResponse(
    val series: SeriesDto,
    val seasons: List<SeasonDto> = emptyList(),
    val episodes: List<EpisodeDto> = emptyList()
)

@Serializable
data class SearchResponse(
    val total: Int = 0,
    val series: List<SeriesDto> = emptyList(),
    val episodes: List<RecentEpisodeDto> = emptyList(),
    val movies: List<MovieDto> = emptyList(),
    val programs: List<ProgramDto> = emptyList(),
    val liveChannels: List<LiveChannelDto> = emptyList(),
    val audioFiles: List<AudioFileDto> = emptyList(),
    val books: List<BookDto> = emptyList(),
    val androidApps: List<AndroidAppDto> = emptyList()
)

@Serializable
data class ServerPingResponse(
    val app: String = "",
    val loungeName: String = "ABOTALAL TV",
    val subtitle: String = "",
    val ip: String = "",
    val port: Int = 8080,
    val loungeUrl: String = ""
)

@Serializable
data class RedeemCodeResponse(
    val ok: Boolean = false,
    val message: String = "",
    val viewer: ViewerSummaryDto? = null
)

@Serializable
data class StreamCheckResponse(
    val allowed: Boolean = false,
    val reason: String = "",
    val requiresCode: Boolean = false
)

@Serializable
data class ViewerRegisterRequest(
    val sessionToken: String = "",
    val displayName: String,
    val phoneNumber: String,
    val password: String
)

@Serializable
data class ViewerLoginRequest(
    val sessionToken: String = "",
    val phoneNumber: String,
    val password: String
)

@Serializable
data class RedeemCodeRequest(
    val sessionToken: String,
    val code: String
)

@Serializable
data class FavoriteToggleRequest(
    val sessionToken: String,
    val contentType: String,
    val contentId: Long
)

@Serializable
data class ChatSendRequest(
    val sessionToken: String,
    val body: String
)

@Serializable
data class ViewerHeartbeatRequest(
    val sessionToken: String,
    val playbackState: String = "BROWSING",
    val contentType: String = "",
    val contentId: Long = 0,
    val contentTitle: String = "",
    val positionSec: Long = 0,
    val durationSec: Long = 0,
    val elapsedWatchSec: Long = 0
)

@Serializable
data class ViewerBehaviorRequest(
    val sessionToken: String,
    val eventType: String,
    val categoryId: Long = 0,
    val categoryTitle: String = "",
    val contentType: String = "",
    val contentId: Long = 0,
    val contentTitle: String = "",
    val subCategory: String = "",
    val queryText: String = "",
    val durationSec: Long = 0
)

@Serializable
data class WsEnvelope(
    val type: String = "",
    val payloadJson: String = ""
)

data class PlayableItem(
    val title: String,
    val contentType: String,
    val contentId: Long,
    val streamUrl: String,
    val subtitleUrl: String = "",
    val sourceType: String = "LOCAL",
    val isAudio: Boolean = false,
    val nextEpisode: PlayableItem? = null
)
