package com.abotalaltv.viewer.viewmodel

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abotalaltv.viewer.data.ViewerPreferences
import com.abotalaltv.viewer.model.*
import com.abotalaltv.viewer.network.DiscoveredLoungeServer
import com.abotalaltv.viewer.network.LoungeApiClient
import com.abotalaltv.viewer.network.ServerDiscovery
import com.abotalaltv.viewer.notifications.ViewerNotificationHelper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.WebSocket
import java.io.File

enum class ConnectionStage {
    SPLASH_DISCOVERING,
    CONNECTED_PORTAL,
    SERVER_SETUP_REQUIRED
}

data class ViewerUiState(
    val stage: ConnectionStage = ConnectionStage.SPLASH_DISCOVERING,
    val baseUrl: String = "",
    val loungeName: String = "ABOTALAL TV",
    val discoveryStatusText: String = "جاري البحث التلقائي عن استراحة ابوطلال على الشبكة...",
    val isSearchingServer: Boolean = true,
    val manualServerError: String? = null,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val pendingApprovalMessage: String? = null,
    val pendingPhoneNumber: String = "",
    val isPendingApproval: Boolean = false,
    val viewer: ViewerSummaryDto? = null,
    val identity: LoungeIdentityConfig = LoungeIdentityConfig(),
    val occasion: OccasionThemeConfig = OccasionThemeConfig(),
    val sliderConfig: HeroSliderConfig = HeroSliderConfig(),
    val episodeDisplay: EpisodeDisplayConfig = EpisodeDisplayConfig(),
    val iconConfig: LoungeIconConfig = LoungeIconConfig(),
    val fallbackImages: FallbackImagesConfig = FallbackImagesConfig(),
    val studioOverlay: LiveStudioOverlayConfig = LiveStudioOverlayConfig(),
    val viewerControl: ViewerAppControlConfig = ViewerAppControlConfig(),
    val downloadsGlobalEnabled: Boolean = true,
    val downloadsDefaultMode: String = "FREE",
    val heroSlides: List<HeroSlideDto> = emptyList(),
    val banners: List<PosterDto> = emptyList(),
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
    val watchHistory: List<WatchHistoryDto> = emptyList(),
    val notifications: List<NotificationDto> = emptyList(),
    val dismissedNotifIds: Set<Long> = emptySet(),
    val activeBannerNotif: NotificationDto? = null,
    val chatMessages: List<MessageDto> = emptyList(),
    val chatEnabled: Boolean = true,
    val selectedSeriesDetail: SeriesDetailsResponse? = null,
    val searchResults: SearchResponse? = null,
    val isSearchingContent: Boolean = false,
    val downloadProgressMap: Map<String, Float> = emptyMap(),
    val activeDownload: ActiveDownloadState? = null,
    val toastMessage: String? = null,
    val pendingOpenPlayable: PlayableItem? = null,
    val redeemPromptNeeded: Boolean = false
)

class ViewerViewModel(application: Application) : AndroidViewModel(application) {
    private val appCtx = application.applicationContext
    private val prefs = ViewerPreferences(appCtx)
    private val api = LoungeApiClient()
    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(ViewerUiState())
    val uiState: StateFlow<ViewerUiState> = _uiState.asStateFlow()

    private var wsConnection: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var pendingPollJob: Job? = null
    private var activeDownloadJob: Job? = null
    @Volatile
    private var cancelDownloadFlag: Boolean = false
    private val postedSystemNotifIds = mutableSetOf<Long>()

    init {
        startAutoDiscoveryAndSplash()
    }

    fun clearToast() { _uiState.value = _uiState.value.copy(toastMessage = null) }
    fun showToast(msg: String) { _uiState.value = _uiState.value.copy(toastMessage = msg) }
    fun clearAuthMessages() { _uiState.value = _uiState.value.copy(authError = null, manualServerError = null) }
    fun dismissRedeemPrompt() { _uiState.value = _uiState.value.copy(redeemPromptNeeded = false) }
    fun consumePendingPlayable() { _uiState.value = _uiState.value.copy(pendingOpenPlayable = null) }
    fun dismissActiveDownload() { _uiState.value = _uiState.value.copy(activeDownload = null) }
    fun openRedeemPromptFromDownload() {
        _uiState.value = _uiState.value.copy(activeDownload = null, redeemPromptNeeded = true)
    }

    fun dismissBannerNotification(id: Long) {
        _uiState.value = _uiState.value.copy(
            dismissedNotifIds = _uiState.value.dismissedNotifIds + id,
            activeBannerNotif = if (_uiState.value.activeBannerNotif?.id == id) null else _uiState.value.activeBannerNotif
        )
    }

    fun startAutoDiscoveryAndSplash() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                stage = ConnectionStage.SPLASH_DISCOVERING,
                isSearchingServer = true,
                manualServerError = null,
                discoveryStatusText = "جاري البحث التلقائي عن استراحة ابوطلال على شبكة Wi-Fi..."
            )
            val saved = prefs.getSnapshot()
            val splashDelay = async { delay(1800L) }
            val discovered = ServerDiscovery.autoDiscover(appCtx, saved.serverUrl)
            splashDelay.await()

            if (discovered != null) {
                onServerDiscovered(discovered, saved.sessionToken)
            } else {
                _uiState.value = _uiState.value.copy(
                    stage = ConnectionStage.SERVER_SETUP_REQUIRED,
                    isSearchingServer = false,
                    discoveryStatusText = "تعذر العثور تلقائياً على الاستراحة — تأكد من الاتصال بنفس Wi-Fi أو أدخل عنوان الاستراحة يدوياً"
                )
            }
        }
    }

    fun connectManualServer(rawInput: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSearchingServer = true,
                manualServerError = null,
                discoveryStatusText = "جاري فحص الاتصال بالرابط..."
            )
            val found = ServerDiscovery.verifyServerUrl(rawInput)
            if (found != null) {
                val saved = prefs.getSnapshot()
                onServerDiscovered(found, saved.sessionToken)
            } else {
                _uiState.value = _uiState.value.copy(
                    isSearchingServer = false,
                    manualServerError = "تعذر الوصول إلى الاستراحة على هذا العنوان. تأكد أن التطبيق الأصلي يعمل وأن البث مفعّل على نفس الشبكة."
                )
            }
        }
    }

    fun openServerSetup() {
        _uiState.value = _uiState.value.copy(
            stage = ConnectionStage.SERVER_SETUP_REQUIRED,
            isSearchingServer = false,
            manualServerError = null
        )
    }

    private suspend fun onServerDiscovered(server: DiscoveredLoungeServer, savedToken: String) {
        prefs.saveServerUrl(server.baseUrl)
        _uiState.value = _uiState.value.copy(
            baseUrl = server.baseUrl,
            loungeName = server.loungeName,
            isSearchingServer = false,
            discoveryStatusText = "متصل بالاستراحة (${server.baseUrl})"
        )
        val bootRes = api.bootstrap(server.baseUrl, savedToken)
        bootRes.onSuccess { boot ->
            prefs.saveSession(boot.viewer.sessionToken, boot.viewer.phoneNumber, boot.viewer.displayName)
            applyBootstrap(boot)
            connectWebSocket(server.baseUrl, boot.viewer.sessionToken)
            loadCatalogAndChat(server.baseUrl, boot.viewer.sessionToken)
            startHeartbeatLoop()
            _uiState.value = _uiState.value.copy(stage = ConnectionStage.CONNECTED_PORTAL)
        }.onFailure {
            _uiState.value = _uiState.value.copy(
                stage = ConnectionStage.SERVER_SETUP_REQUIRED,
                manualServerError = it.localizedMessage ?: "فشل تحميل بيانات الاستراحة"
            )
        }
    }

    private fun applyBootstrap(boot: BootstrapResponse) {
        val sortedNotifs = boot.activeNotifications.sortedByDescending { it.createdAt }
        sortedNotifs.take(3).forEach { n ->
            if (postedSystemNotifIds.add(n.id)) {
                ViewerNotificationHelper.showLoungeNotification(
                    appCtx,
                    n.id.toInt(),
                    n.title,
                    n.body,
                    n.targetContentType,
                    n.targetContentId
                )
            }
        }
        val firstBanner = sortedNotifs.firstOrNull { it.id !in _uiState.value.dismissedNotifIds }
        _uiState.value = _uiState.value.copy(
            viewer = boot.viewer,
            identity = boot.identity,
            loungeName = boot.identity.loungeName.ifBlank { _uiState.value.loungeName },
            occasion = boot.occasion,
            chatEnabled = boot.chatEnabled,
            heroSlides = boot.heroSlides,
            banners = boot.banners,
            sliderConfig = boot.sliderConfig,
            episodeDisplay = boot.episodeDisplay,
            iconConfig = boot.iconConfig,
            fallbackImages = boot.fallbackImages,
            studioOverlay = boot.studioOverlay,
            viewerControl = boot.viewerControl,
            downloadsGlobalEnabled = boot.downloadsGlobalEnabled,
            downloadsDefaultMode = boot.downloadsDefaultMode,
            categories = boot.categories,
            notifications = sortedNotifs,
            activeBannerNotif = firstBanner
        )
    }

    fun refreshLoungeData() {
        val base = _uiState.value.baseUrl
        val tok = _uiState.value.viewer?.sessionToken.orEmpty()
        if (base.isBlank()) return
        viewModelScope.launch {
            api.bootstrap(base, tok).onSuccess { applyBootstrap(it) }
            loadCatalogAndChat(base, tok)
        }
    }

    private suspend fun loadCatalogAndChat(baseUrl: String, token: String) {
        api.fetchCatalog(baseUrl, token).onSuccess { cat ->
            _uiState.value = _uiState.value.copy(
                categories = cat.categories.ifEmpty { _uiState.value.categories },
                series = cat.series,
                recentEpisodes = cat.recentEpisodes,
                latestSeries = cat.latestSeries,
                newEpisodesEnabled = cat.newEpisodesEnabled,
                movies = cat.movies,
                programs = cat.programs,
                liveChannels = cat.liveChannels,
                audioFiles = cat.audioFiles,
                books = cat.books,
                androidApps = cat.androidApps,
                favorites = cat.favorites,
                watchHistory = cat.watchHistory
            )
        }
        val history = api.fetchChatHistory(baseUrl, token)
        _uiState.value = _uiState.value.copy(chatMessages = history)
    }

    // Auth Flows: 1) Enter Lounge Guest, 2) Login Subscriber, 3) Subscribe Request
    fun enterAsGuestAndLoad(onEntered: () -> Unit) {
        val st = _uiState.value
        if (st.baseUrl.isBlank()) {
            openServerSetup()
            return
        }
        refreshLoungeData()
        trackBehavior("SECTION_OPEN", categoryTitle = "دخول الاستراحة")
        onEntered()
    }

    fun loginSubscriber(phone: String, password: String, onSuccess: () -> Unit) {
        val base = _uiState.value.baseUrl
        if (base.isBlank()) {
            openServerSetup()
            return
        }
        if (phone.isBlank() || password.isBlank()) {
            _uiState.value = _uiState.value.copy(authError = "أدخل رقم الهاتف وكلمة المرور")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(authLoading = true, authError = null)
            val tok = _uiState.value.viewer?.sessionToken.orEmpty()
            val res = api.login(base, ViewerLoginRequest(tok, phone.trim(), password))
            if (res.ok && res.viewer != null) {
                prefs.saveSession(res.viewer.sessionToken, res.viewer.phoneNumber, res.viewer.displayName)
                _uiState.value = _uiState.value.copy(
                    authLoading = false,
                    viewer = res.viewer,
                    isPendingApproval = false,
                    pendingApprovalMessage = null
                )
                connectWebSocket(base, res.viewer.sessionToken)
                loadCatalogAndChat(base, res.viewer.sessionToken)
                showToast("أهلاً بك ${res.viewer.displayName}")
                onSuccess()
            } else {
                val pending = res.viewer?.approvalStatus == "PENDING"
                _uiState.value = _uiState.value.copy(
                    authLoading = false,
                    authError = res.message,
                    isPendingApproval = pending,
                    pendingPhoneNumber = if (pending) phone.trim() else _uiState.value.pendingPhoneNumber,
                    pendingApprovalMessage = if (pending) res.message else null
                )
            }
        }
    }

    fun registerSubscriber(name: String, phone: String, password: String) {
        val base = _uiState.value.baseUrl
        if (base.isBlank()) {
            openServerSetup()
            return
        }
        if (name.trim().length < 2 || phone.trim().length < 5 || password.length < 4) {
            _uiState.value = _uiState.value.copy(authError = "تأكد من إدخال الاسم ورقم الهاتف وكلمة المرور (4+ أحرف)")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(authLoading = true, authError = null)
            val res = api.register(
                base,
                ViewerRegisterRequest(
                    sessionToken = "",
                    displayName = name.trim(),
                    phoneNumber = phone.trim(),
                    password = password
                )
            )
            if (res.ok && res.viewer != null) {
                prefs.saveSession(res.viewer.sessionToken, res.viewer.phoneNumber, res.viewer.displayName)
                _uiState.value = _uiState.value.copy(
                    authLoading = false,
                    viewer = res.viewer,
                    isPendingApproval = true,
                    pendingPhoneNumber = phone.trim(),
                    pendingApprovalMessage = res.message
                )
                connectWebSocket(base, res.viewer.sessionToken)
                startPendingApprovalPolling(res.viewer.sessionToken, phone.trim())
            } else {
                _uiState.value = _uiState.value.copy(
                    authLoading = false,
                    authError = res.message
                )
            }
        }
    }

    private fun startPendingApprovalPolling(token: String, phone: String) {
        pendingPollJob?.cancel()
        pendingPollJob = viewModelScope.launch {
            while (isActive && _uiState.value.isPendingApproval) {
                delay(4000L)
                val base = _uiState.value.baseUrl
                if (base.isBlank()) continue
                val status = api.checkAuthStatus(base, token, phone)
                val v = status.viewer
                if (v != null && v.approvalStatus == "APPROVED") {
                    prefs.saveSession(v.sessionToken, v.phoneNumber, v.displayName)
                    _uiState.value = _uiState.value.copy(
                        viewer = v,
                        isPendingApproval = false,
                        pendingApprovalMessage = null
                    )
                    loadCatalogAndChat(base, v.sessionToken)
                    showToast("تمت الموافقة على اشتراكك وتفعيل حسابك!")
                    break
                } else if (v != null && v.approvalStatus == "REJECTED") {
                    _uiState.value = _uiState.value.copy(
                        viewer = v,
                        isPendingApproval = false,
                        authError = "تم رفض طلب الاشتراك من الإدارة"
                    )
                    break
                }
            }
        }
    }

    fun checkApprovalNow(onApproved: () -> Unit) {
        val base = _uiState.value.baseUrl
        val tok = _uiState.value.viewer?.sessionToken.orEmpty()
        val phone = _uiState.value.pendingPhoneNumber
        if (base.isBlank()) return
        viewModelScope.launch {
            val status = api.checkAuthStatus(base, tok, phone)
            val v = status.viewer
            if (v != null && v.approvalStatus == "APPROVED") {
                prefs.saveSession(v.sessionToken, v.phoneNumber, v.displayName)
                _uiState.value = _uiState.value.copy(viewer = v, isPendingApproval = false, pendingApprovalMessage = null)
                loadCatalogAndChat(base, v.sessionToken)
                showToast("مبارك! تمت الموافقة وتفعيل الاشتراك")
                onApproved()
            } else {
                showToast(status.message.ifBlank { "لا يزال الطلب قيد المراجعة" })
            }
        }
    }

    fun redeemSubscriptionCode(code: String) {
        val base = _uiState.value.baseUrl
        val tok = _uiState.value.viewer?.sessionToken.orEmpty()
        if (base.isBlank() || tok.isBlank()) return
        viewModelScope.launch {
            val res = api.redeemCode(base, tok, code.trim())
            if (res.ok && res.viewer != null) {
                _uiState.value = _uiState.value.copy(viewer = res.viewer, redeemPromptNeeded = false)
                showToast(res.message)
                loadCatalogAndChat(base, res.viewer.sessionToken)
            } else {
                showToast(res.message)
            }
        }
    }

    fun loadSeriesDetails(seriesId: Long, seriesTitle: String = "", subCat: String = "") {
        val base = _uiState.value.baseUrl
        if (base.isBlank()) return
        trackBehavior("CONTENT_VIEW", contentType = "SERIES", contentId = seriesId, contentTitle = seriesTitle, subCategory = subCat)
        viewModelScope.launch {
            api.fetchSeriesDetails(base, seriesId).onSuccess { details ->
                _uiState.value = _uiState.value.copy(selectedSeriesDetail = details)
            }.onFailure {
                showToast("تعذر تحميل حلقات المسلسل")
            }
        }
    }

    fun requestPlayContent(
        title: String,
        contentType: String,
        contentId: Long,
        localFilePath: String,
        remoteUrl: String,
        sourceType: String,
        subtitlePath: String = "",
        categoryId: Long = 0L,
        categoryTitle: String = "",
        subCategory: String = "",
        downloadEnabled: Boolean = true,
        downloadAccessType: String = "INHERIT",
        nextEpisode: PlayableItem? = null
    ) {
        val base = _uiState.value.baseUrl
        val tok = _uiState.value.viewer?.sessionToken.orEmpty()
        if (base.isBlank() || tok.isBlank()) return
        viewModelScope.launch {
            val check = api.checkStreamAccess(base, tok, contentType, contentId)
            if (!check.allowed) {
                _uiState.value = _uiState.value.copy(
                    redeemPromptNeeded = check.requiresCode,
                    toastMessage = check.reason
                )
                return@launch
            }
            val normalizedRemote = remoteUrl.trim()
            val effectiveUrl = when {
                sourceType.equals("STUDIO_MJPEG", true) -> when {
                    normalizedRemote.startsWith("http", true) -> normalizedRemote
                    normalizedRemote.startsWith("/") -> "$base$normalizedRemote"
                    normalizedRemote.isNotBlank() -> "$base/$normalizedRemote"
                    else -> "$base/live/studio/screen.mjpg"
                }
                sourceType.equals("YOUTUBE", true) && normalizedRemote.isNotBlank() -> normalizedRemote
                normalizedRemote.startsWith("/") -> {
                    val sep = if (normalizedRemote.contains("?")) "&" else "?"
                    val withTok = if (normalizedRemote.contains("token=")) normalizedRemote else "$normalizedRemote${sep}token=${java.net.URLEncoder.encode(tok, "UTF-8")}"
                    "$base$withTok"
                }
                localFilePath.isBlank() && normalizedRemote.isNotBlank() -> normalizedRemote
                else -> LoungeApiClient.buildStreamUrl(base, contentType, contentId, tok)
            }
            val subUrl = if (subtitlePath.isNotBlank()) {
                LoungeApiClient.buildAssetUrl(base, subtitlePath, tok) + "&vtt=1"
            } else ""
            val isStudioChannel = contentType.equals("CHANNEL", true) || contentType.equals("LIVE", true)
            val showOverlay = isStudioChannel && (
                sourceType.equals("STUDIO_MJPEG", true) ||
                    effectiveUrl.contains("/live/studio/screen.mjpg") ||
                    _uiState.value.studioOverlay.studioChannelId == contentId
                )

            trackBehavior(
                eventType = "PLAY_START",
                categoryId = categoryId,
                categoryTitle = categoryTitle,
                contentType = contentType,
                contentId = contentId,
                contentTitle = title,
                subCategory = subCategory
            )
            _uiState.value = _uiState.value.copy(
                pendingOpenPlayable = PlayableItem(
                    title = title,
                    contentType = contentType,
                    contentId = contentId,
                    streamUrl = effectiveUrl,
                    subtitleUrl = subUrl,
                    sourceType = sourceType,
                    isAudio = contentType == "AUDIO",
                    downloadRelPath = localFilePath,
                    downloadEnabled = downloadEnabled,
                    downloadAccessType = downloadAccessType,
                    showStudioOverlay = showOverlay,
                    nextEpisode = nextEpisode
                )
            )
        }
    }

    fun reportWatchProgress(item: PlayableItem, positionSec: Long, durationSec: Long, elapsedDeltaSec: Long, playbackState: String = "WATCHING") {
        val base = _uiState.value.baseUrl
        val tok = _uiState.value.viewer?.sessionToken.orEmpty()
        if (base.isBlank() || tok.isBlank()) return
        viewModelScope.launch {
            api.sendHeartbeat(
                base,
                ViewerHeartbeatRequest(
                    sessionToken = tok,
                    playbackState = playbackState,
                    contentType = item.contentType,
                    contentId = item.contentId,
                    contentTitle = item.title,
                    positionSec = positionSec,
                    durationSec = durationSec,
                    elapsedWatchSec = elapsedDeltaSec
                )
            )
        }
    }

    fun toggleFavorite(contentType: String, contentId: Long, title: String = "") {
        val base = _uiState.value.baseUrl
        val tok = _uiState.value.viewer?.sessionToken.orEmpty()
        if (base.isBlank() || tok.isBlank()) return
        viewModelScope.launch {
            val added = api.toggleFavorite(base, tok, contentType, contentId)
            trackBehavior("FAVORITE", contentType = contentType, contentId = contentId, contentTitle = title)
            loadCatalogAndChat(base, tok)
            showToast(if (added) "تمت الإضافة للمفضلة" else "تمت الإزالة من المفضلة")
        }
    }

    fun searchContent(query: String, sectionType: String = "", translationType: String = "", onlyNew: Boolean = false) {
        val base = _uiState.value.baseUrl
        if (base.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearchingContent = true)
            if (query.isNotBlank()) {
                trackBehavior("SEARCH_QUERY", queryText = query.trim())
            }
            api.search(base, query, sectionType, translationType, onlyNew).onSuccess { res ->
                _uiState.value = _uiState.value.copy(isSearchingContent = false, searchResults = res)
            }.onFailure {
                _uiState.value = _uiState.value.copy(isSearchingContent = false)
            }
        }
    }

    fun sendChatMessage(text: String) {
        val base = _uiState.value.baseUrl
        val tok = _uiState.value.viewer?.sessionToken.orEmpty()
        val clean = text.trim()
        if (base.isBlank() || tok.isBlank() || clean.isBlank()) return
        viewModelScope.launch {
            api.sendChatMessage(base, tok, clean).onSuccess { msg ->
                val cur = _uiState.value.chatMessages
                if (cur.none { it.id == msg.id }) {
                    _uiState.value = _uiState.value.copy(chatMessages = cur + msg)
                }
            }.onFailure {
                showToast(it.localizedMessage ?: "تعذر إرسال الرسالة")
            }
        }
    }

    fun startLuxuryDownload(
        contentType: String,
        contentId: Long,
        title: String,
        fallbackRelPath: String,
        suggestedExt: String = "mp4",
        fallbackSizeBytes: Long = 0L
    ) {
        val base = _uiState.value.baseUrl
        val tok = _uiState.value.viewer?.sessionToken.orEmpty()
        if (base.isBlank() || tok.isBlank()) return

        cancelActiveDownload()
        cancelDownloadFlag = false
        activeDownloadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                activeDownload = ActiveDownloadState(
                    contentType = contentType,
                    contentId = contentId,
                    title = title,
                    totalBytes = fallbackSizeBytes,
                    statusText = "جاري التحقق من صلاحية التحميل...",
                    isChecking = true
                )
            )
            val check = api.checkDownloadAccess(base, tok, contentType, contentId)
            if (!check.allowed) {
                _uiState.value = _uiState.value.copy(
                    activeDownload = ActiveDownloadState(
                        contentType = contentType,
                        contentId = contentId,
                        title = title,
                        accessMode = check.accessMode,
                        statusText = check.reason.ifBlank { "التحميل غير مسموح لهذا المحتوى." },
                        isChecking = false,
                        isError = true,
                        requiresCode = check.requiresCode
                    )
                )
                return@launch
            }

            val safeName = check.fileName.ifBlank {
                "${title.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_')}.$suggestedExt"
            }
            val expectedBytes = check.fileSizeBytes.takeIf { it > 0L } ?: fallbackSizeBytes
            val fullUrl = when {
                check.downloadUrl.isNotBlank() && check.downloadUrl.startsWith("http", true) -> check.downloadUrl
                check.downloadUrl.isNotBlank() -> {
                    val sep = if (check.downloadUrl.contains("?")) "&" else "?"
                    val tokPart = if (check.downloadUrl.contains("token=")) "" else "${sep}token=${java.net.URLEncoder.encode(tok, "UTF-8")}"
                    "$base${check.downloadUrl}$tokPart"
                }
                else -> {
                    val encPath = java.net.URLEncoder.encode(fallbackRelPath, "UTF-8")
                    val encTok = java.net.URLEncoder.encode(tok, "UTF-8")
                    "$base/media/asset?path=$encPath&token=$encTok&download=1&type=$contentType&id=$contentId"
                }
            }
            val destDir = appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(appCtx.filesDir, "downloads")
            val destFile = File(destDir, safeName)
            val key = "${contentType}_${contentId}"

            _uiState.value = _uiState.value.copy(
                downloadProgressMap = _uiState.value.downloadProgressMap + (key to 0.01f),
                activeDownload = ActiveDownloadState(
                    contentType = contentType,
                    contentId = contentId,
                    title = title,
                    fileName = safeName,
                    totalBytes = expectedBytes,
                    accessMode = check.accessMode,
                    statusText = "جاري التحميل المباشر بأقصى سرعة للشبكة المحلية...",
                    isChecking = false
                )
            )
            trackBehavior("DOWNLOAD_$contentType", contentType = contentType, contentId = contentId, contentTitle = title)

            val res = api.downloadFileWithMetrics(
                fullUrl = fullUrl,
                destFile = destFile,
                expectedTotalBytes = expectedBytes,
                isCancelled = { cancelDownloadFlag },
                onMetrics = { pct, downloaded, total, speed ->
                    _uiState.value = _uiState.value.copy(
                        downloadProgressMap = _uiState.value.downloadProgressMap + (key to pct),
                        activeDownload = _uiState.value.activeDownload?.copy(
                            progress = pct,
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            speedBytesPerSec = speed
                        )
                    )
                }
            )
            res.onSuccess { saved ->
                _uiState.value = _uiState.value.copy(
                    downloadProgressMap = _uiState.value.downloadProgressMap + (key to 1f),
                    activeDownload = _uiState.value.activeDownload?.copy(
                        progress = 1f,
                        statusText = "اكتمل التحميل بنجاح وتم حفظ الملف على الجهاز!",
                        isCompleted = true,
                        savedPath = saved.absolutePath,
                        fileName = saved.name
                    )
                )
                loadCatalogAndChat(base, tok)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    downloadProgressMap = _uiState.value.downloadProgressMap - key,
                    activeDownload = _uiState.value.activeDownload?.copy(
                        statusText = err.localizedMessage ?: "تعذر إكمال التحميل",
                        isError = true
                    )
                )
            }
        }
    }

    fun cancelActiveDownload() {
        cancelDownloadFlag = true
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        val cur = _uiState.value.activeDownload
        if (cur != null && !cur.isCompleted) {
            _uiState.value = _uiState.value.copy(activeDownload = null)
        }
    }

    fun downloadAppFile(appItem: AndroidAppDto) {
        if (appItem.filePath.isBlank()) return
        if (_uiState.value.viewer?.canDownloadApps == false) {
            showToast("صلاحية تحميل التطبيقات موقوفة لحسابك من الإدارة")
            return
        }
        startLuxuryDownload(
            contentType = "APP",
            contentId = appItem.id,
            title = appItem.name,
            fallbackRelPath = appItem.filePath,
            suggestedExt = "apk",
            fallbackSizeBytes = appItem.fileSizeBytes
        )
    }

    fun downloadBookFile(book: BookDto) {
        if (book.filePath.isBlank()) return
        if (_uiState.value.viewer?.canDownloadBooks == false) {
            showToast("صلاحية تحميل الكتب موقوفة لحسابك من الإدارة")
            return
        }
        startLuxuryDownload(
            contentType = "BOOK",
            contentId = book.id,
            title = book.title,
            fallbackRelPath = book.filePath,
            suggestedExt = book.fileFormat.lowercase().ifBlank { "pdf" },
            fallbackSizeBytes = book.fileSizeBytes
        )
    }

    fun trackBehavior(
        eventType: String,
        categoryId: Long = 0L,
        categoryTitle: String = "",
        contentType: String = "",
        contentId: Long = 0L,
        contentTitle: String = "",
        subCategory: String = "",
        queryText: String = "",
        durationSec: Long = 0L
    ) {
        val base = _uiState.value.baseUrl
        val tok = _uiState.value.viewer?.sessionToken.orEmpty()
        if (base.isBlank() || tok.isBlank()) return
        viewModelScope.launch {
            api.sendBehavior(
                base,
                ViewerBehaviorRequest(
                    sessionToken = tok,
                    eventType = eventType,
                    categoryId = categoryId,
                    categoryTitle = categoryTitle,
                    contentType = contentType,
                    contentId = contentId,
                    contentTitle = contentTitle,
                    subCategory = subCategory,
                    queryText = queryText,
                    durationSec = durationSec
                )
            )
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                delay(25_000L)
                val base = _uiState.value.baseUrl
                val tok = _uiState.value.viewer?.sessionToken.orEmpty()
                if (base.isNotBlank() && tok.isNotBlank()) {
                    api.sendHeartbeat(base, ViewerHeartbeatRequest(sessionToken = tok, playbackState = "BROWSING"))
                }
            }
        }
    }

    private fun connectWebSocket(baseUrl: String, token: String) {
        wsConnection?.close(1000, "Reconnect")
        wsConnection = api.openWebSocket(
            baseUrl = baseUrl,
            token = token,
            onEnvelope = { env ->
                when (env.type) {
                    "chat_message" -> {
                        val msg = runCatching { json.decodeFromString<MessageDto>(env.payloadJson) }.getOrNull() ?: return@openWebSocket
                        val cur = _uiState.value.chatMessages
                        if (cur.none { it.id == msg.id }) {
                            _uiState.value = _uiState.value.copy(chatMessages = cur + msg)
                            if (msg.senderType == "ADMIN") {
                                ViewerNotificationHelper.showLoungeNotification(
                                    appCtx,
                                    (msg.id + 5000).toInt(),
                                    "رسالة من إدارة الاستراحة",
                                    msg.body
                                )
                            }
                        }
                    }
                    "notification_push" -> {
                        val notif = runCatching { json.decodeFromString<NotificationDto>(env.payloadJson) }.getOrNull() ?: return@openWebSocket
                        val list = listOf(notif) + _uiState.value.notifications.filterNot { it.id == notif.id }
                        _uiState.value = _uiState.value.copy(notifications = list, activeBannerNotif = notif)
                        if (postedSystemNotifIds.add(notif.id)) {
                            ViewerNotificationHelper.showLoungeNotification(
                                appCtx,
                                notif.id.toInt(),
                                notif.title,
                                notif.body,
                                notif.targetContentType,
                                notif.targetContentId
                            )
                        }
                    }
                    "account_updated" -> {
                        val updatedViewer = runCatching { json.decodeFromString<ViewerSummaryDto>(env.payloadJson) }.getOrNull() ?: return@openWebSocket
                        _uiState.value = _uiState.value.copy(
                            viewer = updatedViewer,
                            isPendingApproval = updatedViewer.approvalStatus == "PENDING"
                        )
                        if (updatedViewer.approvalStatus == "APPROVED") {
                            showToast("تم تفعيل حسابك وصلاحياتك من الإدارة!")
                            refreshLoungeData()
                        }
                    }
                    "theme_updated" -> {
                        runCatching {
                            val obj = json.parseToJsonElement(env.payloadJson).jsonObject
                            val idCfg = obj["identity"]?.jsonPrimitive?.content?.let { json.decodeFromString<LoungeIdentityConfig>(it) } ?: _uiState.value.identity
                            val occ = obj["occasion"]?.jsonPrimitive?.content?.let { json.decodeFromString<OccasionThemeConfig>(it) } ?: _uiState.value.occasion
                            val sCfg = obj["sliderConfig"]?.jsonPrimitive?.content?.let { json.decodeFromString<HeroSliderConfig>(it) } ?: _uiState.value.sliderConfig
                            val slides = obj["heroSlides"]?.jsonPrimitive?.content?.let { json.decodeFromString<List<HeroSlideDto>>(it) } ?: _uiState.value.heroSlides
                            val epDisp = obj["episodeDisplay"]?.jsonPrimitive?.content?.let { json.decodeFromString<EpisodeDisplayConfig>(it) } ?: _uiState.value.episodeDisplay
                            val icCfg = obj["iconConfig"]?.jsonPrimitive?.content?.let { json.decodeFromString<LoungeIconConfig>(it) } ?: _uiState.value.iconConfig
                            val fbCfg = obj["fallbackImages"]?.jsonPrimitive?.content?.let { json.decodeFromString<FallbackImagesConfig>(it) } ?: _uiState.value.fallbackImages
                            val stCfg = obj["studioOverlay"]?.jsonPrimitive?.content?.let { json.decodeFromString<LiveStudioOverlayConfig>(it) } ?: _uiState.value.studioOverlay
                            val vcCfg = obj["viewerControl"]?.jsonPrimitive?.content?.let { json.decodeFromString<ViewerAppControlConfig>(it) } ?: _uiState.value.viewerControl
                            _uiState.value = _uiState.value.copy(
                                identity = idCfg,
                                loungeName = idCfg.loungeName,
                                occasion = occ,
                                sliderConfig = sCfg,
                                heroSlides = slides,
                                episodeDisplay = epDisp,
                                iconConfig = icCfg,
                                fallbackImages = fbCfg,
                                studioOverlay = stCfg,
                                viewerControl = vcCfg
                            )
                        }
                    }
                    "studio_overlay_updated" -> {
                        val stCfg = runCatching { json.decodeFromString<LiveStudioOverlayConfig>(env.payloadJson) }.getOrNull() ?: return@openWebSocket
                        _uiState.value = _uiState.value.copy(studioOverlay = stCfg)
                    }
                    "viewer_control_updated" -> {
                        val vcCfg = runCatching { json.decodeFromString<ViewerAppControlConfig>(env.payloadJson) }.getOrNull() ?: return@openWebSocket
                        _uiState.value = _uiState.value.copy(viewerControl = vcCfg)
                    }
                    "force_disconnect" -> {
                        _uiState.value = _uiState.value.copy(
                            toastMessage = env.payloadJson.ifBlank { "تم إيقاف الجلسة من الإدارة" }
                        )
                    }
                }
            },
            onClosed = {}
        )
    }

    override fun onCleared() {
        super.onCleared()
        wsConnection?.close(1000, "Cleared")
        heartbeatJob?.cancel()
        pendingPollJob?.cancel()
    }
}
