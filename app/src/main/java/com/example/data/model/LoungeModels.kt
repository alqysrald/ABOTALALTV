package com.example.data.model

import com.example.data.db.*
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
    val aboutText: String = "منصة ترفيهية محلية متكاملة عبر شبكة Wi-Fi بجودة عالية وبدون إنترنت خارجي.",
    val contactInfo: String = "",
    val cardStyle: String = "CINEMA", // CINEMA, COMPACT, POSTER_WIDE
    val homeFeaturedMode: String = "ALL_RECENT" // ALL_RECENT, SERIES_FIRST, MOVIES_FIRST, LIVE_FIRST
)

@Serializable
data class OccasionThemeConfig(
    val activeOccasionName: String = "رمضان المبارك",
    val enabled: Boolean = false,
    val ramadanAtmosphere: Boolean = true,
    val lanternsEnabled: Boolean = true,
    val ramadanLighting: Boolean = true,
    val crescentMoon: Boolean = true,
    val islamicPatterns: Boolean = true,
    val ramadanBackdrop: Boolean = true,
    val visualEffects: Boolean = true,
    val greetingText: String = "رمضان كريم ومبارك عليكم الشهر — مشاهدة ممتعة في استراحة ABOTALAL TV",
    val ramadanColorsEnabled: Boolean = true,
    val ramadanPrimaryHex: String = "#1B4332",
    val ramadanGoldHex: String = "#E9C46A",
    val ambientAudioPath: String = "",
    val ambientAudioEnabled: Boolean = false,
    val startDateMillis: Long = 0L,
    val endDateMillis: Long = 0L
)

@Serializable
data class ServerSettingsConfig(
    val httpPort: Int = 8080,
    val autoStartOnLaunch: Boolean = false,
    val maxUploadSizeMb: Int = 2048,
    val defaultStreamQuality: String = "أصلية (Direct Play)",
    val bufferSizeKb: Int = 256,
    val chatEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val requireSessionTracking: Boolean = true,
    val wakeLockEnabled: Boolean = true,
    val customHostIp: String = "",
    val customLoungeAlias: String = "",
    val autoNotifyOnNewContent: Boolean = true,
    val newEpisodesSectionEnabled: Boolean = true,
    val newEpisodesMaxCount: Int = 24,
    val includePortInUrl: Boolean = true,
    val downloadsGlobalEnabled: Boolean = true,
    val downloadsDefaultMode: String = "FREE" // FREE, PAID, DISABLED
)

@Serializable
data class FallbackImagesConfig(
    val globalFallbackPath: String = "",
    val defaultSeriesPosterPath: String = "",
    val defaultMoviePosterPath: String = "",
    val defaultEpisodeThumbPath: String = "",
    val defaultProgramPosterPath: String = "",
    val defaultLiveLogoPath: String = "",
    val defaultAudioCoverPath: String = "",
    val defaultBookCoverPath: String = "",
    val defaultAppIconPath: String = ""
)

@Serializable
data class StudioScheduleItem(
    val id: String = "",
    val title: String = "",
    val sourceType: String = "LOCAL_VIDEO", // SCREEN, URL, LOCAL_VIDEO, AUDIO
    val sourceUrl: String = "",
    val localPath: String = "",
    val durationSec: Int = 0, // 0 = play full / stay until manual next
    val enabled: Boolean = true
)

@Serializable
data class LiveStudioOverlayConfig(
    val studioChannelId: Long = 0L,
    val studioTitle: String = "بث استوديو ABOTALAL TV المباشر",
    val studioDescription: String = "بث مباشر فوري من الاستوديو مع شريط الأخبار والشعار",
    val activeSourceType: String = "SCREEN", // SCREEN, URL, LOCAL_VIDEO, AUDIO
    val activeSourceUrl: String = "",
    val activeSourceLocalPath: String = "",
    val isLiveOnAir: Boolean = false,
    val screenQuality: Int = 72,
    val screenFps: Int = 10,
    val screenMaxWidth: Int = 960,
    val showOverlaysOnStream: Boolean = true,
    // Ticker
    val tickerEnabled: Boolean = true,
    val tickerBadgeText: String = "عاجل",
    val tickerItems: List<String> = listOf(
        "مرحباً بكم في بث استوديو ABOTALAL TV المباشر",
        "تابعوا أحدث المسلسلات والأفلام والبطولات بجودة عالية عبر الشبكة المحلية"
    ),
    val tickerBgColorHex: String = "#0A1B4D",
    val tickerTextColorHex: String = "#FFFFFF",
    val tickerAccentColorHex: String = "#DC2626",
    val tickerSpeedPxPerSec: Int = 70,
    val tickerDirection: String = "RTL", // RTL (يمين ← يسار), LTR (يسار → يمين)
    val tickerPosition: String = "BOTTOM", // BOTTOM, TOP, FLOATING_BOTTOM
    val tickerFontSizeSp: Int = 14,
    val tickerFontWeight: String = "BOLD", // NORMAL, MEDIUM, BOLD
    // Logo
    val logoEnabled: Boolean = true,
    val logoPath: String = "",
    val logoPosition: String = "TOP_RIGHT", // TOP_RIGHT, TOP_LEFT, BOTTOM_RIGHT, BOTTOM_LEFT
    val logoSizeDp: Int = 56,
    val logoOpacity: Float = 0.92f,
    val logoCornerRadiusDp: Int = 12,
    val logoAnimation: String = "PULSE", // NONE, PULSE, FLOAT, ROTATE_SLOW, SHIMMER, BOUNCE, FADE_IN_OUT
    // Lower Third
    val lowerThirdEnabled: Boolean = false,
    val lowerThirdTitle: String = "ABOTALAL TV المباشر",
    val lowerThirdSubtitle: String = "تغطية خاصة ومباشرة الآن",
    // PIP / Overlay media
    val overlayMediaEnabled: Boolean = false,
    val overlayMediaType: String = "NONE", // NONE, IMAGE, VIDEO, AUDIO
    val overlayMediaPath: String = "",
    val overlayMediaVolume: Float = 0.7f,
    val overlayMediaPosition: String = "BOTTOM_LEFT", // TOP_RIGHT, TOP_LEFT, BOTTOM_RIGHT, BOTTOM_LEFT
    val overlayMediaSizeDp: Int = 120,
    // Schedule Queue
    val scheduleQueue: List<StudioScheduleItem> = emptyList(),
    val activeScheduleIndex: Int = -1,
    val scheduleAutoAdvance: Boolean = true,
    val scheduleLoopEnabled: Boolean = true,
    val studioRevision: Long = 0L
)

@Serializable
data class ViewerSectionControlConfig(
    val slug: String = "",
    val customTitle: String = "",
    val isVisibleOnHome: Boolean = true,
    val isVisibleInDirectory: Boolean = true,
    val homeItemLimit: Int = 10,
    val layoutStyle: String = "HORIZONTAL", // HORIZONTAL, GRID, VERTICAL
    val sortOrder: Int = 0
)

@Serializable
data class ViewerAppControlConfig(
    // Welcome Portal
    val portalWelcomeTitle: String = "أهلاً بكم في استراحة ABOTALAL TV",
    val portalWelcomeSubtitle: String = "منصة ترفيهية محلية فائقة الجودة عبر شبكة Wi-Fi",
    val showEnterLoungeBtn: Boolean = true,
    val enterLoungeBtnLabel: String = "الدخول إلى الاستراحة",
    val showLoginBtn: Boolean = true,
    val loginBtnLabel: String = "دخول المشتركين",
    val showRegisterBtn: Boolean = true,
    val registerBtnLabel: String = "الاشتراك في الاستراحة",
    val portalButtonOrder: List<String> = listOf("ENTER", "LOGIN", "REGISTER"),
    // Global UI Controls
    val showSearchButton: Boolean = true,
    val showNotificationsButton: Boolean = true,
    val showFavoritesButton: Boolean = true,
    val showDownloadButtons: Boolean = true,
    val showShareButtons: Boolean = true,
    val showHeroSliderOnHome: Boolean = true,
    val showCategoriesBarOnHome: Boolean = true,
    val showLiveBadgeOnHome: Boolean = true,
    val showRatingsOnCards: Boolean = true,
    val showBadgesOnCards: Boolean = true,
    val compactHomeCards: Boolean = false,
    // Permissions
    val allowGuestWatch: Boolean = true,
    val allowGuestDownload: Boolean = true,
    // Announcement Bar
    val showAnnouncementBar: Boolean = false,
    val announcementBarText: String = "",
    val announcementBarColorHex: String = "#DC2626",
    // Home Sections & Item Counts (Home ONLY, not inside category page)
    val defaultHomeItemsPerSection: Int = 10,
    val sections: List<ViewerSectionControlConfig> = emptyList(),
    val revision: Long = 0L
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
data class ServerRuntimeStatus(
    val isRunning: Boolean = false,
    val isStarting: Boolean = false,
    val localIp: String = "127.0.0.1",
    val port: Int = 8080,
    val loungeUrl: String = "http://127.0.0.1:8080",
    val wifiConnected: Boolean = false,
    val networkName: String = "غير متصل",
    val transferSpeedBytesPerSec: Long = 0L,
    val totalBytesServedSession: Long = 0L,
    val lastError: String? = null,
    val startedAtMillis: Long = 0L
)

@Serializable
data class BackupArchivePayload(
    val schemaVersion: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val includeMessages: Boolean = true,
    val categories: List<CategoryEntity> = emptyList(),
    val series: List<SeriesEntity> = emptyList(),
    val seasons: List<SeasonEntity> = emptyList(),
    val episodes: List<EpisodeEntity> = emptyList(),
    val movies: List<MovieEntity> = emptyList(),
    val programs: List<ProgramEntity> = emptyList(),
    val liveChannels: List<LiveChannelEntity> = emptyList(),
    val audioFiles: List<AudioFileEntity> = emptyList(),
    val books: List<BookEntity> = emptyList(),
    val androidApps: List<AndroidAppEntity> = emptyList(),
    val posters: List<PosterEntity> = emptyList(),
    val heroSlides: List<HeroSlideEntity> = emptyList(),
    val mediaFiles: List<MediaFileEntity> = emptyList(),
    val viewers: List<ViewerEntity> = emptyList(),
    val subscriptionCodes: List<SubscriptionCodeEntity> = emptyList(),
    val messages: List<MessageEntity> = emptyList(),
    val notifications: List<NotificationEntity> = emptyList(),
    val settings: List<SettingsEntity> = emptyList(),
    val viewingPolicy: ViewingPolicyEntity? = null,
    val statistics: List<StatisticsEntity> = emptyList(),
    val viewerBehaviorEvents: List<ViewerBehaviorEventEntity> = emptyList()
)
