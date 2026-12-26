package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AbotalalApplication
import com.example.data.db.*
import com.example.data.model.EpisodeDisplayConfig
import com.example.data.model.FallbackImagesConfig
import com.example.data.model.HeroSliderConfig
import com.example.data.model.LiveStudioOverlayConfig
import com.example.data.model.LoungeIconConfig
import com.example.data.model.LoungeIdentityConfig
import com.example.data.model.OccasionThemeConfig
import com.example.data.model.ServerRuntimeStatus
import com.example.data.model.ServerSettingsConfig
import com.example.data.model.ViewerAppControlConfig
import com.example.data.repository.AbotalalRepository
import com.example.media.ApkExtractedMetadata
import com.example.media.ApkMetadataExtractor
import com.example.media.FolderScanner
import com.example.media.ScannedMediaCandidate
import com.example.media.StorageStats
import com.example.media.StoredFileItem
import com.example.media.StreamCheckResult
import com.example.media.StreamValidator
import com.example.media.UploadProgressState
import com.example.media.VideoThumbnailExtractor
import com.example.media.YouTubePlaylistFetcher
import com.example.mikrotik.MikroTikActiveClient
import com.example.mikrotik.MikroTikTestResult
import com.example.network.DeviceMemoryInfo
import com.example.network.NetworkStatusInfo
import com.example.notifications.AppNotificationHelper
import com.example.server.ScreenBroadcastState
import com.example.server.StreamingForegroundService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.util.UUID

data class AuthUiState(
    val isLoading: Boolean = true,
    val isPasswordConfigured: Boolean = false,
    val isAuthenticated: Boolean = false,
    val errorMessage: String? = null
)

data class BatchEpisodeUploadItem(
    val uri: Uri,
    val episodeNumber: Int,
    val title: String,
    val progress: UploadProgressState
)

class AbotalalViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AbotalalApplication
    val repo = app.repository
    val storage = app.storageManager
    val security = app.securityManager
    val network = app.networkInfoProvider
    val mikrotik = app.mikroTikClient
    val streamValidator = app.streamValidator
    val backup = app.backupManager
    val server = app.streamingServer

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    val serverStatus: StateFlow<ServerRuntimeStatus> = server.status

    val categories: StateFlow<List<CategoryEntity>> = repo.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSeries: StateFlow<List<SeriesEntity>> = repo.series
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentEpisodes: StateFlow<List<EpisodeEntity>> = repo.recentEpisodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMovies: StateFlow<List<MovieEntity>> = repo.movies
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPrograms: StateFlow<List<ProgramEntity>> = repo.programs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLiveChannels: StateFlow<List<LiveChannelEntity>> = repo.liveChannels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAudio: StateFlow<List<AudioFileEntity>> = repo.audioFiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBooks: StateFlow<List<BookEntity>> = repo.books
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allApps: StateFlow<List<AndroidAppEntity>> = repo.androidApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val posters: StateFlow<List<PosterEntity>> = repo.posters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val viewers: StateFlow<List<ViewerEntity>> = repo.viewers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSessions: StateFlow<List<ViewerSessionEntity>> = repo.activeSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val messages: StateFlow<List<MessageEntity>> = repo.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadMessagesCount: StateFlow<Int> = repo.unreadMessagesCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val notifications: StateFlow<List<NotificationEntity>> = repo.notifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statistics: StateFlow<List<StatisticsEntity>> = repo.statistics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repo.activityLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val viewingPolicy: StateFlow<ViewingPolicyEntity> = repo.viewingPolicy
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ViewingPolicyEntity())

    val identityConfig: StateFlow<LoungeIdentityConfig> = repo.loungeIdentity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LoungeIdentityConfig())

    val occasionConfig: StateFlow<OccasionThemeConfig> = repo.occasionTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OccasionThemeConfig())

    val serverSettings: StateFlow<ServerSettingsConfig> = repo.serverSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ServerSettingsConfig())

    val heroSlides: StateFlow<List<HeroSlideEntity>> = repo.heroSlides
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptionCodes: StateFlow<List<SubscriptionCodeEntity>> = repo.subscriptionCodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val behaviorEvents: StateFlow<List<ViewerBehaviorEventEntity>> = repo.behaviorEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val episodeDisplayConfig: StateFlow<EpisodeDisplayConfig> = repo.episodeDisplayConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EpisodeDisplayConfig())

    val heroSliderConfig: StateFlow<HeroSliderConfig> = repo.heroSliderConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HeroSliderConfig())

    val iconConfig: StateFlow<LoungeIconConfig> = repo.iconConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LoungeIconConfig())

    val fallbackImages: StateFlow<FallbackImagesConfig> = repo.fallbackImages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FallbackImagesConfig())

    val liveStudioOverlay: StateFlow<LiveStudioOverlayConfig> = repo.liveStudioOverlay
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LiveStudioOverlayConfig())

    val viewerAppControl: StateFlow<ViewerAppControlConfig> = repo.viewerAppControl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ViewerAppControlConfig())

    val screenBroadcastState: StateFlow<ScreenBroadcastState> = app.screenBroadcastManager.state

    val screenLatestFrame: StateFlow<ByteArray?> = app.screenBroadcastManager.latestFrame

    val topEpisodes: StateFlow<List<EpisodeEntity>> = repo.observeTopEpisodes(10)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _memoryInfo = MutableStateFlow(network.getMemoryInfo())
    val memoryInfo: StateFlow<DeviceMemoryInfo> = _memoryInfo.asStateFlow()

    private val _storageStats = MutableStateFlow(storage.getStorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _networkInfo = MutableStateFlow(network.getNetworkStatus())
    val networkInfo: StateFlow<NetworkStatusInfo> = _networkInfo.asStateFlow()

    private val _currentFolder = MutableStateFlow("")
    val currentFolder: StateFlow<String> = _currentFolder.asStateFlow()

    private val _folderFiles = MutableStateFlow<List<StoredFileItem>>(emptyList())
    val folderFiles: StateFlow<List<StoredFileItem>> = _folderFiles.asStateFlow()

    private val _orphanedFiles = MutableStateFlow<List<StoredFileItem>>(emptyList())
    val orphanedFiles: StateFlow<List<StoredFileItem>> = _orphanedFiles.asStateFlow()

    private val _activeUpload = MutableStateFlow<UploadProgressState?>(null)
    val activeUpload: StateFlow<UploadProgressState?> = _activeUpload.asStateFlow()

    private val _batchEpisodeUploads = MutableStateFlow<List<BatchEpisodeUploadItem>>(emptyList())
    val batchEpisodeUploads: StateFlow<List<BatchEpisodeUploadItem>> = _batchEpisodeUploads.asStateFlow()

    private val _mikrotikTestResult = MutableStateFlow<MikroTikTestResult?>(null)
    val mikrotikTestResult: StateFlow<MikroTikTestResult?> = _mikrotikTestResult.asStateFlow()

    private val _mikrotikRulesStatus = MutableStateFlow<com.example.mikrotik.MikroTikRulesStatus?>(null)
    val mikrotikRulesStatus: StateFlow<com.example.mikrotik.MikroTikRulesStatus?> = _mikrotikRulesStatus.asStateFlow()

    private val _mikrotikBusy = MutableStateFlow(false)
    val mikrotikBusy: StateFlow<Boolean> = _mikrotikBusy.asStateFlow()

    private val _mikrotikClients = MutableStateFlow<List<MikroTikActiveClient>>(emptyList())
    val mikrotikClients: StateFlow<List<MikroTikActiveClient>> = _mikrotikClients.asStateFlow()

    private val _streamCheckResult = MutableStateFlow<StreamCheckResult?>(null)
    val streamCheckResult: StateFlow<StreamCheckResult?> = _streamCheckResult.asStateFlow()

    private val _scannedCandidates = MutableStateFlow<List<ScannedMediaCandidate>>(emptyList())
    val scannedCandidates: StateFlow<List<ScannedMediaCandidate>> = _scannedCandidates.asStateFlow()

    private val _isScanningFolder = MutableStateFlow(false)
    val isScanningFolder: StateFlow<Boolean> = _isScanningFolder.asStateFlow()

    private val _folderImportStatus = MutableStateFlow<String?>(null)
    val folderImportStatus: StateFlow<String?> = _folderImportStatus.asStateFlow()

    private val _isSyncingPlaylist = MutableStateFlow(false)
    val isSyncingPlaylist: StateFlow<Boolean> = _isSyncingPlaylist.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var uploadJob: Job? = null
    private var batchJob: Job? = null

    init {
        viewModelScope.launch {
            repo.ensureInitialized()
            val configured = security.isPasswordConfigured.first()
            val token = security.activeAdminToken.first()
            _authState.value = AuthUiState(
                isLoading = false,
                isPasswordConfigured = configured,
                isAuthenticated = configured && !token.isNullOrBlank()
            )
            val serverCfg = repo.getServerSettingsSnapshot()
            if (serverCfg.autoStartOnLaunch && !server.status.value.isRunning) {
                StreamingForegroundService.startServer(app, serverCfg.httpPort)
            }
        }
        startSystemTelemetryTicker()
        startYoutubePlaylistAutoSyncLoop()
        refreshFiles()
    }

    private fun startYoutubePlaylistAutoSyncLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            delay(15_000L)
            while (isActive) {
                runCatching { syncAllAutoYoutubePlaylists(silent = true) }
                delay(30 * 60_000L) // every 30 minutes
            }
        }
    }

    private fun startSystemTelemetryTicker() {
        viewModelScope.launch {
            while (isActive) {
                _memoryInfo.value = network.getMemoryInfo()
                _storageStats.value = storage.getStorageStats()
                _networkInfo.value = network.getNetworkStatus()
                delay(2000L)
            }
        }
    }

    fun clearToast() { _toastMessage.value = null }
    fun showToast(msg: String) { _toastMessage.value = msg }

    // Auth
    fun setupPassword(password: String, confirm: String) {
        if (password.length < 4) {
            _authState.value = _authState.value.copy(errorMessage = "كلمة المرور يجب أن تكون 4 أحرف على الأقل")
            return
        }
        if (password != confirm) {
            _authState.value = _authState.value.copy(errorMessage = "كلمتا المرور غير متطابقتين")
            return
        }
        viewModelScope.launch {
            security.setupAdminPassword(password)
            repo.logActivity("إعداد كلمة مرور الإدارة", "تم تأمين لوحة التحكم", level = "SECURITY")
            _authState.value = AuthUiState(isLoading = false, isPasswordConfigured = true, isAuthenticated = true)
        }
    }

    fun login(password: String) {
        viewModelScope.launch {
            val token = security.verifyAdminPassword(password)
            if (token != null) {
                repo.logActivity("تسجيل دخول الإدارة", "دخول ناجح", level = "SECURITY")
                _authState.value = AuthUiState(isLoading = false, isPasswordConfigured = true, isAuthenticated = true)
            } else {
                repo.logActivity("محاولة دخول فاشلة", "كلمة مرور غير صحيحة", level = "SECURITY")
                _authState.value = _authState.value.copy(errorMessage = "كلمة المرور غير صحيحة")
            }
        }
    }

    fun changeAdminPassword(current: String, next: String) {
        if (next.length < 4) {
            showToast("كلمة المرور الجديدة قصيرة جداً")
            return
        }
        viewModelScope.launch {
            val ok = security.changePassword(current, next)
            if (ok) {
                repo.logActivity("تغيير كلمة مرور الإدارة", "تم التحديث بنجاح", level = "SECURITY")
                showToast("تم تغيير كلمة المرور وتحديث الجلسة")
            } else {
                showToast("كلمة المرور الحالية غير صحيحة")
            }
        }
    }

    fun logoutAllAdminSessions() {
        viewModelScope.launch {
            security.logoutAllSessions()
            repo.logActivity("تسجيل خروج شامل", "تم إنهاء جميع جلسات الإدارة", level = "SECURITY")
            _authState.value = _authState.value.copy(isAuthenticated = false, errorMessage = null)
        }
    }

    // Server Controls
    fun startServer() {
        viewModelScope.launch {
            val cfg = repo.getServerSettingsSnapshot()
            StreamingForegroundService.startServer(app, cfg.httpPort)
        }
    }

    fun stopServer() {
        StreamingForegroundService.stopServer(app)
    }

    fun restartServer() {
        StreamingForegroundService.restartServer(app)
    }

    fun testServerHealth() {
        viewModelScope.launch {
            val st = server.status.value
            val net = network.getNetworkStatus()
            _networkInfo.value = net
            if (!st.isRunning) {
                showToast("الخادم متوقف حالياً. اضغط تشغيل لبدء البث على ${net.localIpv4}:${st.port}")
            } else {
                showToast("الخادم يعمل بنجاح على ${st.loungeUrl} | الشبكة: ${net.transportLabel}")
            }
        }
    }

    // Categories
    fun addCategory(
        title: String,
        sectionType: String,
        description: String,
        accessType: String = "FREE",
        displayStyle: String = "GRID",
        iconKey: String = "star",
        customIconPath: String = "",
        iconSizeDp: Int = 44,
        iconRadiusDp: Int = 12,
        iconBorderWidthDp: Int = 1,
        iconBorderColorHex: String = "#FFFFFF",
        iconBgColorHex: String = ""
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val order = (categories.value.maxOfOrNull { it.sortOrder } ?: 14) + 1
            val slug = "custom_${System.currentTimeMillis()}"
            repo.saveCategory(
                CategoryEntity(
                    slug = slug,
                    title = title.trim(),
                    sectionType = sectionType,
                    iconKey = iconKey,
                    customIconPath = customIconPath,
                    iconSizeDp = iconSizeDp,
                    iconRadiusDp = iconRadiusDp,
                    iconBorderWidthDp = iconBorderWidthDp,
                    iconBorderColorHex = iconBorderColorHex,
                    iconBgColorHex = iconBgColorHex,
                    description = description.trim(),
                    accessType = accessType,
                    displayStyle = displayStyle,
                    sortOrder = order
                )
            )
            server.pushThemeUpdateToClients()
            showToast("تمت إضافة القسم بنجاح")
        }
    }

    fun updateCategory(cat: CategoryEntity) {
        viewModelScope.launch { repo.updateCategory(cat) }
    }

    fun moveCategoryOrder(cat: CategoryEntity, delta: Int) {
        viewModelScope.launch {
            val list = categories.value.sortedBy { it.sortOrder }.toMutableList()
            val idx = list.indexOfFirst { it.id == cat.id }
            val target = idx + delta
            if (idx in list.indices && target in list.indices) {
                val other = list[target]
                repo.updateCategory(cat.copy(sortOrder = other.sortOrder))
                repo.updateCategory(other.copy(sortOrder = cat.sortOrder))
            }
        }
    }

    // Series, Seasons, Episodes
    fun observeSeasons(seriesId: Long) = repo.observeSeasons(seriesId)
    fun observeEpisodes(seriesId: Long) = repo.observeEpisodesBySeries(seriesId)

    fun saveSeries(series: SeriesEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val isNewRecord = series.id == 0L
            val id = repo.saveSeries(series)
            repo.logActivity("حفظ مسلسل", series.title)
            if (isNewRecord) {
                repo.maybeAutoNotifyNewContent(
                    type = "NEW_SERIES",
                    title = "مسلسل جديد: ${series.title}",
                    body = "${series.subCategory} • ${series.translationType} • ${series.releaseYear}",
                    categoryId = series.categoryId,
                    contentType = "SERIES",
                    contentId = id
                )?.let { notif ->
                    server.pushNotificationToClients(notif)
                    AppNotificationHelper.postContentNotification(app, notif.id.toInt() + 1000, notif.title, notif.body, "SERIES", id)
                }
            }
            onSaved(id)
        }
    }

    fun deleteSeries(series: SeriesEntity) {
        viewModelScope.launch {
            repo.deleteSeries(series)
            repo.logActivity("حذف مسلسل", series.title)
        }
    }

    fun addSeason(seriesId: Long, seasonNumber: Int, title: String) {
        viewModelScope.launch {
            repo.saveSeason(
                SeasonEntity(
                    seriesId = seriesId,
                    seasonNumber = seasonNumber,
                    title = title.ifBlank { "الموسم $seasonNumber" },
                    sortOrder = seasonNumber
                )
            )
        }
    }

    fun updateSeason(season: SeasonEntity) {
        viewModelScope.launch { repo.saveSeason(season) }
    }

    fun deleteSeason(season: SeasonEntity) {
        viewModelScope.launch { repo.deleteSeason(season) }
    }

    fun saveEpisode(episode: EpisodeEntity) {
        viewModelScope.launch {
            val isNewEp = episode.id == 0L
            val id = repo.saveEpisode(episode)
            repo.logActivity("حفظ حلقة", "ح${episode.episodeNumber} - ${episode.title}")
            if (isNewEp) {
                val parentSeries = repo.getSeriesById(episode.seriesId)
                repo.maybeAutoNotifyNewContent(
                    type = "NEW_EPISODE",
                    title = "حلقة جديدة: ${parentSeries?.title ?: "مسلسل"} - الحلقة ${episode.episodeNumber}",
                    body = episode.title,
                    categoryId = parentSeries?.categoryId,
                    contentType = "SERIES",
                    contentId = episode.seriesId
                )?.let { notif ->
                    server.pushNotificationToClients(notif)
                    AppNotificationHelper.postContentNotification(app, (id + 2000).toInt(), notif.title, notif.body, "SERIES", episode.seriesId)
                }
            }
        }
    }

    fun deleteEpisode(episode: EpisodeEntity) {
        viewModelScope.launch { repo.deleteEpisode(episode) }
    }

    fun syncSeriesYoutubePlaylist(seriesId: Long, customPlaylistUrl: String? = null, silent: Boolean = false) {
        viewModelScope.launch {
            val series = repo.getSeriesById(seriesId) ?: return@launch
            val urlToSync = customPlaylistUrl?.trim()?.ifBlank { series.youtubePlaylistUrl } ?: series.youtubePlaylistUrl
            if (urlToSync.isBlank()) {
                if (!silent) showToast("أضف رابط قائمة تشغيل YouTube أولاً لهذا المسلسل")
                return@launch
            }
            if (!silent) _isSyncingPlaylist.value = true
            val result = YouTubePlaylistFetcher.fetchPlaylist(urlToSync)
            if (result.error != null || result.videos.isEmpty()) {
                if (!silent) showToast(result.error ?: "لم يتم العثور على فيديوهات في القائمة")
                _isSyncingPlaylist.value = false
                return@launch
            }

            val seasons = repo.getSeasonsSnapshot(seriesId)
            val defaultSeasonId = seasons.firstOrNull()?.id
                ?: repo.saveSeason(SeasonEntity(seriesId = seriesId, seasonNumber = 1, title = "الموسم 1"))
            val existingEpisodes = repo.getEpisodesBySeriesSnapshot(seriesId)
            val existingYtIds = existingEpisodes.mapNotNull { it.youtubeVideoId.takeIf(String::isNotBlank) }.toMutableSet()
            var nextEpNum = (existingEpisodes.maxOfOrNull { it.episodeNumber } ?: 0) + 1
            var addedCount = 0

            for (vid in result.videos) {
                if (vid.videoId in existingYtIds) continue
                val ep = EpisodeEntity(
                    seriesId = seriesId,
                    seasonId = defaultSeasonId,
                    episodeNumber = nextEpNum,
                    title = vid.title,
                    description = vid.description.take(400),
                    thumbnailPath = vid.thumbnailUrl,
                    videoPath = "",
                    qualityLabel = "HD",
                    status = "ACTIVE",
                    accessType = series.accessType,
                    sourceType = "YOUTUBE",
                    videoUrl = vid.url,
                    youtubeVideoId = vid.videoId,
                    downloadEnabled = series.downloadEnabled,
                    downloadAccessType = series.downloadAccessType
                )
                val epId = repo.saveEpisode(ep)
                existingYtIds.add(vid.videoId)
                addedCount++
                nextEpNum++

                repo.maybeAutoNotifyNewContent(
                    type = "NEW_EPISODE",
                    title = "حلقة جديدة من YouTube: ${series.title} - ح${ep.episodeNumber}",
                    body = ep.title,
                    categoryId = series.categoryId,
                    contentType = "SERIES",
                    contentId = seriesId
                )?.let { notif ->
                    server.pushNotificationToClients(notif)
                    AppNotificationHelper.postContentNotification(app, (epId + 8000).toInt(), notif.title, notif.body, "SERIES", seriesId)
                }
            }

            repo.saveSeries(
                series.copy(
                    youtubePlaylistUrl = urlToSync,
                    playlistLastSyncAt = System.currentTimeMillis()
                )
            )
            repo.logActivity("مزامنة قائمة YouTube", "${series.title}: إضافة $addedCount حلقة جديدة (الإجمالي ${result.videos.size})")
            if (!silent) {
                _isSyncingPlaylist.value = false
                showToast(
                    if (addedCount > 0) "تمت إضافة $addedCount حلقة جديدة من قائمة YouTube بنجاح"
                    else "القائمة محدّثة بالكامل (${result.videos.size} فيديو — لا توجد حلقات جديدة)"
                )
            }
        }
    }

    private suspend fun syncAllAutoYoutubePlaylists(silent: Boolean = true) {
        val autoSeries = repo.getAllSeriesSnapshot().filter {
            it.youtubePlaylistUrl.isNotBlank() && it.playlistAutoSyncEnabled
        }
        autoSeries.forEach { s ->
            syncSeriesYoutubePlaylist(s.id, s.youtubePlaylistUrl, silent = silent)
        }
    }

    fun uploadBatchEpisodes(
        seriesId: Long,
        seasonId: Long,
        startEpisodeNumber: Int,
        qualityLabel: String,
        accessType: String,
        uris: List<Uri>
    ) {
        if (uris.isEmpty()) return
        batchJob?.cancel()
        val initial = uris.mapIndexed { i, uri ->
            val epNum = startEpisodeNumber + i
            BatchEpisodeUploadItem(
                uri = uri,
                episodeNumber = epNum,
                title = "الحلقة $epNum",
                progress = UploadProgressState("الحلقة $epNum", 0L, 0L)
            )
        }
        _batchEpisodeUploads.value = initial

        batchJob = viewModelScope.launch {
            val maxMb = repo.getServerSettingsSnapshot().maxUploadSizeMb
            for ((index, item) in initial.withIndex()) {
                if (!isActive) break
                try {
                    val media = storage.importFromSafUri(
                        uri = item.uri,
                        targetFolder = "videos",
                        maxSizeMb = maxMb
                    ) { prog ->
                        _batchEpisodeUploads.update { list ->
                            list.toMutableList().also { mut ->
                                if (index < mut.size) mut[index] = mut[index].copy(progress = prog)
                            }
                        }
                    }
                    repo.saveMediaFile(media.copy(linkedContentType = "EPISODE"))
                    repo.saveEpisode(
                        EpisodeEntity(
                            seriesId = seriesId,
                            seasonId = seasonId,
                            episodeNumber = item.episodeNumber,
                            title = item.title,
                            videoPath = media.relativePath,
                            fileSizeBytes = media.sizeBytes,
                            qualityLabel = qualityLabel,
                            accessType = accessType
                        )
                    )
                } catch (e: CancellationException) {
                    showToast("تم إلغاء رفع الحلقات المتعدد")
                    break
                } catch (t: Throwable) {
                    _batchEpisodeUploads.update { list ->
                        list.toMutableList().also { mut ->
                            if (index < mut.size) {
                                mut[index] = mut[index].copy(
                                    progress = mut[index].progress.copy(error = t.localizedMessage ?: "فشل الرفع")
                                )
                            }
                        }
                    }
                }
            }
            refreshFiles()
            showToast("انتهت مهمة رفع الحلقات")
        }
    }

    fun cancelBatchEpisodeUpload() {
        batchJob?.cancel()
        _batchEpisodeUploads.value = emptyList()
    }

    // Movies, Programs, Live, Audio, Books, Apps
    fun saveMovie(movie: MovieEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val isNewRec = movie.id == 0L
            val id = repo.saveMovie(movie)
            repo.logActivity("حفظ فيلم", movie.title)
            if (isNewRec) {
                repo.maybeAutoNotifyNewContent(
                    type = "NEW_CONTENT",
                    title = "فيلم جديد: ${movie.title}",
                    body = "${movie.subCategory} • ${movie.translationType} • ${movie.releaseYear}",
                    categoryId = movie.categoryId,
                    contentType = "MOVIE",
                    contentId = id
                )?.let { notif ->
                    server.pushNotificationToClients(notif)
                    AppNotificationHelper.postContentNotification(app, (id + 3000).toInt(), notif.title, notif.body, "MOVIE", id)
                }
            }
            onSaved()
        }
    }
    fun deleteMovie(movie: MovieEntity) { viewModelScope.launch { repo.deleteMovie(movie) } }

    fun saveProgram(program: ProgramEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val isNewRec = program.id == 0L
            val id = repo.saveProgram(program)
            repo.logActivity("حفظ برنامج/محتوى", program.title)
            if (isNewRec) {
                repo.maybeAutoNotifyNewContent(
                    type = "NEW_CONTENT",
                    title = "محتوى جديد: ${program.title}",
                    body = program.genre.ifBlank { "تمت الإضافة في الاستراحة" },
                    categoryId = program.categoryId,
                    contentType = "PROGRAM",
                    contentId = id
                )?.let { notif ->
                    server.pushNotificationToClients(notif)
                    AppNotificationHelper.postContentNotification(app, (id + 4000).toInt(), notif.title, notif.body, "PROGRAM", id)
                }
            }
            onSaved()
        }
    }
    fun deleteProgram(program: ProgramEntity) { viewModelScope.launch { repo.deleteProgram(program) } }

    fun saveLiveChannel(channel: LiveChannelEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val isNewRec = channel.id == 0L
            val id = repo.saveLiveChannel(channel)
            repo.logActivity("حفظ قناة بث", channel.name)
            if (isNewRec && channel.isStreamingEnabled) {
                repo.maybeAutoNotifyNewContent(
                    type = "LIVE",
                    title = "بث مباشر: ${channel.name}",
                    body = channel.description.ifBlank { "القناة متاحة الآن للمشاهدة المباشرة" },
                    categoryId = channel.categoryId,
                    contentType = "LIVE",
                    contentId = id
                )?.let { notif ->
                    server.pushNotificationToClients(notif)
                    AppNotificationHelper.postContentNotification(app, (id + 5000).toInt(), notif.title, notif.body, "LIVE", id)
                }
            }
            onSaved()
        }
    }
    fun deleteLiveChannel(channel: LiveChannelEntity) { viewModelScope.launch { repo.deleteLiveChannel(channel) } }

    fun testLiveStreamUrl(url: String, declaredType: String) {
        viewModelScope.launch {
            _streamCheckResult.value = streamValidator.probeStreamUrl(url, declaredType)
        }
    }
    fun clearStreamCheckResult() { _streamCheckResult.value = null }

    fun saveAudio(audio: AudioFileEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val isNewRec = audio.id == 0L
            val id = repo.saveAudio(audio)
            repo.logActivity("حفظ صوتية", audio.title)
            if (isNewRec) {
                repo.maybeAutoNotifyNewContent(
                    type = "NEW_CONTENT",
                    title = "صوتية جديدة: ${audio.title}",
                    body = audio.artistOrReciter.ifBlank { "مكتبة الصوتيات والقرآن الكريم" },
                    categoryId = audio.categoryId,
                    contentType = "AUDIO",
                    contentId = id
                )?.let { server.pushNotificationToClients(it) }
            }
            onSaved()
        }
    }
    fun deleteAudio(audio: AudioFileEntity) { viewModelScope.launch { repo.deleteAudio(audio) } }

    fun saveBook(book: BookEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val isNewRec = book.id == 0L
            val id = repo.saveBook(book)
            repo.logActivity("حفظ كتاب", book.title)
            if (isNewRec) {
                repo.maybeAutoNotifyNewContent(
                    type = "NEW_CONTENT",
                    title = "كتاب جديد: ${book.title}",
                    body = book.author.ifBlank { "المكتبة الثقافية" },
                    categoryId = book.categoryId,
                    contentType = "BOOK",
                    contentId = id
                )?.let { server.pushNotificationToClients(it) }
            }
            onSaved()
        }
    }
    fun deleteBook(book: BookEntity) { viewModelScope.launch { repo.deleteBook(book) } }

    fun saveAndroidApp(item: AndroidAppEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val isNewRec = item.id == 0L
            val updatedItem = item.copy(updatedAt = System.currentTimeMillis())
            val id = repo.saveAndroidApp(updatedItem)
            repo.logActivity("حفظ تطبيق", updatedItem.name)
            if (isNewRec || updatedItem.hasUpdate) {
                val nTitle = if (updatedItem.hasUpdate && !isNewRec) "تحديث متاح: ${updatedItem.name} v${updatedItem.versionName}" else "تطبيق جديد: ${updatedItem.name}"
                val nBody = updatedItem.changelog.ifBlank { updatedItem.subCategory }
                repo.maybeAutoNotifyNewContent(
                    type = "NEW_CONTENT",
                    title = nTitle,
                    body = nBody,
                    categoryId = updatedItem.categoryId,
                    contentType = "APP",
                    contentId = id
                )?.let { notif ->
                    server.pushNotificationToClients(notif)
                    AppNotificationHelper.postContentNotification(app, (id + 6000).toInt(), notif.title, notif.body, "APP", id)
                }
            }
            onSaved()
        }
    }
    fun deleteAndroidApp(item: AndroidAppEntity) { viewModelScope.launch { repo.deleteAndroidApp(item) } }

    fun extractApkInfo(relPath: String, onExtracted: (ApkExtractedMetadata) -> Unit) {
        viewModelScope.launch {
            val meta = ApkMetadataExtractor.extractFromLocalApk(app, storage, relPath)
            if (meta != null) {
                onExtracted(meta)
                showToast("تم استخراج بيانات APK: ${meta.appName} v${meta.versionName}")
            } else {
                showToast("تم رفع APK، تعذر قراءة بعض البيانات تلقائياً")
            }
        }
    }

    // File & SAF Import Management
    fun openFolder(relPath: String) {
        _currentFolder.value = relPath
        refreshFiles()
    }

    fun refreshFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val refs = repo.getAllReferencedMediaPaths()
            _folderFiles.value = storage.listFolder(_currentFolder.value, refs)
            _storageStats.value = storage.getStorageStats()
        }
    }

    fun scanOrphanedFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val refs = repo.getAllReferencedMediaPaths()
            val found = storage.findOrphanedFiles(refs)
            _orphanedFiles.value = found
            showToast(if (found.isEmpty()) "لا توجد ملفات غير مرتبطة بالمحتوى" else "تم اكتشاف ${found.size} ملف غير مرتبط")
        }
    }

    fun importFileViaSaf(
        uri: Uri,
        targetFolder: String,
        onImported: (MediaFileEntity) -> Unit = {}
    ) {
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            try {
                val maxMb = repo.getServerSettingsSnapshot().maxUploadSizeMb
                val savedMedia = storage.importFromSafUri(uri, targetFolder, maxMb) { prog ->
                    _activeUpload.value = prog
                }
                repo.saveMediaFile(savedMedia)
                refreshFiles()
                onImported(savedMedia)
                delay(700)
                _activeUpload.value = null
            } catch (e: CancellationException) {
                _activeUpload.value = null
                showToast("تم إلغاء الرفع")
            } catch (t: Throwable) {
                _activeUpload.value = null
                showToast(t.localizedMessage ?: "فشل استيراد الملف")
            }
        }
    }

    fun cancelActiveUpload() {
        uploadJob?.cancel()
        _activeUpload.value = null
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        if (storage.createFolder(_currentFolder.value, name)) {
            refreshFiles()
            showToast("تم إنشاء المجلد")
        }
    }

    fun renameStoredFile(relPath: String, newName: String) {
        val renamed = storage.renameFile(relPath, newName)
        if (renamed != null) {
            refreshFiles()
            showToast("تمت إعادة التسمية")
        }
    }

    fun moveStoredFile(relPath: String, targetFolder: String) {
        val moved = storage.moveFile(relPath, targetFolder)
        if (moved != null) {
            refreshFiles()
            showToast("تم نقل الملف إلى $targetFolder")
        }
    }

    fun deleteStoredFile(relPath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (storage.deleteFile(relPath)) {
                repo.deleteMediaFileByPath(relPath)
                refreshFiles()
                scanOrphanedFiles()
            }
        }
    }

    // Identity, Posters & Occasions
    fun saveIdentity(config: LoungeIdentityConfig) {
        viewModelScope.launch {
            repo.saveLoungeIdentity(config)
            server.pushThemeUpdateToClients()
            repo.logActivity("تحديث هوية الاستراحة", config.loungeName)
            showToast("تم حفظ الهوية وتحديث واجهة المشاهدين فوراً")
        }
    }

    fun addPoster(poster: PosterEntity) {
        viewModelScope.launch { repo.savePoster(poster) }
    }

    fun deletePoster(poster: PosterEntity) {
        viewModelScope.launch { repo.deletePoster(poster) }
    }

    fun saveOccasion(config: OccasionThemeConfig) {
        viewModelScope.launch {
            repo.saveOccasionTheme(config)
            server.pushThemeUpdateToClients()
            repo.logActivity("تحديث المناسبات والزينة", if (config.enabled) config.activeOccasionName else "الوضع الأصلي")
            showToast("تم تطبيق إعدادات المناسبة على واجهة العملاء")
        }
    }

    fun restoreOriginalDesign() {
        saveOccasion(OccasionThemeConfig(enabled = false))
    }

    // Viewers Management
    fun toggleBlockViewer(viewer: ViewerEntity) {
        viewModelScope.launch {
            val nextBlocked = !viewer.isBlocked
            repo.updateViewer(viewer.copy(isBlocked = nextBlocked))
            if (nextBlocked) {
                repo.deactivateViewerSessions(viewer.id)
                server.disconnectViewer(viewer.id, "تم حظر وصول هذا الجهاز من قبل الإدارة")
            }
            repo.logActivity(if (nextBlocked) "حظر مشاهد" else "إلغاء حظر مشاهد", "${viewer.displayName} (${viewer.ipAddress})", level = "SECURITY")
        }
    }

    fun toggleChatBlockViewer(viewer: ViewerEntity) {
        viewModelScope.launch {
            repo.updateViewer(viewer.copy(isChatBlocked = !viewer.isChatBlocked))
        }
    }

    fun updateViewerSubscription(viewer: ViewerEntity, subType: String, allowed: Boolean) {
        viewModelScope.launch {
            repo.updateViewer(viewer.copy(subscriptionType = subType, isAllowed = allowed))
        }
    }

    fun updateViewerBlockedCategories(viewer: ViewerEntity, blockedIdsJson: String) {
        viewModelScope.launch {
            repo.updateViewer(viewer.copy(blockedCategoryIdsJson = blockedIdsJson))
        }
    }

    fun disconnectSession(session: ViewerSessionEntity) {
        viewModelScope.launch {
            repo.deactivateSession(session.id)
            server.disconnectViewer(session.viewerId, "تم فصل الجلسة من لوحة الإدارة")
            repo.logActivity("فصل جلسة", "${session.deviceName} (${session.ipAddress})")
        }
    }

    fun sendDirectAdminMessage(viewerId: Long, body: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            val msg = MessageEntity(
                viewerId = viewerId,
                senderType = "ADMIN",
                senderName = "الإدارة",
                recipientViewerId = viewerId,
                body = body.trim(),
                isRead = true
            )
            val id = repo.insertMessage(msg)
            repo.markConversationRead(viewerId)
            server.broadcastChatMessage(msg.copy(id = id))
        }
    }

    fun sendBroadcastAdminMessage(body: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            val msg = MessageEntity(
                viewerId = 0L,
                senderType = "ADMIN",
                senderName = "رسالة إدارية عامة",
                body = body.trim(),
                isBroadcast = true,
                isRead = true
            )
            val id = repo.insertMessage(msg)
            server.broadcastChatMessage(msg.copy(id = id))
            showToast("تم إرسال الرسالة العامة لجميع المتصلين")
        }
    }

    fun markConversationRead(viewerId: Long) {
        viewModelScope.launch { repo.markConversationRead(viewerId) }
    }

    fun deleteConversation(viewerId: Long) {
        viewModelScope.launch { repo.deleteConversation(viewerId) }
    }

    // Notifications
    fun createAndSendNotification(notification: NotificationEntity) {
        viewModelScope.launch {
            val withSent = notification.copy(sentAt = System.currentTimeMillis())
            val id = repo.saveNotification(withSent)
            val saved = withSent.copy(id = id)
            if (saved.isActive && (saved.scheduledAt == 0L || saved.scheduledAt <= System.currentTimeMillis())) {
                server.pushNotificationToClients(saved)
                AppNotificationHelper.postContentNotification(
                    app,
                    (id + 7000).toInt(),
                    saved.title,
                    saved.body,
                    saved.targetContentType,
                    saved.targetContentId
                )
            }
            repo.logActivity("إرسال إشعار", saved.title)
            showToast("تم حفظ وإرسال الإشعار")
        }
    }

    fun toggleNotification(n: NotificationEntity) {
        viewModelScope.launch { repo.saveNotification(n.copy(isActive = !n.isActive)) }
    }

    fun deleteNotification(n: NotificationEntity) {
        viewModelScope.launch { repo.deleteNotification(n) }
    }

    // Phase 3: Slider, Episode Display & Icon Config
    fun saveEpisodeDisplayConfig(config: EpisodeDisplayConfig) {
        viewModelScope.launch {
            repo.saveEpisodeDisplayConfig(config)
            server.pushThemeUpdateToClients()
            showToast("تم حفظ إعدادات عرض الحلقات")
        }
    }

    fun saveHeroSliderConfig(config: HeroSliderConfig) {
        viewModelScope.launch {
            repo.saveHeroSliderConfig(config)
            server.pushThemeUpdateToClients()
            showToast("تم تحديث إعدادات السلايدر الرئيسي")
        }
    }

    fun saveIconConfig(config: LoungeIconConfig) {
        viewModelScope.launch {
            repo.saveIconConfig(config)
            server.pushThemeUpdateToClients()
            showToast("تم حفظ إعدادات الأيقونات والشعار")
        }
    }

    fun saveFallbackImages(config: FallbackImagesConfig) {
        viewModelScope.launch {
            repo.saveFallbackImages(config)
            server.pushThemeUpdateToClients()
            repo.logActivity("تحديث الصور البديلة", "تم تحديث الصور الافتراضية للمحتوى")
            showToast("تم حفظ الصور البديلة وتطبيقها على الاستراحة وتطبيق المشاهد")
        }
    }

    fun saveViewerAppControl(config: ViewerAppControlConfig) {
        viewModelScope.launch {
            val stamped = config.copy(revision = System.currentTimeMillis())
            repo.saveViewerAppControl(stamped)
            server.pushViewerControlUpdate()
            server.pushThemeUpdateToClients()
            repo.logActivity("التحكم بتطبيق المستخدم", "تم حفظ وبث إعدادات تطبيق المشاهدين فوراً")
            showToast("تم حفظ إعدادات تطبيق المستخدم وتحديث جميع الأجهزة فوراً!")
        }
    }

    fun saveLiveStudioOverlay(config: LiveStudioOverlayConfig, pushNow: Boolean = true) {
        viewModelScope.launch {
            var updated = config.copy(studioRevision = System.currentTimeMillis())
            val liveCategories = repo.getCategoriesSnapshot()
            val liveCatId = liveCategories.firstOrNull { it.slug == "live_tv" }?.id
                ?: liveCategories.firstOrNull { it.sectionType == "LIVE" }?.id
                ?: liveCategories.firstOrNull()?.id
                ?: 1L
            val activeScheduled = updated.scheduleQueue.getOrNull(updated.activeScheduleIndex)?.takeIf { it.enabled }
            val effectiveType = activeScheduled?.sourceType ?: updated.activeSourceType
            val effectiveUrl = activeScheduled?.sourceUrl ?: updated.activeSourceUrl
            val effectiveLocalPath = activeScheduled?.localPath ?: updated.activeSourceLocalPath
            val effectiveTitle = activeScheduled?.title?.ifBlank { updated.studioTitle } ?: updated.studioTitle

            val studioStreamUrl = when (effectiveType) {
                "SCREEN" -> "/live/studio/screen.mjpg"
                "URL" -> effectiveUrl.trim()
                "LOCAL_VIDEO" -> if (effectiveLocalPath.isNotBlank()) {
                    "/media/asset?path=${java.net.URLEncoder.encode(effectiveLocalPath, "UTF-8")}"
                } else ""
                "AUDIO" -> effectiveUrl.trim().ifBlank {
                    if (effectiveLocalPath.isNotBlank()) {
                        "/media/asset?path=${java.net.URLEncoder.encode(effectiveLocalPath, "UTF-8")}"
                    } else ""
                }
                else -> effectiveUrl.trim()
            }
            val detectedSourceType = when (effectiveType) {
                "SCREEN" -> "STUDIO_MJPEG"
                "LOCAL_VIDEO" -> "MP4"
                "AUDIO" -> "AUDIO_STREAM"
                else -> StreamValidator.detectSourceType(studioStreamUrl, "HLS")
            }

            if (studioStreamUrl.isNotBlank()) {
                val existingCh = if (updated.studioChannelId > 0L) repo.getLiveChannelById(updated.studioChannelId) else null
                val chEntity = (existingCh ?: LiveChannelEntity(
                    categoryId = liveCatId,
                    name = effectiveTitle.ifBlank { "بث استوديو ABOTALAL TV" },
                    streamUrl = studioStreamUrl,
                    categoryGroup = "استوديو ABOTALAL",
                    qualityLabel = "LIVE"
                )).copy(
                    name = updated.studioTitle.ifBlank { effectiveTitle.ifBlank { "بث استوديو ABOTALAL TV" } },
                    description = updated.studioDescription,
                    streamUrl = studioStreamUrl,
                    sourceType = detectedSourceType,
                    logoPath = updated.logoPath,
                    isActive = true,
                    isStreamingEnabled = updated.isLiveOnAir,
                    qualityLabel = if (effectiveType == "SCREEN") "SCREEN LIVE" else "LIVE"
                )
                val chId = repo.saveLiveChannel(chEntity)
                updated = updated.copy(studioChannelId = chId)
            }

            repo.saveLiveStudioOverlay(updated)
            if (pushNow) {
                server.pushStudioOverlayUpdate()
            }
            app.screenBroadcastManager.updateSettings(
                fps = updated.screenFps,
                quality = updated.screenQuality,
                maxWidth = updated.screenMaxWidth
            )
            if (!pushNow) return@launch
            repo.logActivity("تحديث استوديو البث", "${updated.studioTitle} (${updated.activeSourceType})")
            showToast(if (updated.isLiveOnAir) "تم تحديث البث المباشر والشريط والشعار فوراً!" else "تم حفظ إعدادات الاستوديو")
        }
    }

    fun setScreenBroadcastPaused(paused: Boolean) {
        app.screenBroadcastManager.setPaused(paused)
    }

    fun stopScreenBroadcast() {
        StreamingForegroundService.stopScreenProjection(app)
        viewModelScope.launch {
            val cur = repo.getLiveStudioOverlaySnapshot()
            saveLiveStudioOverlay(cur.copy(isLiveOnAir = false))
        }
    }

    fun saveHeroSlide(slide: HeroSlideEntity) {
        viewModelScope.launch {
            repo.saveHeroSlide(slide)
            server.pushThemeUpdateToClients()
            showToast("تم حفظ شريحة السلايدر الرئيسي")
        }
    }

    fun deleteHeroSlide(slide: HeroSlideEntity) {
        viewModelScope.launch {
            repo.deleteHeroSlide(slide)
            server.pushThemeUpdateToClients()
        }
    }

    // Phase 3: Subscription Codes & Viewer Accounts
    fun generateSubscriptionCodes(
        count: Int,
        prefix: String,
        label: String,
        durationMinutes: Long,
        maxUses: Int
    ) {
        viewModelScope.launch {
            val cleanPrefix = prefix.trim().uppercase().ifBlank { "ABT" }
            var created = 0
            repeat(count.coerceIn(1, 50)) {
                val code = AbotalalRepository.generateRandomCode(cleanPrefix)
                runCatching {
                    repo.saveSubscriptionCode(
                        SubscriptionCodeEntity(
                            code = code,
                            label = label.trim().ifBlank { "اشتراك VIP" },
                            durationMinutes = durationMinutes.coerceAtLeast(0L),
                            maxUses = maxUses.coerceAtLeast(1),
                            isActive = true
                        )
                    )
                    created++
                }
            }
            repo.logActivity("توليد أكواد اشتراك", "تم توليد $created كود ($cleanPrefix)")
            showToast("تم توليد $created كود اشتراك بنجاح")
        }
    }

    fun toggleSubscriptionCode(code: SubscriptionCodeEntity) {
        viewModelScope.launch {
            repo.updateSubscriptionCode(code.copy(isActive = !code.isActive))
        }
    }

    fun deleteSubscriptionCode(code: SubscriptionCodeEntity) {
        viewModelScope.launch {
            repo.deleteSubscriptionCode(code)
        }
    }

    fun createOrUpdateViewerAccount(
        existingId: Long,
        displayName: String,
        phoneNumber: String,
        password: String,
        subscriptionType: String,
        durationMinutes: Long,
        canDownloadApps: Boolean,
        canDownloadBooks: Boolean,
        isAllowed: Boolean
    ) {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isBlank()) {
            showToast("أدخل رقم الهاتف أو اسم الدخول")
            return
        }
        viewModelScope.launch {
            val existing = if (existingId > 0L) repo.getViewerById(existingId) else repo.getViewerByPhone(cleanPhone)
            val now = System.currentTimeMillis()
            val expiresAt = if (durationMinutes > 0L) now + durationMinutes * 60_000L else (existing?.expiresAt ?: 0L)
            val hashAndSalt = if (password.isNotBlank()) {
                security.hashViewerPassword(password)
            } else null

            if (existing == null) {
                if (password.isBlank()) {
                    showToast("أدخل كلمة المرور للحساب الجديد")
                    return@launch
                }
                val viewer = ViewerEntity(
                    sessionToken = UUID.randomUUID().toString(),
                    displayName = displayName.trim().ifBlank { cleanPhone },
                    phoneNumber = cleanPhone,
                    passwordHash = hashAndSalt!!.first,
                    passwordSalt = hashAndSalt.second,
                    subscriptionType = subscriptionType,
                    canDownloadApps = canDownloadApps,
                    canDownloadBooks = canDownloadBooks,
                    isAllowed = isAllowed,
                    expiresAt = expiresAt
                )
                repo.upsertViewer(viewer)
                showToast("تم إنشاء حساب المشاهد بنجاح")
            } else {
                repo.updateViewer(
                    existing.copy(
                        displayName = displayName.trim().ifBlank { existing.displayName },
                        phoneNumber = cleanPhone,
                        passwordHash = hashAndSalt?.first ?: existing.passwordHash,
                        passwordSalt = hashAndSalt?.second ?: existing.passwordSalt,
                        subscriptionType = subscriptionType,
                        canDownloadApps = canDownloadApps,
                        canDownloadBooks = canDownloadBooks,
                        isAllowed = isAllowed,
                        expiresAt = expiresAt
                    )
                )
                showToast("تم تحديث حساب المشاهد")
            }
        }
    }

    fun extendViewerSubscription(viewer: ViewerEntity, addMinutes: Long) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val base = maxOf(now, viewer.expiresAt)
            val nextExpiry = base + addMinutes * 60_000L
            repo.updateViewer(
                viewer.copy(
                    subscriptionType = "PAID",
                    isAllowed = true,
                    isBlocked = false,
                    expiresAt = nextExpiry
                )
            )
            showToast("تم تمديد الاشتراك للمشاهد ${viewer.displayName}")
        }
    }

    fun deleteViewerAccount(viewer: ViewerEntity) {
        viewModelScope.launch {
            repo.deleteViewer(viewer)
            showToast("تم حذف الحساب")
        }
    }

    fun approvePendingViewer(
        viewer: ViewerEntity,
        subscriptionType: String,
        durationMinutes: Long,
        canDownloadApps: Boolean,
        canDownloadBooks: Boolean,
        blockedCategoryIdsJson: String
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val expiresAt = if (durationMinutes > 0L) now + durationMinutes * 60_000L else 0L
            val updated = viewer.copy(
                subscriptionType = subscriptionType,
                isAllowed = true,
                isBlocked = false,
                approvalStatus = "APPROVED",
                canDownloadApps = canDownloadApps,
                canDownloadBooks = canDownloadBooks,
                blockedCategoryIdsJson = blockedCategoryIdsJson,
                expiresAt = expiresAt
            )
            repo.updateViewer(updated)
            server.pushViewerAccountUpdate(updated)
            val notif = NotificationEntity(
                type = "WELCOME",
                title = "تم تفعيل اشتراكك في الاستراحة",
                body = "مرحباً ${updated.displayName}! تمت الموافقة على طلب اشتراكك وتفعيل صلاحياتك بنجاح.",
                targetViewerId = updated.id,
                accentColorHex = "#10B981",
                displayDurationSec = 10,
                isActive = true,
                sentAt = now
            )
            val nid = repo.saveNotification(notif)
            server.pushNotificationToClients(notif.copy(id = nid))
            repo.logActivity("الموافقة على مشترك", "${updated.displayName} (${updated.phoneNumber}) -> $subscriptionType", level = "SECURITY")
            showToast("تم اعتماد وتفعيل اشتراك ${updated.displayName}")
        }
    }

    fun rejectPendingViewer(viewer: ViewerEntity) {
        viewModelScope.launch {
            val updated = viewer.copy(
                approvalStatus = "REJECTED",
                isAllowed = false
            )
            repo.updateViewer(updated)
            server.pushViewerAccountUpdate(updated)
            repo.logActivity("رفض طلب اشتراك", "${updated.displayName} (${updated.phoneNumber})", level = "SECURITY")
            showToast("تم رفض طلب ${updated.displayName}")
        }
    }

    fun sendExpiryAlertToViewer(viewer: ViewerEntity) {
        viewModelScope.launch {
            val notif = NotificationEntity(
                type = "OFFER",
                title = "تنبيه اشتراك: ${viewer.displayName}",
                body = "اشتراكك على وشك الانتهاء. يرجى التواصل مع الإدارة لتجديد الباقة.",
                targetViewerId = viewer.id,
                accentColorHex = "#F59E0B",
                displayDurationSec = 12,
                isActive = true,
                sentAt = System.currentTimeMillis()
            )
            val id = repo.saveNotification(notif)
            server.pushNotificationToClients(notif.copy(id = id))
            showToast("تم إرسال تنبيه انتهاء الاشتراك إلى ${viewer.displayName}")
        }
    }

    // Phase 3: Smart Folder Discovery & Bulk Import
    fun scanSafTree(treeUri: Uri, sectionType: String) {
        viewModelScope.launch {
            _isScanningFolder.value = true
            _folderImportStatus.value = null
            runCatching { FolderScanner.scanTreeUri(app, treeUri, sectionType) }
                .onSuccess { list ->
                    _scannedCandidates.value = list
                    _folderImportStatus.value = if (list.isEmpty()) "لم يتم العثور على ملفات متوافقة في المجلد المختار" else "تم اكتشاف ${list.size} ملف جاهز للاستيراد"
                }
                .onFailure { err ->
                    _folderImportStatus.value = err.localizedMessage ?: "تعذر قراءة المجلد"
                }
            _isScanningFolder.value = false
        }
    }

    fun scanInternalStorageFolder(relativeFolder: String, sectionType: String) {
        viewModelScope.launch {
            _isScanningFolder.value = true
            _folderImportStatus.value = null
            runCatching { FolderScanner.scanInternalFolder(app, storage, relativeFolder, sectionType) }
                .onSuccess { list ->
                    _scannedCandidates.value = list
                    _folderImportStatus.value = if (list.isEmpty()) "لا توجد ملفات مطابقة في المجلد المحدد" else "تم اكتشاف ${list.size} ملف جاهز للاستيراد"
                }
                .onFailure { err ->
                    _folderImportStatus.value = err.localizedMessage ?: "تعذر فحص المجلد"
                }
            _isScanningFolder.value = false
        }
    }

    fun clearScannedCandidates() {
        _scannedCandidates.value = emptyList()
        _folderImportStatus.value = null
    }

    fun importScannedItems(
        categoryId: Long,
        sectionType: String,
        targetSeriesId: Long,
        targetSeasonId: Long,
        selectedItems: List<ScannedMediaCandidate>,
        autoExtractVideoCovers: Boolean = true
    ) {
        if (selectedItems.isEmpty()) return
        viewModelScope.launch {
            _isScanningFolder.value = true
            val maxMb = repo.getServerSettingsSnapshot().maxUploadSizeMb
            var importedCount = 0
            val targetFolder = when (sectionType.uppercase()) {
                "AUDIO" -> "audio"
                "BOOKS" -> "books"
                "APPS" -> "apks"
                else -> "videos"
            }

            selectedItems.forEachIndexed { idx, candidate ->
                runCatching {
                    if (candidate.mediaType == "M3U_CHANNEL" && candidate.streamUrl.isNotBlank()) {
                        repo.saveLiveChannel(
                            LiveChannelEntity(
                                categoryId = categoryId,
                                name = candidate.detectedTitle,
                                streamUrl = candidate.streamUrl,
                                sourceType = StreamValidator.detectSourceType(candidate.streamUrl, "HLS"),
                                isActive = true,
                                isStreamingEnabled = true,
                                qualityLabel = candidate.detectedQuality
                            )
                        )
                        importedCount++
                        return@runCatching
                    }

                    val media: MediaFileEntity = when {
                        candidate.safUriString.isNotBlank() -> {
                            storage.importFromSafUri(Uri.parse(candidate.safUriString), targetFolder, maxMb)
                        }
                        candidate.localFilePath.isNotBlank() -> {
                            val srcFile = File(candidate.localFilePath)
                            val loungeRootPath = storage.mediaRoot.absolutePath
                            if (srcFile.absolutePath.startsWith(loungeRootPath)) {
                                val rel = srcFile.relativeTo(storage.mediaRoot).path.replace(File.separatorChar, '/')
                                MediaFileEntity(
                                    fileName = srcFile.name,
                                    relativePath = rel,
                                    folderPath = rel.substringBeforeLast('/', ""),
                                    mimeType = "application/octet-stream",
                                    mediaType = candidate.mediaType,
                                    sizeBytes = srcFile.length()
                                )
                            } else {
                                storage.importFromLocalFile(srcFile, targetFolder, copyFile = true)
                            }
                        }
                        else -> return@runCatching
                    }

                    repo.saveMediaFile(media.copy(linkedContentType = sectionType))

                    // Auto-extract a crisp video frame JPEG as cover/thumbnail when importing videos
                    val extractedThumbPath = if (autoExtractVideoCovers && candidate.mediaType == "VIDEO") {
                        VideoThumbnailExtractor.extractFrameToPosters(
                            context = app,
                            storage = storage,
                            sourceUri = candidate.safUriString.takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                            localRelativePath = media.relativePath
                        )
                    } else ""

                    when (sectionType.uppercase()) {
                        "SERIES", "EPISODES" -> {
                            val resolvedSeriesId = if (targetSeriesId > 0L) targetSeriesId else {
                                repo.saveSeries(
                                    SeriesEntity(
                                        categoryId = categoryId,
                                        title = candidate.detectedTitle,
                                        posterPath = extractedThumbPath,
                                        seasonsCount = 1
                                    )
                                )
                            }
                            val resolvedSeasonId = if (targetSeasonId > 0L) targetSeasonId else {
                                repo.getSeasonsSnapshot(resolvedSeriesId).firstOrNull()?.id
                                    ?: repo.saveSeason(SeasonEntity(seriesId = resolvedSeriesId, seasonNumber = 1, title = "الموسم 1"))
                            }
                            repo.saveEpisode(
                                EpisodeEntity(
                                    seriesId = resolvedSeriesId,
                                    seasonId = resolvedSeasonId,
                                    episodeNumber = candidate.detectedEpisodeNumber,
                                    title = candidate.detectedTitle,
                                    thumbnailPath = extractedThumbPath,
                                    videoPath = media.relativePath,
                                    fileSizeBytes = media.sizeBytes,
                                    qualityLabel = candidate.detectedQuality,
                                    sourceType = "LOCAL"
                                )
                            )
                        }
                        "MOVIES" -> {
                            repo.saveMovie(
                                MovieEntity(
                                    categoryId = categoryId,
                                    title = candidate.detectedTitle,
                                    posterPath = extractedThumbPath,
                                    videoPath = media.relativePath,
                                    fileSizeBytes = media.sizeBytes,
                                    qualityLabel = candidate.detectedQuality,
                                    sourceType = "LOCAL"
                                )
                            )
                        }
                        "PROGRAMS" -> {
                            repo.saveProgram(
                                ProgramEntity(
                                    categoryId = categoryId,
                                    title = candidate.detectedTitle,
                                    posterPath = extractedThumbPath,
                                    videoPath = media.relativePath,
                                    fileSizeBytes = media.sizeBytes,
                                    qualityLabel = candidate.detectedQuality,
                                    sourceType = "LOCAL"
                                )
                            )
                        }
                        "AUDIO" -> {
                            repo.saveAudio(
                                AudioFileEntity(
                                    categoryId = categoryId,
                                    title = candidate.detectedTitle,
                                    audioPath = media.relativePath,
                                    fileSizeBytes = media.sizeBytes,
                                    sourceType = "LOCAL"
                                )
                            )
                        }
                        "BOOKS" -> {
                            repo.saveBook(
                                BookEntity(
                                    categoryId = categoryId,
                                    title = candidate.detectedTitle,
                                    filePath = media.relativePath,
                                    fileSizeBytes = media.sizeBytes
                                )
                            )
                        }
                        "APPS" -> {
                            val meta = candidate.apkMetadata
                                ?: ApkMetadataExtractor.extractFromLocalApk(app, storage, media.relativePath)
                            repo.saveAndroidApp(
                                AndroidAppEntity(
                                    categoryId = categoryId,
                                    name = meta?.appName?.ifBlank { candidate.detectedTitle } ?: candidate.detectedTitle,
                                    packageName = meta?.packageName.orEmpty(),
                                    versionName = meta?.versionName ?: "1.0",
                                    versionCode = meta?.versionCode ?: 1,
                                    iconPath = meta?.extractedIconRelativePath.orEmpty(),
                                    filePath = media.relativePath,
                                    fileSizeBytes = media.sizeBytes
                                )
                            )
                        }
                    }
                    importedCount++
                }
                _folderImportStatus.value = "جاري الاستيراد... ($importedCount / ${selectedItems.size})"
            }
            refreshFiles()
            _isScanningFolder.value = false
            _folderImportStatus.value = "اكتمل الاستيراد بنجاح: $importedCount عنصر"
            showToast("تم استيراد $importedCount عنصر بنجاح${if (autoExtractVideoCovers) " مع استخراج صور الأغلفة تلقائياً" else ""}")
        }
    }

    // Viewing Policy & MikroTik
    fun saveViewingPolicy(policy: ViewingPolicyEntity) {
        viewModelScope.launch {
            repo.saveViewingPolicy(policy)
            repo.logActivity("تحديث سياسة المشاهدة", "الوضع: ${policy.mode}")
            showToast("تم حفظ سياسة المشاهدة وإعدادات MikroTik")
        }
    }

    fun testMikrotikConnection(policy: ViewingPolicyEntity) {
        viewModelScope.launch {
            repo.saveViewingPolicy(policy)
            val result = mikrotik.testConnection(policy)
            _mikrotikTestResult.value = result
            if (result.success) {
                repo.saveViewingPolicy(policy.copy(routerOsVersion = result.routerOsVersion))
                val clients = mikrotik.fetchHotspotActiveClients(policy).getOrDefault(emptyList())
                _mikrotikClients.value = clients
                // Sync MAC addresses with known viewers by IP
                for (c in clients) {
                    viewers.value.firstOrNull { it.ipAddress == c.address }?.let { v ->
                        repo.updateViewer(v.copy(macAddress = c.macAddress, mikrotikUsername = c.user))
                    }
                }
            }
            repo.logActivity("فحص راوتر MikroTik", result.message, level = if (result.success) "INFO" else "WARN")
        }
    }

    fun pushMikrotikAddressListRule(policy: ViewingPolicyEntity, listName: String, ipAddress: String, comment: String) {
        viewModelScope.launch {
            val res = mikrotik.pushAddressListEntry(policy, listName, ipAddress, comment)
            res.onSuccess { msg ->
                repo.logActivity("تحديث قاعدة MikroTik", msg, level = "SECURITY")
                showToast(msg)
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "فشل تنفيذ القاعدة على الراوتر")
            }
        }
    }

    fun inspectMikrotikRules(policy: ViewingPolicyEntity) {
        viewModelScope.launch {
            _mikrotikBusy.value = true
            repo.saveViewingPolicy(policy)
            val res = mikrotik.inspectAbotalalRules(policy)
            _mikrotikRulesStatus.value = res
            _mikrotikBusy.value = false
            showToast(res.message)
        }
    }

    fun activateAbotalalInMikrotik(
        policy: ViewingPolicyEntity,
        serverIp: String,
        httpPort: Int,
        includePortlessNat: Boolean,
        includeDnsDomain: Boolean,
        dnsDomain: String
    ) {
        viewModelScope.launch {
            _mikrotikBusy.value = true
            repo.saveViewingPolicy(policy)
            val res = mikrotik.activateAbotalalInMikrotik(policy, serverIp, httpPort, includePortlessNat, includeDnsDomain, dnsDomain)
            _mikrotikRulesStatus.value = res
            _mikrotikBusy.value = false
            repo.logActivity("تفعيل الاستراحة في MikroTik", res.message, level = if (res.success) "SECURITY" else "WARN")
            showToast(res.message)
        }
    }

    fun toggleMikrotikAbotalalRules(policy: ViewingPolicyEntity, enabled: Boolean) {
        viewModelScope.launch {
            _mikrotikBusy.value = true
            val res = mikrotik.setAbotalalRulesEnabled(policy, enabled)
            _mikrotikRulesStatus.value = res
            _mikrotikBusy.value = false
            repo.logActivity("تعديل حالة قواعد MikroTik", res.message, level = "SECURITY")
            showToast(res.message)
        }
    }

    fun removeMikrotikAbotalalRules(policy: ViewingPolicyEntity) {
        viewModelScope.launch {
            _mikrotikBusy.value = true
            val res = mikrotik.removeAllAbotalalRules(policy)
            _mikrotikRulesStatus.value = res
            _mikrotikBusy.value = false
            repo.logActivity("حذف قواعد MikroTik", res.message, level = "SECURITY")
            showToast(res.message)
        }
    }

    // Server Settings & IP/URL Endpoint Control & Backup
    fun saveServerSettings(cfg: ServerSettingsConfig) {
        viewModelScope.launch {
            repo.saveServerSettings(cfg)
            showToast("تم حفظ الإعدادات وتحديث رابط الاستراحة")
        }
    }

    fun updateServerEndpoint(customIp: String, port: Int, customAlias: String, includePortInUrl: Boolean? = null) {
        viewModelScope.launch {
            val current = repo.getServerSettingsSnapshot()
            val cleanPort = if (port == 80) 80 else port.coerceIn(1024, 65535)
            val updated = current.copy(
                customHostIp = customIp.trim(),
                httpPort = cleanPort,
                customLoungeAlias = customAlias.trim(),
                includePortInUrl = includePortInUrl ?: current.includePortInUrl
            )
            repo.saveServerSettings(updated)
            repo.logActivity("تحديث عنوان البث", "IP=${updated.customHostIp.ifBlank { "تلقائي" }} Port=$cleanPort IncludePort=${updated.includePortInUrl} Alias=${updated.customLoungeAlias}")
            if (server.status.value.isRunning && current.httpPort != cleanPort) {
                StreamingForegroundService.restartServer(app)
            }
            val msg = if (cleanPort == 80) {
                "تم ضبط المنفذ 80 — ملاحظة: إن لم يسمح Android بالربط المباشر استخدم 8080 مع تحويل NAT في MikroTik"
            } else "تم تحديث عنوان IP ورابط الاستراحة"
            showToast(msg)
        }
    }

    fun resetCustomEndpoint() {
        viewModelScope.launch {
            val current = repo.getServerSettingsSnapshot()
            repo.saveServerSettings(current.copy(customHostIp = "", customLoungeAlias = "", includePortInUrl = true))
            showToast("تمت استعادة عنوان IP التلقائي للواي فاي")
        }
    }

    fun saveDownloadSettings(enabled: Boolean, defaultMode: String) {
        viewModelScope.launch {
            val current = repo.getServerSettingsSnapshot()
            repo.saveServerSettings(
                current.copy(
                    downloadsGlobalEnabled = enabled,
                    downloadsDefaultMode = defaultMode
                )
            )
            repo.logActivity("تحديث إعدادات التحميل", "مفعل=$enabled الوضع=$defaultMode")
            showToast("تم تحديث إعدادات التحميل العامة")
        }
    }

    fun updateNewEpisodesSettings(enabled: Boolean, maxCount: Int) {
        viewModelScope.launch {
            val current = repo.getServerSettingsSnapshot()
            repo.saveServerSettings(
                current.copy(
                    newEpisodesSectionEnabled = enabled,
                    newEpisodesMaxCount = maxCount.coerceIn(4, 50)
                )
            )
            showToast("تم تحديث إعدادات قسم الحلقات الجديدة المضافة")
        }
    }

    fun exportBackup(uri: Uri, includeMessages: Boolean) {
        viewModelScope.launch {
            val res = backup.exportBackupToUri(uri, includeMessages)
            showToast(res.getOrElse { it.localizedMessage ?: "فشل التصدير" })
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            val res = backup.restoreBackupFromUri(uri)
            showToast(res.getOrElse { it.localizedMessage ?: "فشل الاستعادة" })
        }
    }

    fun clearLogs() {
        viewModelScope.launch { repo.clearLogs() }
    }
}
