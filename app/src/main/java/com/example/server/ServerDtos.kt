package com.example.server

import com.example.data.db.*
import com.example.data.model.EpisodeDisplayConfig
import com.example.data.model.FallbackImagesConfig
import com.example.data.model.HeroSliderConfig
import com.example.data.model.LiveStudioOverlayConfig
import com.example.data.model.LoungeIconConfig
import com.example.data.model.LoungeIdentityConfig
import com.example.data.model.OccasionThemeConfig
import com.example.data.model.ViewerAppControlConfig
import kotlinx.serialization.Serializable

@Serializable
data class BootstrapResponse(
    val viewer: ViewerSummaryDto,
    val identity: LoungeIdentityConfig,
    val occasion: OccasionThemeConfig,
    val chatEnabled: Boolean,
    val notificationsEnabled: Boolean,
    val policyMode: String,
    val banners: List<PosterEntity>,
    val heroSlides: List<HeroSlideEntity> = emptyList(),
    val sliderConfig: HeroSliderConfig = HeroSliderConfig(),
    val episodeDisplay: EpisodeDisplayConfig = EpisodeDisplayConfig(),
    val iconConfig: LoungeIconConfig = LoungeIconConfig(),
    val fallbackImages: FallbackImagesConfig = FallbackImagesConfig(),
    val studioOverlay: LiveStudioOverlayConfig = LiveStudioOverlayConfig(),
    val viewerControl: ViewerAppControlConfig = ViewerAppControlConfig(),
    val downloadsGlobalEnabled: Boolean = true,
    val downloadsDefaultMode: String = "FREE",
    val categories: List<CategoryEntity>,
    val activeNotifications: List<NotificationEntity>
)

@Serializable
data class ViewerSummaryDto(
    val id: Long,
    val sessionToken: String,
    val displayName: String,
    val subscriptionType: String,
    val isAllowed: Boolean,
    val isBlocked: Boolean,
    val isChatBlocked: Boolean,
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
data class RecentEpisodeDto(
    val episode: EpisodeEntity,
    val seriesTitle: String,
    val seriesPosterPath: String,
    val seriesSubCategory: String,
    val translationType: String
)

@Serializable
data class CatalogResponse(
    val categories: List<CategoryEntity>,
    val series: List<SeriesEntity>,
    val recentEpisodes: List<RecentEpisodeDto> = emptyList(),
    val latestSeries: SeriesEntity? = null,
    val newEpisodesEnabled: Boolean = true,
    val movies: List<MovieEntity>,
    val programs: List<ProgramEntity>,
    val liveChannels: List<LiveChannelEntity>,
    val audioFiles: List<AudioFileEntity>,
    val books: List<BookEntity>,
    val androidApps: List<AndroidAppEntity>,
    val favorites: List<FavoriteEntity>,
    val watchHistory: List<WatchHistoryEntity>
)

@Serializable
data class SeriesDetailsResponse(
    val series: SeriesEntity,
    val seasons: List<SeasonEntity>,
    val episodes: List<EpisodeEntity>
)

@Serializable
data class SearchResponse(
    val total: Int,
    val series: List<SeriesEntity> = emptyList(),
    val episodes: List<RecentEpisodeDto> = emptyList(),
    val movies: List<MovieEntity> = emptyList(),
    val programs: List<ProgramEntity> = emptyList(),
    val liveChannels: List<LiveChannelEntity> = emptyList(),
    val audioFiles: List<AudioFileEntity> = emptyList(),
    val books: List<BookEntity> = emptyList(),
    val androidApps: List<AndroidAppEntity> = emptyList()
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
data class ViewerProfileRequest(
    val sessionToken: String,
    val displayName: String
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
data class RedeemCodeResponse(
    val ok: Boolean,
    val message: String,
    val viewer: ViewerSummaryDto? = null
)

@Serializable
data class StreamCheckResponse(
    val allowed: Boolean,
    val reason: String,
    val requiresCode: Boolean = false
)

@Serializable
data class DownloadCheckResponse(
    val allowed: Boolean,
    val reason: String,
    val requiresCode: Boolean = false,
    val accessMode: String = "FREE", // FREE, PAID, DISABLED
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val qualityLabel: String = "",
    val downloadUrl: String = ""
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
data class ViewerRegisterRequest(
    val sessionToken: String = "",
    val displayName: String,
    val phoneNumber: String,
    val password: String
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
data class ServerPingResponse(
    val app: String = "ABOTALAL_TV",
    val loungeName: String = "ABOTALAL TV",
    val subtitle: String = "",
    val ip: String = "",
    val port: Int = 8080,
    val loungeUrl: String = ""
)

@Serializable
data class WsEnvelope(
    val type: String, // chat_message, notification_push, theme_updated, studio_overlay_updated, account_updated, force_disconnect, chat_send, heartbeat, pong
    val payloadJson: String = ""
)
