package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.db.*
import com.example.data.model.BackupArchivePayload
import com.example.data.model.EpisodeDisplayConfig
import com.example.data.model.FallbackImagesConfig
import com.example.data.model.HeroSliderConfig
import com.example.data.model.LiveStudioOverlayConfig
import com.example.data.model.LoungeIconConfig
import com.example.data.model.LoungeIdentityConfig
import com.example.data.model.OccasionThemeConfig
import com.example.data.model.ServerSettingsConfig
import com.example.data.model.ViewerAppControlConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AbotalalRepository(
    private val db: AppDatabase
) {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val series: Flow<List<SeriesEntity>> = db.seriesDao().observeAll()
    val recentEpisodes: Flow<List<EpisodeEntity>> = db.episodeDao().observeRecent(30)
    val movies: Flow<List<MovieEntity>> = db.movieDao().observeAll()
    val programs: Flow<List<ProgramEntity>> = db.programDao().observeAll()
    val liveChannels: Flow<List<LiveChannelEntity>> = db.liveChannelDao().observeAll()
    val audioFiles: Flow<List<AudioFileEntity>> = db.audioFileDao().observeAll()
    val books: Flow<List<BookEntity>> = db.bookDao().observeAll()
    val androidApps: Flow<List<AndroidAppEntity>> = db.androidAppDao().observeAll()
    val posters: Flow<List<PosterEntity>> = db.posterDao().observeAll()
    val mediaFiles: Flow<List<MediaFileEntity>> = db.mediaFileDao().observeAll()
    val viewers: Flow<List<ViewerEntity>> = db.viewerDao().observeAll()
    val activeSessions: Flow<List<ViewerSessionEntity>> = db.viewerSessionDao().observeActive()
    val allSessions: Flow<List<ViewerSessionEntity>> = db.viewerSessionDao().observeAll()
    val messages: Flow<List<MessageEntity>> = db.messageDao().observeAll()
    val unreadMessagesCount: Flow<Int> = db.messageDao().observeUnreadCount()
    val notifications: Flow<List<NotificationEntity>> = db.notificationDao().observeAll()
    val watchHistory: Flow<List<WatchHistoryEntity>> = db.watchHistoryDao().observeAll()
    val statistics: Flow<List<StatisticsEntity>> = db.statisticsDao().observeAll()
    val activityLogs: Flow<List<ActivityLogEntity>> = db.activityLogDao().observeRecent(150)
    val viewingPolicy: Flow<ViewingPolicyEntity> = db.viewingPolicyDao().observePolicy()
        .map { it ?: ViewingPolicyEntity() }
    val heroSlides: Flow<List<HeroSlideEntity>> = db.heroSlideDao().observeAll()
    val subscriptionCodes: Flow<List<SubscriptionCodeEntity>> = db.subscriptionCodeDao().observeAll()
    val behaviorEvents: Flow<List<ViewerBehaviorEventEntity>> = db.viewerBehaviorDao().observeAll()

    val loungeIdentity: Flow<LoungeIdentityConfig> = db.settingsDao().observeAll().map { list ->
        val raw = list.firstOrNull { it.key == KEY_IDENTITY_JSON }?.value
        if (raw.isNullOrBlank()) LoungeIdentityConfig()
        else runCatching { json.decodeFromString<LoungeIdentityConfig>(raw) }.getOrDefault(LoungeIdentityConfig())
    }

    val occasionTheme: Flow<OccasionThemeConfig> = db.settingsDao().observeAll().map { list ->
        val raw = list.firstOrNull { it.key == KEY_OCCASION_JSON }?.value
        if (raw.isNullOrBlank()) OccasionThemeConfig()
        else runCatching { json.decodeFromString<OccasionThemeConfig>(raw) }.getOrDefault(OccasionThemeConfig())
    }

    val serverSettings: Flow<ServerSettingsConfig> = db.settingsDao().observeAll().map { list ->
        val raw = list.firstOrNull { it.key == KEY_SERVER_JSON }?.value
        if (raw.isNullOrBlank()) ServerSettingsConfig()
        else runCatching { json.decodeFromString<ServerSettingsConfig>(raw) }.getOrDefault(ServerSettingsConfig())
    }

    val episodeDisplayConfig: Flow<EpisodeDisplayConfig> = db.settingsDao().observeAll().map { list ->
        val raw = list.firstOrNull { it.key == KEY_EPISODE_DISPLAY_JSON }?.value
        if (raw.isNullOrBlank()) EpisodeDisplayConfig()
        else runCatching { json.decodeFromString<EpisodeDisplayConfig>(raw) }.getOrDefault(EpisodeDisplayConfig())
    }

    val heroSliderConfig: Flow<HeroSliderConfig> = db.settingsDao().observeAll().map { list ->
        val raw = list.firstOrNull { it.key == KEY_HERO_SLIDER_JSON }?.value
        if (raw.isNullOrBlank()) HeroSliderConfig()
        else runCatching { json.decodeFromString<HeroSliderConfig>(raw) }.getOrDefault(HeroSliderConfig())
    }

    val iconConfig: Flow<LoungeIconConfig> = db.settingsDao().observeAll().map { list ->
        val raw = list.firstOrNull { it.key == KEY_ICON_CONFIG_JSON }?.value
        if (raw.isNullOrBlank()) LoungeIconConfig()
        else runCatching { json.decodeFromString<LoungeIconConfig>(raw) }.getOrDefault(LoungeIconConfig())
    }

    val fallbackImages: Flow<FallbackImagesConfig> = db.settingsDao().observeAll().map { list ->
        val raw = list.firstOrNull { it.key == KEY_FALLBACK_IMAGES_JSON }?.value
        if (raw.isNullOrBlank()) FallbackImagesConfig()
        else runCatching { json.decodeFromString<FallbackImagesConfig>(raw) }.getOrDefault(FallbackImagesConfig())
    }

    val liveStudioOverlay: Flow<LiveStudioOverlayConfig> = db.settingsDao().observeAll().map { list ->
        val raw = list.firstOrNull { it.key == KEY_STUDIO_OVERLAY_JSON }?.value
        if (raw.isNullOrBlank()) LiveStudioOverlayConfig()
        else runCatching { json.decodeFromString<LiveStudioOverlayConfig>(raw) }.getOrDefault(LiveStudioOverlayConfig())
    }

    val viewerAppControl: Flow<ViewerAppControlConfig> = db.settingsDao().observeAll().map { list ->
        val raw = list.firstOrNull { it.key == KEY_VIEWER_CONTROL_JSON }?.value
        if (raw.isNullOrBlank()) ViewerAppControlConfig()
        else runCatching { json.decodeFromString<ViewerAppControlConfig>(raw) }.getOrDefault(ViewerAppControlConfig())
    }

    suspend fun ensureInitialized() {
        val existingCats = db.categoryDao().getAll()
        if (existingCats.isEmpty()) {
            db.categoryDao().insertAllIgnore(defaultCategories())
        } else if (existingCats.none { it.slug == "new_episodes" }) {
            // Non-destructive insertion of new_episodes directly beneath ramadan_series on upgrade
            val ramadanOrder = existingCats.firstOrNull { it.slug == "ramadan_series" }?.sortOrder ?: 1
            existingCats.filter { it.sortOrder > ramadanOrder }.forEach {
                db.categoryDao().update(it.copy(sortOrder = it.sortOrder + 1))
            }
            db.categoryDao().insert(
                CategoryEntity(
                    slug = "new_episodes",
                    title = "الحلقات الجديدة المضافة",
                    sectionType = "EPISODES",
                    iconKey = "new_episodes",
                    sortOrder = ramadanOrder + 1,
                    description = "أحدث الحلقات المضافة تلقائياً عبر جميع المسلسلات",
                    displayStyle = "CAROUSEL"
                )
            )
        }
        if (db.viewingPolicyDao().getPolicy() == null) {
            db.viewingPolicyDao().upsert(ViewingPolicyEntity(id = 1L))
        }
        if (db.settingsDao().getByKey(KEY_IDENTITY_JSON) == null) {
            saveLoungeIdentity(LoungeIdentityConfig())
        }
        if (db.settingsDao().getByKey(KEY_OCCASION_JSON) == null) {
            saveOccasionTheme(OccasionThemeConfig())
        }
        if (db.settingsDao().getByKey(KEY_SERVER_JSON) == null) {
            saveServerSettings(ServerSettingsConfig())
        }
        if (db.settingsDao().getByKey(KEY_EPISODE_DISPLAY_JSON) == null) {
            saveEpisodeDisplayConfig(EpisodeDisplayConfig())
        }
        if (db.settingsDao().getByKey(KEY_HERO_SLIDER_JSON) == null) {
            saveHeroSliderConfig(HeroSliderConfig())
        }
        if (db.settingsDao().getByKey(KEY_ICON_CONFIG_JSON) == null) {
            saveIconConfig(LoungeIconConfig())
        }
        if (db.settingsDao().getByKey(KEY_FALLBACK_IMAGES_JSON) == null) {
            saveFallbackImages(FallbackImagesConfig())
        }
        if (db.settingsDao().getByKey(KEY_STUDIO_OVERLAY_JSON) == null) {
            saveLiveStudioOverlay(LiveStudioOverlayConfig())
        }
        if (db.settingsDao().getByKey(KEY_VIEWER_CONTROL_JSON) == null) {
            saveViewerAppControl(ViewerAppControlConfig())
        }
    }

    suspend fun getIdentitySnapshot(): LoungeIdentityConfig {
        val raw = db.settingsDao().getByKey(KEY_IDENTITY_JSON)?.value
        return if (raw.isNullOrBlank()) LoungeIdentityConfig()
        else runCatching { json.decodeFromString<LoungeIdentityConfig>(raw) }.getOrDefault(LoungeIdentityConfig())
    }

    suspend fun saveLoungeIdentity(config: LoungeIdentityConfig) {
        db.settingsDao().upsert(
            SettingsEntity(
                key = KEY_IDENTITY_JSON,
                value = json.encodeToString(config),
                category = "IDENTITY"
            )
        )
    }

    suspend fun getOccasionSnapshot(): OccasionThemeConfig {
        val raw = db.settingsDao().getByKey(KEY_OCCASION_JSON)?.value
        return if (raw.isNullOrBlank()) OccasionThemeConfig()
        else runCatching { json.decodeFromString<OccasionThemeConfig>(raw) }.getOrDefault(OccasionThemeConfig())
    }

    suspend fun saveOccasionTheme(config: OccasionThemeConfig) {
        db.settingsDao().upsert(
            SettingsEntity(
                key = KEY_OCCASION_JSON,
                value = json.encodeToString(config),
                category = "OCCASIONS"
            )
        )
    }

    suspend fun getServerSettingsSnapshot(): ServerSettingsConfig {
        val raw = db.settingsDao().getByKey(KEY_SERVER_JSON)?.value
        return if (raw.isNullOrBlank()) ServerSettingsConfig()
        else runCatching { json.decodeFromString<ServerSettingsConfig>(raw) }.getOrDefault(ServerSettingsConfig())
    }

    suspend fun saveServerSettings(config: ServerSettingsConfig) {
        db.settingsDao().upsert(
            SettingsEntity(
                key = KEY_SERVER_JSON,
                value = json.encodeToString(config),
                category = "SERVER"
            )
        )
    }

    suspend fun getEpisodeDisplaySnapshot(): EpisodeDisplayConfig {
        val raw = db.settingsDao().getByKey(KEY_EPISODE_DISPLAY_JSON)?.value
        return if (raw.isNullOrBlank()) EpisodeDisplayConfig()
        else runCatching { json.decodeFromString<EpisodeDisplayConfig>(raw) }.getOrDefault(EpisodeDisplayConfig())
    }

    suspend fun saveEpisodeDisplayConfig(config: EpisodeDisplayConfig) {
        db.settingsDao().upsert(
            SettingsEntity(
                key = KEY_EPISODE_DISPLAY_JSON,
                value = json.encodeToString(config),
                category = "UI"
            )
        )
    }

    suspend fun getHeroSliderConfigSnapshot(): HeroSliderConfig {
        val raw = db.settingsDao().getByKey(KEY_HERO_SLIDER_JSON)?.value
        return if (raw.isNullOrBlank()) HeroSliderConfig()
        else runCatching { json.decodeFromString<HeroSliderConfig>(raw) }.getOrDefault(HeroSliderConfig())
    }

    suspend fun saveHeroSliderConfig(config: HeroSliderConfig) {
        db.settingsDao().upsert(
            SettingsEntity(
                key = KEY_HERO_SLIDER_JSON,
                value = json.encodeToString(config),
                category = "UI"
            )
        )
    }

    suspend fun getIconConfigSnapshot(): LoungeIconConfig {
        val raw = db.settingsDao().getByKey(KEY_ICON_CONFIG_JSON)?.value
        return if (raw.isNullOrBlank()) LoungeIconConfig()
        else runCatching { json.decodeFromString<LoungeIconConfig>(raw) }.getOrDefault(LoungeIconConfig())
    }

    suspend fun saveIconConfig(config: LoungeIconConfig) {
        db.settingsDao().upsert(
            SettingsEntity(
                key = KEY_ICON_CONFIG_JSON,
                value = json.encodeToString(config),
                category = "IDENTITY"
            )
        )
    }

    suspend fun getFallbackImagesSnapshot(): FallbackImagesConfig {
        val raw = db.settingsDao().getByKey(KEY_FALLBACK_IMAGES_JSON)?.value
        return if (raw.isNullOrBlank()) FallbackImagesConfig()
        else runCatching { json.decodeFromString<FallbackImagesConfig>(raw) }.getOrDefault(FallbackImagesConfig())
    }

    suspend fun saveFallbackImages(config: FallbackImagesConfig) {
        db.settingsDao().upsert(
            SettingsEntity(
                key = KEY_FALLBACK_IMAGES_JSON,
                value = json.encodeToString(config),
                category = "IDENTITY"
            )
        )
    }

    suspend fun getLiveStudioOverlaySnapshot(): LiveStudioOverlayConfig {
        val raw = db.settingsDao().getByKey(KEY_STUDIO_OVERLAY_JSON)?.value
        return if (raw.isNullOrBlank()) LiveStudioOverlayConfig()
        else runCatching { json.decodeFromString<LiveStudioOverlayConfig>(raw) }.getOrDefault(LiveStudioOverlayConfig())
    }

    suspend fun saveLiveStudioOverlay(config: LiveStudioOverlayConfig) {
        db.settingsDao().upsert(
            SettingsEntity(
                key = KEY_STUDIO_OVERLAY_JSON,
                value = json.encodeToString(config),
                category = "STUDIO"
            )
        )
    }

    suspend fun getViewerAppControlSnapshot(): ViewerAppControlConfig {
        val raw = db.settingsDao().getByKey(KEY_VIEWER_CONTROL_JSON)?.value
        return if (raw.isNullOrBlank()) ViewerAppControlConfig()
        else runCatching { json.decodeFromString<ViewerAppControlConfig>(raw) }.getOrDefault(ViewerAppControlConfig())
    }

    suspend fun saveViewerAppControl(config: ViewerAppControlConfig) {
        db.settingsDao().upsert(
            SettingsEntity(
                key = KEY_VIEWER_CONTROL_JSON,
                value = json.encodeToString(config),
                category = "VIEWER_CONTROL"
            )
        )
    }

    suspend fun getSetting(key: String): String? = db.settingsDao().getByKey(key)?.value

    suspend fun putSetting(key: String, value: String, category: String = "GENERAL") {
        db.settingsDao().upsert(SettingsEntity(key = key, value = value, category = category))
    }

    // Categories
    suspend fun saveCategory(category: CategoryEntity): Long = db.categoryDao().insert(category)
    suspend fun updateCategory(category: CategoryEntity) = db.categoryDao().update(category)
    suspend fun deleteCategory(category: CategoryEntity) = db.categoryDao().delete(category)
    suspend fun getCategoriesSnapshot(): List<CategoryEntity> = db.categoryDao().getAll()

    // Series, Seasons, Episodes
    fun observeSeriesByCategory(categoryId: Long): Flow<List<SeriesEntity>> = db.seriesDao().observeByCategory(categoryId)
    fun observeSeriesById(id: Long): Flow<SeriesEntity?> = db.seriesDao().observeById(id)
    fun observeSeasons(seriesId: Long): Flow<List<SeasonEntity>> = db.seasonDao().observeBySeries(seriesId)
    fun observeEpisodesBySeries(seriesId: Long): Flow<List<EpisodeEntity>> = db.episodeDao().observeBySeries(seriesId)
    fun observeEpisodesBySeason(seasonId: Long): Flow<List<EpisodeEntity>> = db.episodeDao().observeBySeason(seasonId)
    fun observeTopEpisodes(limit: Int = 10): Flow<List<EpisodeEntity>> = db.episodeDao().observeTopEpisodes(limit)

    suspend fun saveSeries(series: SeriesEntity): Long {
        val id = db.seriesDao().insert(series)
        if (series.id == 0L) {
            val existingSeasons = db.seasonDao().getBySeries(id)
            if (existingSeasons.isEmpty()) {
                val count = series.seasonsCount.coerceAtLeast(1)
                for (num in 1..count) {
                    db.seasonDao().insert(
                        SeasonEntity(
                            seriesId = id,
                            seasonNumber = num,
                            title = "الموسم $num",
                            sortOrder = num
                        )
                    )
                }
            }
        }
        return id
    }

    suspend fun deleteSeries(series: SeriesEntity) = db.seriesDao().delete(series)
    suspend fun saveSeason(season: SeasonEntity): Long = db.seasonDao().insert(season)
    suspend fun deleteSeason(season: SeasonEntity) = db.seasonDao().delete(season)
    suspend fun saveEpisode(episode: EpisodeEntity): Long = db.episodeDao().insert(episode)
    suspend fun deleteEpisode(episode: EpisodeEntity) = db.episodeDao().delete(episode)
    suspend fun getSeriesById(id: Long): SeriesEntity? = db.seriesDao().getById(id)
    suspend fun getAllSeriesSnapshot(): List<SeriesEntity> = db.seriesDao().getAll()
    suspend fun getSeasonsSnapshot(seriesId: Long): List<SeasonEntity> = db.seasonDao().getBySeries(seriesId)
    suspend fun getAllEpisodesSnapshot(): List<EpisodeEntity> = db.episodeDao().getAll()
    suspend fun getRecentEpisodesSnapshot(limit: Int = 30): List<EpisodeEntity> = db.episodeDao().getRecent(limit)
    suspend fun getEpisodesBySeriesSnapshot(seriesId: Long): List<EpisodeEntity> = db.episodeDao().getBySeries(seriesId)
    suspend fun findEpisodeByYoutubeVideoId(seriesId: Long, youtubeVideoId: String): EpisodeEntity? =
        db.episodeDao().getBySeriesAndYoutubeId(seriesId, youtubeVideoId)
    suspend fun getEpisodeById(id: Long): EpisodeEntity? = db.episodeDao().getById(id)

    // Movies
    fun observeMoviesByCategory(categoryId: Long): Flow<List<MovieEntity>> = db.movieDao().observeByCategory(categoryId)
    suspend fun saveMovie(movie: MovieEntity): Long = db.movieDao().insert(movie)
    suspend fun deleteMovie(movie: MovieEntity) = db.movieDao().delete(movie)
    suspend fun getMovieById(id: Long): MovieEntity? = db.movieDao().getById(id)
    suspend fun getAllMoviesSnapshot(): List<MovieEntity> = db.movieDao().getAll()

    // Programs (Wrestling, TV Programs, Variety, Comedy)
    fun observeProgramsByCategory(categoryId: Long): Flow<List<ProgramEntity>> = db.programDao().observeByCategory(categoryId)
    suspend fun saveProgram(program: ProgramEntity): Long = db.programDao().insert(program)
    suspend fun deleteProgram(program: ProgramEntity) = db.programDao().delete(program)
    suspend fun getProgramById(id: Long): ProgramEntity? = db.programDao().getById(id)
    suspend fun getAllProgramsSnapshot(): List<ProgramEntity> = db.programDao().getAll()

    // Live Channels
    fun observeLiveChannelsByCategory(categoryId: Long): Flow<List<LiveChannelEntity>> = db.liveChannelDao().observeByCategory(categoryId)
    suspend fun saveLiveChannel(channel: LiveChannelEntity): Long = db.liveChannelDao().insert(channel)
    suspend fun deleteLiveChannel(channel: LiveChannelEntity) = db.liveChannelDao().delete(channel)
    suspend fun getLiveChannelById(id: Long): LiveChannelEntity? = db.liveChannelDao().getById(id)
    suspend fun getAllLiveChannelsSnapshot(): List<LiveChannelEntity> = db.liveChannelDao().getAll()

    // Audio
    fun observeAudioByCategory(categoryId: Long): Flow<List<AudioFileEntity>> = db.audioFileDao().observeByCategory(categoryId)
    suspend fun saveAudio(audio: AudioFileEntity): Long = db.audioFileDao().insert(audio)
    suspend fun deleteAudio(audio: AudioFileEntity) = db.audioFileDao().delete(audio)
    suspend fun getAudioById(id: Long): AudioFileEntity? = db.audioFileDao().getById(id)
    suspend fun getAllAudioSnapshot(): List<AudioFileEntity> = db.audioFileDao().getAll()

    // Books
    fun observeBooksByCategory(categoryId: Long): Flow<List<BookEntity>> = db.bookDao().observeByCategory(categoryId)
    suspend fun saveBook(book: BookEntity): Long = db.bookDao().insert(book)
    suspend fun deleteBook(book: BookEntity) = db.bookDao().delete(book)
    suspend fun getBookById(id: Long): BookEntity? = db.bookDao().getById(id)
    suspend fun getAllBooksSnapshot(): List<BookEntity> = db.bookDao().getAll()

    // Android Apps
    fun observeAppsByCategory(categoryId: Long): Flow<List<AndroidAppEntity>> = db.androidAppDao().observeByCategory(categoryId)
    suspend fun saveAndroidApp(app: AndroidAppEntity): Long = db.androidAppDao().insert(app)
    suspend fun deleteAndroidApp(app: AndroidAppEntity) = db.androidAppDao().delete(app)
    suspend fun getAndroidAppById(id: Long): AndroidAppEntity? = db.androidAppDao().getById(id)
    suspend fun getAllAndroidAppsSnapshot(): List<AndroidAppEntity> = db.androidAppDao().getAll()

    // Hero Slider
    suspend fun saveHeroSlide(slide: HeroSlideEntity): Long = db.heroSlideDao().insert(slide)
    suspend fun deleteHeroSlide(slide: HeroSlideEntity) = db.heroSlideDao().delete(slide)
    suspend fun getHeroSlidesSnapshot(): List<HeroSlideEntity> = db.heroSlideDao().getAll()

    // Subscription Codes
    suspend fun saveSubscriptionCode(code: SubscriptionCodeEntity): Long = db.subscriptionCodeDao().insert(code)
    suspend fun updateSubscriptionCode(code: SubscriptionCodeEntity) = db.subscriptionCodeDao().update(code)
    suspend fun deleteSubscriptionCode(code: SubscriptionCodeEntity) = db.subscriptionCodeDao().delete(code)
    suspend fun getSubscriptionCodesSnapshot(): List<SubscriptionCodeEntity> = db.subscriptionCodeDao().getAll()
    suspend fun getSubscriptionCode(code: String): SubscriptionCodeEntity? = db.subscriptionCodeDao().getByCode(code.trim())

    suspend fun redeemSubscriptionCode(viewer: ViewerEntity, rawCode: String): Result<Pair<ViewerEntity, SubscriptionCodeEntity>> {
        val codeText = rawCode.trim().uppercase()
        if (codeText.isBlank()) return Result.failure(IllegalArgumentException("أدخل كود التفعيل أولاً"))
        val codeEntity = db.subscriptionCodeDao().getByCode(codeText)
            ?: return Result.failure(IllegalArgumentException("كود التفعيل غير صحيح"))
        val now = System.currentTimeMillis()
        if (!codeEntity.isActive) {
            return Result.failure(IllegalArgumentException("تم إيقاف هذا الكود من الإدارة"))
        }
        if (codeEntity.expiresAt > 0 && now > codeEntity.expiresAt) {
            return Result.failure(IllegalArgumentException("انتهت صلاحية كود التفعيل"))
        }
        if (codeEntity.usedCount >= codeEntity.maxUses) {
            return Result.failure(IllegalArgumentException("تم استهلاك الحد الأقصى لاستخدام هذا الكود"))
        }
        val baseTime = maxOf(now, viewer.expiresAt)
        val newExpiresAt = if (codeEntity.durationMinutes > 0) {
            baseTime + codeEntity.durationMinutes * 60_000L
        } else 0L
        val updatedViewer = viewer.copy(
            subscriptionType = "PAID",
            isAllowed = true,
            isBlocked = false,
            activatedCode = codeEntity.code,
            expiresAt = newExpiresAt
        )
        val updatedCode = codeEntity.copy(usedCount = codeEntity.usedCount + 1)
        db.withTransaction {
            db.viewerDao().update(updatedViewer)
            db.subscriptionCodeDao().update(updatedCode)
        }
        return Result.success(updatedViewer to updatedCode)
    }

    // Posters & Media Files
    suspend fun savePoster(poster: PosterEntity): Long = db.posterDao().insert(poster)
    suspend fun deletePoster(poster: PosterEntity) = db.posterDao().delete(poster)
    suspend fun getAllPostersSnapshot(): List<PosterEntity> = db.posterDao().getAll()
    suspend fun saveMediaFile(mediaFile: MediaFileEntity): Long = db.mediaFileDao().insert(mediaFile)
    suspend fun deleteMediaFileByPath(path: String) = db.mediaFileDao().deleteByPath(path)
    suspend fun getAllMediaFilesSnapshot(): List<MediaFileEntity> = db.mediaFileDao().getAll()

    suspend fun getAllReferencedMediaPaths(): Set<String> {
        val paths = mutableSetOf<String>()
        db.seriesDao().getAll().forEach {
            if (it.posterPath.isNotBlank()) paths.add(it.posterPath)
            if (it.coverPath.isNotBlank()) paths.add(it.coverPath)
        }
        db.seasonDao().getAll().forEach {
            if (it.posterPath.isNotBlank()) paths.add(it.posterPath)
        }
        db.episodeDao().getAll().forEach {
            if (it.videoPath.isNotBlank()) paths.add(it.videoPath)
            if (it.thumbnailPath.isNotBlank()) paths.add(it.thumbnailPath)
            if (it.subtitlePath.isNotBlank()) paths.add(it.subtitlePath)
        }
        db.movieDao().getAll().forEach {
            if (it.videoPath.isNotBlank()) paths.add(it.videoPath)
            if (it.posterPath.isNotBlank()) paths.add(it.posterPath)
            if (it.coverPath.isNotBlank()) paths.add(it.coverPath)
            if (it.subtitlePath.isNotBlank()) paths.add(it.subtitlePath)
        }
        db.programDao().getAll().forEach {
            if (it.videoPath.isNotBlank()) paths.add(it.videoPath)
            if (it.posterPath.isNotBlank()) paths.add(it.posterPath)
        }
        db.liveChannelDao().getAll().forEach {
            if (it.logoPath.isNotBlank()) paths.add(it.logoPath)
        }
        db.audioFileDao().getAll().forEach {
            if (it.audioPath.isNotBlank()) paths.add(it.audioPath)
            if (it.coverPath.isNotBlank()) paths.add(it.coverPath)
        }
        db.bookDao().getAll().forEach {
            if (it.filePath.isNotBlank()) paths.add(it.filePath)
            if (it.coverPath.isNotBlank()) paths.add(it.coverPath)
        }
        db.androidAppDao().getAll().forEach {
            if (it.filePath.isNotBlank()) paths.add(it.filePath)
            if (it.iconPath.isNotBlank()) paths.add(it.iconPath)
            runCatching { json.decodeFromString<List<String>>(it.screenshotsJson) }.getOrDefault(emptyList())
                .filter { s -> s.isNotBlank() }.forEach { s -> paths.add(s) }
        }
        db.categoryDao().getAll().forEach {
            if (it.customIconPath.isNotBlank()) paths.add(it.customIconPath)
        }
        db.heroSlideDao().getAll().forEach {
            if (it.imagePath.isNotBlank()) paths.add(it.imagePath)
        }
        db.posterDao().getAll().forEach {
            if (it.imagePath.isNotBlank()) paths.add(it.imagePath)
        }
        val identity = getIdentitySnapshot()
        if (identity.logoPath.isNotBlank()) paths.add(identity.logoPath)
        if (identity.backgroundImagePath.isNotBlank()) paths.add(identity.backgroundImagePath)
        if (identity.heroBannerPath.isNotBlank()) paths.add(identity.heroBannerPath)
        val occasion = getOccasionSnapshot()
        if (occasion.ambientAudioPath.isNotBlank()) paths.add(occasion.ambientAudioPath)
        val fallbacks = getFallbackImagesSnapshot()
        listOf(
            fallbacks.globalFallbackPath,
            fallbacks.defaultSeriesPosterPath,
            fallbacks.defaultMoviePosterPath,
            fallbacks.defaultEpisodeThumbPath,
            fallbacks.defaultProgramPosterPath,
            fallbacks.defaultLiveLogoPath,
            fallbacks.defaultAudioCoverPath,
            fallbacks.defaultBookCoverPath,
            fallbacks.defaultAppIconPath
        ).filter { it.isNotBlank() }.forEach { paths.add(it) }
        val studio = getLiveStudioOverlaySnapshot()
        if (studio.logoPath.isNotBlank()) paths.add(studio.logoPath)
        if (studio.overlayMediaPath.isNotBlank()) paths.add(studio.overlayMediaPath)
        if (studio.activeSourceLocalPath.isNotBlank()) paths.add(studio.activeSourceLocalPath)
        return paths
    }

    // Viewers & Sessions
    suspend fun upsertViewer(viewer: ViewerEntity): Long = db.viewerDao().insert(viewer)
    suspend fun updateViewer(viewer: ViewerEntity) = db.viewerDao().update(viewer)
    suspend fun deleteViewer(viewer: ViewerEntity) = db.viewerDao().delete(viewer)
    suspend fun getViewerByToken(token: String): ViewerEntity? = db.viewerDao().getByToken(token)
    suspend fun getViewerByPhone(phone: String): ViewerEntity? = db.viewerDao().getByPhone(phone.trim())
    suspend fun getViewerById(id: Long): ViewerEntity? = db.viewerDao().getById(id)
    suspend fun getAllViewersSnapshot(): List<ViewerEntity> = db.viewerDao().getAll()

    suspend fun recordBehaviorEvent(event: ViewerBehaviorEventEntity): Long = db.viewerBehaviorDao().insert(event)
    suspend fun getBehaviorForViewer(viewerId: Long): List<ViewerBehaviorEventEntity> = db.viewerBehaviorDao().getForViewer(viewerId)
    suspend fun getAllBehaviorSnapshot(): List<ViewerBehaviorEventEntity> = db.viewerBehaviorDao().getAll()

    suspend fun upsertSession(session: ViewerSessionEntity): Long = db.viewerSessionDao().insert(session)
    suspend fun getActiveSessionByToken(token: String): ViewerSessionEntity? = db.viewerSessionDao().getActiveByToken(token)
    suspend fun getActiveSessionsSnapshot(): List<ViewerSessionEntity> = db.viewerSessionDao().getActive()
    suspend fun deactivateSession(sessionId: Long) = db.viewerSessionDao().deactivateById(sessionId)
    suspend fun deactivateViewerSessions(viewerId: Long) = db.viewerSessionDao().deactivateByViewer(viewerId)
    suspend fun expireStaleSessions(timeoutMillis: Long = 120_000L) {
        db.viewerSessionDao().expireStaleSessions(System.currentTimeMillis() - timeoutMillis)
    }

    // Chat Messages
    suspend fun insertMessage(message: MessageEntity): Long {
        val id = db.messageDao().insert(message)
        incrementDailyStat(messagesDelta = 1)
        return id
    }
    suspend fun getMessagesForViewer(viewerId: Long): List<MessageEntity> = db.messageDao().getForViewer(viewerId)
    suspend fun markConversationRead(viewerId: Long) = db.messageDao().markConversationRead(viewerId)
    suspend fun deleteConversation(viewerId: Long) = db.messageDao().deleteConversation(viewerId)

    // Notifications
    suspend fun saveNotification(notification: NotificationEntity): Long {
        val id = db.notificationDao().insert(notification)
        incrementDailyStat(notificationsDelta = 1)
        return id
    }

    suspend fun maybeAutoNotifyNewContent(
        type: String,
        title: String,
        body: String,
        categoryId: Long? = null,
        contentType: String = "",
        contentId: Long = 0L
    ): NotificationEntity? {
        val cfg = getServerSettingsSnapshot()
        if (!cfg.autoNotifyOnNewContent || !cfg.notificationsEnabled) return null
        val now = System.currentTimeMillis()
        val notif = NotificationEntity(
            type = type,
            title = title,
            body = body,
            targetCategoryId = categoryId,
            targetContentType = contentType,
            targetContentId = contentId,
            accentColorHex = "#0B46C4",
            textColorHex = "#F8FAFC",
            displayDurationSec = 10,
            isActive = true,
            sentAt = now,
            createdAt = now
        )
        val id = saveNotification(notif)
        return notif.copy(id = id)
    }

    suspend fun deleteNotification(notification: NotificationEntity) = db.notificationDao().delete(notification)
    suspend fun getAllNotificationsSnapshot(): List<NotificationEntity> = db.notificationDao().getAll()

    // Viewing Policy
    suspend fun getViewingPolicySnapshot(): ViewingPolicyEntity = db.viewingPolicyDao().getPolicy() ?: ViewingPolicyEntity()
    suspend fun saveViewingPolicy(policy: ViewingPolicyEntity) = db.viewingPolicyDao().upsert(policy.copy(updatedAt = System.currentTimeMillis()))

    // Favorites & History
    suspend fun getFavoritesForViewer(viewerId: Long): List<FavoriteEntity> = db.favoriteDao().getByViewer(viewerId)
    suspend fun toggleFavorite(viewerId: Long, contentType: String, contentId: Long): Boolean {
        val existing = db.favoriteDao().getByViewer(viewerId).firstOrNull { it.contentType == contentType && it.contentId == contentId }
        return if (existing != null) {
            db.favoriteDao().remove(viewerId, contentType, contentId)
            false
        } else {
            db.favoriteDao().insert(FavoriteEntity(viewerId = viewerId, contentType = contentType, contentId = contentId))
            true
        }
    }

    suspend fun recordWatchProgress(
        viewerId: Long,
        contentType: String,
        contentId: Long,
        title: String,
        positionSec: Long,
        durationSec: Long
    ) {
        val existing = db.watchHistoryDao().find(viewerId, contentType, contentId)
        val completed = durationSec > 0 && positionSec >= (durationSec * 0.9).toLong()
        db.watchHistoryDao().upsert(
            WatchHistoryEntity(
                id = existing?.id ?: 0L,
                viewerId = viewerId,
                contentType = contentType,
                contentId = contentId,
                contentTitle = title,
                positionSec = positionSec,
                durationSec = durationSec,
                completed = completed || (existing?.completed == true),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getWatchHistoryForViewer(viewerId: Long): List<WatchHistoryEntity> = db.watchHistoryDao().getByViewer(viewerId)

    // Stats & Logs
    suspend fun recordContentView(contentType: String, contentId: Long) {
        when (contentType) {
            "SERIES" -> db.seriesDao().incrementViews(contentId)
            "EPISODE" -> db.episodeDao().incrementViews(contentId)
            "MOVIE" -> db.movieDao().incrementViews(contentId)
            "PROGRAM" -> db.programDao().incrementViews(contentId)
            "LIVE" -> db.liveChannelDao().incrementViews(contentId)
            "AUDIO" -> db.audioFileDao().incrementPlays(contentId)
            "BOOK" -> db.bookDao().incrementDownloads(contentId)
            "APP" -> db.androidAppDao().incrementDownloads(contentId)
        }
        incrementDailyStat(viewsDelta = 1)
    }

    suspend fun incrementDailyStat(
        viewsDelta: Long = 0,
        watchSecondsDelta: Long = 0,
        bytesDelta: Long = 0,
        messagesDelta: Long = 0,
        notificationsDelta: Long = 0,
        concurrentCount: Int = 0
    ) {
        val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val existing = db.statisticsDao().getByDate(dateKey) ?: StatisticsEntity(dateKey = dateKey)
        db.statisticsDao().upsert(
            existing.copy(
                totalViews = existing.totalViews + viewsDelta,
                totalWatchSeconds = existing.totalWatchSeconds + watchSecondsDelta,
                totalBytesServed = existing.totalBytesServed + bytesDelta,
                peakConcurrentViewers = maxOf(existing.peakConcurrentViewers, concurrentCount),
                messagesCount = existing.messagesCount + messagesDelta,
                notificationsCount = existing.notificationsCount + notificationsDelta
            )
        )
    }

    suspend fun logActivity(
        action: String,
        details: String = "",
        level: String = "INFO",
        actor: String = "ADMIN",
        ipAddress: String = ""
    ) {
        db.activityLogDao().insert(
            ActivityLogEntity(
                level = level,
                actor = actor,
                action = action,
                details = details,
                ipAddress = ipAddress
            )
        )
    }

    suspend fun clearLogs() = db.activityLogDao().deleteAll()

    // Backup Export & Restore
    suspend fun exportBackupPayload(includeMessages: Boolean): BackupArchivePayload {
        return BackupArchivePayload(
            schemaVersion = 2,
            exportedAt = System.currentTimeMillis(),
            includeMessages = includeMessages,
            categories = db.categoryDao().getAll(),
            series = db.seriesDao().getAll(),
            seasons = db.seasonDao().getAll(),
            episodes = db.episodeDao().getAll(),
            movies = db.movieDao().getAll(),
            programs = db.programDao().getAll(),
            liveChannels = db.liveChannelDao().getAll(),
            audioFiles = db.audioFileDao().getAll(),
            books = db.bookDao().getAll(),
            androidApps = db.androidAppDao().getAll(),
            posters = db.posterDao().getAll(),
            heroSlides = db.heroSlideDao().getAll(),
            mediaFiles = db.mediaFileDao().getAll(),
            viewers = db.viewerDao().getAll(),
            subscriptionCodes = db.subscriptionCodeDao().getAll(),
            messages = if (includeMessages) db.messageDao().getAll() else emptyList(),
            notifications = db.notificationDao().getAll(),
            settings = db.settingsDao().getAll().filterNot { it.key.startsWith("auth_") },
            viewingPolicy = db.viewingPolicyDao().getPolicy(),
            statistics = db.statisticsDao().getAll(),
            viewerBehaviorEvents = db.viewerBehaviorDao().getAll()
        )
    }

    suspend fun restoreBackupPayload(payload: BackupArchivePayload) {
        db.withTransaction {
            db.episodeDao().deleteAll()
            db.seasonDao().deleteAll()
            db.seriesDao().deleteAll()
            db.movieDao().deleteAll()
            db.programDao().deleteAll()
            db.liveChannelDao().deleteAll()
            db.audioFileDao().deleteAll()
            db.bookDao().deleteAll()
            db.androidAppDao().deleteAll()
            db.posterDao().deleteAll()
            db.heroSlideDao().deleteAll()
            db.mediaFileDao().deleteAll()
            db.categoryDao().deleteAll()
            db.viewerSessionDao().deleteAll()
            db.viewerDao().deleteAll()
            db.subscriptionCodeDao().deleteAll()
            if (payload.includeMessages) db.messageDao().deleteAll()
            db.notificationDao().deleteAll()
            db.statisticsDao().deleteAll()
            db.viewerBehaviorDao().deleteAll()

            val authSettings = db.settingsDao().getAll().filter { it.key.startsWith("auth_") }
            db.settingsDao().deleteAll()
            db.settingsDao().upsertAll(authSettings)
            db.settingsDao().upsertAll(payload.settings)

            payload.categories.forEach { db.categoryDao().insert(it) }
            payload.series.forEach { db.seriesDao().insert(it) }
            payload.seasons.forEach { db.seasonDao().insert(it) }
            payload.episodes.forEach { db.episodeDao().insert(it) }
            payload.movies.forEach { db.movieDao().insert(it) }
            payload.programs.forEach { db.programDao().insert(it) }
            payload.liveChannels.forEach { db.liveChannelDao().insert(it) }
            payload.audioFiles.forEach { db.audioFileDao().insert(it) }
            payload.books.forEach { db.bookDao().insert(it) }
            payload.androidApps.forEach { db.androidAppDao().insert(it) }
            payload.posters.forEach { db.posterDao().insert(it) }
            payload.heroSlides.forEach { db.heroSlideDao().insert(it) }
            payload.mediaFiles.forEach { db.mediaFileDao().insert(it) }
            payload.viewers.forEach { db.viewerDao().insert(it) }
            payload.subscriptionCodes.forEach { db.subscriptionCodeDao().insert(it) }
            if (payload.includeMessages) payload.messages.forEach { db.messageDao().insert(it) }
            payload.notifications.forEach { db.notificationDao().insert(it) }
            payload.viewingPolicy?.let { db.viewingPolicyDao().upsert(it) }
            payload.statistics.forEach { db.statisticsDao().upsert(it) }
            payload.viewerBehaviorEvents.forEach { db.viewerBehaviorDao().insert(it) }
        }
        ensureInitialized()
        logActivity("استعادة نسخة احتياطية", "تم استيراد قاعدة البيانات بنجاح", level = "SECURITY")
    }

    companion object {
        const val KEY_IDENTITY_JSON = "lounge_identity_json"
        const val KEY_OCCASION_JSON = "lounge_occasion_json"
        const val KEY_SERVER_JSON = "lounge_server_json"
        const val KEY_EPISODE_DISPLAY_JSON = "lounge_episode_display_json"
        const val KEY_HERO_SLIDER_JSON = "lounge_hero_slider_json"
        const val KEY_ICON_CONFIG_JSON = "lounge_icon_config_json"
        const val KEY_FALLBACK_IMAGES_JSON = "lounge_fallback_images_json"
        const val KEY_STUDIO_OVERLAY_JSON = "lounge_studio_overlay_json"
        const val KEY_VIEWER_CONTROL_JSON = "lounge_viewer_control_json"

        val SERIES_SUBCATEGORIES = listOf(
            "المسلسلات اليمنية",
            "المسلسلات العربية",
            "المسلسلات التركية",
            "المسلسلات الهندية",
            "المسلسلات الأجنبية",
            "المسلسلات التاريخية"
        )

        val MOVIE_SUBCATEGORIES = listOf(
            "الأفلام العربية",
            "الأفلام الهندية",
            "الأفلام التركية",
            "الأفلام الأجنبية",
            "الأفلام التاريخية",
            "الأفلام الوثائقية"
        )

        val APP_SUBCATEGORIES = listOf(
            "تطبيقات التواصل الاجتماعي",
            "تطبيقات المراسلة",
            "تطبيقات خدمية",
            "تطبيقات الذكاء الاصطناعي",
            "تطبيقات التصميم",
            "تطبيقات التعليم",
            "تطبيقات متنوعه"
        )

        fun generateRandomCode(prefix: String = "ABT"): String {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val part = (1..6).map { chars[(Math.random() * chars.length).toInt().coerceIn(0, chars.lastIndex)] }.joinToString("")
            return "$prefix-$part"
        }

        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity(slug = "ramadan_series", title = "مسلسلات رمضان", sectionType = "SERIES", iconKey = "crescent", sortOrder = 1, description = "أحدث إنتاجات ومسلسلات الموسم الرمضاني", displayStyle = "CAROUSEL"),
            CategoryEntity(slug = "new_episodes", title = "الحلقات الجديدة المضافة", sectionType = "EPISODES", iconKey = "new_episodes", sortOrder = 2, description = "أحدث الحلقات المضافة تلقائياً عبر جميع المسلسلات", displayStyle = "CAROUSEL"),
            CategoryEntity(slug = "series", title = "المسلسلات", sectionType = "SERIES", iconKey = "tv", sortOrder = 3, description = "المسلسلات اليمنية والعربية والتركية والهندية والأجنبية والتاريخية", displayStyle = "GRID"),
            CategoryEntity(slug = "movies", title = "الأفلام", sectionType = "MOVIES", iconKey = "movie", sortOrder = 4, description = "الأفلام العربية والهندية والتركية والأجنبية والتاريخية والوثائقية", displayStyle = "GRID"),
            CategoryEntity(slug = "anime", title = "الأنمي", sectionType = "SERIES", iconKey = "sparkles", sortOrder = 5, description = "مسلسلات وأفلام الأنمي المترجمة والمدبلجة", displayStyle = "GRID"),
            CategoryEntity(slug = "wrestling", title = "المصارعة", sectionType = "PROGRAMS", iconKey = "sports", sortOrder = 6, description = "عروض ومهرجانات المصارعة الحرة", displayStyle = "WIDE"),
            CategoryEntity(slug = "tv_programs", title = "البرامج التلفزيونية", sectionType = "PROGRAMS", iconKey = "broadcast", sortOrder = 7, description = "البرامج الحوارية والوثائقية والترفيهية", displayStyle = "WIDE"),
            CategoryEntity(slug = "live_tv", title = "البث المباشر", sectionType = "LIVE", iconKey = "live", sortOrder = 8, description = "القنوات التلفزيونية والرياضية المباشرة", displayStyle = "WIDE"),
            CategoryEntity(slug = "variety", title = "المنوعات", sectionType = "PROGRAMS", iconKey = "star", sortOrder = 9, description = "مختارات ومنوعات ترفيهية", displayStyle = "GRID"),
            CategoryEntity(slug = "comedy", title = "الكوميديا", sectionType = "PROGRAMS", iconKey = "comedy", sortOrder = 10, description = "مسرحيات ومقاطع الكوميديا", displayStyle = "GRID"),
            CategoryEntity(slug = "quran", title = "القرآن الكريم", sectionType = "AUDIO", iconKey = "quran", sortOrder = 11, description = "تلاوات خاشعة بأصوات كبار القراء", displayStyle = "LIST"),
            CategoryEntity(slug = "audio", title = "الصوتيات", sectionType = "AUDIO", iconKey = "audio", sortOrder = 12, description = "المكتبة الصوتية والبودكاست والأناشيد", displayStyle = "LIST"),
            CategoryEntity(slug = "android_apps", title = "تطبيقات Android", sectionType = "APPS", iconKey = "android", sortOrder = 13, description = "تطبيقات وأدوات Android للتحميل المحلي", displayStyle = "GRID"),
            CategoryEntity(slug = "books", title = "الكتب", sectionType = "BOOKS", iconKey = "book", sortOrder = 14, description = "مكتبة الكتب الإلكترونية بصيغة PDF", displayStyle = "GRID"),
            CategoryEntity(slug = "cultural_library", title = "المكتبة الثقافية", sectionType = "BOOKS", iconKey = "library", sortOrder = 15, description = "موسوعات ومجلات وإصدارات ثقافية", displayStyle = "WIDE")
        )
    }
}
